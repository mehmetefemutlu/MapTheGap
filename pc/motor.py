"""MapTheGap motorlarının PC karşılığı (Android: RoadNetEngine.kt, PostProcessor.kt, YoloEngine.kt ile aynı kurallar).

İki mod, Android'deki iki çeşide karşılık gelir:
- fusion (0.4): hasar kutuları YOLO11m'den; şerit, levha, çatlak maskesi, bayraklar ve yol kalitesi çok görevli modelden.
- yolo (0.3): yalnız YOLO11m (Model2_ExpC). Yol kalitesi modelin çıktısı değildir, kutulardan hesaplanır.
"""
from __future__ import annotations

import base64
import json
import math
import os
import sys
import threading
import time
from collections import deque
from pathlib import Path

GPU_DIR = Path(__file__).resolve().parent / ".gpu"  # isteğe bağlı: pip install --no-deps --target pc/.gpu onnxruntime-gpu
if GPU_DIR.is_dir() and not os.environ.get("MTG_CPU"):
    sys.path.insert(0, str(GPU_DIR))

import numpy as np
import onnxruntime as ort
from PIL import Image

MODELS = Path(__file__).resolve().parent.parent / "android/app/src"
NAMES = {
    "pothole": "Çukur", "crack": "Çatlak", "speed_bump": "Kasis", "manhole": "Rögar kapağı",
    "sign_bumpy_road": "Bozuk yol", "sign_bump": "Kasis levhası", "sign_slippery": "Kaygan yol", "sign_loose_gravel": "Gevşek malzeme",
    "sign_workzone": "Yol çalışması", "sign_narrow_road": "Daralan yol", "sign_curve_right": "Sağa viraj", "sign_curve_left": "Sola viraj",
    "sign_stop": "Dur", "sign_yield": "Yol ver", "sign_no_entry": "Girişi olmayan yol", "sign_no_turn": "Dönülmez",
    "sign_pedestrian": "Yaya geçidi", "sign_bump_info": "Kasis bilgisi", "sign_one_way": "Tek yön", "sign_other": "Diğer levha",
}


MODES = ("fusion", "yolo")
# PostProcessor.EGO_PENALTY: birleşik skordan kendi şeridindeki hasar başına düşülen puan
EGO_PENALTY = {"pothole": 15, "alligator_crack": 10, "crack": 5}
YOLO_WEIGHT = {"pothole": 1.0, "crack": 0.5}  # YoloEngine.WEIGHT: kasis ve rögar hasar değildir


def name_of(cls: str) -> str:
    return NAMES.get(cls) or (f"Hız {cls.rsplit('_', 1)[1]}" if cls.startswith("sign_speed_") else cls)


def iou(a, b):
    inter = np.prod(np.clip(np.minimum(a[2:], b[:, 2:]) - np.maximum(a[:2], b[:, :2]), 0, None), axis=1)
    area = lambda r: np.prod(np.clip(r[..., 2:] - r[..., :2], 0, None), axis=-1)
    return inter / np.maximum(area(a) + area(b) - inter, 1e-9)


def nms(boxes, conf, group, thr, limit):
    """Grup içinde bastırma; dönen sıra güvene göre azalan."""
    keep = []
    for i in np.argsort(-conf, kind="stable"):
        same = [k for k in keep if group[k] == group[i]]
        if not same or not (iou(boxes[i], boxes[same]) > thr).any():
            keep.append(i)
    return np.array(keep[:limit], int)


class SignFilter:
    """Levha, kare hızına göre uzayan zaman penceresinde en az 2 karede görüldüyse kararlıdır."""

    def __init__(self):
        self.seen = deque()

    def apply(self, ts, signs, last_ms):
        if self.seen and ts < self.seen[-1][0]:
            self.seen.clear()  # geri sarma
        self.seen.append((ts, {s["cls"] for s in signs}))
        window = max(300, min(2500, int(last_ms * 2.8)))
        while ts - self.seen[0][0] > window:
            self.seen.popleft()
        for s in signs:
            s["stable"] = sum(s["cls"] in seen for _, seen in self.seen) >= 2


class Engine:
    def __init__(self, models: Path = MODELS, threads: int | None = None):
        road, yolo = models / "roadnet/assets", models / "yolo/assets"
        self.c = c = json.loads((road / "inference_config.json").read_text(encoding="utf-8"))
        self.y = y = json.loads((yolo / "yolo_config.json").read_text(encoding="utf-8"))
        self.w, self.h = c["input"]["width"], c["input"]["height"]
        if (y["width"], y["height"], y["pad_value"]) != (self.w, self.h, c["input"]["pad_value"]):
            raise ValueError("iki modelin girdisi farklı")
        opt = ort.SessionOptions()
        opt.intra_op_num_threads = threads or max(1, min(8, (os.cpu_count() or 8) // 2))
        files = road / "best.onnx", road / "best_sign.onnx", yolo / y["file"]
        load = lambda *providers: [ort.InferenceSession(str(f), opt, providers=[*providers, "CPUExecutionProvider"]) for f in files]
        self.main, self.sign, self.yolo = load("CUDAExecutionProvider") if self._cuda() else load()
        self.device = "ekran kartı" if all("CUDAExecutionProvider" in s.get_providers() for s in (self.main, self.yolo)) else "işlemci"
        self.num_damage = len(c["damage"]["conf"])
        self.seg = {n: i for i, n in enumerate(c["classes"]["seg"])}
        self.hidden = set(c["signs"]["hide_on_screen"])
        self.lock, self.filter, self.last_ms = threading.Lock(), SignFilter(), 0.0

    @staticmethod
    def _cuda() -> bool:
        if os.environ.get("MTG_CPU") or "CUDAExecutionProvider" not in ort.get_available_providers():
            return False
        try:
            import torch  # CUDA kitaplıkları torch ile geliyor
            if not torch.cuda.is_available():
                return False
            ort.preload_dlls()
            return True
        except Exception:
            return False

    def reset(self):
        with self.lock:
            self.filter = SignFilter()

    def infer(self, im: Image.Image, still: bool, ts: float = 0.0, mode: str = "fusion") -> dict:
        if mode not in MODES:
            raise ValueError(f"bilinmeyen mod: {mode}")
        with self.lock:
            t0 = time.perf_counter()
            out = self._infer(im, still) if mode == "fusion" else self._infer_yolo(im)
            out["mode"] = mode
            if still:
                for s in out["signs"]:
                    s["stable"] = True
            else:
                self.filter.apply(ts, out["signs"], self.last_ms)
            out["ms"] = (time.perf_counter() - t0) * 1e3
            if not still:
                self.last_ms = out["ms"]
            return out

    def _letterbox(self, im):
        """İki modelin ortak girdisi [1,3,H,W] ve kutuları özgün görüntüye çeviren işlev."""
        W, H = im.width, im.height
        scale = min(self.w / W, self.h / H)
        px, py = (self.w - W * scale) / 2, (self.h - H * scale) / 2
        canvas = Image.new("RGB", (self.w, self.h), (self.c["input"]["pad_value"],) * 3)
        canvas.paste(im.resize((round(W * scale), round(H * scale)), Image.BILINEAR), (round(px), round(py)))
        x = np.asarray(canvas, np.float32).transpose(2, 0, 1)[None] / 255
        source = lambda b: [round(float(np.clip((v - p) / scale, 0, m)), 1) for v, p, m in zip(b, (px, py, px, py), (W, H, W, H))]
        return x, scale, px, py, source

    def _detect(self, x):
        """YOLO11m hasar kutuları (ağ pikselinde x0, y0, x1, y1), güvenleri ve sınıfları."""
        o = self.yolo.run(None, {self.yolo.get_inputs()[0].name: x})[0][0]
        k, p = o[4:].argmax(0), o[4:].max(0)
        i = np.nonzero(p > self.y["conf"])[0]
        xy, wh = o[:2, i].T, o[2:4, i].T / 2
        dmg = np.concatenate([xy - wh, xy + wh], 1)
        j = nms(dmg, p[i], k[i], self.y["nms_iou"], 300)
        return dmg[j], p[i][j], k[i][j]

    def _infer_yolo(self, im):
        """Android yolo (0.3) çeşidi: şerit, levha, maske ve bayrak yok; bütün kutular kendi şeridinde sayılmaz."""
        W, H = im.width, im.height
        x, _, _, _, source = self._letterbox(im)
        damages = []
        for b, q, m in zip(*self._detect(x)):
            cls = self.y["classes"][m]
            damages.append({"cls": cls, "name": name_of(cls), "conf": float(q), "box": source(b), "ego": False})
        q = self._yolo_quality(damages, W, H)
        return {
            "w": W, "h": H, "damages": damages, "signs": [], "quality": q, "score": max(0, min(100, math.floor(q * 100 + .5))),
            "flags": {}, "flag_probs": {}, "crack_ratio": None, "strong": True,
            "mask": {"w": 1, "h": 1, "data": base64.b64encode(b"\0").decode(), "rect": [0.0, 0.0, float(W), float(H)]},
        }

    @staticmethod
    def _yolo_quality(damages, W, H) -> float:
        """YoloEngine.quality: exp(-toplam ağırlık * (0.15 + 3 * görüntüdeki alan payı)); hasar yoksa 1."""
        area = lambda b: max(b[2] - b[0], 0) * max(b[3] - b[1], 0) / (W * H)
        return math.exp(-sum(YOLO_WEIGHT.get(d["cls"], 0) * (.15 + 3 * area(d["box"])) for d in damages))

    def _infer(self, im, still):
        c, W, H = self.c, im.width, im.height
        x, scale, px, py, source = self._letterbox(im)

        # Hasarlar
        dmg, dmg_conf, dmg_cls = self._detect(x)

        # Şerit, levha, maske, bayrak, kalite
        boxes, scores, seg, quality, flags, feat = self.main.run(c["models"]["main_outputs"], {"image": x})
        seg, flags, n = seg[0], flags.reshape(-1), self.num_damage
        bi, bc = np.nonzero(scores[0][:, n:] > c["signs"]["det_conf"])
        conf = scores[0][bi, bc + n]
        keep = nms(boxes[0][bi], conf, np.zeros(len(bi)), c["nms"]["iou"], 100)
        signs = []
        if len(keep):
            sb = boxes[0][bi[keep]].astype(np.float32)
            for b, q, pr in zip(sb, conf[keep], self.sign.run(None, {"sign_feat": feat, "boxes": sb})[0]):
                m = int(pr.argmax())
                if pr[m] >= c["signs"]["class_prob"]:
                    cls = c["classes"]["sign"][m]
                    signs.append({"cls": cls, "name": name_of(cls), "det": float(q), "prob": float(pr[m]), "box": source(b), "hidden": cls in self.hidden})

        sh, sw = seg.shape[1:]
        stride = self.w / sw
        inside = lambda pad, size, cnt: np.nonzero(((np.arange(cnt) + .5) * stride >= pad) & ((np.arange(cnt) + .5) * stride <= pad + size))[0]
        ys, xs = inside(py, H * scale, sh), inside(px, W * scale, sw)
        y0, y1, x0, x1 = ys[0], ys[-1] + 1, xs[0], xs[-1] + 1
        valid = np.zeros((sh, sw), bool)
        valid[y0:y1, x0:x1] = True
        thr, e, t = c["seg"]["threshold"], seg[self.seg["ego_lane"]], seg[self.seg["other_lane"]]
        ego, other, crack = (e > thr) & (e >= t) & valid, (t > thr) & (t > e) & valid, seg[self.seg["fine_crack"]]
        area, lane = (y1 - y0) * (x1 - x0), int(ego.sum())
        ratio = float((ego & (crack > thr)).sum() / lane) if lane and lane >= c["ego_lane"]["min_lane_area"] * area else None
        flag = {f: bool(flags[q] >= c["flags"]["thresholds"][f]) for q, f in enumerate(c["classes"]["flags"])}

        damages = []
        for b, q, m in zip(dmg, dmg_conf, dmg_cls):
            cls = self.y["classes"][m]
            damages.append({"cls": cls, "name": name_of(cls), "conf": float(q), "box": source(b), "ego": self._in_ego(b, ego, other, stride)})

        # Çizim maskesi: 1 şerit, 2 şeritteki çatlak, 3 şerit dışı çatlak (canlıda yalnız alt yarıda ve yüksek eşikle)
        v = np.s_[y0:y1, x0:x1]
        me, mc = ego[v], crack[v]
        out_thr = mc >= .45 if still else (mc >= .55) & (np.arange(mc.shape[0])[:, None] * 2 >= mc.shape[0])
        mask = np.where(me, np.where(mc >= .45, 2, 1), np.where(out_thr, 3, 0)).astype(np.uint8)

        q = float(np.clip(quality.reshape(-1)[0], 0, 1))
        return {
            "w": W, "h": H, "damages": damages, "signs": signs, "quality": q, "score": self._score(q, damages, flag),
            "flags": flag, "flag_probs": {f: float(flags[i]) for i, f in enumerate(c["classes"]["flags"])}, "crack_ratio": ratio,
            "strong": bool(still or lane / area < .02),  # şerit bilgisi güvenilmezse hiçbir kutu soluk çizilmez
            "mask": {"w": int(x1 - x0), "h": int(y1 - y0), "data": base64.b64encode(mask.tobytes()).decode(),
                     "rect": [float((v - p) / scale) for v, p in zip((x0 * stride, y0 * stride, x1 * stride, y1 * stride), (px, py, px, py))]},
        }

    def _in_ego(self, b, ego, other, stride) -> bool:
        h, w = ego.shape
        r, k = int(np.clip((b[1] + b[3]) / 2 / stride, 0, h - 1)), int(np.clip(b[0] / stride, 0, w - 1))
        win = np.s_[r:max(r + 1, math.ceil(b[3] / stride)), k:max(k + 1, math.ceil(b[2] / stride))]
        e, o = ego[win], other[win]
        return bool(e.sum() >= max(o.sum(), self.c["ego_lane"]["min_box_cover"] * e.size, 1))

    @staticmethod
    def _score(q, damages, flag) -> int:
        """Ekrandaki 0-100 puan: modelin kalite çıktısı - kendi şeridindeki hasarlar (EGO_PENALTY, en çok 45); ağır hasarda en çok 50."""
        s = math.floor(q * 100 + .5) - min(45, sum(EGO_PENALTY.get(d["cls"], 0) for d in damages if d["ego"]))
        return max(0, min(100, min(s, 50) if flag.get("has_severe_damage") else s))

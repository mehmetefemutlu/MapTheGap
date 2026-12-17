"""MapTheGap PC arayüzü.  python pc/server.py  -> tarayıcıda http://127.0.0.1:8765

Her şey bu bilgisayarda çalışır: sunucu yalnız 127.0.0.1'i dinler, görüntüler diske yazılmaz ve dışarı gönderilmez.
"""
from __future__ import annotations

import argparse
import io
import json
import mimetypes
import os
import re
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, quote, unquote, urlparse

from PIL import Image, ImageOps

if "--cpu" in sys.argv:  # motor yüklenirken okunur
    os.environ["MTG_CPU"] = "1"
from motor import MODES, Engine, name_of

HERE = Path(__file__).resolve().parent
STATIC = HERE / "static"
SAMPLES = {"foto": HERE.parent / "test_photos", "video": HERE.parent / "test_videos"}
TYPES = {"foto": {".jpg", ".jpeg", ".png", ".webp"}, "video": {".mp4", ".webm", ".mov", ".mkv"}}
MAX_BODY = 64 * 1024 * 1024
MAX_EDGE = 4096


SERVER = "sunucu"  # üçüncü motor: görüntü backend/ (FastAPI) /predict'e gider
ENGINES = (*MODES, SERVER)


class Backend:
    """backend/main.py istemcisi (eski Expo uygulamasının Analyze akışı). Görüntü yalnız --backend adresine gider."""

    def __init__(self, url: str):
        self.url = url.rstrip("/")

    def health(self) -> dict | None:
        try:
            with urllib.request.urlopen(self.url + "/health", timeout=1.5) as r:
                return json.load(r)
        except (OSError, ValueError):
            return None

    def predict(self, body: bytes, im: Image.Image) -> dict:
        boundary = uuid.uuid4().hex
        data = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"road.jpg\"\r\n"
                f"Content-Type: application/octet-stream\r\n\r\n").encode() + body + f"\r\n--{boundary}--\r\n".encode()
        req = urllib.request.Request(self.url + "/predict", data, {"Content-Type": f"multipart/form-data; boundary={boundary}"})
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=60) as r:
                res = json.load(r)
        except urllib.error.HTTPError as e:
            try:
                detail = json.load(e).get("detail")
            except (OSError, ValueError):
                detail = None
            raise BackendError(f"Sunucu hatası {e.code}" + (f": {detail}" if detail else "")) from e
        except (OSError, ValueError) as e:
            raise BackendError(f"Sunucuya ulaşılamadı ({self.url}). Backend'i başlat: cd backend && .venv/Scripts/python -m uvicorn main:app --port 8000") from e
        W, H = im.width, im.height
        damages = [{"cls": d["label"], "name": name_of(d["label"]), "conf": float(d["confidence"]), "ego": False,
                    "box": [round(v * s, 1) for v, s in zip(d["box"], (W, H, W, H))]} for d in res.get("detections", [])]
        q = Engine._yolo_quality(damages, W, H)
        return {
            "w": W, "h": H, "damages": damages, "signs": [], "quality": q, "score": max(0, min(100, round(q * 100))),
            "flags": {}, "flag_probs": {}, "crack_ratio": None, "strong": True, "mode": SERVER,
            "mask": {"w": 1, "h": 1, "data": "AA==", "rect": [0.0, 0.0, float(W), float(H)]},
            "server": {"model": res.get("model"), "latency_ms": res.get("latency_ms"), "surface": res.get("surface")},
            "ms": (time.perf_counter() - t0) * 1e3,
        }


class BackendError(Exception):
    """Backend'e ulaşılamadı veya hata döndü; mesaj arayüzde gösterilir."""


def samples():
    return {k: [{"name": p.name, "url": f"/ornek/{k}/{quote(p.name)}"} for p in sorted(d.iterdir()) if p.suffix.lower() in TYPES[k]] if d.is_dir() else []
            for k, d in SAMPLES.items()}


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    engine: Engine
    backend: Backend
    hosts: set[str]
    default_mode = "fusion"

    def log_message(self, *a):
        pass

    def reply(self, code, body: bytes, ctype="application/json; charset=utf-8"):
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(body)

    def json(self, obj, code=200):
        self.reply(code, json.dumps(obj, ensure_ascii=False).encode())

    def local(self) -> bool:
        """Başka bir web sitesinin tarayıcı üzerinden bu sunucuya ulaşmasını engeller."""
        origin = self.headers.get("Origin")
        if self.headers.get("Host") in self.hosts and (origin is None or urlparse(origin).netloc in self.hosts):
            return True
        self.close_connection = True
        self.json({"error": "izin yok"}, 403)
        return False

    def do_GET(self):
        if not self.local():
            return
        path = unquote(urlparse(self.path).path)
        if path == "/api/durum":
            return self.json({"ornekler": samples(), "model": self.engine.y["name"], "modlar": list(ENGINES), "varsayilan": self.default_mode})
        if path == "/api/sunucu":
            h = self.backend.health()
            return self.json({"url": self.backend.url, "ulasilabilir": h is not None, "durum": h})
        m = re.fullmatch(r"/ornek/(foto|video)/([^/]+)", path)
        root = SAMPLES[m[1]] if m else STATIC
        f = (root / (m[2] if m else "index.html" if path == "/" else path.lstrip("/"))).resolve()
        if not f.is_relative_to(root.resolve()) or not f.is_file() or (m and f.suffix.lower() not in TYPES[m[1]]):
            return self.json({"error": "bulunamadı"}, 404)
        self.send_file(f)

    do_HEAD = do_GET

    def send_file(self, f: Path):
        """Videoda sarma için Range desteği."""
        size, start, end, code = f.stat().st_size, 0, f.stat().st_size - 1, 200
        m = re.fullmatch(r"bytes=(\d*)-(\d*)", self.headers.get("Range", ""))
        if m and (m[1] or m[2]):
            start, end, code = (int(m[1]), min(int(m[2] or end), end), 206) if m[1] else (max(0, size - int(m[2])), end, 206)
            if start > end:
                self.send_response(416)
                self.send_header("Content-Range", f"bytes */{size}")
                self.send_header("Content-Length", "0")
                return self.end_headers()
        self.send_response(code)
        self.send_header("Content-Type", mimetypes.guess_type(f.name)[0] or "application/octet-stream")
        self.send_header("Content-Length", str(end - start + 1))
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Cache-Control", "no-cache")
        if code == 206:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.end_headers()
        if self.command == "HEAD":
            return
        with f.open("rb") as fh:
            fh.seek(start)
            left = end - start + 1
            try:
                while left and (part := fh.read(min(1 << 18, left))):
                    self.wfile.write(part)
                    left -= len(part)
            except (BrokenPipeError, ConnectionResetError):  # tarayıcı sararken isteği yarıda bırakır
                self.close_connection = True

    def do_POST(self):
        if not self.local():
            return
        url, n = urlparse(self.path), int(self.headers.get("Content-Length") or 0)
        if n > MAX_BODY:
            self.close_connection = True
            return self.json({"error": "Dosya çok büyük (en fazla 64 MB)"}, 413)
        body = self.rfile.read(n)
        if url.path != "/api/analiz":
            return self.json({"error": "bulunamadı"}, 404)
        q = parse_qs(url.query)
        mode = q.get("motor", [self.default_mode])[0]
        if mode not in ENGINES:
            return self.json({"error": f"Bilinmeyen motor: {mode}"}, 400)
        try:
            im = Image.open(io.BytesIO(body))
            im = ImageOps.exif_transpose(im).convert("RGB")
            im.thumbnail((MAX_EDGE, MAX_EDGE))
        except Exception:
            return self.json({"error": "Bu dosya bir görüntü olarak açılamadı"}, 400)
        try:
            if mode == SERVER:
                return self.json(self.backend.predict(body, im))
            if "sifirla" in q:
                self.engine.reset()
            self.json(self.engine.infer(im, still=q.get("mod") == ["foto"], ts=float(q.get("ts", ["0"])[0]), mode=mode))
        except (BrokenPipeError, ConnectionResetError):
            self.close_connection = True
        except BackendError as e:
            self.json({"error": str(e)}, 502)
        except Exception as e:
            print("Analiz hatası:", repr(e), file=sys.stderr)
            self.json({"error": "Görüntü işlenemedi"}, 500)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--threads", type=int, help="model başına iş parçacığı")
    ap.add_argument("--no-browser", action="store_true", help="tarayıcıyı kendiliğinden açma")
    ap.add_argument("--cpu", action="store_true", help="ekran kartı olsa da işlemcide çalıştır")
    ap.add_argument("--motor", choices=ENGINES, default="fusion", help="açılıştaki motor (arayüzden değiştirilebilir)")
    ap.add_argument("--backend", default=os.environ.get("MAPTHEGAP_BACKEND", "http://127.0.0.1:8000"), help="'Sunucu' motorunun backend adresi")
    a = ap.parse_args()
    Handler.default_mode = a.motor
    Handler.backend = Backend(a.backend)
    print("Modeller yükleniyor…", flush=True)
    Handler.engine = Engine(threads=a.threads)
    Handler.engine.infer(Image.new("RGB", (640, 360)), still=True)  # ilk çağrının gecikmesi kullanıcıya yansımasın (iki model de ısınır)
    Handler.hosts = {f"127.0.0.1:{a.port}", f"localhost:{a.port}"}
    try:
        srv = ThreadingHTTPServer(("127.0.0.1", a.port), Handler)
    except OSError:
        raise SystemExit(f"{a.port} numaralı port dolu. Arayüz zaten açık olabilir: http://127.0.0.1:{a.port}  (başka port: --port 8766)")
    srv.daemon_threads = True
    url = f"http://127.0.0.1:{a.port}"
    print(f"Modeller {Handler.engine.device} üzerinde çalışıyor.")
    print(f"Hazır: {url}   (kapatmak için Ctrl+C)", flush=True)
    if not a.no_browser:
        threading.Timer(.3, webbrowser.open, (url,)).start()
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("\nKapatıldı.")


if __name__ == "__main__":
    main()

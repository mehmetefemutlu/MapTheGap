import os, time, io, threading
from pathlib import Path
from fastapi import FastAPI, UploadFile, File, HTTPException
from PIL import Image, ImageOps
from ultralytics import YOLO
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import RedirectResponse

app = FastAPI(title='MapTheGap inference')

app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:8081", "http://127.0.0.1:8081"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

import torch
# Use the GPU when one is available; set MAPTHEGAP_DEVICE (e.g. "cpu", "cuda:1") to override.
DEVICE = os.environ.get('MAPTHEGAP_DEVICE') or ('cuda:0' if torch.cuda.is_available() else 'cpu')

root = Path(__file__).parent / 'models'
lock = threading.Lock()
models = {}
def get_model(path):
    if path not in models:
        models[path] = YOLO(str(path))
    return models[path]
@app.get('/', include_in_schema=False)
def index():
    return RedirectResponse('/docs')
@app.get('/health')
def health():
    return {'baseline_available': (root/'best.pt').is_file(), 'device': DEVICE}
@app.post('/predict')
def predict(file: UploadFile = File(...)):
    raw = file.file.read(15*1024*1024+1)
    if len(raw)>15*1024*1024: raise HTTPException(413,'Image exceeds 15 MB')
    try:
        image = ImageOps.exif_transpose(Image.open(io.BytesIO(raw))).convert('RGB')
    except Exception: raise HTTPException(400,'Invalid image')
    paths = [p for p in [root/'best.pt',root/'bump.pt'] if p.is_file()]
    if not paths: raise HTTPException(503,'Add trained best.pt to backend/models')
    detections=[]; surface=None
    with lock:
        start=time.perf_counter()
        for path in paths:
            r=get_model(path).predict(image, imgsz=640, conf=.25, verbose=False, device=DEVICE)[0]
            if r.boxes is None: raise HTTPException(500,'Expected detection model')
            for b in r.boxes:
                detections.append({'label':r.names[int(b.cls.item())], 'confidence':float(b.conf.item()), 'box':[max(0,min(1,float(v))) for v in b.xyxyn[0].tolist()]})
        p=root/'surface.pt'
        if p.is_file():
            r=get_model(p).predict(image,verbose=False, device=DEVICE)[0]
            if r.probs is None: raise HTTPException(500,'Expected classification model')
            surface={'label':r.names[r.probs.top1],'confidence':float(r.probs.top1conf.item())}
        elapsed=(time.perf_counter()-start)*1000
    return {'mode':'model','model':'+'.join(p.stem for p in paths),'detections':detections,'surface':surface,'latency_ms':elapsed}

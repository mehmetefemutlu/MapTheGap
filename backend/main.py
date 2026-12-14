import os, time, io, threading
from pathlib import Path
from typing import Optional
from fastapi import FastAPI, UploadFile, File, Form, HTTPException, Query
from pydantic import BaseModel, Field
from PIL import Image, ImageOps
from ultralytics import YOLO
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import RedirectResponse
import storage

from contextlib import asynccontextmanager

@asynccontextmanager
async def lifespan(app):
    # Opened at startup, not import, so `--db` can pick the file before the default one is created.
    storage.init()
    yield

app = FastAPI(title='MapTheGap inference', lifespan=lifespan)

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
    return {'baseline_available': (root/'best.pt').is_file(), 'device': DEVICE, 'database': str(storage.DB_PATH)}
@app.post('/predict')
def predict(file: UploadFile = File(...),
            latitude: Optional[float] = Form(None, ge=-90, le=90),
            longitude: Optional[float] = Form(None, ge=-180, le=180),
            accuracy_m: Optional[float] = Form(None, ge=0),
            timestamp: Optional[float] = Form(None, description='Unix seconds when the photo was taken')):
    if (latitude is None) != (longitude is None):
        raise HTTPException(422, 'latitude and longitude must be given together')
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
    stored=[]
    if latitude is not None:
        # The image has no per-pixel geolocation, so every pothole in the frame is tied to the phone's GPS fix.
        best=max((d['confidence'] for d in detections if d['label']==POTHOLE_LABEL), default=None)
        if best is not None:
            pothole,created=storage.record_pothole(latitude,longitude,best,accuracy_m,timestamp)
            stored.append({**pothole,'created':created})
    return {'mode':'model','model':'+'.join(p.stem for p in paths),'detections':detections,'surface':surface,'latency_ms':elapsed,'stored_potholes':stored}

POTHOLE_LABEL = 'pothole'

class PotholeReport(BaseModel):
    latitude: float = Field(..., ge=-90, le=90)
    longitude: float = Field(..., ge=-180, le=180)
    confidence: float = Field(1.0, ge=0, le=1)
    accuracy_m: Optional[float] = Field(None, ge=0, description='GPS horizontal accuracy in metres')
    timestamp: Optional[float] = Field(None, description='Unix seconds of the observation; defaults to now')

@app.post('/potholes', status_code=201)
def report_pothole(report: PotholeReport):
    pothole,created=storage.record_pothole(report.latitude,report.longitude,report.confidence,report.accuracy_m,report.timestamp)
    return {**pothole,'created':created}

@app.get('/potholes')
def list_potholes(lat: Optional[float]=Query(None,ge=-90,le=90), lon: Optional[float]=Query(None,ge=-180,le=180),
                  radius_m: float=Query(1000,gt=0,le=50000),
                  south: Optional[float]=Query(None,ge=-90,le=90), west: Optional[float]=Query(None,ge=-180,le=180),
                  north: Optional[float]=Query(None,ge=-90,le=90), east: Optional[float]=Query(None,ge=-180,le=180),
                  limit: int=Query(500,ge=1,le=5000)):
    """Either lat+lon(+radius_m) for a proximity search sorted by distance, or south/west/north/east for a map viewport."""
    box=[south,west,north,east]
    if lat is not None and lon is not None:
        return storage.nearby(lat,lon,radius_m,limit)
    if all(v is not None for v in box):
        if south>north: raise HTTPException(422,'south must be <= north')
        return storage.in_bbox(south,west,north,east,limit)
    raise HTTPException(422,'Give lat and lon, or south, west, north and east')

@app.get('/potholes/{pothole_id}')
def get_pothole(pothole_id: int):
    p=storage.get(pothole_id)
    if p is None: raise HTTPException(404,'Pothole not found')
    return p

@app.delete('/potholes/{pothole_id}', status_code=204)
def delete_pothole(pothole_id: int):
    if not storage.delete(pothole_id): raise HTTPException(404,'Pothole not found')

if __name__ == '__main__':
    import argparse, uvicorn
    ap = argparse.ArgumentParser(description='Run the MapTheGap backend')
    ap.add_argument('--db', help='SQLite database file for pothole storage (created if missing; default: $MAPTHEGAP_DB or backend/data/mapthegap.db)')
    ap.add_argument('--host', default='127.0.0.1')
    ap.add_argument('--port', type=int, default=8000)
    args = ap.parse_args()
    if args.db: print('Using database', storage.init(args.db))
    uvicorn.run(app, host=args.host, port=args.port)

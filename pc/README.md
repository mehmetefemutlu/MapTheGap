# MapTheGap desktop demo

Browser interface for the MapTheGap engines, with a live GPS map and a session history. It runs the models on this computer with the same rules as the Android app. The interface is in Turkish.

```sh
pip install numpy pillow onnxruntime     # Python 3.10+
./pc/baslat.sh                           # or: python pc/server.py   (Windows: .venv/Scripts/python pc/server.py)
```

It opens <http://127.0.0.1:8765>. Press Ctrl+C to stop. Use `--cpu` to ignore the graphics card and `--port` to change the port.

## Engines

The switch in the header picks the engine:

- **Birleşik** (`fusion`, 0.4, default): damage boxes from YOLO11m; own lane, traffic signs, crack mask, flags and road quality from the multi-task model. Same as the Android `fusion` variant.
- **Yalnız YOLO** (`yolo`, 0.3): only the `Model2_ExpC` YOLO11m. No lanes, signs, mask or flags. Road quality is computed from the boxes (`YoloEngine.quality`). Same as the Android `yolo` variant.
- **Sunucu** (`sunucu`): the image goes to the `backend/` FastAPI server's `/predict`, which runs the same `Model2_ExpC` weights (on the server's GPU when it has one). Road quality is computed from the boxes as in `yolo`. Boxes can differ slightly from `yolo`, because the backend runs at 640×640 and the ONNX model at 640×384.

Scores of `fusion` and the other two are not comparable. Switching re-analyses the current photo; in video and webcam mode the next frames use the new engine.

`--motor yolo` sets the engine at start-up. The API takes `motor=fusion|yolo|sunucu` on `/api/analiz`. The backend address is `--backend` (default `http://127.0.0.1:8000`, or `MAPTHEGAP_BACKEND`); `/api/sunucu` says whether it is reachable. Start the backend with:

```sh
cd backend && .venv/Scripts/python -m uvicorn main:app --port 8000
```

The browser never talks to the backend directly: this server forwards the image, so the backend needs no CORS change.

## Screens

- **Fotoğraf, Video, Kamera**, with boxes, own lane, crack mask, traffic signs and road quality. The strip above the video slider shows road quality over time.
- **Harita**: OpenStreetMap with your position and its accuracy circle, "Konumuma git", and latitude, longitude, speed and GPS accuracy. The browser asks for location permission once.
- **Oturum geçmişi** (in Harita): every analysed photo, and video or webcam frames that have damage and a position (at most one every 3 seconds). Records with a position are marked on the map, coloured by the worst damage; clicking one shows it on the map, or reopens the photo if it has no position. The history is kept only in the page and is lost when it closes.

## Notes

- The models run without internet. The map tiles come from `tile.openstreetmap.org`, so the Harita screen needs internet; Leaflet itself is bundled in `static/leaflet/` (BSD-2-Clause).
- The server only accepts connections from this computer and does not write images to disk. In `sunucu` mode images are sent to the backend address and nowhere else.
- Files placed in `test_photos/` and `test_videos/` at the repository root appear as sample buttons. No samples are included.
- Models are read from `android/app/src/{roadnet,yolo}/assets`. Their non-commercial terms are in `android/README.md`.
- Optional NVIDIA support: a CUDA build of `torch`, then `pip install --no-deps --target pc/.gpu onnxruntime-gpu`. Without it the models run on the CPU.
- Video shortcuts: space to play or pause, left and right arrows to jump 5 seconds.

Fonts are Archivo and JetBrains Mono (SIL OFL, see `android/licenses/`).

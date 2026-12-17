# MapTheGap desktop demo

Browser interface for the combined (`fusion`, 0.4) engine. It runs both models on this computer with the same rules as the Android app. The interface is in Turkish.

```sh
pip install numpy pillow onnxruntime     # Python 3.10+
./pc/baslat.sh                           # or: python pc/server.py
```

It opens http://127.0.0.1:8765. Press Ctrl+C to stop. Use `--cpu` to ignore the graphics card and `--port` to change the port.

- **Photo, video and webcam**, with boxes, own lane, crack mask, traffic signs and road quality. The strip above the video slider shows road quality over time.
- Works without internet. The server only accepts connections from this computer and does not write images to disk.
- Files placed in `test_photos/` and `test_videos/` at the repository root appear as sample buttons. No samples are included.
- Models are read from `android/app/src/{roadnet,yolo}/assets`. Their non-commercial terms are in `android/README.md`.
- Optional NVIDIA support: a CUDA build of `torch`, then `pip install --no-deps --target pc/.gpu onnxruntime-gpu`. Without it the models run on the CPU.
- Video shortcuts: space to play or pause, left and right arrows to jump 5 seconds.

Fonts are Archivo and JetBrains Mono (SIL OFL, see `android/licenses/`).

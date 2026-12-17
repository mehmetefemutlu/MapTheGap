# MapTheGap Android (offline)

Native Android client that runs the team's YOLO11m detector (`Model2_ExpC/best.pt`: pothole, crack, speed bump, manhole) entirely on the phone. It has no internet permission, so images and location never leave the device, except when the user shares a ride log. It is separate from the Expo client in `mobile/` and does not use `backend/`. The interface is in Turkish.

## Screens

- **Camera:** live boxes, class counts, vertical impact (accelerometer), speed and location. "Kayıt Başlat" writes a JSONL ride log, not a video.
- **Video:** runs the model on a recorded drive.
- **Photo:** single image, with the result saved as PNG.

## Build

Needs JDK 17 and Android SDK 34.

```sh
cd android
./gradlew assembleYoloDebug                # phone, arm64
./gradlew assembleYoloDebug -Pabi=x86_64   # emulator
./gradlew testYoloDebugUnitTest
```

APK: `app/build/outputs/apk/yolo/debug/app-yolo-debug.apk` (about 78 MB).

## Model

`app/src/yolo/assets/yolo.onnx` was exported from `Model2_ExpC/best.pt` (commit 1e93e63):

```python
YOLO("Model2_ExpC/best.pt").export(format="onnx", imgsz=[384, 640], opset=17, simplify=True)
```

Confidence (0.25) and NMS (0.7) thresholds are in `yolo_config.json` next to it.

## Known limits

- About 1.1 s per frame on a realme 12 Lite, so under 1 FPS. Live camera mode can miss hazards at driving speed.
- The road quality score is **not** a model output. It is computed from the number and size of detected potholes and cracks (`YoloEngine.quality`).
- `RoadNetEngine` supports a separate multi-task model whose weights are not in this repository, so no build variant uses it.
- YOLO11 is AGPL-3.0. This repository has no license yet; settle that before distributing the app.

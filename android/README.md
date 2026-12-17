# MapTheGap Android

Native Android client that runs the team's models entirely on the phone. It does not use `backend/`. The internet permission is there only to download OpenStreetMap tiles for the Map tab: images and location never leave the device, except when the user shares a ride log. The interface is in Turkish.

## Variants

Both install side by side.

| | `fusion` (0.4, default) | `yolo` (0.3) |
|---|---|---|
| Pothole, crack, speed bump, manhole boxes | YOLO11m (`Model2_ExpC/best.pt`) | YOLO11m |
| Own lane, traffic signs, crack mask, gravel and severe damage flags | multi-task model | not available |
| Road quality score | multi-task model output, minus 15 per pothole and 5 per crack in the own lane (at most 45) | computed from the boxes |
| Time per frame on a realme 12 Lite | 1.3 to 1.6 s | about 1.1 s |

In `fusion` both models see the same frame. The multi-task model's own damage boxes are ignored, and its lane mask decides whether a YOLO box is in the own lane.

## Screens

- **Camera:** live boxes, class counts, vertical impact (accelerometer), speed and location. "Kayıt Başlat" writes a JSONL ride log, not a video.
- **Video:** runs the model on a recorded drive.
- **Photo:** single image, with the result saved as PNG.
- **Map (Harita):** OpenStreetMap ([osmdroid](https://github.com/osmdroid/osmdroid)) with your position, an accuracy ring, a "Konumuma git" button, and latitude, longitude, speed and accuracy. Below it is the session history: every photo result, and camera frames that show damage and have a GPS fix (at most one every 3 s). Results with a location appear as markers colored by road quality; tapping a history row moves the map to it. The history is kept only while the app is open (up to 200 entries).

## Build

Needs JDK 17 and Android SDK 34.

```sh
cd android
./gradlew assembleFusionDebug                # phone, arm64 (or assembleYoloDebug)
./gradlew assembleFusionDebug -Pabi=x86_64   # emulator
./gradlew testFusionDebugUnitTest
```

APK: `app/build/outputs/apk/fusion/debug/app-fusion-debug.apk` (about 95 MB).

## Models

`app/src/yolo/assets/yolo.onnx` was exported from `Model2_ExpC/best.pt` (commit 1e93e63):

```python
YOLO("Model2_ExpC/best.pt").export(format="onnx", imgsz=[384, 640], opset=17, simplify=True)
```

Confidence (0.25) and NMS (0.7) thresholds are in `yolo_config.json` next to it.

`app/src/roadnet/assets/` holds the multi-task model: `best.onnx` (lanes, crack mask, quality, flags, sign boxes), `best_sign.onnx` (sign classes) and `inference_config.json` (classes and thresholds). Its training code is not in this repository.

**The multi-task model is for non-commercial use only.** Some of its training data is restricted:

- Mapillary Traffic Sign Dataset (CC BY-NC-SA): traffic signs
- BDD100K (educational, research and not-for-profit use): lanes
- RSCD (its project page allows academic research only): road surface

It was also trained on RDD2022, RTK (CC BY 4.0), CrackSeg9k and two Turkish traffic sign sets from Roboflow Universe ([turkey-road-sign](https://universe.roboflow.com/turkeyroadsigns/turkey-road-sign), CC BY 4.0, and [traffic-signs](https://universe.roboflow.com/turkish-traffic-signs/traffic-signs-vhclc-usbun), public domain).

## Known limits

- Under 1 FPS on a realme 12 Lite. Live camera mode can miss hazards at driving speed.
- In `yolo`, the road quality score is **not** a model output (`YoloEngine.quality`). The two variants' scores are not comparable.
- In `fusion`, a YOLO crack in the own lane costs 5 points. The multi-task model's quality output may already reflect the same cracks, so they can count twice.
- YOLO11 is AGPL-3.0. This repository has no license yet; settle that before distributing the app. See [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

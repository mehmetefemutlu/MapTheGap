# Third-party notices

MapTheGap uses the open source software, models, data and fonts listed below. License texts are in [`licenses/`](licenses/), unless another path is given. The MapTheGap repository itself has no license yet.

## Licenses that restrict use

| What | License | What it means for us |
|---|---|---|
| [Ultralytics YOLO](https://github.com/ultralytics/ultralytics) (training, `backend/`) and the YOLO11m weights trained with it: `backend/models/best.pt`, `android/app/src/yolo/assets/yolo.onnx`, `pc/` | AGPL-3.0 ([text](licenses/AGPL-3.0_ultralytics.txt)) | Anyone who gets the app, or uses the backend over a network, must be able to get the full source under AGPL-3.0. A closed-source or commercial release needs an [Ultralytics Enterprise license](https://www.ultralytics.com/license). |
| Multi-task model: `android/app/src/roadnet/assets/` (`best.onnx`, `best_sign.onnx`), also used by `pc/` | **Non-commercial use only** | It was trained on data with non-commercial terms: Mapillary Traffic Sign Dataset (CC BY-NC-SA), BDD100K (educational, research and not-for-profit use) and RSCD (academic research only). See [android/README.md](android/README.md#models). |
| OpenStreetMap tiles: Harita tab in Android, map in `pc/` | Map data © OpenStreetMap contributors, [ODbL](https://opendatacommons.org/licenses/odbl/); tiles follow the [OSM Tile Usage Policy](https://operations.osmfoundation.org/policies/tiles/) | Both maps must show "© OpenStreetMap contributors" (they do), and requests must send an identifying User-Agent. The public tile server is not meant for heavy use. |

## Training data

The multi-task model was also trained on RDD2022, RTK (CC BY 4.0), CrackSeg9k, [turkey-road-sign](https://universe.roboflow.com/turkeyroadsigns/turkey-road-sign) (CC BY 4.0) and [traffic-signs](https://universe.roboflow.com/turkish-traffic-signs/traffic-signs-vhclc-usbun) (public domain).

The YOLO11m model (`Model2_ExpC`) was trained on a merged set from these sources (from `Model2_ExpC/metrics.json`): nrdd2024, pothole_ivcnz, pothole_stulpe, potholes_water_dry, rdd2022, road_anomalies, speedbumps_marked_unmarked, taha_er_dcs and yol_hasar_tespit. **This repository does not record their licenses.** Whoever built the merged set should add each source's link and license here. CC BY sets need attribution, and an NC set would make the YOLO model non-commercial as well.

## Android app (`android/`)

These are built into the APK.

| Component | License |
|---|---|
| [ONNX Runtime](https://github.com/microsoft/onnxruntime) (`onnxruntime-android`) | MIT ([text](licenses/MIT_onnxruntime.txt), [third-party notices](licenses/onnxruntime_ThirdPartyNotices.txt)) |
| AndroidX: CameraX, Activity, Core, ExifInterface | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| [osmdroid](https://github.com/osmdroid/osmdroid) | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| Kotlin standard library | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| Archivo and JetBrains Mono fonts (also used in `pc/`) | SIL OFL 1.1 ([android/licenses/](android/licenses/)) |

## PC demo (`pc/`)

| Component | License |
|---|---|
| [Leaflet](https://leafletjs.com) 1.9.4, vendored in `pc/static/leaflet/` | BSD-2-Clause ([pc/static/leaflet/LICENSE](pc/static/leaflet/LICENSE)) |
| ONNX Runtime (Python) | MIT ([text](licenses/MIT_onnxruntime.txt)) |
| NumPy | BSD-3-Clause ([text](licenses/BSD-3_numpy.txt)) |
| Pillow | MIT-CMU ([text](licenses/MIT-CMU_pillow.txt)) |

## Website (`website/`)

These are installed from npm when the site is built; their license texts come with the packages.

| Component | License |
|---|---|
| Next.js, React, React DOM | MIT |
| Tailwind CSS, tailwind-merge, tw-animate-css, clsx | MIT |
| Base UI (`@base-ui/react`), shadcn | MIT |
| class-variance-authority | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| lucide-react (icons) | ISC |
| `@vercel/analytics` | MIT |
| Archivo and JetBrains Mono fonts, loaded through `next/font/google` | SIL OFL 1.1 ([android/licenses/](android/licenses/)) |

## Backend (`backend/`)

| Component | License |
|---|---|
| Ultralytics | AGPL-3.0 ([text](licenses/AGPL-3.0_ultralytics.txt)) |
| PyTorch | BSD-3-Clause ([text](licenses/BSD-3_pytorch.txt)) |
| torchvision | BSD-3-Clause ([text](licenses/BSD-3_torchvision.txt)) |
| OpenCV (`opencv-python`, pulled in by Ultralytics) | Apache-2.0 for OpenCV ([text](licenses/Apache-2.0.txt)), MIT for the Python packaging ([text](licenses/MIT_opencv-python.txt)) |
| FastAPI | MIT ([text](licenses/MIT_fastapi.txt)) |
| Starlette | BSD-3-Clause ([text](licenses/BSD-3_starlette.txt)) |
| Pydantic | MIT ([text](licenses/MIT_pydantic.txt)) |
| Uvicorn | BSD-3-Clause ([text](licenses/BSD-3_uvicorn.txt)) |
| python-multipart | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| Pillow, NumPy | see the PC demo table |

The Python texts were copied from the installed packages (`backend/.venv`, `.venv`).

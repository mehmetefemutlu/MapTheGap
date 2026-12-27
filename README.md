# MapTheGap

**Crowdsourced road surface mapping and hazard alerts**

MapTheGap is a mobile system under development for assessing road surfaces from everyday trips. It combines smartphone camera footage and GPS to map individual hazards and estimate the condition of road segments. Drivers can explore a shared map and receive audio alerts as they approach previously recorded hazards.

This project is being developed for **CS491 Senior Design Project I** at Bilkent University.

## What the map shows

| Map information | What it tells you |
| --- | --- |
| **Road hazards** | Where individual potholes or bumps were observed. |
| **Surface material** | What a road segment is primarily made of, such as asphalt or gravel. |
| **Surface condition** | How even or damaged a road segment appears based on the available observations. Segments with insufficient evidence are marked as unknown. |

Surface material and condition are recorded separately. A well-maintained gravel road can be in better condition than an asphalt road with repeated potholes.

## Participation modes

- **Contribution mode** samples road-facing camera frames and GPS readings during a trip. The system analyzes the frames and associates observations with an estimated location and timestamp. Optional motion sensor data may provide additional evidence of unevenness.
- **Warning-only mode** uses GPS to show nearby records and play audio alerts as the driver approaches a recorded hazard. The camera stays off in this mode.

## How it works

1. The mobile client collects timestamped camera frames and location readings during a contributing trip.
2. The road analysis component identifies candidate hazards and classifies the visible surface material.
3. Location processing estimates positions for individual hazards and assigns surface observations to road segments.
4. A shared backend combines observations from multiple trips. The mobile app retrieves nearby records for map display and proximity-based warnings.

## Development status

The team has chosen a hybrid design: warnings and instant detection run on the phone, and map updates run on a GPU server. The current prototype has three parts:

- A native Android app that runs the models on the phone with ONNX Runtime. It has camera, video, photo and map screens; the map screen is implemented but not yet tested on a device.
- A desktop demo in the browser, with a choice of three engines: the combined model, YOLO11m only, or the backend server.
- A FastAPI inference service that runs the YOLO11m detector (Model 2) on a GPU or CPU.

Not built yet: uploading trips, the shared map database, segment-level condition, audio alerts and warning-only mode.

## Repository

| Folder | Contents |
| --- | --- |
| [`android/`](android/) | Native Android app (Kotlin): Kamera, Video, Fotoğraf and Harita tabs, in `yolo` and `fusion` variants |
| [`pc/`](pc/) | Desktop browser demo with Birleşik, Yalnız YOLO and Sunucu engines, a GPS map and a session history |
| [`backend/`](backend/) | FastAPI service: `/predict` runs `models/best.pt` (Model 2, YOLO11m), `/health` reports the device |
| [`Model2_ExpC/`](Model2_ExpC/) | Training settings, metrics and test plots of Model 2 (Experiment C) |
| [`website/`](website/) | Source of [mapthegap.vercel.app](https://mapthegap.vercel.app) (Next.js) |
| [`CS491/`](CS491/) | Course deliverables: reports, presentations, meeting minutes and logbooks |
| [`licenses/`](licenses/) | License texts of third-party components |

### Course documents

| Documents | Location |
| --- | --- |
| Personal logbooks | [`CS491/project_logbooks/`](CS491/project_logbooks/) |
| Presentations | [`CS491/presentations/`](CS491/presentations/) |
| Reports | [`CS491/reports/`](CS491/reports/) |
| Meeting minutes | [`CS491/meeting_minutes/`](CS491/meeting_minutes/) |

They are also on the [documents page](https://mapthegap.vercel.app/documents) of the website, which has only the demo presentation from the presentations folder.

## Team

**Bilkent University · Department of Computer Engineering**

- Eylül İdil Yıldız
- Mehmet Efe Mutlu
- Muhammed Devran Yılmaz
- Eser Tekin Tekeli
- Hikmet Şamil Karaş

**Project supervisor** — Ayşegül Dündar Boral

## Licenses

Third-party software, models and data are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The YOLO models are AGPL-3.0 and the multi-task model is for non-commercial use only.

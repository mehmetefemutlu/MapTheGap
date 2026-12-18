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

MapTheGap is in the design and prototyping stage. The first milestone is a baseline for visual hazard detection, followed by surface classification, segment-level condition assessment, and integration with the shared map and audio alerts. Prototype testing will inform how road segments are defined, how condition is reported, and whether inference runs on the phone, on a server, or across both.

## Website

The source of [mapthegap.vercel.app](https://mapthegap.vercel.app) is in [`website/`](website/).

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

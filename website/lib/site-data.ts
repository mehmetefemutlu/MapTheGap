export const project = {
  name: 'MapTheGap',
  tagline: 'Segment-based road-surface quality mapping',
}

export const navLinks = [
  { href: '/summary', label: 'Summary' },
  { href: '/#goal', label: 'Our goal' },
  { href: '/#how-it-works', label: 'How it works' },
  { href: '/#technology', label: 'Technology' },
  { href: '/documents', label: 'Documents' },
  { href: '/#team', label: 'Team' },
  { href: '/#contact', label: 'Contact' },
]

export const pipeline = [
  {
    title: 'Collect road observations',
    description:
      'In contribution mode, sampled road-facing phone images are timestamped and paired with GPS. Motion-sensor data may add useful evidence about roughness.',
  },
  {
    title: 'Analyze the evidence',
    description:
      'Two models read each frame: one finds potholes, cracks, speed bumps, and manhole covers; the other reads the lane, signs, and overall road quality. Surface classification and segment-level condition are the next steps.',
  },
  {
    title: 'Connect observations to the map',
    description:
      'GPS associates a hazard with an estimated point and trip observations with road segments. Location accuracy, coverage, and data recency affect how confidently a segment can be assessed.',
  },
  {
    title: 'Share quality and warnings',
    description:
      'The shared map is designed to distinguish individual hazards, surface material, and overall segment condition. Warning-only use can surface existing records and location-based audio alerts.',
  },
]

export const goals = [
  {
    title: 'Map the whole segment',
    description:
      'Show both point-level potholes or bumps and a broader view of how even and well-maintained each road stretch appears.',
  },
  {
    title: 'Make uncertainty visible',
    description:
      'Keep surface material separate from physical condition, account for observation age and coverage, and mark a segment unassessed when evidence is insufficient.',
  },
  {
    title: 'Make road data useful in context',
    description:
      'Turn regular journeys into shared observations, while helping warning-only users access known hazards without needing to inspect a map while driving.',
  },
]

export const models = [
  {
    role: 'Finds the damage',
    name: 'YOLO11m detector',
    detail:
      'Draws a box and a confidence value for each hazard it finds. Trained on a merged dataset built from nine public sources.',
    outputs: ['Potholes', 'Cracks', 'Speed bumps', 'Manhole covers'],
  },
  {
    role: 'Reads the road around it',
    name: 'Multi-task road model',
    detail:
      'Reads the whole frame in one pass, so each hazard can be judged by whether it lies in the driver\u2019s own lane.',
    outputs: ['Own lane', 'Traffic signs', 'Crack mask', 'Gravel flag', 'Severe-damage flag', 'Quality score'],
  },
]

export const techStack = [
  { name: 'ONNX Runtime', detail: 'Runs both models directly on the phone, with no server or connection needed' },
  { name: 'Android & Kotlin', detail: 'Native app for live camera, video, and photo analysis on Android 8.0 or later' },
  { name: 'FastAPI backend', detail: 'Python service that runs the YOLO11m detector on a GPU or CPU' },
  { name: 'OpenStreetMap', detail: 'Base map for the Android app through osmdroid and for the PC demo through Leaflet' },
  { name: 'GPS & accelerometer', detail: 'Observation location, speed, and vertical impact recorded alongside the camera' },
  { name: 'PostgreSQL & PostGIS', detail: 'Planned shared storage for hazards, road segments, and observation history' },
]

// Output of the PC demo (both models) for one test photo; boxes are [x1, y1, x2, y2] in photo pixels.
export const heroAnalysis: {
  width: number
  height: number
  score: number
  rating: string
  latency: string
  flags: string[]
  detections: { box: [number, number, number, number]; confidence: number; tag: 'above' | 'below' | 'right'; compact?: boolean }[]
} = {
  width: 450,
  height: 338,
  score: 24,
  rating: 'Poor',
  latency: '101 ms',
  flags: ['Gravel / rough surface', 'Severe damage'],
  detections: [
    { box: [0.3, 246.7, 45, 270.8], confidence: 0.69, tag: 'above' },
    { box: [139.8, 200.2, 193.1, 223.6], confidence: 0.64, tag: 'right' },
    { box: [20.2, 203.1, 66.8, 220.6], confidence: 0.58, tag: 'above', compact: true },
    { box: [103.1, 170.5, 160.1, 186], confidence: 0.54, tag: 'above' },
    { box: [112.5, 283.5, 180.5, 336.8], confidence: 0.52, tag: 'above' },
    { box: [31.8, 165.2, 101.8, 191.1], confidence: 0.41, tag: 'above', compact: true },
    { box: [135.3, 187.4, 167.4, 198.2], confidence: 0.41, tag: 'right', compact: true },
    { box: [72.4, 187.9, 124.4, 203.1], confidence: 0.38, tag: 'below', compact: true },
    { box: [344.4, 269.3, 441.6, 326.8], confidence: 0.33, tag: 'above' },
    { box: [21.7, 220.9, 50.2, 232.7], confidence: 0.26, tag: 'right', compact: true },
  ],
}

export const summaryFacts = [
  { label: 'Course', value: 'CS491/2 Senior Design Project, Bilkent University' },
  { label: 'Team', value: 'T2611' },
  { label: 'Supervisor', value: 'Ayşegül Dündar Boral' },
  { label: 'Innovation expert', value: 'Cem Çimenbiçer' },
]

export const summaryAbstract =
  'MapTheGap is a mobile application, under development, that detects road hazards and maps road-surface quality segment by segment. A phone on the windscreen captures road images, GPS, and optional motion data during ordinary journeys. The observations build a shared map of individual hazards and road-segment condition, and drivers who do not contribute camera data can still receive location-based audio warnings before they reach a recorded hazard.'

export const summarySections: { title: string; paragraphs: string[]; points?: string[] }[] = [
  {
    title: 'Problem definition',
    paragraphs: [
      'The condition of a road surface can differ between adjoining stretches and changes over time with deterioration and repair work. A driver usually learns about a pothole, a bump, or a rough section only on reaching it.',
      'Today this information is scattered and often late:',
    ],
    points: [
      'Citizen reporting depends on someone noticing a problem, deciding to report it, and describing its location. In 2023, the Başkent 153 call center in Ankara received more than 3.1 million calls, with asphalt complaints among the prominent issues.',
      'Navigation applications rely on manual reports. Of Waze, Google Maps, Apple Maps, and Yandex Maps, only Waze has a pothole-specific report type, and none was found to assess road quality automatically.',
      'Automated solutions depend on sensor-equipped vehicles, such as robotaxis with lidar and radar, or focus on collecting road-asset information rather than warning drivers.',
    ],
  },
  {
    title: 'Proposed solution',
    paragraphs: [
      'MapTheGap uses the smartphone that drivers already have. It produces three separate outputs: individual hazards with an estimated location, the surface type of a road segment, and the overall condition of that segment. Surface type and condition are kept apart, because a well-maintained gravel road can be in better shape than an asphalt road full of potholes.',
      'The system has two participation modes. In contribution mode, the app records road-facing frames with GPS and motion data, and the observations are analyzed, located, and added to the shared map. In warning-only mode, the camera stays off and the app uses GPS to play audio warnings near recorded hazards.',
      'Warnings are produced on the phone and map updates on a server. At 50 km/h a car covers about 14 m per second, so only 1.5 to 2 seconds remain after a pothole comes into view; a round trip to a server would often arrive too late. Map updates have no such deadline and can use larger models on a GPU.',
    ],
  },
  {
    title: 'Who it is for',
    paragraphs: [
      'Drivers are the primary users: they contribute observations on their regular journeys or use the warnings without a camera. Road authorities such as the General Directorate of Highways (KGM) could use repeated observations to prioritize inspections; this is a hypothesis, as the project has no agreement with KGM.',
    ],
  },
  {
    title: 'Current status',
    paragraphs: ['As of December 2026, the prototype works on a phone and a laptop:'],
    points: [
      'A native Android app in Kotlin that runs the models on the phone with no server, with live camera, video, photo, and map screens. One frame takes about 1.1 to 1.6 seconds on a mid-range phone.',
      'A PC demo in the browser for presentations on a laptop.',
      'A FastAPI backend that runs the YOLO11m detector on a GPU or CPU.',
      'The YOLO11m detector finds potholes, cracks, speed bumps, and manhole covers. On a test split of 5,993 images it reached precision 0.735, recall 0.648, and mAP50 0.691. A second, multi-task model reads the lane, traffic signs, cracks, and an overall road-quality score.',
    ],
  },
  {
    title: 'Next steps',
    paragraphs: ['The remaining work is planned for CS492 in spring 2027:'],
    points: [
      'January to March 2027: an end-to-end version in which a recorded drive is uploaded, processed on a GPU, and shown on the shared map.',
      'Estimating each hazard’s physical location, matching observations to road segments, and computing segment quality scores.',
      'Shared storage, location-based audio warnings, and faster processing on the phone.',
      'April and May 2027: field tests on real roads, including a test set collected in Türkiye.',
    ],
  },
]

export const projectDocuments = [
  {
    group: 'Meeting minutes',
    category: 'Meeting Minutes Report 01',
    title: 'MapTheGap Meeting Minutes Report 01 — Introductory Project Overview Discussion and Explanation Meeting',
    date: 'October 12, 2026',
    dateTime: '2026-10-12',
    summary: 'Initial project overview, team introductions, and discussion of the proposed road-quality mapping direction.',
    format: 'PDF',
    href: '/documents/mapthegap-meeting-minutes-01-october-12-2026.pdf',
  },
  {
    group: 'Meeting minutes',
    category: 'Meeting Minutes Report 02',
    title: 'T2611 Meeting Minutes Report 02 — Progress Review, Draft Specification, Prototype Scope, and KGM Outreach',
    date: 'November 18, 2026',
    dateTime: '2026-11-18',
    summary: 'Progress review covering the draft specification, feasible prototype scope, and next steps for stakeholder outreach.',
    format: 'PDF',
    href: '/documents/mapthegap-meeting-minutes-02-november-18-2026.pdf',
  },
  {
    group: 'Meeting minutes',
    category: 'Meeting Minutes Report 03',
    title: 'T2611 Meeting Minutes Report 03 — Android Prototype, New Models, Final Report, and Demonstration Feedback',
    date: 'December 18, 2026',
    dateTime: '2026-12-18',
    summary: 'Review of the native Android prototype, the combined detection models, and the finalized Analysis and Requirements Report, with instructor feedback for the final demonstration.',
    format: 'PDF',
    href: '/documents/mapthegap-meeting-minutes-03-december-18-2026.pdf',
  },
  {
    group: 'Project documents',
    category: 'Project Information Form',
    title: 'CS491 Project Information Form — MapTheGap',
    date: 'October 13, 2026',
    dateTime: '2026-10-13',
    summary: 'Registers the project with its one-paragraph description, supervisor, innovation expert, project web page, and team members.',
    format: 'PDF',
    href: '/documents/mapthegap-project-information-form-october-13-2026.pdf',
  },
  {
    group: 'Project documents',
    category: 'Innovation Assessment',
    title: 'MapTheGap Innovation Assessment Form',
    date: 'October 22, 2026',
    dateTime: '2026-10-22',
    summary: 'Innovation feedback highlights map reliability and location accuracy as key priorities alongside computer vision.',
    format: 'PDF',
    href: '/documents/mapthegap-innovation-assessment-october-22-2026.pdf',
  },
  {
    group: 'Project documents',
    category: 'Project Specification',
    title: 'T2611 MapTheGap Project Specification Document',
    date: 'November 23, 2026',
    dateTime: '2026-11-23',
    summary: 'Defines the project outputs, system architecture, design requirements, constraints, and evaluation considerations.',
    format: 'PDF',
    href: '/documents/mapthegap-project-specification-november-2026.pdf',
  },
  {
    group: 'Project documents',
    category: 'Analysis & Requirements',
    title: 'T2611 MapTheGap Analysis and Requirement Report',
    date: 'December 18, 2026',
    dateTime: '2026-12-18',
    summary: 'Presents the hybrid architecture, prototype status, model training and test results, requirements, system models, risks, and project plan.',
    format: 'PDF',
    href: '/documents/mapthegap-analysis-requirements-report-december-2026.pdf',
  },
  {
    group: 'Presentations',
    category: 'Demo Presentation',
    title: 'MapTheGap Demo Presentation',
    date: 'December 2026',
    dateTime: '2026-12',
    summary: 'Slides for the CS491 demo: the problem, the solution, who uses it, model results, the live demo, and the next steps.',
    format: 'PDF',
    href: '/documents/mapthegap-demo-presentation-december-2026.pdf',
  },
  {
    group: 'Logbooks',
    category: 'Personal Logbook',
    title: 'Muhammed Devran Yılmaz — CS491 Personal Project Logbook',
    date: 'September 30 – December 21, 2026',
    dateTime: '2026-12-21',
    summary: 'Project website, the multi-task road model, the native Android app and PC demo, and demo preparation.',
    format: 'PDF',
    href: '/documents/mapthegap-logbook-muhammed-devran-yilmaz.pdf',
  },
  {
    group: 'Logbooks',
    category: 'Personal Logbook',
    title: 'Eylül İdil Yıldız — CS491 Personal Project Logbook',
    date: 'September 30 – December 18, 2026',
    dateTime: '2026-12-18',
    summary: 'Innovation expert outreach, project presentations, market research, and the design and first version of the mobile app.',
    format: 'PDF',
    href: '/documents/mapthegap-logbook-eylul-idil-yildiz.pdf',
  },
  {
    group: 'Logbooks',
    category: 'Personal Logbook',
    title: 'Eser Tekin Tekeli — CS491 Personal Project Logbook',
    date: 'August 11 – December 20, 2026',
    dateTime: '2026-12-20',
    summary: 'Dated log of supervisor and instructor meetings, report and minutes submissions, and prototype milestones.',
    format: 'PDF',
    href: '/documents/mapthegap-logbook-eser-tekin-tekeli.pdf',
  },
  {
    group: 'Logbooks',
    category: 'Personal Logbook',
    title: 'Hikmet Şamil Karaş — CS491 Personal Project Logbook',
    date: 'September 30 – December 18, 2026',
    dateTime: '2026-12-18',
    summary: 'Meeting notes and work on the project specification and the analysis and requirements report.',
    format: 'PDF',
    href: '/documents/mapthegap-logbook-hikmet-samil-karas.pdf',
  },
  {
    group: 'Logbooks',
    category: 'Personal Logbook',
    title: 'Mehmet Efe Mutlu — CS491 Personal Project Logbook',
    date: 'September 30 – December 21, 2026',
    dateTime: '2026-12-21',
    summary: 'Purpose, work done, and outcomes of each supervisor, expert, instructor, and team meeting.',
    format: 'PDF',
    href: '/documents/mapthegap-logbook-mehmet-efe-mutlu.pdf',
  },
]

export const team = [
  { name: 'Muhammed Devran Yılmaz', email: 'devran.yilmaz@ug.bilkent.edu.tr' },
  { name: 'İdil Yıldız', email: 'idilyildiz@ug.bilkent.edu.tr' },
  { name: 'Tekin Tekeli', email: 'tekin.tekeli@ug.bilkent.edu.tr' },
  { name: 'Hikmet Şamil Karaş', email: 'samil.karas@ug.bilkent.edu.tr' },
  { name: 'Mehmet Efe Mutlu', email: 'efe.mutlu@ug.bilkent.edu.tr' },
]

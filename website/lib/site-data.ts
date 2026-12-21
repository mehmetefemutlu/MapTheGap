export const project = {
  name: 'MapTheGap',
  tagline: 'Segment-based road-surface quality mapping',
}

export const navLinks = [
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

export type DocumentGroup = 'Meeting minutes' | 'Project documents' | 'Presentations'

export type ProjectDocument = {
  group: DocumentGroup
  category: string
  title: string
  date: string
  dateTime: string
  summary: string
  format: 'PDF'
  href: string
  translation?: { language: string; href: string }
}

export const projectDocuments: ProjectDocument[] = [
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
    category: 'Progress Meeting 1',
    title: 'MapTheGap — Project Introduction and Progress',
    date: 'October 12, 2026',
    dateTime: '2026-10-12',
    summary: 'First instructor meeting: the road-hazard problem, the two user modes, the capture-to-warning pipeline, and how shared observations keep the map current.',
    format: 'PDF',
    href: '/documents/mapthegap-progress-meeting-1-october-12-2026-en.pdf',
    translation: { language: 'Turkish', href: '/documents/mapthegap-progress-meeting-1-october-12-2026-tr.pdf' },
  },
  {
    group: 'Presentations',
    category: 'Project Pitch',
    title: 'MapTheGap — AI-Powered Pothole Detection',
    date: 'October 2026',
    dateTime: '2026-10',
    summary: 'Project pitch for the innovation expert meeting, presenting the problem, the proposed crowdsourced solution, and the system pipeline.',
    format: 'PDF',
    href: '/documents/mapthegap-project-pitch-october-2026-en.pdf',
    translation: { language: 'Turkish', href: '/documents/mapthegap-project-pitch-october-2026-tr.pdf' },
  },
  {
    group: 'Presentations',
    category: 'Progress Meeting 2',
    title: 'MapTheGap — Progress Meeting 2',
    date: 'November 18, 2026',
    dateTime: '2026-11-18',
    summary: 'Work since the first meeting: the innovation assessment, the draft Project Specification, the prototype scope, and outreach to KGM.',
    format: 'PDF',
    href: '/documents/mapthegap-progress-meeting-2-november-18-2026-en.pdf',
    translation: { language: 'Turkish', href: '/documents/mapthegap-progress-meeting-2-november-18-2026-tr.pdf' },
  },
  {
    group: 'Presentations',
    category: 'Progress Meeting 3',
    title: 'MapTheGap — Road Damage Detection and Geolocation Prototype',
    date: 'December 18, 2026',
    dateTime: '2026-12-18',
    summary: 'The Android prototype, the two model approaches, evaluation results, the Analysis and Requirements Report, and the next steps.',
    format: 'PDF',
    href: '/documents/mapthegap-progress-meeting-3-december-18-2026-en.pdf',
    translation: { language: 'Turkish', href: '/documents/mapthegap-progress-meeting-3-december-18-2026-tr.pdf' },
  },
  {
    group: 'Presentations',
    category: 'Demo',
    title: 'MapTheGap — Final Demo Presentation',
    date: 'December 2026',
    dateTime: '2026-12',
    summary: 'The demonstration deck: the four road hazards and quality score, YOLO and fusion modes, the Android and PC demos, and the road to a shared map.',
    format: 'PDF',
    href: '/documents/mapthegap-demo-presentation-december-2026.pdf',
  },
]

export const team = [
  { name: 'Muhammed Devran Yılmaz', email: 'devran.yilmaz@ug.bilkent.edu.tr' },
  { name: 'İdil Yıldız', email: 'idilyildiz@ug.bilkent.edu.tr' },
  { name: 'Tekin Tekeli', email: 'tekin.tekeli@ug.bilkent.edu.tr' },
  { name: 'Hikmet Şamil Karaş', email: 'samil.karas@ug.bilkent.edu.tr' },
  { name: 'Mehmet Efe Mutlu', email: 'efe.mutlu@ug.bilkent.edu.tr' },
]

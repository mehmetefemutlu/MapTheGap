'use strict'
const $ = id => document.getElementById(id)
const C = { good: '#00D294', fair: '#FCBB00', critical: '#DE3D34', primary: '#F9CC21', asphalt: '#171B20', light: '#EBEDEF' }
const MASK = [null, [0, 210, 148, 72], [222, 61, 52, 235], [252, 187, 0, 210]] // 1 şerit, 2 şeritteki çatlak, 3 şerit dışı çatlak
const TEXT = {
  foto: ['Yol fotoğrafı seç', 'JPG, PNG veya WebP. Dosyayı buraya sürükleyip bırakabilirsin.', 'Fotoğraf seç', 'image/jpeg,image/png,image/webp'],
  video: ['Sürüş videosu seç', 'Kareler bu bilgisayarda analiz edilir. Yetişilemeyen kareler atlanır, video gerçek hızında kalır.', 'Video seç', 'video/*'],
  kamera: ['Kamerayı aç', 'Görüntü bu bilgisayardan dışarı çıkmaz.', 'Kamerayı başlat', ''],
}
const video = $('video'), view = $('view'), g = view.getContext('2d'), grab = document.createElement('canvas')
const num = (v, d = 2) => v.toFixed(d).replace('.', ',')
const level = s => s >= 88 ? ['İyi', C.good] : s >= 68 ? ['Orta', C.fair] : ['Kötü', C.critical]

let mode = 'foto', run = 0         // run: her yeni kaynakta artar; eski işin sonucu ekrana yazılmaz
let engine = 'fusion'              // fusion: YOLO11m + çok görevli model, yolo: yalnız Model2_ExpC YOLO11m, sunucu: backend /predict
let photo = null                   // ekrandaki fotoğrafın dosyası: motor değişince yeniden analiz edilir
let turn = 0, redo = false         // turn: videoyu elle döndürme (derece, saat yönü; düğme 90° sola çevirir), görüntüsü yan yatık kaydedilmiş dosyalar için; redo: duraklatılmış kareyi yeniden analiz et
let shown = null                   // {image, result}: ekrandaki kare ve sonucu
let objectUrl = null, stream = null, reset = true, ticks = [], heat = []

// ---- Çizim (telefon uygulamasındaki OverlayRenderer ile aynı kurallar) ----
function overlay(c, r, X, Y, k, u) {
  c.save(); c.beginPath(); c.rect(X, Y, r.w * k, r.h * k); c.clip()
  const m = r.mask, raw = atob(m.data), px = new ImageData(m.w, m.h)
  for (let i = 0; i < raw.length; i++) { const p = MASK[raw.charCodeAt(i)]; if (p) px.data.set(p, i * 4) }
  const mc = document.createElement('canvas'); mc.width = m.w; mc.height = m.h; mc.getContext('2d').putImageData(px, 0, 0)
  const [a, b, d, e] = m.rect; c.imageSmoothingEnabled = true
  c.drawImage(mc, X + a * k, Y + b * k, (d - a) * k, (e - b) * k)

  const at = b => [X + b[0] * k, Y + b[1] * k, (b[2] - b[0]) * k, (b[3] - b[1]) * k]
  const signs = r.signs.filter(s => s.stable && !s.hidden), placed = signs.map(s => at(s.box)), labels = []
  for (const o of r.damages) {
    const q = at(o.box), color = o.cls === 'pothole' ? C.critical : o.cls === 'manhole' ? C.light : C.fair, strong = o.ego || r.strong
    if (strong) { c.fillStyle = color + '2E'; c.fillRect(...q) }
    c.strokeStyle = strong ? color : color + '96'; c.lineWidth = u * (strong ? 3 : 1.5); c.strokeRect(...q)
    labels.push([q, `${o.name} ${num(o.conf)}${o.ego ? ' · şeridinde' : ''}`, color, o.cls === 'pothole' ? '#fff' : C.asphalt])
  }
  for (const s of signs) {
    const q = at(s.box)
    c.strokeStyle = C.primary; c.lineWidth = 2 * u; c.beginPath(); c.roundRect(...q, 3 * u); c.stroke()
    labels.push([q, `${s.name} ${num(s.prob)}`, C.asphalt + 'E6', C.light, C.primary])
  }
  c.font = `700 ${13 * u}px Archivo`; c.textBaseline = 'middle'
  for (const [q, t, bg, fg, edge] of labels) {
    const w = c.measureText(t).width + 12 * u, h = 21 * u, mid = q[1] + q[3] / 2 - h / 2
    const fit = (x, y) => [Math.max(X, Math.min(x, X + r.w * k - w)), Math.max(Y, Math.min(y, Y + r.h * k - h)), w, h]
    const spots = [fit(q[0], q[1] - h - u), fit(q[0] + q[2] + u, mid), fit(q[0] - w - u, mid), fit(q[0], q[1] + q[3] + u)]
    const hit = (a, b) => a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3]
    const s = spots.find(s => !placed.some(p => hit(p, s))) || spots[0]
    placed.push(s)
    c.fillStyle = bg; c.beginPath(); c.roundRect(...s, 5 * u); c.fill()
    if (edge) { c.strokeStyle = edge; c.lineWidth = u; c.stroke() }
    c.fillStyle = fg; c.fillText(t, s[0] + 6 * u, s[1] + h / 2 + u * .5)
  }
  c.restore()
}

function paint() {
  const d = devicePixelRatio || 1, W = view.width = Math.round(view.clientWidth * d), H = view.height = Math.round(view.clientHeight * d)
  if (!shown) return
  const { image, result: r } = shown, k = Math.min(W / r.w, H / r.h), X = (W - r.w * k) / 2, Y = (H - r.h * k) / 2
  g.drawImage(image, X, Y, r.w * k, r.h * k)
  overlay(g, r, X, Y, k, d)
}

// ---- Panel ----
function rows(list, items, empty) {
  list.replaceChildren(...(items.length ? items : [null]).map(it => {
    const li = document.createElement('li')
    if (!it) { li.className = 'none'; li.textContent = empty; return li }
    const left = document.createElement('div'), b = document.createElement('b'), s = document.createElement('small'), p = document.createElement('span')
    b.textContent = it[0]; s.textContent = it[1]; p.textContent = `%${Math.round(it[2] * 100)}`
    left.append(b, s); li.append(left, p); return li
  }))
}

/** Hasar satırının alt yazısı: yalnız YOLO'da şerit bilgisi yoktur. */
function where(r, d) {
  if (r.mode === 'yolo') return 'YOLO11m'
  if (r.mode === 'sunucu') return 'sunucu · ' + (r.server?.model || 'YOLO')
  return d.ego ? 'kendi şeridinde' : 'şerit dışında'
}

function panel(r, fps) {
  const fusion = engine === 'fusion'
  $('flags').hidden = $('signBlock').hidden = !fusion
  $('legend').hidden = !fusion || mode === 'harita'
  $('yoloNote').hidden = fusion
  $('yoloNote').textContent = engine === 'sunucu'
    ? 'Sunucu: görüntü backend/ /predict ucuna gider (Model2_ExpC). Kalite kutulardan hesaplanır; şerit ve levha yok.'
    : 'Yalnız YOLO11m: kalite kutulardan hesaplanır, birleşik puanla karşılaştırılamaz. Şerit ve levha yok.'
  const [name, color] = r ? level(r.score) : ['Görüntü bekleniyor', C.light]
  $('score').textContent = r ? r.score : '–'; $('level').textContent = name; $('level').style.color = color
  $('bar').style.width = (r ? r.score : 0) + '%'; $('bar').style.background = color
  $('ms').textContent = r ? Math.round(r.ms) + ' ms' : '– ms'; $('fps').textContent = !r ? '' : fps == null ? 'tek kare' : fps ? num(fps, 1) + ' FPS' : '– FPS'
  const f = r?.flags || {}
  $('fCrack').textContent = 'Çatlak' + (f.has_cracks && r.crack_ratio != null ? ` %${num(100 * r.crack_ratio, 1)}` : '')
  $('fCrack').className = f.has_cracks ? 'on' : ''; $('fGravel').className = f.has_gravel ? 'on' : ''; $('fSevere').className = f.has_severe_damage ? 'on' : ''
  const signs = (r?.signs || []).filter(s => s.stable && !s.hidden), wait = r ? 'Eşiği geçen tespit yok' : '–'
  $('nDamage').textContent = r ? '· ' + r.damages.length : ''; $('nSign').textContent = r ? '· ' + signs.length : ''
  rows($('damages'), (r?.damages || []).map(d => [d.name, where(r, d), d.conf]), wait)
  rows($('signs'), signs.map(s => [s.name, `tespit %${Math.round(s.det * 100)}`, s.prob]), wait)
  $('save').disabled = !r
}

const note = t => { $('note').textContent = t || '' }

async function analyse(blob, query) {
  let res
  try { res = await fetch('/api/analiz?' + new URLSearchParams({ ...query, motor: engine }), { method: 'POST', body: blob }) }
  catch { throw Error('Program kapanmış görünüyor. Terminalde yeniden başlat.') }
  const j = await res.json()
  if (!res.ok) throw Error(j.error)
  return j
}

function show(image, result, fps) { shown = { image, result }; $('empty').hidden = true; panel(result, fps); paint() }

// ---- Kaynaklar ----
function stop() {
  run++; reset = true; ticks = []; heat = []; shown = null
  video.pause(); video.srcObject = null; video.removeAttribute('src'); video.load()
  stream?.getTracks().forEach(t => t.stop()); stream = null
  if (objectUrl) URL.revokeObjectURL(objectUrl)
  objectUrl = null
}

function select(m) {
  stop(); mode = m; photo = null; note()
  for (const b of document.querySelectorAll('#sources button')) b.setAttribute('aria-selected', b.dataset.mode === m)
  showMap(m === 'harita')
  if (m === 'harita') { $('empty').hidden = true; $('player').hidden = $('cams').hidden = $('change').hidden = $('save').hidden = true; return }
  const [title, text, pick, accept] = TEXT[m]
  $('emptyTitle').textContent = title; $('emptyText').textContent = text; $('pick').textContent = pick; $('file').accept = accept
  $('empty').hidden = false; $('player').hidden = $('cams').hidden = $('change').hidden = true; $('save').hidden = false
  $('samples').replaceChildren(...(samples[m] || []).map(s => {
    const b = document.createElement('button'); b.textContent = s.name.replace(/\.\w+$/, '').replaceAll('_', ' ')
    b.onclick = async () => m === 'video' ? openVideo(s.url) : openPhoto(await (await fetch(s.url)).blob())
    return b
  }))
  panel(null); paint()
}

async function openPhoto(blob) {
  stop(); photo = blob; const id = run; note('Analiz ediliyor…'); $('change').hidden = false; $('change').textContent = 'Başka fotoğraf'
  try {
    const [r, image] = await Promise.all([analyse(blob, { mod: 'foto' }), createImageBitmap(blob).catch(() => { throw Error('Bu dosya bir görüntü olarak açılamadı') })])
    if (id !== run) return
    note(); show(image, r, null); record(image, r, blob.name || 'Fotoğraf', true)
  } catch (e) { if (id === run) fail(e.message) }
}

function fail(message) { $('empty').hidden = false; $('player').hidden = $('cams').hidden = $('change').hidden = true; panel(null); paint(); note(message) }

function openVideo(url) {
  stop(); const id = run
  $('change').hidden = false; $('change').textContent = 'Başka video'; $('player').hidden = false; $('empty').hidden = true; note('Video açılıyor…')
  video.onerror = () => { if (id === run && video.hasAttribute('src')) { stop(); fail('Tarayıcı bu videoyu açamadı. MP4 (H.264) deneyebilirsin.') } }
  turn = 0
  video.onloadeddata = () => { if (id !== run) return; note(); video.play().catch(() => {}); loop(id) }
  video.src = url
}
const openVideoFile = f => { const u = URL.createObjectURL(f); openVideo(u); objectUrl = u }

async function openCamera(device) {
  stop(); const id = run; note('Kamera açılıyor…')
  try {
    const s = await navigator.mediaDevices.getUserMedia({ video: { width: { ideal: 1280 }, height: { ideal: 720 }, ...(device ? { deviceId: { exact: device } } : { facingMode: 'environment' }) } })
    if (id !== run) return s.getTracks().forEach(t => t.stop())
    stream = s; video.srcObject = s; await video.play()
    const cams = (await navigator.mediaDevices.enumerateDevices()).filter(d => d.kind === 'videoinput')
    $('cams').replaceChildren(...cams.map((d, i) => new Option(d.label || `Kamera ${i + 1}`, d.deviceId)))
    $('cams').value = s.getVideoTracks()[0].getSettings().deviceId
    $('cams').hidden = cams.length < 2; $('change').hidden = false; $('change').textContent = 'Kamerayı kapat'
    $('empty').hidden = true; note(); loop(id)
  } catch (e) {
    if (id !== run) return
    stop(); fail(e.name === 'NotAllowedError' ? 'Kamera izni verilmedi. Adres çubuğundaki kamera simgesinden izin verebilirsin.' : e.name === 'NotFoundError' ? 'Kamera bulunamadı.' : e.name === 'NotReadableError' ? 'Kamera başka bir programda açık olabilir.' : 'Kamera açılamadı: ' + e.message)
  }
}

const upright = document.createElement('canvas')
/** Oynayan karenin dik hâli. Firefox'ta createImageBitmap(video) videonun döndürme etiketini uygulamıyor (dikey telefon
 *  videosu modele yan yatık gidiyordu), drawImage uyguluyor. Elle döndürme (turn) de burada eklenir. */
function uprightFrame() {
  const w = video.videoWidth, h = video.videoHeight, a = mode === 'video' ? turn : 0, side = a % 180 !== 0
  upright.width = side ? h : w; upright.height = side ? w : h
  const c = upright.getContext('2d')
  c.translate(upright.width / 2, upright.height / 2); c.rotate(a * Math.PI / 180); c.drawImage(video, -w / 2, -h / 2, w, h)
  return createImageBitmap(upright)
}

/** Oynayan kaynaktan kare alır, sonucu o karenin üstüne çizer: kutular görüntünün gerisinde kalmaz. */
async function loop(id) {
  let last = -1
  while (id === run) {
    const t = video.currentTime
    if (video.readyState < 2 || video.seeking || (mode === 'video' && t === last && !redo)) { await new Promise(r => setTimeout(r, 15)); continue }
    last = t; redo = false
    const image = await uprightFrame() // ekranda tam çözünürlük; modele küçüğü gider (ağ girdisi 640x384)
    const k = Math.min(1, 800 / Math.max(image.width, image.height)), c = grab.getContext('2d')
    grab.width = Math.round(image.width * k); grab.height = Math.round(image.height * k)
    c.imageSmoothingQuality = 'high'; c.drawImage(image, 0, 0, grab.width, grab.height)
    const blob = await new Promise(r => grab.toBlob(r, 'image/jpeg', .92))
    const query = { ts: mode === 'video' ? t * 1000 : performance.now() }
    if (reset) { query.sifirla = 1; reset = false }
    let r
    try { r = await analyse(blob, query) } catch (e) { if (id === run) { stop(); fail(e.message) } return }
    if (id !== run) return
    const now = performance.now(); ticks.push(now); while (ticks.length > 2 && now - ticks[0] > 1500) ticks.shift()
    if (!records.some(h => h.image === shown?.image)) shown?.image.close?.() // geçmişteki kare kapatılmaz
    show(image, r, ticks.length > 1 ? (ticks.length - 1) * 1000 / (now - ticks[0]) : 0)
    record(image, r, mode === 'video' ? `Video ${clock(t)}` : 'Kamera', false)
    if (mode === 'video') { heat.push([t, r.score]); drawHeat() }
  }
}

// ---- GPS, harita ve oturum geçmişi (eski Expo uygulamasının Road map ve History sekmeleri) ----
const START = [39.9334, 32.8597], FRESH_MS = 60000, LIVE_EVERY_MS = 3000, MAX_HISTORY = 200
let gps = null, gpsError = null                 // gps: {lat, lon, acc, speed (km/s veya null), at}; masaüstünde konum değişmedikçe yenisi gelmez, eşik bu yüzden 60 sn
let lmap = null, me = null, meRing = null, hazards = null, centered = false
const records = []                              // {id, at, name, image, result, gps, marker}
let lastLive = 0

const fix = () => gps && Date.now() - gps.at < FRESH_MS ? { lat: gps.lat, lon: gps.lon, acc: gps.acc } : null

function watchGps() {
  if (!navigator.geolocation) { gpsError = 'Bu tarayıcı konum vermiyor.'; return gpsPanel() }
  navigator.geolocation.watchPosition(p => {
    const c = p.coords
    gps = { lat: c.latitude, lon: c.longitude, acc: c.accuracy, speed: c.speed != null && c.speed >= 0 ? c.speed * 3.6 : null, at: Date.now() }
    gpsError = null; gpsPanel(); drawMe()
  }, e => {
    gpsError = e.code === e.PERMISSION_DENIED ? 'Konum izni verilmedi. Adres çubuğundaki konum simgesinden izin verebilirsin.' : 'Konum alınamadı: ' + e.message
    gpsPanel()
  }, { enableHighAccuracy: true, maximumAge: 0, timeout: 15000 })
}

function gpsPanel() {
  const live = fix()
  $('gpsState').textContent = gpsError ? 'Konum yok' : live ? 'Konum açık' : 'Konum aranıyor…'
  $('gpsState').style.color = gpsError ? C.critical : live ? C.good : C.light
  $('gLat').textContent = gps ? gps.lat.toFixed(6) : '–'
  $('gLon').textContent = gps ? gps.lon.toFixed(6) : '–'
  $('gSpeed').textContent = gps?.speed != null ? num(gps.speed, 1) + ' km/s' : '–'
  $('gAcc').textContent = gps ? num(gps.acc, 1) + ' m' : '–'
  $('gpsError').textContent = gpsError || ''
  $('locate').disabled = !gps
}

function ensureMap() {
  if (lmap || typeof L === 'undefined') return
  lmap = L.map('map', { zoomControl: true }).setView(START, 13)
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19, attribution: '&copy; OpenStreetMap katkıcıları' }).addTo(lmap)
  hazards = L.layerGroup().addTo(lmap)
  for (const h of records) addMarker(h)
  drawMe()
}

function drawMe() {
  if (!lmap || !gps) return
  const p = [gps.lat, gps.lon]
  if (!me) {
    meRing = L.circle(p, { radius: gps.acc || 0, color: '#2563eb', weight: 1, fillOpacity: .15 }).addTo(lmap)
    me = L.circleMarker(p, { radius: 9, color: '#fff', weight: 3, fillColor: '#2563eb', fillOpacity: 1 }).addTo(lmap).bindTooltip('Konumun')
  } else { me.setLatLng(p); meRing.setLatLng(p).setRadius(gps.acc || 0) }
  if (!centered) { lmap.setView(p, 17); centered = true }
}

function showMap(on) {
  $('view').hidden = on; $('map').hidden = $('locate').hidden = !on
  $('gpsPanel').hidden = $('historyCard').hidden = !on
  $('resultHud').hidden = $('lists').hidden = on
  if (on) { $('legend').hidden = true; ensureMap(); setTimeout(() => lmap?.invalidateSize(), 0); gpsPanel() }
}

/** En kötü hasara göre işaret rengi: çukur kırmızı, çatlak sarı, yalnız kasis/rögar veya hasarsız yeşil. */
const markColor = r => r.damages.some(d => d.cls === 'pothole') ? C.critical : r.damages.some(d => d.cls === 'crack') ? C.fair : C.good
const summary = r => r.damages.length ? r.damages.map(d => d.name).join(', ') : 'Hasar yok'

function addMarker(h) {
  if (!hazards || !h.gps) return
  h.marker = L.circleMarker([h.gps.lat, h.gps.lon], { radius: 8, color: C.asphalt, weight: 2, fillColor: markColor(h.result), fillOpacity: .9 })
    .bindPopup(`<b>${h.name}</b><br>${summary(h.result)}<br>Kalite ${h.result.score} · ${new Date(h.at).toLocaleTimeString('tr-TR')}`)
    .addTo(hazards)
}

/** Fotoğraflar hep kaydedilir; video ve kamerada yalnız konumlu ve hasarlı kareler, en çok 3 saniyede bir. */
function record(image, result, name, still) {
  const here = fix()
  if (!still) {
    if (!here || !result.damages.length || Date.now() - lastLive < LIVE_EVERY_MS) return
    lastLive = Date.now()
  }
  const h = { id: Date.now() + Math.random(), at: Date.now(), name, image, result, gps: here }
  records.unshift(h); addMarker(h)
  while (records.length > MAX_HISTORY) { const old = records.pop(); old.marker?.remove(); if (old.image !== shown?.image) old.image.close?.() }
  drawHistory()
}

function thumb(image) {
  const c = document.createElement('canvas'), k = 128 / Math.max(image.width, image.height)
  c.width = Math.round(image.width * k); c.height = Math.round(image.height * k)
  c.getContext('2d').drawImage(image, 0, 0, c.width, c.height)
  const img = new Image(); img.alt = ''; img.src = c.toDataURL('image/jpeg', .7); return img
}

function drawHistory() {
  $('nHistory').textContent = '· ' + records.length; $('clearHistory').disabled = !records.length
  $('history').replaceChildren(...(records.length ? records : [null]).map(h => {
    const li = document.createElement('li')
    if (!h) { li.className = 'none'; li.textContent = 'Henüz analiz yok.'; return li }
    h.thumb ||= thumb(h.image)
    const left = document.createElement('div'), b = document.createElement('b'), s = document.createElement('small'), p = document.createElement('span')
    b.textContent = h.name
    s.textContent = `${new Date(h.at).toLocaleTimeString('tr-TR')} · ${summary(h.result)}${h.gps ? '' : ' · konum yok'}`
    p.textContent = h.result.score; p.style.color = level(h.result.score)[1]
    left.append(b, s); li.append(h.thumb, left, p)
    li.onclick = () => openRecord(h)
    return li
  }))
}

/** Kaydı açar: konumluysa haritada gösterir, değilse fotoğraf sekmesinde sonucuyla birlikte. */
function openRecord(h) {
  if (h.gps && lmap && mode === 'harita') { lmap.setView([h.gps.lat, h.gps.lon], 18); h.marker?.openPopup(); return }
  select('foto'); $('change').hidden = false; $('change').textContent = 'Başka fotoğraf'
  show(h.image, h.result, null)
}

$('locate').onclick = () => gps && lmap?.setView([gps.lat, gps.lon], 17)
$('clearHistory').onclick = () => {
  for (const h of records.splice(0)) { h.marker?.remove(); if (h.image !== shown?.image) h.image.close?.() }
  drawHistory()
}

// ---- Video denetimi ----
const clock = s => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`
function drawHeat() {
  const h = $('heat'), c = h.getContext('2d'), D = video.duration || 1
  h.width = h.clientWidth
  for (const [t, s] of heat) { c.fillStyle = level(s)[1]; c.fillRect(Math.floor(t / D * h.width), 0, Math.max(2, h.width / D * .15), 8) }
}
function progress() {
  const D = video.duration || 0
  if (!$('seek').matches(':active')) $('seek').value = D ? video.currentTime / D * 1000 : 0
  $('time').textContent = `${clock(video.currentTime)} / ${clock(D)}`; $('play').textContent = video.paused ? 'Oynat' : 'Duraklat'
}
for (const e of ['timeupdate', 'play', 'pause', 'ended', 'loadedmetadata', 'seeked']) video.addEventListener(e, () => mode === 'video' && progress())
video.addEventListener('seeking', () => { reset = true; ticks = [] })
video.addEventListener('pause', () => { ticks = [] })
const toggle = () => video.paused ? video.play().catch(() => {}) : video.pause()
$('play').onclick = toggle
/** Döndürmeden önceki puanlar yan yatık görüntüden geldiği için şerit grafiği silinir. */
$('turn').onclick = () => { turn = (turn + 270) % 360; reset = true; ticks = []; heat = []; drawHeat(); redo = true }
$('seek').oninput = e => { if (video.duration) video.currentTime = e.target.value / 1000 * video.duration }

// ---- Düğmeler ----
const open = f => {
  if (!f) return
  const m = f.type.startsWith('video/') ? 'video' : f.type.startsWith('image/') ? 'foto' : null
  if (!m) return note('Bu dosya türü desteklenmiyor. Fotoğraf veya video seç.')
  if (m !== mode) select(m)
  m === 'video' ? openVideoFile(f) : openPhoto(f)
}
$('pick').onclick = () => mode === 'kamera' ? openCamera() : $('file').click()
$('change').onclick = () => select(mode)
$('file').onchange = e => { open(e.target.files[0]); e.target.value = '' }
$('cams').onchange = e => openCamera(e.target.value)
$('full').onclick = () => document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen()
document.addEventListener('fullscreenchange', () => { $('full').textContent = document.fullscreenElement ? 'Tam ekrandan çık' : 'Tam ekran' })
$('save').onclick = () => {
  const { image, result: r } = shown, c = document.createElement('canvas'), k = image.width / r.w; c.width = image.width; c.height = Math.round(r.h * k)
  const x = c.getContext('2d'); x.drawImage(image, 0, 0, c.width, c.height); overlay(x, r, 0, 0, k, Math.max(c.width, c.height) / 1100)
  c.toBlob(b => { const a = document.createElement('a'); a.href = URL.createObjectURL(b); a.download = `mapthegap_${Date.now()}.png`; a.click(); setTimeout(() => URL.revokeObjectURL(a.href), 5000) })
}
document.querySelectorAll('#sources button').forEach(b => b.onclick = () => select(b.dataset.mode))

/** Motor değişince fotoğraf yeniden analiz edilir; video ve kamerada sonraki kareler yeni motora gider. İki motorun puanı karşılaştırılamaz, şerit grafiği silinir. */
function setEngine(e) {
  engine = e
  for (const b of document.querySelectorAll('#engines button')) b.setAttribute('aria-checked', b.dataset.engine === e)
  if (photo && mode === 'foto') return openPhoto(photo)
  reset = true; ticks = []; heat = []; if (mode === 'video') drawHeat()
  panel(shown?.result.mode === e ? shown.result : null) // video ve kamerada yeni motorun ilk karesi gelene kadar
  if (e === 'sunucu') void checkServer()
}

/** Sunucu motoru seçilince backend'e ulaşılıp ulaşılmadığı hemen söylenir; analiz anında da hata mesajı gelir. */
async function checkServer() {
  try {
    const s = await (await fetch('/api/sunucu')).json()
    if (engine === 'sunucu') note(s.ulasilabilir ? '' : `Sunucuya ulaşılamıyor (${s.url}). Backend'i başlat: cd backend && .venv/Scripts/python -m uvicorn main:app --port 8000`)
  } catch { /* PC sunucusu kapalıysa analiz sırasında zaten söylenir */ }
}
document.querySelectorAll('#engines button').forEach(b => b.onclick = () => b.dataset.engine !== engine && setEngine(b.dataset.engine))
document.addEventListener('keydown', e => {
  if (mode !== 'video' || $('player').hidden || /BUTTON|INPUT|SELECT/.test(e.target.tagName)) return
  if (e.code === 'Space') { e.preventDefault(); toggle() }
  if (e.code === 'ArrowLeft') video.currentTime -= 5
  if (e.code === 'ArrowRight') video.currentTime += 5
})
let depth = 0
addEventListener('dragenter', () => { depth++; document.body.classList.add('drag') })
addEventListener('dragleave', () => { if (!--depth) document.body.classList.remove('drag') })
addEventListener('dragover', e => e.preventDefault())
addEventListener('drop', e => { e.preventDefault(); depth = 0; document.body.classList.remove('drag'); open(e.dataTransfer.files[0]) })
new ResizeObserver(() => { paint(); if (heat.length) drawHeat() }).observe(view)

let samples = {}
fetch('/api/durum').then(r => r.json()).then(d => { samples = { foto: d.ornekler.foto, video: d.ornekler.video }; if (d.varsayilan) engine = d.varsayilan }).catch(() => {})
  .finally(() => document.fonts.ready.then(() => { setEngine(engine); select('foto'); drawHistory(); watchGps() }))

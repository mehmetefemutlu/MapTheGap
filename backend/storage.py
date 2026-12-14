"""Geolocated pothole storage backed by SQLite.

Each row is one physical pothole. Reports that land within MERGE_RADIUS_M of an
existing pothole are merged into it (position averaged, observation count
incremented) so repeated trips over the same hazard don't create duplicates.
"""
import math, os, sqlite3, threading, time
from pathlib import Path

# Choose the database with the MAPTHEGAP_DB environment variable, `python main.py --db PATH`, or init(path).
DB_PATH = Path(os.environ.get('MAPTHEGAP_DB') or Path(__file__).parent / 'data' / 'mapthegap.db').expanduser().resolve()
MERGE_RADIUS_M = float(os.environ.get('MAPTHEGAP_MERGE_RADIUS_M', 8))
EARTH_RADIUS_M = 6371008.8

_lock = threading.Lock()
_conn = None

SCHEMA = '''
CREATE TABLE IF NOT EXISTS potholes (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    latitude         REAL    NOT NULL,
    longitude        REAL    NOT NULL,
    accuracy_m       REAL,
    confidence       REAL    NOT NULL,
    observations     INTEGER NOT NULL DEFAULT 1,
    first_seen       REAL    NOT NULL,
    last_seen        REAL    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_potholes_lat_lon ON potholes(latitude, longitude);
'''


def _db():
    global _conn
    if _conn is None:
        DB_PATH.parent.mkdir(parents=True, exist_ok=True)
        _conn = sqlite3.connect(str(DB_PATH), check_same_thread=False)
        _conn.row_factory = sqlite3.Row
        _conn.execute('PRAGMA journal_mode=WAL')
        _conn.executescript(SCHEMA)
    return _conn


def init(path=None):
    """Open the database, creating the file and schema if needed.

    path overrides MAPTHEGAP_DB; a connection to a previously chosen file is closed first.
    """
    global DB_PATH, _conn
    with _lock:
        if path is not None:
            new = Path(path).expanduser().resolve()
            if _conn is not None and new != DB_PATH:
                _conn.close()
                _conn = None
            DB_PATH = new
        _db()
    return DB_PATH


def haversine_m(lat1, lon1, lat2, lon2):
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp, dl = p2 - p1, math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * EARTH_RADIUS_M * math.asin(min(1.0, math.sqrt(a)))


def _bbox(lat, lon, radius_m):
    """Bounding box (degrees) that contains the circle; used as an index prefilter."""
    dlat = math.degrees(radius_m / EARTH_RADIUS_M)
    coslat = max(math.cos(math.radians(lat)), 1e-6)
    dlon = min(180.0, math.degrees(radius_m / (EARTH_RADIUS_M * coslat)))
    return lat - dlat, lat + dlat, lon - dlon, lon + dlon


def _candidates(db, lat, lon, radius_m):
    s, n, w, e = _bbox(lat, lon, radius_m)
    if w < -180 or e > 180:  # circle crosses the antimeridian: skip the longitude prefilter
        rows = db.execute('SELECT * FROM potholes WHERE latitude BETWEEN ? AND ?', (s, n)).fetchall()
    else:
        rows = db.execute('SELECT * FROM potholes WHERE latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?',
                          (s, n, w, e)).fetchall()
    out = []
    for r in rows:
        d = haversine_m(lat, lon, r['latitude'], r['longitude'])
        if d <= radius_m:
            out.append((d, r))
    out.sort(key=lambda t: t[0])
    return out


def _to_dict(row, distance_m=None):
    d = dict(row)
    if distance_m is not None:
        d['distance_m'] = round(distance_m, 2)
    return d


def record_pothole(latitude, longitude, confidence, accuracy_m=None, timestamp=None):
    """Store a pothole observation, merging it into a nearby existing pothole if any.

    Returns (pothole_dict, created: bool).
    """
    ts = time.time() if timestamp is None else float(timestamp)
    with _lock:
        db = _db()
        near = _candidates(db, latitude, longitude, MERGE_RADIUS_M)
        with db:
            if near:
                _, r = near[0]
                n = r['observations']
                lat = (r['latitude'] * n + latitude) / (n + 1)
                lon = (r['longitude'] * n + longitude) / (n + 1)
                acc = r['accuracy_m'] if accuracy_m is None else (
                    accuracy_m if r['accuracy_m'] is None else min(r['accuracy_m'], accuracy_m))
                db.execute('''UPDATE potholes SET latitude=?, longitude=?, accuracy_m=?, confidence=MAX(confidence, ?),
                              observations=observations+1, first_seen=MIN(first_seen, ?), last_seen=MAX(last_seen, ?)
                              WHERE id=?''', (lat, lon, acc, confidence, ts, ts, r['id']))
                pid, created = r['id'], False
            else:
                cur = db.execute('''INSERT INTO potholes (latitude, longitude, accuracy_m, confidence, first_seen, last_seen)
                                    VALUES (?, ?, ?, ?, ?, ?)''', (latitude, longitude, accuracy_m, confidence, ts, ts))
                pid, created = cur.lastrowid, True
        row = db.execute('SELECT * FROM potholes WHERE id=?', (pid,)).fetchone()
    return _to_dict(row), created


def nearby(latitude, longitude, radius_m, limit=500):
    with _lock:
        return [_to_dict(r, d) for d, r in _candidates(_db(), latitude, longitude, radius_m)[:limit]]


def in_bbox(south, west, north, east, limit=1000):
    with _lock:
        db = _db()
        if west <= east:
            q = 'SELECT * FROM potholes WHERE latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ? LIMIT ?'
            rows = db.execute(q, (south, north, west, east, limit)).fetchall()
        else:  # box crosses the antimeridian
            q = 'SELECT * FROM potholes WHERE latitude BETWEEN ? AND ? AND (longitude >= ? OR longitude <= ?) LIMIT ?'
            rows = db.execute(q, (south, north, west, east, limit)).fetchall()
        return [_to_dict(r) for r in rows]


def get(pothole_id):
    with _lock:
        r = _db().execute('SELECT * FROM potholes WHERE id=?', (pothole_id,)).fetchone()
    return _to_dict(r) if r else None


def delete(pothole_id):
    with _lock:
        db = _db()
        with db:
            return db.execute('DELETE FROM potholes WHERE id=?', (pothole_id,)).rowcount > 0

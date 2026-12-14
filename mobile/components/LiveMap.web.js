
import React, { useEffect, useRef } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import useGPS from './useGPS';

export default function LiveMap() {
  const mapContainer = useRef(null);
  const map = useRef(null);
  const marker = useRef(null);
  const circle = useRef(null);

  const { location, error, isTracking } = useGPS();

  useEffect(() => {
    map.current = L.map(mapContainer.current)
      .setView([39.9334, 32.8597], 13);

    L.tileLayer(
      'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
      {
        attribution: '&copy; OpenStreetMap contributors',
        maxZoom: 19,
      }
    ).addTo(map.current);

    return () => {
      map.current?.remove();
      map.current = null;
      marker.current = null;
      circle.current = null;
    };
  }, []);

  useEffect(() => {
    if (!location || !map.current) return;

    const position = [
      location.latitude,
      location.longitude,
    ];

    if (!marker.current) {
      marker.current = L.circleMarker(position, {
        radius: 9,
        color: '#ffffff',
        weight: 3,
        fillColor: '#2563eb',
        fillOpacity: 1,
      }).addTo(map.current);

      circle.current = L.circle(position, {
        radius: location.accuracy ?? 0,
        color: '#2563eb',
        fillOpacity: 0.15,
        weight: 1,
      }).addTo(map.current);

      map.current.setView(position, 17);
    } else {
      marker.current.setLatLng(position);
      circle.current.setLatLng(position);
      circle.current.setRadius(location.accuracy ?? 0);
    }
  }, [location]);

  function centerLocation() {
    if (!location || !map.current) return;

    map.current.setView(
      [location.latitude, location.longitude],
      17
    );
  }

  return (
    <div style={styles.container}>
      <div style={styles.header}>
        <h2>Live Road Map</h2>

        <span style={{
          color: isTracking ? '#16a34a' : '#64748b',
        }}>
          {error
            ? 'GPS Unavailable'
            : isTracking
              ? 'GPS Active'
              : 'Locating...'}
        </span>
      </div>

      <div style={styles.mapWrapper}>
        <div ref={mapContainer} style={styles.map} />

        <button
          onClick={centerLocation}
          disabled={!location}
          style={styles.button}
        >
          My Location
        </button>
      </div>

      {error && <p style={{ color: '#dc2626' }}>{error}</p>}

      <div style={styles.info}>
        <div>
          <small>Latitude</small>
          <h3>{location?.latitude.toFixed(6) ?? '--'}</h3>
        </div>

        <div>
          <small>Longitude</small>
          <h3>{location?.longitude.toFixed(6) ?? '--'}</h3>
        </div>

        <div>
          <small>Speed</small>
          <h3>
            {location?.speed != null && location.speed >= 0
              ? `${(location.speed * 3.6).toFixed(1)} km/h`
              : '--'}
          </h3>
        </div>

        <div>
          <small>GPS Accuracy</small>
          <h3>
            {location?.accuracy != null
              ? `${location.accuracy.toFixed(1)} m`
              : '--'}
          </h3>
        </div>
      </div>
    </div>
  );
}

const styles = {
  container: {
    padding: 16,
    fontFamily: 'Arial, sans-serif',
    color: '#1e293b',
  },
  header: {
    display: 'flex',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  mapWrapper: {
    position: 'relative',
  },
  map: {
    width: '100%',
    height: 420,
    borderRadius: 16,
  },
  button: {
    position: 'absolute',
    bottom: 24,
    right: 12,
    zIndex: 1000,
    background: '#2563eb',
    color: '#ffffff',
    padding: '12px 16px',
    border: 'none',
    borderRadius: 8,
    cursor: 'pointer',
  },
  info: {
    display: 'grid',
    gridTemplateColumns: '1fr 1fr',
    gap: 16,
    padding: 16,
    marginTop: 16,
    background: '#f1f5f9',
    borderRadius: 12,
  },
};

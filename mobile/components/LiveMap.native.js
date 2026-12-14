
import React, { useEffect, useRef } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
} from 'react-native';

import MapView, { Marker, Circle } from 'react-native-maps';
import useGPS from './useGPS';

export default function LiveMap() {
  const map = useRef(null);
  const centered = useRef(false);

  const { location, error, isTracking } = useGPS();

  function centerLocation() {
    if (!location) return;

    map.current?.animateToRegion({
      latitude: location.latitude,
      longitude: location.longitude,
      latitudeDelta: 0.005,
      longitudeDelta: 0.005,
    }, 500);
  }

  useEffect(() => {
    if (location && !centered.current) {
      centerLocation();
      centered.current = true;
    }
  }, [location]);

  return (
    <View style={styles.container}>
      <View style={styles.header}>
        <Text style={styles.title}>Live Road Map</Text>

        <Text style={{
          color: isTracking ? '#16a34a' : '#64748b',
        }}>
          {error
            ? 'GPS Unavailable'
            : isTracking
              ? 'GPS Active'
              : 'Locating...'}
        </Text>
      </View>

      <MapView
        ref={map}
        style={styles.map}
        initialRegion={{
          latitude: 39.9334,
          longitude: 32.8597,
          latitudeDelta: 0.05,
          longitudeDelta: 0.05,
        }}
      >
        {location && (
          <>
            <Marker
              coordinate={{
                latitude: location.latitude,
                longitude: location.longitude,
              }}
              title="Your Location"
              pinColor="#2563eb"
            />

            <Circle
              center={{
                latitude: location.latitude,
                longitude: location.longitude,
              }}
              radius={location.accuracy ?? 0}
              fillColor="rgba(37,99,235,0.15)"
              strokeColor="#2563eb"
            />
          </>
        )}
      </MapView>

      <TouchableOpacity
        onPress={centerLocation}
        disabled={!location}
        style={styles.button}
      >
        <Text style={styles.buttonText}>My Location</Text>
      </TouchableOpacity>

      {error && <Text style={{ color: 'red' }}>{error}</Text>}

      <View style={styles.info}>
        <Text>
          Latitude: {location?.latitude.toFixed(6) ?? '--'}
        </Text>

        <Text>
          Longitude: {location?.longitude.toFixed(6) ?? '--'}
        </Text>

        <Text>
          Speed: {
            location?.speed != null && location.speed >= 0
              ? `${(location.speed * 3.6).toFixed(1)} km/h`
              : '--'
          }
        </Text>

        <Text>
          GPS Accuracy: {
            location?.accuracy != null
              ? `${location.accuracy.toFixed(1)} m`
              : '--'
          }
        </Text>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    padding: 16,
  },
  header: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 16,
  },
  title: {
    fontSize: 20,
    fontWeight: 'bold',
  },
  map: {
    width: '100%',
    height: 420,
    borderRadius: 16,
  },
  button: {
    backgroundColor: '#2563eb',
    padding: 12,
    borderRadius: 8,
    alignItems: 'center',
    marginTop: 12,
  },
  buttonText: {
    color: '#ffffff',
    fontWeight: '600',
  },
  info: {
    padding: 16,
    backgroundColor: '#f1f5f9',
    borderRadius: 12,
    marginTop: 16,
    gap: 12,
  },
});

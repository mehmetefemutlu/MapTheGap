
import { useEffect, useState } from 'react';
import { Platform } from 'react-native';
import * as Location from 'expo-location';

export default function useGPS() {
  const [location, setLocation] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let subscription = null;
    let watchId = null;
    let active = true;

    async function startTracking() {
      try {
        // WEB
        if (Platform.OS === 'web') {
          if (!navigator.geolocation) {
            setError('Geolocation is not supported.');
            return;
          }

          watchId = navigator.geolocation.watchPosition(
            (position) => {
              if (active) {
                setLocation(position.coords);
                setError(null);
              }
            },
            (err) => {
              if (active) {
                setError(err.message);
              }
            },
            {
              enableHighAccuracy: true,
              maximumAge: 0,
              timeout: 15000,
            }
          );

          return;
        }

        // ANDROID / IOS
        const { status } =
          await Location.requestForegroundPermissionsAsync();

        if (!active) return;

        if (status !== 'granted') {
          setError('Location permission denied.');
          return;
        }

        subscription = await Location.watchPositionAsync(
          {
            accuracy: Location.Accuracy.High,
            timeInterval: 1000,
            distanceInterval: 1,
          },
          (position) => {
            if (active) {
              setLocation(position.coords);
              setError(null);
            }
          }
        );

        if (!active) {
          subscription.remove();
        }

      } catch (err) {
        if (active) {
          setError(err.message);
        }
      }
    }

    startTracking();

    // CLEANUP
    return () => {
      active = false;

      if (Platform.OS === 'web') {
        if (watchId !== null) {
          navigator.geolocation.clearWatch(watchId);
        }
      } else {
        subscription?.remove();
      }
    };
  }, []);

  return {
    location,
    error,
    isTracking: location !== null && error === null,
  };
}

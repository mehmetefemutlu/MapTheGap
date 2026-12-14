
import React, { useState } from 'react';
import {
  View, Text, StyleSheet, Pressable, ScrollView,
  Image, ActivityIndicator, Alert, useWindowDimensions,
  Platform, Switch
} from 'react-native';

import {
  SafeAreaProvider,
  SafeAreaView
} from 'react-native-safe-area-context';

import { Ionicons } from '@expo/vector-icons';
import * as Picker from 'expo-image-picker';
import { API_URL } from './config';
import LiveMap from './components/LiveMap';

const C = {
  bg: '#F3F6F5',
  ink: '#132E2A',
  green: '#087F69',
  muted: '#60746F',
  white: '#FFFFFF',
  line: '#DCE7E3'
};

const demoImage = require('./sample.png');

const future = [
  ['pulse-outline', 'Accelerometer'],
  ['car-outline', 'Live contribution'],
  ['map-outline', 'Shared road quality records'],
  ['volume-high-outline', 'Audio alerts']
];

function Icon({ name, color = C.green, size = 23 }) {
  return <Ionicons name={name} color={color} size={size} />;
}

function Button({
  label,
  icon,
  onPress,
  disabled = false,
  secondary = false
}) {
  return (
    <Pressable
      accessibilityRole="button"
      disabled={disabled}
      onPress={onPress}
      style={[
        s.button,
        secondary && s.secondary,
        disabled && { opacity: .45 }
      ]}
    >
      <Icon
        name={icon}
        color={secondary ? C.green : 'white'}
      />

      <Text
        style={[
          s.buttonText,
          secondary && { color: C.green }
        ]}
      >
        {label}
      </Text>
    </Pressable>
  );
}

function App() {
  const [tab, setTab] = useState('Analyze');
  const [photo, setPhoto] = useState(null);
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const [history, setHistory] = useState([]);
  const [error, setError] = useState('');

  // GPS settings
  const [locationEnabled, setLocationEnabled] = useState(true);

  const { width } = useWindowDimensions();
  const iw = Math.min(width - 48, 550);
  const ih = photo ? iw * photo.height / photo.width : 220;

  // Camera and gallery
  async function pick(camera) {
    try {
      if (camera) {
        const p = await Picker.requestCameraPermissionsAsync();

        if (!p.granted) {
          Alert.alert('Camera permission required');
          return;
        }
      }

      const r = await (
        camera
          ? Picker.launchCameraAsync
          : Picker.launchImageLibraryAsync
      )({
        mediaTypes: ['images'],
        quality: .85
      });

      if (!r.canceled) {
        setPhoto(r.assets[0]);
        setResult(null);
        setError('');
      }
    } catch (e) {
      setError(e.message);
    }
  }

  // Illustrative sample
  function example() {
    setPhoto({
      sample: true,
      width: 800,
      height: 500
    });

    setResult(null);
    setError('');
  }

  // AI model inference
  async function analyze() {
    if (!photo || busy) return;

    setBusy(true);
    setError('');
    setResult(null);

    try {
      let data;

      if (photo.sample) {
        data = {
          mode: 'illustration',
          model: 'Illustrative fixture (not AI)',
          detections: [
            {
              label: 'pothole',
              confidence: .91,
              box: [.35, .58, .65, .79]
            }
          ],
          surface: null,
          latency_ms: null
        };
      } else {
        const body = new FormData();

        if (Platform.OS === 'web') {
          const blob =
            photo.file ||
            await (await fetch(photo.uri)).blob();

          body.append(
            'file',
            blob,
            photo.fileName || 'road.jpg'
          );
        } else {
          body.append('file', {
            uri: photo.uri,
            name: photo.fileName || 'road.jpg',
            type: photo.mimeType || 'image/jpeg'
          });
        }

        const controller = new AbortController();

        const timer = setTimeout(
          () => controller.abort(),
          60000
        );

        try {
          const r = await fetch(
            API_URL.replace(/\/$/, '') + '/predict',
            {
              method: 'POST',
              body,
              signal: controller.signal
            }
          );

          if (!r.ok) {
            const msg = await r.json().catch(() => ({}));

            throw new Error(
              msg.detail || `Server error ${r.status}`
            );
          }

          data = await r.json();

        } finally {
          clearTimeout(timer);
        }
      }

      if (!Array.isArray(data.detections)) {
        throw new Error('Invalid model response');
      }

      setResult(data);

      setHistory(h => [
        {
          id: Date.now(),
          photo,
          result: data
        },
        ...h
      ]);

    } catch (e) {
      setError(
        'Unable to analyze this image. Please try again later.'
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <SafeAreaView style={s.safe}>

      {/* HEADER */}

      <View style={s.header}>
        <View style={s.logo}>
          <Icon name="trail-sign" color="white" />
        </View>

        <View style={{ flex: 1 }}>
          <Text style={s.brand}>MapTheGap</Text>
        </View>
      </View>

      <ScrollView
        contentContainerStyle={s.content}
        keyboardShouldPersistTaps="handled"
      >

        {/* ANALYZE SCREEN */}

        {tab === 'Analyze' && (
          <>
            <Text style={s.kicker}>
              VISUAL DETECTION
            </Text>

            <Text style={s.heading}>
              Scan the road.
            </Text>

            <Text style={s.desc}>
              Identify road defects from a single image.
              Capture only while stationary.
            </Text>

            <View style={s.card}>

              <View
                style={{
                  width: iw,
                  height: ih,
                  alignSelf: 'center',
                  backgroundColor: '#E4ECE9',
                  borderRadius: 14,
                  overflow: 'hidden',
                  justifyContent: 'center',
                  alignItems: 'center'
                }}
              >
                {photo ? (
                  <>
                    <Image
                      source={
                        photo.sample
                          ? demoImage
                          : { uri: photo.uri }
                      }
                      style={{
                        width: iw,
                        height: ih
                      }}
                      resizeMode="stretch"
                    />

                    {result?.detections.map((d, i) => {
                      const [x, y, x2, y2] = d.box;

                      return (
                        <View
                          key={i}
                          style={{
                            position: 'absolute',
                            left: x * iw,
                            top: y * ih,
                            width: (x2 - x) * iw,
                            height: (y2 - y) * ih,
                            borderWidth: 2,
                            borderColor: '#FFB44A'
                          }}
                        >
                          <Text style={s.boxLabel}>
                            {d.label}{' '}
                            {Math.round(d.confidence * 100)}%
                          </Text>
                        </View>
                      );
                    })}
                  </>
                ) : (
                  <>
                    <Icon name="image-outline" size={45} />

                    <Text style={s.desc}>
                      No road image selected
                    </Text>
                  </>
                )}
              </View>

              <View style={s.actions}>
                <Button
                  label="Camera"
                  icon="camera-outline"
                  disabled={busy}
                  onPress={() => pick(true)}
                  secondary
                />

                <Button
                  label="Gallery"
                  icon="images-outline"
                  disabled={busy}
                  onPress={() => pick(false)}
                  secondary
                />
              </View>

              <Pressable
                disabled={busy}
                onPress={example}
              >
                <Text style={s.link}>
                  Try illustrative sample (no model)
                </Text>
              </Pressable>

              <Button
                label={
                  busy
                    ? 'Analyzing...'
                    : 'Analyze image'
                }
                icon="scan-outline"
                disabled={!photo || busy}
                onPress={analyze}
              />

              {busy && (
                <ActivityIndicator color={C.green} />
              )}
            </View>

            {error !== '' && (
              <Text style={s.error}>{error}</Text>
            )}

            {result && (
              <View style={s.card}>

                <Text style={s.section}>
                  Analysis results
                </Text>

                <Text style={s.desc}>
                  {result.mode === 'illustration'
                    ? 'SIMULATED EXAMPLE - not a prediction'
                    : 'Image analysis complete'}
                </Text>

                <Text style={s.metric}>
                  {result.detections.length} detections
                </Text>

                {result.detections.length === 0 && (
                  <Text style={s.desc}>
                    No supported defects detected above
                    threshold. This does not establish
                    road safety.
                  </Text>
                )}

                {result.detections.map((d, i) => (
                  <View key={i} style={s.item}>
                    <Text style={s.itemTitle}>
                      {d.label}
                    </Text>

                    <Text style={s.tagText}>
                      {(d.confidence * 100).toFixed(1)}%
                      confidence
                    </Text>
                  </View>
                ))}

                <Text style={s.desc}>
                  Surface: {
                    result.surface
                      ? `${result.surface.label} (${Math.round(
                          result.surface.confidence * 100
                        )}%)`
                      : 'Not assessed'
                  }
                </Text>

                <Text style={s.desc}>
                  Inference: {
                    result.latency_ms == null
                      ? 'Not measured'
                      : `${Math.round(result.latency_ms)} ms`
                  }
                </Text>

                <Text style={s.small}>
                  Confidence is not severity.
                  Location not recorded.
                </Text>

              </View>
            )}
          </>
        )}

        {/* HISTORY SCREEN */}

        {tab === 'History' && (
          <>
            <Text style={s.heading}>
              Scan history
            </Text>

            <Text style={s.desc}>
              Current session only · {history.length} scans
            </Text>

            {history.length === 0 && (
              <View style={s.card}>
                <Text style={s.desc}>
                  No scans yet.
                </Text>
              </View>
            )}

            {history.map(h => (
              <Pressable
                key={h.id}
                style={s.card}
                onPress={() => {
                  setPhoto(h.photo);
                  setResult(h.result);
                  setError('');
                  setTab('Analyze');
                }}
              >
                <View style={s.item}>

                  <Image
                    source={
                      h.photo.sample
                        ? demoImage
                        : { uri: h.photo.uri }
                    }
                    style={{
                      width: 76,
                      height: 55,
                      borderRadius: 8
                    }}
                  />

                  <View style={{ flex: 1 }}>

                    <Text style={s.itemTitle}>
                      {h.result.detections.length} detections
                    </Text>

                    <Text style={s.small}>
                      {h.result.mode === 'illustration'
                        ? 'Illustration'
                        : 'Road image analysis'}
                    </Text>

                    <Text style={s.small}>
                      {new Date(h.id).toLocaleTimeString()}
                    </Text>

                  </View>

                  <Icon name="chevron-forward" />

                </View>
              </Pressable>
            ))}
          </>
        )}

        {/* ROAD MAP SCREEN - GPS INTEGRATION */}

        {tab === 'Road map' && (
          <>
            <Text style={s.kicker}>
              LIVE LOCATION
            </Text>

            <Text style={s.heading}>
              Road intelligence
            </Text>

            <Text style={s.desc}>
              View your current location.
              Shared road quality records are not
              available yet.
            </Text>

            <View style={s.card}>

              {locationEnabled ? (
                <LiveMap />
              ) : (
                <>
                  <Icon
                    name="location-outline"
                    size={45}
                  />

                  <Text style={s.section}>
                    Location services disabled
                  </Text>

                  <Text style={s.desc}>
                    Enable location services to view
                    your current position on the map.
                  </Text>

                  <Button
                    label="Enable location"
                    icon="navigate-outline"
                    onPress={() => setLocationEnabled(true)}
                  />
                </>
              )}

            </View>

            <Text style={s.kicker}>
              COMING SOON
            </Text>

            {future.map(([icon, label]) => (
              <View
                key={label}
                style={[
                  s.card,
                  s.item,
                  { opacity: .65 }
                ]}
              >
                <Icon name={icon} />

                <Text style={[s.itemTitle, { flex: 1 }]}>
                  {label}
                </Text>

                <Icon
                  name="lock-closed-outline"
                  color={C.muted}
                />
              </View>
            ))}
          </>
        )}

        {/* SETTINGS SCREEN */}

        {tab === 'Settings' && (
          <>
            <Text style={s.heading}>
              Settings
            </Text>

            <Text style={s.kicker}>
              DRIVING PREFERENCES
            </Text>

            <View style={s.card}>

              {/* Active GPS setting */}

              <View style={s.item}>

                <Icon name="navigate-outline" />

                <View style={{ flex: 1 }}>

                  <Text style={s.itemTitle}>
                    Location services
                  </Text>

                  <Text style={s.small}>
                    {locationEnabled
                      ? 'Foreground tracking on Road map'
                      : 'Location tracking disabled'}
                  </Text>

                </View>

                <Switch
                  value={locationEnabled}
                  onValueChange={setLocationEnabled}
                  accessibilityLabel="Location services"
                  trackColor={{
                    false: '#DCE7E3',
                    true: '#87CDBD'
                  }}
                  thumbColor={
                    locationEnabled
                      ? C.green
                      : '#FFFFFF'
                  }
                />

              </View>

              {/* Future settings */}

              {[
                ['volume-high-outline', 'Audio warnings'],
                ['pulse-outline', 'Motion detection'],
                ['camera-outline', 'Automatic road scanning']
              ].map(([icon, label]) => (
                <View key={label} style={s.item}>

                  <Icon
                    name={icon}
                    color={C.muted}
                  />

                  <View style={{ flex: 1 }}>

                    <Text
                      style={[
                        s.itemTitle,
                        { color: C.muted }
                      ]}
                    >
                      {label}
                    </Text>

                    <Text style={s.small}>
                      Coming soon
                    </Text>

                  </View>

                  <Switch
                    value={false}
                    disabled
                    accessibilityLabel={label}
                  />

                </View>
              ))}

            </View>

            <Text style={s.kicker}>
              PRIVACY & DATA
            </Text>

            <View style={s.card}>

              <View style={s.item}>
                <Icon name="shield-checkmark-outline" />

                <Text style={[s.itemTitle, { flex: 1 }]}>
                  Privacy information
                </Text>
              </View>

              <Text style={s.desc}>
                Photos are sent for analysis only when
                you request it. Location is accessed
                with permission while the Road map is
                open and location services are enabled.
                GPS coordinates are not sent to our
                inference backend or saved in scan history.
                The map provider receives map tile requests.
                No background capture or motion data is
                collected. Scan history is kept until
                the app closes.
              </Text>

              <Button
                label="Clear scan history"
                icon="trash-outline"
                secondary
                disabled={!history.length && !photo}
                onPress={() => {
                  setHistory([]);
                  setPhoto(null);
                  setResult(null);
                  setError('');
                }}
              />

            </View>

            <Text style={s.kicker}>
              ABOUT
            </Text>

            <View style={s.card}>

              <View style={s.item}>
                <Icon name="information-circle-outline" />

                <Text style={[s.itemTitle, { flex: 1 }]}>
                  About MapTheGap
                </Text>
              </View>

              <Text style={s.desc}>
                MapTheGap helps identify potential road
                defects from photos. Results are
                informational and do not guarantee
                road safety.
              </Text>

            </View>

            <Text
              style={[
                s.small,
                { textAlign: 'center' }
              ]}
            >
              Version 0.1.0
            </Text>

          </>
        )}

      </ScrollView>

      {/* BOTTOM NAVIGATION */}

      <View style={s.nav}>

        {[
          ['Analyze', 'scan-outline'],
          ['History', 'time-outline'],
          ['Road map', 'map-outline'],
          ['Settings', 'settings-outline']
        ].map(([label, icon]) => (
          <Pressable
            key={label}
            disabled={busy}
            accessibilityRole="tab"
            accessibilityState={{
              selected: tab === label
            }}
            onPress={() => setTab(label)}
            style={s.navItem}
          >
            <Icon
              name={icon}
              color={
                tab === label
                  ? C.green
                  : C.muted
              }
            />

            <Text
              style={{
                fontSize: 11,
                fontWeight:
                  tab === label ? '700' : '400',
                color:
                  tab === label ? C.green : C.muted
              }}
            >
              {label}
            </Text>

          </Pressable>
        ))}

      </View>

    </SafeAreaView>
  );
}

export default function Root() {
  return (
    <SafeAreaProvider>
      <App />
    </SafeAreaProvider>
  );
}

// STYLES

const s = StyleSheet.create({

  safe: {
    flex: 1,
    backgroundColor: C.bg
  },

  header: {
    padding: 16,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    backgroundColor: C.white,
    borderBottomWidth: 1,
    borderColor: C.line
  },

  logo: {
    backgroundColor: C.green,
    borderRadius: 12,
    padding: 10
  },

  brand: {
    fontSize: 22,
    fontWeight: '800',
    color: C.ink
  },

  small: {
    fontSize: 11,
    color: C.muted,
    lineHeight: 17
  },

  tag: {
    backgroundColor: '#DDF2EA',
    padding: 8,
    borderRadius: 9
  },

  tagText: {
    color: C.green,
    fontWeight: '700',
    fontSize: 12
  },

  content: {
    padding: 16,
    gap: 14,
    maxWidth: 600,
    width: '100%',
    alignSelf: 'center'
  },

  kicker: {
    color: C.green,
    fontWeight: '800',
    letterSpacing: 2,
    fontSize: 11
  },

  heading: {
    fontSize: 34,
    fontWeight: '800',
    color: C.ink
  },

  desc: {
    fontSize: 14,
    color: C.muted,
    lineHeight: 21
  },

  card: {
    backgroundColor: C.white,
    borderRadius: 20,
    padding: 12,
    gap: 12,
    borderWidth: 1,
    borderColor: C.line
  },

  actions: {
    flexDirection: 'row',
    gap: 8
  },

  button: {
    backgroundColor: C.green,
    borderRadius: 12,
    padding: 14,
    flexGrow: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8
  },

  secondary: {
    backgroundColor: '#EAF5F0'
  },

  buttonText: {
    color: 'white',
    fontWeight: '700',
    fontSize: 14
  },

  link: {
    color: C.green,
    textAlign: 'center',
    padding: 6,
    fontWeight: '600'
  },

  section: {
    fontSize: 20,
    fontWeight: '800',
    color: C.ink
  },

  metric: {
    fontSize: 28,
    fontWeight: '800',
    color: C.green
  },

  item: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    justifyContent: 'space-between'
  },

  itemTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: C.ink
  },

  boxLabel: {
    backgroundColor: '#FFB44A',
    color: '#18211F',
    fontSize: 10,
    fontWeight: '700',
    alignSelf: 'flex-start'
  },

  error: {
    color: '#A12626',
    padding: 12
  },

  input: {
    borderWidth: 1,
    borderColor: C.line,
    padding: 12,
    borderRadius: 10,
    color: C.ink
  },

  nav: {
    flexDirection: 'row',
    backgroundColor: C.white,
    borderTopWidth: 1,
    borderColor: C.line,
    paddingVertical: 10
  },

  navItem: {
    flex: 1,
    alignItems: 'center',
    gap: 4
  }

});

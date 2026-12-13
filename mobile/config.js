import { Platform } from 'react-native';

// Set EXPO_PUBLIC_API_URL in .env for a physical phone.
export const API_URL = process.env.EXPO_PUBLIC_API_URL || (Platform.OS === 'android' ? 'http://10.0.2.2:8000' : 'http://localhost:8000');

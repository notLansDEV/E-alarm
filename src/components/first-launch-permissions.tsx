import AsyncStorage from '@react-native-async-storage/async-storage';
import { useEffect } from 'react';
import { Platform } from 'react-native';

const KEY = 'permissions:first-launch:v1';

export function FirstLaunchPermissions() {
  useEffect(() => {
    (async () => {
      try {
        const done = await AsyncStorage.getItem(KEY);
        if (done === '1') return;

        if (Platform.OS === 'android') {
          try {
            // eslint-disable-next-line @typescript-eslint/no-require-imports
            const Notifications = require('expo-notifications') as typeof import('expo-notifications');
            const { status } = await Notifications.getPermissionsAsync();
            if (status !== 'granted') {
              await Notifications.requestPermissionsAsync();
            }
          } catch {}
        }

        await AsyncStorage.setItem(KEY, '1');
      } catch {}
    })();
  }, []);

  return null;
}

import AsyncStorage from '@react-native-async-storage/async-storage';
import { createContext, useContext, useEffect, useMemo, useRef, useState, type PropsWithChildren } from 'react';
import { AppState, Platform } from 'react-native';

import type { Alarm } from '@/types/alarm';
import { useAppSettings } from '@/providers/app-settings';
import { useEarphoneStatus } from '@/hooks/use-earphone-status';
import { syncAlarmNotifications } from '@/utils/alarm-notifications';
import AlarmNative from '../../modules/alarm-native/src/AlarmNativeModule';
import type { NativeAlarm, NativeAlarmSettings } from '../../modules/alarm-native/src/AlarmNativeModule';

const STORAGE_KEY = 'alarms:v1';

type AlarmsContextValue = {
  alarms: Alarm[];
  setAlarms: React.Dispatch<React.SetStateAction<Alarm[]>>;
  loaded: boolean;
};

const AlarmsContext = createContext<AlarmsContextValue | null>(null);

export function AlarmsProvider({ children }: PropsWithChildren) {
  const { settings } = useAppSettings();
  const { isEarphoneConnected } = useEarphoneStatus();
  const [alarms, setAlarms] = useState<Alarm[]>([]);
  const [loaded, setLoaded] = useState(false);
  const loadedRef = useRef(false);

  useEffect(() => {
    (async () => {
      try {
        const raw = await AsyncStorage.getItem(STORAGE_KEY);
        if (raw) {
          const parsed = JSON.parse(raw) as Alarm[];
          if (Array.isArray(parsed)) setAlarms(parsed);
        }
      } catch {
        // ignore corrupted storage
      } finally {
        loadedRef.current = true;
        setLoaded(true);
      }
    })();
  }, []);

  useEffect(() => {
    if (!loadedRef.current) return;
    AsyncStorage.setItem(STORAGE_KEY, JSON.stringify(alarms)).catch(() => {});
    const useNative = Platform.OS === 'android' && !!AlarmNative;
    if (useNative) {
      syncAlarmNotifications([], settings.showAlarmsOnLockScreen, settings.notificationBeforeRinging, false).catch(() => {});
    } else {
      syncAlarmNotifications(alarms, settings.showAlarmsOnLockScreen, settings.notificationBeforeRinging, isEarphoneConnected).catch(() => {});
    }
  }, [loaded, alarms, settings.showAlarmsOnLockScreen, settings.notificationBeforeRinging, isEarphoneConnected]);

  useEffect(() => {
    if (!loaded) return;
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') {
        const useNative = Platform.OS === 'android' && !!AlarmNative;
        if (useNative) {
          syncAlarmNotifications([], settings.showAlarmsOnLockScreen, settings.notificationBeforeRinging, false).catch(() => {});
        } else {
          syncAlarmNotifications(alarms, settings.showAlarmsOnLockScreen, settings.notificationBeforeRinging, isEarphoneConnected).catch(() => {});
        }
      }
    });
    return () => sub.remove();
  }, [loaded, alarms, settings.showAlarmsOnLockScreen, settings.notificationBeforeRinging, isEarphoneConnected]);

  useEffect(() => {
    if (!loaded || !AlarmNative) return;
    const nativeAlarms: NativeAlarm[] = alarms.map((a) => ({
      id: a.id,
      hour: a.hour,
      minute: a.minute,
      enabled: a.enabled,
      repeat: a.repeat,
      customDays: a.customDays,
      label: a.label,
      ringtoneUri: a.ringtoneUri ?? null,
      deleteAfterRinging: a.deleteAfterRinging,
    }));
    const nativeSettings: NativeAlarmSettings = {
      snoozeIntervalMinutes: settings.snooze.intervalMinutes,
      snoozeTimes: settings.snooze.times,
      autoSilenceMinutes: settings.autoSilenceMinutes,
      ascendingVolume: settings.ascendingVolume,
      vibrateOnAlarm: settings.vibrateOnAlarm,
      alarmRingtoneUri: settings.alarmRingtoneUri ?? null,
    };
    try { AlarmNative.sync(nativeAlarms, nativeSettings); } catch {}
  }, [loaded, alarms, settings.snooze.intervalMinutes, settings.snooze.times, settings.autoSilenceMinutes, settings.ascendingVolume, settings.vibrateOnAlarm, settings.alarmRingtoneUri]);

  const value = useMemo(() => ({ alarms, setAlarms, loaded }), [alarms, loaded]);
  return <AlarmsContext.Provider value={value}>{children}</AlarmsContext.Provider>;
}

export function useAlarms() {
  const ctx = useContext(AlarmsContext);
  if (!ctx) throw new Error('useAlarms must be used within AlarmsProvider');
  return ctx;
}

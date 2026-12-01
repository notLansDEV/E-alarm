import { NativeModule, requireNativeModule } from 'expo';

export type NativeAlarm = {
  id: string;
  hour: number;
  minute: number;
  enabled: boolean;
  repeat: 'once' | 'daily' | 'mon-fri' | 'custom';
  customDays: string[];
  label: string;
  ringtoneUri: string | null;
  deleteAfterRinging: boolean;
};

export type NativeAlarmSettings = {
  snoozeIntervalMinutes: number;
  snoozeTimes: number;
  autoSilenceMinutes: number;
  ascendingVolume: boolean;
  vibrateOnAlarm: boolean;
  alarmRingtoneUri: string | null;
};

declare class AlarmNativeModule extends NativeModule {
  sync(alarms: NativeAlarm[], settings: NativeAlarmSettings): void;
  dismiss(alarmId: string): void;
  snooze(alarmId: string): void;
  getRingingAlarmId(): string | null;
}

let AlarmNative: AlarmNativeModule | null = null;
try {
  AlarmNative = requireNativeModule<AlarmNativeModule>('AlarmNative');
} catch {
  AlarmNative = null;
}

export default AlarmNative;

import { NativeModule, registerWebModule } from 'expo';

class AlarmNativeModule extends NativeModule {
  sync(_alarms: unknown[], _settings: unknown) {}
  dismiss(_alarmId: string) {}
  snooze(_alarmId: string) {}
  getRingingAlarmId(): string | null { return null; }
}

export default registerWebModule(AlarmNativeModule, 'AlarmNative');

import { NativeModule, registerWebModule } from 'expo';

class TimerForegroundServiceModule extends NativeModule {
  start(_endAtMillis: number) {}
  pause() {}
  resume() {}
  stop() {}
  getState() { return null; }
}

export default registerWebModule(TimerForegroundServiceModule, 'TimerForegroundService');

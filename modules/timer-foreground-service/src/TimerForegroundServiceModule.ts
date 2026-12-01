import { NativeModule, requireNativeModule } from 'expo';

export type TimerServiceState = {
  running: boolean;
  paused: boolean;
  endAtMillis: number;
  remainingSeconds: number;
};

declare class TimerForegroundServiceModule extends NativeModule {
  start(endAtMillis: number): void;
  pause(): void;
  resume(): void;
  stop(): void;
  getState(): TimerServiceState | null;
}

let TimerForegroundService: TimerForegroundServiceModule | null = null;
try {
  TimerForegroundService = requireNativeModule<TimerForegroundServiceModule>('TimerForegroundService');
} catch {
  TimerForegroundService = null;
}

export default TimerForegroundService;

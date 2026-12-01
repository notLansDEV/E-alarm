package expo.modules.alarmnative

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val alarmId = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return
    val alarm = AlarmStore.findAlarm(context, alarmId) ?: return
    if (!alarm.enabled) return

    val isSnooze = alarmId.startsWith("snooze-")
    val isOnce = alarm.repeat == "once" || isSnooze

    // Reschedule repeating alarms for next occurrence regardless of earphone state
    if (!isOnce) {
      AlarmScheduler.scheduleNext(context, alarm)
    } else {
      // remove one-shot/snooze alarm from stores
      if (isSnooze) {
        AlarmStore.removeSnoozeAlarm(context, alarmId)
      } else if (alarm.deleteAfterRinging) {
        val remaining = AlarmStore.loadAlarms(context).filterNot { it.id == alarmId }
        AlarmStore.saveAlarms(context, remaining)
      }
    }

    if (!EarphoneCheck.isConnected(context)) {
      // Earphone required - skip ringing
      return
    }

    val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
      action = AlarmRingingService.ACTION_START
      putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
    }
    try {
      context.startForegroundService(serviceIntent)
    } catch (_: Exception) {
      try { context.startService(serviceIntent) } catch (_: Exception) {}
    }
  }
}

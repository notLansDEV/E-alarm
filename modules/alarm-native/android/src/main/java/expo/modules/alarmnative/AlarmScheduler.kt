package expo.modules.alarmnative

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AlarmScheduler {
  const val ACTION_FIRE = "expo.modules.alarmnative.FIRE"
  const val EXTRA_ALARM_ID = "alarm_id"

  fun sync(context: Context) {
    val alarms = AlarmStore.loadAlarms(context)
    val snoozes = AlarmStore.loadSnoozeAlarms(context)
    alarms.forEach { cancel(context, it.id) }
    snoozes.forEach { cancel(context, it.id) }
    alarms.filter { it.enabled }.forEach { scheduleNext(context, it) }
    snoozes.filter { it.enabled }.forEach { scheduleNext(context, it) }
  }

  fun scheduleNext(context: Context, alarm: NativeAlarmData) {
    val next = nextOccurrence(alarm) ?: return
    scheduleAt(context, alarm.id, next)
  }

  fun scheduleAt(context: Context, alarmId: String, triggerAtMillis: Long) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = pendingIntent(context, alarmId)
    val showIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
      PendingIntent.getActivity(context, alarmId.hashCode(), it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
    try {
      am.setAlarmClock(info, pi)
    } catch (_: Exception) {
      try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi) } catch (_: Exception) {}
    }
  }

  fun cancel(context: Context, alarmId: String) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    try { am.cancel(pendingIntent(context, alarmId)) } catch (_: Exception) {}
  }

  private fun pendingIntent(context: Context, alarmId: String): PendingIntent {
    val intent = Intent(context, AlarmReceiver::class.java).apply {
      action = ACTION_FIRE
      putExtra(EXTRA_ALARM_ID, alarmId)
    }
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return PendingIntent.getBroadcast(context, requestCode(alarmId), intent, flags)
  }

  private fun requestCode(alarmId: String): Int = alarmId.hashCode()

  fun nextOccurrence(alarm: NativeAlarmData): Long? {
    val now = System.currentTimeMillis()
    val cal = Calendar.getInstance()
    for (dayOffset in 0..7) {
      cal.timeInMillis = now
      cal.add(Calendar.DAY_OF_YEAR, dayOffset)
      cal.set(Calendar.HOUR_OF_DAY, alarm.hour)
      cal.set(Calendar.MINUTE, alarm.minute)
      cal.set(Calendar.SECOND, 0)
      cal.set(Calendar.MILLISECOND, 0)
      val t = cal.timeInMillis
      if (t <= now) continue
      val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
      val key = when (dow) {
        Calendar.SUNDAY -> "sun"
        Calendar.MONDAY -> "mon"
        Calendar.TUESDAY -> "tue"
        Calendar.WEDNESDAY -> "wed"
        Calendar.THURSDAY -> "thu"
        Calendar.FRIDAY -> "fri"
        Calendar.SATURDAY -> "sat"
        else -> "sun"
      }
      when (alarm.repeat) {
        "once" -> return t
        "daily" -> return t
        "mon-fri" -> if (dow >= Calendar.MONDAY && dow <= Calendar.FRIDAY) return t
        "custom" -> if (alarm.customDays.contains(key)) return t
        else -> return t
      }
    }
    return null
  }
}

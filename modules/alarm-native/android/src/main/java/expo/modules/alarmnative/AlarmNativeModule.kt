package expo.modules.alarmnative

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class AlarmNativeModule : Module() {
  override fun definition() = ModuleDefinition {
    Name("AlarmNative")

    Function("sync") { alarms: List<Map<String, Any?>>, settings: Map<String, Any?> ->
      val context = appContext.reactContext ?: return@Function Unit
      val parsed = alarms.mapNotNull { m -> parseAlarm(m) }
      val parsedSettings = parseSettings(settings)
      AlarmStore.saveAlarms(context, parsed)
      AlarmStore.saveSettings(context, parsedSettings)
      AlarmScheduler.sync(context)
    }

    Function("dismiss") { alarmId: String ->
      val context = appContext.reactContext ?: return@Function Unit
      AlarmRingingService.dismiss(context, alarmId)
    }

    Function("snooze") { alarmId: String ->
      val context = appContext.reactContext ?: return@Function Unit
      AlarmRingingService.snooze(context, alarmId)
    }

    Function("getRingingAlarmId") {
      val context = appContext.reactContext ?: return@Function null
      return@Function AlarmStore.getRingingAlarmId(context)
    }
  }

  private fun parseAlarm(m: Map<String, Any?>): NativeAlarmData? {
    val id = m["id"] as? String ?: return null
    val hour = (m["hour"] as? Number)?.toInt() ?: return null
    val minute = (m["minute"] as? Number)?.toInt() ?: return null
    val enabled = m["enabled"] as? Boolean ?: true
    val repeat = m["repeat"] as? String ?: "once"
    val customDaysRaw = m["customDays"] as? List<*> ?: emptyList<Any>()
    val customDays = customDaysRaw.mapNotNull { it as? String }
    val label = m["label"] as? String ?: ""
    val ringtoneUri = m["ringtoneUri"] as? String
    val deleteAfterRinging = m["deleteAfterRinging"] as? Boolean ?: false
    return NativeAlarmData(id, hour, minute, enabled, repeat, customDays, label, ringtoneUri, deleteAfterRinging)
  }

  private fun parseSettings(m: Map<String, Any?>): NativeAlarmSettingsData {
    return NativeAlarmSettingsData(
      snoozeIntervalMinutes = (m["snoozeIntervalMinutes"] as? Number)?.toInt() ?: 5,
      snoozeTimes = (m["snoozeTimes"] as? Number)?.toInt() ?: 3,
      autoSilenceMinutes = (m["autoSilenceMinutes"] as? Number)?.toInt() ?: 10,
      ascendingVolume = m["ascendingVolume"] as? Boolean ?: false,
      vibrateOnAlarm = m["vibrateOnAlarm"] as? Boolean ?: true,
      alarmRingtoneUri = m["alarmRingtoneUri"] as? String,
    )
  }
}

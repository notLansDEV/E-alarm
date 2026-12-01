package expo.modules.alarmnative

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class NativeAlarmData(
  val id: String,
  val hour: Int,
  val minute: Int,
  val enabled: Boolean,
  val repeat: String,
  val customDays: List<String>,
  val label: String,
  val ringtoneUri: String?,
  val deleteAfterRinging: Boolean,
)

data class NativeAlarmSettingsData(
  val snoozeIntervalMinutes: Int,
  val snoozeTimes: Int,
  val autoSilenceMinutes: Int,
  val ascendingVolume: Boolean,
  val vibrateOnAlarm: Boolean,
  val alarmRingtoneUri: String?,
)

object AlarmStore {
  private const val PREFS = "alarm_native_store"
  private const val KEY_ALARMS = "alarms_json"
  private const val KEY_SETTINGS = "settings_json"
  private const val KEY_SNOOZE_COUNTS = "snooze_counts_json"
  private const val KEY_SNOOZE_ALARMS = "snooze_alarms_json"
  private const val KEY_RINGING_ALARM_ID = "ringing_alarm_id"

  fun saveAlarms(context: Context, alarms: List<NativeAlarmData>) {
    val arr = JSONArray()
    alarms.forEach { a ->
      arr.put(JSONObject().apply {
        put("id", a.id)
        put("hour", a.hour)
        put("minute", a.minute)
        put("enabled", a.enabled)
        put("repeat", a.repeat)
        put("customDays", JSONArray(a.customDays))
        put("label", a.label)
        put("ringtoneUri", a.ringtoneUri ?: JSONObject.NULL)
        put("deleteAfterRinging", a.deleteAfterRinging)
      })
    }
    prefs(context).edit().putString(KEY_ALARMS, arr.toString()).apply()
  }

  fun loadAlarms(context: Context): List<NativeAlarmData> {
    val raw = prefs(context).getString(KEY_ALARMS, null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val days = mutableListOf<String>()
        val daysArr = o.optJSONArray("customDays") ?: JSONArray()
        for (j in 0 until daysArr.length()) days.add(daysArr.optString(j))
        NativeAlarmData(
          id = o.optString("id"),
          hour = o.optInt("hour"),
          minute = o.optInt("minute"),
          enabled = o.optBoolean("enabled", true),
          repeat = o.optString("repeat", "once"),
          customDays = days,
          label = o.optString("label", ""),
          ringtoneUri = if (o.isNull("ringtoneUri")) null else o.optString("ringtoneUri"),
          deleteAfterRinging = o.optBoolean("deleteAfterRinging", false),
        )
      }
    } catch (_: Exception) { emptyList() }
  }

  fun saveSettings(context: Context, s: NativeAlarmSettingsData) {
    val o = JSONObject().apply {
      put("snoozeIntervalMinutes", s.snoozeIntervalMinutes)
      put("snoozeTimes", s.snoozeTimes)
      put("autoSilenceMinutes", s.autoSilenceMinutes)
      put("ascendingVolume", s.ascendingVolume)
      put("vibrateOnAlarm", s.vibrateOnAlarm)
      put("alarmRingtoneUri", s.alarmRingtoneUri ?: JSONObject.NULL)
    }
    prefs(context).edit().putString(KEY_SETTINGS, o.toString()).apply()
  }

  fun loadSettings(context: Context): NativeAlarmSettingsData {
    val raw = prefs(context).getString(KEY_SETTINGS, null)
    if (raw == null) return NativeAlarmSettingsData(5, 3, 10, false, true, null)
    return try {
      val o = JSONObject(raw)
      NativeAlarmSettingsData(
        snoozeIntervalMinutes = o.optInt("snoozeIntervalMinutes", 5),
        snoozeTimes = o.optInt("snoozeTimes", 3),
        autoSilenceMinutes = o.optInt("autoSilenceMinutes", 10),
        ascendingVolume = o.optBoolean("ascendingVolume", false),
        vibrateOnAlarm = o.optBoolean("vibrateOnAlarm", true),
        alarmRingtoneUri = if (o.isNull("alarmRingtoneUri")) null else o.optString("alarmRingtoneUri"),
      )
    } catch (_: Exception) { NativeAlarmSettingsData(5, 3, 10, false, true, null) }
  }

  fun getSnoozeCount(context: Context, alarmId: String): Int {
    val raw = prefs(context).getString(KEY_SNOOZE_COUNTS, null) ?: return 0
    return try { JSONObject(raw).optInt(alarmId, 0) } catch (_: Exception) { 0 }
  }

  fun setSnoozeCount(context: Context, alarmId: String, count: Int) {
    val raw = prefs(context).getString(KEY_SNOOZE_COUNTS, null)
    val o = try { if (raw != null) JSONObject(raw) else JSONObject() } catch (_: Exception) { JSONObject() }
    if (count <= 0) o.remove(alarmId) else o.put(alarmId, count)
    prefs(context).edit().putString(KEY_SNOOZE_COUNTS, o.toString()).apply()
  }

  fun clearSnoozeFamily(context: Context, baseId: String) {
    val raw = prefs(context).getString(KEY_SNOOZE_COUNTS, null) ?: return
    val o = try { JSONObject(raw) } catch (_: Exception) { return }
    val keys = o.keys().asSequence().toList()
    var changed = false
    keys.forEach { k -> if (k.contains(baseId) || baseId.contains(k)) { o.remove(k); changed = true } }
    if (changed) prefs(context).edit().putString(KEY_SNOOZE_COUNTS, o.toString()).apply()
  }

  fun saveSnoozeAlarms(context: Context, alarms: List<NativeAlarmData>) {
    val arr = JSONArray()
    alarms.forEach { a ->
      arr.put(JSONObject().apply {
        put("id", a.id)
        put("hour", a.hour)
        put("minute", a.minute)
        put("enabled", a.enabled)
        put("repeat", a.repeat)
        put("customDays", JSONArray(a.customDays))
        put("label", a.label)
        put("ringtoneUri", a.ringtoneUri ?: JSONObject.NULL)
        put("deleteAfterRinging", a.deleteAfterRinging)
      })
    }
    prefs(context).edit().putString(KEY_SNOOZE_ALARMS, arr.toString()).apply()
  }

  fun loadSnoozeAlarms(context: Context): List<NativeAlarmData> {
    val raw = prefs(context).getString(KEY_SNOOZE_ALARMS, null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val days = mutableListOf<String>()
        val daysArr = o.optJSONArray("customDays") ?: JSONArray()
        for (j in 0 until daysArr.length()) days.add(daysArr.optString(j))
        NativeAlarmData(
          id = o.optString("id"),
          hour = o.optInt("hour"),
          minute = o.optInt("minute"),
          enabled = o.optBoolean("enabled", true),
          repeat = o.optString("repeat", "once"),
          customDays = days,
          label = o.optString("label", ""),
          ringtoneUri = if (o.isNull("ringtoneUri")) null else o.optString("ringtoneUri"),
          deleteAfterRinging = o.optBoolean("deleteAfterRinging", false),
        )
      }
    } catch (_: Exception) { emptyList() }
  }

  fun addSnoozeAlarm(context: Context, alarm: NativeAlarmData) {
    val list = loadSnoozeAlarms(context).toMutableList()
    list.removeAll { it.id == alarm.id }
    list.add(alarm)
    saveSnoozeAlarms(context, list)
  }

  fun removeSnoozeAlarm(context: Context, alarmId: String) {
    val list = loadSnoozeAlarms(context).toMutableList()
    val changed = list.removeAll { it.id == alarmId }
    if (changed) saveSnoozeAlarms(context, list)
  }

  fun findAlarm(context: Context, alarmId: String): NativeAlarmData? {
    return loadAlarms(context).find { it.id == alarmId } ?: loadSnoozeAlarms(context).find { it.id == alarmId }
  }

  fun setRingingAlarmId(context: Context, alarmId: String?) {
    val e = prefs(context).edit()
    if (alarmId == null) e.remove(KEY_RINGING_ALARM_ID) else e.putString(KEY_RINGING_ALARM_ID, alarmId)
    e.apply()
  }

  fun getRingingAlarmId(context: Context): String? {
    return prefs(context).getString(KEY_RINGING_ALARM_ID, null)
  }

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

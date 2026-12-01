package expo.modules.alarmnative

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class AlarmRingingService : Service() {
  companion object {
    const val ACTION_START = "expo.modules.alarmnative.RING_START"
    const val ACTION_DISMISS = "expo.modules.alarmnative.RING_DISMISS"
    const val ACTION_SNOOZE = "expo.modules.alarmnative.RING_SNOOZE"
    const val CHANNEL_ID = "alarm_ringing"
    const val NOTIF_ID = 8801

    fun dismiss(context: Context, alarmId: String) {
      val i = Intent(context, AlarmRingingService::class.java).apply {
        action = ACTION_DISMISS
        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
      }
      context.startService(i)
    }

    fun snooze(context: Context, alarmId: String) {
      val i = Intent(context, AlarmRingingService::class.java).apply {
        action = ACTION_SNOOZE
        putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
      }
      context.startService(i)
    }
  }

  private val handler = Handler(Looper.getMainLooper())
  private var mediaPlayer: MediaPlayer? = null
  private var vibrator: Vibrator? = null
  private var currentAlarmId: String? = null
  private var volumeRunnable: Runnable? = null
  private var autoSilenceRunnable: Runnable? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val action = intent?.action
    val alarmId = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: currentAlarmId
    when (action) {
      ACTION_DISMISS -> { handleDismiss(alarmId); return START_NOT_STICKY }
      ACTION_SNOOZE -> { handleSnooze(alarmId); return START_NOT_STICKY }
      ACTION_START, null -> {
        if (alarmId == null) { stopSelf(); return START_NOT_STICKY }
        startRinging(alarmId)
        return START_STICKY
      }
      else -> { if (alarmId != null) startRinging(alarmId) }
    }
    return START_STICKY
  }

  override fun onDestroy() {
    cleanup()
    super.onDestroy()
  }

  private fun startRinging(alarmId: String) {
    if (currentAlarmId == alarmId && mediaPlayer?.isPlaying == true) return
    cleanup()
    currentAlarmId = alarmId
    AlarmStore.setRingingAlarmId(this, alarmId)
    val alarm = AlarmStore.findAlarm(this, alarmId)
    val settings = AlarmStore.loadSettings(this)
    ensureChannel()

    val notification = buildNotification(alarmId, alarm?.label ?: "Alarm", alarm)
    ServiceCompat.startForeground(
      this, NOTIF_ID, notification,
      if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
    )

    startSound(alarm, settings)
    if (settings.vibrateOnAlarm) startVibration()

    val silenceMs = (settings.autoSilenceMinutes.coerceAtLeast(1)) * 60_000L
    autoSilenceRunnable = Runnable { handleDismiss(alarmId) }
    handler.postDelayed(autoSilenceRunnable!!, silenceMs)
  }

  private fun buildNotification(alarmId: String, label: String, alarm: NativeAlarmData?): Notification {
    val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
      putExtra("alarmId", alarmId)
      putExtra("kind", "alarm")
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val contentPi = launchIntent?.let {
      PendingIntent.getActivity(this, alarmId.hashCode() + 1, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    val dismissPi = PendingIntent.getService(
      this, alarmId.hashCode() + 2,
      Intent(this, AlarmRingingService::class.java).apply { action = ACTION_DISMISS; putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId) },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val snoozePi = PendingIntent.getService(
      this, alarmId.hashCode() + 3,
      Intent(this, AlarmRingingService::class.java).apply { action = ACTION_SNOOZE; putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId) },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val timeText = if (alarm != null) String.format("%02d:%02d", alarm.hour, alarm.minute) else ""
    val body = if (timeText.isNotEmpty()) "$timeText - Earphone alarm" else "Earphone alarm"

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle(if (label.isBlank()) "Alarm" else label)
      .setContentText(body)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setOngoing(true)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setContentIntent(contentPi)
      .setFullScreenIntent(contentPi, true)
      .addAction(0, "Snooze", snoozePi)
      .addAction(0, "Dismiss", dismissPi)
      .build()
  }

  private fun ensureChannel() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = getSystemService(NotificationManager::class.java)
    val ch = NotificationChannel(CHANNEL_ID, "Alarm ringing", NotificationManager.IMPORTANCE_HIGH).apply {
      description = "Ringing alarm"
      setSound(null, null)
      enableVibration(false)
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }
    nm.createNotificationChannel(ch)
  }

  private fun startSound(alarm: NativeAlarmData?, settings: NativeAlarmSettingsData) {
    try {
      val uriStr = alarm?.ringtoneUri ?: settings.alarmRingtoneUri
      val uri = if (!uriStr.isNullOrBlank()) android.net.Uri.parse(uriStr)
      else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

      val mp = MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        setDataSource(this@AlarmRingingService, uri)
        isLooping = true
        val startVol = if (settings.ascendingVolume) 0.2f else 1.0f
        setVolume(startVol, startVol)
        prepare()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          EarphoneCheck.getOutputDevice(this@AlarmRingingService)?.let { setPreferredDevice(it) }
        }
        start()
      }
      mediaPlayer = mp

      if (settings.ascendingVolume) {
        var vol = 0.2f
        val r = object : Runnable {
          override fun run() {
            vol = (vol + 0.1f).coerceAtMost(1.0f)
            try { mp.setVolume(vol, vol) } catch (_: Exception) {}
            if (vol < 1.0f) handler.postDelayed(this, 5000)
          }
        }
        volumeRunnable = r
        handler.postDelayed(r, 5000)
      }
    } catch (_: Exception) {
      // ignore sound failure
    }
  }

  private fun startVibration() {
    try {
      val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
      }
      vibrator = v
      val pattern = longArrayOf(0, 500, 500, 500, 500)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        v.vibrate(VibrationEffect.createWaveform(pattern, 0))
      } else {
        @Suppress("DEPRECATION")
        v.vibrate(pattern, 0)
      }
    } catch (_: Exception) {}
  }

  private fun handleDismiss(alarmId: String?) {
    val id = alarmId ?: currentAlarmId
    if (id != null) {
      val baseId = id.replace(Regex("^snooze-\\d+-"), "").replace(Regex("^snooze-"), "")
      AlarmStore.clearSnoozeFamily(this, baseId)
      // if one-shot non-repeating, ensure removed
      val alarm = AlarmStore.findAlarm(this, id)
      if (alarm != null && (alarm.repeat == "once" || id.startsWith("snooze-"))) {
        if (id.startsWith("snooze-")) AlarmStore.removeSnoozeAlarm(this, id)
        else if (alarm.deleteAfterRinging) {
          val remaining = AlarmStore.loadAlarms(this).filterNot { it.id == id }
          AlarmStore.saveAlarms(this, remaining)
        }
      }
    }
    stopRinging()
  }

  private fun handleSnooze(alarmId: String?) {
    val id = alarmId ?: currentAlarmId ?: return
    val alarm = AlarmStore.findAlarm(this, id) ?: return
    val settings = AlarmStore.loadSettings(this)

    val snoozeKey = id
    val count = AlarmStore.getSnoozeCount(this, snoozeKey) + 1
    if (count > settings.snoozeTimes) {
      handleDismiss(id)
      return
    }

    val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, settings.snoozeIntervalMinutes) }
    val snoozeId = "snooze-${System.currentTimeMillis()}-${id}"
    val snoozeAlarm = alarm.copy(
      id = snoozeId,
      hour = cal.get(java.util.Calendar.HOUR_OF_DAY),
      minute = cal.get(java.util.Calendar.MINUTE),
      repeat = "once",
      customDays = emptyList(),
      deleteAfterRinging = true,
      label = if (alarm.label.isBlank()) "Snooze" else "${alarm.label} (Snooze)",
      enabled = true,
    )
    AlarmStore.setSnoozeCount(this, snoozeId, count)
    AlarmStore.addSnoozeAlarm(this, snoozeAlarm)
    AlarmScheduler.scheduleAt(this, snoozeId, cal.timeInMillis)
    stopRinging()
  }

  private fun stopRinging() {
    cleanup()
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun cleanup() {
    autoSilenceRunnable?.let { handler.removeCallbacks(it) }
    autoSilenceRunnable = null
    volumeRunnable?.let { handler.removeCallbacks(it) }
    volumeRunnable = null
    try { mediaPlayer?.stop() } catch (_: Exception) {}
    try { mediaPlayer?.release() } catch (_: Exception) {}
    mediaPlayer = null
    try { vibrator?.cancel() } catch (_: Exception) {}
    vibrator = null
    AlarmStore.setRingingAlarmId(this, null)
  }
}

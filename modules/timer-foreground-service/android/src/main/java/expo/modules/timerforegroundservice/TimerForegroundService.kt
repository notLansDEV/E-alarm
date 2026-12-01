package expo.modules.timerforegroundservice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class TimerForegroundService : Service() {
  companion object {
    const val CHANNEL_ID = "timer_foreground"
    const val DONE_CHANNEL_ID = "timer_foreground_done_v2"
    const val NOTIF_ID = 7701
    const val DONE_NOTIF_ID = 7702
    const val EXTRA_END_AT = "endAtMillis"
    const val EXTRA_REMAINING = "remainingSeconds"
    const val ACTION_STOP = "expo.modules.timerforegroundservice.STOP"
    const val ACTION_PAUSE = "expo.modules.timerforegroundservice.PAUSE"
    const val ACTION_RESUME = "expo.modules.timerforegroundservice.RESUME"
    const val PREFS = "timer_fg_state"
    const val KEY_RUNNING = "running"
    const val KEY_PAUSED = "paused"
    const val KEY_END_AT = "endAtMillis"
    const val KEY_REMAINING = "remainingSeconds"

    fun start(context: Context, endAtMillis: Long) {
      val intent = Intent(context, TimerForegroundService::class.java).apply {
        putExtra(EXTRA_END_AT, endAtMillis)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun pause(context: Context) {
      val intent = Intent(context, TimerForegroundService::class.java).apply { action = ACTION_PAUSE }
      context.startService(intent)
    }

    fun resume(context: Context) {
      val intent = Intent(context, TimerForegroundService::class.java).apply { action = ACTION_RESUME }
      context.startService(intent)
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, TimerForegroundService::class.java))
    }
  }

  private val handler = Handler(Looper.getMainLooper())
  private var endAtMillis: Long = 0L
  private var remainingSecondsCache: Int = 0
  private var paused: Boolean = false
  private val tick = object : Runnable {
    override fun run() {
      if (paused) return
      val left = remainingSeconds()
      remainingSecondsCache = left
      updateNotification(left, false)
      if (left <= 0) {
        clearState()
        showDoneNotification()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
      } else {
        persistState(true, false, endAtMillis, left)
        handler.postDelayed(this, 1000)
      }
    }
  }

  private fun persistState(running: Boolean, isPaused: Boolean, endAt: Long, remaining: Int) {
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
      .putBoolean(KEY_RUNNING, running)
      .putBoolean(KEY_PAUSED, isPaused)
      .putLong(KEY_END_AT, endAt)
      .putInt(KEY_REMAINING, remaining)
      .apply()
  }

  private fun clearState() {
    getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        handler.removeCallbacks(tick)
        clearState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_PAUSE -> {
        if (!paused) {
          remainingSecondsCache = remainingSeconds()
          paused = true
          handler.removeCallbacks(tick)
          persistState(true, true, 0L, remainingSecondsCache)
          updateNotification(remainingSecondsCache, true)
        }
        return START_STICKY
      }
      ACTION_RESUME -> {
        if (paused) {
          paused = false
          endAtMillis = System.currentTimeMillis() + remainingSecondsCache * 1000L
          persistState(true, false, endAtMillis, remainingSecondsCache)
          handler.removeCallbacks(tick)
          handler.post(tick)
        }
        return START_STICKY
      }
    }

    val newEndAt = intent?.getLongExtra(EXTRA_END_AT, 0L) ?: 0L
    if (newEndAt > 0L) {
      endAtMillis = newEndAt
      paused = false
    }
    if (endAtMillis <= 0L) {
      stopSelf()
      return START_NOT_STICKY
    }

    ensureChannels()
    val left = remainingSeconds()
    remainingSecondsCache = left
    persistState(true, paused, endAtMillis, left)
    ServiceCompat.startForeground(
      this,
      NOTIF_ID,
      buildNotification(left, paused),
      if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
    )
    handler.removeCallbacks(tick)
    handler.post(tick)
    return START_STICKY
  }

  override fun onDestroy() {
    handler.removeCallbacks(tick)
    super.onDestroy()
  }

  private fun remainingSeconds(): Int {
    val ms = endAtMillis - System.currentTimeMillis()
    return ((ms + 500) / 1000).toInt().coerceAtLeast(0)
  }

  private fun formatTime(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format("%02d:%02d:%02d", h, m, s)
  }

  private fun ensureChannels() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = getSystemService(NotificationManager::class.java)
    val running = NotificationChannel(CHANNEL_ID, "Timer running", NotificationManager.IMPORTANCE_LOW).apply {
      description = "Shows timer countdown while running"
      setSound(null, null)
      enableVibration(false)
    }
    val done = NotificationChannel(DONE_CHANNEL_ID, "Timer finished", NotificationManager.IMPORTANCE_HIGH).apply {
      description = "Notifies when timer finishes"
      enableVibration(true)
      val soundUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
        ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
      val attrs = android.media.AudioAttributes.Builder()
        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
      setSound(soundUri, attrs)
    }
    nm.createNotificationChannel(running)
    nm.createNotificationChannel(done)
  }

  private fun buildNotification(secondsLeft: Int, isPaused: Boolean): Notification {
    val launchIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("earphonealarmclock://timer")).apply {
      setPackage(packageName)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pi = PendingIntent.getActivity(this, 0, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    val pauseResumeIntent = Intent(this, TimerForegroundService::class.java).apply {
      action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
    }
    val pauseResumePi = PendingIntent.getService(
      this, 10, pauseResumeIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val stopIntent = Intent(this, TimerForegroundService::class.java).apply { action = ACTION_STOP }
    val stopPi = PendingIntent.getService(
      this, 11, stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val pauseResumeIcon = if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
    val pauseResumeLabel = if (isPaused) "Resume" else "Pause"

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle(if (isPaused) "Timer paused" else "Timer running")
      .setContentText(formatTime(secondsLeft))
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setOngoing(secondsLeft > 0)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setContentIntent(pi)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setCategory(NotificationCompat.CATEGORY_PROGRESS)
      .addAction(pauseResumeIcon, pauseResumeLabel, pauseResumePi)
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPi)
      .build()
  }

  private fun updateNotification(secondsLeft: Int, isPaused: Boolean) {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.notify(NOTIF_ID, buildNotification(secondsLeft, isPaused))
  }

  private fun showDoneNotification() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val launchIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("earphonealarmclock://timer")).apply {
      setPackage(packageName)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pi = PendingIntent.getActivity(this, 1, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    val dismissIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("earphonealarmclock://timer?action=dismiss")).apply {
      setPackage(packageName)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val dismissPi = PendingIntent.getActivity(this, 2, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    val restartIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("earphonealarmclock://timer?action=restart")).apply {
      setPackage(packageName)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val restartPi = PendingIntent.getActivity(this, 3, restartIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    val n = NotificationCompat.Builder(this, DONE_CHANNEL_ID)
      .setContentTitle("Timer finished")
      .setContentText("00:00:00")
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setOngoing(true)
      .setAutoCancel(true)
      .setContentIntent(pi)
      .setFullScreenIntent(pi, true)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .addAction(0, "Dismiss", dismissPi)
      .addAction(0, "Restart", restartPi)
      .build()
    nm.notify(DONE_NOTIF_ID, n)
  }
}

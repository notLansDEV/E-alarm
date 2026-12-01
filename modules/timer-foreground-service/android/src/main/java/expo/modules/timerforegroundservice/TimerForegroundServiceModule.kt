package expo.modules.timerforegroundservice

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class TimerForegroundServiceModule : Module() {
  override fun definition() = ModuleDefinition {
    Name("TimerForegroundService")

    Function("start") { endAtMillis: Double ->
      val context = appContext.reactContext ?: return@Function Unit
      TimerForegroundService.start(context, endAtMillis.toLong())
    }

    Function("pause") {
      val context = appContext.reactContext ?: return@Function Unit
      TimerForegroundService.pause(context)
    }

    Function("resume") {
      val context = appContext.reactContext ?: return@Function Unit
      TimerForegroundService.resume(context)
    }

    Function("stop") {
      val context = appContext.reactContext ?: return@Function Unit
      TimerForegroundService.stop(context)
    }

    Function("getState") {
      val context = appContext.reactContext ?: return@Function null
      val prefs = context.getSharedPreferences(TimerForegroundService.PREFS, android.content.Context.MODE_PRIVATE)
      val running = prefs.getBoolean(TimerForegroundService.KEY_RUNNING, false)
      if (!running) return@Function null
      return@Function mapOf(
        "running" to running,
        "paused" to prefs.getBoolean(TimerForegroundService.KEY_PAUSED, false),
        "endAtMillis" to prefs.getLong(TimerForegroundService.KEY_END_AT, 0L).toDouble(),
        "remainingSeconds" to prefs.getInt(TimerForegroundService.KEY_REMAINING, 0)
      )
    }
  }
}

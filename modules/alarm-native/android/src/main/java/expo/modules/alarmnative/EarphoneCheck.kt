package expo.modules.alarmnative

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

object EarphoneCheck {
  fun isConnected(context: Context): Boolean = getOutputDevice(context) != null

  fun getOutputDevice(context: Context): AudioDeviceInfo? {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
      val wired = outputs.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          it.type == AudioDeviceInfo.TYPE_USB_HEADSET
      }
      if (wired != null) return wired
      val bt = outputs.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
          it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
      }
      if (bt != null) return bt
      return null
    }
    @Suppress("DEPRECATION")
    val connected = am.isWiredHeadsetOn || am.isBluetoothScoOn || am.isBluetoothA2dpOn
    return if (connected) null else null
  }
}

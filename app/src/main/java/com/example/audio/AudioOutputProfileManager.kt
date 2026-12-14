package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.AudioOutputCategory
import com.example.model.AudioOutputDeviceInfo
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Clasificador puro y portable para mapear dispositivos de salida de Android (`AudioDeviceInfo`)
 * a categorías claras sin requerir permisos invasivos de Bluetooth.
 */
object AudioOutputClassifier {

  data class RawDeviceDescriptor(
    val type: Int,
    val productName: String?,
  )

  private val slugInvalidChars = Regex("[^a-z0-9]+")

  fun classifyType(type: Int): AudioOutputCategory? {
    if (type == AudioDeviceInfo.TYPE_USB_DEVICE || type == AudioDeviceInfo.TYPE_USB_ACCESSORY) {
      return AudioOutputCategory.USB
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      type == AudioDeviceInfo.TYPE_USB_HEADSET
    ) {
      return AudioOutputCategory.USB
    }
    if (type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
      type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
      type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
      type == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
      type == AudioDeviceInfo.TYPE_AUX_LINE
    ) {
      return AudioOutputCategory.WIRED
    }
    if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
      type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
    ) {
      return AudioOutputCategory.BLUETOOTH
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
      type == AudioDeviceInfo.TYPE_HEARING_AID
    ) {
      return AudioOutputCategory.BLUETOOTH
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
      (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
    ) {
      return AudioOutputCategory.BLUETOOTH
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      type == AudioDeviceInfo.TYPE_BLE_BROADCAST
    ) {
      return AudioOutputCategory.BLUETOOTH
    }
    if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
      type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
    ) {
      return AudioOutputCategory.SPEAKER
    }
    return null
  }

  /**
   * Selecciona el dispositivo de salida activo por prioridad acústica:
   * USB-C DAC > Auriculares cableados/Aux > Bluetooth > Altavoz del dispositivo.
   */
  fun selectPrimaryOutput(devices: List<RawDeviceDescriptor>): AudioOutputDeviceInfo {
    var bestCategory: AudioOutputCategory? = null
    var bestPriority = -1
    var bestName: String? = null

    for (device in devices) {
      val category = classifyType(device.type) ?: continue
      val priority = categoryPriority(category)
      if (priority > bestPriority) {
        bestPriority = priority
        bestCategory = category
        bestName = device.productName?.trim()?.takeIf { it.isNotEmpty() }
      }
    }

    val chosenCategory = bestCategory ?: AudioOutputCategory.SPEAKER
    val cleanDisplayName = sanitizeDeviceName(chosenCategory, bestName)
    val profileKey = buildProfileKey(chosenCategory, bestName)

    return AudioOutputDeviceInfo(
      category = chosenCategory,
      deviceName = cleanDisplayName,
      profileKey = profileKey,
      isAutoProfileActive = false,
    )
  }

  fun buildProfileKey(category: AudioOutputCategory, rawProductName: String?): String {
    if (category == AudioOutputCategory.SPEAKER) return "speaker_default"
    val slug =
      rawProductName
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.replace(slugInvalidChars, "_")
        ?.trim('_')
        ?.take(32)
        .orEmpty()
    return if (slug.isNotEmpty()) "${category.id}_$slug" else "${category.id}_default"
  }

  private fun sanitizeDeviceName(category: AudioOutputCategory, rawProductName: String?): String {
    val clean = rawProductName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
    return when (category) {
      AudioOutputCategory.SPEAKER -> "Altavoz del dispositivo"
      AudioOutputCategory.WIRED -> clean ?: "Auriculares cableados"
      AudioOutputCategory.BLUETOOTH -> clean ?: "Audio Bluetooth"
      AudioOutputCategory.USB -> clean ?: "DAC / Audio USB-C"
    }
  }

  private fun categoryPriority(category: AudioOutputCategory): Int =
    when (category) {
      AudioOutputCategory.USB -> 4
      AudioOutputCategory.WIRED -> 3
      AudioOutputCategory.BLUETOOTH -> 2
      AudioOutputCategory.SPEAKER -> 1
    }
}

/**
 * Monitor reactivo del hardware de salida de audio mediante `AudioManager.registerAudioDeviceCallback`
 * (API 26+, sin requerir permisos de Bluetooth).
 */
class AudioOutputProfileManager(context: Context) {

  private val audioManager =
    context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private val mainHandler = Handler(Looper.getMainLooper())

  private val _activeDevice = MutableStateFlow(AudioOutputDeviceInfo())
  val activeDevice: StateFlow<AudioOutputDeviceInfo> = _activeDevice.asStateFlow()

  private var isRegistered = false

  private val deviceCallback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
        refreshActiveOutputDevice()
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
        refreshActiveOutputDevice()
      }
    }

  fun start() {
    refreshActiveOutputDevice()
    if (!isRegistered && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      runCatching {
        audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler)
        isRegistered = true
      }
    }
  }

  fun stop() {
    if (isRegistered && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
      isRegistered = false
    }
  }

  fun markAutoProfileActive(active: Boolean) {
    _activeDevice.update { it.copy(isAutoProfileActive = active) }
  }

  fun refreshActiveOutputDevice() {
    val devices =
      runCatching {
          audioManager
            ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.map { info ->
              AudioOutputClassifier.RawDeviceDescriptor(
                type = info.type,
                productName = info.productName?.toString(),
              )
            }
            .orEmpty()
        }
        .getOrDefault(emptyList())

    val detected = AudioOutputClassifier.selectPrimaryOutput(devices)
    _activeDevice.update { prev ->
      if (prev.profileKey == detected.profileKey && prev.category == detected.category) {
        prev.copy(deviceName = detected.deviceName)
      } else {
        detected
      }
    }
  }
}

package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import com.example.model.DspSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Estado observable del acoplamiento DSP a la sesión activa de salida (`audioSessionId`) de ExoPlayer.
 */
data class AudioSessionBindingState(
  val audioSessionId: Int = 0,
  val isBound: Boolean = false,
  val nativeBassBoostAttached: Boolean = false,
  val nativeVirtualizerAttached: Boolean = false,
  val lastAppliedDspEnabled: Boolean = true,
  val lastAppliedBassEnabled: Boolean = false,
  val lastAppliedBassStrength: Short = 0,
  val lastAppliedVirtualizerEnabled: Boolean = false,
  val lastAppliedVirtualizerStrength: Short = 0,
)

/**
 * Puente desacoplado que conecta el controlador DSP a un `audioSessionId` activo de Android,
 * gestionando el ciclo de vida de los efectos de sesión (`BassBoost` y `Virtualizer`) sin
 * bloquear el hilo PCM de tiempo real.
 */
interface AudioSessionEffectBridge {
  val bindingState: StateFlow<AudioSessionBindingState>

  fun bindToSession(audioSessionId: Int, settings: DspSettings)

  fun applySettings(settings: DspSettings)

  fun release()
}

/**
 * Implementación Android que acopla de forma segura `BassBoost` y `Virtualizer` al
 * `audioSessionId` activo de ExoPlayer, con degradación elegante cuando el hardware o el entorno
 * de pruebas no expone efectos nativos `audiofx`.
 */
@Suppress("DEPRECATION")
class AndroidAudioSessionEffectBridge : AudioSessionEffectBridge {

  private val _bindingState = MutableStateFlow(AudioSessionBindingState())
  override val bindingState: StateFlow<AudioSessionBindingState> = _bindingState.asStateFlow()

  private var boundSessionId: Int = 0
  private var nativeBassBoost: BassBoost? = null
  private var nativeVirtualizer: Virtualizer? = null

  @Synchronized
  override fun bindToSession(audioSessionId: Int, settings: DspSettings) {
    val normalized = AudioSessionIdNormalizer.normalize(audioSessionId)
    if (normalized <= 0) {
      releaseInternal()
      return
    }
    if (normalized == boundSessionId && _bindingState.value.isBound) {
      applySettingsInternal(settings)
      return
    }

    releaseInternal()
    boundSessionId = normalized

    nativeBassBoost =
      runCatching { BassBoost(0, normalized) }.getOrNull()
    nativeVirtualizer =
      runCatching { Virtualizer(0, normalized) }.getOrNull()

    _bindingState.value =
      AudioSessionBindingState(
        audioSessionId = normalized,
        isBound = true,
        nativeBassBoostAttached = nativeBassBoost != null,
        nativeVirtualizerAttached = nativeVirtualizer != null,
      )
    applySettingsInternal(settings)
  }

  @Synchronized
  override fun applySettings(settings: DspSettings) {
    applySettingsInternal(settings)
  }

  @Synchronized
  override fun release() {
    releaseInternal()
  }

  private fun applySettingsInternal(settings: DspSettings) {
    val masterOn = settings.dspEnabled
    val bassOn = masterOn && settings.bassBoostEnabled && settings.bassBoostStrength > 0
    val bassStrength =
      if (bassOn) settings.bassBoostStrength.coerceIn(0, 1000).toShort() else 0.toShort()

    val virtOn = masterOn && settings.virtualizerEnabled && settings.virtualizerStrength > 0
    val virtStrength =
      if (virtOn) settings.virtualizerStrength.coerceIn(0, 1000).toShort() else 0.toShort()

    nativeBassBoost?.let { fx ->
      runCatching {
        if (fx.strengthSupported) {
          fx.setStrength(bassStrength)
        }
        fx.enabled = bassOn
      }
    }

    nativeVirtualizer?.let { fx ->
      runCatching {
        if (fx.strengthSupported) {
          fx.setStrength(virtStrength)
        }
        fx.enabled = virtOn
      }
    }

    _bindingState.value =
      _bindingState.value.copy(
        audioSessionId = boundSessionId,
        isBound = boundSessionId > 0,
        nativeBassBoostAttached = nativeBassBoost != null,
        nativeVirtualizerAttached = nativeVirtualizer != null,
        lastAppliedDspEnabled = masterOn,
        lastAppliedBassEnabled = bassOn,
        lastAppliedBassStrength = bassStrength,
        lastAppliedVirtualizerEnabled = virtOn,
        lastAppliedVirtualizerStrength = virtStrength,
      )
  }

  private fun releaseInternal() {
    runCatching { nativeBassBoost?.enabled = false }
    runCatching { nativeBassBoost?.release() }
    nativeBassBoost = null

    runCatching { nativeVirtualizer?.enabled = false }
    runCatching { nativeVirtualizer?.release() }
    nativeVirtualizer = null

    boundSessionId = 0
    _bindingState.value = AudioSessionBindingState()
  }
}

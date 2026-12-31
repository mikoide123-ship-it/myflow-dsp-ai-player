package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.example.model.DspSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Telemetría en tiempo real del motor ProAudioDspEngine (leída fuera del hilo de audio cada 85 ms
 * exclusivamente cuando `isPlaying == true` para alimentar el visualizador y el Estudio DSP
 * sin requerir el permiso RECORD_AUDIO ni generar presión de GC en reposo).
 */
data class DspTelemetryState(
  val sampleRateHz: Int = 44100,
  val channelCount: Int = 2,
  val isHardwareSpatializerAvailable: Boolean = false,
  val rmsLeft: Float = 0f,
  val rmsRight: Float = 0f,
  val peakEnergy: Float = 0f,
  val isLimiterActive: Boolean = false,
  val gainReductionDb: Float = 0f,
  val activeHeadroomDb: Float = 0f,
  val activeAudioSessionId: Int = 0,
  val isSessionBound: Boolean = false,
  val bassEnergy: Float = 0f,
  val midEnergy: Float = 0f,
  val trebleEnergy: Float = 0f,
)

/**
 * Normaliza el audioSessionId reportado por ExoPlayer/AudioTrack (descarta C.AUDIO_SESSION_ID_UNSET o <= 0).
 */
object AudioSessionIdNormalizer {
  fun normalize(rawSessionId: Int): Int =
    if (rawSessionId > 0 && rawSessionId != androidx.media3.common.C.AUDIO_SESSION_ID_UNSET) {
      rawSessionId
    } else {
      0
    }
}

/**
 * Puente reactivo (StateFlow) entre el procesador de tiempo real [ImmersiveDspAudioProcessor],
 * los efectos de sesión acoplados al `audioSessionId` ([AudioSessionEffectBridge]),
 * el servicio de reproducción Media3 y el ViewModel/UI de Jetpack Compose.
 */
@OptIn(UnstableApi::class)
class DspController private constructor(
  private val appContext: Context,
  private val sessionEffectsBridge: AudioSessionEffectBridge = AndroidAudioSessionEffectBridge(),
) {

  val audioProcessor: ImmersiveDspAudioProcessor = ImmersiveDspAudioProcessor()

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var telemetryJob: Job? = null

  private val isPlayingFlow = MutableStateFlow(false)

  private val _audioSessionId = MutableStateFlow(0)
  val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

  val sessionBindingState: StateFlow<AudioSessionBindingState> = sessionEffectsBridge.bindingState

  private val _telemetry = MutableStateFlow(DspTelemetryState())
  val telemetry: StateFlow<DspTelemetryState> = _telemetry.asStateFlow()

  private val _activeSettings = MutableStateFlow(DspSettings())
  val activeSettings: StateFlow<DspSettings> = _activeSettings.asStateFlow()

  // Búfer reutilizable de 10 bandas para evitar asignaciones en ráfagas de control UI
  private val scratchBandGainsDb = FloatArray(10)
  private val settingsLock = Any()

  private var lastObservedBlockCounter: Long = -1L

  init {
    startTelemetryPolling()
  }

  /**
   * Publica y acopla el `audioSessionId` activo de ExoPlayer al motor DSP y al puente
   * de efectos de sesión (`BassBoost` / `Virtualizer`). Cuando el ID cambia o se libera (0),
   * los efectos previos se liberan de forma segura sin fugas.
   */
  fun updateAudioSessionId(rawSessionId: Int) {
    val normalized = AudioSessionIdNormalizer.normalize(rawSessionId)
    val currentSettings = _activeSettings.value
    if (normalized > 0) {
      sessionEffectsBridge.bindToSession(normalized, currentSettings)
    } else {
      sessionEffectsBridge.release()
    }
    if (_audioSessionId.value != normalized) {
      _audioSessionId.value = normalized
    }
    val boundNow = sessionEffectsBridge.bindingState.value.isBound
    if (_telemetry.value.activeAudioSessionId != normalized || _telemetry.value.isSessionBound != boundNow) {
      _telemetry.value =
        _telemetry.value.copy(
          activeAudioSessionId = normalized,
          isSessionBound = boundNow,
        )
    }
    // Re-armonizar ganancia software/hardware cuando cambia el acoplamiento de sesión
    applySettingsToAudioProcessor(currentSettings)
  }

  /**
   * Libera explícitamente los efectos nativos asociados a la sesión de audio activa.
   */
  fun releaseSessionEffects() {
    sessionEffectsBridge.release()
    _audioSessionId.value = 0
    _telemetry.value =
      _telemetry.value.copy(
        activeAudioSessionId = 0,
        isSessionBound = false,
      )
  }

  /**
   * Notifica al controlador si la reproducción está activa. Cuando es `false`, la corrutina
   * de telemetría decae suavemente los medidores a cero y se suspende sin consumir CPU.
   */
  fun setPlaybackActive(isPlaying: Boolean) {
    isPlayingFlow.value = isPlaying
  }

  /**
   * Consulta segura del Spatializer de hardware en Android 13+ (API 33+).
   */
  fun isHardwareSpatializerAvailable(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      return runCatching {
          val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
          val spatializer = audioManager?.spatializer
          spatializer != null && spatializer.isAvailable && spatializer.isEnabled
        }
        .getOrDefault(false)
    }
    return false
  }

  /**
   * Aplica los ajustes completos del usuario al procesador PCM en tiempo real y al puente de
   * efectos del `audioSessionId` activo sin asignaciones por llamada.
   */
  fun applySettings(settings: DspSettings) {
    _activeSettings.value = settings
    if (_audioSessionId.value > 0 && !sessionEffectsBridge.bindingState.value.isBound) {
      sessionEffectsBridge.bindToSession(_audioSessionId.value, settings)
    } else {
      sessionEffectsBridge.applySettings(settings)
    }
    applySettingsToAudioProcessor(settings)
  }

  private fun applySettingsToAudioProcessor(settings: DspSettings) {
    synchronized(settingsLock) {
      for (idx in 0 until 10) {
        val mb = settings.bandLevelsMb.getOrElse(idx) { 0 }
        scratchBandGainsDb[idx] = (mb / 100f).coerceIn(-12f, 12f)
      }
      audioProcessor.setDspEnabled(settings.dspEnabled)
      audioProcessor.setEqEnabled(settings.eqEnabled)
      audioProcessor.setEqBandGainsDb(scratchBandGainsDb)
    }
    audioProcessor.setPreAmpParams(
      preAmpDb = settings.preAmpDb,
      autoPreAmpEnabled = settings.autoPreAmpEnabled,
    )

    val matchedProfile = DspPresets.findById(settings.activePresetId)
    val crossfeed = matchedProfile?.crossfeedAmount ?: 0.11f
    val airExtra = matchedProfile?.airExtraDb ?: 0.0f

    // Evita doble saturación cuando el hardware Android ya aplica BassBoost/Virtualizer en la sesión
    val binding = sessionEffectsBridge.bindingState.value
    val swBassScale = if (binding.nativeBassBoostAttached) 0.35f else 1.0f
    val swSpatialScale = if (binding.nativeVirtualizerAttached) 0.55f else 1.0f

    audioProcessor.setSpatialAndBassParams(
      bassBoostAmount = ((settings.bassBoostStrength / 1000f).coerceIn(0f, 1f)) * swBassScale,
      spatialEnabled = settings.spatialSurroundEnabled,
      spatialWidth = ((settings.spatialStrength / 1000f).coerceIn(0f, 1f)) * swSpatialScale,
      crossfeedAmount = crossfeed,
      airExtraDb = airExtra,
      bassBoostEnabled = settings.bassBoostEnabled,
    )
  }

  /**
   * Aplica inmediatamente un perfil psicoacústico completo al procesador de audio y a la sesión activa.
   */
  fun applyPresetProfile(profile: DspPresetProfile) {
    val updated =
      _activeSettings.value.copy(
        dspEnabled = true,
        eqEnabled = true,
        activePresetId = profile.id,
        bandLevelsMb = profile.toEqPreset().bandLevelsMb,
        bassBoostEnabled = profile.bassBoostEnabled,
        bassBoostStrength = profile.bassBoostStrength,
        spatialSurroundEnabled = profile.spatialEnabled,
        spatialStrength = profile.spatialStrength,
      )
    applySettings(updated)
  }

  fun setDspEnabled(enabled: Boolean) {
    applySettings(_activeSettings.value.copy(dspEnabled = enabled))
  }

  fun setEqEnabled(enabled: Boolean) {
    applySettings(_activeSettings.value.copy(eqEnabled = enabled))
  }

  fun setBassBoostEnabled(enabled: Boolean) {
    applySettings(_activeSettings.value.copy(bassBoostEnabled = enabled))
  }

  fun setBassBoostStrength(strength: Int) {
    val clean = strength.coerceIn(0, 1000)
    applySettings(_activeSettings.value.copy(bassBoostStrength = clean))
  }

  fun setVirtualizerEnabled(enabled: Boolean) {
    applySettings(_activeSettings.value.copy(spatialSurroundEnabled = enabled))
  }

  fun setVirtualizerStrength(strength: Int) {
    val clean = strength.coerceIn(0, 1000)
    applySettings(_activeSettings.value.copy(spatialStrength = clean))
  }

  /**
   * Actualiza una sola banda en vivo con suavizado de 12 ms libre de clics.
   */
  fun updateSingleBandMillibels(bandIndex: Int, millibels: Int) {
    val clamped = millibels.coerceIn(-1200, 1200)
    audioProcessor.setEqBandGainDb(bandIndex, clamped / 100f)
    val current = _activeSettings.value
    if (bandIndex in 0..9) {
      val updatedBands =
        current.bandLevelsMb.toMutableList().apply {
          if (bandIndex < size) this[bandIndex] = clamped
        }
      _activeSettings.value = current.copy(activePresetId = "manual", bandLevelsMb = updatedBands)
    }
  }

  /**
   * Ajusta en vivo el Pre-Amp (-12..+6 dB) y el modo Auto-PreAmp con transición suave de 12 ms.
   */
  fun setPreAmpParams(preAmpDb: Float, autoPreAmpEnabled: Boolean) {
    val clean = if (preAmpDb.isFinite()) preAmpDb.coerceIn(-12.0f, 6.0f) else 0.0f
    audioProcessor.setPreAmpParams(clean, autoPreAmpEnabled)
    _activeSettings.value =
      _activeSettings.value.copy(preAmpDb = clean, autoPreAmpEnabled = autoPreAmpEnabled)
  }

  /**
   * Controla la ganancia suave de transición (crossfade de potencia constante / fade de sleep timer).
   */
  fun setTransitionGain(gain: Float) {
    audioProcessor.setTransitionGain(gain)
  }

  private fun startTelemetryPolling() {
    telemetryJob?.cancel()
    telemetryJob =
      scope.launch {
        var cachedHwSpatializer = isHardwareSpatializerAvailable()
        var hwCheckDivider = 0

        // Publicar estado inicial de hardware una vez al arranque
        _telemetry.value =
          _telemetry.value.copy(
            sampleRateHz = audioProcessor.telemetrySampleRateHz,
            channelCount = audioProcessor.telemetryChannelCount,
            isHardwareSpatializerAvailable = cachedHwSpatializer,
            activeHeadroomDb = audioProcessor.telemetryHeadroomDb,
          )

        while (isActive) {
          // Suspender completamente mientras no exista reproducción activa (0% CPU en reposo)
          isPlayingFlow.first { it }
          hwCheckDivider = 0

          while (isActive && isPlayingFlow.value) {
            if (hwCheckDivider == 0) {
              cachedHwSpatializer = isHardwareSpatializerAvailable()
              hwCheckDivider = 24 // Revalidar hardware ~cada 2 s
            } else {
              hwCheckDivider--
            }

            // Lectura directa de variables primitivas @Volatile sin instanciar snapshots intermedios
            val blockCounter = audioProcessor.telemetryBlockCounter
            val isAudioFlowing = blockCounter != lastObservedBlockCounter
            if (isAudioFlowing) {
              lastObservedBlockCounter = blockCounter
            }

            val prev = _telemetry.value
            val nextRmsL =
              if (isAudioFlowing) audioProcessor.telemetryRmsLeft
              else (prev.rmsLeft * 0.65f).takeIf { it > 0.005f } ?: 0f
            val nextRmsR =
              if (isAudioFlowing) audioProcessor.telemetryRmsRight
              else (prev.rmsRight * 0.65f).takeIf { it > 0.005f } ?: 0f
            val nextPeak =
              if (isAudioFlowing) audioProcessor.telemetryPeakEnergy
              else (prev.peakEnergy * 0.65f).takeIf { it > 0.005f } ?: 0f
            val nextBass =
              if (isAudioFlowing) audioProcessor.telemetryBassEnergy
              else (prev.bassEnergy * 0.65f).takeIf { it > 0.005f } ?: 0f
            val nextMid =
              if (isAudioFlowing) audioProcessor.telemetryMidEnergy
              else (prev.midEnergy * 0.65f).takeIf { it > 0.005f } ?: 0f
            val nextTreble =
              if (isAudioFlowing) audioProcessor.telemetryTrebleEnergy
              else (prev.trebleEnergy * 0.65f).takeIf { it > 0.005f } ?: 0f
            val limiterActive = isAudioFlowing && audioProcessor.telemetryLimiterActive
            val nextGainReductionDb =
              if (isAudioFlowing) audioProcessor.telemetryGainReductionDb
              else (prev.gainReductionDb * 0.6f).takeIf { it > 0.05f } ?: 0f

            _telemetry.value =
              DspTelemetryState(
                sampleRateHz = audioProcessor.telemetrySampleRateHz,
                channelCount = audioProcessor.telemetryChannelCount,
                isHardwareSpatializerAvailable = cachedHwSpatializer,
                rmsLeft = nextRmsL,
                rmsRight = nextRmsR,
                peakEnergy = nextPeak,
                isLimiterActive = limiterActive,
                gainReductionDb = nextGainReductionDb,
                activeHeadroomDb = audioProcessor.telemetryHeadroomDb,
                activeAudioSessionId = _audioSessionId.value,
                isSessionBound = sessionEffectsBridge.bindingState.value.isBound,
                bassEnergy = nextBass,
                midEnergy = nextMid,
                trebleEnergy = nextTreble,
              )

            delay(TELEMETRY_POLL_INTERVAL_MS)
          }

          // Al pausar: restablecer medidores a cero de forma limpia antes de volver a suspender
          val current = _telemetry.value
          if (current.rmsLeft > 0f ||
            current.rmsRight > 0f ||
            current.peakEnergy > 0f ||
            current.bassEnergy > 0f ||
            current.midEnergy > 0f ||
            current.trebleEnergy > 0f ||
            current.isLimiterActive ||
            current.gainReductionDb > 0f
          ) {
            _telemetry.value =
              current.copy(
                rmsLeft = 0f,
                rmsRight = 0f,
                peakEnergy = 0f,
                bassEnergy = 0f,
                midEnergy = 0f,
                trebleEnergy = 0f,
                isLimiterActive = false,
                gainReductionDb = 0f,
              )
          }
        }
      }
  }

  companion object {
    private const val TELEMETRY_POLL_INTERVAL_MS = 85L

    @Volatile private var INSTANCE: DspController? = null

    fun getInstance(context: Context): DspController {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE ?: DspController(context.applicationContext).also { INSTANCE = it }
        }
    }

    internal fun createForTesting(
      context: Context,
      sessionEffectsBridge: AudioSessionEffectBridge,
    ): DspController = DspController(context.applicationContext, sessionEffectsBridge)
  }
}

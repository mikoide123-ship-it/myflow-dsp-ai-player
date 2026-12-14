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
 * el servicio de reproducción Media3 y el ViewModel/UI de Jetpack Compose.
 */
@OptIn(UnstableApi::class)
class DspController private constructor(private val appContext: Context) {

  val audioProcessor: ImmersiveDspAudioProcessor = ImmersiveDspAudioProcessor()

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var telemetryJob: Job? = null

  private val isPlayingFlow = MutableStateFlow(false)

  private val _audioSessionId = MutableStateFlow(0)
  val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

  private val _telemetry = MutableStateFlow(DspTelemetryState())
  val telemetry: StateFlow<DspTelemetryState> = _telemetry.asStateFlow()

  private val _activeSettings = MutableStateFlow(DspSettings())
  val activeSettings: StateFlow<DspSettings> = _activeSettings.asStateFlow()

  private var lastObservedBlockCounter: Long = -1L

  init {
    startTelemetryPolling()
  }

  /**
   * Publica el audioSessionId activo de ExoPlayer para que futuros módulos DSP o AudioEffects
   * nativos puedan acoplarse directamente a la sesión de salida.
   */
  fun updateAudioSessionId(rawSessionId: Int) {
    val normalized = AudioSessionIdNormalizer.normalize(rawSessionId)
    if (_audioSessionId.value != normalized) {
      _audioSessionId.value = normalized
    }
    if (_telemetry.value.activeAudioSessionId != normalized) {
      _telemetry.value = _telemetry.value.copy(activeAudioSessionId = normalized)
    }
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
   * Aplica los ajustes completos del usuario al procesador PCM en tiempo real sin bloqueos.
   */
  fun applySettings(settings: DspSettings) {
    _activeSettings.value = settings
    val gainsDb = FloatArray(10) { idx ->
      val mb = settings.bandLevelsMb.getOrElse(idx) { 0 }
      (mb / 100f).coerceIn(-12f, 12f)
    }
    audioProcessor.setEqBandGainsDb(gainsDb)
    audioProcessor.setPreAmpParams(
      preAmpDb = settings.preAmpDb,
      autoPreAmpEnabled = settings.autoPreAmpEnabled,
    )

    val matchedProfile = DspPresets.findById(settings.activePresetId)
    val crossfeed = matchedProfile?.crossfeedAmount ?: 0.11f
    val airExtra = matchedProfile?.airExtraDb ?: 0.0f

    audioProcessor.setSpatialAndBassParams(
      bassBoostAmount = (settings.bassBoostStrength / 1000f).coerceIn(0f, 1f),
      spatialEnabled = settings.spatialSurroundEnabled,
      spatialWidth = (settings.spatialStrength / 1000f).coerceIn(0f, 1f),
      crossfeedAmount = crossfeed,
      airExtraDb = airExtra,
    )
  }

  /**
   * Aplica inmediatamente un perfil psicoacústico completo al procesador de audio.
   */
  fun applyPresetProfile(profile: DspPresetProfile) {
    val gainsDb = FloatArray(10) { idx -> profile.bandGainsDb.getOrElse(idx) { 0f } }
    audioProcessor.setEqBandGainsDb(gainsDb)
    audioProcessor.setSpatialAndBassParams(
      bassBoostAmount = profile.bassBoostAmount,
      spatialEnabled = profile.spatialEnabled,
      spatialWidth = profile.spatialWidth,
      crossfeedAmount = profile.crossfeedAmount,
      airExtraDb = profile.airExtraDb,
    )
  }

  /**
   * Actualiza una sola banda en vivo con suavizado de 12 ms libre de clics.
   */
  fun updateSingleBandMillibels(bandIndex: Int, millibels: Int) {
    audioProcessor.setEqBandGainDb(bandIndex, (millibels / 100f).coerceIn(-12f, 12f))
  }

  /**
   * Ajusta en vivo el Pre-Amp (-12..+6 dB) y el modo Auto-PreAmp con transición suave de 12 ms.
   */
  fun setPreAmpParams(preAmpDb: Float, autoPreAmpEnabled: Boolean) {
    audioProcessor.setPreAmpParams(preAmpDb, autoPreAmpEnabled)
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
              )

            delay(TELEMETRY_POLL_INTERVAL_MS)
          }

          // Al pausar: restablecer medidores a cero de forma limpia antes de volver a suspender
          val current = _telemetry.value
          if (current.rmsLeft > 0f ||
            current.rmsRight > 0f ||
            current.peakEnergy > 0f ||
            current.isLimiterActive ||
            current.gainReductionDb > 0f
          ) {
            _telemetry.value =
              current.copy(
                rmsLeft = 0f,
                rmsRight = 0f,
                peakEnergy = 0f,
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
  }
}

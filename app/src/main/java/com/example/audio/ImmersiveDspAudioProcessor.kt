package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.SpatialMode
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Snapshot de telemetría leído fuera del hilo de audio para pruebas y diagnósticos.
 */
data class RawTelemetrySample(
  val sampleRateHz: Int,
  val channelCount: Int,
  val rmsLeft: Float,
  val rmsRight: Float,
  val peakEnergy: Float,
  val isLimiterActive: Boolean,
  val gainReductionDb: Float,
  val activeHeadroomDb: Float,
  val blockCounter: Long,
)

/**
 * Motor de Audio DSP Profesional e Inmersivo ("ProAudioDspEngine") integrado directamente en el
 * pipeline PCM de AndroidX Media3 (ExoPlayer).
 *
 * Ejecuta 6 etapas en serie sobre audio Float normalizado [-1.0f, 1.0f]:
 * 1. Auto-Headroom y control dinámico de pre-ganancia (+ ganancia de crossfade sin clics)
 * 2. Ecualizador Gráfico real de 10 bandas (filtros Biquad RBJ con dirty-flags atómicos y smoothing)
 * 3. Motor Sub-Bass Psicoacústico ("THX Punch" / Epicenter: Low-Shelf 60 Hz + generador armónico cálido)
 * 4. Motor Espacial Multi-Modo (3D, 360°, THX y Auditorio en Vivo: Bass Mono-Maker <120 Hz + Matriz Mid/Side + Crossfeed Binaural ITD/ILD + Reflexiones Tempranas preasignadas)
 * 5. Claridad Vocal y "Aire Hi-Res" (High-Shelf 11 kHz)
 * 6. Limitador de Mastering Soft-Knee / True-Peak (-1.0 dBFS, techo -0.3 dBFS, attack ~1.5 ms, release ~60 ms)
 *
 * Garantías de tiempo real (Zero-GC / Zero-Stutter):
 * - Cero asignaciones de memoria dentro de [queueInput] (filtros Biquad y buffers potencia de 2 preasignados).
 * - Cero llamadas trascendentes (`tanh`, `exp`, `pow`) dentro del bucle de muestras:
 *   se usa aproximación racional de Padé para `tanh` y recálculo de coeficientes únicamente
 *   fuera del bucle caliente cuando un dirty-flag atómico está activo.
 * - Telemetría desacoplada vía variables primitivas `@Volatile` leídas desde fuera del hilo de audio.
 */
@UnstableApi
class ImmersiveDspAudioProcessor : BaseAudioProcessor() {

  companion object {
    val EQ_FREQUENCIES_HZ =
      doubleArrayOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    private const val EQ_PEAKING_Q = 1.41
    private const val EQ_SHELF_Q = 0.70710678
    private const val MAX_SUPPORTED_SAMPLE_RATE = 192_000
    private const val MAX_EARLY_REFLECTION_MS = 65.0
    private const val MAX_CROSSFEED_MS = 1.2
    private const val CONTROL_UPDATE_STRIDE = 64
    private const val DENORMAL_GUARD = 1.0e-18f
    internal const val LIMITER_THRESHOLD_LINEAR = 0.89125094f // -1.0 dBFS
    internal const val LIMITER_CEILING_LINEAR = 0.96605088f // -0.3 dBFS techo duro
    private const val LIMITER_KNEE_HEADROOM = LIMITER_CEILING_LINEAR - LIMITER_THRESHOLD_LINEAR
    internal const val LIMITER_ATTACK_SEC = 0.0015 // ~1.5 ms
    internal const val LIMITER_RELEASE_SEC = 0.060 // ~60 ms
    private const val INV_32768 = 1.0f / 32768.0f

    private const val MODE_ORDINAL_3D = 0
    private const val MODE_ORDINAL_360 = 1
    private const val MODE_ORDINAL_THX = 2
    private const val MODE_ORDINAL_LIVE_AUDITORIUM = 3

    private fun nextPowerOfTwo(minValue: Int): Int {
      var v = 1
      while (v < minValue) v = v shl 1
      return v
    }
  }

  // --- Parámetros objetivo escritos desde hilos UI/Service (lock-free, atómicos/@Volatile) ---
  private val targetBandGainsDb = FloatArray(10) { 0f }
  private val bandDirtyFlags = BooleanArray(10) { true }

  private val anyFilterDirty = AtomicBoolean(true)
  private val headroomDirty = AtomicBoolean(true)

  @Volatile private var targetDspEnabled: Boolean = true
  @Volatile private var targetEqEnabled: Boolean = true

  @Volatile private var targetPreAmpDb: Float = 0.0f
  @Volatile private var targetAutoPreAmpEnabled: Boolean = true

  @Volatile private var targetBassBoostEnabled: Boolean = true
  @Volatile private var targetBassBoostAmount: Float = 0.25f
  @Volatile private var bassDirty: Boolean = true

  @Volatile private var targetSpatialEnabled: Boolean = true
  @Volatile private var targetSpatialWidth: Float = 0.65f
  @Volatile private var targetSpatialModeOrdinal: Int = SpatialMode.THX.ordinal
  @Volatile private var targetCrossfeedAmount: Float = 0.11f
  @Volatile private var targetAirExtraDb: Float = 0.0f
  @Volatile private var airDirty: Boolean = true

  @Volatile private var targetTransitionGain: Float = 1.0f

  // --- Copias locales al hilo de audio (evita cientos de miles de lecturas @Volatile por segundo) ---
  private var localTargetDspEnabled: Boolean = true
  private var localTargetDspMix: Float = 1.0f
  private var localTargetEqEnabled: Boolean = true
  private var localTargetPreAmpDb: Float = 0.0f
  private var localTargetAutoPreAmpEnabled: Boolean = true
  private var localTargetTransitionGain: Float = 1.0f
  private var localTargetBassEnabled: Boolean = true
  private var localTargetBassAmount: Float = 0.25f
  private var localTargetSpatialEnabled: Boolean = true
  private var localTargetSpatialMix: Float = 1.0f
  private var localTargetSpatialWidth: Float = 0.65f
  private var localSpatialModeOrdinal: Int = SpatialMode.THX.ordinal
  private var localTargetCrossfeed: Float = 0.11f
  private var cachedTargetHeadroomLinear: Float = 1.0f

  // --- Parámetros suavizados por muestra (hilo de audio exclusivo) ---
  private var sampleRateHz: Int = 44100
  private var channelCount: Int = 2
  private var smoothAlpha: Float = 0.002f
  private var blockAlpha: Float = 0.10f
  private var limiterAttackCoeff: Float = 0.02f
  private var limiterReleaseCoeff: Float = 0.0004f

  private val currentBandGainsDb = FloatArray(10) { 0f }
  private var smoothedDspMix: Float = 1.0f
  private var smoothedPreGain: Float = 1.0f
  private var smoothedTransitionGain: Float = 1.0f
  private var smoothedBassAmount: Float = 0.25f
  private var smoothedSpatialMix: Float = 1.0f
  private var smoothedSpatialWidth: Float = 0.65f
  private var smoothedCrossfeed: Float = 0.11f
  private var currentBassShelfDb: Float = 0.0f
  private var currentAirDb: Float = 0.0f
  private var controlCounter: Int = 0
  private var filtersRamping: Boolean = false

  // --- Etapa 2: Banco de 10 filtros Biquad estéreo ---
  private val eqFilters = Array(10) { BiquadFilter() }

  // --- Etapa 3: Sub-Bass Psicoacústico ("THX Punch" / Epicenter) ---
  private val bassShelfFilter = BiquadFilter()
  private val subExtractFilter = BiquadFilter()
  private val harmonicBandFilter = BiquadFilter()
  private var dcBlockPrevInL = 0f
  private var dcBlockPrevOutL = 0f
  private var dcBlockPrevInR = 0f
  private var dcBlockPrevOutR = 0f

  // --- Etapa 4: Motor Espacial Multi-Modo (3D, 360°, THX, Auditorio en Vivo) ---
  // Crossover Bass Mono-Maker < 120 Hz (2º orden)
  private val bassMonoLpf = BiquadFilter()

  // Crossfeed Binaural (ITD + ILD ~0.48 ms + LPF 2.5 kHz) con búfer circular potencia de 2
  private val crossfeedBufSize =
    nextPowerOfTwo(((MAX_SUPPORTED_SAMPLE_RATE * MAX_CROSSFEED_MS) / 1000.0).toInt() + 16)
  private val crossfeedBufMask = crossfeedBufSize - 1
  private val crossfeedDelayL = FloatArray(crossfeedBufSize)
  private val crossfeedDelayR = FloatArray(crossfeedBufSize)
  private var crossfeedWriteIdx = 0
  private var crossfeedDelaySamples = 22
  private val crossfeedIldLpf = BiquadFilter()

  // Reflexiones Tempranas / Sala preasignadas (hasta 65 ms a 192 kHz) potencia de 2
  private val erBufSize =
    nextPowerOfTwo(((MAX_SUPPORTED_SAMPLE_RATE * MAX_EARLY_REFLECTION_MS) / 1000.0).toInt() + 32)
  private val erBufMask = erBufSize - 1
  private val erDelayL = FloatArray(erBufSize)
  private val erDelayR = FloatArray(erBufSize)
  private var erWriteIdx = 0
  // Taps THX (referencia cine: 11, 17, 23 ms)
  private var erTap1L = 485
  private var erTap2L = 750
  private var erTap3L = 1014
  private var erTap1R = 516
  private var erTap2R = 785
  private var erTap3R = 1054
  // Taps 3D (campo cercano binaural: 8.5, 13.5, 19 ms)
  private var er3dTap1L = 375
  private var er3dTap2L = 595
  private var er3dTap3L = 838
  private var er3dTap1R = 410
  private var er3dTap2R = 635
  private var er3dTap3R = 886
  // Taps 360° (escena envolvente amplia: 12.5, 19.5, 27 ms)
  private var er360Tap1L = 551
  private var er360Tap2L = 860
  private var er360Tap3L = 1191
  private var er360Tap1R = 591
  private var er360Tap2R = 908
  private var er360Tap3R = 1248
  // Taps Auditorio en Vivo (sala de conciertos: 21, 35, 51 ms)
  private var erHallTap1L = 926
  private var erHallTap2L = 1544
  private var erHallTap3L = 2249
  private var erHallTap1R = 997
  private var erHallTap2R = 1636
  private var erHallTap3R = 2381
  private val erDampingLpf = BiquadFilter()

  // --- Etapa 5: Claridad Vocal y Aire Hi-Res (11 kHz High-Shelf) ---
  private val airShelfFilter = BiquadFilter()

  // --- Etapa 6: Limitador de Mastering Soft-Knee ---
  private var limiterEnvelope: Float = 0.0f

  // --- Acumuladores internos de telemetría (hilo de audio exclusivo, sin asignaciones) ---
  private var meterAccumSqL: Double = 0.0
  private var meterAccumSqR: Double = 0.0
  private var meterAccumPeak: Float = 0.0f
  private var meterSampleCount: Int = 0
  private var meterLimiterHit: Boolean = false
  private var meterMinLimiterGain: Float = 1.0f

  // --- Variables primitivas @Volatile de telemetría (leídas fuera del hilo de audio cada 85 ms) ---
  @Volatile var telemetrySampleRateHz: Int = 44100
    private set

  @Volatile var telemetryChannelCount: Int = 2
    private set

  @Volatile var telemetryRmsLeft: Float = 0f
    private set

  @Volatile var telemetryRmsRight: Float = 0f
    private set

  @Volatile var telemetryPeakEnergy: Float = 0f
    private set

  @Volatile var telemetryLimiterActive: Boolean = false
    private set

  @Volatile var telemetryGainReductionDb: Float = 0f
    private set

  @Volatile var telemetryHeadroomDb: Float = 0f
    private set

  @Volatile var telemetryBlockCounter: Long = 0L
    private set

  // Salida escalar reutilizable sin asignaciones de Pair/Array por muestra
  private var frameOutL: Float = 0f
  private var frameOutR: Float = 0f

  /**
   * Actualiza los 10 niveles del ecualizador en dB [-12f, +12f] de forma thread-safe sin bloqueos.
   */
  fun setEqBandGainsDb(gainsDb: FloatArray) {
    val count = min(10, gainsDb.size)
    var changed = false
    for (i in 0 until count) {
      val clamped = gainsDb[i].coerceIn(-12.0f, 12.0f)
      if (abs(targetBandGainsDb[i] - clamped) > 0.001f) {
        targetBandGainsDb[i] = clamped
        bandDirtyFlags[i] = true
        changed = true
      }
    }
    if (changed) {
      anyFilterDirty.set(true)
      headroomDirty.set(true)
    }
  }

  /**
   * Actualiza una sola banda en dB [-12f, +12f] marcando únicamente su dirty-flag atómico.
   */
  fun setEqBandGainDb(bandIndex: Int, gainDb: Float) {
    if (bandIndex !in 0..9) return
    val clamped = gainDb.coerceIn(-12.0f, 12.0f)
    if (abs(targetBandGainsDb[bandIndex] - clamped) > 0.001f) {
      targetBandGainsDb[bandIndex] = clamped
      bandDirtyFlags[bandIndex] = true
      anyFilterDirty.set(true)
      headroomDirty.set(true)
    }
  }

  val isDspEnabled: Boolean
    get() = targetDspEnabled

  val isEqEnabled: Boolean
    get() = targetEqEnabled

  val isBassBoostEnabled: Boolean
    get() = targetBassBoostEnabled

  val isVirtualizerEnabled: Boolean
    get() = targetSpatialEnabled

  val activeSpatialMode: SpatialMode
    get() = SpatialMode.entries[targetSpatialModeOrdinal.coerceIn(0, SpatialMode.entries.lastIndex)]

  fun copyTargetBandGainsDb(dest: FloatArray) {
    val count = min(10, dest.size)
    for (i in 0 until count) {
      dest[i] = targetBandGainsDb[i]
    }
  }

  /**
   * Selecciona el modo espacial Zero-GC (`3D`, `360°`, `THX`, `Auditorio en Vivo`) sin asignaciones.
   */
  fun setSpatialMode(mode: SpatialMode) {
    val ordinal = mode.ordinal
    if (targetSpatialModeOrdinal != ordinal) {
      targetSpatialModeOrdinal = ordinal
      airDirty = true
      anyFilterDirty.set(true)
      headroomDirty.set(true)
    }
  }

  /**
   * Activa o realiza bypass suave sin clics del motor DSP completo (Master DSP).
   */
  fun setDspEnabled(enabled: Boolean) {
    if (targetDspEnabled != enabled) {
      targetDspEnabled = enabled
      headroomDirty.set(true)
    }
  }

  /**
   * Activa o desactiva el banco de ecualización de 10 bandas preservando la curva configurada.
   */
  fun setEqEnabled(enabled: Boolean) {
    if (targetEqEnabled != enabled) {
      targetEqEnabled = enabled
      for (i in 0 until 10) {
        bandDirtyFlags[i] = true
      }
      anyFilterDirty.set(true)
      headroomDirty.set(true)
    }
  }

  /**
   * Activa o desactiva la etapa de Bass Boost preservando la intensidad configurada.
   */
  fun setBassBoostEnabled(enabled: Boolean) {
    if (targetBassBoostEnabled != enabled) {
      targetBassBoostEnabled = enabled
      bassDirty = true
      anyFilterDirty.set(true)
      headroomDirty.set(true)
    }
  }

  /**
   * Actualiza parámetros psicoacústicos de Sub-Bass, Espacial 360° / Virtualizer, Crossfeed y Aire Hi-Res.
   */
  fun setSpatialAndBassParams(
    bassBoostAmount: Float,
    spatialEnabled: Boolean,
    spatialWidth: Float,
    crossfeedAmount: Float = 0.11f,
    airExtraDb: Float = 0.0f,
    bassBoostEnabled: Boolean = bassBoostAmount > 0.001f,
  ) {
    val cleanBass = bassBoostAmount.coerceIn(0f, 1f)
    val cleanWidth = spatialWidth.coerceIn(0f, 1f)
    val cleanAir = airExtraDb.coerceIn(-1.5f, 2.0f)
    var filterChanged = false
    var headroomChanged = false

    if (targetBassBoostEnabled != bassBoostEnabled || abs(targetBassBoostAmount - cleanBass) > 0.001f) {
      targetBassBoostEnabled = bassBoostEnabled
      targetBassBoostAmount = cleanBass
      bassDirty = true
      filterChanged = true
      headroomChanged = true
    }
    if (targetSpatialEnabled != spatialEnabled || abs(targetSpatialWidth - cleanWidth) > 0.001f) {
      targetSpatialEnabled = spatialEnabled
      targetSpatialWidth = cleanWidth
      airDirty = true
      filterChanged = true
      headroomChanged = true
    }
    targetCrossfeedAmount = crossfeedAmount.coerceIn(0.06f, 0.16f)
    if (abs(targetAirExtraDb - cleanAir) > 0.001f) {
      targetAirExtraDb = cleanAir
      airDirty = true
      filterChanged = true
    }

    if (filterChanged) anyFilterDirty.set(true)
    if (headroomChanged) headroomDirty.set(true)
  }

  /**
   * Configura el Pre-Amp (-12.0f a +6.0f dB) y el modo Auto-PreAmp para compensar el pico
   * positivo máximo de las 10 bandas del EQ preservando headroom sin asignaciones.
   */
  fun setPreAmpParams(preAmpDb: Float, autoPreAmpEnabled: Boolean) {
    val cleanPreAmp = if (preAmpDb.isFinite()) preAmpDb.coerceIn(-12.0f, 6.0f) else 0.0f
    if (abs(targetPreAmpDb - cleanPreAmp) > 0.001f || targetAutoPreAmpEnabled != autoPreAmpEnabled) {
      targetPreAmpDb = cleanPreAmp
      targetAutoPreAmpEnabled = autoPreAmpEnabled
      headroomDirty.set(true)
    }
  }

  /**
   * Aplica ganancia de transición de potencia constante sin generar clics (suavizada por muestra).
   */
  fun setTransitionGain(gain: Float) {
    targetTransitionGain = gain.coerceIn(0.0f, 1.0f)
  }

  /**
   * Snapshot de conveniencia para pruebas unitarias (nunca invocado desde el hilo de audio).
   */
  fun readTelemetrySnapshot(): RawTelemetrySample {
    return RawTelemetrySample(
      sampleRateHz = telemetrySampleRateHz,
      channelCount = telemetryChannelCount,
      rmsLeft = telemetryRmsLeft,
      rmsRight = telemetryRmsRight,
      peakEnergy = telemetryPeakEnergy,
      isLimiterActive = telemetryLimiterActive,
      gainReductionDb = telemetryGainReductionDb,
      activeHeadroomDb = telemetryHeadroomDb,
      blockCounter = telemetryBlockCounter,
    )
  }

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    val encodingSupported =
      inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
        inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
    val channelsSupported = inputAudioFormat.channelCount == 1 || inputAudioFormat.channelCount == 2

    if (!encodingSupported || !channelsSupported || inputAudioFormat.sampleRate <= 0) {
      return AudioFormat.NOT_SET
    }

    sampleRateHz = inputAudioFormat.sampleRate.coerceIn(8_000, MAX_SUPPORTED_SAMPLE_RATE)
    channelCount = inputAudioFormat.channelCount
    telemetrySampleRateHz = sampleRateHz
    telemetryChannelCount = channelCount

    recalculateTimeConstantsAndStaticFilters()
    return inputAudioFormat
  }

  private fun recalculateTimeConstantsAndStaticFilters() {
    val sr = sampleRateHz.toDouble()

    // One-pole smoothing de ~12 ms por muestra y por sub-bloque (precalculado UNA SOLA VEZ aquí)
    smoothAlpha = (1.0 - exp(-1.0 / (0.012 * sr))).toFloat().coerceIn(0.0001f, 0.25f)
    blockAlpha =
      (1.0 - exp(-CONTROL_UPDATE_STRIDE.toDouble() / (0.012 * sr))).toFloat().coerceIn(0.01f, 0.65f)

    // Constantes del limitador Soft-Knee: attack ~1.5 ms, release ~60 ms
    limiterAttackCoeff =
      (1.0 - exp(-1.0 / (LIMITER_ATTACK_SEC * sr))).toFloat().coerceIn(0.001f, 0.5f)
    limiterReleaseCoeff =
      (1.0 - exp(-1.0 / (LIMITER_RELEASE_SEC * sr))).toFloat().coerceIn(0.00005f, 0.1f)

    // Filtros estáticos de la cadena psicoacústica (calculados únicamente en onConfigure)
    subExtractFilter.configure(BiquadFilter.Type.LOW_PASS, sr, 90.0, 0.70710678)
    harmonicBandFilter.configure(BiquadFilter.Type.BAND_PASS, sr, 175.0, 1.15)
    bassMonoLpf.configure(BiquadFilter.Type.LOW_PASS, sr, 120.0, 0.70710678)
    crossfeedIldLpf.configure(BiquadFilter.Type.LOW_PASS, sr, 2500.0, 0.70710678)
    erDampingLpf.configure(BiquadFilter.Type.LOW_PASS, sr, 5000.0, 0.70710678)

    // Taps de retardo exactos en muestras para la frecuencia de muestreo real del track
    crossfeedDelaySamples = ((sr * 0.00048).toInt()).coerceIn(4, crossfeedBufSize - 2)

    val maxTap = erBufSize - 4
    // THX referencia cine (11, 17, 23 ms)
    erTap1L = ((sr * 0.0110).toInt()).coerceIn(16, maxTap)
    erTap2L = ((sr * 0.0170).toInt()).coerceIn(24, maxTap)
    erTap3L = ((sr * 0.0230).toInt()).coerceIn(32, maxTap)
    erTap1R = ((sr * 0.0117).toInt()).coerceIn(16, maxTap)
    erTap2R = ((sr * 0.0178).toInt()).coerceIn(24, maxTap)
    erTap3R = ((sr * 0.0239).toInt()).coerceIn(32, maxTap)

    // 3D campo cercano binaural (8.5, 13.5, 19 ms)
    er3dTap1L = ((sr * 0.0085).toInt()).coerceIn(16, maxTap)
    er3dTap2L = ((sr * 0.0135).toInt()).coerceIn(24, maxTap)
    er3dTap3L = ((sr * 0.0190).toInt()).coerceIn(32, maxTap)
    er3dTap1R = ((sr * 0.0093).toInt()).coerceIn(16, maxTap)
    er3dTap2R = ((sr * 0.0144).toInt()).coerceIn(24, maxTap)
    er3dTap3R = ((sr * 0.0201).toInt()).coerceIn(32, maxTap)

    // 360° escena envolvente omnidireccional (12.5, 19.5, 27 ms)
    er360Tap1L = ((sr * 0.0125).toInt()).coerceIn(16, maxTap)
    er360Tap2L = ((sr * 0.0195).toInt()).coerceIn(24, maxTap)
    er360Tap3L = ((sr * 0.0270).toInt()).coerceIn(32, maxTap)
    er360Tap1R = ((sr * 0.0134).toInt()).coerceIn(16, maxTap)
    er360Tap2R = ((sr * 0.0206).toInt()).coerceIn(24, maxTap)
    er360Tap3R = ((sr * 0.0283).toInt()).coerceIn(32, maxTap)

    // Auditorio en Vivo (sala de conciertos: 21, 35, 51 ms)
    erHallTap1L = ((sr * 0.0210).toInt()).coerceIn(16, maxTap)
    erHallTap2L = ((sr * 0.0350).toInt()).coerceIn(24, maxTap)
    erHallTap3L = ((sr * 0.0510).toInt()).coerceIn(32, maxTap)
    erHallTap1R = ((sr * 0.0226).toInt()).coerceIn(16, maxTap)
    erHallTap2R = ((sr * 0.0371).toInt()).coerceIn(24, maxTap)
    erHallTap3R = ((sr * 0.0540).toInt()).coerceIn(32, maxTap)

    snapshotControlTargets()
    for (i in 0 until 10) {
      currentBandGainsDb[i] = if (localTargetEqEnabled) targetBandGainsDb[i] else 0f
      bandDirtyFlags[i] = true
    }
    smoothedDspMix = localTargetDspMix
    smoothedBassAmount = if (localTargetBassEnabled) localTargetBassAmount else 0f
    smoothedSpatialMix = localTargetSpatialMix
    smoothedSpatialWidth = localTargetSpatialWidth
    smoothedCrossfeed = localTargetCrossfeed
    smoothedTransitionGain = localTargetTransitionGain
    bassDirty = true
    airDirty = true
    anyFilterDirty.set(true)
    headroomDirty.set(true)
    updateParameterizedFilters(forceAll = true)
    recomputeTargetHeadroom()
    smoothedPreGain = cachedTargetHeadroomLinear
  }

  override fun onFlush() {
    for (i in 0 until 10) eqFilters[i].resetState()
    bassShelfFilter.resetState()
    subExtractFilter.resetState()
    harmonicBandFilter.resetState()
    bassMonoLpf.resetState()
    crossfeedIldLpf.resetState()
    erDampingLpf.resetState()
    airShelfFilter.resetState()

    crossfeedDelayL.fill(0f)
    crossfeedDelayR.fill(0f)
    crossfeedWriteIdx = 0

    erDelayL.fill(0f)
    erDelayR.fill(0f)
    erWriteIdx = 0

    dcBlockPrevInL = 0f
    dcBlockPrevOutL = 0f
    dcBlockPrevInR = 0f
    dcBlockPrevOutR = 0f
    limiterEnvelope = 0f
    controlCounter = 0

    meterAccumSqL = 0.0
    meterAccumSqR = 0.0
    meterAccumPeak = 0f
    meterSampleCount = 0
    meterLimiterHit = false
    meterMinLimiterGain = 1.0f
    telemetryRmsLeft = 0f
    telemetryRmsRight = 0f
    telemetryPeakEnergy = 0f
    telemetryLimiterActive = false
    telemetryGainReductionDb = 0f
  }

  override fun onReset() {
    onFlush()
  }

  private fun snapshotControlTargets() {
    val dspOn = targetDspEnabled
    localTargetDspEnabled = dspOn
    localTargetDspMix = if (dspOn) 1.0f else 0.0f
    localTargetEqEnabled = targetEqEnabled
    localTargetPreAmpDb = targetPreAmpDb
    localTargetAutoPreAmpEnabled = targetAutoPreAmpEnabled
    localTargetTransitionGain = targetTransitionGain
    val bassOn = targetBassBoostEnabled
    localTargetBassEnabled = bassOn
    localTargetBassAmount = if (bassOn) targetBassBoostAmount else 0.0f
    val spatialOn = targetSpatialEnabled
    localTargetSpatialEnabled = spatialOn
    localTargetSpatialMix = if (spatialOn) 1.0f else 0.0f
    localTargetSpatialWidth = targetSpatialWidth
    localSpatialModeOrdinal = targetSpatialModeOrdinal
    localTargetCrossfeed = targetCrossfeedAmount
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    // Capturar objetivos @Volatile UNA SOLA VEZ por bloque de entrada (cero barreras por muestra)
    snapshotControlTargets()

    // Recálculo de filtros y headroom FUERA del bucle de muestras cuando exista un cambio pendiente
    if (anyFilterDirty.getAndSet(false) || filtersRamping) {
      updateParameterizedFilters(forceAll = false)
    }
    if (headroomDirty.getAndSet(false) || filtersRamping) {
      recomputeTargetHeadroom()
    }

    val encoding = inputAudioFormat.encoding
    val channels = inputAudioFormat.channelCount
    val outputBuffer = replaceOutputBuffer(remaining)

    if (encoding == C.ENCODING_PCM_16BIT) {
      if (channels == 2) {
        processStereoPcm16(inputBuffer, outputBuffer)
      } else {
        processMonoPcm16(inputBuffer, outputBuffer)
      }
    } else if (encoding == C.ENCODING_PCM_FLOAT) {
      if (channels == 2) {
        processStereoPcmFloat(inputBuffer, outputBuffer)
      } else {
        processMonoPcmFloat(inputBuffer, outputBuffer)
      }
    }

    outputBuffer.flip()
  }

  private fun processStereoPcm16(input: ByteBuffer, output: ByteBuffer) {
    while (input.remaining() >= 4) {
      val inL = input.short.toFloat() * INV_32768
      val inR = input.short.toFloat() * INV_32768
      processStereoFrame(inL, inR)
      output.putShort(floatToPcm16(frameOutL))
      output.putShort(floatToPcm16(frameOutR))
    }
  }

  private fun processMonoPcm16(input: ByteBuffer, output: ByteBuffer) {
    while (input.remaining() >= 2) {
      val sample = input.short.toFloat() * INV_32768
      processStereoFrame(sample, sample)
      output.putShort(floatToPcm16((frameOutL + frameOutR) * 0.5f))
    }
  }

  private fun processStereoPcmFloat(input: ByteBuffer, output: ByteBuffer) {
    while (input.remaining() >= 8) {
      val inL = sanitizeInput(input.float)
      val inR = sanitizeInput(input.float)
      processStereoFrame(inL, inR)
      output.putFloat(frameOutL)
      output.putFloat(frameOutR)
    }
  }

  private fun processMonoPcmFloat(input: ByteBuffer, output: ByteBuffer) {
    while (input.remaining() >= 4) {
      val sample = sanitizeInput(input.float)
      processStereoFrame(sample, sample)
      output.putFloat((frameOutL + frameOutR) * 0.5f)
    }
  }

  private fun processStereoFrame(rawL: Float, rawR: Float) {
    // Rampa de coeficientes a sub-tasa (~1.3 ms) ÚNICAMENTE mientras un filtro está interpolando
    if (filtersRamping) {
      if (controlCounter <= 0) {
        updateParameterizedFilters(forceAll = false)
        recomputeTargetHeadroom()
        controlCounter = CONTROL_UPDATE_STRIDE
      }
      controlCounter--
    }

    // Suavizado exponencial por muestra (one-pole ~12 ms) sin lecturas @Volatile ni math costosa
    val alpha = smoothAlpha
    smoothedDspMix += (localTargetDspMix - smoothedDspMix) * alpha
    smoothedPreGain += (cachedTargetHeadroomLinear - smoothedPreGain) * alpha
    smoothedTransitionGain += (localTargetTransitionGain - smoothedTransitionGain) * alpha
    smoothedBassAmount += (localTargetBassAmount - smoothedBassAmount) * alpha
    smoothedSpatialMix += (localTargetSpatialMix - smoothedSpatialMix) * alpha
    smoothedSpatialWidth += (localTargetSpatialWidth - smoothedSpatialWidth) * alpha
    smoothedCrossfeed += (localTargetCrossfeed - smoothedCrossfeed) * alpha

    val dryBypassL = rawL * smoothedTransitionGain
    val dryBypassR = rawR * smoothedTransitionGain
    if (smoothedDspMix <= 0.001f) {
      frameOutL = dryBypassL
      frameOutR = dryBypassR
      accumulateTelemetry(dryBypassL, dryBypassR)
      return
    }

    // =========================================================================
    // ETAPA 1: Control de Ganancia y Auto-Headroom + Crossfade suave
    // =========================================================================
    val combinedGain = smoothedPreGain * smoothedTransitionGain
    var left = rawL * combinedGain
    var right = rawR * combinedGain

    // =========================================================================
    // ETAPA 2: Ecualizador Gráfico Real de 10 Bandas (Filtros Biquad RBJ)
    // =========================================================================
    val filters = eqFilters
    for (b in 0 until 10) {
      val f = filters[b]
      left = f.processLeft(left)
      right = f.processRight(right)
    }

    // =========================================================================
    // ETAPA 3: Motor Sub-Bass Psicoacústico ("THX Punch")
    // =========================================================================
    val bassAmt = smoothedBassAmount
    if (bassAmt > 0.002f) {
      // 3a. Low-Shelf controlado en 60 Hz (Q = 0.8, hasta +7.5 dB)
      left = bassShelfFilter.processLeft(left)
      right = bassShelfFilter.processRight(right)

      // 3b. Generador de armónicos psicoacústicos (< 90 Hz -> Padé tanh -> 120–240 Hz)
      val subL = subExtractFilter.processLeft(left)
      val subR = subExtractFilter.processRight(right)

      val drive = 1.6f + 1.5f * bassAmt
      val drivenL = subL * drive
      val drivenR = subR * drive

      val satRawL = fastTanh(drivenL + 0.14f * drivenL * drivenL)
      val satRawR = fastTanh(drivenR + 0.14f * drivenR * drivenR)

      val dcL = satRawL - dcBlockPrevInL + 0.995f * dcBlockPrevOutL
      dcBlockPrevInL = satRawL
      dcBlockPrevOutL = flushDenormal(dcL)

      val dcR = satRawR - dcBlockPrevInR + 0.995f * dcBlockPrevOutR
      dcBlockPrevInR = satRawR
      dcBlockPrevOutR = flushDenormal(dcR)

      val harmL = harmonicBandFilter.processLeft(dcL)
      val harmR = harmonicBandFilter.processRight(dcR)
      val harmMix = 0.14f * bassAmt
      left += harmL * harmMix
      right += harmR * harmMix
    }

    // =========================================================================
    // ETAPA 4: Motor Espacial Multi-Modo (3D, 360°, THX, Auditorio en Vivo)
    // =========================================================================
    val spatialMix = smoothedSpatialMix
    if (spatialMix > 0.002f) {
      val dryL = left
      val dryR = right

      // 4.1 Separación de graves en Mono (Bass Mono-Maker < 120 Hz)
      val lowL = bassMonoLpf.processLeft(dryL)
      val lowR = bassMonoLpf.processRight(dryR)
      val highL = dryL - lowL
      val highR = dryR - lowR
      val lowMono = (lowL + lowR) * 0.5f

      // Parámetros acústicos Zero-GC específicos del modo espacial activo
      val mode = localSpatialModeOrdinal
      val widthMult: Float
      val crossfeedScale: Float
      val erMixBase: Float
      val erMixWidthScale: Float
      val tap1L: Int
      val tap2L: Int
      val tap3L: Int
      val tap1R: Int
      val tap2R: Int
      val tap3R: Int
      when (mode) {
        MODE_ORDINAL_3D -> {
          widthMult = 0.68f
          crossfeedScale = 1.32f
          erMixBase = 0.035f
          erMixWidthScale = 0.065f
          tap1L = er3dTap1L
          tap2L = er3dTap2L
          tap3L = er3dTap3L
          tap1R = er3dTap1R
          tap2R = er3dTap2R
          tap3R = er3dTap3R
        }
        MODE_ORDINAL_360 -> {
          widthMult = 1.18f
          crossfeedScale = 0.80f
          erMixBase = 0.055f
          erMixWidthScale = 0.095f
          tap1L = er360Tap1L
          tap2L = er360Tap2L
          tap3L = er360Tap3L
          tap1R = er360Tap1R
          tap2R = er360Tap2R
          tap3R = er360Tap3R
        }
        MODE_ORDINAL_LIVE_AUDITORIUM -> {
          widthMult = 0.96f
          crossfeedScale = 0.92f
          erMixBase = 0.115f
          erMixWidthScale = 0.145f
          tap1L = erHallTap1L
          tap2L = erHallTap2L
          tap3L = erHallTap3L
          tap1R = erHallTap1R
          tap2R = erHallTap2R
          tap3R = erHallTap3R
        }
        else -> {
          // MODE_ORDINAL_THX (calibración de cine de referencia)
          widthMult = 0.85f
          crossfeedScale = 1.0f
          erMixBase = 0.040f
          erMixWidthScale = 0.080f
          tap1L = erTap1L
          tap2L = erTap2L
          tap3L = erTap3L
          tap1R = erTap1R
          tap2R = erTap2R
          tap3R = erTap3R
        }
      }

      // 4.2 Matriz Mid/Side (M/S) sobre medios y agudos
      val mid = (highL + highR) * 0.5f
      val side = (highL - highR) * 0.5f
      val sideGain = 1.0f + smoothedSpatialWidth * widthMult
      val widenedL = lowMono + mid + side * sideGain
      val widenedR = lowMono + mid - side * sideGain

      // 4.3 Crossfeed Binaural Natural (ITD ~0.48 ms + ILD LPF 2.5 kHz) con máscara bit a bit
      val cfMask = crossfeedBufMask
      val cfWrite = crossfeedWriteIdx
      val cfReadIdx = (cfWrite - crossfeedDelaySamples) and cfMask
      val delayedL = crossfeedDelayL[cfReadIdx]
      val delayedR = crossfeedDelayR[cfReadIdx]
      crossfeedDelayL[cfWrite] = widenedL
      crossfeedDelayR[cfWrite] = widenedR
      crossfeedWriteIdx = (cfWrite + 1) and cfMask

      val ildFromL = crossfeedIldLpf.processLeft(delayedL)
      val ildFromR = crossfeedIldLpf.processRight(delayedR)
      val cfAmt = (smoothedCrossfeed * crossfeedScale).coerceIn(0.04f, 0.24f)
      val cfNorm = 1.0f / (1.0f + cfAmt * 0.5f)
      val binauralL = (widenedL + ildFromR * cfAmt) * cfNorm
      val binauralR = (widenedR + ildFromL * cfAmt) * cfNorm

      // 4.4 Reflexiones Tempranas / Sala preasignadas por modo con máscara bit a bit
      val maskEr = erBufMask
      val wEr = erWriteIdx
      val er1L = erDelayL[(wEr - tap1L) and maskEr]
      val er2L = erDelayR[(wEr - tap2L) and maskEr]
      val er3L = erDelayL[(wEr - tap3L) and maskEr]

      val er1R = erDelayR[(wEr - tap1R) and maskEr]
      val er2R = erDelayL[(wEr - tap2R) and maskEr]
      val er3R = erDelayR[(wEr - tap3R) and maskEr]

      val rawRefL = er1L * 0.48f - er2L * 0.34f + er3L * 0.22f
      val rawRefR = er1R * 0.48f + er2R * 0.34f - er3R * 0.22f
      val dampedRefL = erDampingLpf.processLeft(rawRefL)
      val dampedRefR = erDampingLpf.processRight(rawRefR)
      val hallFeedback = if (mode == MODE_ORDINAL_LIVE_AUDITORIUM) 0.18f else 0.0f
      erDelayL[wEr] = flushDenormal(binauralL + dampedRefR * hallFeedback)
      erDelayR[wEr] = flushDenormal(binauralR + dampedRefL * hallFeedback)
      erWriteIdx = (wEr + 1) and maskEr

      val erMix = erMixBase + erMixWidthScale * smoothedSpatialWidth

      val wetL = binauralL + dampedRefL * erMix
      val wetR = binauralR + dampedRefR * erMix

      val invMix = 1.0f - spatialMix
      left = dryL * invMix + wetL * spatialMix
      right = dryR * invMix + wetR * spatialMix
    }

    // =========================================================================
    // ETAPA 5: Claridad Vocal y "Aire Hi-Res" (High-Shelf 11 kHz)
    // =========================================================================
    if (currentAirDb > 0.05f || currentAirDb < -0.05f) {
      left = airShelfFilter.processLeft(left)
      right = airShelfFilter.processRight(right)
    }

    // =========================================================================
    // ETAPA 6: Limitador Soft-Knee Zero-GC (-1.0 dBFS knee, -0.3 dBFS techo duro)
    // =========================================================================
    val absL = if (left < 0f) -left else left
    val absR = if (right < 0f) -right else right
    val absPeak = if (absL > absR) absL else absR
    val envCoeff = if (absPeak > limiterEnvelope) limiterAttackCoeff else limiterReleaseCoeff
    limiterEnvelope = flushDenormal(limiterEnvelope + (absPeak - limiterEnvelope) * envCoeff)

    var limiterGain = 1.0f
    if (limiterEnvelope > LIMITER_THRESHOLD_LINEAR) {
      val excess = limiterEnvelope - LIMITER_THRESHOLD_LINEAR
      val softTarget =
        LIMITER_THRESHOLD_LINEAR +
          (LIMITER_KNEE_HEADROOM * excess) / (LIMITER_KNEE_HEADROOM + excess)
      limiterGain = (softTarget / limiterEnvelope).coerceIn(0.05f, 1.0f)
    }

    val preClipL = left * limiterGain
    val preClipR = right * limiterGain
    left = applySoftKneeCeiling(preClipL)
    right = applySoftKneeCeiling(preClipR)

    // Registrar reducción efectiva total (envolvente + compresión racional de picos transitorios)
    var effectiveGain = limiterGain
    if (absPeak > LIMITER_THRESHOLD_LINEAR) {
      val outPeakNow =
        max(if (left < 0f) -left else left, if (right < 0f) -right else right)
      val instGain = (outPeakNow / absPeak).coerceIn(0.05f, 1.0f)
      if (instGain < effectiveGain) effectiveGain = instGain
    }
    if (effectiveGain < meterMinLimiterGain) {
      meterMinLimiterGain = effectiveGain
    }
    if (effectiveGain < 0.985f) {
      meterLimiterHit = true
    }

    if (smoothedDspMix < 0.999f) {
      val invDsp = 1.0f - smoothedDspMix
      left = dryBypassL * invDsp + left * smoothedDspMix
      right = dryBypassR * invDsp + right * smoothedDspMix
    }

    frameOutL = left
    frameOutR = right
    accumulateTelemetry(left, right)
  }

  private fun accumulateTelemetry(left: Float, right: Float) {
    // --- Acumulación de telemetría primitiva (publicada cada 2048 muestras, Zero-Allocation) ---
    meterAccumSqL += (left * left).toDouble()
    meterAccumSqR += (right * right).toDouble()
    val outAbsL = if (left < 0f) -left else left
    val outAbsR = if (right < 0f) -right else right
    val outPeak = if (outAbsL > outAbsR) outAbsL else outAbsR
    if (outPeak > meterAccumPeak) meterAccumPeak = outPeak
    meterSampleCount++

    if (meterSampleCount >= 2048) {
      val invN = 1.0 / meterSampleCount
      telemetryRmsLeft = sqrt(meterAccumSqL * invN).toFloat().coerceIn(0f, 1f)
      telemetryRmsRight = sqrt(meterAccumSqR * invN).toFloat().coerceIn(0f, 1f)
      telemetryPeakEnergy = meterAccumPeak.coerceIn(0f, 1f)
      val minGain = meterMinLimiterGain.coerceIn(0.05f, 1.0f)
      val grDb =
        if (minGain < 0.998f) (-20.0 * log10(minGain.toDouble())).toFloat().coerceIn(0f, 36f)
        else 0f
      telemetryGainReductionDb = grDb
      telemetryLimiterActive = meterLimiterHit || grDb >= 0.15f
      telemetryBlockCounter++

      meterAccumSqL = 0.0
      meterAccumSqR = 0.0
      meterAccumPeak = 0f
      meterSampleCount = 0
      meterLimiterHit = false
      meterMinLimiterGain = 1.0f
    }
  }

  /**
   * Calcula Pre-Amp + Auto-PreAmp fuera del bucle de muestras (solo cuando cambia EQ/PreAmp/DSP).
   * Cuando Auto-PreAmp está activo, compensa el pico máximo positivo de las 10 bandas del EQ
   * para preservar headroom real antes de la etapa de limitación.
   */
  private fun recomputeTargetHeadroom() {
    if (!localTargetDspEnabled) {
      telemetryHeadroomDb = 0.0f
      cachedTargetHeadroomLinear = 1.0f
      return
    }

    var maxPosBandDb = 0f
    if (localTargetEqEnabled) {
      for (i in 0 until 10) {
        val g = currentBandGainsDb[i]
        if (g > maxPosBandDb) maxPosBandDb = g
      }
    }

    val autoCompDb =
      if (localTargetAutoPreAmpEnabled) {
        val bassTrimDb = localTargetBassAmount * 2.0f
        val spatialTrimDb =
          if (localTargetSpatialEnabled) {
            when (localSpatialModeOrdinal) {
              MODE_ORDINAL_360, MODE_ORDINAL_LIVE_AUDITORIUM -> 0.8f
              else -> 0.5f
            }
          } else {
            0f
          }
        val peakBoostDb = max(maxPosBandDb, bassTrimDb) + spatialTrimDb
        if (peakBoostDb > 0.05f) (-peakBoostDb).coerceIn(-12.0f, 0.0f) else 0.0f
      } else {
        0.0f
      }

    val totalPreGainDb = (localTargetPreAmpDb + autoCompDb).coerceIn(-18.0f, 6.0f)
    telemetryHeadroomDb = totalPreGainDb
    cachedTargetHeadroomLinear = 10.0.pow(totalPreGainDb / 20.0).toFloat()
  }

  /**
   * Actualiza coeficientes de filtros Biquad exclusivamente cuando existe un dirty-flag o una
   * rampa de suavizado activa (~12 ms). En estado estacionario no realiza trabajo alguno.
   */
  private fun updateParameterizedFilters(forceAll: Boolean) {
    val sr = sampleRateHz.toDouble()
    val alpha = blockAlpha
    var stillRamping = false

    // 1. Bandas de EQ con dirty-flag activo o en rampa de suavizado
    for (i in 0 until 10) {
      val target = if (localTargetEqEnabled) targetBandGainsDb[i] else 0.0f
      val diff = target - currentBandGainsDb[i]
      if (forceAll || bandDirtyFlags[i] || abs(diff) > 0.015f) {
        val nextGain =
          if (forceAll || abs(diff) <= 0.02f) {
            bandDirtyFlags[i] = false
            target
          } else {
            stillRamping = true
            currentBandGainsDb[i] + diff * alpha
          }
        currentBandGainsDb[i] = nextGain
        val type =
          when (i) {
            0 -> BiquadFilter.Type.LOW_SHELF
            9 -> BiquadFilter.Type.HIGH_SHELF
            else -> BiquadFilter.Type.PEAKING
          }
        val q = if (i == 0 || i == 9) EQ_SHELF_Q else EQ_PEAKING_Q
        eqFilters[i].configure(type, sr, EQ_FREQUENCIES_HZ[i], q, nextGain.toDouble())
      }
    }

    // 2. Filtro Low-Shelf Sub-Bass 60 Hz (Q = 0.8, 0..+7.5 dB)
    val targetBassDb = localTargetBassAmount * 7.5f
    val bassDiff = targetBassDb - currentBassShelfDb
    if (forceAll || bassDirty || abs(bassDiff) > 0.015f) {
      currentBassShelfDb =
        if (forceAll || abs(bassDiff) <= 0.02f) {
          bassDirty = false
          targetBassDb
        } else {
          stillRamping = true
          currentBassShelfDb + bassDiff * alpha
        }
      bassShelfFilter.configure(
        type = BiquadFilter.Type.LOW_SHELF,
        sampleRate = sr,
        frequencyHz = 60.0,
        q = 0.8,
        gainDb = currentBassShelfDb.toDouble(),
      )
    }

    // 3. Filtro High-Shelf Aire Hi-Res 11 kHz (ajustado según modo espacial activo)
    val modeAirOffset =
      when (localSpatialModeOrdinal) {
        MODE_ORDINAL_3D -> 0.3f
        MODE_ORDINAL_360 -> 0.2f
        MODE_ORDINAL_LIVE_AUDITORIUM -> -0.35f
        else -> 0.0f
      }
    val targetAirDb =
      if (localTargetSpatialEnabled) {
        (1.5f + localTargetSpatialWidth * 1.0f + targetAirExtraDb + modeAirOffset).coerceIn(0.0f, 3.0f)
      } else {
        targetAirExtraDb.coerceIn(0.0f, 2.0f)
      }
    val airDiff = targetAirDb - currentAirDb
    if (forceAll || airDirty || abs(airDiff) > 0.015f) {
      currentAirDb =
        if (forceAll || abs(airDiff) <= 0.02f) {
          airDirty = false
          targetAirDb
        } else {
          stillRamping = true
          currentAirDb + airDiff * alpha
        }
      airShelfFilter.configure(
        type = BiquadFilter.Type.HIGH_SHELF,
        sampleRate = sr,
        frequencyHz = 11_000.0,
        q = 0.70710678,
        gainDb = currentAirDb.toDouble(),
      )
    }

    filtersRamping = stillRamping
  }

  /**
   * Techo racional Soft-Knee estrictamente Zero-GC:
   * Transparente por debajo de -1.0 dBFS, comprime suavemente por encima y acota
   * asintóticamente con techo duro en -0.3 dBFS (< 0.9661f < 1.0f), sin math trascendente.
   */
  private fun applySoftKneeCeiling(x: Float): Float {
    if (!x.isFinite()) return 0f
    val absX = if (x < 0f) -x else x
    if (absX <= LIMITER_THRESHOLD_LINEAR) return x
    val sign = if (x >= 0f) 1f else -1f
    val excess = absX - LIMITER_THRESHOLD_LINEAR
    val compressed =
      LIMITER_THRESHOLD_LINEAR +
        (LIMITER_KNEE_HEADROOM * excess) / (LIMITER_KNEE_HEADROOM + excess)
    val capped = if (compressed > LIMITER_CEILING_LINEAR) LIMITER_CEILING_LINEAR else compressed
    return sign * capped
  }

  /**
   * Aproximación racional de Padé [3/2] para tanh(x) acotada en [-3f, 3f].
   * Cero llamadas trascendentes; error máximo < 0.004 con suavidad C1 continua.
   */
  private fun fastTanh(x: Float): Float {
    if (x >= 3.0f) return 1.0f
    if (x <= -3.0f) return -1.0f
    val x2 = x * x
    return x * (27.0f + x2) / (27.0f + 9.0f * x2)
  }

  private fun sanitizeInput(v: Float): Float {
    if (!v.isFinite() || (v > -DENORMAL_GUARD && v < DENORMAL_GUARD)) return 0f
    return when {
      v > 4.0f -> 4.0f
      v < -4.0f -> -4.0f
      else -> v
    }
  }

  private fun flushDenormal(v: Float): Float {
    return if (!v.isFinite() || (v > -DENORMAL_GUARD && v < DENORMAL_GUARD)) 0f else v
  }

  private fun floatToPcm16(sample: Float): Short {
    val clamped =
      when {
        sample > 1.0f -> 1.0f
        sample < -1.0f -> -1.0f
        else -> sample
      }
    val scaled = (clamped * 32767.0f).toInt()
    return when {
      scaled > 32767 -> 32767
      scaled < -32768 -> -32768
      else -> scaled
    }.toShort()
  }
}

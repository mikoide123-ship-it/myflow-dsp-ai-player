package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.model.LaserMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()
private const val PI_F = PI.toFloat()

// =============================================================================
// PALETA ESPECTRAL "ANTIGRAVITY" (gobernada estrictamente por energía acústica)
// =============================================================================
// Bajos (Onda Externa — Estrobo): Añil profundo → Azul eléctrico cian → Blanco estrobo
private const val BASS_BASE_R = 10f / 255f
private const val BASS_BASE_G = 25f / 255f
private const val BASS_BASE_B = 70f / 255f
private const val BASS_PEAK_R = 0f / 255f
private const val BASS_PEAK_G = 240f / 255f
private const val BASS_PEAK_B = 255f / 255f

// Medios (Onda Intermedia — Dual): Violeta / Amatista tenue ↔ Coral / Rosa pastel
private const val MID_BASE_R = 140f / 255f
private const val MID_BASE_G = 80f / 255f
private const val MID_BASE_B = 200f / 255f
private const val MID_PEAK_R = 255f / 255f
private const val MID_PEAK_G = 120f / 255f
private const val MID_PEAK_B = 160f / 255f

// Agudos (Onda Interna / Núcleo — Shimmer): Glacial pálido / oro blanco tenue → Blanco destello
private const val HIGH_BASE_R = 180f / 255f
private const val HIGH_BASE_G = 220f / 255f
private const val HIGH_BASE_B = 255f / 255f
private const val HIGH_GOLD_R = 248f / 255f
private const val HIGH_GOLD_G = 236f / 255f
private const val HIGH_GOLD_B = 212f / 255f

// Parámetros ópticos del plano de piso (obsidiana húmeda, roughness 0.18, reflection 0.35)
private const val FLOOR_WORLD_Y = 1.06f
private const val FLOOR_REFLECTION_INTENSITY = 0.35f

/**
 * Motor audiorítmico 3D **Antigravity** (estrictamente Zero-GC).
 *
 * La saturación y la luminiscencia NO son aleatorias: están gobernadas por la energía acústica:
 * - **Onda Externa (Bajos / Sub-bass 27–120 Hz):** Añil profundo en reposo → destello
 *   estroboscópico en azul eléctrico cian (`#00F0FF`) + blanco incandescente en cada golpe.
 * - **Onda Intermedia (Medios 250 Hz–2 kHz):** Transición rítmica controlada entre violeta suave
 *   (`#8C50C8`) y coral/rosa pastel (`#FF78A0`), impulsando el giro orbital y el morphing.
 * - **Onda Interna / Núcleo (Agudos 4–16 kHz):** Núcleo denso de micro-filamentos blanco-celeste
 *   glacial (`#B4DCFF`) y oro blanco tenue que centellea a blanco puro con los transitorios rápidos.
 */
class LaserAudioReactiveEngine {

  var bassLevel: Float = 0f
    private set

  var midLevel: Float = 0f
    private set

  var highLevel: Float = 0f
    private set

  var strobeEnvelope: Float = 0f
    private set

  var zDepthPulse: Float = 0f
    private set

  var midAccent: Float = 0f
    private set

  var highTransient: Float = 0f
    private set

  // Fase continua que modula la paleta dual violeta ↔ coral de medios
  var midColorMix: Float = 0f
    private set

  // Peso de calor sutil (oro blanco) en el núcleo de agudos
  var highWarmth: Float = 0f
    private set

  // Pesos normalizados (suma = 1f): [0]=Concéntrica, [1]=StarCore, [2]=OrbitalHelix, [3]=HorizonWave
  val morphWeights: FloatArray = floatArrayOf(1f, 0f, 0f, 0f)

  var rotY: Float = 0f
    private set

  var rotX: Float = 0.24f
    private set

  var rotZ: Float = 0f
    private set

  // Giro independiente más veloz para el núcleo de agudos
  var coreSpinY: Float = 0f
    private set

  var coreSpinZ: Float = 0f
    private set

  var camDriftX: Float = 0f
    private set

  var camDriftY: Float = 0f
    private set

  var shimmerPhase: Float = 0f
    private set

  var elapsedSec: Float = 0f
    private set

  var ribbonBreathPhase: Float = 0f
    private set

  // Estado interno (solo primitivas)
  private var bassAvg: Float = 0f
  private var lastBassOnsetTime: Float = -1f
  private var strobePeak: Float = 0f
  private var zPulsePeak: Float = 0f
  private var prevScaledMid: Float = 0f
  private var lastMidHitTime: Float = -1f
  private var prevScaledHigh: Float = 0f
  private var lastHighHitTime: Float = -1f
  private var midGrooveAcc: Float = 0f
  private var lastAutoSwitchSec: Float = 0f
  private var fromTopo: Int = 0
  private var toTopo: Int = 1
  private var morphProgress: Float = 0f
  private var isMorphing: Boolean = false
  private var prevAutoMode: Boolean = true
  private var spinSign: Float = 1f

  fun stepFromBands(
    bands10: FloatArray,
    dt: Float,
    isPlaying: Boolean,
    bpm: Int,
    mode: LaserMode,
    strobeIntensity: Float,
    reactivitySensitivity: Float,
    presence: Float = if (isPlaying) 1f else 0f,
  ) {
    if (bands10.size >= 10) {
      val b = (bands10[0] + bands10[1] + bands10[2]) * (1f / 3f)
      val m = (bands10[3] + bands10[4] + bands10[5] + bands10[6]) * 0.25f
      val h = (bands10[7] + bands10[8] + bands10[9]) * (1f / 3f)
      step(b, m, h, dt, isPlaying, bpm, mode, strobeIntensity, reactivitySensitivity, presence)
    } else {
      step(0f, 0f, 0f, dt, isPlaying, bpm, mode, strobeIntensity, reactivitySensitivity, presence)
    }
  }

  fun step(
    rawBass: Float,
    rawMid: Float,
    rawHigh: Float,
    dt: Float,
    isPlaying: Boolean,
    bpm: Int,
    mode: LaserMode,
    strobeIntensity: Float,
    reactivitySensitivity: Float,
    presence: Float,
  ) {
    val safeDt = dt.coerceIn(0.001f, 0.05f)
    val clampedStrobe = strobeIntensity.coerceIn(0f, 1f)
    val sensGain = 0.55f + reactivitySensitivity.coerceIn(0f, 1f) * 1.05f
    val effBpm = bpm.coerceIn(70, 175)
    val beatPeriod = 60f / effBpm

    if (isPlaying) {
      elapsedSec += safeDt
    }
    val t = elapsedSec

    val hasLiveSignal = rawBass > 0.004f || rawMid > 0.004f || rawHigh > 0.004f
    val scaledBass: Float
    val scaledMid: Float
    val scaledHigh: Float

    if (isPlaying) {
      if (hasLiveSignal) {
        scaledBass = (rawBass * sensGain).coerceIn(0f, 1f)
        scaledMid = (rawMid * sensGain).coerceIn(0f, 1f)
        scaledHigh = (rawHigh * sensGain).coerceIn(0f, 1f)
      } else {
        val beatSin = sin(t * (PI_F / beatPeriod))
        val midSin = sin(t * (TWO_PI / beatPeriod) + 0.85f)
        val highSin = sin(t * (PI_F * 3f / beatPeriod) + 1.7f) * cos(t * 2.2f)
        scaledBass = ((0.18f + 0.56f * beatSin * beatSin) * sensGain).coerceIn(0f, 1f)
        scaledMid = ((0.16f + 0.48f * midSin * midSin) * sensGain).coerceIn(0f, 1f)
        scaledHigh = ((0.12f + 0.54f * highSin * highSin) * sensGain).coerceIn(0f, 1f)
      }
    } else {
      scaledBass = 0f
      scaledMid = 0f
      scaledHigh = 0f
    }

    // -------------------------------------------------------------------------
    // 1. ONDA EXTERNA — BAJOS (Sub-bass / Kick): Estrobo cian-blanco + pulso Z
    // -------------------------------------------------------------------------
    val bTau =
      when {
        !isPlaying -> 0.090f
        scaledBass > bassLevel -> 0.022f
        else -> 0.180f
      }
    bassLevel = lerp(bassLevel, scaledBass, envAlpha(safeDt, bTau))
    if (!isPlaying && bassLevel < 0.002f) bassLevel = 0f

    bassAvg = lerp(bassAvg, if (isPlaying) scaledBass else 0f, envAlpha(safeDt, 0.52f))
    val onsetThreshold = (0.10f / sensGain).coerceIn(0.05f, 0.17f)
    val cooldownOk = (t - lastBassOnsetTime) >= 0.155f
    val bassOnset =
      isPlaying && cooldownOk && scaledBass > 0.25f && (scaledBass - bassAvg) > onsetThreshold
    val fallbackBeat = isPlaying && !hasLiveSignal && (t - lastBassOnsetTime) >= beatPeriod

    if (bassOnset || fallbackBeat) {
      lastBassOnsetTime = t
      strobePeak = (0.72f + 0.28f * scaledBass).coerceIn(0f, 1f) * clampedStrobe
      zPulsePeak = (0.68f + 0.32f * scaledBass).coerceIn(0f, 1f)
    }

    if (isPlaying && strobePeak > strobeEnvelope && strobePeak > 0.004f) {
      strobeEnvelope = lerp(strobeEnvelope, strobePeak, envAlpha(safeDt, 0.014f))
      if (strobeEnvelope >= strobePeak * 0.90f) {
        strobePeak = 0f
      }
    } else {
      strobePeak = 0f
      strobeEnvelope = lerp(strobeEnvelope, 0f, envAlpha(safeDt, if (isPlaying) 0.175f else 0.075f))
      if (strobeEnvelope < 0.004f) strobeEnvelope = 0f
    }

    val zTarget = if (isPlaying) maxOf(zPulsePeak, bassLevel * 0.60f) else 0f
    val zTau =
      when {
        !isPlaying -> 0.085f
        zTarget > zDepthPulse -> 0.025f
        else -> 0.215f
      }
    zDepthPulse = lerp(zDepthPulse, zTarget, envAlpha(safeDt, zTau))
    zPulsePeak = lerp(zPulsePeak, 0f, envAlpha(safeDt, 0.095f))
    if (!isPlaying && zDepthPulse < 0.002f) zDepthPulse = 0f

    // -------------------------------------------------------------------------
    // 2. ONDA INTERMEDIA — MEDIOS: Violeta ↔ Coral estrictamente por energía
    // -------------------------------------------------------------------------
    val mTau =
      when {
        !isPlaying -> 0.085f
        scaledMid > midLevel -> 0.040f
        else -> 0.210f
      }
    midLevel = lerp(midLevel, scaledMid, envAlpha(safeDt, mTau))
    if (!isPlaying && midLevel < 0.002f) midLevel = 0f

    val midDelta = scaledMid - prevScaledMid
    prevScaledMid = scaledMid
    val midCooldownOk = (t - lastMidHitTime) >= 0.195f
    if (isPlaying && midCooldownOk && midDelta > (0.042f / sensGain).coerceIn(0.025f, 0.07f) && scaledMid > 0.20f) {
      lastMidHitTime = t
      midAccent = (0.72f + 0.28f * scaledMid).coerceIn(0f, 1f)
      if (midDelta > 0.12f) {
        spinSign = -spinSign
      }
    } else {
      midAccent = lerp(midAccent, 0f, envAlpha(safeDt, 0.190f))
      if (midAccent < 0.004f) midAccent = 0f
    }

    val colorGoal = if (isPlaying) (midLevel * 0.78f + midAccent * 0.42f).coerceIn(0f, 1f) else 0f
    midColorMix = lerp(midColorMix, colorGoal, envAlpha(safeDt, if (colorGoal > midColorMix) 0.09f else 0.28f))

    updateMorphWeights(safeDt, isPlaying, mode, t)

    if (isPlaying) {
      val rotSpeed = 0.18f + midLevel * 0.48f + midAccent * 0.20f
      rotY += safeDt * rotSpeed * spinSign
      // Inclinación controlada para lucir el plano horizontal de reflejo de obsidiana
      rotX = 0.22f + sin(t * 0.24f) * 0.09f + midLevel * 0.06f
      rotZ = sin(t * 0.19f) * 0.10f + midAccent * 0.04f * spinSign
      camDriftX = sin(t * 0.22f) * (0.035f + midLevel * 0.055f)
      camDriftY = cos(t * 0.18f) * (0.018f + midLevel * 0.028f)
      ribbonBreathPhase += safeDt * (1.1f + midLevel * 2.0f + bassLevel * 0.8f)
    }

    // -------------------------------------------------------------------------
    // 3. ONDA INTERNA (NÚCLEO) — AGUDOS: Glacial/oro blanco → Blanco destello
    // -------------------------------------------------------------------------
    val hTau =
      when {
        !isPlaying -> 0.065f
        scaledHigh > highLevel -> 0.015f
        else -> 0.110f
      }
    highLevel = lerp(highLevel, scaledHigh, envAlpha(safeDt, hTau))
    if (!isPlaying && highLevel < 0.002f) highLevel = 0f

    val highDelta = scaledHigh - prevScaledHigh
    prevScaledHigh = scaledHigh
    val highThresh = (0.034f / sensGain).coerceIn(0.016f, 0.058f)
    if (isPlaying && (t - lastHighHitTime) >= 0.085f && highDelta > highThresh && scaledHigh > 0.15f) {
      lastHighHitTime = t
      highTransient = (0.76f + 0.24f * scaledHigh).coerceIn(0f, 1f)
    } else if (highTransient > 0.003f) {
      highTransient = lerp(highTransient, 0f, envAlpha(safeDt, if (isPlaying) 0.085f else 0.045f))
      if (highTransient < 0.003f) highTransient = 0f
    }

    if (isPlaying || presence > 0.005f) {
      val coreSpeed = 0.85f + highLevel * 2.4f + highTransient * 1.9f
      coreSpinY += safeDt * coreSpeed
      coreSpinZ += safeDt * (0.48f + highLevel * 1.25f)
      shimmerPhase += safeDt * (2.6f + highLevel * 6.8f + highTransient * 5.2f)
      highWarmth = (0.5f + 0.5f * sin(t * 1.1f)) * (0.28f + 0.40f * midLevel)
    }
  }

  private fun updateMorphWeights(dt: Float, isPlaying: Boolean, mode: LaserMode, t: Float) {
    if (mode == LaserMode.AUTO) {
      if (!prevAutoMode) {
        prevAutoMode = true
        fromTopo = dominantTopology()
        toTopo = (fromTopo + 1) % 4
        isMorphing = false
        morphProgress = 0f
        midGrooveAcc = 0f
        lastAutoSwitchSec = t
      }
      if (isPlaying) {
        midGrooveAcc += dt * (0.42f + midLevel * 1.15f + midAccent * 0.40f)
        val shouldStartMorph =
          !isMorphing &&
            (midGrooveAcc >= 9.0f || (midAccent > 0.86f && (t - lastAutoSwitchSec) > 6.5f))
        if (shouldStartMorph) {
          isMorphing = true
          morphProgress = 0f
          midGrooveAcc = 0f
          lastAutoSwitchSec = t
        }
        if (isMorphing) {
          morphProgress += dt / 2.2f
          if (morphProgress >= 1f) {
            morphProgress = 1f
            isMorphing = false
            fromTopo = toTopo
            toTopo = (toTopo + 1) % 4
          }
        }
      }
      val blend = if (isMorphing) smoothstep(morphProgress) else 0f
      for (i in 0 until 4) {
        morphWeights[i] =
          when (i) {
            fromTopo -> 1f - blend
            toTopo -> blend
            else -> 0f
          }
      }
    } else {
      prevAutoMode = false
      isMorphing = false
      val target = modeToTopologyIndex(mode)
      val mAlpha = envAlpha(dt, 0.36f)
      var sum = 0f
      for (i in 0 until 4) {
        val goal = if (i == target) 1f else 0f
        val next = lerp(morphWeights[i], goal, mAlpha)
        morphWeights[i] = next
        sum += next
      }
      if (sum > 0.0001f) {
        val inv = 1f / sum
        for (i in 0 until 4) morphWeights[i] *= inv
      } else {
        morphWeights[target] = 1f
      }
    }
  }

  private fun dominantTopology(): Int {
    var best = 0
    var maxW = morphWeights[0]
    for (i in 1 until 4) {
      if (morphWeights[i] > maxW) {
        maxW = morphWeights[i]
        best = i
      }
    }
    return best
  }

  private fun modeToTopologyIndex(mode: LaserMode): Int =
    when (mode) {
      LaserMode.TUNNEL -> 0 // Órbita Concéntrica
      LaserMode.PRISMS -> 1 // Star Core
      LaserMode.BEAMS -> 2 // Orbital Helix
      LaserMode.WAVES -> 3 // Horizon Wave
      LaserMode.AUTO -> 0
    }

  fun isSettled(): Boolean =
    strobeEnvelope <= 0.002f &&
      bassLevel <= 0.002f &&
      midLevel <= 0.002f &&
      highLevel <= 0.002f &&
      zDepthPulse <= 0.002f &&
      highTransient <= 0.002f
}

/**
 * Buffers 3D preasignados (Zero-GC) para la escultura de luz concéntrica **Antigravity**:
 * - Onda 0 (externa, bajos): gran órbita fluida envolvente sobre el suelo de obsidiana.
 * - Onda 1 (intermedia, medios): puente helicoidal entre el exterior y el núcleo.
 * - Onda 2 (interna, agudos): núcleo denso cerrado que gira velozmente en el centro de gravedad.
 */
class LaserMeshGeometryBuffers {

  companion object {
    const val WAVE_COUNT = 3
    const val SAMPLES = 96
    const val TOTAL_POINTS = WAVE_COUNT * SAMPLES

    // Filamentos paralelos por capa: exterior fluida, media entrelazada, núcleo hiper-fino denso
    val STRANDS_PER_WAVE = intArrayOf(8, 8, 9)
  }

  // 4 topologías concéntricas × 3 ondas × 96 puntos preasignadas una sola vez
  private val orbitX = FloatArray(TOTAL_POINTS)
  private val orbitY = FloatArray(TOTAL_POINTS)
  private val orbitZ = FloatArray(TOTAL_POINTS)

  private val starX = FloatArray(TOTAL_POINTS)
  private val starY = FloatArray(TOTAL_POINTS)
  private val starZ = FloatArray(TOTAL_POINTS)

  private val helixX = FloatArray(TOTAL_POINTS)
  private val helixY = FloatArray(TOTAL_POINTS)
  private val helixZ = FloatArray(TOTAL_POINTS)

  private val horizonX = FloatArray(TOTAL_POINTS)
  private val horizonY = FloatArray(TOTAL_POINTS)
  private val horizonZ = FloatArray(TOTAL_POINTS)

  val pointPhase = FloatArray(TOTAL_POINTS)
  private val pinchOrbit = FloatArray(TOTAL_POINTS)
  private val pinchStar = FloatArray(TOTAL_POINTS)
  private val pinchHelix = FloatArray(TOTAL_POINTS)
  private val pinchHorizon = FloatArray(TOTAL_POINTS)

  // Buffers proyectados principales (reutilizados cada frame)
  val projX = FloatArray(TOTAL_POINTS)
  val projY = FloatArray(TOTAL_POINTS)
  val projDepth = FloatArray(TOTAL_POINTS)
  val projBlur = FloatArray(TOTAL_POINTS) // 0 en plano focal (núcleo), 1 lejos (f/2.8)
  val normX = FloatArray(TOTAL_POINTS)
  val normY = FloatArray(TOTAL_POINTS)
  val pinch = FloatArray(TOTAL_POINTS)

  // Buffers proyectados del reflejo óptico en el piso de obsidiana (sin asignaciones)
  val reflX = FloatArray(TOTAL_POINTS)
  val reflY = FloatArray(TOTAL_POINTS)
  val reflFade = FloatArray(TOTAL_POINTS)
  var floorHorizonY: Float = 0f
    private set
  var floorContactX: Float = 0f
    private set
  var floorContactY: Float = 0f
    private set
  var floorScalePx: Float = 0f
    private set

  private val rotMat = FloatArray(9)
  private val coreMat = FloatArray(9)

  init {
    for (w in 0 until WAVE_COUNT) {
      val base = w * SAMPLES
      for (i in 0 until SAMPLES) {
        val idx = base + i
        val u = i / SAMPLES.toFloat()
        val theta = u * TWO_PI
        val sOpen = (i / (SAMPLES - 1f)) * 2f - 1f

        // ---------------------------------------------------------------------
        // Topología 0: ÓRBITA CONCÉNTRICA (Escultura principal Antigravity)
        // ---------------------------------------------------------------------
        when (w) {
          0 -> {
            // Onda externa masiva de bajos (gran amplitud horizontal y oleaje suave)
            val r = 1.24f + 0.14f * cos(theta * 3f)
            orbitX[idx] = r * cos(theta)
            orbitY[idx] = 0.24f * sin(theta * 2f) + 0.10f * cos(theta * 4f)
            orbitZ[idx] = r * 0.78f * sin(theta)
            pinchOrbit[idx] = 0.28f + 0.72f * abs(sin(theta * 2.5f))
          }
          1 -> {
            // Onda intermedia helicoidal (puente óptico entre exterior y núcleo)
            val r = 0.76f + 0.11f * cos(theta * 5f)
            orbitX[idx] = r * cos(theta)
            orbitY[idx] = 0.34f * sin(theta * 3f + 0.6f)
            orbitZ[idx] = r * sin(theta)
            pinchOrbit[idx] = 0.24f + 0.76f * abs(cos(theta * 3f))
          }
          else -> {
            // Núcleo denso de agudos (esfera cerrada Lissajous en el centro de gravedad)
            val r = 0.32f + 0.08f * cos(theta * 5f)
            orbitX[idx] = r * cos(theta * 3f)
            orbitY[idx] = r * sin(theta * 4f)
            orbitZ[idx] = r * cos(theta * 5f + 0.5f)
            pinchOrbit[idx] = 0.32f + 0.68f * abs(sin(theta * 4.5f))
          }
        }

        // ---------------------------------------------------------------------
        // Topología 1: STAR CORE (Estrella orbital de 5 lóbulos + núcleo denso)
        // ---------------------------------------------------------------------
        when (w) {
          0 -> {
            val r = 1.16f + 0.26f * cos(theta * 5f)
            starX[idx] = r * cos(theta)
            starY[idx] = 0.28f * sin(theta * 5f)
            starZ[idx] = r * 0.80f * sin(theta)
            pinchStar[idx] = 0.24f + 0.76f * abs(cos(theta * 2.5f))
          }
          1 -> {
            starX[idx] = 0.82f * cos(theta) + 0.20f * cos(theta * 4f)
            starY[idx] = 0.44f * sin(theta * 3f)
            starZ[idx] = 0.78f * sin(theta) - 0.18f * sin(theta * 4f)
            pinchStar[idx] = 0.22f + 0.78f * abs(sin(theta * 3.5f))
          }
          else -> {
            val r = 0.34f + 0.09f * sin(theta * 7f)
            starX[idx] = r * cos(theta * 2f)
            starY[idx] = r * sin(theta * 5f)
            starZ[idx] = r * sin(theta * 3f + 0.8f)
            pinchStar[idx] = 0.30f + 0.70f * abs(cos(theta * 4f))
          }
        }

        // ---------------------------------------------------------------------
        // Topología 2: ORBITAL HELIX (Nudos toroidales concéntricos)
        // ---------------------------------------------------------------------
        when (w) {
          0 -> {
            val rk = 0.96f + 0.32f * cos(theta * 3f)
            helixX[idx] = rk * cos(theta * 2f)
            helixY[idx] = 0.34f * sin(theta * 3f)
            helixZ[idx] = rk * 0.82f * sin(theta * 2f)
            pinchHelix[idx] = 0.30f + 0.70f * abs(sin(theta * 3f))
          }
          1 -> {
            val rk = 0.68f + 0.24f * cos(theta * 5f + 1.0f)
            helixX[idx] = rk * cos(theta * 3f)
            helixY[idx] = 0.40f * sin(theta * 5f + 1.0f)
            helixZ[idx] = rk * sin(theta * 3f)
            pinchHelix[idx] = 0.28f + 0.72f * abs(cos(theta * 4f))
          }
          else -> {
            val rk = 0.28f + 0.12f * cos(theta * 7f)
            helixX[idx] = rk * cos(theta * 4f)
            helixY[idx] = 0.36f * sin(theta * 7f)
            helixZ[idx] = rk * sin(theta * 4f + 0.4f)
            pinchHelix[idx] = 0.35f + 0.65f * abs(sin(theta * 5f))
          }
        }

        // ---------------------------------------------------------------------
        // Topología 3: HORIZON WAVE (Crestas amplias sobre el suelo + núcleo espiral)
        // ---------------------------------------------------------------------
        when (w) {
          0 -> {
            horizonX[idx] = sOpen * 1.62f
            horizonY[idx] = 0.36f * sin(sOpen * PI_F * 1.6f) + 0.08f * cos(sOpen * PI_F * 3.0f)
            horizonZ[idx] = 0.56f * cos(sOpen * PI_F * 0.85f)
            pinchHorizon[idx] = 0.28f + 0.72f * abs(cos(sOpen * PI_F * 1.8f))
          }
          1 -> {
            horizonX[idx] = sOpen * 1.38f
            horizonY[idx] = 0.34f * sin(sOpen * PI_F * 2.4f + 1.4f)
            horizonZ[idx] = 0.44f * sin(sOpen * PI_F * 1.9f + 0.5f)
            pinchHorizon[idx] = 0.26f + 0.74f * abs(sin(sOpen * PI_F * 2.6f))
          }
          else -> {
            // Núcleo cerrado incluso en Horizon Wave para mantener el foco óptico central
            val r = 0.30f + 0.07f * cos(theta * 5f)
            horizonX[idx] = r * cos(theta * 3f)
            horizonY[idx] = r * sin(theta * 5f) * 0.92f
            horizonZ[idx] = r * sin(theta * 3f + 0.7f)
            pinchHorizon[idx] = 0.34f + 0.66f * abs(cos(theta * 3.5f))
          }
        }

        pointPhase[idx] = ((i * 2.39996f + w * 1.73f) % TWO_PI)
      }
    }
  }

  fun project(
    engine: LaserAudioReactiveEngine,
    width: Float,
    height: Float,
    centerYFrac: Float,
  ) {
    val w0 = engine.morphWeights[0]
    val w1 = engine.morphWeights[1]
    val w2 = engine.morphWeights[2]
    val w3 = engine.morphWeights[3]

    val t = engine.elapsedSec
    val breath = engine.ribbonBreathPhase
    val zPulse = engine.zDepthPulse
    val bass = engine.bassLevel
    val mid = engine.midLevel
    val high = engine.highLevel
    val highTrans = engine.highTransient
    val shim = engine.shimmerPhase

    // Matriz Euler 3×3 para las ondas externa e intermedia
    fillEulerMatrix(rotMat, engine.rotY, engine.rotX, engine.rotZ)
    // Matriz rápida independiente para el núcleo de agudos
    fillEulerMatrix(coreMat, engine.coreSpinY, engine.rotX * 0.8f + 0.15f, engine.coreSpinZ)

    val camZ = 3.25f - 0.30f * zPulse
    val fovScale = min(width, height) * 0.88f
    val centerX = width * 0.5f + engine.camDriftX * width * 0.18f
    val centerY = height * centerYFrac + engine.camDriftY * height * 0.12f

    // Proyección de contacto del piso de obsidiana justo debajo de la escultura
    val horizonPersp = 1.85f / (camZ + 1.8f)
    floorHorizonY = centerY + FLOOR_WORLD_Y * horizonPersp * fovScale
    val contactPersp = 1.85f / camZ
    floorContactX = centerX
    floorContactY = centerY + FLOOR_WORLD_Y * contactPersp * fovScale
    floorScalePx = fovScale * contactPersp

    for (waveIdx in 0 until WAVE_COUNT) {
      val base = waveIdx * SAMPLES
      val mat = if (waveIdx == 2) coreMat else rotMat
      val m00 = mat[0]
      val m01 = mat[1]
      val m02 = mat[2]
      val m10 = mat[3]
      val m11 = mat[4]
      val m12 = mat[5]
      val m20 = mat[6]
      val m21 = mat[7]
      val m22 = mat[8]

      val waveScale =
        when (waveIdx) {
          0 -> 1.0f + 0.16f * zPulse + 0.08f * bass // Órbita externa de bajos
          1 -> 1.0f + 0.11f * mid + 0.07f * engine.midAccent // Banda media
          else -> 1.0f + 0.12f * high + 0.14f * highTrans // Núcleo de agudos
        }
      val rippleAmp =
        when (waveIdx) {
          0 -> 0.036f + 0.082f * bass + 0.045f * engine.strobeEnvelope
          1 -> 0.042f + 0.072f * mid
          else -> 0.022f + 0.056f * high + 0.052f * highTrans
        }
      val rippleFreq =
        when (waveIdx) {
          0 -> 4f
          1 -> 6f
          else -> 9f
        }

      for (i in 0 until SAMPLES) {
        val idx = base + i
        val u = i / SAMPLES.toFloat()
        val theta = u * TWO_PI

        var lx = orbitX[idx] * w0 + starX[idx] * w1 + helixX[idx] * w2 + horizonX[idx] * w3
        var ly = orbitY[idx] * w0 + starY[idx] * w1 + helixY[idx] * w2 + horizonY[idx] * w3
        var lz = orbitZ[idx] * w0 + starZ[idx] * w1 + helixZ[idx] * w2 + horizonZ[idx] * w3

        // Modulación sinusoidal fluida de la energía acústica
        val waveMod =
          sin(theta * rippleFreq + breath * (if (waveIdx == 1) -1.25f else 1.0f) + waveIdx * 1.35f) *
            rippleAmp
        if (waveIdx == 2) {
          // Micro-oscilaciones rápidas del núcleo (agudos / shimmer)
          val micro = sin(shim * 7.8f + pointPhase[idx] * 2.8f) * (0.012f + 0.040f * highTrans)
          lx += micro + cos(theta * 3f + t) * waveMod * 0.45f
          ly += cos(shim * 7.1f + pointPhase[idx] * 2.3f) * (0.012f + 0.040f * highTrans) + waveMod
          lz += sin(theta * 4f - t) * waveMod * 0.50f
        } else {
          lx += cos(theta + t * 0.5f) * waveMod * 0.35f
          ly += waveMod * 0.95f
          lz += sin(theta + t * 0.5f) * waveMod * 0.35f
        }

        lx *= waveScale
        ly *= waveScale
        lz *= waveScale

        val rx = m00 * lx + m01 * ly + m02 * lz
        val ry = m10 * lx + m11 * ly + m12 * lz
        val rz = m20 * lx + m21 * ly + m22 * lz

        val depthZ = (camZ + rz).coerceAtLeast(0.65f)
        val persp = 1.85f / depthZ

        projX[idx] = centerX + rx * persp * fovScale
        projY[idx] = centerY + ry * persp * fovScale
        projDepth[idx] = ((4.55f - depthZ) / 2.75f).coerceIn(0f, 1f)

        // Profundidad de campo f/2.8: plano focal en el núcleo central (depthZ == camZ)
        val focalDelta = abs(rz) / 1.35f
        projBlur[idx] = focalDelta.coerceIn(0f, 1f)

        // Reflejo óptico 3D sobre el plano horizontal de obsidiana (ry reflejado en FLOOR_WORLD_Y)
        val distAboveFloor = (FLOOR_WORLD_Y - ry).coerceAtLeast(0.02f)
        val reflRy = FLOOR_WORLD_Y + distAboveFloor
        reflX[idx] = centerX + rx * persp * fovScale
        reflY[idx] = centerY + reflRy * persp * fovScale
        // Falloff óptico natural: más intenso cerca del plano y difuso al alejarse / hacia el observador
        val verticalFalloff = exp(-distAboveFloor * 1.15f)
        val waveReflectBoost = if (waveIdx == 0) 1.25f else if (waveIdx == 1) 0.88f else 0.72f
        reflFade[idx] = (verticalFalloff * waveReflectBoost * (0.45f + 0.55f * projDepth[idx])).coerceIn(0f, 1f)

        pinch[idx] =
          pinchOrbit[idx] * w0 +
            pinchStar[idx] * w1 +
            pinchHelix[idx] * w2 +
            pinchHorizon[idx] * w3
      }

      // Normales 2D suaves para abanicar los filamentos paralelos
      for (i in 0 until SAMPLES) {
        val prev = base + ((i - 1 + SAMPLES) % SAMPLES)
        val next = base + ((i + 1) % SAMPLES)
        val tx = projX[next] - projX[prev]
        val ty = projY[next] - projY[prev]
        val len = hypot(tx.toDouble(), ty.toDouble()).toFloat().coerceAtLeast(0.001f)
        val idx = base + i
        normX[idx] = -ty / len
        normY[idx] = tx / len
      }
    }
  }

  private fun fillEulerMatrix(out: FloatArray, rotY: Float, rotX: Float, rotZ: Float) {
    val cy = cos(rotY)
    val sy = sin(rotY)
    val cx = cos(rotX)
    val sx = sin(rotX)
    val cz = cos(rotZ)
    val sz = sin(rotZ)

    out[0] = cy * cz + sy * sx * sz
    out[1] = -cy * sz + sy * sx * cz
    out[2] = sy * cx
    out[3] = cx * sz
    out[4] = cx * cz
    out[5] = -sx
    out[6] = -sy * cz + cy * sx * sz
    out[7] = sy * sz + cy * sx * cz
    out[8] = cy * cx
  }
}

/**
 * Visualizador 3D **Antigravity** sobre negro OLED (`#000000`) con reflejo en piso de obsidiana,
 * profundidad de campo f/2.8 enfocada en el núcleo de agudos y arquitectura estrictamente Zero-GC.
 */
@Composable
fun LaserMeshVisualizer(
  enabled: Boolean,
  mode: LaserMode,
  intensity: Float,
  strobeIntensity: Float,
  reactivitySensitivity: Float,
  isPlaying: Boolean,
  bpm: Int,
  reactiveSignal: AudioReactiveSignal,
  modifier: Modifier = Modifier,
  isPreview: Boolean = false,
  bandSpectrum10: FloatArray? = null,
) {
  if (!enabled && !isPreview) return

  val engine = remember { LaserAudioReactiveEngine() }
  val buffers = remember { LaserMeshGeometryBuffers() }
  val frameTick = remember { mutableLongStateOf(0L) }

  val enabledRef = rememberUpdatedState(enabled)
  val modeRef = rememberUpdatedState(mode)
  val strobeRef = rememberUpdatedState(strobeIntensity)
  val sensRef = rememberUpdatedState(reactivitySensitivity)
  val playingRef = rememberUpdatedState(isPlaying)
  val bpmRef = rememberUpdatedState(bpm)
  val spectrumRef = rememberUpdatedState(bandSpectrum10)

  LaunchedEffect(isPlaying, enabled, isPreview) {
    if (
      !isPreview &&
        (!enabled || (!isPlaying && reactiveSignal.presenceState.value <= 0.002f && engine.isSettled()))
    ) {
      return@LaunchedEffect
    }

    var lastNanos = 0L
    while (true) {
      var settled = false
      withFrameNanos { nanos ->
        val dt =
          if (lastNanos == 0L) 0.016f
          else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = nanos

        if (isPreview) {
          if (enabledRef.value) {
            val pt = engine.elapsedSec + dt
            val sb = 0.22f + 0.76f * abs(sin(pt * 2.2f)).let { it * it * it }
            val sm = 0.26f + 0.62f * abs(sin(pt * 1.6f + 0.8f))
            val sh = 0.18f + 0.78f * abs(sin(pt * 4.5f + 1.4f)).let { it * it }
            engine.step(
              rawBass = sb,
              rawMid = sm,
              rawHigh = sh,
              dt = dt * if (playingRef.value) 1.15f else 0.82f,
              isPlaying = true,
              bpm = bpmRef.value,
              mode = modeRef.value,
              strobeIntensity = strobeRef.value,
              reactivitySensitivity = sensRef.value,
              presence = 1f,
            )
            frameTick.longValue++
          }
        } else {
          val active = playingRef.value && enabledRef.value
          val presence = reactiveSignal.presenceState.value
          val spec = spectrumRef.value
          if (spec != null && spec.size >= 10) {
            engine.stepFromBands(
              bands10 = spec,
              dt = dt,
              isPlaying = active,
              bpm = bpmRef.value,
              mode = modeRef.value,
              strobeIntensity = strobeRef.value,
              reactivitySensitivity = sensRef.value,
              presence = presence,
            )
          } else {
            engine.step(
              rawBass = reactiveSignal.bassEnergyState.value,
              rawMid = reactiveSignal.midEnergyState.value,
              rawHigh = reactiveSignal.trebleEnergyState.value,
              dt = dt,
              isPlaying = active,
              bpm = bpmRef.value,
              mode = modeRef.value,
              strobeIntensity = strobeRef.value,
              reactivitySensitivity = sensRef.value,
              presence = presence,
            )
          }
          frameTick.longValue++
          if (!active && presence <= 0.002f && engine.isSettled()) {
            settled = true
          }
        }
      }
      if (settled) break
    }
  }

  val clampedIntensity = intensity.coerceIn(0.25f, 1.0f)

  Canvas(modifier = modifier.fillMaxSize()) {
    frameTick.longValue

    if (isPreview) {
      drawRect(Color.Black)
      if (!enabled) return@Canvas
    }

    val presence = if (isPreview) 1f else reactiveSignal.presenceState.value
    if (presence <= 0.004f) return@Canvas

    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas

    // Eleva ligeramente la escultura para dar aire al plano de reflexión de obsidiana
    val centerYFrac = if (isPreview) 0.42f else 0.37f
    buffers.project(engine, w, h, centerYFrac)

    val masterGain = clampedIntensity * presence
    val strobe = engine.strobeEnvelope * masterGain
    val bass = engine.bassLevel
    val mid = engine.midLevel
    val high = engine.highLevel
    val highTrans = engine.highTransient
    val midMix = engine.midColorMix
    val warmMix = engine.highWarmth
    val closedFade = (1f - engine.morphWeights[3]).coerceIn(0f, 1f) // Solo Horizon Wave deja abiertas ondas 0 y 1

    // Colores dinámicos actuales según la energía acústica exacta de la especificación
    val bassColor = lerpRgb(BASS_BASE_R, BASS_BASE_G, BASS_BASE_B, BASS_PEAK_R, BASS_PEAK_G, BASS_PEAK_B, (bass * 0.85f + strobe * 0.65f).coerceIn(0f, 1f))
    val bassFlashColor = lerpRgb(bassColor.red, bassColor.green, bassColor.blue, 1f, 1f, 1f, (strobe * 0.62f).coerceIn(0f, 0.72f))
    val midColor = lerpRgb(MID_BASE_R, MID_BASE_G, MID_BASE_B, MID_PEAK_R, MID_PEAK_G, MID_PEAK_B, midMix)
    val highBaseTint = lerpRgb(HIGH_BASE_R, HIGH_BASE_G, HIGH_BASE_B, HIGH_GOLD_R, HIGH_GOLD_G, HIGH_GOLD_B, warmMix * 0.45f)
    val highPeakColor = lerpRgb(highBaseTint.red, highBaseTint.green, highBaseTint.blue, 1f, 1f, 1f, (high * 0.45f + highTrans * 0.72f).coerceIn(0f, 1f))

    val pX = buffers.projX
    val pY = buffers.projY
    val pD = buffers.projDepth
    val pBlur = buffers.projBlur
    val nX = buffers.normX
    val nY = buffers.normY
    val rX = buffers.reflX
    val rY = buffers.reflY
    val rFade = buffers.reflFade
    val pPinch = buffers.pinch
    val pPhase = buffers.pointPhase

    val baseSpreadPx = min(w, h) * (if (isPreview) 0.088f else 0.064f)
    val hairPx = (if (isPreview) 0.52.dp else 0.65.dp).toPx()
    val glowPx = (if (isPreview) 2.2.dp else 3.2.dp).toPx()
    val reflStrokePx = (if (isPreview) 2.8.dp else 4.2.dp).toPx()
    val dotBasePx = (if (isPreview) 0.75.dp else 0.98.dp).toPx()
    val shim = engine.shimmerPhase
    val lastSeg = LaserMeshGeometryBuffers.SAMPLES - 1

    // -------------------------------------------------------------------------
    // 1. PLANO DE SUELO (Obsidiana húmeda) + Glow volumétrico de contacto
    // -------------------------------------------------------------------------
    val floorCx = buffers.floorContactX
    val floorCy = buffers.floorContactY
    val floorW = buffers.floorScalePx * (if (isPreview) 2.75f else 2.90f)
    val floorH = floorW * 0.24f

    // Brillo ambiental base sutil bajo la escultura
    drawOval(
      color = bassColor.copy(alpha = ((0.032f + 0.048f * bass) * masterGain).coerceIn(0f, 0.12f)),
      topLeft = Offset(floorCx - floorW * 0.5f, floorCy - floorH * 0.5f),
      size = Size(floorW, floorH),
      blendMode = BlendMode.Plus,
    )
    drawOval(
      color = midColor.copy(alpha = ((0.022f + 0.036f * mid) * masterGain).coerceIn(0f, 0.09f)),
      topLeft = Offset(floorCx - floorW * 0.34f, floorCy - floorH * 0.36f),
      size = Size(floorW * 0.68f, floorH * 0.72f),
      blendMode = BlendMode.Plus,
    )

    // Destello instantáneo del estrobo de bajos sobre el piso húmedo
    if (strobe > 0.01f) {
      drawOval(
        color = bassFlashColor.copy(alpha = (strobe * 0.16f).coerceIn(0f, 0.20f)),
        topLeft = Offset(floorCx - floorW * 0.62f, floorCy - floorH * 0.65f),
        size = Size(floorW * 1.24f, floorH * 1.30f),
        blendMode = BlendMode.Plus,
      )
      drawOval(
        color = Color.White.copy(alpha = (strobe * 0.12f).coerceIn(0f, 0.15f)),
        topLeft = Offset(floorCx - floorW * 0.28f, floorCy - floorH * 0.28f),
        size = Size(floorW * 0.56f, floorH * 0.56f),
        blendMode = BlendMode.Plus,
      )
    }

    // -------------------------------------------------------------------------
    // 2. REFLEXIÓN ÓPTICA DIFUSA EN EL PISO (roughness 0.18, intensity 0.35)
    // -------------------------------------------------------------------------
    for (waveIdx in 0 until LaserMeshGeometryBuffers.WAVE_COUNT) {
      val base = waveIdx * LaserMeshGeometryBuffers.SAMPLES
      val isClosedWave = waveIdx == 2 // El núcleo siempre es cerrado
      val stride = if (waveIdx == 2) 3 else 2
      val waveReflColor =
        when (waveIdx) {
          0 -> bassFlashColor
          1 -> midColor
          else -> highPeakColor
        }
      val energyGain =
        when (waveIdx) {
          0 -> 0.42f + 0.50f * bass + 0.90f * strobe
          1 -> 0.32f + 0.48f * mid + 0.28f * engine.midAccent
          else -> 0.28f + 0.45f * high + 0.50f * highTrans
        }

      var i = 0
      while (i <= lastSeg) {
        val nextI = (i + stride) % LaserMeshGeometryBuffers.SAMPLES
        val wraps = i + stride > lastSeg
        val segMask = if (wraps && !isClosedWave) closedFade else 1f
        if (segMask > 0.04f) {
          val idxA = base + i
          val idxB = base + nextI
          val fade = (rFade[idxA] + rFade[idxB]) * 0.5f
          val reflAlpha =
            (FLOOR_REFLECTION_INTENSITY * 0.34f * energyGain * fade * masterGain * segMask)
              .coerceIn(0f, 0.34f)
          if (reflAlpha > 0.008f) {
            drawLine(
              color = waveReflColor.copy(alpha = reflAlpha),
              start = Offset(rX[idxA], rY[idxA]),
              end = Offset(rX[idxB], rY[idxB]),
              strokeWidth = reflStrokePx * (if (waveIdx == 0) 1.35f else 1.0f),
              cap = StrokeCap.Round,
              blendMode = BlendMode.Plus,
            )
          }
        }
        i += stride
      }
    }

    // -------------------------------------------------------------------------
    // 3. AURA VOLUMÉTRICA DEL ESTROBO DE BAJOS (OLED-safe)
    // -------------------------------------------------------------------------
    if (strobe > 0.01f) {
      val cx = w * 0.5f + engine.camDriftX * w * 0.18f
      val cy = h * centerYFrac + engine.camDriftY * h * 0.12f
      val maxR = min(w, h) * (if (isPreview) 0.72f else 0.62f)
      val c = Offset(cx, cy)

      drawCircle(
        color = bassColor.copy(alpha = (strobe * 0.12f).coerceIn(0f, 0.14f)),
        radius = maxR,
        center = c,
        blendMode = BlendMode.Plus,
      )
      drawCircle(
        color = bassFlashColor.copy(alpha = (strobe * 0.10f).coerceIn(0f, 0.12f)),
        radius = maxR * 0.48f,
        center = c,
        blendMode = BlendMode.Plus,
      )
    }

    // -------------------------------------------------------------------------
    // 4. ESCULTURA 3D PRINCIPAL (Externa Bajos → Media Dual → Núcleo Agudos)
    // -------------------------------------------------------------------------
    for (waveIdx in 0 until LaserMeshGeometryBuffers.WAVE_COUNT) {
      val base = waveIdx * LaserMeshGeometryBuffers.SAMPLES
      val strandCount = LaserMeshGeometryBuffers.STRANDS_PER_WAVE[waveIdx]
      val halfStrands = (strandCount - 1) * 0.5f
      val isClosedWave = waveIdx == 2

      val spreadScale =
        baseSpreadPx *
          when (waveIdx) {
            0 -> 1.15f + 0.52f * bass + 0.42f * strobe
            1 -> 0.85f + 0.45f * mid + 0.30f * engine.midAccent
            else -> 0.48f + 0.32f * high + 0.38f * highTrans
          }

      for (i in 0..lastSeg) {
        val isWrapSegment = i == lastSeg
        val segMask = if (isWrapSegment && !isClosedWave) closedFade else 1f
        if (segMask <= 0.02f) continue

        val idxA = base + i
        val idxB = base + ((i + 1) % LaserMeshGeometryBuffers.SAMPLES)
        val depth = (pD[idxA] + pD[idxB]) * 0.5f
        val blur = (pBlur[idxA] + pBlur[idxB]) * 0.5f // 0 en plano focal central, 1 lejos (f/2.8)
        val depthAtten = 0.24f + 0.76f * depth * depth
        val dofSharpness = 1f - 0.32f * blur

        val ax = pX[idxA]
        val ay = pY[idxA]
        val bx = pX[idxB]
        val by = pY[idxB]
        val nax = nX[idxA]
        val nay = nY[idxA]
        val nbx = nX[idxB]
        val nby = nY[idxB]
        val pa = pPinch[idxA] * spreadScale
        val pb = pPinch[idxB] * spreadScale

        // Color exacto de segmento modulado por onda y crestas energéticas (no aleatorio)
        val crestWave = 0.5f + 0.5f * sin((i.toFloat() / LaserMeshGeometryBuffers.SAMPLES) * TWO_PI * 2f + shim * 0.45f)
        val segColor =
          when (waveIdx) {
            0 -> {
              // Añil profundo → Azul eléctrico cian → Blanco estrobo en crestas
              val bMix = (bass * 0.65f + strobe * 0.85f * (0.45f + 0.55f * depth)).coerceIn(0f, 1f)
              val cyan = lerpRgb(BASS_BASE_R, BASS_BASE_G, BASS_BASE_B, BASS_PEAK_R, BASS_PEAK_G, BASS_PEAK_B, bMix)
              lerpRgb(cyan.red, cyan.green, cyan.blue, 1f, 1f, 1f, (strobe * (0.38f + 0.45f * depth)).coerceIn(0f, 0.82f))
            }
            1 -> {
              // Paleta dual controlada: Violeta / Amatista tenue ↔ Coral / Rosa pastel
              val mMix = (midMix * 0.68f + crestWave * (0.18f + 0.32f * mid)).coerceIn(0f, 1f)
              lerpRgb(MID_BASE_R, MID_BASE_G, MID_BASE_B, MID_PEAK_R, MID_PEAK_G, MID_PEAK_B, mMix)
            }
            else -> {
              // Glacial pálido / oro blanco tenue → Blanco destello en transitorios de agudos
              val hMix = (high * 0.40f + highTrans * 0.80f + crestWave * 0.22f * high).coerceIn(0f, 1f)
              lerpRgb(highBaseTint.red, highBaseTint.green, highBaseTint.blue, 1f, 1f, 1f, hMix)
            }
          }

        // Pasada de exposición larga (aura suave difuminada por profundidad de campo)
        val coreGlowAlpha =
          ((when (waveIdx) {
            0 -> 0.06f + 0.16f * bass + 0.34f * strobe
            1 -> 0.08f + 0.15f * mid + 0.14f * engine.midAccent
            else -> 0.11f + 0.18f * high + 0.24f * highTrans
          }) * depthAtten * masterGain * segMask)
            .coerceIn(0f, 0.52f)
        if (coreGlowAlpha > 0.01f) {
          drawLine(
            color = segColor.copy(alpha = coreGlowAlpha),
            start = Offset(ax, ay),
            end = Offset(bx, by),
            strokeWidth = glowPx * (0.80f + 0.90f * blur + 0.35f * depth),
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
          )
        }

        // Filamentos paralelos fotoluminiscentes
        for (s in 0 until strandCount) {
          val offsetFrac = (s - halfStrands) / halfStrands.coerceAtLeast(1f)
          val edgeFade = 1f - 0.56f * abs(offsetFrac)
          val baseStrandAlpha =
            when (waveIdx) {
              0 -> 0.14f + 0.26f * edgeFade + 0.28f * bass + 0.58f * strobe
              1 -> 0.18f + 0.32f * edgeFade + 0.28f * mid + 0.20f * engine.midAccent
              else -> 0.22f + 0.34f * edgeFade + 0.26f * high + 0.38f * highTrans
            }
          val strandAlpha =
            (baseStrandAlpha * depthAtten * dofSharpness * masterGain * segMask * (0.48f + 0.52f * edgeFade))
              .coerceIn(0f, 0.96f)
          if (strandAlpha <= 0.015f) continue

          val offA = offsetFrac * pa
          val offB = offsetFrac * pb

          // En onda media, los filamentos alternan sutilmente entre violeta y coral
          val strandColor =
            if (waveIdx == 1) {
              val edgeTint = (midMix + offsetFrac * 0.26f).coerceIn(0f, 1f)
              lerpRgb(MID_BASE_R, MID_BASE_G, MID_BASE_B, MID_PEAK_R, MID_PEAK_G, MID_PEAK_B, edgeTint)
                .copy(alpha = strandAlpha)
            } else {
              segColor.copy(alpha = strandAlpha)
            }

          val widthMult =
            when (waveIdx) {
              0 -> 1.10f + 0.55f * blur
              1 -> 0.98f + 0.40f * blur
              else -> 0.68f + 0.25f * blur // Núcleo compuesto por filamentos hiper-finos
            }

          drawLine(
            color = strandColor,
            start = Offset(ax + nax * offA, ay + nay * offA),
            end = Offset(bx + nbx * offB, by + nby * offB),
            strokeWidth = hairPx * widthMult * (if (abs(offsetFrac) < 0.22f) 1.24f else 0.90f),
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
          )
        }

        // Micro-circular photoluminescent bokeh (principalmente en el núcleo de agudos)
        val dotStep = if (waveIdx == 2) 2 else 5
        if (i % dotStep == 0) {
          val twinkleRaw = 0.5f + 0.5f * sin(shim * (if (waveIdx == 2) 4.6f else 2.6f) + pPhase[idxA])
          val sparkle =
            twinkleRaw * twinkleRaw *
              when (waveIdx) {
                2 -> 0.36f + 0.72f * high + 0.92f * highTrans
                1 -> 0.10f + 0.30f * mid + 0.26f * engine.midAccent
                else -> 0.12f + 0.70f * strobe
              }
          if (sparkle > 0.20f) {
            val spOff = sin(pPhase[idxA] * 3.1f) * pa * 0.92f
            val sx = ax + nax * spOff
            val sy = ay + nay * spOff
            val spAlpha = (sparkle * 0.62f * depthAtten * masterGain).coerceIn(0f, 0.92f)
            val bokehRadius = dotBasePx * (2.1f + 2.4f * sparkle) * (1f + 0.55f * blur)
            drawCircle(
              color = segColor.copy(alpha = spAlpha * 0.36f),
              radius = bokehRadius,
              center = Offset(sx, sy),
              blendMode = BlendMode.Plus,
            )
            drawCircle(
              color = Color.White.copy(alpha = spAlpha * 0.92f),
              radius = dotBasePx * (0.72f + 0.60f * sparkle),
              center = Offset(sx, sy),
              blendMode = BlendMode.Plus,
            )
          }
        }
      }
    }
  }
}

private fun lerp(cur: Float, target: Float, alpha: Float): Float = cur + (target - cur) * alpha

private fun envAlpha(dt: Float, tau: Float): Float = 1f - exp(-dt / tau.coerceAtLeast(0.001f))

private fun smoothstep(x: Float): Float {
  val t = x.coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

private fun lerpRgb(
  r1: Float,
  g1: Float,
  b1: Float,
  r2: Float,
  g2: Float,
  b2: Float,
  t: Float,
): Color {
  val k = t.coerceIn(0f, 1f)
  return Color(
    red = r1 + (r2 - r1) * k,
    green = g1 + (g2 - g1) * k,
    blue = b1 + (b2 - b1) * k,
    alpha = 1f,
  )
}

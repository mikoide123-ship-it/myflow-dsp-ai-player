package com.example.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/**
 * Señal audiorítmica suavizada a 60/120 fps mediante envolvente exponencial asimétrica
 * (attack ~26ms, release ~165ms), detección de transientes de bombo/energía y tracking continuo
 * de BPM, con cancelación estricta cuando `staticVisualMode == true`, `!isPlaying` o el ciclo de
 * vida pierde `Lifecycle.State.STARTED`.
 * Al exponer [State<Float>], sus lecturas dentro de `graphicsLayer` y `Canvas` no disparan recomposiciones.
 */
@Stable
class AudioReactiveSignal(
  val energyState: State<Float>,
  val presenceState: State<Float>,
  val stereoSpreadState: State<Float>,
  val phaseSecState: State<Float>,
  val isAnimationActiveState: State<Boolean> = mutableStateOf(false),
  val beatPulseState: State<Float> = mutableFloatStateOf(0f),
  val beatCountState: State<Float> = mutableFloatStateOf(0f),
)

@Composable
fun rememberAudioReactiveSignal(
  isPlaying: Boolean,
  rmsLeft: Float,
  rmsRight: Float,
  peakEnergy: Float,
  bpm: Int,
  liveAmplitude: Float? = null,
  staticVisualMode: Boolean = false,
): AudioReactiveSignal {
  val lifecycleOwner = LocalLifecycleOwner.current
  val lifecycleState by rememberLifecycleState()
  val isAnimationAllowed =
    shouldAnimateVisuals(
      staticVisualMode = staticVisualMode,
      isPlaying = isPlaying,
      lifecycleState = lifecycleState,
    )

  val energy = remember { mutableFloatStateOf(0f) }
  val presence = remember { mutableFloatStateOf(0f) }
  val stereoSpread = remember { mutableFloatStateOf(0f) }
  val phaseSec = remember { mutableFloatStateOf(0f) }
  val beatPulse = remember { mutableFloatStateOf(0f) }
  val beatCount = remember { mutableFloatStateOf(0f) }
  val isAnimationActive = remember { mutableStateOf(false) }

  val rmsLRef = rememberUpdatedState(rmsLeft)
  val rmsRRef = rememberUpdatedState(rmsRight)
  val peakRef = rememberUpdatedState(peakEnergy)
  val bpmRef = rememberUpdatedState(bpm)
  val liveAmpRef = rememberUpdatedState(liveAmplitude)

  LaunchedEffect(isAnimationAllowed, lifecycleOwner) {
    // Cancelación estricta: si está estático, en pausa o fuera de STARTED, cero loops activos.
    if (!isAnimationAllowed) {
      isAnimationActive.value = false
      energy.floatValue = 0f
      presence.floatValue = 0f
      stereoSpread.floatValue = 0f
      beatPulse.floatValue = 0f
      return@LaunchedEffect
    }

    try {
      lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        isAnimationActive.value = true
        var lastFrameNanos = 0L
        var rollingAvg = 0f
        val attackTau = 0.026f // ~26 ms ataque rápido para golpes de kick en tiempo real
        val releaseTau = 0.165f // ~165 ms caída ajustada y musical
        val beatAttackTau = 0.022f
        val beatReleaseTau = 0.135f
        val playRiseTau = 0.120f // Entrada suave al reanudar reproducción en foreground

        try {
          while (true) {
            withInfiniteAnimationFrameNanos { frameNanos ->
              val dt =
                if (lastFrameNanos == 0L) 0.016f
                else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
              lastFrameNanos = frameNanos

              phaseSec.floatValue += dt

              val pCoeff = 1f - exp(-dt / playRiseTau)
              val nextPresence = presence.floatValue + (1f - presence.floatValue) * pCoeff
              presence.floatValue = nextPresence.coerceIn(0f, 1f)

              // Energía objetivo desde telemetría DSP en vivo + respiración orgánica si el pasaje es muy suave
              val l = rmsLRef.value.coerceIn(0f, 1f)
              val r = rmsRRef.value.coerceIn(0f, 1f)
              val pk = peakRef.value.coerceIn(0f, 1f)
              val avgRms = (l + r) * 0.5f
              val beatHz = bpmRef.value.coerceIn(65, 175) / 60f
              val t = phaseSec.floatValue

              // Contador continuo de beats para evitar saltos de fase si cambia el BPM
              val nextBeatCount = beatCount.floatValue + dt * beatHz
              beatCount.floatValue = nextBeatCount
              val beatFrac = nextBeatCount - floor(nextBeatCount)
              val bpmKick = exp(-beatFrac * 4.5f)

              val beatSin = sin(nextBeatCount * PI.toFloat())
              val organicFloor =
                0.16f + 0.16f * (beatSin * beatSin) + 0.06f * sin(t * 1.8f + 0.7f)

              val measured =
                when {
                  avgRms > 0.003f || pk > 0.006f -> (avgRms * 2.25f + pk * 0.68f).coerceIn(0f, 1f)
                  liveAmpRef.value != null -> liveAmpRef.value!!.coerceIn(0f, 1f)
                  else -> organicFloor
                }
              val targetEnergy = maxOf(measured, organicFloor).coerceIn(0f, 1f)

              // Detección de transientes de audio real respecto a la media móvil reciente
              val avgCoeff = 1f - exp(-dt / 0.18f)
              rollingAvg += (measured - rollingAvg) * avgCoeff
              val transient = ((measured - rollingAvg) * 3.2f).coerceIn(0f, 1f)

              val currentE = energy.floatValue
              val eTau = if (targetEnergy > currentE) attackTau else releaseTau
              val eCoeff = 1f - exp(-dt / eTau)
              val nextE = currentE + (targetEnergy - currentE) * eCoeff
              energy.floatValue = nextE.coerceIn(0f, 1f)

              // Pulso del beat combinando transientes reales + pulso BPM escalado por energía
              val targetBeatPulse =
                maxOf(transient, bpmKick * (0.45f + 0.55f * targetEnergy)).coerceIn(0f, 1f)
              val currentBeat = beatPulse.floatValue
              val bTau = if (targetBeatPulse > currentBeat) beatAttackTau else beatReleaseTau
              val bCoeff = 1f - exp(-dt / bTau)
              val nextBeat = currentBeat + (targetBeatPulse - currentBeat) * bCoeff
              beatPulse.floatValue = nextBeat.coerceIn(0f, 1f)

              // Amplitud estéreo (L - R) suavizada
              val targetSpread = (abs(l - r) * 2.1f).coerceIn(0f, 0.35f)
              val sCoeff = 1f - exp(-dt / releaseTau)
              val nextSpread =
                stereoSpread.floatValue + (targetSpread - stereoSpread.floatValue) * sCoeff
              stereoSpread.floatValue = nextSpread.coerceIn(0f, 0.35f)
            }
          }
        } finally {
          isAnimationActive.value = false
          energy.floatValue = 0f
          presence.floatValue = 0f
          stereoSpread.floatValue = 0f
          beatPulse.floatValue = 0f
        }
      }
    } finally {
      isAnimationActive.value = false
      energy.floatValue = 0f
      presence.floatValue = 0f
      stereoSpread.floatValue = 0f
      beatPulse.floatValue = 0f
    }
  }

  return remember {
    AudioReactiveSignal(
      energyState = energy,
      presenceState = presence,
      stereoSpreadState = stereoSpread,
      phaseSecState = phaseSec,
      isAnimationActiveState = isAnimationActive,
      beatPulseState = beatPulse,
      beatCountState = beatCount,
    )
  }
}

/**
 * Visualizador de onda monocromático Obsidian Monolith en Canvas (altura recomendada 36.dp).
 * Traza 3 ondas armónicas fluidas en blanco/titanio y micro-matiz rosa cuarzo con cero
 * asignaciones de objetos (`Path`, `Brush`, `Stroke`, `Array`) dentro de `Canvas`.
 * En reposo, pausa, modo estático o background se detiene completamente en una línea serena.
 */
@Composable
fun ReactiveWaveVisualizer(
  isPlaying: Boolean,
  bpm: Int,
  spatialSurroundEnabled: Boolean,
  bassBoostStrength: Int,
  bandLevelsMb: List<Int> = emptyList(),
  liveAmplitude: Float? = null,
  rmsLeft: Float = 0f,
  rmsRight: Float = 0f,
  peakEnergy: Float = 0f,
  height: Dp = 36.dp,
  reactiveSignal: AudioReactiveSignal? = null,
  staticVisualMode: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val signal =
    reactiveSignal
      ?: rememberAudioReactiveSignal(
        isPlaying = isPlaying,
        rmsLeft = rmsLeft,
        rmsRight = rmsRight,
        peakEnergy = peakEnergy,
        bpm = bpm,
        liveAmplitude = liveAmplitude,
        staticVisualMode = staticVisualMode,
      )

  val beatHz = (bpm.coerceIn(65, 175) / 60f)
  val subBassFactor =
    when {
      spatialSurroundEnabled && bassBoostStrength > 350 -> 1.22f
      spatialSurroundEnabled || bassBoostStrength > 250 -> 1.10f
      else -> 0.90f
    }
  val eqLowBoost =
    remember(bandLevelsMb) {
      val lowAvg = bandLevelsMb.take(3).takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f
      (1f + (lowAvg / 3200f)).coerceIn(0.80f, 1.28f)
    }
  val eqMidBoost =
    remember(bandLevelsMb) {
      val midAvg = bandLevelsMb.drop(3).take(4).takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f
      (1f + (midAvg / 3200f)).coerceIn(0.80f, 1.28f)
    }

  // Objetos reutilizables pre-asignados: cero asignaciones dentro de `Canvas` por frame
  val density = LocalDensity.current
  val reusablePath = remember { Path() }
  val restLineStrokePx = remember(density) { with(density) { 1.0.dp.toPx() } }
  val tertiaryStroke =
    remember(density) { Stroke(width = with(density) { 1.0.dp.toPx() }, cap = StrokeCap.Round) }
  val midStroke =
    remember(density) { Stroke(width = with(density) { 1.2.dp.toPx() }, cap = StrokeCap.Round) }
  val primaryStroke =
    remember(density) { Stroke(width = with(density) { 1.5.dp.toPx() }, cap = StrokeCap.Round) }

  val restLineBrush =
    remember {
      Brush.horizontalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.16f to TitaniumAccent,
            0.50f to IvoryAccent,
            0.84f to TitaniumAccent,
            1.0f to Color.Transparent,
          )
      )
    }
  val tertiaryWaveBrush =
    remember {
      Brush.horizontalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.20f to RoseQuartz.copy(alpha = 0.24f),
            0.50f to RoseQuartz.copy(alpha = 0.28f),
            0.80f to RoseQuartz.copy(alpha = 0.24f),
            1.0f to Color.Transparent,
          )
      )
    }
  val midWaveBrush =
    remember {
      Brush.horizontalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.18f to TitaniumAccent.copy(alpha = 0.28f),
            0.50f to TitaniumAccent.copy(alpha = 0.28f),
            0.82f to TitaniumAccent.copy(alpha = 0.28f),
            1.0f to Color.Transparent,
          )
      )
    }
  val primaryWaveBrush =
    remember {
      Brush.horizontalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.15f to IvoryAccent.copy(alpha = 0.35f),
            0.50f to IvoryAccent.copy(alpha = 0.65f),
            0.85f to IvoryAccent.copy(alpha = 0.35f),
            1.0f to Color.Transparent,
          )
      )
    }

  Canvas(modifier = modifier.fillMaxWidth().height(height)) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas
    val midY = h * 0.5f
    val maxAmp = h * 0.40f

    // Lectura en fase de dibujo: cero recomposiciones y cero asignaciones a 60/120 fps
    val t = signal.phaseSecState.value
    val smoothedEnergy = signal.energyState.value
    val presence = signal.presenceState.value
    val spread = signal.stereoSpreadState.value

    // Línea horizontal serena casi imperceptible en reposo/estático/pausa (alpha 0.14f)
    val restLineAlpha = (0.14f * (1f - presence * 0.65f)).coerceIn(0f, 1f)
    if (restLineAlpha > 0.005f) {
      drawLine(
        brush = restLineBrush,
        start = Offset(0f, midY),
        end = Offset(w, midY),
        strokeWidth = restLineStrokePx,
        cap = StrokeCap.Round,
        alpha = restLineAlpha,
      )
    }

    if (presence > 0.004f) {
      val dynamicAmp = maxAmp * (0.18f + 0.88f * smoothedEnergy) * presence

      // 1. Onda terciaria de fondo: rosa cuarzo suave, grosor 1.0.dp
      drawHarmonicWaveZeroAlloc(
        path = reusablePath,
        width = w,
        midY = midY,
        amplitude = dynamicAmp * 0.78f * subBassFactor * eqLowBoost,
        frequency = 2.05f,
        phase = t * (beatHz * 2.1f) + 1.9f,
        secondaryFreq = 4.1f,
        secondaryPhase = -t * 2.3f,
        brush = tertiaryWaveBrush,
        alpha = presence,
        stroke = tertiaryStroke,
      )

      // 2. Onda armónica intermedia: titanio, grosor 1.2.dp
      drawHarmonicWaveZeroAlloc(
        path = reusablePath,
        width = w,
        midY = midY,
        amplitude = dynamicAmp * (0.88f + spread) * eqMidBoost,
        frequency = 3.1f,
        phase = -t * (beatHz * 2.8f) + 0.7f,
        secondaryFreq = 5.9f,
        secondaryPhase = t * 3.0f,
        brush = midWaveBrush,
        alpha = presence,
        stroke = midStroke,
      )

      // 3. Onda principal: blanco marfil, grosor 1.5.dp
      drawHarmonicWaveZeroAlloc(
        path = reusablePath,
        width = w,
        midY = midY,
        amplitude = dynamicAmp,
        frequency = 2.55f,
        phase = t * (beatHz * 3.2f),
        secondaryFreq = 5.2f,
        secondaryPhase = -t * 3.7f + 1.2f,
        brush = primaryWaveBrush,
        alpha = presence,
        stroke = primaryStroke,
      )
    }
  }
}

private fun DrawScope.drawHarmonicWaveZeroAlloc(
  path: Path,
  width: Float,
  midY: Float,
  amplitude: Float,
  frequency: Float,
  phase: Float,
  secondaryFreq: Float,
  secondaryPhase: Float,
  brush: Brush,
  alpha: Float,
  stroke: Stroke,
) {
  val sampleCount = 48
  val stepX = width / sampleCount
  val twoPi = (2.0 * PI).toFloat()

  path.reset()
  var prevX = 0f
  var prevY = midY
  for (i in 0..sampleCount) {
    val u = i / sampleCount.toFloat()
    // Ventana de Hann: atenuación natural a 0 en ambos bordes izquierdo y derecho
    val hann = 0.5f * (1f - cos(twoPi * u))
    val carrier =
      0.72f * sin(u * frequency * twoPi + phase) +
        0.28f * sin(u * secondaryFreq * twoPi + secondaryPhase)
    val currX = i * stepX
    val currY = midY + carrier * amplitude * hann
    if (i == 0) {
      path.moveTo(currX, currY)
    } else {
      val cx = (prevX + currX) * 0.5f
      path.cubicTo(cx, prevY, cx, currY, currX, currY)
    }
    prevX = currX
    prevY = currY
  }

  drawPath(
    path = path,
    brush = brush,
    alpha = alpha.coerceIn(0f, 1f),
    style = stroke,
  )
}

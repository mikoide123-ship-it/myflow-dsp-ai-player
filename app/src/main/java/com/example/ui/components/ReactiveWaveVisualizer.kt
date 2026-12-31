package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Señal audiorítmica suavizada a 60/120 fps mediante envolvente exponencial asimétrica
 * (attack ~60ms, release ~220ms) y retorno a reposo en < 300ms al pausar.
 * Al exponer [State<Float>], sus lecturas dentro de `graphicsLayer` y `Canvas` no disparan recomposiciones.
 */
@Stable
class AudioReactiveSignal(
  val energyState: State<Float>,
  val presenceState: State<Float>,
  val stereoSpreadState: State<Float>,
  val phaseSecState: State<Float>,
  val bassEnergyState: State<Float> = energyState,
  val midEnergyState: State<Float> = energyState,
  val trebleEnergyState: State<Float> = energyState,
)

@Composable
fun rememberAudioReactiveSignal(
  isPlaying: Boolean,
  rmsLeft: Float,
  rmsRight: Float,
  peakEnergy: Float,
  bpm: Int,
  liveAmplitude: Float? = null,
  bassEnergy: Float = 0f,
  midEnergy: Float = 0f,
  trebleEnergy: Float = 0f,
): AudioReactiveSignal {
  val energy = remember { mutableFloatStateOf(0f) }
  val presence = remember { mutableFloatStateOf(0f) }
  val stereoSpread = remember { mutableFloatStateOf(0f) }
  val phaseSec = remember { mutableFloatStateOf(0f) }
  val bass = remember { mutableFloatStateOf(0f) }
  val mid = remember { mutableFloatStateOf(0f) }
  val treble = remember { mutableFloatStateOf(0f) }

  val playingRef = rememberUpdatedState(isPlaying)
  val rmsLRef = rememberUpdatedState(rmsLeft)
  val rmsRRef = rememberUpdatedState(rmsRight)
  val peakRef = rememberUpdatedState(peakEnergy)
  val bpmRef = rememberUpdatedState(bpm)
  val liveAmpRef = rememberUpdatedState(liveAmplitude)
  val bassRef = rememberUpdatedState(bassEnergy)
  val midRef = rememberUpdatedState(midEnergy)
  val trebleRef = rememberUpdatedState(trebleEnergy)

  LaunchedEffect(isPlaying) {
    // Si está en pausa y ya se asentó en reposo, no consume ciclos de frame
    if (
      !isPlaying &&
        energy.floatValue <= 0.001f &&
        presence.floatValue <= 0.001f &&
        bass.floatValue <= 0.001f &&
        mid.floatValue <= 0.001f &&
        treble.floatValue <= 0.001f
    ) {
      energy.floatValue = 0f
      presence.floatValue = 0f
      stereoSpread.floatValue = 0f
      bass.floatValue = 0f
      mid.floatValue = 0f
      treble.floatValue = 0f
      return@LaunchedEffect
    }

    var lastFrameNanos = 0L
    val attackTau = 0.060f // ~60 ms ataque rápido y líquido
    val releaseTau = 0.220f // ~220 ms caída orgánica
    val pauseTau = 0.060f // < 300 ms para retornar a reposo completo al pausar
    val playRiseTau = 0.085f

    val bassAttackTau = 0.045f
    val bassReleaseTau = 0.190f
    val midAttackTau = 0.055f
    val midReleaseTau = 0.210f
    val trebleAttackTau = 0.032f
    val trebleReleaseTau = 0.130f
    val treblePauseTau = 0.055f

    while (true) {
      var settled = false
      withFrameNanos { frameNanos ->
        val dt =
          if (lastFrameNanos == 0L) 0.016f
          else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = frameNanos

        val active = playingRef.value
        if (active) {
          phaseSec.floatValue += dt
        }

        // Presencia global (0f en pausa -> 1f reproduciendo)
        val targetPresence = if (active) 1f else 0f
        val pTau = if (active) playRiseTau else pauseTau
        val pCoeff = 1f - exp(-dt / pTau)
        val nextPresence = presence.floatValue + (targetPresence - presence.floatValue) * pCoeff
        presence.floatValue =
          if (!active && nextPresence < 0.002f) 0f else nextPresence.coerceIn(0f, 1f)

        val t = phaseSec.floatValue
        val beatHz = bpmRef.value.coerceIn(65, 175) / 60f

        // Energía objetivo desde telemetría DSP en vivo + respiración orgánica si el pasaje es muy suave
        val targetEnergy =
          if (active) {
            val l = rmsLRef.value.coerceIn(0f, 1f)
            val r = rmsRRef.value.coerceIn(0f, 1f)
            val pk = peakRef.value.coerceIn(0f, 1f)
            val avgRms = (l + r) * 0.5f
            val beatSin = sin(t * beatHz * PI.toFloat())
            val organicFloor = 0.16f + 0.14f * (beatSin * beatSin) + 0.06f * sin(t * 1.8f + 0.7f)

            val measured =
              when {
                avgRms > 0.003f || pk > 0.006f -> (avgRms * 1.85f + pk * 0.52f).coerceIn(0f, 1f)
                liveAmpRef.value != null -> liveAmpRef.value!!.coerceIn(0f, 1f)
                else -> organicFloor
              }
            maxOf(measured, organicFloor).coerceIn(0f, 1f)
          } else {
            0f
          }

        val currentE = energy.floatValue
        val eTau =
          when {
            !active -> pauseTau
            targetEnergy > currentE -> attackTau
            else -> releaseTau
          }
        val eCoeff = 1f - exp(-dt / eTau)
        val nextE = currentE + (targetEnergy - currentE) * eCoeff
        energy.floatValue = if (!active && nextE < 0.002f) 0f else nextE.coerceIn(0f, 1f)

        // Energías de 3 bandas (Bajos / Medios / Agudos) con fallback rítmico desfasado
        val targetBass: Float
        val targetMid: Float
        val targetTreble: Float
        if (active) {
          val rawB = bassRef.value.coerceIn(0f, 1f)
          val rawM = midRef.value.coerceIn(0f, 1f)
          val rawT = trebleRef.value.coerceIn(0f, 1f)
          val hasMeasuredBands = rawB > 0.003f || rawM > 0.003f || rawT > 0.003f

          val beatWave = sin(t * beatHz * PI.toFloat())
          val midWave = sin(t * beatHz * 2f * PI.toFloat() + 0.9f)
          val trebleWave = sin(t * beatHz * 3f * PI.toFloat() + 1.7f) * cos(t * beatHz * 1.5f * PI.toFloat())

          val bassFloor = (0.14f + 0.22f * (beatWave * beatWave) * targetEnergy).coerceIn(0f, 1f)
          val midFloor = (0.12f + 0.20f * (midWave * midWave) * targetEnergy).coerceIn(0f, 1f)
          val trebleFloor = (0.10f + 0.24f * (trebleWave * trebleWave) * targetEnergy).coerceIn(0f, 1f)

          if (hasMeasuredBands) {
            targetBass = maxOf(rawB, bassFloor * 0.45f).coerceIn(0f, 1f)
            targetMid = maxOf(rawM, midFloor * 0.45f).coerceIn(0f, 1f)
            targetTreble = maxOf(rawT, trebleFloor * 0.45f).coerceIn(0f, 1f)
          } else {
            targetBass = (bassFloor * 0.85f + targetEnergy * 0.35f).coerceIn(0f, 1f)
            targetMid = (midFloor * 0.90f + targetEnergy * 0.30f).coerceIn(0f, 1f)
            targetTreble = (trebleFloor * 0.95f + targetEnergy * 0.22f).coerceIn(0f, 1f)
          }
        } else {
          targetBass = 0f
          targetMid = 0f
          targetTreble = 0f
        }

        val currentB = bass.floatValue
        val bTau =
          when {
            !active -> pauseTau
            targetBass > currentB -> bassAttackTau
            else -> bassReleaseTau
          }
        val nextB = currentB + (targetBass - currentB) * (1f - exp(-dt / bTau))
        bass.floatValue = if (!active && nextB < 0.002f) 0f else nextB.coerceIn(0f, 1f)

        val currentM = mid.floatValue
        val mTau =
          when {
            !active -> pauseTau
            targetMid > currentM -> midAttackTau
            else -> midReleaseTau
          }
        val nextM = currentM + (targetMid - currentM) * (1f - exp(-dt / mTau))
        mid.floatValue = if (!active && nextM < 0.002f) 0f else nextM.coerceIn(0f, 1f)

        val currentT = treble.floatValue
        val tTau =
          when {
            !active -> treblePauseTau
            targetTreble > currentT -> trebleAttackTau
            else -> trebleReleaseTau
          }
        val nextT = currentT + (targetTreble - currentT) * (1f - exp(-dt / tTau))
        treble.floatValue = if (!active && nextT < 0.002f) 0f else nextT.coerceIn(0f, 1f)

        // Amplitud estéreo (L - R) suavizada
        val targetSpread =
          if (active) (abs(rmsLRef.value - rmsRRef.value) * 2.1f).coerceIn(0f, 0.35f) else 0f
        val sCoeff = 1f - exp(-dt / if (active) releaseTau else pauseTau)
        val nextSpread = stereoSpread.floatValue + (targetSpread - stereoSpread.floatValue) * sCoeff
        stereoSpread.floatValue = if (!active && nextSpread < 0.002f) 0f else nextSpread

        if (
          !active &&
            energy.floatValue == 0f &&
            presence.floatValue == 0f &&
            bass.floatValue == 0f &&
            mid.floatValue == 0f &&
            treble.floatValue == 0f
        ) {
          settled = true
        }
      }
      if (settled) break
    }
  }

  return remember {
    AudioReactiveSignal(
      energyState = energy,
      presenceState = presence,
      stereoSpreadState = stereoSpread,
      phaseSecState = phaseSec,
      bassEnergyState = bass,
      midEnergyState = mid,
      trebleEnergyState = treble,
    )
  }
}

/**
 * Visualizador de onda monocromático Obsidian Monolith en Canvas (altura recomendada 36.dp).
 * Traza 3 ondas armónicas fluidas en blanco/titanio (opacidades 0.65f, 0.28f y 0.12f;
 * grosores 1.5.dp, 1.2.dp y 1.0.dp) con atenuación suave en ambos extremos.
 * Al pausar se aplana suavemente (< 300ms) en una línea horizontal casi imperceptible (alpha 0.14f).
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

  Canvas(modifier = modifier.fillMaxWidth().height(height)) {
    val w = size.width
    val h = size.height
    val midY = h * 0.5f
    val maxAmp = h * 0.40f

    // Lectura en fase de dibujo: cero recomposiciones a 60/120 fps
    val t = signal.phaseSecState.value
    val smoothedEnergy = signal.energyState.value
    val presence = signal.presenceState.value
    val spread = signal.stereoSpreadState.value

    // Línea horizontal serena casi imperceptible en pausa (alpha 0.14f)
    val restLineAlpha = 0.14f * (1f - presence * 0.65f)
    if (restLineAlpha > 0.005f) {
      drawLine(
        brush =
          Brush.horizontalGradient(
            colorStops =
              arrayOf(
                0.0f to Color.Transparent,
                0.16f to TitaniumAccent.copy(alpha = restLineAlpha),
                0.50f to IvoryAccent.copy(alpha = restLineAlpha),
                0.84f to TitaniumAccent.copy(alpha = restLineAlpha),
                1.0f to Color.Transparent,
              )
          ),
        start = Offset(0f, midY),
        end = Offset(w, midY),
        strokeWidth = 1.0.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }

    if (presence > 0.004f) {
      val dynamicAmp = maxAmp * (0.18f + 0.88f * smoothedEnergy) * presence

      // 1. Onda terciaria de fondo: rosa cuarzo suave, opacidad 0.18f, grosor 1.0.dp
      drawHarmonicWave(
        width = w,
        midY = midY,
        amplitude = dynamicAmp * 0.78f * subBassFactor * eqLowBoost,
        frequency = 2.05f,
        phase = t * (beatHz * 2.1f) + 1.9f,
        secondaryFreq = 4.1f,
        secondaryPhase = -t * 2.3f,
        brush =
          Brush.horizontalGradient(
            colorStops =
              arrayOf(
                0.0f to Color.Transparent,
                0.20f to RoseQuartz.copy(alpha = 0.24f * presence),
                0.50f to RoseQuartz.copy(alpha = 0.28f * presence),
                0.80f to RoseQuartz.copy(alpha = 0.24f * presence),
                1.0f to Color.Transparent,
              )
          ),
        strokeWidth = 1.0.dp.toPx(),
      )

      // 2. Onda armónica intermedia: titanio, opacidad 0.28f, grosor 1.2.dp
      drawHarmonicWave(
        width = w,
        midY = midY,
        amplitude = dynamicAmp * (0.88f + spread) * eqMidBoost,
        frequency = 3.1f,
        phase = -t * (beatHz * 2.8f) + 0.7f,
        secondaryFreq = 5.9f,
        secondaryPhase = t * 3.0f,
        brush =
          Brush.horizontalGradient(
            colorStops =
              arrayOf(
                0.0f to Color.Transparent,
                0.18f to TitaniumAccent.copy(alpha = 0.28f * presence),
                0.50f to TitaniumAccent.copy(alpha = 0.28f * presence),
                0.82f to TitaniumAccent.copy(alpha = 0.28f * presence),
                1.0f to Color.Transparent,
              )
          ),
        strokeWidth = 1.2.dp.toPx(),
      )

      // 3. Onda principal: blanco marfil, opacidad 0.65f, grosor 1.5.dp
      drawHarmonicWave(
        width = w,
        midY = midY,
        amplitude = dynamicAmp,
        frequency = 2.55f,
        phase = t * (beatHz * 3.2f),
        secondaryFreq = 5.2f,
        secondaryPhase = -t * 3.7f + 1.2f,
        brush =
          Brush.horizontalGradient(
            colorStops =
              arrayOf(
                0.0f to Color.Transparent,
                0.15f to IvoryAccent.copy(alpha = 0.35f * presence),
                0.50f to IvoryAccent.copy(alpha = 0.65f * presence),
                0.85f to IvoryAccent.copy(alpha = 0.35f * presence),
                1.0f to Color.Transparent,
              )
          ),
        strokeWidth = 1.5.dp.toPx(),
      )
    }
  }
}

private fun DrawScope.drawHarmonicWave(
  width: Float,
  midY: Float,
  amplitude: Float,
  frequency: Float,
  phase: Float,
  secondaryFreq: Float,
  secondaryPhase: Float,
  brush: Brush,
  strokeWidth: Float,
) {
  val sampleCount = 48
  val stepX = width / sampleCount
  val twoPi = (2.0 * PI).toFloat()

  val points =
    Array(sampleCount + 1) { i ->
      val u = i / sampleCount.toFloat()
      // Ventana de Hann: atenuación natural a 0 en ambos bordes izquierdo y derecho
      val hann = 0.5f * (1f - cos(twoPi * u))
      val carrier =
        0.72f * sin(u * frequency * twoPi + phase) +
          0.28f * sin(u * secondaryFreq * twoPi + secondaryPhase)
      val y = midY + carrier * amplitude * hann
      Offset(i * stepX, y)
    }

  val path =
    Path().apply {
      moveTo(points[0].x, points[0].y)
      for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val cx = (p0.x + p1.x) * 0.5f
        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
      }
    }

  drawPath(
    path = path,
    brush = brush,
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
  )
}

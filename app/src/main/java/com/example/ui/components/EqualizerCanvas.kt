package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.DspPresets
import com.example.ui.theme.DarkObsidianCanvas
import com.example.ui.theme.DarkObsidianSurface
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueGlow
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithGuideLine
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ecualizador gráfico de 10 bandas Dark Obsidian (#0B0B0E / #050506) con sliders verticales
 * precisos por banda (resolución 0.5 dB, doble toque a 0 dB, háptica calibrada) y curva Bézier.
 */
@Composable
fun EqualizerCanvas(
  bandLevelsMb: List<Int>,
  onUpdateBand: (Int, Int) -> Unit,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val bands = if (bandLevelsMb.size == 10) bandLevelsMb else List(10) { 0 }
  var draggingIndex by remember { mutableIntStateOf(-1) }
  val haptic = LocalHapticFeedback.current
  val freqLabels = DspPresets.bandLabelsWithUnit

  fun snapMillibels(rawMb: Float): Int {
    val snapped = ((rawMb / 50f).roundToInt() * 50).coerceIn(-1200, 1200)
    return if (abs(snapped) < 50) 0 else snapped
  }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(Color(0xFF0B0B0E))
        .border(0.5.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(18.dp))
        .padding(horizontal = 14.dp, vertical = 18.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "ECUALIZADOR 10 BANDAS",
        style = SectionOverlineStyle,
      )
      Text(
        text =
          when {
            !enabled -> "Bypass activo"
            draggingIndex in 0..9 -> {
              val db = bands[draggingIndex] / 100f
              val formatted = String.format(Locale.US, "%+.1f dB", db)
              "${freqLabels[draggingIndex]} · $formatted"
            }
            else -> "±12 dB · Doble toque = 0"
          },
        style = MaterialTheme.typography.bodySmall,
        color =
          when {
            !enabled -> InkTertiary
            draggingIndex >= 0 -> GeminiBlueLight
            else -> InkSecondary
          },
        fontWeight = if (draggingIndex >= 0) FontWeight.SemiBold else FontWeight.Normal,
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Lecturas numéricas precisas por banda en dB
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .padding(start = 28.dp, end = 2.dp)
          .alpha(if (enabled) 1f else 0.45f)
    ) {
      bands.forEachIndexed { idx, mb ->
        val db = mb / 100f
        val text =
          when {
            mb == 0 -> "0.0"
            mb > 0 -> String.format(Locale.US, "+%.1f", db)
            else -> String.format(Locale.US, "%.1f", db)
          }
        Text(
          text = text,
          fontSize = 8.5.sp,
          fontWeight = if (draggingIndex == idx) FontWeight.SemiBold else FontWeight.Medium,
          color =
            when {
              draggingIndex == idx -> InkPrimary
              mb != 0 -> TitaniumAccent
              else -> InkTertiary
            },
          textAlign = TextAlign.Center,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.weight(1f).testTag("eq_band_value_$idx"),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Lienzo empotrado Dark Obsidian (#050506) con escala dB + curva Bézier + 10 faders verticales
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(210.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(DarkObsidianCanvas)
          .border(0.75.dp, MonolithHairline, RoundedCornerShape(12.dp))
          .padding(horizontal = 6.dp, vertical = 4.dp)
          .alpha(if (enabled) 1f else 0.42f),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.width(22.dp).fillMaxHeight().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
      ) {
        Text("+12", fontSize = 9.sp, color = InkTertiary)
        Text("0", fontSize = 9.sp, color = InkSecondary, fontWeight = FontWeight.Medium)
        Text("-12", fontSize = 9.sp, color = InkTertiary)
      }

      Spacer(modifier = Modifier.width(4.dp))

      Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val padV = 14.dp.toPx()
          val trackH = (size.height - padV * 2).coerceAtLeast(10f)
          val topY = padV
          val midY = padV + trackH * 0.5f
          val botY = padV + trackH

          listOf(topY, padV + trackH * 0.25f, midY, padV + trackH * 0.75f, botY).forEachIndexed {
            idx,
            y ->
            drawLine(
              color = if (idx == 2) Color.White.copy(alpha = 0.16f) else MonolithGuideLine,
              start = Offset(0f, y),
              end = Offset(size.width, y),
              strokeWidth = if (idx == 2) 0.8.dp.toPx() else 0.5.dp.toPx(),
            )
          }

          val slotW = size.width / 10f
          val points =
            bands.mapIndexed { i, mb ->
              val frac = ((mb + 1200f) / 2400f).coerceIn(0f, 1f)
              val x = slotW * i + slotW * 0.5f
              val y = padV + (1f - frac) * trackH
              Offset(x, y)
            }

          if (points.size == 10) {
            val curvePath =
              Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                  val p0 = points[i]
                  val p1 = points[i + 1]
                  val midX = (p0.x + p1.x) * 0.5f
                  cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
              }

            val fillPath =
              Path().apply {
                addPath(curvePath)
                lineTo(points.last().x, botY)
                lineTo(points.first().x, botY)
                close()
              }

            drawPath(
              path = fillPath,
              brush =
                Brush.verticalGradient(
                  colors = listOf(GeminiBlue.copy(alpha = 0.22f), Color.Transparent),
                  startY = topY,
                  endY = botY,
                ),
            )

            drawPath(
              path = curvePath,
              color = GeminiBlueLight.copy(alpha = 0.90f),
              style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
            )
          }
        }

        Row(modifier = Modifier.fillMaxSize()) {
          bands.forEachIndexed { index, millibels ->
            val isDragging = draggingIndex == index
            val frac = ((millibels + 1200f) / 2400f).coerceIn(0f, 1f)
            val freqLabel = freqLabels[index]
            val gainDbText = String.format(Locale.US, "%+.1f dB", millibels / 100f)

            Canvas(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .testTag("eq_band_$index")
                  .semantics {
                    contentDescription = "Banda $freqLabel"
                    stateDescription = gainDbText
                    progressBarRangeInfo = ProgressBarRangeInfo(millibels.toFloat(), -1200f..1200f)
                    if (enabled) {
                      setProgress { targetValue ->
                        val snapped = snapMillibels(targetValue)
                        onUpdateBand(index, snapped)
                        true
                      }
                    }
                  }
                  .pointerInput(index, enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                      onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateBand(index, 0)
                      },
                      onTap = { offset ->
                        val padV = 14.dp.toPx()
                        val trackH = (size.height - padV * 2).coerceAtLeast(10f)
                        val nextFrac = (1f - ((offset.y - padV) / trackH)).coerceIn(0f, 1f)
                        val snapped = snapMillibels((nextFrac * 2400f) - 1200f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateBand(index, snapped)
                      },
                    )
                  }
                  .pointerInput(index, enabled) {
                    if (!enabled) return@pointerInput
                    var lastSnapped = Int.MIN_VALUE
                    detectVerticalDragGestures(
                      onDragStart = {
                        draggingIndex = index
                        lastSnapped = bands[index]
                      },
                      onDragEnd = { draggingIndex = -1 },
                      onDragCancel = { draggingIndex = -1 },
                    ) { change, _ ->
                      change.consume()
                      val padV = 14.dp.toPx()
                      val trackH = (size.height - padV * 2).coerceAtLeast(10f)
                      val nextFrac = (1f - ((change.position.y - padV) / trackH)).coerceIn(0f, 1f)
                      val snapped = snapMillibels((nextFrac * 2400f) - 1200f)
                      if (snapped != lastSnapped) {
                        lastSnapped = snapped
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                      onUpdateBand(index, snapped)
                    }
                  }
            ) {
              val cx = size.width * 0.5f
              val padV = 14.dp.toPx()
              val trackH = (size.height - padV * 2).coerceAtLeast(10f)
              val trackW = 3.dp.toPx()
              val midY = padV + trackH * 0.5f
              val thumbY = padV + (1f - frac) * trackH

              // Carril vertical inactivo
              drawRoundRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(cx - trackW * 0.5f, padV),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackW, trackW),
              )

              // Segmento activo desde la línea central de 0 dB hasta el fader
              val activeTop = minOf(midY, thumbY)
              val activeHeight = abs(thumbY - midY)
              if (activeHeight > 1f) {
                drawRoundRect(
                  color =
                    when {
                      isDragging -> GeminiBlueLight
                      millibels > 0 -> GeminiBlue.copy(alpha = 0.88f)
                      else -> TitaniumAccent.copy(alpha = 0.72f)
                    },
                  topLeft = Offset(cx - trackW * 0.5f, activeTop),
                  size = Size(trackW, activeHeight),
                  cornerRadius = CornerRadius(trackW, trackW),
                )
              }

              if (isDragging) {
                drawCircle(
                  color = GeminiBlueGlow,
                  radius = 11.dp.toPx(),
                  center = Offset(cx, thumbY),
                )
              }

              // Perilla táctil de precisión
              drawCircle(
                color = if (isDragging) Color.White else GeminiBlueLight,
                radius = if (isDragging) 6.dp.toPx() else 4.75.dp.toPx(),
                center = Offset(cx, thumbY),
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Etiquetas exactas de frecuencia de las 10 bandas (31Hz .. 16kHz)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .padding(start = 28.dp, end = 2.dp)
          .alpha(if (enabled) 1f else 0.55f)
    ) {
      freqLabels.forEachIndexed { idx, label ->
        Text(
          text = label,
          fontSize = 8.5.sp,
          fontWeight = if (draggingIndex == idx) FontWeight.SemiBold else FontWeight.Normal,
          color = if (draggingIndex == idx) InkPrimary else InkSecondary,
          textAlign = TextAlign.Center,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.weight(1f).testTag("eq_band_label_$idx"),
        )
      }
    }
  }
}

/**
 * Slider horizontal Obsidian Monolith en titanio metálico con perilla circular marfil
 * y semántica completa de accesibilidad/pruebas.
 */
@Composable
fun ObsidianSlider(
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: () -> Unit = {},
  accentColor: Color = TitaniumAccent,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  var isDragging by remember { mutableStateOf(false) }
  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
  val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

  Canvas(
    modifier =
      modifier
        .fillMaxWidth()
        .height(30.dp)
        .semantics {
          progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(valueRange), valueRange)
          if (enabled) {
            setProgress { target ->
              onValueChange(target.coerceIn(valueRange))
              onValueChangeFinished()
              true
            }
          }
        }
        .pointerInput(enabled, valueRange) {
          if (!enabled) return@pointerInput
          detectTapGestures { offset ->
            val padH = 10.dp.toPx()
            val usableW = (size.width - padH * 2).coerceAtLeast(1f)
            val nextFrac = ((offset.x - padH) / usableW).coerceIn(0f, 1f)
            onValueChange(valueRange.start + nextFrac * span)
            onValueChangeFinished()
          }
        }
        .pointerInput(enabled, valueRange) {
          if (!enabled) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { isDragging = true },
            onDragEnd = {
              isDragging = false
              onValueChangeFinished()
            },
            onDragCancel = {
              isDragging = false
              onValueChangeFinished()
            },
          ) { change, _ ->
            change.consume()
            val padH = 10.dp.toPx()
            val usableW = (size.width - padH * 2).coerceAtLeast(1f)
            val nextFrac = ((change.position.x - padH) / usableW).coerceIn(0f, 1f)
            onValueChange(valueRange.start + nextFrac * span)
          }
        }
  ) {
    val padH = 10.dp.toPx()
    val usableW = (size.width - padH * 2).coerceAtLeast(1f)
    val trackH = 3.5.dp.toPx()
    val cy = size.height * 0.5f
    val thumbX = padH + fraction * usableW

    drawRoundRect(
      color = Color.White.copy(alpha = if (enabled) 0.12f else 0.05f),
      topLeft = Offset(padH, cy - trackH * 0.5f),
      size = Size(usableW, trackH),
      cornerRadius = CornerRadius(trackH, trackH),
    )

    val activeW = (thumbX - padH).coerceAtLeast(0f)
    if (activeW > 0f) {
      drawRoundRect(
        color = if (enabled) accentColor else accentColor.copy(alpha = 0.35f),
        topLeft = Offset(padH, cy - trackH * 0.5f),
        size = Size(activeW, trackH),
        cornerRadius = CornerRadius(trackH, trackH),
      )
    }

    if (enabled) {
      if (isDragging) {
        drawCircle(
          color = Color.White.copy(alpha = 0.18f),
          radius = 12.dp.toPx(),
          center = Offset(thumbX, cy),
        )
      }
      drawCircle(
        color = IvoryAccent,
        radius = if (isDragging) 6.5.dp.toPx() else 5.5.dp.toPx(),
        center = Offset(thumbX, cy),
      )
    }
  }
}

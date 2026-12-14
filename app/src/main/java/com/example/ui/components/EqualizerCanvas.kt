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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithGuideLine
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import kotlin.math.roundToInt

/**
 * Ecualizador gráfico de 10 bandas Obsidian Monolith con curva Bézier en blanco marfil
 * y relleno translúcido de titanio metálico sobre grafito profundo (#0D0E12).
 */
@Composable
fun EqualizerCanvas(
  bandLevelsMb: List<Int>,
  onUpdateBand: (Int, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val bands = if (bandLevelsMb.size == 10) bandLevelsMb else List(10) { 0 }
  var draggingIndex by remember { mutableIntStateOf(-1) }
  val compactFreqLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(MonolithSurface)
        .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp))
        .padding(horizontal = 14.dp, vertical = 16.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "ECUALIZADOR",
        style = SectionOverlineStyle,
      )
      Text(
        text =
          if (draggingIndex in 0..9) {
            val db = (bands[draggingIndex] / 100f)
            val sign = if (db > 0f) "+" else ""
            "$sign${String.format("%.1f", db)} dB"
          } else {
            "Graves · Medios · Agudos"
          },
        style = MaterialTheme.typography.bodySmall,
        color = if (draggingIndex >= 0) InkPrimary else InkTertiary,
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(
      modifier = Modifier.fillMaxWidth().height(190.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.width(24.dp).fillMaxHeight().padding(vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
      ) {
        Text("+12", fontSize = 10.sp, color = InkTertiary)
        Text("0", fontSize = 10.sp, color = InkSecondary)
        Text("-12", fontSize = 10.sp, color = InkTertiary)
      }

      Spacer(modifier = Modifier.width(6.dp))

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
              color = if (idx == 2) Color.White.copy(alpha = 0.14f) else MonolithGuideLine,
              start = Offset(0f, y),
              end = Offset(size.width, y),
              strokeWidth = 0.5.dp.toPx(),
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
                  colors = listOf(TitaniumAccent.copy(alpha = 0.16f), Color.Transparent),
                  startY = topY,
                  endY = botY,
                ),
            )

            drawPath(
              path = curvePath,
              color = IvoryAccent.copy(alpha = 0.92f),
              style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
            )
          }
        }

        Row(modifier = Modifier.fillMaxSize()) {
          bands.forEachIndexed { index, millibels ->
            val isDragging = draggingIndex == index
            val frac = ((millibels + 1200f) / 2400f).coerceIn(0f, 1f)

            Canvas(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .testTag("eq_band_$index")
                  .pointerInput(index) {
                    detectTapGestures { offset ->
                      val padV = 14.dp.toPx()
                      val trackH = (size.height - padV * 2).coerceAtLeast(10f)
                      val nextFrac = (1f - ((offset.y - padV) / trackH)).coerceIn(0f, 1f)
                      onUpdateBand(index, ((nextFrac * 2400f) - 1200f).roundToInt())
                    }
                  }
                  .pointerInput(index) {
                    detectVerticalDragGestures(
                      onDragStart = { draggingIndex = index },
                      onDragEnd = { draggingIndex = -1 },
                      onDragCancel = { draggingIndex = -1 },
                    ) { change, _ ->
                      change.consume()
                      val padV = 14.dp.toPx()
                      val trackH = (size.height - padV * 2).coerceAtLeast(10f)
                      val nextFrac = (1f - ((change.position.y - padV) / trackH)).coerceIn(0f, 1f)
                      onUpdateBand(index, ((nextFrac * 2400f) - 1200f).roundToInt())
                    }
                  }
            ) {
              val cx = size.width * 0.5f
              val padV = 14.dp.toPx()
              val trackH = (size.height - padV * 2).coerceAtLeast(10f)
              val trackW = 2.5.dp.toPx()
              val thumbY = padV + (1f - frac) * trackH

              drawRoundRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(cx - trackW * 0.5f, padV),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackW, trackW),
              )

              if (isDragging) {
                drawCircle(
                  color = IvoryAccent.copy(alpha = 0.18f),
                  radius = 11.dp.toPx(),
                  center = Offset(cx, thumbY),
                )
              }

              drawCircle(
                color = if (isDragging) Color.White else IvoryAccent,
                radius = if (isDragging) 6.dp.toPx() else 4.5.dp.toPx(),
                center = Offset(cx, thumbY),
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(modifier = Modifier.fillMaxWidth().padding(start = 30.dp)) {
      compactFreqLabels.forEachIndexed { idx, label ->
        Text(
          text = label,
          fontSize = 10.sp,
          color = if (draggingIndex == idx) InkPrimary else InkTertiary,
          textAlign = TextAlign.Center,
          maxLines = 1,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

/**
 * Slider horizontal Obsidian Monolith en titanio metálico con perilla circular marfil.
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

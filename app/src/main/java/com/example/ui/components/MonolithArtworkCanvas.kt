package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithCanvas
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MonolithCoverStyle {
  ACOUSTIC,
  ARCHITECTURAL,
  ECLIPSE,
  HORIZON,
  DEFAULT_FALLBACK,
}

fun resolveMonolithCoverStyle(track: Track?): MonolithCoverStyle {
  if (track == null) return MonolithCoverStyle.DEFAULT_FALLBACK
  if (track.source == TrackSource.STREAM) return MonolithCoverStyle.DEFAULT_FALLBACK
  return when (track.id) {
    "demo_pulso_neon" -> MonolithCoverStyle.ACOUSTIC
    "demo_autopista_nocturna" -> MonolithCoverStyle.ARCHITECTURAL
    "demo_subgrave_estudio" -> MonolithCoverStyle.ECLIPSE
    "demo_brisa_binaural" -> MonolithCoverStyle.HORIZON
    "demo_sierra_dorada" -> MonolithCoverStyle.HORIZON
    "demo_clave_caribena" -> MonolithCoverStyle.ACOUSTIC
    else -> MonolithCoverStyle.DEFAULT_FALLBACK
  }
}

/**
 * Tono pizarra/grafito profundamente desaturado para la atmósfera superior del Reproductor
 * (se aplica a un máximo de 12% de opacidad fundiéndose a negro puro #000000).
 */
fun monolithAmbientSlateTone(style: MonolithCoverStyle): Color =
  when (style) {
    MonolithCoverStyle.ACOUSTIC -> Color(0xFF8C94A0)
    MonolithCoverStyle.ARCHITECTURAL -> Color(0xFF7E8794)
    MonolithCoverStyle.ECLIPSE -> Color(0xFF9098A8)
    MonolithCoverStyle.HORIZON -> Color(0xFF868F9E)
    MonolithCoverStyle.DEFAULT_FALLBACK -> Color(0xFF7A8291)
  }

/**
 * Generador arquitectónico de carátulas monocromáticas Obsidian Monolith en `drawWithCache`
 * (cero asignaciones de `Brush`, `Path`, `Stroke` o `Array` en fase de dibujo) con slot local
 * opcional para overlays Nano Banana reemplazables y sutil capa de iluminación volumétrica sobre `#000000`.
 */
@Composable
fun MonolithArtworkCanvas(
  style: MonolithCoverStyle,
  contentDescriptionText: String,
  @DrawableRes nanoBananaOverlayResId: Int? = null,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MonolithBlack)
        .semantics { contentDescription = contentDescriptionText }
  ) {
    if (nanoBananaOverlayResId != null) {
      Image(
        painter = painterResource(id = nanoBananaOverlayResId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.42f },
      )
    }

    Spacer(
      modifier =
        Modifier.fillMaxSize().drawWithCache {
          val w = size.width
          val h = size.height
          val minDim = size.minDimension
          if (w <= 0f || h <= 0f) {
            return@drawWithCache onDrawBehind {}
          }

          // Sutil iluminación volumétrica estilo Nano Banana (Monolith/Titanium + <= 2% RoseQuartz)
          val nanoRimBrush =
            Brush.radialGradient(
              colorStops =
                arrayOf(
                  0.0f to TitaniumAccent.copy(alpha = 0.055f),
                  0.45f to RoseQuartz.copy(alpha = 0.018f),
                  0.82f to Color.Transparent,
                  1.0f to Color.Transparent,
                ),
              center = Offset(w * 0.32f, h * 0.24f),
              radius = (minDim * 0.78f).coerceAtLeast(1f),
            )

          when (style) {
            MonolithCoverStyle.ACOUSTIC -> {
              val center = Offset(w * 0.5f, h * 0.5f)
              val strokePx = 0.75.dp.toPx().coerceAtMost(minDim * 0.018f).coerceAtLeast(0.75f)
              val ringStroke = Stroke(width = strokePx)
              val bgBrush =
                Brush.radialGradient(
                  colors = listOf(MonolithSurfaceActive, MonolithSurface, MonolithCanvas),
                  center = center,
                  radius = (minDim * 0.78f).coerceAtLeast(1f),
                )
              val ringCount = if (minDim < 120f) 4 else 7
              val maxRadius = minDim * 0.44f
              val minRadius = minDim * 0.09f
              val ringRadii =
                FloatArray(ringCount) { i ->
                  val t = if (ringCount > 1) i.toFloat() / (ringCount - 1) else 0f
                  minRadius + (maxRadius - minRadius) * t
                }
              val ringColors =
                Array(ringCount) { i ->
                  val t = if (ringCount > 1) i.toFloat() / (ringCount - 1) else 0f
                  val alpha = (0.52f - t * 0.38f).coerceIn(0.10f, 0.56f)
                  TitaniumAccent.copy(alpha = alpha)
                }
              val coreColor = IvoryAccent.copy(alpha = 0.78f)
              val coreRadius = (minDim * 0.022f).coerceAtLeast(1.4f)

              onDrawBehind {
                drawRect(brush = bgBrush)
                for (i in 0 until ringCount) {
                  drawCircle(
                    color = ringColors[i],
                    radius = ringRadii[i],
                    center = center,
                    style = ringStroke,
                  )
                }
                drawCircle(color = coreColor, radius = coreRadius, center = center)
                drawRect(brush = nanoRimBrush)
              }
            }

            MonolithCoverStyle.ARCHITECTURAL -> {
              val gridSteps = if (minDim < 120f) 4 else 6
              val gridStroke = 0.5.dp.toPx().coerceAtLeast(0.6f)
              val gridColor = Color.White.copy(alpha = 0.038f)
              val beamPath =
                Path().apply {
                  moveTo(w * 0.14f, 0f)
                  lineTo(w * 0.62f, 0f)
                  lineTo(w * 0.96f, h)
                  lineTo(w * 0.44f, h)
                  close()
                }
              val beamBrush =
                Brush.linearGradient(
                  colorStops =
                    arrayOf(
                      0.0f to IvoryAccent.copy(alpha = 0.15f),
                      0.48f to TitaniumAccent.copy(alpha = 0.06f),
                      1.0f to Color.Transparent,
                    ),
                  start = Offset(w * 0.25f, 0f),
                  end = Offset(w * 0.78f, h),
                )
              val edgeBrush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      IvoryAccent.copy(alpha = 0.42f),
                      TitaniumAccent.copy(alpha = 0.16f),
                      Color.Transparent,
                    ),
                  start = Offset(w * 0.14f, 0f),
                  end = Offset(w * 0.44f, h),
                )
              val edgeStart = Offset(w * 0.14f, 0f)
              val edgeEnd = Offset(w * 0.44f, h)
              val edgeStroke = 0.75.dp.toPx().coerceAtLeast(0.8f)

              onDrawBehind {
                drawRect(color = MonolithCanvas)
                for (i in 1 until gridSteps) {
                  val frac = i.toFloat() / gridSteps
                  val x = w * frac
                  val y = h * frac
                  drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = gridStroke)
                  drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = gridStroke)
                }
                drawPath(path = beamPath, brush = beamBrush)
                drawLine(brush = edgeBrush, start = edgeStart, end = edgeEnd, strokeWidth = edgeStroke)
                drawRect(brush = nanoRimBrush)
              }
            }

            MonolithCoverStyle.ECLIPSE -> {
              val sphereCenter = Offset(w * 0.55f, h * 0.54f)
              val sphereRadius = minDim * 0.34f
              val penumbraBrush =
                Brush.radialGradient(
                  colors =
                    listOf(
                      TitaniumAccent.copy(alpha = 0.16f),
                      MonolithSurfaceActive.copy(alpha = 0.45f),
                      Color.Transparent,
                    ),
                  center =
                    Offset(sphereCenter.x - sphereRadius * 0.12f, sphereCenter.y - sphereRadius * 0.42f),
                  radius = (sphereRadius * 1.38f).coerceAtLeast(1f),
                )
              val sphereBrush =
                Brush.linearGradient(
                  colors = listOf(MonolithSurfaceActive, MonolithSurface, MonolithCanvas),
                  start = Offset(sphereCenter.x, sphereCenter.y - sphereRadius),
                  end = Offset(sphereCenter.x, sphereCenter.y + sphereRadius),
                )
              val outlineColor = Color.White.copy(alpha = 0.06f)
              val outlineStroke = Stroke(width = 0.75.dp.toPx().coerceAtLeast(0.75f))
              val arcTopLeft = Offset(sphereCenter.x - sphereRadius, sphereCenter.y - sphereRadius)
              val arcSize = Size(sphereRadius * 2f, sphereRadius * 2f)
              val arcBrush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      IvoryAccent.copy(alpha = 0.55f),
                      TitaniumAccent.copy(alpha = 0.28f),
                      Color.Transparent,
                    ),
                  startX = arcTopLeft.x,
                  endX = arcTopLeft.x + arcSize.width,
                )
              val arcStroke = Stroke(width = 1.0.dp.toPx().coerceAtLeast(1f), cap = StrokeCap.Round)

              onDrawBehind {
                drawRect(color = MonolithCanvas)
                drawCircle(brush = penumbraBrush, radius = sphereRadius * 1.4f, center = sphereCenter)
                drawCircle(brush = sphereBrush, radius = sphereRadius, center = sphereCenter)
                drawCircle(
                  color = outlineColor,
                  radius = sphereRadius,
                  center = sphereCenter,
                  style = outlineStroke,
                )
                drawArc(
                  brush = arcBrush,
                  startAngle = 205f,
                  sweepAngle = 120f,
                  useCenter = false,
                  topLeft = arcTopLeft,
                  size = arcSize,
                  style = arcStroke,
                )
                drawRect(brush = nanoRimBrush)
              }
            }

            MonolithCoverStyle.HORIZON -> {
              val horizonY = h * 0.54f
              val topBrush =
                Brush.verticalGradient(
                  colors = listOf(MonolithCanvas, MonolithSurface, MonolithSurfaceActive),
                  startY = 0f,
                  endY = horizonY,
                )
              val bottomBrush =
                Brush.verticalGradient(
                  colors = listOf(MonolithSurface, MonolithCanvas, MonolithBlack),
                  startY = horizonY,
                  endY = h,
                )
              val glowTop = horizonY - h * 0.16f
              val glowBrush =
                Brush.verticalGradient(
                  colors = listOf(Color.Transparent, TitaniumAccent.copy(alpha = 0.09f)),
                  startY = glowTop,
                  endY = horizonY,
                )
              val horizonLineBrush =
                Brush.horizontalGradient(
                  colorStops =
                    arrayOf(
                      0.0f to Color.Transparent,
                      0.18f to TitaniumAccent.copy(alpha = 0.42f),
                      0.50f to IvoryAccent.copy(alpha = 0.72f),
                      0.82f to TitaniumAccent.copy(alpha = 0.42f),
                      1.0f to Color.Transparent,
                    )
                )
              val topSize = Size(w, horizonY)
              val bottomTopLeft = Offset(0f, horizonY)
              val bottomSize = Size(w, (h - horizonY).coerceAtLeast(0f))
              val glowTopLeft = Offset(0f, glowTop)
              val glowSize = Size(w, h * 0.16f)
              val lineStart = Offset(0f, horizonY)
              val lineEnd = Offset(w, horizonY)
              val lineStroke = 0.85.dp.toPx().coerceAtLeast(0.9f)

              onDrawBehind {
                drawRect(brush = topBrush, topLeft = Offset.Zero, size = topSize)
                drawRect(brush = bottomBrush, topLeft = bottomTopLeft, size = bottomSize)
                drawRect(brush = glowBrush, topLeft = glowTopLeft, size = glowSize)
                drawLine(
                  brush = horizonLineBrush,
                  start = lineStart,
                  end = lineEnd,
                  strokeWidth = lineStroke,
                )
                drawRect(brush = nanoRimBrush)
              }
            }

            MonolithCoverStyle.DEFAULT_FALLBACK -> {
              val center = Offset(w * 0.5f, h * 0.5f)
              val emblemColor = Color(0xFF7A8291)
              val strokePx = 1.2.dp.toPx().coerceAtMost(minDim * 0.032f).coerceAtLeast(1.0f)
              val bgBrush =
                Brush.radialGradient(
                  colors = listOf(MonolithSurfaceActive, MonolithSurface, MonolithCanvas),
                  center = center,
                  radius = (minDim * 0.75f).coerceAtLeast(1f),
                )
              val discRadius = minDim * 0.25f
              val discColor = emblemColor.copy(alpha = 0.42f)
              val discStroke = Stroke(width = strokePx * 0.85f)
              val waveStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
              val waveColor = emblemColor.copy(alpha = 0.90f)
              val waveHalfWidth = discRadius * 0.68f
              val waveMaxAmp = discRadius * 0.34f
              val steps = 28
              val twoPi = (2.0 * PI).toFloat()
              val wavePath =
                Path().apply {
                  for (i in 0..steps) {
                    val u = i.toFloat() / steps
                    val x = center.x - waveHalfWidth + u * (waveHalfWidth * 2f)
                    val hann = 0.5f * (1f - cos(twoPi * u))
                    val y = center.y + sin(u * 2.0f * twoPi) * waveMaxAmp * hann
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                  }
                }

              onDrawBehind {
                drawRect(brush = bgBrush)
                drawCircle(
                  color = discColor,
                  radius = discRadius,
                  center = center,
                  style = discStroke,
                )
                drawPath(path = wavePath, color = waveColor, style = waveStroke)
                drawRect(brush = nanoRimBrush)
              }
            }
          }
        }
    )
  }
}

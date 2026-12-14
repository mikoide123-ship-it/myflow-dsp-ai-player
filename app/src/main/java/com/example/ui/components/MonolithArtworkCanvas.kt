package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.model.Track
import com.example.model.TrackSource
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
 * Generador arquitectónico de carátulas monocromáticas Obsidian Monolith en Canvas.
 * Inspirado en Bang & Olufsen, Teenage Engineering y ECM Records. Cero colores neón.
 */
@Composable
fun MonolithArtworkCanvas(
  style: MonolithCoverStyle,
  contentDescriptionText: String,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      modifier.fillMaxSize().semantics { contentDescription = contentDescriptionText }
  ) {
    when (style) {
      MonolithCoverStyle.ACOUSTIC -> drawAcousticCover()
      MonolithCoverStyle.ARCHITECTURAL -> drawArchitecturalCover()
      MonolithCoverStyle.ECLIPSE -> drawEclipseCover()
      MonolithCoverStyle.HORIZON -> drawHorizonCover()
      MonolithCoverStyle.DEFAULT_FALLBACK -> drawDefaultFallbackCover()
    }
  }
}

/**
 * Pista 1 (Estilo Acústico):
 * Fondo carbón mate (#090A0D) con anillos concéntricos ultrafinos (0.75.dp) en plata titanio
 * con degradado de opacidad hacia el centro.
 */
private fun DrawScope.drawAcousticCover() {
  val w = size.width
  val h = size.height
  val minDim = size.minDimension
  val center = Offset(w * 0.5f, h * 0.5f)
  val strokePx = 0.75.dp.toPx().coerceAtMost(minDim * 0.018f).coerceAtLeast(0.75f)

  drawRect(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF13151C), Color(0xFF090A0D), Color(0xFF050506)),
        center = center,
        radius = minDim * 0.78f,
      )
  )

  val ringCount = if (minDim < 120f) 4 else 7
  val maxRadius = minDim * 0.44f
  val minRadius = minDim * 0.09f

  for (i in 0 until ringCount) {
    val t = if (ringCount > 1) i.toFloat() / (ringCount - 1) else 0f
    val r = minRadius + (maxRadius - minRadius) * t
    // Más nítido hacia el núcleo acústico y etéreo hacia el exterior
    val alpha = (0.52f - t * 0.38f).coerceIn(0.10f, 0.56f)
    drawCircle(
      color = Color(0xFFC4CCD6).copy(alpha = alpha),
      radius = r,
      center = center,
      style = Stroke(width = strokePx),
    )
  }

  // Punto focal central en blanco marfil
  drawCircle(
    color = Color(0xFFF5F5F7).copy(alpha = 0.78f),
    radius = (minDim * 0.022f).coerceAtLeast(1.4f),
    center = center,
  )
}

/**
 * Pista 2 (Estilo Arquitectónico):
 * Lienzo negro profundo (#060709) con haz de luz diagonal muy tenue (monolito iluminado)
 * y retícula geométrica casi imperceptible.
 */
private fun DrawScope.drawArchitecturalCover() {
  val w = size.width
  val h = size.height
  val minDim = size.minDimension

  drawRect(color = Color(0xFF060709))

  // Retícula geométrica sutil
  val gridSteps = if (minDim < 120f) 4 else 6
  val gridStroke = 0.5.dp.toPx().coerceAtLeast(0.6f)
  val gridColor = Color.White.copy(alpha = 0.038f)
  for (i in 1 until gridSteps) {
    val x = w * (i.toFloat() / gridSteps)
    val y = h * (i.toFloat() / gridSteps)
    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = gridStroke)
    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = gridStroke)
  }

  // Haz de luz diagonal muy tenue atravesando el monolito
  val beamPath =
    Path().apply {
      moveTo(w * 0.14f, 0f)
      lineTo(w * 0.62f, 0f)
      lineTo(w * 0.96f, h)
      lineTo(w * 0.44f, h)
      close()
    }
  drawPath(
    path = beamPath,
    brush =
      Brush.linearGradient(
        colorStops =
          arrayOf(
            0.0f to Color(0xFFF5F5F7).copy(alpha = 0.15f),
            0.48f to Color(0xFFC4CCD6).copy(alpha = 0.06f),
            1.0f to Color.Transparent,
          ),
        start = Offset(w * 0.25f, 0f),
        end = Offset(w * 0.78f, h),
      ),
  )

  // Arista diagonal fina del monolito iluminado
  drawLine(
    brush =
      Brush.linearGradient(
        colors =
          listOf(
            Color(0xFFF5F5F7).copy(alpha = 0.42f),
            Color(0xFFC4CCD6).copy(alpha = 0.16f),
            Color.Transparent,
          ),
        start = Offset(w * 0.14f, 0f),
        end = Offset(w * 0.44f, h),
      ),
    start = Offset(w * 0.14f, 0f),
    end = Offset(w * 0.44f, h),
    strokeWidth = 0.75.dp.toPx().coerceAtLeast(0.8f),
  )
}

/**
 * Pista 3 (Estilo Eclipse):
 * Esfera en grafito satinado (#161922) descentrada sobre fondo negro mate (#050506)
 * con fino borde de luz en la parte superior.
 */
private fun DrawScope.drawEclipseCover() {
  val w = size.width
  val h = size.height
  val minDim = size.minDimension

  drawRect(color = Color(0xFF050506))

  val sphereCenter = Offset(w * 0.55f, h * 0.54f)
  val sphereRadius = minDim * 0.34f

  // Penumbra superior suave detrás del eclipse
  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color(0xFFC4CCD6).copy(alpha = 0.16f),
            Color(0xFF14171E).copy(alpha = 0.08f),
            Color.Transparent,
          ),
        center = Offset(sphereCenter.x - sphereRadius * 0.12f, sphereCenter.y - sphereRadius * 0.42f),
        radius = sphereRadius * 1.38f,
      ),
    radius = sphereRadius * 1.4f,
    center = sphereCenter,
  )

  // Cuerpo de la esfera en grafito satinado
  drawCircle(
    brush =
      Brush.linearGradient(
        colors = listOf(Color(0xFF1D212C), Color(0xFF161922), Color(0xFF090A0E)),
        start = Offset(sphereCenter.x, sphereCenter.y - sphereRadius),
        end = Offset(sphereCenter.x, sphereCenter.y + sphereRadius),
      ),
    radius = sphereRadius,
    center = sphereCenter,
  )

  // Contorno base casi imperceptible
  drawCircle(
    color = Color.White.copy(alpha = 0.06f),
    radius = sphereRadius,
    center = sphereCenter,
    style = Stroke(width = 0.75.dp.toPx().coerceAtLeast(0.75f)),
  )

  // Fino borde de luz en el arco superior de la esfera
  val arcTopLeft = Offset(sphereCenter.x - sphereRadius, sphereCenter.y - sphereRadius)
  val arcSize = androidx.compose.ui.geometry.Size(sphereRadius * 2f, sphereRadius * 2f)
  drawArc(
    brush =
      Brush.horizontalGradient(
        colors =
          listOf(
            Color.Transparent,
            Color(0xFFF5F5F7).copy(alpha = 0.55f),
            Color(0xFFC4CCD6).copy(alpha = 0.28f),
            Color.Transparent,
          ),
        startX = arcTopLeft.x,
        endX = arcTopLeft.x + arcSize.width,
      ),
    startAngle = 205f,
    sweepAngle = 120f,
    useCenter = false,
    topLeft = arcTopLeft,
    size = arcSize,
    style = Stroke(width = 1.0.dp.toPx().coerceAtLeast(1f), cap = StrokeCap.Round),
  )
}

/**
 * Pista 4 (Estilo Horizonte):
 * Dos planos horizontales en contraste mate (#0D0F14 y #060708) divididos por una línea
 * fina de horizonte en titanio suave.
 */
private fun DrawScope.drawHorizonCover() {
  val w = size.width
  val h = size.height
  val horizonY = h * 0.54f

  // Plano superior mate (#0D0F14 -> #12151C)
  drawRect(
    brush =
      Brush.verticalGradient(
        colors = listOf(Color(0xFF0A0B0E), Color(0xFF0D0F14), Color(0xFF14171E)),
        startY = 0f,
        endY = horizonY,
      ),
    topLeft = Offset.Zero,
    size = androidx.compose.ui.geometry.Size(w, horizonY),
  )

  // Plano inferior mate (#060708)
  drawRect(
    brush =
      Brush.verticalGradient(
        colors = listOf(Color(0xFF08090C), Color(0xFF060708), Color(0xFF050506)),
        startY = horizonY,
        endY = h,
      ),
    topLeft = Offset(0f, horizonY),
    size = androidx.compose.ui.geometry.Size(w, h - horizonY),
  )

  // Resplandor atmosférico muy tenue sobre la línea de horizonte
  drawRect(
    brush =
      Brush.verticalGradient(
        colors = listOf(Color.Transparent, Color(0xFFC4CCD6).copy(alpha = 0.09f)),
        startY = horizonY - h * 0.16f,
        endY = horizonY,
      ),
    topLeft = Offset(0f, horizonY - h * 0.16f),
    size = androidx.compose.ui.geometry.Size(w, h * 0.16f),
  )

  // Línea fina de horizonte en titanio suave
  drawLine(
    brush =
      Brush.horizontalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.18f to Color(0xFFC4CCD6).copy(alpha = 0.42f),
            0.50f to Color(0xFFF5F5F7).copy(alpha = 0.72f),
            0.82f to Color(0xFFC4CCD6).copy(alpha = 0.42f),
            1.0f to Color.Transparent,
          )
      ),
    start = Offset(0f, horizonY),
    end = Offset(w, horizonY),
    strokeWidth = 0.85.dp.toPx().coerceAtLeast(0.9f),
  )
}

/**
 * Portada por defecto (Fallback para canciones locales sin carátula y emisoras):
 * Grafito oscuro (#101217) con emblema geométrico minimalista centrado (aro y onda fina 1.2.dp en #7A8291).
 */
private fun DrawScope.drawDefaultFallbackCover() {
  val w = size.width
  val h = size.height
  val minDim = size.minDimension
  val center = Offset(w * 0.5f, h * 0.5f)
  val emblemColor = Color(0xFF7A8291)
  val strokePx = 1.2.dp.toPx().coerceAtMost(minDim * 0.032f).coerceAtLeast(1.0f)

  drawRect(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF14171E), Color(0xFF101217), Color(0xFF0A0B0F)),
        center = center,
        radius = minDim * 0.75f,
      )
  )

  val discRadius = minDim * 0.25f
  drawCircle(
    color = emblemColor.copy(alpha = 0.42f),
    radius = discRadius,
    center = center,
    style = Stroke(width = strokePx * 0.85f),
  )

  // Trazo de onda acústica minimalista centrado dentro del emblema
  val waveHalfWidth = discRadius * 0.68f
  val waveMaxAmp = discRadius * 0.34f
  val steps = 28
  val path = Path()
  val twoPi = (2.0 * PI).toFloat()

  for (i in 0..steps) {
    val u = i.toFloat() / steps
    val x = center.x - waveHalfWidth + u * (waveHalfWidth * 2f)
    val hann = 0.5f * (1f - cos(twoPi * u))
    val y = center.y + sin(u * 2.0f * twoPi) * waveMaxAmp * hann
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }

  drawPath(
    path = path,
    color = emblemColor.copy(alpha = 0.90f),
    style = Stroke(width = strokePx, cap = StrokeCap.Round),
  )
}

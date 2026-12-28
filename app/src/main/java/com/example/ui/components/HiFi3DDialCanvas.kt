package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueBorderSubtle
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.ObsidianGlassSurface
import com.example.ui.theme.SapphireGlassBottom
import com.example.ui.theme.SapphireGlassTop
import com.example.ui.theme.TitaniumAccent
import com.example.ui.theme.TitaniumBezelDark
import com.example.ui.theme.TitaniumBezelLight
import com.example.ui.theme.TitaniumBezelMid
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val DIAL_BAKE_SIZE_PX = 560
private const val NEEDLE_COUNT = 144

/**
 * Hornea UNA sola vez el cuerpo físico 3D hiperrealista del dial Hi-Fi:
 * - Sombra de oclusión ambiental suave sobre `#000000`
 * - Aro mecanizado en titanio anodizado con micro-surcos concéntricos de torno
 * - Doble bisel metálico biselado con iluminación direccional de estudio
 * - Domo central de cristal zafiro oscuro con reflejo especular curvo superior izquierdo
 * - 72 micro-graduaciones internas de reloj de estudio
 */
internal fun bakeHiFiDialChassisBitmap(sizePx: Int = DIAL_BAKE_SIZE_PX): ImageBitmap? =
  runCatching {
      val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
      val canvas = AndroidCanvas(bitmap)
      val s = sizePx.toFloat()
      val cx = s * 0.5f
      val cy = s * 0.5f
      val outerR = s * 0.345f
      val bezelInnerR = s * 0.305f
      val glassR = s * 0.292f

      val paint = Paint(Paint.ANTI_ALIAS_FLAG)

      // 1. Sombra profunda de oclusión ambiental
      paint.style = Paint.Style.FILL
      paint.shader =
        RadialGradient(
          cx,
          cy + s * 0.018f,
          outerR * 1.18f,
          intArrayOf(
            Color(0xD9000000).toArgb(),
            Color(0x99000000).toArgb(),
            Color.Transparent.toArgb(),
          ),
          floatArrayOf(0.55f, 0.78f, 1.0f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy + s * 0.018f, outerR * 1.18f, paint)

      // 2. Anillo exterior de titanio anodizado con iluminación diagonal
      paint.shader =
        LinearGradient(
          cx - outerR,
          cy - outerR,
          cx + outerR,
          cy + outerR,
          intArrayOf(
            TitaniumBezelLight.toArgb(),
            TitaniumBezelMid.toArgb(),
            TitaniumBezelDark.toArgb(),
            Color(0xFF474E5B).toArgb(),
          ),
          floatArrayOf(0.0f, 0.30f, 0.68f, 1.0f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, outerR, paint)

      // 3. Micro-surcos concéntricos de aluminio/titanio torneado
      paint.shader = null
      paint.style = Paint.Style.STROKE
      var grooveR = bezelInnerR + 2f
      var grooveIndex = 0
      while (grooveR < outerR - 1.5f) {
        paint.strokeWidth = 0.75f
        paint.color =
          if (grooveIndex % 2 == 0) Color.White.copy(alpha = 0.065f).toArgb()
          else Color.Black.copy(alpha = 0.22f).toArgb()
        canvas.drawCircle(cx, cy, grooveR, paint)
        grooveR += 2.6f
        grooveIndex++
      }

      // 4. Filo especular exterior del bisel
      paint.strokeWidth = 1.6f
      paint.shader =
        LinearGradient(
          cx - outerR,
          cy - outerR,
          cx + outerR,
          cy + outerR,
          intArrayOf(
            Color.White.copy(alpha = 0.34f).toArgb(),
            Color.White.copy(alpha = 0.06f).toArgb(),
            Color.Black.copy(alpha = 0.45f).toArgb(),
            Color.White.copy(alpha = 0.20f).toArgb(),
          ),
          floatArrayOf(0.0f, 0.36f, 0.70f, 1.0f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, outerR - 0.8f, paint)

      // 5. Hueco biselado oscuro entre aro y cristal
      paint.shader = null
      paint.style = Paint.Style.FILL
      paint.color = Color(0xFF040507).toArgb()
      canvas.drawCircle(cx, cy, bezelInnerR, paint)

      // 6. Domo central de cristal zafiro oscuro cóncavo
      paint.shader =
        RadialGradient(
          cx - glassR * 0.26f,
          cy - glassR * 0.32f,
          glassR * 1.45f,
          intArrayOf(
            SapphireGlassTop.toArgb(),
            Color(0xFF090B10).toArgb(),
            SapphireGlassBottom.toArgb(),
          ),
          floatArrayOf(0.0f, 0.56f, 1.0f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, glassR, paint)

      // 7. Reflejo curvo especular superior izquierdo (lente de cristal zafiro)
      val domeRect =
        RectF(
          cx - glassR * 0.90f,
          cy - glassR * 0.90f,
          cx + glassR * 0.90f,
          cy + glassR * 0.90f,
        )
      paint.style = Paint.Style.STROKE
      paint.strokeCap = Paint.Cap.ROUND
      paint.strokeWidth = glassR * 0.16f
      paint.shader =
        LinearGradient(
          cx - glassR * 0.85f,
          cy - glassR * 0.95f,
          cx + glassR * 0.25f,
          cy - glassR * 0.05f,
          intArrayOf(
            Color.White.copy(alpha = 0.20f).toArgb(),
            Color.White.copy(alpha = 0.04f).toArgb(),
            Color.Transparent.toArgb(),
          ),
          floatArrayOf(0.0f, 0.45f, 1.0f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawArc(domeRect, 200f, 92f, false, paint)

      // Reflejo nítido más fino tipo cristal curvo
      paint.strokeWidth = 2.0f
      paint.shader =
        LinearGradient(
          cx - glassR * 0.8f,
          cy - glassR * 0.9f,
          cx + glassR * 0.1f,
          cy - glassR * 0.2f,
          intArrayOf(
            Color.White.copy(alpha = 0.34f).toArgb(),
            Color.Transparent.toArgb(),
          ),
          null,
          Shader.TileMode.CLAMP,
        )
      canvas.drawArc(
        RectF(
          cx - glassR * 0.97f,
          cy - glassR * 0.97f,
          cx + glassR * 0.97f,
          cy + glassR * 0.97f,
        ),
        204f,
        82f,
        false,
        paint,
      )

      // 8. 72 graduaciones internas de reloj de estudio
      paint.shader = null
      paint.strokeCap = Paint.Cap.ROUND
      val tickOuter = glassR * 0.95f
      for (t in 0 until 72) {
        val angle = (t.toFloat() / 72f) * (2f * PI.toFloat())
        val isMajor = t % 6 == 0
        val tickLen = if (isMajor) s * 0.017f else s * 0.008f
        paint.strokeWidth = if (isMajor) 1.5f else 0.9f
        paint.color =
          if (isMajor) Color.White.copy(alpha = 0.26f).toArgb()
          else Color.White.copy(alpha = 0.085f).toArgb()
        val ca = cos(angle)
        val sa = sin(angle)
        canvas.drawLine(
          cx + ca * tickOuter,
          cy + sa * tickOuter,
          cx + ca * (tickOuter - tickLen),
          cy + sa * (tickOuter - tickLen),
          paint,
        )
      }

      // 9. Borde fino metálico interno del cristal
      paint.style = Paint.Style.STROKE
      paint.strokeWidth = 1.2f
      paint.color = Color.White.copy(alpha = 0.14f).toArgb()
      canvas.drawCircle(cx, cy, glassR, paint)

      bitmap.asImageBitmap()
    }
    .getOrNull()

/**
 * Hornea UNA sola vez el halo difuso alrededor del dial (cero blur en vivo por frame).
 */
internal fun bakeHiFiDialHaloBitmap(
  stops: List<Color>,
  monochrome: Boolean,
  sizePx: Int = DIAL_BAKE_SIZE_PX,
): ImageBitmap? =
  runCatching {
      val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
      val canvas = AndroidCanvas(bitmap)
      val s = sizePx.toFloat()
      val cx = s * 0.5f
      val cy = s * 0.5f
      val outerR = s * 0.495f

      val colors =
        if (monochrome || stops.size < 2) {
          intArrayOf(
            Color.Transparent.toArgb(),
            TitaniumAccent.copy(alpha = 0.11f).toArgb(),
            TitaniumAccent.copy(alpha = 0.04f).toArgb(),
            Color.Transparent.toArgb(),
          )
        } else {
          intArrayOf(
            Color.Transparent.toArgb(),
            stops[1].copy(alpha = 0.18f).toArgb(),
            stops.getOrElse(2) { stops.last() }.copy(alpha = 0.09f).toArgb(),
            Color.Transparent.toArgb(),
          )
        }

      val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader =
            RadialGradient(
              cx,
              cy,
              outerR,
              colors,
              floatArrayOf(0.56f, 0.72f, 0.86f, 1.0f),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawCircle(cx, cy, outerR, paint)
      bitmap.asImageBitmap()
    }
    .getOrNull()

/**
 * Escenario central hiperrealista 3D del dial Hi-Fi para `NowPlayingScreen`:
 * - Chasis 3D de titanio cepillado y cristal zafiro pre-renderizado una sola vez.
 * - Halo adaptativo pre-renderizado respirando en GPU (`graphicsLayer`).
 * - 144 micro-agujas Hi-Fi Zero-GC (arrays y tablas trigonométricas pre-asignadas) con inercia
 *   realista, tintadas con la paleta de la portada en reproducción dinámica y en reposo Titanium
 *   en pausa o modo estático.
 * - Arco de progreso en Azul Gemini abrazando el bisel del dial.
 * - HUD central de alta precisión con badge clickable `player_ultrahd_badge`.
 */
@Composable
fun HiFi3DDialStage(
  trackTitle: String,
  artistAlbumLabel: String,
  techBadgeLabel: String,
  dspStatusLine: String,
  progress: Float,
  isPlaying: Boolean,
  staticVisualMode: Boolean,
  adaptivePalette: AdaptiveTrackPalette,
  reactiveSignal: AudioReactiveSignal,
  onOpenQualitySheet: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val chassisBitmap = remember { bakeHiFiDialChassisBitmap() }
  val monoHaloBitmap = remember { bakeHiFiDialHaloBitmap(emptyList(), monochrome = true) }
  val colorHaloBitmap =
    remember(adaptivePalette.cacheKey) {
      bakeHiFiDialHaloBitmap(adaptivePalette.stops, monochrome = false)
    }

  // Tablas trigonométricas y buffers Zero-GC para las 144 micro-agujas Hi-Fi
  val cosTable =
    remember {
      FloatArray(NEEDLE_COUNT) { i ->
        cos((i.toFloat() / NEEDLE_COUNT) * (2f * PI.toFloat()) - (PI.toFloat() * 0.5f))
      }
    }
  val sinTable =
    remember {
      FloatArray(NEEDLE_COUNT) { i ->
        sin((i.toFloat() / NEEDLE_COUNT) * (2f * PI.toFloat()) - (PI.toFloat() * 0.5f))
      }
    }
  val needleLevels = remember { FloatArray(NEEDLE_COUNT) { i -> if (i % 6 == 0) 0.24f else 0.12f } }
  val needlePeaks = remember { FloatArray(NEEDLE_COUNT) { i -> if (i % 6 == 0) 0.24f else 0.12f } }

  val progressBrush =
    remember {
      Brush.sweepGradient(
        colorStops =
          arrayOf(
            0.0f to GeminiBlue,
            0.5f to GeminiBlueLight,
            1.0f to GeminiBlue,
          )
      )
    }
  val needleColorStops =
    remember(adaptivePalette.cacheKey) {
      Array(NEEDLE_COUNT) { i ->
        val stops = adaptivePalette.stops
        if (stops.isEmpty()) TitaniumAccent else stops[(i * stops.size) / NEEDLE_COUNT]
      }
    }
  val bezelProgressBgColor = remember { Color.White.copy(alpha = 0.08f) }
  val majorInactiveColor = remember { TitaniumAccent.copy(alpha = 0.36f) }
  val minorInactiveColor = remember { TitaniumAccent.copy(alpha = 0.16f) }
  val peakDotColor = remember { IvoryAccent }

  val dynamicActive = !staticVisualMode && isPlaying

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .aspectRatio(1f, matchHeightConstraintsFirst = true)
        .testTag("hifi_3d_dial_stage"),
    contentAlignment = Alignment.Center,
  ) {
    // 1. Halo radial suave pre-renderizado (cero blur por frame, respira en GPU)
    if (monoHaloBitmap != null) {
      Image(
        bitmap = monoHaloBitmap,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            val p = reactiveSignal.presenceState.value
            alpha = (0.85f * (1f - p)).coerceIn(0f, 0.85f)
          },
      )
    }
    if (colorHaloBitmap != null) {
      Image(
        bitmap = colorHaloBitmap,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            val p = reactiveSignal.presenceState.value
            val e = reactiveSignal.energyState.value
            val beat = reactiveSignal.beatPulseState.value
            val s = 1.0f + (0.048f * e + 0.032f * beat) * p
            scaleX = s
            scaleY = s
            alpha = (p * (0.68f + 0.20f * e + 0.12f * beat)).coerceIn(0f, 1f)
          },
      )
    }

    // 2. 144 micro-agujas Hi-Fi Zero-GC + micro-puntos peak-hold flotantes
    Canvas(modifier = Modifier.fillMaxSize()) {
      val dim = size.minDimension
      if (dim <= 0f) return@Canvas
      val cx = size.width * 0.5f
      val cy = size.height * 0.5f
      val innerR = dim * 0.362f
      val maxNeedleLen = dim * 0.105f
      val peakGap = dim * 0.012f

      val t = reactiveSignal.phaseSecState.value
      val p = if (staticVisualMode || !isPlaying) 0f else reactiveSignal.presenceState.value
      val e = if (staticVisualMode || !isPlaying) 0f else reactiveSignal.energyState.value
      val beat = if (staticVisualMode || !isPlaying) 0f else reactiveSignal.beatPulseState.value

      val majorStroke = (dim * 0.0042f).coerceAtLeast(1.1f)
      val minorStroke = (dim * 0.0024f).coerceAtLeast(0.75f)
      val majorDotR = (dim * 0.0048f).coerceAtLeast(1.4f)
      val minorDotR = (dim * 0.0032f).coerceAtLeast(0.95f)

      for (i in 0 until NEEDLE_COUNT) {
        val isMajor = (i % 6 == 0)
        val restNorm = if (isMajor) 0.22f else 0.11f

        val targetNorm =
          if (p > 0.01f) {
            val h1 = abs(sin(i * 0.21f + t * 4.2f))
            val h2 = abs(cos(i * 0.13f - t * 2.7f))
            val shimmer = abs(sin(i * 0.77f + t * 7.1f)) * 0.10f
            val base = if (isMajor) 0.26f else 0.16f
            val beatLift = beat * (if (isMajor) 0.24f else 0.14f) * (0.45f + 0.55f * h1)
            val live = base + h1 * 0.38f + h2 * 0.22f + shimmer + e * (if (isMajor) 0.36f else 0.26f) * h1 + beatLift
            restNorm + (live.coerceIn(0f, 1f) - restNorm) * p
          } else {
            restNorm
          }

        val current = needleLevels[i]
        val next =
          if (p <= 0.01f) {
            restNorm
          } else if (targetNorm > current) {
            current + (targetNorm - current) * 0.46f
          } else {
            current + (targetNorm - current) * 0.12f
          }
        needleLevels[i] = next

        val peak = needlePeaks[i]
        needlePeaks[i] =
          if (p <= 0.01f) {
            restNorm
          } else if (next >= peak) {
            next
          } else {
            maxOf(next, peak - 0.012f)
          }

        val ca = cosTable[i]
        val sa = sinTable[i]
        val lenPx = next * maxNeedleLen
        val x1 = cx + ca * innerR
        val y1 = cy + sa * innerR
        val x2 = cx + ca * (innerR + lenPx)
        val y2 = cy + sa * (innerR + lenPx)

        val strokeColor =
          if (p > 0.04f) {
            val baseAlpha = if (isMajor) 0.44f + p * 0.48f else 0.22f + p * 0.36f
            needleColorStops[i].copy(alpha = baseAlpha.coerceIn(0f, 0.94f))
          } else {
            if (isMajor) majorInactiveColor else minorInactiveColor
          }

        drawLine(
          color = strokeColor,
          start = Offset(x1, y1),
          end = Offset(x2, y2),
          strokeWidth = if (isMajor) majorStroke else minorStroke,
          cap = StrokeCap.Round,
        )

        if (p > 0.08f && (isMajor || needlePeaks[i] > 0.62f)) {
          val peakR = innerR + needlePeaks[i] * maxNeedleLen + peakGap
          drawCircle(
            color = peakDotColor.copy(alpha = (p * (if (isMajor) 0.68f else 0.40f)).coerceIn(0f, 0.72f)),
            radius = if (isMajor) majorDotR else minorDotR,
            center = Offset(cx + ca * peakR, cy + sa * peakR),
          )
        }
      }
    }

    // 3. Chasis 3D hiperrealista pre-renderizado (titanio cepillado + cristal zafiro)
    if (chassisBitmap != null) {
      Image(
        bitmap = chassisBitmap,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      // Fallback seguro si no hay Bitmap offscreen (p. ej. entornos sin renderizador software)
      Box(
        modifier =
          Modifier.fillMaxSize(0.68f)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(ObsidianGlassSurface)
            .border(1.5.dp, TitaniumBezelLight, androidx.compose.foundation.shape.CircleShape)
      )
    }

    // 4. Arco de progreso en Azul Gemini abrazando el bisel del dial
    Canvas(modifier = Modifier.fillMaxSize()) {
      val dim = size.minDimension
      if (dim <= 0f) return@Canvas
      val arcRadius = dim * 0.298f
      val arcSize = arcRadius * 2f
      val topLeft = Offset((size.width - arcSize) * 0.5f, (size.height - arcSize) * 0.5f)
      val strokePx = (dim * 0.0085f).coerceAtLeast(2.2f)
      val clamped = progress.coerceIn(0f, 1f)

      drawArc(
        color = bezelProgressBgColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = Size(arcSize, arcSize),
        style = Stroke(width = strokePx),
      )

      if (clamped > 0.002f) {
        if (dynamicActive) {
          drawArc(
            brush = progressBrush,
            startAngle = -90f,
            sweepAngle = clamped * 360f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(arcSize, arcSize),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        } else {
          drawArc(
            color = GeminiBlueLight.copy(alpha = 0.52f),
            startAngle = -90f,
            sweepAngle = clamped * 360f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(arcSize, arcSize),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }
      }
    }

    // 5. HUD central minimalista dentro del domo de cristal zafiro
    Column(
      modifier = Modifier.fillMaxWidth(0.50f).padding(horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "31Hz · 125Hz · 1kHz · 4kHz · 16kHz",
        fontFamily = FontFamily.Monospace,
        fontSize = 7.5.sp,
        letterSpacing = 0.2.sp,
        color = InkSecondary.copy(alpha = 0.70f),
        maxLines = 1,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.Center,
      )

      Text(
        text = trackTitle,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 16.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.2.sp,
        color = InkPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )

      Text(
        text = artistAlbumLabel,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("player_artist_album"),
      )

      Row(
        modifier =
          Modifier.padding(top = 3.dp)
            .clip(RoundedCornerShape(50))
            .background(MonolithBlack.copy(alpha = 0.72f))
            .border(0.75.dp, GeminiBlueBorderSubtle, RoundedCornerShape(50))
            .clickable(onClick = onOpenQualitySheet)
            .padding(horizontal = 9.dp, vertical = 3.5.dp)
            .testTag("player_ultrahd_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Box(
          modifier = Modifier.size(4.5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(
            if (dynamicActive) GeminiBlueLight else TitaniumAccent
          )
        )
        Text(
          text = techBadgeLabel,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Medium,
          fontSize = 8.5.sp,
          color = IvoryAccent.copy(alpha = 0.92f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Text(
        text = dspStatusLine,
        fontFamily = FontFamily.Monospace,
        fontSize = 7.5.sp,
        color = InkSecondary.copy(alpha = 0.62f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

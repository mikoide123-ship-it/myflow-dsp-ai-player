package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.example.model.Track
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Paleta de 4 tonos refinados adaptados a la portada activa para iluminar la malla
 * de fondo "Ola" y las micro-agujas Hi-Fi del dial únicamente cuando hay reproducción activa.
 */
@Immutable
data class AdaptiveTrackPalette(
  val stops: List<Color>,
  val primary: Color = stops.firstOrNull() ?: Color(0xFFF59A6A),
  val secondary: Color = stops.getOrNull(1) ?: Color(0xFFE84A94),
  val accent: Color = stops.lastOrNull() ?: Color(0xFF4DBCD0),
) {
  val cacheKey: String
    get() = stops.joinToString("-") { Integer.toHexString(it.toArgb()) }
}

/** Paleta curada estilo Noir (Coral · Magenta · Violeta · Teal). */
val DefaultNoirAdaptivePalette =
  AdaptiveTrackPalette(
    stops =
      listOf(
        Color(0xFFF59A6A),
        Color(0xFFE84A94),
        Color(0xFF8B5CF6),
        Color(0xFF4DBCD0),
      )
  )

private val SunsetAdaptivePalette =
  AdaptiveTrackPalette(
    stops =
      listOf(
        Color(0xFFFBC02D),
        Color(0xFFF97316),
        Color(0xFFF43F5E),
        Color(0xFFC026D3),
      )
  )

private val OceanAdaptivePalette =
  AdaptiveTrackPalette(
    stops =
      listOf(
        Color(0xFF2DD4BF),
        Color(0xFF38BDF8),
        Color(0xFF6366F1),
        Color(0xFFA855F7),
      )
  )

private val StudioRoseAdaptivePalette =
  AdaptiveTrackPalette(
    stops =
      listOf(
        Color(0xFFECA8BA),
        Color(0xFF9C7CE8),
        Color(0xFF4F8EF7),
        Color(0xFF56C2D6),
      )
  )

private val CuratedAdaptivePalettes =
  listOf(
    DefaultNoirAdaptivePalette,
    OceanAdaptivePalette,
    SunsetAdaptivePalette,
    StudioRoseAdaptivePalette,
  )

/**
 * Resuelve de forma determinística una paleta adaptativa curada cuando la pista
 * no cuenta con carátula local decodificable (demos, streaming sin URI local o pruebas).
 */
fun resolveAdaptiveTrackPaletteFallback(track: Track?): AdaptiveTrackPalette {
  if (track == null) return DefaultNoirAdaptivePalette
  val styleIndex =
    when (resolveMonolithCoverStyle(track)) {
      MonolithCoverStyle.ACOUSTIC -> 0
      MonolithCoverStyle.ARCHITECTURAL -> 1
      MonolithCoverStyle.ECLIPSE -> 3
      MonolithCoverStyle.HORIZON -> 2
      MonolithCoverStyle.DEFAULT_FALLBACK -> {
        val hash = abs(track.id.hashCode())
        hash % CuratedAdaptivePalettes.size
      }
    }
  return CuratedAdaptivePalettes[styleIndex]
}

/**
 * Obtiene y recuerda la paleta adaptativa de [track].
 * - Empieza instantáneamente con una paleta curada elegante (cero parpadeo).
 * - Si [track.artworkUri] es local (`content://` o `file://`), extrae en `Dispatchers.Default`
 *   4 tonos dominantes de cuadrantes de la portada (sin llamadas de red), los refina en HSV
 *   para lucir sobrios sobre `#000000` y recicla el `Bitmap` inmediatamente.
 */
@Composable
fun rememberAdaptiveTrackPalette(track: Track?): State<AdaptiveTrackPalette> {
  val context = LocalContext.current
  val fallback = remember(track?.id) { resolveAdaptiveTrackPaletteFallback(track) }
  val paletteState = remember(track?.id) { mutableStateOf(fallback) }

  LaunchedEffect(track?.id, track?.artworkUri) {
    val uriString = track?.artworkUri?.takeIf { it.isNotBlank() }
    val isLocalUri =
      uriString != null &&
        (uriString.startsWith("content://") || uriString.startsWith("file://"))
    if (!isLocalUri) {
      paletteState.value = fallback
      return@LaunchedEffect
    }
    val extracted = extractAdaptivePaletteFromLocalUri(context, uriString)
    paletteState.value = extracted ?: fallback
  }

  return paletteState
}

private suspend fun extractAdaptivePaletteFromLocalUri(
  context: Context,
  uriString: String,
): AdaptiveTrackPalette? =
  withContext(Dispatchers.Default) {
    var bitmap: Bitmap? = null
    try {
      val uri = Uri.parse(uriString)
      val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
      bitmap =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, opts)
        } ?: return@withContext null

      val w = bitmap.width
      val h = bitmap.height
      if (w < 4 || h < 4) return@withContext null

      val q1 = sampleQuadrantColor(bitmap, 0, 0, w / 2, h / 2)
      val q2 = sampleQuadrantColor(bitmap, w / 2, 0, w, h / 2)
      val q3 = sampleQuadrantColor(bitmap, 0, h / 2, w / 2, h)
      val q4 = sampleQuadrantColor(bitmap, w / 2, h / 2, w, h)

      val raw = listOfNotNull(q1, q2, q3, q4)
      if (raw.isEmpty()) return@withContext null

      val refined =
        when (raw.size) {
          1 -> listOf(raw[0], shiftHue(raw[0], 26f), shiftHue(raw[0], -32f), shiftHue(raw[0], 78f))
          2 -> listOf(raw[0], raw[1], shiftHue(raw[1], 34f), shiftHue(raw[0], -42f))
          3 -> listOf(raw[0], raw[1], raw[2], shiftHue(raw[2], 42f))
          else -> raw.take(4)
        }

      AdaptiveTrackPalette(
        stops = refined,
        primary = refined[0],
        secondary = refined[1],
        accent = refined.last(),
      )
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { bitmap?.recycle() }
    }
  }

private fun sampleQuadrantColor(
  bitmap: Bitmap,
  startX: Int,
  startY: Int,
  endX: Int,
  endY: Int,
): Color? {
  var rSum = 0L
  var gSum = 0L
  var bSum = 0L
  var count = 0L
  val stepX = ((endX - startX) / 6).coerceAtLeast(1)
  val stepY = ((endY - startY) / 6).coerceAtLeast(1)

  var x = startX
  while (x < endX) {
    var y = startY
    while (y < endY) {
      val px = bitmap.getPixel(x, y)
      val r = (px shr 16) and 0xFF
      val g = (px shr 8) and 0xFF
      val b = px and 0xFF
      if (r + g + b > 48) {
        rSum += r
        gSum += g
        bSum += b
        count++
      }
      y += stepY
    }
    x += stepX
  }

  if (count == 0L) return null
  val avgArgb =
    android.graphics.Color.rgb(
      (rSum / count).toInt().coerceIn(0, 255),
      (gSum / count).toInt().coerceIn(0, 255),
      (bSum / count).toInt().coerceIn(0, 255),
    )
  return refineForObsidian(avgArgb)
}

private fun refineForObsidian(argb: Int): Color {
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(argb, hsv)
  hsv[1] = hsv[1].coerceIn(0.45f, 0.82f)
  hsv[2] = hsv[2].coerceIn(0.68f, 0.95f)
  return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun shiftHue(color: Color, deltaDegrees: Float): Color {
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(color.toArgb(), hsv)
  hsv[0] = (hsv[0] + deltaDegrees + 360f) % 360f
  hsv[1] = hsv[1].coerceIn(0.48f, 0.80f)
  hsv[2] = hsv[2].coerceIn(0.70f, 0.94f)
  return Color(android.graphics.Color.HSVToColor(hsv))
}

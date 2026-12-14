package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.Track
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun formatDurationMs(ms: Long): String {
  if (ms <= 0L) return "00:00"
  val totalSec = ms / 1000L
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format("%02d:%02d", min, sec)
}

@Composable
fun AnimatedEqualizerBars(
  isPlaying: Boolean,
  barColor: Color = IvoryAccent,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "eq_bars")
  val b1 by
    transition.animateFloat(
      initialValue = 0.25f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(440, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "b1",
    )
  val b2 by
    transition.animateFloat(
      initialValue = 0.95f,
      targetValue = 0.30f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(360, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "b2",
    )
  val b3 by
    transition.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.88f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(520, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "b3",
    )

  val heights = if (isPlaying) listOf(b1, b2, b3) else listOf(0.32f, 0.55f, 0.28f)

  val barBrush = Brush.verticalGradient(listOf(Color.White, RoseQuartz))

  Row(
    modifier = modifier.height(14.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    heights.forEach { frac ->
      Box(
        modifier =
          Modifier.width(2.dp)
            .height((14f * frac).dp)
            .clip(RoundedCornerShape(2.dp))
            .background(barBrush)
      )
    }
  }
}

@Composable
fun TrackArtwork(
  track: Track?,
  size: Dp,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 8.dp,
  shadowElevation: Dp = 4.dp,
  showPlayingOverlay: Boolean = false,
  isPlaying: Boolean = false,
) {
  val coverStyle = resolveMonolithCoverStyle(track)
  val shape = RoundedCornerShape(cornerRadius)
  val description = "Carátula de ${track?.title ?: "ProMusic"}"

  Box(
    modifier =
      modifier
        .size(size)
        .shadow(elevation = shadowElevation, shape = shape, clip = false)
        .clip(shape)
        .background(MonolithSurfaceActive)
  ) {
    // Base arquitectónica monocromática (sirve como portada de pista demo y fallback sin carátula)
    MonolithArtworkCanvas(
      style = coverStyle,
      contentDescriptionText = description,
      modifier = Modifier.fillMaxSize(),
    )

    // Si el archivo local cuenta con carátula embebida/URI, se superpone con transición suave
    val artworkUri = track?.artworkUri?.takeIf { it.isNotBlank() }
    if (artworkUri != null) {
      AsyncImage(
        model =
          ImageRequest.Builder(LocalContext.current)
            .data(artworkUri)
            .crossfade(true)
            .build(),
        contentDescription = description,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    if (showPlayingOverlay) {
      Box(
        modifier = Modifier.fillMaxSize().background(MonolithBlack.copy(alpha = 0.54f)),
        contentAlignment = Alignment.Center,
      ) {
        AnimatedEqualizerBars(isPlaying = isPlaying, barColor = IvoryAccent)
      }
    }
  }
}

/**
 * Extrae un tono pizarra/grafito profundamente desaturado para el degradado ambiental
 * del Reproductor (máximo 12% de opacidad fundido a negro puro #000000).
 */
suspend fun extractDominantTone(context: Context, track: Track?): Color =
  withContext(Dispatchers.Default) {
    val styleTone = monolithAmbientSlateTone(resolveMonolithCoverStyle(track))
    if (track == null || track.artworkUri.isNullOrBlank()) return@withContext styleTone

    val bitmap =
      runCatching {
          val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
          context.contentResolver.openInputStream(Uri.parse(track.artworkUri))?.use {
            BitmapFactory.decodeStream(it, null, opts)
          }
        }
        .getOrNull()

    if (bitmap != null) {
      var rSum = 0L
      var gSum = 0L
      var bSum = 0L
      var count = 0L
      val stepX = (bitmap.width / 8).coerceAtLeast(1)
      val stepY = (bitmap.height / 8).coerceAtLeast(1)
      for (x in 0 until bitmap.width step stepX) {
        for (y in 0 until bitmap.height step stepY) {
          val px = bitmap.getPixel(x, y)
          val r = (px shr 16) and 0xFF
          val g = (px shr 8) and 0xFF
          val b = px and 0xFF
          if (r + g + b > 45) {
            rSum += r
            gSum += g
            bSum += b
            count++
          }
        }
      }
      bitmap.recycle()
      if (count > 0L) {
        val rawR = (rSum / count).toFloat()
        val rawG = (gSum / count).toFloat()
        val rawB = (bSum / count).toFloat()
        // Desaturar al 86% hacia pizarra/grafito neutro para conservar armonía Obsidian Monolith
        val luma = 0.299f * rawR + 0.587f * rawG + 0.114f * rawB
        val desatR = (luma * 0.86f + rawR * 0.14f).toInt().coerceIn(82, 168)
        val desatG = (luma * 0.86f + rawG * 0.14f).toInt().coerceIn(86, 172)
        val desatB = (luma * 0.86f + rawB * 0.14f).toInt().coerceIn(94, 182)
        return@withContext Color(desatR, desatG, desatB)
      }
    }

    styleTone
  }

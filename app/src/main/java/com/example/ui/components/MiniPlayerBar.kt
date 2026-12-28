package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueBorder
import com.example.ui.theme.GeminiBlueBorderSubtle
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.ObsidianGlassSurface

/**
 * Mini-Reproductor persistente Obsidian Hi-Fi.
 * Superficie mate #0B0B0E con borde hairline Azul Gemini sutil, destello perimetral,
 * portada 42.dp, título limpio con marquee y barra de progreso en degradado Azul Gemini.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayerBar(
  track: Track,
  isPlaying: Boolean,
  positionMs: Long,
  durationMs: Long,
  onTogglePlayPause: () -> Unit,
  onOpenPlayer: () -> Unit,
  staticVisualMode: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val progress =
    if (track.source == TrackSource.STREAM || durationMs <= 0L) 1f
    else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  val cardShape = RoundedCornerShape(14.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 8.dp)
        .shadow(elevation = 10.dp, shape = cardShape, clip = false)
        .clip(cardShape)
        .background(ObsidianGlassSurface)
        .border(0.75.dp, if (isPlaying) GeminiBlueBorderSubtle else MonolithHairline, cardShape)
        .obsidianContourShimmer(
          cornerRadius = 14.dp,
          intensity = if (isPlaying && !staticVisualMode) 0.90f else 0f,
          enabled = isPlaying && !staticVisualMode,
        )
        .testTag("mini_player_card")
        .clickable(onClick = onOpenPlayer),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackArtwork(
          track = track,
          size = 42.dp,
          cornerRadius = 8.dp,
          shadowElevation = 3.dp,
          staticVisualMode = staticVisualMode,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (staticVisualMode || !isPlaying) Modifier else Modifier.basicMarquee(),
          )
          Text(
            text =
              when {
                track.source == TrackSource.STREAM -> "${track.artist} · En vivo"
                track.album.isNotBlank() -> "${track.artist} · ${track.album}"
                else -> track.artist
              },
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        IconButton(
          onClick = onTogglePlayPause,
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("mini_play_pause_button"),
        ) {
          Box(
            modifier =
              Modifier.size(34.dp)
                .clip(RoundedCornerShape(50))
                .border(
                  width = 1.dp,
                  color = if (isPlaying) GeminiBlueBorder else MonolithHairline,
                  shape = RoundedCornerShape(50),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = if (isPlaying) "Pausar reproducción" else "Reproducir pista",
              tint = if (isPlaying) GeminiBlueLight else InkPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Barra de progreso minimalista de 2.dp en degradado Azul Gemini
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(2.dp)
            .background(Color.White.copy(alpha = 0.06f))
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth(progress)
              .height(2.dp)
              .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
              .background(Brush.horizontalGradient(listOf(GeminiBlue, GeminiBlueLight)))
        )
      }
    }
  }
}

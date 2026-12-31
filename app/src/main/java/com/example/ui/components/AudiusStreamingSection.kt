package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LibrarySourceMode
import com.example.model.StreamingUiState
import com.example.model.Track
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithHairlineSelected
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.GoogleBlueAccent
import com.example.ui.theme.GoogleBlueBorder
import com.example.ui.theme.GoogleBlueContainer
import com.example.ui.theme.GoogleCyanAccent
import com.example.ui.theme.OledCardElevated
import com.example.ui.theme.OledCardSurface
import com.example.ui.theme.OledRailSurface
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import java.util.Locale

private val SourceRailSurface = OledRailSurface
private val SourceRailBorder = Color.White.copy(alpha = 0.09f)
private val AudiusCardSurface = OledCardSurface
private val StreamBadgeSurface = OledCardElevated

/**
 * Selector segmentado Google Black OLED en la parte superior de Biblioteca ("Local" | "Streaming").
 */
@Composable
fun LibrarySourceSegmentedControl(
  selectedMode: LibrarySourceMode,
  onSelectMode: (LibrarySourceMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val railShape = RoundedCornerShape(16.dp)
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(railShape)
        .background(SourceRailSurface)
        .border(0.75.dp, SourceRailBorder, railShape)
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    LibrarySourceMode.entries.forEach { mode ->
      val selected = selectedMode == mode
      val bgColor by
        animateColorAsState(
          targetValue = if (selected) GoogleBlueContainer else Color.Transparent,
          animationSpec = tween(180),
          label = "source_mode_bg_${mode.name}",
        )
      val borderColor by
        animateColorAsState(
          targetValue = if (selected) GoogleBlueBorder else Color.Transparent,
          animationSpec = tween(180),
          label = "source_mode_border_${mode.name}",
        )
      val fgColor by
        animateColorAsState(
          targetValue = if (selected) InkPrimary else InkSecondary,
          animationSpec = tween(180),
          label = "source_mode_fg_${mode.name}",
        )

      val itemShape = RoundedCornerShape(12.dp)
      Row(
        modifier =
          Modifier.weight(1f)
            .height(38.dp)
            .clip(itemShape)
            .background(bgColor)
            .border(0.75.dp, borderColor, itemShape)
            .obsidianPress(
              targetScale = 0.97f,
              role = Role.Tab,
              onClick = { onSelectMode(mode) },
            )
            .testTag("source_mode_${mode.name.lowercase()}"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = mode.label,
          fontFamily = FontFamily.SansSerif,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          fontSize = 13.sp,
          color = fgColor,
          maxLines = 1,
        )
        if (mode == LibrarySourceMode.STREAMING) {
          Spacer(modifier = Modifier.width(6.dp))
          Box(
            modifier =
              Modifier.size(5.5.dp)
                .clip(CircleShape)
                .background(if (selected) GoogleBlueAccent else GoogleCyanAccent)
          )
        }
      }
    }
  }
}

/**
 * Contenido principal de la pestaña "Streaming" conectado a la API pública de Audius.
 */
@Composable
fun AudiusStreamingContent(
  streamingState: StreamingUiState,
  offlineModeEnabled: Boolean,
  searchQuery: String,
  currentTrackId: String?,
  isPlaying: Boolean,
  onGoOnline: () -> Unit,
  onRetry: () -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (offlineModeEnabled) {
    Box(
      modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      StreamingStateCard(
        icon = Icons.Outlined.CloudOff,
        title = "Modo sin conexión activo",
        message = "Activa la conexión para explorar tendencias y buscar música gratuita en Audius.",
        actionLabel = "Volver en línea",
        actionTag = "streaming_go_online_button",
        onAction = onGoOnline,
      )
    }
    return
  }

  if ((streamingState.isLoading || !streamingState.hasLoadedOnce) &&
    streamingState.errorMessage == null &&
    streamingState.tracks.isEmpty()
  ) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CircularProgressIndicator(color = IvoryAccent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        Text(
          text = if (searchQuery.isBlank()) "Cargando tendencias de Audius..." else "Buscando en Audius...",
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
        )
      }
    }
    return
  }

  if (streamingState.errorMessage != null && streamingState.tracks.isEmpty()) {
    Box(
      modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      StreamingStateCard(
        icon = Icons.Outlined.WifiOff,
        title = "No se pudo cargar Audius",
        message = streamingState.errorMessage,
        actionLabel = "Reintentar",
        actionTag = "streaming_retry_button",
        onAction = onRetry,
      )
    }
    return
  }

  if (streamingState.tracks.isEmpty() && streamingState.hasLoadedOnce) {
    Box(
      modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      StreamingStateCard(
        icon = Icons.Outlined.GraphicEq,
        title = "Sin coincidencias en Audius",
        message =
          if (searchQuery.isNotBlank()) "Prueba con otro artista, título o género musical."
          else "No se encontraron pistas disponibles en este momento.",
        actionLabel = "Reintentar",
        actionTag = "streaming_empty_retry_button",
        onAction = onRetry,
      )
    }
    return
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("audius_streaming_list"),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 152.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "streaming_section_header") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            if (streamingState.activeQuery.isBlank()) "TENDENCIAS EN AUDIUS"
            else "RESULTADOS · ${streamingState.tracks.size}",
          style = SectionOverlineStyle,
        )
        if (streamingState.isLoading) {
          CircularProgressIndicator(
            color = RoseQuartz,
            strokeWidth = 1.6.dp,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }

    if (streamingState.errorMessage != null) {
      item(key = "streaming_inline_error") {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(AudiusCardSurface)
              .border(0.75.dp, MonolithHairline, RoundedCornerShape(12.dp))
              .clickable(onClick = onRetry)
              .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = streamingState.errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
          )
          Text(
            text = "Reintentar",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = RoseQuartz,
          )
        }
      }
    }

    items(streamingState.tracks, key = { it.id }) { track ->
      val isActive = currentTrackId == track.id
      AudiusTrackCard(
        track = track,
        isActive = isActive,
        isPlaying = isActive && isPlaying,
        onClick = { onPlayTrack(track, streamingState.tracks) },
        onToggleFavorite = { onToggleFavorite(track) },
      )
    }
  }
}

@Composable
private fun AudiusTrackCard(
  track: Track,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val cardShape = RoundedCornerShape(16.dp)
  val borderColor = if (isActive) MonolithHairlineSelected else MonolithHairline

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(cardShape)
        .background(AudiusCardSurface)
        .border(0.75.dp, borderColor, cardShape)
        .clickable(onClick = onClick)
        .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
        .testTag("audius_track_card_${track.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TrackArtwork(
      track = track,
      size = 54.dp,
      cornerRadius = 10.dp,
      shadowElevation = 2.dp,
      showPlayingOverlay = isActive,
      isPlaying = isPlaying,
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = track.title,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = track.artist,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        color = InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Distintivo discreto "320 kbps · Stream"
        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(50))
              .background(StreamBadgeSurface)
              .border(0.5.dp, MonolithHairline, RoundedCornerShape(50))
              .padding(horizontal = 7.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(RoseQuartz))
          Text(
            text = "320 kbps · Stream",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            color = TitaniumAccent,
            maxLines = 1,
          )
        }

        if (track.durationMs > 0L) {
          Text(
            text = formatStreamDuration(track.durationMs),
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            color = InkSectionLabel,
            maxLines = 1,
          )
        }
      }
    }

    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("audius_fav_${track.id}"),
    ) {
      Icon(
        imageVector =
          if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        contentDescription =
          if (track.isFavorite) "Quitar de favoritos" else "Guardar en favoritos",
        tint = if (track.isFavorite) RoseQuartz else InkSectionLabel,
        modifier = Modifier.size(19.dp),
      )
    }
  }
}

@Composable
private fun StreamingStateCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  message: String,
  actionLabel: String,
  actionTag: String,
  onAction: () -> Unit,
) {
  val cardShape = RoundedCornerShape(18.dp)
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(cardShape)
        .background(AudiusCardSurface)
        .border(0.75.dp, MonolithHairline, cardShape)
        .padding(horizontal = 22.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(44.dp)
          .clip(CircleShape)
          .background(MonolithSurfaceActive)
          .border(0.75.dp, MonolithHairline, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(22.dp),
      )
    }
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = InkPrimary,
      textAlign = TextAlign.Center,
    )
    Text(
      text = message,
      style = MaterialTheme.typography.bodySmall,
      color = InkSecondary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Box(
      modifier =
        Modifier.height(40.dp)
          .clip(RoundedCornerShape(50))
          .background(IvoryAccent)
          .obsidianPress(targetScale = 0.96f, role = Role.Button, onClick = onAction)
          .padding(horizontal = 20.dp)
          .testTag(actionTag),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = actionLabel,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = MonolithBlack,
      )
    }
  }
}

private fun formatStreamDuration(durationMs: Long): String {
  val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}

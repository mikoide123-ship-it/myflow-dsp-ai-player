package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithSurfaceActive

/**
 * Fila de canción limpia Obsidian Hi-Fi sin jerga técnica ni bordes ruidosos.
 */
@Composable
fun TrackRowItem(
  track: Track,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onEditTags: () -> Unit,
  onRemoveFromPlaylist: (() -> Unit)? = null,
  onDeleteStream: (() -> Unit)? = null,
  showDivider: Boolean = true,
  modifier: Modifier = Modifier,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .testTag("track_card_${track.id}")
        .clickable(onClick = onClick)
        .background(if (isActive) MonolithSurfaceActive.copy(alpha = 0.72f) else Color.Transparent)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().height(72.dp).padding(start = 20.dp, end = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TrackArtwork(
        track = track,
        size = 50.dp,
        cornerRadius = 8.dp,
        shadowElevation = 3.dp,
        showPlayingOverlay = isActive,
        isPlaying = isPlaying,
      )

      Spacer(modifier = Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
          color = if (isActive) GeminiBlueLight else InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val subtitleText =
          if (track.source == TrackSource.STREAM) {
            "${track.artist} · En vivo"
          } else {
            val durationText = formatDurationMs(track.durationMs)
            if (track.album.isNotBlank()) "${track.artist} · ${track.album} · $durationText"
            else "${track.artist} · $durationText"
          }
        Text(
          text = subtitleText,
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("fav_btn_${track.id}"),
      ) {
        Icon(
          imageVector =
            if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
          contentDescription =
            if (track.isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
          tint = if (track.isFavorite) GeminiBlueLight else InkTertiary,
          modifier = Modifier.size(19.dp),
        )
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("menu_btn_${track.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = "Opciones de pista",
            tint = InkSecondary,
            modifier = Modifier.size(19.dp),
          )
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = MonolithSurfaceActive,
        ) {
          DropdownMenuItem(
            text = { Text("Agregar a lista", color = InkPrimary) },
            leadingIcon = {
              Icon(
                Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = null,
                tint = IvoryAccent,
              )
            },
            onClick = {
              menuExpanded = false
              onAddToPlaylist()
            },
          )
          DropdownMenuItem(
            text = { Text("Editar detalles", color = InkPrimary) },
            leadingIcon = {
              Icon(Icons.Filled.Edit, contentDescription = null, tint = InkSecondary)
            },
            onClick = {
              menuExpanded = false
              onEditTags()
            },
          )
          if (onRemoveFromPlaylist != null) {
            DropdownMenuItem(
              text = { Text("Quitar de esta lista", color = InkPrimary) },
              leadingIcon = {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = InkSecondary)
              },
              onClick = {
                menuExpanded = false
                onRemoveFromPlaylist()
              },
            )
          }
          if (onDeleteStream != null && track.source == TrackSource.STREAM) {
            DropdownMenuItem(
              text = { Text("Eliminar emisora", color = InkPrimary) },
              leadingIcon = {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = InkSecondary)
              },
              onClick = {
                menuExpanded = false
                onDeleteStream()
              },
            )
          }
        }
      }
    }

    if (showDivider) {
      HorizontalDivider(
        modifier = Modifier.padding(start = 84.dp, end = 20.dp),
        thickness = 0.5.dp,
        color = MonolithDivider,
      )
    }
  }
}

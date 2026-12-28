package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithHairlineSelected
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.TitaniumAccent

@Composable
private fun dialogFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MonolithHairlineSelected,
    unfocusedBorderColor = MonolithHairline,
    focusedContainerColor = MonolithSurfaceActive,
    unfocusedContainerColor = MonolithSurfaceActive,
    focusedTextColor = InkPrimary,
    unfocusedTextColor = InkPrimary,
    focusedLabelColor = TitaniumAccent,
    unfocusedLabelColor = InkSecondary,
    cursorColor = IvoryAccent,
  )

@Composable
fun TagEditorDialog(
  track: Track,
  onDismiss: () -> Unit,
  onSave: (title: String, artist: String, album: String, genre: String, bpm: Int) -> Unit,
  onPickCustomArtwork: ((Uri) -> Unit)? = null,
  onClearCustomArtwork: (() -> Unit)? = null,
) {
  var title by remember(track.id) { mutableStateOf(track.title) }
  var artist by remember(track.id) { mutableStateOf(track.artist) }
  var album by remember(track.id) { mutableStateOf(track.album) }
  var genre by remember(track.id) { mutableStateOf(track.genre) }
  var tempoText by remember(track.id) { mutableStateOf(track.bpm.toString()) }
  var pendingArtworkUri by remember(track.id, track.artworkUri) { mutableStateOf<Uri?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null) {
        pendingArtworkUri = uri
        onPickCustomArtwork?.invoke(uri)
      }
    }

  val hasCustomArtwork =
    pendingArtworkUri != null || track.artworkUri?.contains("custom_artwork") == true

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonolithSurface,
    title = { Text("Editar detalles", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onPickCustomArtwork != null) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(MonolithSurfaceActive, RoundedCornerShape(14.dp))
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            TrackArtwork(
              track =
                if (pendingArtworkUri != null) track.copy(artworkUri = pendingArtworkUri.toString())
                else track,
              size = 56.dp,
              cornerRadius = 12.dp,
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "Portada de la canción",
                color = InkPrimary,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                OutlinedButton(
                  onClick = {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  shape = RoundedCornerShape(50),
                  border = BorderStroke(0.75.dp, MonolithHairline),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                  modifier = Modifier.height(32.dp).testTag("tag_pick_artwork_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = IvoryAccent,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Elegir foto", color = IvoryAccent, style = MaterialTheme.typography.labelMedium)
                }
                if (hasCustomArtwork && onClearCustomArtwork != null) {
                  TextButton(
                    onClick = {
                      pendingArtworkUri = null
                      onClearCustomArtwork()
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.height(32.dp).testTag("tag_clear_artwork_button"),
                  ) {
                    Text("Restaurar", color = InkSecondary, style = MaterialTheme.typography.labelMedium)
                  }
                }
              }
            }
          }
        }
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Título") },
          singleLine = true,
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("tag_title_input"),
        )
        OutlinedTextField(
          value = artist,
          onValueChange = { artist = it },
          label = { Text("Artista") },
          singleLine = true,
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("tag_artist_input"),
        )
        OutlinedTextField(
          value = album,
          onValueChange = { album = it },
          label = { Text("Álbum") },
          singleLine = true,
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("tag_album_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = genre,
            onValueChange = { genre = it },
            label = { Text("Género") },
            singleLine = true,
            colors = dialogFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1.4f).testTag("tag_genre_input"),
          )
          OutlinedTextField(
            value = tempoText,
            onValueChange = { tempoText = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text("Ritmo") },
            singleLine = true,
            colors = dialogFieldColors(),
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(0.8f).testTag("tag_bpm_input"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            title.ifBlank { track.title },
            artist.ifBlank { track.artist },
            album.ifBlank { track.album },
            genre.ifBlank { track.genre },
            tempoText.toIntOrNull() ?: track.bpm,
          )
          onDismiss()
        },
        colors =
          ButtonDefaults.buttonColors(containerColor = IvoryAccent, contentColor = MonolithBlack),
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("tag_save_button"),
      ) {
        Text("Guardar", fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) } },
  )
}

@Composable
fun AddStreamDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, url: String, genre: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var url by remember { mutableStateOf("https://") }
  var genre by remember { mutableStateOf("Radio en línea") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonolithSurface,
    title = { Text("Agregar emisora", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nombre de la emisora") },
          singleLine = true,
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("stream_name_input"),
        )
        OutlinedTextField(
          value = url,
          onValueChange = {
            url = it
            error = null
          },
          label = { Text("Dirección de transmisión") },
          singleLine = true,
          isError = error != null,
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("stream_url_input"),
        )
        OutlinedTextField(
          value = genre,
          onValueChange = { genre = it },
          label = { Text("Género") },
          singleLine = true,
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("stream_genre_input"),
        )
        error?.let {
          Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = url.trim()
          if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            error = "Ingresa una dirección válida que inicie con http:// o https://"
          } else {
            onAdd(name, trimmed, genre)
            onDismiss()
          }
        },
        colors =
          ButtonDefaults.buttonColors(containerColor = IvoryAccent, contentColor = MonolithBlack),
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("stream_confirm_button"),
      ) {
        Text("Agregar", fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) } },
  )
}

@Composable
fun CreatePlaylistDialog(
  onDismiss: () -> Unit,
  onCreate: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonolithSurface,
    title = { Text("Nueva lista", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Nombre de la lista") },
        singleLine = true,
        colors = dialogFieldColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank()) {
            onCreate(name.trim())
            onDismiss()
          }
        },
        colors =
          ButtonDefaults.buttonColors(containerColor = IvoryAccent, contentColor = MonolithBlack),
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("playlist_create_confirm_button"),
      ) {
        Text("Crear", fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) } },
  )
}

@Composable
fun AddToPlaylistDialog(
  track: Track,
  playlists: List<PlaylistSummary>,
  onDismiss: () -> Unit,
  onSelectPlaylist: (Long) -> Unit,
  onCreateAndAdd: (String) -> Unit,
) {
  var newName by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonolithSurface,
    title = { Text("Agregar a lista", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.bodyMedium,
          color = InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        playlists.forEach { list ->
          Surface(
            modifier =
              Modifier.fillMaxWidth().clickable {
                onSelectPlaylist(list.id)
                onDismiss()
              },
            color = MonolithSurfaceActive,
            shape = RoundedCornerShape(12.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.PlaylistAdd, contentDescription = null, tint = IvoryAccent)
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = list.name,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = "${list.trackCount}",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("O crear nueva lista") },
            singleLine = true,
            colors = dialogFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          OutlinedButton(
            onClick = {
              if (newName.isNotBlank()) {
                onCreateAndAdd(newName.trim())
                onDismiss()
              }
            },
            border = BorderStroke(0.75.dp, MonolithHairlineSelected),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "Crear y agregar", tint = IvoryAccent)
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = IvoryAccent) } },
  )
}

@Composable
fun SleepTimerDialog(
  remainingSec: Int?,
  onDismiss: () -> Unit,
  onSelectMinutes: (Int) -> Unit,
) {
  val options = listOf(10, 15, 30, 45, 60)
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonolithSurface,
    icon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = IvoryAccent) },
    title = { Text("Temporizador", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (remainingSec != null && remainingSec > 0) {
          Text(
            text = "Tiempo restante: ${remainingSec / 60} min ${remainingSec % 60} s",
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryAccent,
          )
        } else {
          Text(
            text = "Detiene suavemente la música al finalizar el tiempo.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
          )
        }
        options.forEach { mins ->
          Surface(
            modifier =
              Modifier.fillMaxWidth().clickable {
                onSelectMinutes(mins)
                onDismiss()
              },
            color = MonolithSurfaceActive,
            shape = RoundedCornerShape(12.dp),
          ) {
            Text(
              text = "$mins minutos",
              style = MaterialTheme.typography.titleMedium,
              color = InkPrimary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      if (remainingSec != null && remainingSec > 0) {
        TextButton(
          onClick = {
            onSelectMinutes(0)
            onDismiss()
          }
        ) {
          Text("Cancelar temporizador", color = IvoryAccent)
        }
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = InkSecondary) } },
  )
}

@Composable
fun SaveEqPresetDialog(
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MonolithSurface,
    title = { Text("Guardar perfil de sonido", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Nombre del perfil") },
        singleLine = true,
        colors = dialogFieldColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("eq_preset_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank()) {
            onSave(name.trim())
            onDismiss()
          }
        },
        colors =
          ButtonDefaults.buttonColors(containerColor = IvoryAccent, contentColor = MonolithBlack),
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag("eq_preset_save_confirm"),
      ) {
        Text("Guardar", fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) } },
  )
}

/**
 * Hoja desplegable interactiva de la Cola de Reproducción (Obsidian Monolith).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
  queue: List<Track>,
  currentIndex: Int,
  isPlaying: Boolean,
  onSelectIndex: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MonolithSurface,
    contentColor = InkPrimary,
  ) {
    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Cola de reproducción", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
        Text("${queue.size} pistas", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (queue.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text("No hay pistas activas en la cola.", color = InkSecondary)
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
          contentPadding = PaddingValues(bottom = 20.dp),
        ) {
          itemsIndexed(queue, key = { idx, t -> "q_${idx}_${t.id}" }) { index, track ->
            val isCurrent = index == currentIndex
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .testTag("queue_track_${track.id}")
                  .clickable {
                    onSelectIndex(index)
                    onDismiss()
                  }
                  .background(
                    if (isCurrent) MonolithSurfaceActive else Color.Transparent
                  )
                  .padding(horizontal = 20.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = String.format("%02d", index + 1),
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) InkPrimary else InkTertiary,
                modifier = Modifier.width(28.dp),
              )
              TrackArtwork(
                track = track,
                size = 44.dp,
                cornerRadius = 8.dp,
                showPlayingOverlay = isCurrent,
                isPlaying = isPlaying,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = track.title,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                  color = InkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (track.source != TrackSource.STREAM && track.album.isNotBlank()) {
                      "${track.artist} · ${track.album}"
                    } else {
                      track.artist
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = InkSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              val durationLabel =
                if (track.source == TrackSource.STREAM) "En vivo" else formatDurationMs(track.durationMs)
              Text(
                text = durationLabel,
                style = MaterialTheme.typography.bodySmall,
                color = InkTertiary,
              )
            }
            HorizontalDivider(
              modifier = Modifier.padding(start = 76.dp, end = 20.dp),
              thickness = 0.5.dp,
              color = MonolithDivider,
            )
          }
        }
      }
    }
  }
}

/**
 * Hoja desplegable de Letras Locales en estética Obsidian Monolith.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsBottomSheet(
  track: Track,
  savedLyrics: String?,
  onSaveLyrics: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val defaultLyrics =
    remember(track.id) {
      when (track.id) {
        "demo_pulso_neon" ->
          "Frecuencias claras en la oscuridad\nPulso eléctrico que cruza la ciudad\nAlta definición en cada vibración\nSiente el sonido brillar sin pausa."
        "demo_autopista_nocturna" ->
          "Luces en el horizonte de obsidiana\nRitmo constante hacia la madrugada\nSin interferencia, sonido envolvente\nLa carretera suena con claridad."
        "demo_subgrave_estudio" ->
          "Subgrave profundo, precisión de estudio\nEnergía al límite en cada compás\nRespira el impulso, mantén la cadencia\nSonido envolvente de principio a fin."
        else -> ""
      }
    }

  val displayLyrics = savedLyrics?.takeIf { it.isNotBlank() } ?: defaultLyrics
  var isEditing by remember { mutableStateOf(false) }
  var draftText by remember(track.id, displayLyrics) { mutableStateOf(displayLyrics) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MonolithSurface,
    contentColor = InkPrimary,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Letras", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
          Text(
            text = "${track.title} · ${track.artist}",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        TextButton(onClick = { isEditing = !isEditing }) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            tint = IvoryAccent,
            modifier = Modifier.padding(end = 4.dp),
          )
          Text(if (isEditing) "Vista previa" else "Editar", color = IvoryAccent)
        }
      }

      if (isEditing) {
        OutlinedTextField(
          value = draftText,
          onValueChange = { draftText = it },
          label = { Text("Escribe o pega la letra") },
          colors = dialogFieldColors(),
          shape = RoundedCornerShape(14.dp),
          minLines = 6,
          maxLines = 12,
          modifier = Modifier.fillMaxWidth().testTag("lyrics_edit_input"),
        )
        Button(
          onClick = {
            onSaveLyrics(draftText)
            isEditing = false
          },
          colors =
            ButtonDefaults.buttonColors(containerColor = IvoryAccent, contentColor = MonolithBlack),
          shape = RoundedCornerShape(50),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("lyrics_save_button"),
        ) {
          Text("Guardar letra", fontWeight = FontWeight.SemiBold)
        }
      } else {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 180.dp, max = 380.dp)
              .verticalScroll(rememberScrollState())
              .padding(vertical = 8.dp)
        ) {
          if (displayLyrics.isBlank()) {
            Text(
              text =
                "Aún no hay letra guardada para esta pista.\nToca \"Editar\" arriba para agregarla.",
              style = MaterialTheme.typography.bodyLarge,
              color = InkSecondary,
              lineHeight = 26.sp,
            )
          } else {
            Text(
              text = displayLyrics,
              style = MaterialTheme.typography.titleLarge,
              color = InkPrimary,
              lineHeight = 32.sp,
            )
          }
        }
      }
    }
  }
}

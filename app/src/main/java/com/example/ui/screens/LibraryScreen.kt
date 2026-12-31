package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LibrarySourceMode
import com.example.model.LibraryTab
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.ProMusicUiState
import com.example.ui.components.AddStreamDialog
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AlbumsForYouCarousel
import com.example.ui.components.AudiusStreamingContent
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.GenreBrowseGrid
import com.example.ui.components.LibraryOverflowButton
import com.example.ui.components.LibrarySourceSegmentedControl
import com.example.ui.components.MyLikesHeroHeader
import com.example.ui.components.PerfilSheet
import com.example.ui.components.PersonalMixesCarousel
import com.example.ui.components.ProfileAvatarButton
import com.example.ui.components.RecentLikesColumnsCarousel
import com.example.ui.components.RoseQuartzLiveDot
import com.example.ui.components.TagEditorDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRowItem
import com.example.ui.components.buildGenreBrowseCards
import com.example.ui.components.buildPersonalMixes
import com.example.ui.theme.Gemini4Blue
import com.example.ui.theme.GoogleBlueAccent
import com.example.ui.theme.GoogleBlueBorder
import com.example.ui.theme.GoogleBlueContainer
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
import com.example.ui.theme.OledCardSurface
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent

@Composable
fun LibraryScreen(
  uiState: ProMusicUiState,
  onRequestAudioPermission: () -> Unit,
  onRefreshLibrary: () -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectSourceMode: (LibrarySourceMode) -> Unit,
  onRetryStreaming: () -> Unit,
  onSelectTab: (LibraryTab) -> Unit,
  onSelectPlaylist: (Long?) -> Unit,
  onPlayTrack: (Track, List<Track>) -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onCreatePlaylist: (String, String?) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onAddTrackToPlaylist: (Long, String) -> Unit,
  onRemoveTrackFromPlaylist: (Long, String) -> Unit,
  onSaveTagEdit: (String, String, String, String, String, Int) -> Unit,
  onAddStream: (String, String, String) -> Unit,
  onDeleteStream: (String) -> Unit,
  onToggleOfflineMode: (Boolean) -> Unit,
  onOpenSettings: () -> Unit,
  onSignInProfile: (String, String, String) -> Unit,
  onSignOutProfile: () -> Unit,
  modifier: Modifier = Modifier,
  onSearchSubmit: () -> Unit = {},
  focusSearchTrigger: Int = 0,
) {
  val focusManager = LocalFocusManager.current
  val searchFocusRequester = remember { FocusRequester() }
  val listState = rememberLazyListState()
  var selectedAlbum by remember { mutableStateOf<String?>(null) }
  var selectedArtist by remember { mutableStateOf<String?>(null) }
  var trackForTagEdit by remember { mutableStateOf<Track?>(null) }
  var trackForPlaylist by remember { mutableStateOf<Track?>(null) }
  var showAddStreamDialog by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var showProfileSheet by remember { mutableStateOf(false) }

  LaunchedEffect(focusSearchTrigger) {
    if (focusSearchTrigger > 0) {
      runCatching { searchFocusRequester.requestFocus() }
      runCatching { listState.animateScrollToItem(0) }
    }
  }

  if (selectedAlbum != null || selectedArtist != null || uiState.selectedPlaylistId != null) {
    BackHandler {
      selectedAlbum = null
      selectedArtist = null
      onSelectPlaylist(null)
    }
  }

  Box(modifier = modifier.fillMaxSize().background(MonolithBlack)) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
      // Top Bar editorial Obsidian Monolith (optimizada para 360dp a 412dp+ sin empalmes)
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
      ) {
        val isCompactWidth = maxWidth < 362.dp
        val titleStyle =
          if (isCompactWidth) {
            MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, lineHeight = 28.sp)
          } else {
            MaterialTheme.typography.headlineMedium
          }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Biblioteca",
            style = titleStyle,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 6.dp),
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val isOffline = uiState.dspSettings.offlineModeEnabled
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(if (isOffline) MonolithSurfaceActive else MonolithSurface)
                  .border(
                    width = 0.75.dp,
                    color = if (isOffline) MonolithHairlineSelected else MonolithHairline,
                    shape = RoundedCornerShape(50),
                  )
                  .clickable { onToggleOfflineMode(!isOffline) }
                  .padding(horizontal = if (isCompactWidth) 8.dp else 10.dp, vertical = 5.dp)
                  .testTag("offline_mode_chip"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              if (isOffline) {
                Box(
                  modifier =
                    Modifier.size(5.dp)
                      .clip(CircleShape)
                      .background(InkTertiary)
                )
              } else {
                RoseQuartzLiveDot(dotSize = 5.dp, haloSize = 11.dp)
              }
              Text(
                text = if (isOffline) "Sin red" else "En línea",
                style = MaterialTheme.typography.labelMedium,
                color = if (isOffline) InkPrimary else InkSecondary,
                maxLines = 1,
              )
            }

            Spacer(modifier = Modifier.width(if (isCompactWidth) 1.dp else 3.dp))

            // Controles circulares de 34.dp dentro de objetivos táctiles de 48.dp (8.dp visuales entre sí)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy((-6).dp),
            ) {
              IconButton(
                onClick = onRefreshLibrary,
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("refresh_library_button"),
              ) {
                Box(
                  modifier =
                    Modifier.size(34.dp)
                      .clip(CircleShape)
                      .background(MonolithSurface)
                      .border(0.75.dp, MonolithHairline, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Actualizar biblioteca",
                    tint = InkPrimary,
                    modifier = Modifier.size(17.dp),
                  )
                }
              }

              ProfileAvatarButton(
                userProfile = uiState.userProfile,
                onClick = { showProfileSheet = true },
              )

              LibraryOverflowButton(
                onClick = onOpenSettings,
              )
            }
          }
        }
      }

      // Selector segmentado minimalista de fuente ("Local" | "Streaming")
      LibrarySourceSegmentedControl(
        selectedMode = uiState.librarySourceMode,
        onSelectMode = onSelectSourceMode,
        modifier = Modifier.padding(horizontal = 20.dp),
      )

      Spacer(modifier = Modifier.height(10.dp))

      // Buscador editorial de alto contraste estilo píldora blanca ("¿Qué quieres escuchar?")
      Surface(
        color = Color(0xFFF3F4F6),
        shape = RoundedCornerShape(50),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(48.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = Color(0xFF14161A),
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (uiState.searchQuery.isEmpty()) {
              Text(
                text =
                  if (uiState.librarySourceMode == LibrarySourceMode.STREAMING)
                    "¿Qué quieres buscar en Audius?"
                  else "¿Qué quieres escuchar?",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFF3E424B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = uiState.searchQuery,
              onValueChange = onSearchChange,
              singleLine = true,
              textStyle =
                MaterialTheme.typography.bodyMedium.copy(
                  color = Color(0xFF111318),
                  fontWeight = FontWeight.Medium,
                ),
              cursorBrush = SolidColor(Gemini4Blue),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions =
                KeyboardActions(
                  onSearch = {
                    focusManager.clearFocus()
                    onSearchSubmit()
                  }
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .focusRequester(searchFocusRequester)
                  .testTag("library_search_input"),
            )
          }
          if (uiState.searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { onSearchChange("") },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Limpiar búsqueda",
                tint = Color(0xFF1F2329),
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      if (uiState.librarySourceMode == LibrarySourceMode.STREAMING) {
        AudiusStreamingContent(
          streamingState = uiState.streaming,
          offlineModeEnabled = uiState.dspSettings.offlineModeEnabled,
          searchQuery = uiState.searchQuery,
          currentTrackId = uiState.playback.currentTrack?.id,
          isPlaying = uiState.playback.isPlaying,
          onGoOnline = { onToggleOfflineMode(false) },
          onRetry = onRetryStreaming,
          onPlayTrack = onPlayTrack,
          onToggleFavorite = onToggleFavorite,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        // Chips de filtro horizontales Google Black OLED (Biblioteca Local + Radio)
      LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(LibraryTab.entries) { tab ->
          val isSelected = uiState.selectedTab == tab
          val tabDisplayLabel =
            if (tab == LibraryTab.STREAMS) "Radio" else tab.label
          val containerColor by
            animateColorAsState(
              targetValue = if (isSelected) GoogleBlueContainer else OledCardSurface,
              animationSpec = tween(200),
              label = "tab_bg",
            )
          val textColor by
            animateColorAsState(
              targetValue = if (isSelected) GoogleBlueAccent else InkSecondary,
              animationSpec = tween(200),
              label = "tab_fg",
            )
          val borderColor by
            animateColorAsState(
              targetValue = if (isSelected) GoogleBlueBorder else MonolithHairline,
              animationSpec = tween(200),
              label = "tab_border",
            )

          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(containerColor)
                .border(0.75.dp, borderColor, RoundedCornerShape(50))
                .clickable {
                  selectedAlbum = null
                  selectedArtist = null
                  onSelectTab(tab)
                }
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("tab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = tabDisplayLabel,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              color = textColor,
              maxLines = 1,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = GoogleBlueAccent, strokeWidth = 2.dp)
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(top = 6.dp, bottom = 152.dp),
        ) {
          if (!uiState.hasAudioPermission) {
            item {
              Surface(
                color = MonolithSurface,
                shape = RoundedCornerShape(16.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp)),
              ) {
                Row(
                  modifier = Modifier.padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(38.dp)
                        .clip(CircleShape)
                        .background(MonolithSurfaceActive),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      Icons.Outlined.FolderOpen,
                      contentDescription = null,
                      tint = InkPrimary,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = "Explora tu música local",
                      style = MaterialTheme.typography.titleMedium,
                      color = InkPrimary,
                    )
                    Text(
                      text = "Permite el acceso para importar las canciones de tu dispositivo.",
                      style = MaterialTheme.typography.bodySmall,
                      color = InkSecondary,
                    )
                  }
                  Button(
                    onClick = onRequestAudioPermission,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = IvoryAccent,
                        contentColor = MonolithBlack,
                      ),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("grant_audio_permission_button"),
                  ) {
                    Text("Permitir", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                  }
                }
              }
            }
          }

          if (uiState.selectedTab == LibraryTab.SONGS && uiState.searchQuery.isBlank()) {
            val personalMixes = buildPersonalMixes(uiState.artists, uiState.tracks)
            val genreCards = buildGenreBrowseCards(uiState.tracks)
            val favoriteTracks = uiState.tracks.filter { it.isFavorite }
            val highlightTracks =
              if (favoriteTracks.isNotEmpty()) favoriteTracks
              else uiState.recentTracks.ifEmpty { uiState.tracks.take(12) }

            if (uiState.albums.isNotEmpty()) {
              item(key = "home_albums_carousel") {
                AlbumsForYouCarousel(
                  albums = uiState.albums,
                  onSelectAlbum = { album ->
                    selectedAlbum = album
                    onSelectTab(LibraryTab.ALBUMS)
                  },
                  onSeeAll = { onSelectTab(LibraryTab.ALBUMS) },
                  modifier = Modifier.padding(top = 8.dp, bottom = 22.dp),
                )
              }
            }

            if (personalMixes.isNotEmpty()) {
              item(key = "home_mixes_carousel") {
                PersonalMixesCarousel(
                  mixes = personalMixes,
                  onPlayMix = { mix ->
                    mix.tracks.firstOrNull()?.let { first -> onPlayTrack(first, mix.tracks) }
                  },
                  modifier = Modifier.padding(bottom = 22.dp),
                )
              }
            }

            if (highlightTracks.isNotEmpty()) {
              item(key = "home_likes_columns") {
                RecentLikesColumnsCarousel(
                  title = if (favoriteTracks.isNotEmpty()) "Likes recientes" else "Escuchado recientemente",
                  subtitle =
                    if (favoriteTracks.isNotEmpty()) "Solo visible para ti · ${favoriteTracks.size} favoritas"
                    else "Tu actividad local reciente",
                  tracks = highlightTracks,
                  onPlayTrack = onPlayTrack,
                  onToggleFavorite = onToggleFavorite,
                  onSeeAll = { onSelectTab(LibraryTab.FAVORITES) },
                  modifier = Modifier.padding(bottom = 22.dp),
                )
              }
            }

            item(key = "home_genre_grid") {
              GenreBrowseGrid(
                genres = genreCards,
                onSelectGenre = { genreQuery ->
                  onSearchChange(genreQuery)
                },
                modifier = Modifier.padding(bottom = 20.dp),
              )
            }
          }

          when (uiState.selectedTab) {
            LibraryTab.ALBUMS -> {
              if (selectedAlbum != null) {
                val albumTracks = uiState.albums[selectedAlbum].orEmpty()
                item {
                  DrillDownHeader(
                    title = selectedAlbum ?: "",
                    subtitle = "${albumTracks.size} pistas",
                    onBack = { selectedAlbum = null },
                  )
                }
                itemsIndexed(albumTracks, key = { _, it -> it.id }) { idx, track ->
                  TrackRowItem(
                    track = track,
                    isActive = uiState.playback.currentTrack?.id == track.id,
                    isPlaying = uiState.playback.isPlaying,
                    onClick = { onPlayTrack(track, albumTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onAddToPlaylist = { trackForPlaylist = track },
                    onEditTags = { trackForTagEdit = track },
                    showDivider = idx < albumTracks.lastIndex,
                  )
                }
              } else {
                val entries = uiState.albums.entries.toList()
                itemsIndexed(entries, key = { _, e -> "album_${e.key}" }) { idx, (album, list) ->
                  GroupRowItem(
                    title = album,
                    subtitle = "${list.firstOrNull()?.artist ?: ""} · ${list.size} pistas",
                    icon = Icons.Outlined.Album,
                    sampleTrack = list.firstOrNull(),
                    showDivider = idx < entries.lastIndex,
                    onClick = { selectedAlbum = album },
                  )
                }
              }
            }

            LibraryTab.ARTISTS -> {
              if (selectedArtist != null) {
                val artistTracks = uiState.artists[selectedArtist].orEmpty()
                item {
                  DrillDownHeader(
                    title = selectedArtist ?: "",
                    subtitle = "${artistTracks.size} pistas",
                    onBack = { selectedArtist = null },
                  )
                }
                itemsIndexed(artistTracks, key = { _, it -> it.id }) { idx, track ->
                  TrackRowItem(
                    track = track,
                    isActive = uiState.playback.currentTrack?.id == track.id,
                    isPlaying = uiState.playback.isPlaying,
                    onClick = { onPlayTrack(track, artistTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onAddToPlaylist = { trackForPlaylist = track },
                    onEditTags = { trackForTagEdit = track },
                    showDivider = idx < artistTracks.lastIndex,
                  )
                }
              } else {
                val entries = uiState.artists.entries.toList()
                itemsIndexed(entries, key = { _, e -> "artist_${e.key}" }) { idx, (artist, list) ->
                  GroupRowItem(
                    title = artist,
                    subtitle = "${list.size} canciones",
                    icon = Icons.Outlined.Person,
                    sampleTrack = list.firstOrNull(),
                    showDivider = idx < entries.lastIndex,
                    onClick = { selectedArtist = artist },
                  )
                }
              }
            }

            LibraryTab.PLAYLISTS -> {
              val activePlaylist =
                uiState.playlists.firstOrNull { it.id == uiState.selectedPlaylistId }
              if (activePlaylist != null) {
                item {
                  DrillDownHeader(
                    title = activePlaylist.name,
                    subtitle = "${uiState.filteredTracks.size} pistas",
                    onBack = { onSelectPlaylist(null) },
                  )
                }
                if (uiState.filteredTracks.isEmpty()) {
                  item {
                    EmptyStatePanel(
                      "Lista vacía",
                      "Usa el menú de cualquier canción para agregar pistas a esta lista.",
                    )
                  }
                } else {
                  itemsIndexed(uiState.filteredTracks, key = { _, it -> it.id }) { idx, track ->
                    TrackRowItem(
                      track = track,
                      isActive = uiState.playback.currentTrack?.id == track.id,
                      isPlaying = uiState.playback.isPlaying,
                      onClick = { onPlayTrack(track, uiState.filteredTracks) },
                      onToggleFavorite = { onToggleFavorite(track) },
                      onAddToPlaylist = { trackForPlaylist = track },
                      onEditTags = { trackForTagEdit = track },
                      onRemoveFromPlaylist = {
                        onRemoveTrackFromPlaylist(activePlaylist.id, track.id)
                      },
                      showDivider = idx < uiState.filteredTracks.lastIndex,
                    )
                  }
                }
              } else {
                item {
                  Surface(
                    modifier =
                      Modifier.fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .border(0.75.dp, MonolithHairline, RoundedCornerShape(14.dp))
                        .testTag("create_playlist_button")
                        .clickable { showCreatePlaylistDialog = true },
                    color = MonolithSurface,
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Box(
                        modifier =
                          Modifier.size(36.dp)
                            .clip(CircleShape)
                            .background(MonolithSurfaceActive),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          Icons.Filled.Add,
                          contentDescription = null,
                          tint = InkPrimary,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                      Text(
                        text = "Crear nueva lista",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                      )
                    }
                  }
                }
                if (uiState.playlists.isEmpty()) {
                  item {
                    EmptyStatePanel(
                      "Sin listas personalizadas",
                      "Organiza tus canciones favoritas en listas a tu medida.",
                    )
                  }
                } else {
                  itemsIndexed(uiState.playlists, key = { _, p -> "pl_${p.id}" }) { idx, playlist ->
                    PlaylistRowItem(
                      playlist = playlist,
                      showDivider = idx < uiState.playlists.lastIndex,
                      onClick = { onSelectPlaylist(playlist.id) },
                      onDelete = { onDeletePlaylist(playlist.id) },
                    )
                  }
                }
              }
            }

            LibraryTab.STREAMS -> {
              item {
                Surface(
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 20.dp, vertical = 8.dp)
                      .border(0.75.dp, MonolithHairline, RoundedCornerShape(14.dp))
                      .testTag("add_stream_button")
                      .clickable { showAddStreamDialog = true },
                  color = MonolithSurface,
                  shape = RoundedCornerShape(14.dp),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.size(36.dp)
                          .clip(CircleShape)
                          .background(MonolithSurfaceActive),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        Icons.Outlined.Radio,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    Text(
                      text = "Agregar emisora en línea",
                      style = MaterialTheme.typography.titleMedium,
                      color = InkPrimary,
                    )
                  }
                }
              }
              if (uiState.dspSettings.offlineModeEnabled) {
                item {
                  EmptyStatePanel(
                    "Modo sin conexión activo",
                    "Toca \"Sin red\" arriba para volver en línea y escuchar emisoras.",
                  )
                }
              }
              itemsIndexed(uiState.filteredTracks, key = { _, it -> it.id }) { idx, streamTrack ->
                TrackRowItem(
                  track = streamTrack,
                  isActive = uiState.playback.currentTrack?.id == streamTrack.id,
                  isPlaying = uiState.playback.isPlaying,
                  onClick = { onPlayTrack(streamTrack, uiState.filteredTracks) },
                  onToggleFavorite = { onToggleFavorite(streamTrack) },
                  onAddToPlaylist = { trackForPlaylist = streamTrack },
                  onEditTags = { trackForTagEdit = streamTrack },
                  onDeleteStream = { onDeleteStream(streamTrack.id) },
                  showDivider = idx < uiState.filteredTracks.lastIndex,
                )
              }
            }

            LibraryTab.SONGS,
            LibraryTab.FAVORITES -> {
              if (uiState.selectedTab == LibraryTab.FAVORITES) {
                item(key = "favorites_hero_header") {
                  MyLikesHeroHeader(
                    trackCount = uiState.filteredTracks.size,
                    onShufflePlay = {
                      val shuffled = uiState.filteredTracks.shuffled()
                      shuffled.firstOrNull()?.let { first -> onPlayTrack(first, shuffled) }
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                  )
                }
              }
              if (uiState.filteredTracks.isEmpty()) {
                item {
                  EmptyStatePanel(
                    title =
                      if (uiState.selectedTab == LibraryTab.FAVORITES) "Aún no tienes favoritas"
                      else "Sin resultados",
                    message =
                      if (uiState.selectedTab == LibraryTab.FAVORITES)
                        "Toca el corazón en cualquier canción para guardarla aquí."
                      else "Prueba con otro término o actualiza tu biblioteca.",
                  )
                }
              } else {
                if (uiState.selectedTab == LibraryTab.SONGS && uiState.searchQuery.isBlank()) {
                  item {
                    Text(
                      text = "CANCIONES",
                      style = SectionOverlineStyle,
                      modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                  }
                }
                itemsIndexed(uiState.filteredTracks, key = { _, it -> it.id }) { idx, track ->
                  TrackRowItem(
                    track = track,
                    isActive = uiState.playback.currentTrack?.id == track.id,
                    isPlaying = uiState.playback.isPlaying,
                    onClick = { onPlayTrack(track, uiState.filteredTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onAddToPlaylist = { trackForPlaylist = track },
                    onEditTags = { trackForTagEdit = track },
                    showDivider = idx < uiState.filteredTracks.lastIndex,
                  )
                }
              }
            }
          }
        }
      }
      }
    }
  }

  trackForTagEdit?.let { target ->
    TagEditorDialog(
      track = target,
      onDismiss = { trackForTagEdit = null },
      onSave = { t, a, al, g, bpm -> onSaveTagEdit(target.id, t, a, al, g, bpm) },
    )
  }

  trackForPlaylist?.let { target ->
    AddToPlaylistDialog(
      track = target,
      playlists = uiState.playlists,
      onDismiss = { trackForPlaylist = null },
      onSelectPlaylist = { plId -> onAddTrackToPlaylist(plId, target.id) },
      onCreateAndAdd = { newName -> onCreatePlaylist(newName, target.id) },
    )
  }

  if (showAddStreamDialog) {
    AddStreamDialog(
      onDismiss = { showAddStreamDialog = false },
      onAdd = onAddStream,
    )
  }

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      onCreate = { name -> onCreatePlaylist(name, null) },
    )
  }

  if (showProfileSheet) {
    val activePreset =
      uiState.eqPresets.firstOrNull { it.id == uiState.dspSettings.activePresetId }
    val activeSoundProfileName =
      when {
        activePreset != null -> cleanPresetDisplayName(activePreset)
        uiState.dspSettings.activePresetId == "manual" -> "Personalizado"
        else -> "Equilibrado"
      }
    val localTrackCount = uiState.tracks.count { it.source != TrackSource.STREAM }

    PerfilSheet(
      userProfile = uiState.userProfile,
      localTrackCount = localTrackCount,
      playlistCount = uiState.playlists.size,
      activeSoundProfileName = activeSoundProfileName,
      selectedViernesMood = uiState.selectedViernesMood,
      onSignIn = onSignInProfile,
      onSignOut = onSignOutProfile,
      onDismiss = { showProfileSheet = false },
    )
  }
}

@Composable
private fun GroupRowItem(
  title: String,
  subtitle: String,
  icon: ImageVector,
  sampleTrack: Track?,
  showDivider: Boolean,
  onClick: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (sampleTrack != null) {
        TrackArtwork(track = sampleTrack, size = 50.dp, cornerRadius = 8.dp)
      } else {
        Box(
          modifier =
            Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(MonolithSurfaceActive),
          contentAlignment = Alignment.Center,
        ) {
          Icon(icon, contentDescription = null, tint = InkPrimary)
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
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

@Composable
private fun PlaylistRowItem(
  playlist: PlaylistSummary,
  showDivider: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    Row(
      modifier =
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MonolithSurfaceActive),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Outlined.QueueMusic, contentDescription = null, tint = InkPrimary)
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = playlist.name,
          style = MaterialTheme.typography.titleMedium,
          color = InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${playlist.trackCount} canciones",
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
        )
      }
      IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(
          imageVector = Icons.Filled.Delete,
          contentDescription = "Eliminar lista",
          tint = InkTertiary,
          modifier = Modifier.size(19.dp),
        )
      }
    }
    if (showDivider) {
      HorizontalDivider(
        modifier = Modifier.padding(start = 82.dp, end = 20.dp),
        thickness = 0.5.dp,
        color = MonolithDivider,
      )
    }
  }
}

@Composable
private fun DrillDownHeader(title: String, subtitle: String, onBack: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Volver",
        tint = InkPrimary,
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = InkSecondary,
      )
    }
  }
}

@Composable
private fun EmptyStatePanel(title: String, message: String) {
  Surface(
    color = MonolithSurface,
    shape = RoundedCornerShape(16.dp),
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 12.dp)
        .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.MusicNote,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(30.dp),
      )
      Text(text = title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = InkSecondary,
      )
    }
  }
}

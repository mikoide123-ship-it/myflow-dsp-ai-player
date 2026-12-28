package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.AudioOutputProfileManager
import com.example.audio.AudioSessionBindingState
import com.example.audio.DspController
import com.example.audio.DspPresets
import com.example.audio.DspTelemetryState
import com.example.audio.PlaybackController
import com.example.data.ai.GeminiAgentException
import com.example.data.ai.GeminiAudioAgentContext
import com.example.data.ai.GeminiAudioAgentService
import com.example.data.ai.GeminiDiagnostics
import com.example.data.ai.GeminiExecutionPolicy
import com.example.data.ai.GeminiInteractionsClient
import com.example.data.ai.GeminiLongTaskModel
import com.example.data.ai.GeminiToolCall
import com.example.data.ai.GeminiUserPersonalizationContext
import com.example.data.ai.LocalTrackHint
import com.example.data.ai.ViernesHybridRouter
import com.example.data.ai.ViernesLocalPreset
import com.example.data.ai.ViernesRouteDecision
import com.example.data.audio.MusicRepository
import com.example.data.audio.ViernesDjEngine
import com.example.data.local.ProMusicDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.streaming.AudiusDiagnostics
import com.example.data.streaming.AudiusRepository
import com.example.data.sync.CloudAudioSnapshot
import com.example.data.sync.CloudLibrarySnapshot
import com.example.data.sync.CloudPlaylistRef
import com.example.data.sync.CloudSyncOutcome
import com.example.data.sync.CloudSyncRepository
import com.example.data.sync.CloudSyncState
import com.example.data.sync.CloudSyncStatus
import com.example.data.sync.CloudUiPreferencesSnapshot
import com.example.data.sync.GoogleAuthManager
import com.example.data.sync.UserCloudBackup
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspSettings
import com.example.model.EqPreset
import com.example.model.GeminiKeyStatus
import com.example.model.LibrarySourceMode
import com.example.model.LibraryTab
import com.example.model.PlaybackUiState
import com.example.model.PlaylistSummary
import com.example.model.SpatialMode
import com.example.model.StreamingUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.UserProfile
import com.example.model.ViernesAiActionResult
import com.example.model.ViernesAiUiState
import com.example.model.ViernesMixResult
import com.example.model.ViernesMood
import com.example.model.VisualizerMode
import com.example.model.WinampSkin
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ProMusicUiState(
  val isLoading: Boolean = true,
  val hasAudioPermission: Boolean = false,
  val searchQuery: String = "",
  val librarySourceMode: LibrarySourceMode = LibrarySourceMode.LOCAL,
  val selectedTab: LibraryTab = LibraryTab.SONGS,
  val selectedPlaylistId: Long? = null,
  val tracks: List<Track> = emptyList(),
  val filteredTracks: List<Track> = emptyList(),
  val streaming: StreamingUiState = StreamingUiState(),
  val albums: Map<String, List<Track>> = emptyMap(),
  val artists: Map<String, List<Track>> = emptyMap(),
  val playlists: List<PlaylistSummary> = emptyList(),
  val recentTracks: List<Track> = emptyList(),
  val eqPresets: List<EqPreset> = emptyList(),
  val dspSettings: DspSettings = DspSettings(),
  val playback: PlaybackUiState = PlaybackUiState(),
  val selectedViernesMood: ViernesMood = ViernesMood.WORKOUT,
  val viernesMix: ViernesMixResult? = null,
  val statusBannerMessage: String? = null,
  val localLyrics: Map<String, String> = emptyMap(),
  val playbackSourceLabel: String = "Biblioteca",
  val userProfile: UserProfile = UserProfile(),
  val geminiKeyStatus: GeminiKeyStatus = GeminiKeyStatus(),
  val viernesAi: ViernesAiUiState = ViernesAiUiState(),
  val audioOutputDevice: AudioOutputDeviceInfo = AudioOutputDeviceInfo(),
  val staticVisualMode: Boolean = false,
  val hasSeenWelcomeOnboarding: Boolean = false,
  val isOnboardingLoaded: Boolean = false,
  val invertHorizontalSwipe: Boolean = false,
  val floatingBubbleEnabled: Boolean = false,
  val cloudSync: CloudSyncState = CloudSyncState(),
  val recentAudiusSearches: List<String> = emptyList(),
)

class ProMusicViewModel(application: Application) : AndroidViewModel(application) {

  private val database = ProMusicDatabase.getInstance(application)
  private val repository = MusicRepository(application, database.proMusicDao())
  private val audiusRepository = AudiusRepository()
  private val geminiInteractionsClient =
    GeminiInteractionsClient(
      baseUrl = BuildConfig.GEMINI_PROXY_BASE_URL.ifBlank { GeminiInteractionsClient.DEFAULT_BASE_URL }
    )
  private val geminiAgentService = GeminiAudioAgentService(interactionsClient = geminiInteractionsClient)
  private val viernesHybridRouter = ViernesHybridRouter(geminiAgentService = geminiAgentService)
  private val settingsStore = SettingsDataStore(application)
  private val googleAuthManager = GoogleAuthManager(application)
  private val cloudSyncRepository = CloudSyncRepository(application)
  private val dspController = DspController.getInstance(application)
  private val audioOutputManager = AudioOutputProfileManager(application)

  val dspTelemetry: StateFlow<DspTelemetryState> = dspController.telemetry
  val activeAudioSessionId: StateFlow<Int> = dspController.audioSessionId
  val dspSessionBinding: StateFlow<AudioSessionBindingState> = dspController.sessionBindingState
  val audiusDiagnostics: StateFlow<AudiusDiagnostics> = audiusRepository.diagnostics
  val geminiDiagnostics: StateFlow<GeminiDiagnostics> = geminiAgentService.diagnostics

  private val playbackController =
    PlaybackController(application) { startedTrackId ->
      viewModelScope.launch { repository.recordPlayback(startedTrackId) }
    }

  private val localSearchQuery = MutableStateFlow("")
  private val librarySourceMode = MutableStateFlow(LibrarySourceMode.LOCAL)
  private val selectedTab = MutableStateFlow(LibraryTab.SONGS)
  private val selectedPlaylistId = MutableStateFlow<Long?>(null)
  private val hasAudioPermission = MutableStateFlow(false)
  private val isLoading = MutableStateFlow(true)
  private val selectedViernesMood = MutableStateFlow(ViernesMood.WORKOUT)
  private val statusMessage = MutableStateFlow<String?>(null)
  private val playbackSourceLabel = MutableStateFlow("Biblioteca")
  private val offlineModeState = MutableStateFlow(false)
  private val directStreamingStore = DirectAudiusStreamingStore(audiusRepository, viewModelScope)
  private val streamingTrackCache = MutableStateFlow<Map<String, Track>>(emptyMap())
  private val viernesAiState = MutableStateFlow(ViernesAiUiState())
  private val cloudSyncStatusState = MutableStateFlow(CloudSyncStatus.GUEST)
  private val cloudSyncErrorState = MutableStateFlow<String?>(null)
  private var viernesAiJob: Job? = null
  private var cloudSyncJob: Job? = null
  @Volatile private var isRestoringDeviceProfile: Boolean = false
  private var lastObservedDeviceKey: String? = null

  private val streamingBundleFlow =
    combine(
      librarySourceMode,
      directStreamingStore.streamingState,
      directStreamingStore.searchQuery,
      streamingTrackCache,
      repository.favoriteTrackIds,
    ) { mode, streamUi, streamQuery, cache, favIds ->
      val hydratedStreaming =
        streamUi.copy(
          tracks = streamUi.tracks.map { it.copy(isFavorite = it.id in favIds) }
        )
      val hydratedCache = cache.mapValues { (_, t) -> t.copy(isFavorite = t.id in favIds) }
      StreamingBundle(mode, hydratedStreaming, streamQuery, hydratedCache)
    }

  private val viernesAiBundleFlow =
    combine(
      settingsStore.userGeminiApiKey,
      viernesAiState,
      audioOutputManager.activeDevice,
      dspController.audioSessionId,
    ) { userKey, aiUi, outputDevice, sessionId ->
      val (_, keyStatus) =
        SettingsDataStore.resolveGeminiApiKey(
          userKey = userKey,
          buildConfigKey = if (BuildConfig.DEBUG) BuildConfig.GEMINI_API_KEY else null,
          allowBuildConfigFallback = BuildConfig.DEBUG,
          proxyBaseUrl = BuildConfig.GEMINI_PROXY_BASE_URL,
        )
      ViernesAiBundle(keyStatus, aiUi, outputDevice, sessionId)
    }

  private val cloudSyncBundleFlow =
    combine(
      settingsStore.userProfile,
      cloudSyncStatusState,
      cloudSyncErrorState,
      settingsStore.lastCloudSyncAt,
      settingsStore.aiPersonalizationEnabled,
      settingsStore.recentAudiusSearches,
    ) { values ->
      val profile = values[0] as UserProfile
      val rawStatus = values[1] as CloudSyncStatus
      val errMsg = values[2] as String?
      val lastSyncAt = values[3] as Long?
      val aiPersonalization = values[4] as Boolean
      @Suppress("UNCHECKED_CAST")
      val recentSearches = values[5] as List<String>
      val effectiveStatus =
        if (!profile.isSignedIn) {
          CloudSyncStatus.GUEST
        } else if (rawStatus == CloudSyncStatus.GUEST) {
          if (lastSyncAt != null) CloudSyncStatus.SYNCED else CloudSyncStatus.IDLE
        } else {
          rawStatus
        }
      CloudSyncBundle(
        syncState =
          CloudSyncState(
            status = effectiveStatus,
            lastSyncedAtMs = lastSyncAt,
            errorMessage = errMsg,
            aiPersonalizationEnabled = aiPersonalization,
          ),
        recentAudiusSearches = recentSearches,
      )
    }

  private val uiPreferencesBundleFlow =
    combine(
      settingsStore.staticVisualMode,
      settingsStore.hasSeenWelcomeOnboarding,
      settingsStore.invertHorizontalSwipe,
      settingsStore.floatingBubbleEnabled,
      cloudSyncBundleFlow,
    ) { staticVisual, hasSeenOnboarding, invertSwipe, bubbleEnabled, cloudBundle ->
      UiPreferencesBundle(
        staticVisualMode = staticVisual,
        hasSeenWelcomeOnboarding = hasSeenOnboarding,
        invertHorizontalSwipe = invertSwipe,
        floatingBubbleEnabled = bubbleEnabled,
        cloudSync = cloudBundle.syncState,
        recentAudiusSearches = cloudBundle.recentAudiusSearches,
      )
    }

  private data class StreamingBundle(
    val sourceMode: LibrarySourceMode,
    val streamingUi: StreamingUiState,
    val streamingSearchQuery: String,
    val cachedTracks: Map<String, Track>,
  )

  private data class ViernesAiBundle(
    val keyStatus: GeminiKeyStatus,
    val aiUi: ViernesAiUiState,
    val outputDevice: AudioOutputDeviceInfo,
    val audioSessionId: Int,
  )

  private data class CloudSyncBundle(
    val syncState: CloudSyncState,
    val recentAudiusSearches: List<String>,
  )

  private data class UiPreferencesBundle(
    val staticVisualMode: Boolean,
    val hasSeenWelcomeOnboarding: Boolean,
    val invertHorizontalSwipe: Boolean,
    val floatingBubbleEnabled: Boolean,
    val cloudSync: CloudSyncState,
    val recentAudiusSearches: List<String>,
  )

  val uiState: StateFlow<ProMusicUiState> =
    combine(
        repository.allTracks,
        repository.playlists,
        repository.recentTrackIds,
        repository.allEqPresets,
        settingsStore.dspSettings,
        playbackController.snapshot,
        localSearchQuery,
        selectedTab,
        selectedPlaylistId,
        hasAudioPermission,
        isLoading,
        selectedViernesMood,
        statusMessage,
        settingsStore.localLyrics,
        playbackSourceLabel,
        settingsStore.userProfile,
        streamingBundleFlow,
        viernesAiBundleFlow,
        uiPreferencesBundleFlow,
      ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allTracks = values[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[1] as List<PlaylistSummary>
        @Suppress("UNCHECKED_CAST")
        val recentIds = values[2] as List<String>
        @Suppress("UNCHECKED_CAST")
        val eqPresets = values[3] as List<EqPreset>
        val dsp = values[4] as DspSettings
        val snap = values[5] as com.example.audio.ControllerSnapshot
        val localQuery = values[6] as String
        val tab = values[7] as LibraryTab
        val playlistId = values[8] as Long?
        val permGranted = values[9] as Boolean
        val loading = values[10] as Boolean
        val mood = values[11] as ViernesMood
        val banner = values[12] as String?
        @Suppress("UNCHECKED_CAST")
        val lyricsMap = values[13] as Map<String, String>
        val sourceLabel = values[14] as String
        val profile = values[15] as UserProfile
        val streamBundle = values[16] as StreamingBundle
        val aiBundle = values[17] as ViernesAiBundle
        val uiPrefs = values[18] as UiPreferencesBundle

        val activeSearchQuery =
          if (streamBundle.sourceMode == LibrarySourceMode.STREAMING) {
            streamBundle.streamingSearchQuery
          } else {
            localQuery
          }

        val tracksMap = buildMap<String, Track> {
          putAll(streamBundle.cachedTracks)
          streamBundle.streamingUi.tracks.forEach { put(it.id, it) }
          allTracks.forEach { put(it.id, it) }
        }

        val visibleTracks =
          allTracks.filter { track ->
            val offlineAllowed = !dsp.offlineModeEnabled || track.source != TrackSource.STREAM
            val matchesQuery =
              localQuery.isBlank() ||
                track.title.contains(localQuery, ignoreCase = true) ||
                track.artist.contains(localQuery, ignoreCase = true) ||
                track.album.contains(localQuery, ignoreCase = true) ||
                track.genre.contains(localQuery, ignoreCase = true)
            offlineAllowed && matchesQuery
          }

        val tabFiltered =
          when (tab) {
            LibraryTab.SONGS -> visibleTracks.filter { it.source != TrackSource.STREAM }
            LibraryTab.ALBUMS -> visibleTracks.filter { it.source != TrackSource.STREAM }
            LibraryTab.ARTISTS -> visibleTracks.filter { it.source != TrackSource.STREAM }
            LibraryTab.FAVORITES -> visibleTracks.filter { it.isFavorite }
            LibraryTab.PLAYLISTS -> {
              if (playlistId != null) {
                val ids = playlists.firstOrNull { it.id == playlistId }?.trackIds.orEmpty()
                ids.mapNotNull { tracksMap[it] }.filter {
                  !dsp.offlineModeEnabled || it.source != TrackSource.STREAM
                }
              } else {
                visibleTracks
              }
            }
            LibraryTab.STREAMS ->
              allTracks.filter { it.source == TrackSource.STREAM && it.id.startsWith("stream_") }
          }

        val nonStreamVisible = visibleTracks.filter { it.source != TrackSource.STREAM }
        val albums = nonStreamVisible.groupBy { it.album }
        val artists = nonStreamVisible.groupBy { it.artist }
        val recents = recentIds.mapNotNull { tracksMap[it] }.take(8)

        val currentTrack = snap.currentTrackId?.let { tracksMap[it] }
        val queueTracks = snap.currentQueueIds.mapNotNull { tracksMap[it] }

        val playbackState =
          PlaybackUiState(
            currentTrack = currentTrack,
            queue = queueTracks,
            currentIndex = snap.currentIndex,
            isPlaying = snap.isPlaying,
            isBuffering = snap.isBuffering,
            positionMs = snap.positionMs,
            durationMs =
              if (snap.durationMs > 0L) snap.durationMs else (currentTrack?.durationMs ?: 0L),
            shuffleEnabled = snap.shuffleEnabled,
            repeatMode = snap.repeatMode,
            sleepTimerRemainingSec = snap.sleepTimerRemainingSec,
            errorMessage = snap.errorMessage,
            isSpatializerHardwareSupported = snap.isSpatializerSupported,
            activeAudioSessionId = snap.audioSessionId.takeIf { it > 0 } ?: aiBundle.audioSessionId,
          )

        val mixResult =
          ViernesDjEngine.buildSmartQueue(
            mood = mood,
            allTracks = allTracks,
            offlineModeEnabled = dsp.offlineModeEnabled,
          )

        ProMusicUiState(
          isLoading = loading,
          hasAudioPermission = permGranted,
          searchQuery = activeSearchQuery,
          librarySourceMode = streamBundle.sourceMode,
          selectedTab = tab,
          selectedPlaylistId = playlistId,
          tracks = allTracks,
          filteredTracks = tabFiltered,
          streaming = streamBundle.streamingUi,
          albums = albums,
          artists = artists,
          playlists = playlists,
          recentTracks = recents,
          eqPresets = eqPresets,
          dspSettings = dsp,
          playback = playbackState,
          selectedViernesMood = mood,
          viernesMix = mixResult,
          statusBannerMessage = banner,
          localLyrics = lyricsMap,
          playbackSourceLabel = sourceLabel,
          userProfile = profile,
          geminiKeyStatus = aiBundle.keyStatus,
          viernesAi = aiBundle.aiUi,
          audioOutputDevice = aiBundle.outputDevice,
          staticVisualMode = uiPrefs.staticVisualMode,
          hasSeenWelcomeOnboarding = uiPrefs.hasSeenWelcomeOnboarding,
          isOnboardingLoaded = true,
          invertHorizontalSwipe = uiPrefs.invertHorizontalSwipe,
          floatingBubbleEnabled = uiPrefs.floatingBubbleEnabled,
          cloudSync = uiPrefs.cloudSync,
          recentAudiusSearches = uiPrefs.recentAudiusSearches,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProMusicUiState(),
      )

  init {
    playbackController.connect()
    audioOutputManager.start()
    viewModelScope.launch {
      // Restauración silenciosa Local-First: nunca bloquea arranque ni reproducción en modo invitado
      val activeGoogleProfile = googleAuthManager.currentSignedInProfile()
      if (activeGoogleProfile != null) {
        settingsStore.signInUser(
          name = activeGoogleProfile.userName,
          email = activeGoogleProfile.userEmail,
          provider = "google",
          uid = activeGoogleProfile.uid,
          photoUrl = activeGoogleProfile.photoUrl,
        )
        scheduleBackgroundCloudSync(delayMs = 1_500L)
      }
    }
    viewModelScope.launch {
      settingsStore.dspSettings.collect { settings ->
        offlineModeState.value = settings.offlineModeEnabled
        directStreamingStore.onOfflineModeChanged(settings.offlineModeEnabled)
        dspController.applySettings(settings)
        playbackController.applyDspSettings(settings)
      }
    }
    viewModelScope.launch {
      playbackController.snapshot.collect { snap ->
        if (snap.audioSessionId > 0 && dspController.audioSessionId.value != snap.audioSessionId) {
          dspController.updateAudioSessionId(snap.audioSessionId)
        }
      }
    }
    viewModelScope.launch {
      audioOutputManager.activeDevice.collect { device ->
        val previousKey = lastObservedDeviceKey
        if (previousKey == device.profileKey) return@collect
        lastObservedDeviceKey = device.profileKey

        val savedProfile = settingsStore.loadDeviceAcousticProfile(device)
        if (savedProfile != null) {
          isRestoringDeviceProfile = true
          try {
            settingsStore.applyDeviceAcousticProfile(savedProfile)
          } finally {
            isRestoringDeviceProfile = false
          }
          audioOutputManager.markAutoProfileActive(true)
          if (previousKey != null) {
            showBanner("Salida: ${device.category.label} · Perfil automático aplicado")
          }
        } else {
          audioOutputManager.markAutoProfileActive(false)
          if (previousKey != null) {
            showBanner("Salida activa: ${device.category.label} · ${device.deviceName}")
          }
        }
      }
    }
  }

  fun onPermissionEvaluated(granted: Boolean) {
    hasAudioPermission.value = granted
    viewModelScope.launch {
      isLoading.value = true
      repository.initializeLibrary(granted)
      isLoading.value = false
    }
  }

  fun refreshLocalLibrary() {
    if (librarySourceMode.value == LibrarySourceMode.STREAMING) {
      if (offlineModeState.value) {
        showBanner("Desactiva el modo sin conexión para actualizar Audius")
      } else {
        directStreamingStore.refresh()
      }
      return
    }
    viewModelScope.launch {
      if (hasAudioPermission.value) {
        repository.refreshMediaStore()
        showBanner("Biblioteca local actualizada")
      } else {
        repository.initializeLibrary(false)
      }
    }
  }

  fun onSelectSourceMode(mode: LibrarySourceMode) {
    val isStreaming = mode == LibrarySourceMode.STREAMING
    if (librarySourceMode.value != mode) {
      librarySourceMode.value = mode
    }
    directStreamingStore.onStreamingTabVisibilityChanged(isStreaming)
  }

  fun onSearchQueryChange(query: String) {
    if (librarySourceMode.value == LibrarySourceMode.STREAMING) {
      directStreamingStore.onSearchQueryChange(query)
    } else {
      localSearchQuery.value = query
    }
  }

  fun onSearchSubmit() {
    if (librarySourceMode.value == LibrarySourceMode.STREAMING && !offlineModeState.value) {
      val query = directStreamingStore.searchQuery.value.trim()
      if (query.length >= 2) {
        viewModelScope.launch {
          settingsStore.recordRecentAudiusSearch(query)
          scheduleBackgroundCloudSync(delayMs = 2_500L)
        }
      }
      directStreamingStore.submitSearchNow()
    }
  }

  fun retryAudiusStreaming() {
    if (offlineModeState.value) {
      setOfflineMode(false)
      return
    }
    directStreamingStore.retry()
  }

  fun onSelectTab(tab: LibraryTab) {
    selectedTab.value = tab
    if (tab != LibraryTab.PLAYLISTS) {
      selectedPlaylistId.value = null
    }
  }

  fun onSelectPlaylist(playlistId: Long?) {
    selectedPlaylistId.value = playlistId
  }

  fun playTrackFromList(
    track: Track,
    list: List<Track>,
    sourceLabel: String? = null,
  ) {
    val state = uiState.value
    if (state.dspSettings.offlineModeEnabled && track.source == TrackSource.STREAM) {
      showBanner("Desactiva el modo sin conexión para reproducir streams")
      return
    }
    if (!sourceLabel.isNullOrBlank()) {
      playbackSourceLabel.value = sourceLabel
    } else if (track.id.startsWith("audius_") || state.librarySourceMode == LibrarySourceMode.STREAMING) {
      playbackSourceLabel.value = "Audius Streaming"
    } else {
      playbackSourceLabel.value =
        when (state.selectedTab) {
          LibraryTab.SONGS -> "Biblioteca"
          LibraryTab.ALBUMS -> "Álbum · ${track.album}"
          LibraryTab.ARTISTS -> "Artista · ${track.artist}"
          LibraryTab.FAVORITES -> "Favoritos"
          LibraryTab.PLAYLISTS -> {
            val plName =
              state.playlists.firstOrNull { it.id == state.selectedPlaylistId }?.name
            if (plName != null) "Lista · $plName" else "Listas"
          }
          LibraryTab.STREAMS -> "Radio"
        }
    }
    val playableList =
      if (list.isEmpty()) listOf(track)
      else
        list.filter { !state.dspSettings.offlineModeEnabled || it.source != TrackSource.STREAM }

    // Preservar pistas de streaming en caché de sesión para que Mini-Player y Reproductor
    // siempre muestren portada, título y cola incluso al cambiar de pestaña o búsqueda.
    val streamingItems = playableList.filter { it.id.startsWith("audius_") }
    if (streamingItems.isNotEmpty() || track.id.startsWith("audius_")) {
      streamingTrackCache.update { current ->
        buildMap {
          putAll(current)
          streamingItems.forEach { put(it.id, it) }
          if (track.id.startsWith("audius_")) put(track.id, track)
        }
      }
    }

    val index = playableList.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    playbackController.playQueue(playableList, index)
  }

  fun togglePlayPause() {
    val state = uiState.value
    if (state.playback.currentTrack == null && state.tracks.isNotEmpty()) {
      val firstPlayable =
        state.tracks.filter {
          !state.dspSettings.offlineModeEnabled || it.source != TrackSource.STREAM
        }
      if (firstPlayable.isNotEmpty()) {
        playbackController.playQueue(firstPlayable, 0)
      }
    } else {
      playbackController.togglePlayPause()
    }
  }

  fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

  fun skipNext() {
    val state = uiState.value
    if (state.playback.queue.isEmpty() && state.tracks.isNotEmpty()) {
      val playable =
        state.tracks.filter {
          !state.dspSettings.offlineModeEnabled || it.source != TrackSource.STREAM
        }
      if (playable.isNotEmpty()) {
        val nextIndex = if (playable.size > 1) 1 else 0
        playbackController.playQueue(playable, nextIndex)
      }
    } else {
      playbackController.skipNext()
    }
  }

  fun skipPrevious() {
    val state = uiState.value
    if (state.playback.queue.isEmpty() && state.tracks.isNotEmpty()) {
      val playable =
        state.tracks.filter {
          !state.dspSettings.offlineModeEnabled || it.source != TrackSource.STREAM
        }
      if (playable.isNotEmpty()) {
        playbackController.playQueue(playable, 0)
      }
    } else {
      playbackController.skipPrevious()
    }
  }

  fun playQueueIndex(index: Int) {
    val state = uiState.value
    if (state.playback.queue.isEmpty() && state.tracks.isNotEmpty()) {
      val playable =
        state.tracks.filter {
          !state.dspSettings.offlineModeEnabled || it.source != TrackSource.STREAM
        }
      if (index in playable.indices) {
        playbackController.playQueue(playable, index)
      }
    } else {
      playbackController.seekToQueueIndex(index)
    }
  }

  fun saveTrackLyrics(trackId: String, lyrics: String) {
    viewModelScope.launch {
      settingsStore.saveTrackLyrics(trackId, lyrics)
      showBanner("Letra local guardada")
    }
  }

  fun toggleShuffle() = playbackController.toggleShuffle()

  fun cycleRepeatMode() = playbackController.cycleRepeatMode()

  fun setSleepTimerMinutes(minutes: Int) {
    playbackController.setSleepTimerMinutes(minutes)
    showBanner(
      if (minutes > 0) "Temporizador programado a $minutes min" else "Temporizador cancelado"
    )
  }

  fun clearPlaybackError() = playbackController.clearError()

  fun toggleFavorite(track: Track) {
    viewModelScope.launch { repository.toggleFavorite(track) }
  }

  fun createPlaylist(name: String, initialTrackId: String? = null) {
    viewModelScope.launch {
      repository.createPlaylist(name, initialTrackId)
      showBanner("Lista \"$name\" creada")
    }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch {
      if (selectedPlaylistId.value == playlistId) selectedPlaylistId.value = null
      repository.deletePlaylist(playlistId)
      showBanner("Lista eliminada")
    }
  }

  fun addTrackToPlaylist(playlistId: Long, trackId: String) {
    viewModelScope.launch {
      repository.addTrackToPlaylist(playlistId, trackId)
      showBanner("Pista agregada a la lista")
    }
  }

  fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
    viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
  }

  fun saveTagEdit(
    trackId: String,
    title: String,
    artist: String,
    album: String,
    genre: String,
    bpm: Int,
  ) {
    viewModelScope.launch {
      repository.saveTrackTagOverride(trackId, title, artist, album, genre, bpm)
      showBanner("Detalles guardados")
    }
  }

  fun updateTrackCustomArtwork(track: Track, sourceUri: Uri) {
    viewModelScope.launch {
      val savedUri = repository.saveTrackCustomArtwork(track, sourceUri)
      if (savedUri != null) {
        showBanner("Portada actualizada")
      } else {
        showBanner("No se pudo cargar la imagen seleccionada")
      }
    }
  }

  fun clearTrackCustomArtwork(track: Track) {
    viewModelScope.launch {
      repository.clearTrackCustomArtwork(track)
      showBanner("Portada original restaurada")
    }
  }

  fun addStreamStation(name: String, url: String, genre: String) {
    viewModelScope.launch {
      repository.addStreamStation(name, url, genre)
      showBanner("Emisora agregada a Radio")
    }
  }

  fun deleteStreamStation(trackId: String) {
    viewModelScope.launch {
      repository.deleteStreamStation(trackId)
      showBanner("Emisora eliminada")
    }
  }

  // DSP & Settings
  fun bindAudioSessionId(rawSessionId: Int) {
    dspController.updateAudioSessionId(rawSessionId)
  }

  private suspend fun persistCurrentDeviceProfile(updatedSettings: DspSettings) {
    if (isRestoringDeviceProfile) return
    val activeDevice = audioOutputManager.activeDevice.value
    settingsStore.saveDeviceAcousticProfile(activeDevice, updatedSettings)
    settingsStore.touchLocalBackupTimestamp()
    audioOutputManager.markAutoProfileActive(true)
    scheduleBackgroundCloudSync(delayMs = 3_000L)
  }

  fun setDspEnabled(enabled: Boolean) {
    dspController.setDspEnabled(enabled)
    val updated = uiState.value.dspSettings.copy(dspEnabled = enabled)
    viewModelScope.launch {
      settingsStore.setDspEnabled(enabled)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setEqEnabled(enabled: Boolean) {
    dspController.setEqEnabled(enabled)
    val updated = uiState.value.dspSettings.copy(eqEnabled = enabled)
    viewModelScope.launch {
      settingsStore.setEqEnabled(enabled)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setBassBoostEnabled(enabled: Boolean) {
    dspController.setBassBoostEnabled(enabled)
    val updated = uiState.value.dspSettings.copy(bassBoostEnabled = enabled)
    viewModelScope.launch {
      settingsStore.setBassBoostEnabled(enabled)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun resetEqToFlat() {
    val flat = DspPresets.findById(DspPresets.ID_FLAT) ?: return
    selectEqPreset(flat.toEqPreset())
  }

  fun selectEqPreset(preset: EqPreset) {
    val currentDsp = uiState.value.dspSettings
    val profile = DspPresets.findById(preset.id)
    if (profile != null) {
      dspController.applyPresetProfile(profile)
      val updated =
        currentDsp.copy(
          dspEnabled = true,
          eqEnabled = true,
          activePresetId = profile.id,
          bandLevelsMb = profile.toEqPreset().bandLevelsMb,
          bassBoostEnabled = profile.bassBoostEnabled,
          bassBoostStrength = profile.bassBoostStrength,
          spatialSurroundEnabled = profile.spatialEnabled,
          spatialStrength = profile.spatialStrength,
        )
      viewModelScope.launch {
        settingsStore.applyPresetProfile(profile)
        persistCurrentDeviceProfile(updated)
      }
    } else {
      val updated =
        currentDsp.copy(
          dspEnabled = true,
          eqEnabled = true,
          activePresetId = preset.id,
          bandLevelsMb = preset.bandLevelsMb,
        )
      dspController.applySettings(updated)
      viewModelScope.launch {
        settingsStore.updateEqPreset(preset.id, preset.bandLevelsMb)
        persistCurrentDeviceProfile(updated)
      }
    }
  }

  fun updateEqBand(index: Int, millibels: Int) {
    dspController.updateSingleBandMillibels(index, millibels)
    val currentDsp = uiState.value.dspSettings
    val updatedBands =
      currentDsp.bandLevelsMb.toMutableList().apply {
        if (index in indices) this[index] = millibels.coerceIn(-1200, 1200)
      }
    val updated = currentDsp.copy(activePresetId = "manual", bandLevelsMb = updatedBands)
    viewModelScope.launch {
      settingsStore.updateBandLevel(index, millibels)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setPreAmpDb(preAmpDb: Float) {
    val clean = if (preAmpDb.isFinite()) preAmpDb.coerceIn(-12.0f, 6.0f) else 0.0f
    val currentDsp = uiState.value.dspSettings
    dspController.setPreAmpParams(clean, currentDsp.autoPreAmpEnabled)
    val updated = currentDsp.copy(preAmpDb = clean)
    viewModelScope.launch {
      settingsStore.setPreAmpDb(clean)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setAutoPreAmpEnabled(enabled: Boolean) {
    val currentDsp = uiState.value.dspSettings
    dspController.setPreAmpParams(currentDsp.preAmpDb, enabled)
    val updated = currentDsp.copy(autoPreAmpEnabled = enabled)
    viewModelScope.launch {
      settingsStore.setAutoPreAmpEnabled(enabled)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun saveCustomEqPreset(name: String) {
    val currentBands = uiState.value.dspSettings.bandLevelsMb
    viewModelScope.launch {
      val id = repository.saveCustomEqPreset(name, currentBands)
      settingsStore.updateEqPreset(id, currentBands)
      showBanner("Preset \"$name\" guardado")
    }
  }

  fun deleteCustomEqPreset(presetId: String) {
    viewModelScope.launch {
      repository.deleteCustomEqPreset(presetId)
      showBanner("Preset personalizado eliminado")
    }
  }

  fun setBassBoost(strength: Int) {
    val clean = strength.coerceIn(0, 1000)
    val enableBass = if (clean > 0) true else uiState.value.dspSettings.bassBoostEnabled
    val updated =
      uiState.value.dspSettings.copy(
        bassBoostEnabled = enableBass,
        bassBoostStrength = clean,
      )
    dspController.applySettings(updated)
    viewModelScope.launch {
      settingsStore.setBassBoost(clean)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setSpatialSurround(enabled: Boolean) {
    dspController.setVirtualizerEnabled(enabled)
    val updated = uiState.value.dspSettings.copy(spatialSurroundEnabled = enabled)
    viewModelScope.launch {
      settingsStore.setSpatialSurround(enabled)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setSpatialStrength(strength: Int) {
    val clean = strength.coerceIn(0, 1000)
    dspController.setVirtualizerStrength(clean)
    val updated = uiState.value.dspSettings.copy(spatialStrength = clean)
    viewModelScope.launch {
      settingsStore.setSpatialStrength(clean)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setSpatialMode(mode: SpatialMode) {
    dspController.setSpatialMode(mode)
    val updated = uiState.value.dspSettings.copy(spatialMode = mode)
    viewModelScope.launch {
      settingsStore.setSpatialMode(mode)
      persistCurrentDeviceProfile(updated)
    }
  }

  fun setCrossfadeSeconds(seconds: Int) {
    viewModelScope.launch { settingsStore.setCrossfadeSeconds(seconds) }
  }

  fun setGaplessEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setGaplessEnabled(enabled) }
  }

  fun setOfflineMode(enabled: Boolean) {
    offlineModeState.value = enabled
    directStreamingStore.onOfflineModeChanged(enabled)
    viewModelScope.launch {
      settingsStore.setOfflineMode(enabled)
      val tracksMap = buildMap<String, Track> {
        putAll(streamingTrackCache.value)
        directStreamingStore.streamingState.value.tracks.forEach { put(it.id, it) }
        uiState.value.tracks.forEach { put(it.id, it) }
      }
      playbackController.stopPlaybackIfStreamWhenOffline(tracksMap, enabled)
      showBanner(
        if (enabled) "Modo sin conexión activado" else "Modo sin conexión desactivado"
      )
    }
  }

  fun setWinampSkin(skin: WinampSkin) {
    viewModelScope.launch { settingsStore.setWinampSkin(skin) }
  }

  fun setVisualizerMode(mode: VisualizerMode) {
    viewModelScope.launch { settingsStore.setVisualizerMode(mode) }
  }

  fun setStaticVisualMode(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setStaticVisualMode(enabled) }
  }

  fun setHasSeenWelcomeOnboarding(seen: Boolean) {
    viewModelScope.launch { settingsStore.setHasSeenWelcomeOnboarding(seen) }
  }

  fun setInvertHorizontalSwipe(inverted: Boolean) {
    viewModelScope.launch { settingsStore.setInvertHorizontalSwipe(inverted) }
  }

  fun setFloatingBubbleEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsStore.setFloatingBubbleEnabled(enabled) }
  }

  // Viernes Smart DJ
  fun selectViernesMood(mood: ViernesMood) {
    selectedViernesMood.value = mood
  }

  fun startViernesMix(mood: ViernesMood) {
    selectedViernesMood.value = mood
    val mix =
      ViernesDjEngine.buildSmartQueue(
        mood = mood,
        allTracks = uiState.value.tracks,
        offlineModeEnabled = uiState.value.dspSettings.offlineModeEnabled,
      )
    if (mix.tracks.isEmpty()) {
      showBanner("No hay pistas disponibles para la sesión de Viernes")
      return
    }
    viewModelScope.launch {
      if (uiState.value.dspSettings.crossfadeSeconds == 0) {
        settingsStore.setCrossfadeSeconds(4)
      }
      playbackSourceLabel.value = "Sesión Viernes · ${mood.title}"
      playbackController.playQueue(mix.tracks, 0)
      showBanner("Sesión Viernes iniciada · ${mood.title}")
    }
  }

  // Perfil de usuario opcional (Local-First + Google Sign-In + Cloud Firestore)
  fun signInProfile(name: String, email: String, provider: String = "local") {
    val cleanName = name.trim()
    val cleanEmail = email.trim()
    if (cleanName.isEmpty() || cleanEmail.isEmpty()) return
    viewModelScope.launch {
      settingsStore.signInUser(cleanName, cleanEmail, provider)
      showBanner("Sesión iniciada como $cleanName")
    }
  }

  fun signInWithGoogle(activityContext: Context) {
    viewModelScope.launch {
      cloudSyncStatusState.value = CloudSyncStatus.SYNCING
      cloudSyncErrorState.value = null
      val result = googleAuthManager.signInWithGoogle(activityContext)
      result
        .onSuccess { profile ->
          settingsStore.signInUser(
            name = profile.userName,
            email = profile.userEmail,
            provider = "google",
            uid = profile.uid,
            photoUrl = profile.photoUrl,
          )
          showBanner("Sesión iniciada con Google como ${profile.userName}")
          performCloudSyncInternal(explicitUserAction = false)
        }
        .onFailure { err ->
          cloudSyncStatusState.value = CloudSyncStatus.GUEST
          val msg = err.message ?: "No se pudo iniciar sesión con Google."
          cloudSyncErrorState.value = msg
          showBanner(msg)
        }
    }
  }

  fun setAiPersonalizationEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsStore.setAiPersonalizationEnabled(enabled)
      scheduleBackgroundCloudSync(delayMs = 1_500L)
    }
  }

  fun syncCloudBackupNow() {
    viewModelScope.launch {
      performCloudSyncInternal(explicitUserAction = true)
    }
  }

  fun signOutProfile() {
    viewModelScope.launch {
      cloudSyncJob?.cancel()
      googleAuthManager.signOut(getApplication())
      settingsStore.signOutUser()
      cloudSyncStatusState.value = CloudSyncStatus.GUEST
      cloudSyncErrorState.value = null
      showBanner("Sesión cerrada · Modo invitado activo")
    }
  }

  private fun scheduleBackgroundCloudSync(delayMs: Long = 2_000L) {
    cloudSyncJob?.cancel()
    cloudSyncJob =
      viewModelScope.launch {
        delay(delayMs)
        val profile = settingsStore.userProfile.first()
        if (profile.isSignedIn && profile.uid.isNotBlank()) {
          performCloudSyncInternal(explicitUserAction = false)
        }
      }
  }

  private suspend fun buildLocalCloudBackupSnapshot(profile: UserProfile): UserCloudBackup {
    val state = uiState.value
    val dsp = settingsStore.dspSettings.first()
    val staticVisual = settingsStore.staticVisualMode.first()
    val aiPersonalization = settingsStore.aiPersonalizationEnabled.first()
    val recentSearches = settingsStore.recentAudiusSearches.first()
    val favoriteIds = repository.favoriteTrackIds.first().toList()
    val playlists = state.playlists.map(CloudPlaylistRef::fromSummary)
    val localUpdatedAt = settingsStore.localBackupUpdatedAt.first().takeIf { it > 0L } ?: System.currentTimeMillis()
    return UserCloudBackup(
      uid = profile.uid,
      displayName = profile.userName,
      updatedAt = localUpdatedAt,
      audio = CloudAudioSnapshot.fromDspSettings(dsp),
      library =
        CloudLibrarySnapshot(
          favoriteTrackIds = favoriteIds,
          playlists = playlists,
        ),
      uiPreferences =
        CloudUiPreferencesSnapshot(
          staticVisualMode = staticVisual,
          aiPersonalizationEnabled = aiPersonalization,
        ),
      recentAudiusSearches = recentSearches,
    )
  }

  private suspend fun performCloudSyncInternal(explicitUserAction: Boolean) {
    val profile = settingsStore.userProfile.first()
    if (!profile.isSignedIn || profile.uid.isBlank()) {
      cloudSyncStatusState.value = CloudSyncStatus.GUEST
      if (explicitUserAction) {
        showBanner("Inicia sesión con Google para sincronizar tu respaldo.")
      }
      return
    }
    if (offlineModeState.value) {
      cloudSyncStatusState.value = CloudSyncStatus.OFFLINE
      if (explicitUserAction) {
        showBanner("Modo sin conexión activo · Tus datos siguen guardados localmente.")
      }
      return
    }

    cloudSyncStatusState.value = CloudSyncStatus.SYNCING
    cloudSyncErrorState.value = null
    val localSnapshot = buildLocalCloudBackupSnapshot(profile)
    when (val outcome = cloudSyncRepository.syncUserBackup(localSnapshot)) {
      is CloudSyncOutcome.RestoredFromCloud -> {
        settingsStore.applyCloudBackupSnapshot(outcome.backup)
        settingsStore.setLastCloudSyncAt(outcome.syncedAtMs)
        cloudSyncStatusState.value = CloudSyncStatus.SYNCED
        if (explicitUserAction) {
          showBanner("Respaldo restaurado desde Cloud Firestore")
        }
      }
      is CloudSyncOutcome.UploadedToCloud -> {
        settingsStore.setLastCloudSyncAt(outcome.syncedAtMs)
        cloudSyncStatusState.value = CloudSyncStatus.SYNCED
        if (explicitUserAction) {
          showBanner("Respaldo sincronizado en la nube")
        }
      }
      is CloudSyncOutcome.Offline -> {
        cloudSyncStatusState.value = CloudSyncStatus.OFFLINE
        cloudSyncErrorState.value = outcome.reason
        if (explicitUserAction) showBanner(outcome.reason)
      }
      is CloudSyncOutcome.Unavailable -> {
        cloudSyncStatusState.value = CloudSyncStatus.IDLE
        cloudSyncErrorState.value = outcome.reason
        if (explicitUserAction) showBanner(outcome.reason)
      }
      is CloudSyncOutcome.Error -> {
        cloudSyncStatusState.value = CloudSyncStatus.ERROR
        cloudSyncErrorState.value = outcome.message
        if (explicitUserAction) showBanner(outcome.message)
      }
    }
  }

  // Gestión de Gemini API Key (BYOK en DataStore > BuildConfig)
  fun saveUserGeminiApiKey(apiKey: String) {
    val clean = apiKey.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      settingsStore.saveUserGeminiApiKey(clean)
      viernesAiState.update { it.copy(errorMessage = null, errorSuggestsSettings = false) }
      showBanner("Gemini API Key guardada")
    }
  }

  fun clearUserGeminiApiKey() {
    viewModelScope.launch {
      settingsStore.clearUserGeminiApiKey()
      showBanner("Clave personalizada de Gemini eliminada")
    }
  }

  fun clearViernesAiFeedback() {
    viernesAiState.value = ViernesAiUiState()
  }

  /**
   * Envía un comando de texto o voz a Viernes AI mediante Interactions API
   * (`gemini-4-hydrogen` con timeout corto -> fallback automático a `gemini-3.5-flash-lite`)
   * y ejecuta las herramientas solicitadas sobre ProAudioDspEngine, Audius y la cola local.
   */
  fun submitViernesAiCommand(rawPrompt: String) {
    submitViernesAiCommand(
      rawPrompt = rawPrompt,
      policy = GeminiExecutionPolicy.FastWithFallback(),
    )
  }

  /**
   * Opción explícita para tareas largas o análisis profundos sin fallback silencioso
   * (`gemini-4-hydrogen` o `gemini-4-neon` con timeout extendido).
   */
  fun submitViernesLongTaskCommand(
    rawPrompt: String,
    model: GeminiLongTaskModel = GeminiLongTaskModel.NEON,
  ) {
    submitViernesAiCommand(
      rawPrompt = rawPrompt,
      policy = GeminiExecutionPolicy.LongTask(model = model),
    )
  }

  fun submitViernesAiCommand(
    rawPrompt: String,
    policy: GeminiExecutionPolicy,
  ) {
    val cleanPrompt = rawPrompt.trim()
    if (cleanPrompt.isEmpty()) return

    viernesAiJob?.cancel()
    viernesAiJob =
      viewModelScope.launch {
        // Carril local instantáneo (0 llamadas a Gemini / 0 tokens / sin requerir API key)
        val routeDecision = viernesHybridRouter.classify(cleanPrompt)
        if (routeDecision is ViernesRouteDecision.LocalInstant) {
          executeLocalInstantLane(decision = routeDecision, originalPrompt = cleanPrompt)
          return@launch
        }

        val storedUserKey = settingsStore.userGeminiApiKey.first()
        val (resolvedKey, _) =
          SettingsDataStore.resolveGeminiApiKey(
            userKey = storedUserKey,
            buildConfigKey = if (BuildConfig.DEBUG) BuildConfig.GEMINI_API_KEY else null,
            allowBuildConfigFallback = BuildConfig.DEBUG,
            proxyBaseUrl = BuildConfig.GEMINI_PROXY_BASE_URL,
          )

        if (resolvedKey == null && !geminiAgentService.isProxyBackend) {
          viernesAiState.value =
            ViernesAiUiState(
              isProcessing = false,
              lastPrompt = cleanPrompt,
              errorMessage = "Configura tu Gemini API Key en Ajustes para usar Viernes AI.",
              errorSuggestsSettings = true,
            )
          return@launch
        }

        viernesAiState.update {
          it.copy(
            isProcessing = true,
            lastPrompt = cleanPrompt,
            errorMessage = null,
            errorSuggestsSettings = false,
          )
        }

        val stateSnapshot = uiState.value
        val currentTrack = stateSnapshot.playback.currentTrack
        val liveTelemetry = dspTelemetry.value
        val outputDevice = stateSnapshot.audioOutputDevice
        val playbackSourceType =
          when {
            currentTrack == null -> "Sin reproducción activa"
            currentTrack.id.startsWith("audius_") -> "Audius Streaming (320 kbps)"
            currentTrack.source == TrackSource.STREAM -> "Radio / Stream"
            else -> "Biblioteca Local"
          }
        val localHints =
          stateSnapshot.tracks
            .filter { it.source != TrackSource.STREAM }
            .take(35)
            .map { track ->
              LocalTrackHint(
                id = track.id,
                title = track.title,
                artist = track.artist,
                genre = track.genre,
              )
            }

        // Inyectar contexto de perfil SOLO si el usuario tiene sesión iniciada y activó "Personalización de IA"
        val userPersonalization =
          if (stateSnapshot.userProfile.isSignedIn && stateSnapshot.cloudSync.aiPersonalizationEnabled) {
            val presetLabel =
              stateSnapshot.eqPresets
                .firstOrNull { it.id == stateSnapshot.dspSettings.activePresetId }
                ?.name
                ?: stateSnapshot.dspSettings.activePresetId
            GeminiUserPersonalizationContext(
              shortName = stateSnapshot.userProfile.shortFirstName,
              preferredEqPreset = "$presetLabel (${stateSnapshot.dspSettings.spatialMode.label})",
              recentAudiusSearches = stateSnapshot.recentAudiusSearches,
            )
          } else {
            null
          }

        val agentContext =
          GeminiAudioAgentContext(
            currentTrackTitle = currentTrack?.title,
            currentTrackArtist = currentTrack?.artist,
            currentTrackGenre = currentTrack?.genre,
            currentBandsDb = stateSnapshot.dspSettings.bandLevelsMb.map { it / 100f },
            bassBoostStrength = stateSnapshot.dspSettings.bassBoostStrength,
            spatialEnabled = stateSnapshot.dspSettings.spatialSurroundEnabled,
            offlineModeEnabled = stateSnapshot.dspSettings.offlineModeEnabled,
            localCatalogSample = localHints,
            outputDeviceCategory = outputDevice.category.label,
            outputDeviceName = outputDevice.deviceName,
            playbackSourceType = playbackSourceType,
            preAmpDb = stateSnapshot.dspSettings.preAmpDb,
            autoPreAmpEnabled = stateSnapshot.dspSettings.autoPreAmpEnabled,
            limiterActive = liveTelemetry.isLimiterActive,
            gainReductionDb = liveTelemetry.gainReductionDb,
            userPersonalization = userPersonalization,
          )

        val responseResult =
          geminiAgentService.sendCommand(
            apiKey = resolvedKey,
            userPrompt = cleanPrompt,
            context = agentContext,
            policy = policy,
          )

        responseResult
          .onSuccess { agentResponse ->
            val executedActions = mutableListOf<ViernesAiActionResult>()
            val toolNotices = mutableListOf<String>()

            for (toolCall in agentResponse.toolCalls) {
              when (toolCall) {
                is GeminiToolCall.SetEqualizer10Bands -> {
                  executedActions.add(executeSetEqualizerTool(toolCall))
                }
                is GeminiToolCall.SearchAndPlayAudius -> {
                  val (action, notice) = executeSearchAudiusTool(toolCall)
                  if (action != null) executedActions.add(action)
                  if (notice != null) toolNotices.add(notice)
                }
                is GeminiToolCall.BuildHybridSession -> {
                  val (action, notice) = executeBuildHybridSessionTool(toolCall)
                  if (action != null) executedActions.add(action)
                  if (notice != null) toolNotices.add(notice)
                }
              }
            }

            val messageText =
              buildString {
                if (!agentResponse.textReply.isNullOrBlank()) {
                  append(agentResponse.textReply)
                } else if (executedActions.isNotEmpty()) {
                  append(summarizeExecutedActions(executedActions))
                }
                if (toolNotices.isNotEmpty()) {
                  if (isNotEmpty()) append("\n")
                  append(toolNotices.joinToString(" "))
                }
              }.takeIf { it.isNotBlank() }

            viernesAiState.value =
              ViernesAiUiState(
                isProcessing = false,
                lastPrompt = cleanPrompt,
                assistantMessage =
                  messageText ?: "Listo. Dime si deseas ajustar otra banda o cambiar de ambiente.",
                actions = executedActions,
                errorMessage =
                  if (executedActions.isEmpty() && toolNotices.isNotEmpty() && agentResponse.textReply.isNullOrBlank()) {
                    toolNotices.joinToString(" ")
                  } else {
                    null
                  },
                errorSuggestsSettings = false,
              )
          }
          .onFailure { err ->
            val agentErr = err as? GeminiAgentException
            viernesAiState.value =
              ViernesAiUiState(
                isProcessing = false,
                lastPrompt = cleanPrompt,
                errorMessage =
                  agentErr?.message
                    ?: err.message
                    ?: "No se pudo completar la petición con Viernes AI.",
                errorSuggestsSettings = agentErr?.suggestsSettings == true,
              )
          }
      }
  }

  private suspend fun executeSetEqualizerTool(
    call: GeminiToolCall.SetEqualizer10Bands,
  ): ViernesAiActionResult.EqualizerApplied {
    val cleanGainsDb = List(10) { idx -> call.gainsDb.getOrElse(idx) { 0f }.coerceIn(-12.0f, 12.0f) }
    val bandLevelsMb = cleanGainsDb.map { (it * 100f).roundToInt().coerceIn(-1200, 1200) }
    val currentDsp = uiState.value.dspSettings
    val targetBass =
      if (call.enableBassBoost) currentDsp.bassBoostStrength.coerceAtLeast(620) else 0
    val targetPreAmp = call.preAmpDb?.coerceIn(-12.0f, 6.0f) ?: currentDsp.preAmpDb

    // Guardar automáticamente como preset personalizado en Sonido (Room) + aplicar en vivo al DSP
    val savedPresetId = repository.saveCustomEqPreset(call.presetName, bandLevelsMb)
    val updatedSettings =
      currentDsp.copy(
        dspEnabled = true,
        eqEnabled = true,
        activePresetId = savedPresetId,
        bandLevelsMb = bandLevelsMb,
        preAmpDb = targetPreAmp,
        bassBoostEnabled = call.enableBassBoost,
        bassBoostStrength = targetBass,
        spatialSurroundEnabled = call.enableThx360,
      )
    dspController.applySettings(updatedSettings)
    playbackController.applyDspSettings(updatedSettings)
    settingsStore.applyAiEqualizerConfig(
      presetId = savedPresetId,
      bandLevelsMb = bandLevelsMb,
      bassBoostStrength = targetBass,
      spatialSurroundEnabled = call.enableThx360,
      preAmpDb = call.preAmpDb,
    )
    persistCurrentDeviceProfile(updatedSettings)
    showBanner("Viernes AI aplicó y guardó \"${call.presetName}\"")

    return ViernesAiActionResult.EqualizerApplied(
      presetName = call.presetName,
      bandGainsDb = cleanGainsDb,
      bassBoostEnabled = call.enableBassBoost,
      thx360Enabled = call.enableThx360,
    )
  }

  private suspend fun executeSearchAudiusTool(
    call: GeminiToolCall.SearchAndPlayAudius,
  ): Pair<ViernesAiActionResult.AudiusLoaded?, String?> {
    if (offlineModeState.value) {
      return null to "El modo sin red está activo; vuelve en línea para buscar en Audius."
    }
    settingsStore.recordRecentAudiusSearch(call.query)
    scheduleBackgroundCloudSync(delayMs = 3_000L)

    val result = audiusRepository.searchTracks(call.query)
    return result.fold(
      onSuccess = { tracks ->
        if (tracks.isNotEmpty()) {
          // Mantener separado el flujo directo de Biblioteca → Streaming:
          // Viernes AI cachea y reproduce su propia búsqueda sin sobrescribir la pestaña directa.
          streamingTrackCache.update { current ->
            buildMap {
              putAll(current)
              tracks.forEach { put(it.id, it) }
            }
          }
          if (call.autoPlayFirst) {
            playTrackFromList(
              track = tracks.first(),
              list = tracks,
              sourceLabel = "Viernes AI · Audius",
            )
          }
          showBanner("Viernes AI · Audius: ${tracks.size} pistas para \"${call.query}\"")
          ViernesAiActionResult.AudiusLoaded(
            query = call.query,
            trackCount = tracks.size,
            topTitles = tracks.take(3).map { "${it.title} · ${it.artist}" },
            autoPlayed = call.autoPlayFirst,
          ) to null
        } else {
          null to "No se encontraron pistas en Audius para \"${call.query}\"."
        }
      },
      onFailure = { err ->
        null to (err.message ?: "No se pudo consultar Audius en este momento.")
      },
    )
  }

  private suspend fun executeBuildHybridSessionTool(
    call: GeminiToolCall.BuildHybridSession,
  ): Pair<ViernesAiActionResult.HybridSessionBuilt?, String?> {
    val state = uiState.value
    val localPool = state.tracks.filter { it.source != TrackSource.STREAM }
    val localById = localPool.associateBy { it.id }

    val matchedLocal =
      call.localTrackIds.mapNotNull { localById[it] }.distinctBy { it.id }.toMutableList()
    if (matchedLocal.size < 2 && localPool.isNotEmpty()) {
      for (candidate in localPool) {
        if (matchedLocal.size >= 4) break
        if (matchedLocal.none { it.id == candidate.id }) {
          matchedLocal.add(candidate)
        }
      }
    }

    var notice: String? = null
    val audiusTracks =
      if (offlineModeState.value) {
        notice = "Modo sin red activo: se armó la sesión solo con pistas locales."
        emptyList()
      } else {
        audiusRepository.searchTracks(call.audiusSearchQuery).fold(
          onSuccess = { it.take(6) },
          onFailure = { err ->
            notice = err.message ?: "No se pudieron añadir pistas de Audius; se usó catálogo local."
            emptyList()
          },
        )
      }

    if (audiusTracks.isNotEmpty()) {
      // Cachear únicamente en streamingTrackCache para la cola híbrida sin alterar el flujo directo.
      streamingTrackCache.update { current ->
        buildMap {
          putAll(current)
          audiusTracks.forEach { put(it.id, it) }
        }
      }
    }

    // Intercalar pistas locales y streaming de Audius en una cola continua
    val hybridQueue = buildList {
      val maxLen = maxOf(matchedLocal.size, audiusTracks.size)
      for (i in 0 until maxLen) {
        matchedLocal.getOrNull(i)?.let { add(it) }
        audiusTracks.getOrNull(i)?.let { add(it) }
      }
    }

    if (hybridQueue.isEmpty()) {
      return null to (notice ?: "No hay pistas locales ni de Audius disponibles para mezclar.")
    }

    if (state.dspSettings.crossfadeSeconds == 0) {
      settingsStore.setCrossfadeSeconds(4)
    }
    playbackSourceLabel.value = "Viernes AI · ${call.moodDescription}"
    playbackController.playQueue(hybridQueue, 0)
    showBanner("Sesión híbrida lista · ${hybridQueue.size} pistas")

    return ViernesAiActionResult.HybridSessionBuilt(
      moodDescription = call.moodDescription,
      localCount = matchedLocal.size,
      audiusCount = audiusTracks.size,
      totalCount = hybridQueue.size,
    ) to notice
  }

  private suspend fun executeLocalInstantLane(
    decision: ViernesRouteDecision.LocalInstant,
    originalPrompt: String,
  ) {
    val preset = decision.preset
    val stateSnapshot = uiState.value
    val isOffline = offlineModeState.value

    viernesAiState.update {
      it.copy(
        isProcessing = true,
        lastPrompt = originalPrompt,
        errorMessage = null,
        errorSuggestsSettings = false,
      )
    }

    // 1. Modo DJ: usa el motor local ViernesDjEngine (0 llamadas a Gemini)
    if (preset.isDjMode) {
      val djMix =
        ViernesDjEngine.buildSmartQueue(
          mood = preset.preferredMood,
          allTracks = stateSnapshot.tracks,
          offlineModeEnabled = isOffline,
        )
      if (djMix.tracks.isNotEmpty()) {
        if (stateSnapshot.dspSettings.crossfadeSeconds == 0) {
          settingsStore.setCrossfadeSeconds(4)
        }
        selectedViernesMood.value = preset.preferredMood
        playbackSourceLabel.value = "Viernes Local · ${preset.displayName}"
        playbackController.playQueue(djMix.tracks, 0)
        showBanner("Modo DJ instantáneo · ${djMix.tracks.size} pistas")
        viernesAiState.value =
          ViernesAiUiState(
            isProcessing = false,
            lastPrompt = originalPrompt,
            assistantMessage =
              "Modo DJ activado al instante (0 tokens) con ${djMix.tracks.size} pistas de tu biblioteca y transición suave.",
            actions =
              listOf(
                ViernesAiActionResult.LocalLaneExecuted(
                  presetName = preset.displayName,
                  sourceLabel = "Biblioteca Local",
                  trackCount = djMix.tracks.size,
                  topTitles = djMix.tracks.take(3).map { "${it.title} · ${it.artist}" },
                )
              ),
          )
        return
      }
    }

    // 2. Coincidencia directa en biblioteca local (0 red / 0 Gemini)
    val localMatches =
      viernesHybridRouter.findMatchingLocalTracks(
        preset = preset,
        allTracks = stateSnapshot.tracks,
        offlineModeEnabled = isOffline,
      )
    if (localMatches.isNotEmpty()) {
      playTrackFromList(
        track = localMatches.first(),
        list = localMatches,
        sourceLabel = "Viernes Local · ${preset.displayName}",
      )
      showBanner("Carril local · ${preset.displayName} (${localMatches.size} pistas)")
      viernesAiState.value =
        ViernesAiUiState(
          isProcessing = false,
          lastPrompt = originalPrompt,
          assistantMessage =
            "Reproduciendo ${preset.displayName} desde tu biblioteca local al instante (0 llamadas a Gemini).",
          actions =
            listOf(
              ViernesAiActionResult.LocalLaneExecuted(
                presetName = preset.displayName,
                sourceLabel = "Biblioteca Local",
                trackCount = localMatches.size,
                topTitles = localMatches.take(3).map { "${it.title} · ${it.artist}" },
              )
            ),
        )
      return
    }

    // 3. Sin pistas locales coincidentes: búsqueda directa en DirectAudiusStreamingStore (sin Gemini)
    if (isOffline) {
      viernesAiState.value =
        ViernesAiUiState(
          isProcessing = false,
          lastPrompt = originalPrompt,
          assistantMessage = null,
          errorMessage =
            "No hay pistas locales de ${preset.displayName} y el modo sin conexión está activo.",
          errorSuggestsSettings = false,
        )
      return
    }

    directStreamingStore.onSearchQueryChange(preset.audiusQuery)
    directStreamingStore.submitSearchNow()

    val directResultState =
      withTimeoutOrNull(8_000L) {
        directStreamingStore.streamingState.first { streamState ->
          !streamState.isLoading && streamState.activeQuery == preset.audiusQuery
        }
      }

    val audiusTracks = directResultState?.tracks.orEmpty()
    if (audiusTracks.isNotEmpty()) {
      playTrackFromList(
        track = audiusTracks.first(),
        list = audiusTracks,
        sourceLabel = "Viernes Local · ${preset.displayName}",
      )
      showBanner("Carril local · ${preset.displayName} en Audius (${audiusTracks.size} pistas)")
      viernesAiState.value =
        ViernesAiUiState(
          isProcessing = false,
          lastPrompt = originalPrompt,
          assistantMessage =
            "Búsqueda directa de ${preset.displayName} en Audius sin usar Gemini (0 tokens).",
          actions =
            listOf(
              ViernesAiActionResult.LocalLaneExecuted(
                presetName = preset.displayName,
                sourceLabel = "Audius Directo",
                trackCount = audiusTracks.size,
                topTitles = audiusTracks.take(3).map { "${it.title} · ${it.artist}" },
              )
            ),
        )
    } else {
      val errText =
        directResultState?.errorMessage
          ?: "No se encontraron pistas directas de ${preset.displayName} en Audius."
      viernesAiState.value =
        ViernesAiUiState(
          isProcessing = false,
          lastPrompt = originalPrompt,
          errorMessage = errText,
          errorSuggestsSettings = false,
        )
    }
  }

  private fun summarizeExecutedActions(actions: List<ViernesAiActionResult>): String =
    actions.joinToString(" ") { action ->
      when (action) {
        is ViernesAiActionResult.EqualizerApplied ->
          "Perfil \"${action.presetName}\" calibrado y guardado en las 10 bandas."
        is ViernesAiActionResult.AudiusLoaded ->
          if (action.autoPlayed) {
            "Reproduciendo ${action.trackCount} pistas de Audius para \"${action.query}\"."
          } else {
            "Cargué ${action.trackCount} pistas de Audius para \"${action.query}\"."
          }
        is ViernesAiActionResult.HybridSessionBuilt ->
          "Sesión \"${action.moodDescription}\" iniciada (${action.localCount} locales + ${action.audiusCount} de Audius)."
        is ViernesAiActionResult.LocalLaneExecuted ->
          "${action.presetName} listo desde ${action.sourceLabel} (${action.trackCount} pistas, 0 tokens)."
      }
    }

  fun clearBanner() {
    statusMessage.update { null }
  }

  private fun showBanner(message: String) {
    statusMessage.value = message
  }

  override fun onCleared() {
    directStreamingStore.clear()
    audioOutputManager.stop()
    playbackController.disconnect()
    super.onCleared()
  }
}

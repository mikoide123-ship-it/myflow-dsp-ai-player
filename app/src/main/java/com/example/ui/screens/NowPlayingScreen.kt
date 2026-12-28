package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.audio.DspTelemetryState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.ViernesMood
import com.example.ui.ProMusicUiState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AudioQualityBottomSheet
import com.example.ui.components.GeminiLiveDot
import com.example.ui.components.HiFi3DDialStage
import com.example.ui.components.LyricsBottomSheet
import com.example.ui.components.MyFlowEdgeSidePanel
import com.example.ui.components.NanoBananaAmbientLayer
import com.example.ui.components.NanoBananaAssetSlotRegistry
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.ReactiveWaveVisualizer
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SyncedLyricsView
import com.example.ui.components.TagEditorDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.components.ViernesQuickBottomSheet
import com.example.ui.components.VolumeGestureHudOverlay
import com.example.ui.components.VolumeGestureHudState
import com.example.ui.components.formatDurationMs
import com.example.ui.components.nowPlayingStageGestures
import com.example.ui.components.obsidianContourShimmer
import com.example.ui.components.rememberAdaptiveTrackPalette
import com.example.ui.components.rememberAudioReactiveSignal
import com.example.ui.components.resolveMonolithCoverStyle
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueBorder
import com.example.ui.theme.GeminiBlueBorderSubtle
import com.example.ui.theme.GeminiBlueGlow
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkDockIcon
import com.example.ui.theme.InkNavInactive
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.ObsidianGlassSurface
import com.example.ui.theme.PlayerTimerStyle
import com.example.ui.theme.TitaniumAccent
import java.util.Locale
import kotlinx.coroutines.delay

private enum class NowPlayingViewMode {
  COVER,
  DIAL,
  LYRICS,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingScreen(
  uiState: ProMusicUiState,
  dspTelemetry: DspTelemetryState = DspTelemetryState(),
  onCollapse: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onPlayQueueIndex: (Int) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleFavorite: (Track) -> Unit,
  onSetSleepTimerMinutes: (Int) -> Unit,
  onSaveTagEdit: (String, String, String, String, String, Int) -> Unit,
  onAddTrackToPlaylist: (Long, String) -> Unit,
  onCreatePlaylistWithTrack: (String, String) -> Unit,
  onSaveTrackLyrics: (String, String) -> Unit,
  onStartViernesMix: (ViernesMood) -> Unit,
  onOpenStudio: () -> Unit,
  onOpenViernes: () -> Unit,
  onOpenPlaylists: () -> Unit = onCollapse,
  onOpenSettings: () -> Unit = {},
  onOpenViernesAiOverlay: (() -> Unit)? = null,
  onUpdateTrackArtwork: (Track, Uri) -> Unit = { _, _ -> },
  onClearTrackArtwork: (Track) -> Unit = {},
  onSetDspEnabled: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  val track = uiState.playback.currentTrack ?: uiState.tracks.firstOrNull()
  val staticVisualMode = uiState.staticVisualMode
  val dynamicVisualsActive = !staticVisualMode && uiState.playback.isPlaying
  val coverStyle = resolveMonolithCoverStyle(track)
  val adaptivePalette by rememberAdaptiveTrackPalette(track)
  val nanoBananaAssets = remember(coverStyle) { NanoBananaAssetSlotRegistry.resolve(coverStyle) }

  val artworkPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null && track != null) {
        onUpdateTrackArtwork(track, uri)
      }
    }

  var viewMode by remember { mutableStateOf(NowPlayingViewMode.DIAL) }
  var optionsMenuExpanded by remember { mutableStateOf(false) }

  var showQualitySheet by remember { mutableStateOf(false) }
  var showViernesQuickSheet by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }
  var showLyricsEditorSheet by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showTagEditor by remember { mutableStateOf(false) }
  var showAddToPlaylistDialog by remember { mutableStateOf(false) }
  var volumeHudState by remember { mutableStateOf(VolumeGestureHudState()) }

  var isDraggingSlider by remember { mutableStateOf(false) }
  var dragPositionMs by remember { mutableFloatStateOf(0f) }

  // Animación spring sutil para el botón de Favorito
  var heartBounceTrigger by remember { mutableStateOf(false) }
  val heartScale by
    animateFloatAsState(
      targetValue = if (heartBounceTrigger && !staticVisualMode) 1.24f else 1.0f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 550f),
      label = "heart_bounce",
    )
  LaunchedEffect(heartBounceTrigger) {
    if (heartBounceTrigger) {
      delay(160L)
      heartBounceTrigger = false
    }
  }

  // Escala animada de portada (en modo estático permanece fija en 1.0f sin bucles)
  val animatedCoverScale by
    animateFloatAsState(
      targetValue = if (staticVisualMode || uiState.playback.isPlaying) 1.0f else 0.92f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 240f),
      label = "cover_play_scale",
    )
  val coverScale = if (staticVisualMode) 1.0f else animatedCoverScale

  // Señal audiorítmica compartida con cancelación estricta por modo estático, pausa y ciclo de vida STARTED
  val reactiveSignal =
    rememberAudioReactiveSignal(
      isPlaying = uiState.playback.isPlaying,
      rmsLeft = dspTelemetry.rmsLeft,
      rmsRight = dspTelemetry.rmsRight,
      peakEnergy = dspTelemetry.peakEnergy,
      bpm = track?.bpm ?: 118,
      staticVisualMode = staticVisualMode,
    )

  // Brochas pre-asignadas para halos de portada y borde (cero asignaciones por frame)
  val adaptiveCoverHaloBrush =
    remember(adaptivePalette.cacheKey) {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to adaptivePalette.secondary.copy(alpha = 0.55f),
            0.52f to adaptivePalette.primary.copy(alpha = 0.25f),
            0.80f to TitaniumAccent.copy(alpha = 0.12f),
            1.0f to Color.Transparent,
          )
      )
    }
  val coverRimBorderBrush =
    remember {
      Brush.verticalGradient(listOf(GeminiBlueLight.copy(alpha = 0.72f), TitaniumAccent.copy(alpha = 0.45f)))
    }
  val badgeDotHaloBrush =
    remember {
      Brush.radialGradient(colors = listOf(GeminiBlue.copy(alpha = 0.24f), Color.Transparent))
    }

  // Compresión táctil del botón central Play/Pause
  val playInteractionSource = remember { MutableInteractionSource() }
  val isPlayPressed by playInteractionSource.collectIsPressedAsState()
  val playButtonScale by
    animateFloatAsState(
      targetValue = if (isPlayPressed) 0.93f else 1.0f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 600f),
      label = "play_press_scale",
    )

  val totalDuration = uiState.playback.durationMs.coerceAtLeast(1L)
  val currentPos = if (isDraggingSlider) dragPositionMs.toLong() else uiState.playback.positionMs
  val isLiveStream = track?.source == TrackSource.STREAM
  val progressFraction =
    if (isLiveStream) 1f else (currentPos.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)

  val isSoundCustomActive =
    uiState.dspSettings.dspEnabled &&
      (uiState.dspSettings.spatialSurroundEnabled ||
        (uiState.dspSettings.bassBoostEnabled && uiState.dspSettings.bassBoostStrength > 0) ||
        (uiState.dspSettings.eqEnabled && uiState.dspSettings.bandLevelsMb.any { it != 0 }))

  val activePreset =
    uiState.eqPresets.firstOrNull { it.id == uiState.dspSettings.activePresetId }
  val activeProfileName =
    when {
      !uiState.dspSettings.dspEnabled -> "DSP Bypass"
      activePreset != null -> cleanPresetDisplayName(activePreset)
      uiState.dspSettings.activePresetId == "manual" -> "Personalizado"
      else -> "Flat"
    }

  val artistAndAlbum =
    when {
      track == null -> "MyFlow"
      !isLiveStream && track.album.isNotBlank() -> "${track.artist} · ${track.album}"
      else -> track.artist
    }

  val techBadgeLabel =
    buildString {
      if (isLiveStream) {
        append("En vivo")
      } else {
        val fmt = track?.formatLabel?.takeIf { it.isNotBlank() } ?: activeProfileName
        append(fmt)
        val srKhz =
          when {
            dspTelemetry.sampleRateHz > 0 -> dspTelemetry.sampleRateHz / 1000
            (track?.sampleRateHz ?: 0) > 0 -> (track?.sampleRateHz ?: 0) / 1000
            else -> 0
          }
        if (srKhz > 0) append(" · $srKhz kHz")
      }
      if (uiState.dspSettings.dspEnabled && uiState.dspSettings.spatialSurroundEnabled) {
        append(" · ${uiState.dspSettings.spatialMode.label}")
      }
    }

  val dspStatusLine =
    if (!uiState.dspSettings.dspEnabled) {
      "DSP en Bypass · Directo"
    } else {
      val preAmp = String.format(Locale.US, "%.1f", uiState.dspSettings.preAmpDb)
      val limiter = if (dspTelemetry.isLimiterActive) "Limitando" else "Soft-Knee OK"
      "Pre-Amp $preAmp dB · $limiter"
    }

  Box(modifier = modifier.fillMaxSize().background(MonolithBlack)) {
    // Malla 3D "Ola" desacoplada + humo volumétrico local con modo Estático/Dinámico y color adaptativo
    NanoBananaAmbientLayer(
      coverStyle = coverStyle,
      isPlaying = uiState.playback.isPlaying,
      staticVisualMode = staticVisualMode,
      reactiveSignal = reactiveSignal,
      assets = nanoBananaAssets,
      adaptivePalette = adaptivePalette,
      modifier = Modifier.fillMaxSize(),
    )

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 500.dp).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // 1. ENCABEZADO MINIMALISTA HI-FI
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onCollapse,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_collapse_button"),
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(ObsidianGlassSurface.copy(alpha = 0.82f))
                  .border(0.75.dp, GeminiBlueBorderSubtle, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Colapsar reproductor",
                tint = InkPrimary,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          Column(
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = "REPRODUCIENDO DESDE",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 10.sp,
              letterSpacing = 1.2.sp,
              color = InkSectionLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = uiState.playbackSourceLabel,
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.sp,
              color = InkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box {
            IconButton(
              onClick = { optionsMenuExpanded = true },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("player_options_button"),
            ) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(ObsidianGlassSurface.copy(alpha = 0.82f))
                    .border(0.75.dp, GeminiBlueBorderSubtle, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = "Más opciones",
                  tint = InkPrimary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }

            DropdownMenu(
              expanded = optionsMenuExpanded,
              onDismissRequest = { optionsMenuExpanded = false },
              containerColor = MonolithSurfaceActive,
            ) {
                val sleepSec = uiState.playback.sleepTimerRemainingSec
                DropdownMenuItem(
                  text = {
                    Text(
                      text =
                        if (sleepSec != null && sleepSec > 0)
                          "Temporizador (${sleepSec / 60}:${String.format("%02d", sleepSec % 60)})"
                        else "Temporizador de apagado",
                      color = InkPrimary,
                    )
                  },
                  leadingIcon = {
                    Icon(
                      Icons.Filled.Timer,
                      contentDescription = null,
                      tint = if (sleepSec != null && sleepSec > 0) InkPrimary else TitaniumAccent,
                    )
                  },
                  onClick = {
                    optionsMenuExpanded = false
                    showSleepTimerDialog = true
                  },
                )
                if (track != null) {
                  DropdownMenuItem(
                    text = { Text("Cambiar portada", color = InkPrimary) },
                    leadingIcon = {
                      Icon(Icons.Filled.Image, contentDescription = null, tint = GeminiBlueLight)
                    },
                    onClick = {
                      optionsMenuExpanded = false
                      artworkPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    modifier = Modifier.testTag("menu_change_artwork"),
                  )
                  DropdownMenuItem(
                    text = { Text("Editar detalles", color = InkPrimary) },
                    leadingIcon = {
                      Icon(Icons.Filled.Edit, contentDescription = null, tint = InkSecondary)
                    },
                    onClick = {
                      optionsMenuExpanded = false
                      showTagEditor = true
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Agregar a lista", color = InkPrimary) },
                    leadingIcon = {
                      Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null,
                        tint = TitaniumAccent,
                      )
                    },
                    onClick = {
                      optionsMenuExpanded = false
                      showAddToPlaylistDialog = true
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Editar letra", color = InkPrimary) },
                    leadingIcon = {
                      Icon(Icons.Filled.Lyrics, contentDescription = null, tint = InkSecondary)
                    },
                    onClick = {
                      optionsMenuExpanded = false
                      showLyricsEditorSheet = true
                    },
                  )
                }
              }
            }
          }

        // 1b. Píldora segmentada centrada: Portada | Dial | Letras
        Box(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(ObsidianGlassSurface.copy(alpha = 0.86f))
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            TopViewPillOption(
              label = "Portada",
              selected = viewMode == NowPlayingViewMode.COVER,
              onClick = { viewMode = NowPlayingViewMode.COVER },
              testTag = "pill_mode_cover",
            )
            TopViewPillOption(
              label = "Dial",
              selected = viewMode == NowPlayingViewMode.DIAL,
              onClick = { viewMode = NowPlayingViewMode.DIAL },
              testTag = "pill_mode_dial",
            )
            TopViewPillOption(
              label = "Letras",
              selected = viewMode == NowPlayingViewMode.LYRICS,
              onClick = { viewMode = NowPlayingViewMode.LYRICS },
              testTag = "pill_mode_lyrics",
            )
          }
        }

        // 2. ZONA CENTRAL ELÁSTICA — Dial Hi-Fi 3D ↔ Portada ↔ Letras Sincronizadas
        AnimatedContent(
          targetState = viewMode,
          transitionSpec = {
            (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith
              (fadeOut(tween(200)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200)))
          },
          label = "now_playing_center_mode",
          modifier = Modifier.fillMaxWidth().weight(1f),
        ) { mode ->
          when (mode) {
            NowPlayingViewMode.DIAL -> {
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .nowPlayingStageGestures(
                      invertHorizontalSwipe = uiState.invertHorizontalSwipe,
                      enabled = true,
                      onSkipNext = onSkipNext,
                      onSkipPrevious = onSkipPrevious,
                      onSwipeUpOpenQueue = { showQueueSheet = true },
                      onSwipeDownOpenPlaylists = onOpenPlaylists,
                      onVolumeHudChanged = { volumeHudState = it },
                    )
                    .testTag("now_playing_gesture_stage"),
                contentAlignment = Alignment.Center,
              ) {
                HiFi3DDialStage(
                  trackTitle = track?.title ?: "Selecciona una pista",
                  artistAlbumLabel = artistAndAlbum,
                  techBadgeLabel = techBadgeLabel,
                  dspStatusLine = dspStatusLine,
                  progress = progressFraction,
                  isPlaying = uiState.playback.isPlaying,
                  staticVisualMode = staticVisualMode,
                  adaptivePalette = adaptivePalette,
                  reactiveSignal = reactiveSignal,
                  onOpenQualitySheet = { showQualitySheet = true },
                  modifier = Modifier.fillMaxWidth(0.98f),
                )
              }
            }

            NowPlayingViewMode.COVER -> {
              Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .weight(1f)
                      .nowPlayingStageGestures(
                        invertHorizontalSwipe = uiState.invertHorizontalSwipe,
                        enabled = true,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSwipeUpOpenQueue = { showQueueSheet = true },
                        onSwipeDownOpenPlaylists = onOpenPlaylists,
                        onVolumeHudChanged = { volumeHudState = it },
                      )
                      .testTag("now_playing_gesture_stage"),
                  contentAlignment = Alignment.Center,
                ) {
                  // Halo ambiental adaptativo suave derivado de la portada
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.98f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                          val presence = reactiveSignal.presenceState.value
                          val energy = reactiveSignal.energyState.value
                          alpha = (presence * (0.08f + 0.14f * energy)).coerceIn(0f, 0.22f)
                          val haloScale = 0.98f + 0.07f * (presence * energy)
                          scaleX = haloScale
                          scaleY = haloScale
                        }
                        .background(
                          brush = adaptiveCoverHaloBrush,
                          shape = CircleShape,
                        )
                  )

                  // Portada cuadrada (aspectRatio 1f) con Rim Light Azul Gemini
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.86f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                          scaleX = coverScale
                          scaleY = coverScale
                        },
                    contentAlignment = Alignment.Center,
                  ) {
                    TrackArtwork(
                      track = track,
                      size = 340.dp,
                      cornerRadius = 20.dp,
                      shadowElevation = 18.dp,
                      staticVisualMode = staticVisualMode,
                      nanoBananaOverlayResId = nanoBananaAssets.lightDepthLayerResId,
                      modifier =
                        Modifier.fillMaxSize()
                          .shadow(
                            elevation = 20.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = Color.Black,
                            spotColor = Color.Black,
                          ),
                    )
                    // 2. Rim Light monocromático (0.08f -> 0.24f) + contorno shimmer solo reproduciendo en modo dinámico
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .obsidianContourShimmer(
                            cornerRadius = 20.dp,
                            intensity = if (dynamicVisualsActive) 0.72f else 0f,
                            enabled = dynamicVisualsActive,
                          )
                          .graphicsLayer {
                            val pulse =
                              reactiveSignal.presenceState.value * reactiveSignal.energyState.value
                            alpha = (0.08f + 0.16f * pulse).coerceIn(0.08f, 0.24f)
                          }
                          .border(
                            width = 0.75.dp,
                            brush = coverRimBorderBrush,
                            shape = RoundedCornerShape(20.dp),
                          )
                    )

                    // 3. Acceso directo discreto para cambiar portada desde la galería del dispositivo
                    if (track != null) {
                      Row(
                        modifier =
                          Modifier.align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xB8090B10))
                            .border(
                              width = 0.75.dp,
                              color = Color.White.copy(alpha = 0.22f),
                              shape = RoundedCornerShape(50),
                            )
                            .clickable {
                              artworkPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                              )
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("now_playing_change_artwork_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Image,
                          contentDescription = null,
                          tint = GeminiBlueLight,
                          modifier = Modifier.size(13.dp),
                        )
                        Text(
                          text = "Cambiar portada",
                          fontFamily = FontFamily.SansSerif,
                          fontWeight = FontWeight.Medium,
                          fontSize = 11.sp,
                          color = InkPrimary,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. Visualizador de onda monocromático (36.dp) entre portada y título
                ReactiveWaveVisualizer(
                  isPlaying = uiState.playback.isPlaying,
                  bpm = track?.bpm ?: 118,
                  spatialSurroundEnabled = uiState.dspSettings.spatialSurroundEnabled,
                  bassBoostStrength = uiState.dspSettings.bassBoostStrength,
                  bandLevelsMb = uiState.dspSettings.bandLevelsMb,
                  rmsLeft = dspTelemetry.rmsLeft,
                  rmsRight = dspTelemetry.rmsRight,
                  peakEnergy = dspTelemetry.peakEnergy,
                  height = 36.dp,
                  reactiveSignal = reactiveSignal,
                  staticVisualMode = staticVisualMode,
                  modifier = Modifier.fillMaxWidth().testTag("reactive_wave_visualizer"),
                )
              }
            }

            NowPlayingViewMode.LYRICS -> {
              SyncedLyricsView(
                track = track,
                savedLyrics = track?.let { uiState.localLyrics[it.id] },
                positionMs = currentPos,
                durationMs = totalDuration,
                isPlaying = uiState.playback.isPlaying,
                spatialSurroundEnabled = uiState.dspSettings.spatialSurroundEnabled,
                bassBoostStrength = uiState.dspSettings.bassBoostStrength,
                bandLevelsMb = uiState.dspSettings.bandLevelsMb,
                dspTelemetry = dspTelemetry,
                staticVisualMode = staticVisualMode,
                onSeekTo = onSeekTo,
                onEditLocalLyrics = { if (track != null) showLyricsEditorSheet = true },
                modifier = Modifier.fillMaxSize().padding(top = 6.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. METADATOS + FAVORITO + PÍLDORA SUTIL DE PERFIL DE SONIDO
        if (viewMode == NowPlayingViewMode.COVER) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(
              modifier = Modifier.weight(1f).padding(end = 8.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = track?.title ?: "Selecciona una pista",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.5).sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                  if (dynamicVisualsActive) Modifier.fillMaxWidth().basicMarquee()
                  else Modifier.fillMaxWidth(),
              )
              val artistAndAlbum =
                when {
                  track == null -> "MyFlow"
                  !isLiveStream && track.album.isNotBlank() -> "${track.artist} · ${track.album}"
                  else -> track.artist
                }
              Text(
                text = artistAndAlbum,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("player_artist_album"),
              )
            }

            IconButton(
              onClick = {
                track?.let {
                  heartBounceTrigger = true
                  onToggleFavorite(it)
                }
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .scale(heartScale)
                  .testTag("player_fav_button"),
            ) {
              Icon(
                imageVector =
                  if (track?.isFavorite == true) Icons.Filled.Favorite
                  else Icons.Filled.FavoriteBorder,
                contentDescription =
                  if (track?.isFavorite == true) "Quitar de favoritos" else "Agregar a favoritos",
                tint = if (track?.isFavorite == true) GeminiBlueLight else InkNavInactive,
                modifier = Modifier.size(25.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Píldora arquitectónica limpia ("Perfil de sonido") + comparador instantáneo A/B DSP vs Bypass
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier =
                Modifier.weight(1f, fill = false)
                  .clip(RoundedCornerShape(8.dp))
                  .background(ObsidianGlassSurface)
                  .border(0.75.dp, GeminiBlueBorderSubtle, RoundedCornerShape(8.dp))
                  .clickable { showQualitySheet = true }
                  .padding(horizontal = 10.dp, vertical = 5.dp)
                  .testTag("player_ultrahd_badge"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier = Modifier.size(14.dp),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier.size(14.dp)
                      .graphicsLayer {
                        val pulse =
                          reactiveSignal.presenceState.value * reactiveSignal.energyState.value
                        val haloScale = 0.90f + 0.35f * pulse
                        scaleX = haloScale
                        scaleY = haloScale
                      }
                      .background(
                        brush = badgeDotHaloBrush,
                        shape = CircleShape,
                      )
                )
                Box(
                  modifier =
                    Modifier.size(5.dp)
                      .graphicsLayer {
                        val pulse =
                          reactiveSignal.presenceState.value * reactiveSignal.energyState.value
                        val dotScale = 1.0f + 0.35f * pulse
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = (0.72f + 0.28f * pulse).coerceIn(0.72f, 1.0f)
                      }
                      .clip(CircleShape)
                      .background(GeminiBlueLight)
                )
              }
              Text(
                text =
                  buildString {
                    append(if (isLiveStream) "En vivo" else activeProfileName)
                    if (uiState.dspSettings.dspEnabled && uiState.dspSettings.spatialSurroundEnabled) {
                      append(" · ${uiState.dspSettings.spatialMode.label}")
                    }
                  },
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Spacer(modifier = Modifier.widthIn(min = 8.dp))

            DspAbComparePill(
              dspEnabled = uiState.dspSettings.dspEnabled,
              spatialLabel =
                if (uiState.dspSettings.spatialSurroundEnabled) uiState.dspSettings.spatialMode.label
                else null,
              onToggle = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSetDspEnabled(!uiState.dspSettings.dspEnabled)
              },
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
        } else {
          Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DspAbComparePill(
              dspEnabled = uiState.dspSettings.dspEnabled,
              spatialLabel =
                if (uiState.dspSettings.spatialSurroundEnabled) uiState.dspSettings.spatialMode.label
                else null,
              onToggle = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSetDspEnabled(!uiState.dspSettings.dspEnabled)
              },
            )
          }
        }

        // 4. SCRUBBER DE PRECISIÓN + CONTADOR MONOSPACE (único uso de Monospace en la app)
        PrecisionScrubber(
          progress =
            if (isLiveStream) 1f
            else (currentPos.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f),
          enabled = !isLiveStream,
          onValueChange = { frac ->
            if (!isLiveStream) {
              isDraggingSlider = true
              dragPositionMs = frac * totalDuration
            }
          },
          onValueChangeFinished = {
            if (!isLiveStream) {
              onSeekTo(dragPositionMs.toLong())
              isDraggingSlider = false
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = if (isLiveStream) "En vivo" else formatDurationMs(currentPos),
            style = PlayerTimerStyle,
            color = InkSecondary,
          )
          Text(
            text = if (isLiveStream) "Radio" else formatDurationMs(totalDuration),
            style = PlayerTimerStyle,
            color = InkSecondary,
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 5. CONTROLES PRINCIPALES DE TRANSPORTE (Obsidian Hi-Fi + Azul Gemini)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(
              onClick = onToggleShuffle,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("shuffle_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = "Modo aleatorio",
                tint = if (uiState.playback.shuffleEnabled) GeminiBlueLight else InkNavInactive,
                modifier = Modifier.size(20.dp),
              )
            }
            Box(
              modifier =
                Modifier.size(4.dp)
                  .clip(CircleShape)
                  .background(
                    if (uiState.playback.shuffleEnabled) GeminiBlue else Color.Transparent
                  )
            )
          }

          IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_button"),
          ) {
            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(CircleShape)
                  .background(ObsidianGlassSurface.copy(alpha = 0.86f))
                  .border(0.75.dp, MonolithHairline, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "Pista anterior",
                tint = InkPrimary,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          // Botón Play / Pause protagonista: disco oscuro Hi-Fi con aro luminoso Azul Gemini
          val playRingColor =
            if (uiState.playback.isPlaying) GeminiBlue else IvoryAccent.copy(alpha = 0.42f)
          val playIconTint = if (uiState.playback.isPlaying) GeminiBlueLight else IvoryAccent
          Box(
            modifier =
              Modifier.size(66.dp)
                .scale(playButtonScale)
                .shadow(
                  elevation = if (uiState.playback.isPlaying) 18.dp else 8.dp,
                  shape = CircleShape,
                  ambientColor = if (uiState.playback.isPlaying) GeminiBlue else Color.Black,
                  spotColor = if (uiState.playback.isPlaying) GeminiBlue else Color.Black,
                )
                .clip(CircleShape)
                .background(
                  Brush.radialGradient(
                    colors = listOf(Color(0xFF1A2233), ObsidianGlassSurface)
                  )
                )
                .border(2.dp, playRingColor, CircleShape)
                .clickable(
                  interactionSource = playInteractionSource,
                  indication = null,
                  onClick = onTogglePlayPause,
                )
                .testTag("play_pause_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector =
                if (uiState.playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = if (uiState.playback.isPlaying) "Pausar" else "Reproducir",
              tint = playIconTint,
              modifier = Modifier.size(32.dp),
            )
          }

          IconButton(
            onClick = onSkipNext,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("next_button"),
          ) {
            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(CircleShape)
                  .background(ObsidianGlassSurface.copy(alpha = 0.86f))
                  .border(0.75.dp, MonolithHairline, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Siguiente pista",
                tint = InkPrimary,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          val repeatActive = uiState.playback.repeatMode != Player.REPEAT_MODE_OFF
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(
              onClick = onCycleRepeat,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("repeat_button"),
            ) {
              Icon(
                imageVector =
                  if (uiState.playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne
                  else Icons.Filled.Repeat,
                contentDescription = "Modo repetir",
                tint = if (repeatActive) GeminiBlueLight else InkNavInactive,
                modifier = Modifier.size(20.dp),
              )
            }
            Box(
              modifier =
                Modifier.size(4.dp)
                  .clip(CircleShape)
                  .background(if (repeatActive) GeminiBlue else Color.Transparent)
            )
          }

          if (viewMode != NowPlayingViewMode.COVER) {
            IconButton(
              onClick = {
                track?.let {
                  heartBounceTrigger = true
                  onToggleFavorite(it)
                }
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .scale(heartScale)
                  .testTag("player_fav_button"),
            ) {
              Icon(
                imageVector =
                  if (track?.isFavorite == true) Icons.Filled.Favorite
                  else Icons.Filled.FavoriteBorder,
                contentDescription =
                  if (track?.isFavorite == true) "Quitar de favoritos" else "Agregar a favoritos",
                tint = if (track?.isFavorite == true) GeminiBlueLight else InkNavInactive,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 6. DOCK INFERIOR FLOTANTE (#0B0B0E, esquinas 22.dp, destello fino en Azul Gemini)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(bottom = 8.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(ObsidianGlassSurface.copy(alpha = 0.90f))
              .border(0.75.dp, GeminiBlueBorderSubtle, RoundedCornerShape(22.dp))
              .obsidianContourShimmer(
                cornerRadius = 22.dp,
                intensity = if (dynamicVisualsActive) 0.90f else 0f,
                enabled = dynamicVisualsActive,
              )
              .padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DockUtilityItem(
            icon = Icons.Filled.Lyrics,
            label = "Letras",
            active = viewMode == NowPlayingViewMode.LYRICS,
            showDot = false,
            onClick = {
              viewMode =
                if (viewMode == NowPlayingViewMode.LYRICS) NowPlayingViewMode.DIAL
                else NowPlayingViewMode.LYRICS
            },
            testTag = "player_lyrics_button",
          )
          DockUtilityItem(
            icon = Icons.Filled.GraphicEq,
            label = "DSP",
            active = false,
            showDot = isSoundCustomActive,
            onClick = onOpenStudio,
            testTag = "player_studio_button",
          )
          DockUtilityItem(
            icon = Icons.Filled.AutoAwesome,
            label = "Viernes",
            active = false,
            accentTint = GeminiBlueLight,
            showDot = uiState.playbackSourceLabel.startsWith("Sesión Viernes"),
            onClick = {
              if (onOpenViernesAiOverlay != null) {
                onOpenViernesAiOverlay()
              } else {
                showViernesQuickSheet = true
              }
            },
            testTag = "player_viernes_button",
          )
          DockUtilityItem(
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            label = "Cola",
            active = false,
            showDot = false,
            onClick = { showQueueSheet = true },
            testTag = "player_queue_button",
          )
        }
      }
    }

    // HUD vertical de volumen (solo visible durante hold ~220 ms + arrastre vertical)
    VolumeGestureHudOverlay(state = volumeHudState)

    // Panel lateral tipo Edge (in-app) acoplado al borde derecho con systemGestureExclusion()
    MyFlowEdgeSidePanel(
      onOpenPlaylists = onOpenPlaylists,
      onOpenQueue = { showQueueSheet = true },
      onOpenStudio = onOpenStudio,
      onOpenViernes = { onOpenViernesAiOverlay?.invoke() ?: onOpenViernes() },
      onOpenSettings = onOpenSettings,
    )
  }

  // HOJAS MODALES Y DIÁLOGOS
  if (showQualitySheet) {
    AudioQualityBottomSheet(
      track = track,
      dspSettings = uiState.dspSettings,
      eqPresets = uiState.eqPresets,
      dspTelemetry = dspTelemetry,
      onOpenStudio = onOpenStudio,
      onDismiss = { showQualitySheet = false },
    )
  }

  if (showViernesQuickSheet) {
    ViernesQuickBottomSheet(
      selectedMood = uiState.selectedViernesMood,
      crossfadeSeconds = uiState.dspSettings.crossfadeSeconds,
      onStartMoodMix = onStartViernesMix,
      onOpenFullViernes = onOpenViernes,
      onDismiss = { showViernesQuickSheet = false },
    )
  }

  if (showQueueSheet) {
    val activeQueue =
      if (uiState.playback.queue.isNotEmpty()) {
        uiState.playback.queue
      } else {
        uiState.tracks.filter {
          !uiState.dspSettings.offlineModeEnabled || it.source != TrackSource.STREAM
        }
      }
    QueueBottomSheet(
      queue = activeQueue,
      currentIndex = uiState.playback.currentIndex,
      isPlaying = uiState.playback.isPlaying,
      onSelectIndex = onPlayQueueIndex,
      onDismiss = { showQueueSheet = false },
    )
  }

  if (showLyricsEditorSheet && track != null) {
    LyricsBottomSheet(
      track = track,
      savedLyrics = uiState.localLyrics[track.id],
      onSaveLyrics = { text -> onSaveTrackLyrics(track.id, text) },
      onDismiss = { showLyricsEditorSheet = false },
    )
  }

  if (showSleepTimerDialog) {
    SleepTimerDialog(
      remainingSec = uiState.playback.sleepTimerRemainingSec,
      onDismiss = { showSleepTimerDialog = false },
      onSelectMinutes = onSetSleepTimerMinutes,
    )
  }

  if (showTagEditor && track != null) {
    TagEditorDialog(
      track = track,
      onDismiss = { showTagEditor = false },
      onSave = { t, a, al, g, bpm -> onSaveTagEdit(track.id, t, a, al, g, bpm) },
      onPickCustomArtwork = { uri -> onUpdateTrackArtwork(track, uri) },
      onClearCustomArtwork = { onClearTrackArtwork(track) },
    )
  }

  if (showAddToPlaylistDialog && track != null) {
    AddToPlaylistDialog(
      track = track,
      playlists = uiState.playlists,
      onDismiss = { showAddToPlaylistDialog = false },
      onSelectPlaylist = { plId -> onAddTrackToPlaylist(plId, track.id) },
      onCreateAndAdd = { name -> onCreatePlaylistWithTrack(name, track.id) },
    )
  }
}

@Composable
private fun TopViewPillOption(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val bg by
    animateColorAsState(
      targetValue = if (selected) IvoryAccent else Color.Transparent,
      animationSpec = tween(200),
      label = "pill_bg_$label",
    )
  val fg by
    animateColorAsState(
      targetValue = if (selected) MonolithBlack else InkSecondary,
      animationSpec = tween(200),
      label = "pill_fg_$label",
    )

  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(bg)
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 5.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      fontSize = 11.sp,
      color = fg,
      maxLines = 1,
    )
  }
}

@Composable
private fun DockUtilityItem(
  icon: ImageVector,
  label: String,
  active: Boolean,
  showDot: Boolean,
  onClick: () -> Unit,
  testTag: String,
  accentTint: Color? = null,
) {
  val capsuleColor by
    animateColorAsState(
      targetValue = if (active) GeminiBlue.copy(alpha = 0.16f) else Color.Transparent,
      animationSpec = tween(180),
      label = "dock_capsule_$label",
    )
  val iconTint by
    animateColorAsState(
      targetValue = if (active) GeminiBlueLight else (accentTint ?: InkDockIcon),
      animationSpec = tween(180),
      label = "dock_tint_$label",
    )
  val labelTint by
    animateColorAsState(
      targetValue = if (active) InkPrimary else InkSecondary,
      animationSpec = tween(180),
      label = "dock_label_$label",
    )

  Column(
    modifier =
      Modifier.clip(RoundedCornerShape(16.dp))
        .background(capsuleColor)
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 7.dp)
        .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Box(contentAlignment = Alignment.TopEnd) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )
      if (showDot) {
        GeminiLiveDot(dotSize = 5.dp, haloSize = 11.dp)
      }
    }
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
      fontSize = 10.sp,
      color = labelTint,
      maxLines = 1,
    )
  }
}

/**
 * Scrubber de precisión Obsidian Hi-Fi:
 * Pista ultrafina de 3.dp en reposo que crece suavemente a 5.dp en Azul Gemini luminoso al arrastrar.
 */
@Composable
private fun PrecisionScrubber(
  progress: Float,
  enabled: Boolean,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isDragging by remember { mutableStateOf(false) }
  val animatedTrackHeight by
    animateDpAsState(
      targetValue = if (isDragging) 5.dp else 3.dp,
      animationSpec = tween(150),
      label = "scrubber_height",
    )
  val thumbRadius by
    animateDpAsState(
      targetValue = if (isDragging) 7.dp else 4.8.dp,
      animationSpec = tween(150),
      label = "scrubber_thumb",
    )

  Canvas(
    modifier =
      modifier
        .height(28.dp)
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectTapGestures { offset ->
            val pad = 8.dp.toPx()
            val usable = (size.width - pad * 2).coerceAtLeast(1f)
            onValueChange(((offset.x - pad) / usable).coerceIn(0f, 1f))
            onValueChangeFinished()
          }
        }
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { isDragging = true },
            onDragEnd = {
              isDragging = false
              onValueChangeFinished()
            },
            onDragCancel = {
              isDragging = false
              onValueChangeFinished()
            },
          ) { change, _ ->
            change.consume()
            val pad = 8.dp.toPx()
            val usable = (size.width - pad * 2).coerceAtLeast(1f)
            onValueChange(((change.position.x - pad) / usable).coerceIn(0f, 1f))
          }
        }
  ) {
    val pad = 8.dp.toPx()
    val usable = (size.width - pad * 2).coerceAtLeast(1f)
    val trackH = animatedTrackHeight.toPx()
    val cy = size.height * 0.5f
    val clamped = progress.coerceIn(0f, 1f)
    val thumbX = pad + clamped * usable

    // Pista inactiva
    drawRoundRect(
      color = Color.White.copy(alpha = 0.14f),
      topLeft = Offset(pad, cy - trackH * 0.5f),
      size = Size(usable, trackH),
      cornerRadius = CornerRadius(trackH, trackH),
    )

    // Pista activa en Azul Gemini (cero asignaciones por frame)
    val activeW = (thumbX - pad).coerceAtLeast(0f)
    if (activeW > 0f) {
      drawRoundRect(
        color = if (isDragging) GeminiBlueLight else GeminiBlue,
        topLeft = Offset(pad, cy - trackH * 0.5f),
        size = Size(activeW, trackH),
        cornerRadius = CornerRadius(trackH, trackH),
      )
    }

    if (enabled) {
      drawCircle(
        color = if (isDragging) GeminiBlueGlow else GeminiBlueBorderSubtle,
        radius = (if (isDragging) 13.dp else 9.dp).toPx(),
        center = Offset(thumbX, cy),
      )
      drawCircle(
        color = GeminiBlueLight,
        radius = thumbRadius.toPx(),
        center = Offset(thumbX, cy),
      )
    }
  }
}

/**
 * Comparador instantáneo A/B (DSP activo vs Bypass plano) con feedback háptico discreto.
 */
@Composable
private fun DspAbComparePill(
  dspEnabled: Boolean,
  spatialLabel: String?,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor =
    if (dspEnabled) GeminiBlue.copy(alpha = 0.18f) else ObsidianGlassSurface.copy(alpha = 0.85f)
  val borderColor = if (dspEnabled) GeminiBlueLight.copy(alpha = 0.55f) else MonolithHairline
  val dotColor = if (dspEnabled) GeminiBlueLight else InkNavInactive
  val labelText =
    when {
      !dspEnabled -> "A/B · Bypass"
      !spatialLabel.isNullOrBlank() -> "A/B · $spatialLabel"
      else -> "A/B · DSP"
    }

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(50))
        .background(bgColor)
        .border(0.75.dp, borderColor, RoundedCornerShape(50))
        .clickable(onClick = onToggle)
        .padding(horizontal = 10.dp, vertical = 5.dp)
        .testTag("player_dsp_ab_toggle"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor)
    )
    Text(
      text = labelText,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.SemiBold,
      fontSize = 11.sp,
      letterSpacing = 0.2.sp,
      color = if (dspEnabled) InkPrimary else InkSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}


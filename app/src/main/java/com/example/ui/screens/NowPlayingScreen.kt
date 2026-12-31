package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flare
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.audio.DspTelemetryState
import com.example.model.LaserMode
import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.ViernesMood
import com.example.ui.ProMusicUiState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AudioQualityBottomSheet
import com.example.ui.components.AudioReactiveLaserBackground
import com.example.ui.components.LyricsBottomSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.ReactiveWaveVisualizer
import com.example.ui.components.RoseQuartzLiveDot
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SyncedLyricsView
import com.example.ui.components.TagEditorDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.components.ViernesQuickBottomSheet
import com.example.ui.components.extractDominantTone
import com.example.ui.components.formatDurationMs
import com.example.ui.components.obsidianContourShimmer
import com.example.ui.components.rememberAudioReactiveSignal
import com.example.ui.theme.InkDockIcon
import com.example.ui.theme.InkNavInactive
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDockSurface
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.PlayerTimerStyle
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlinx.coroutines.delay

private enum class NowPlayingViewMode {
  COVER,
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
  onToggleLaser: (Boolean) -> Unit = {},
  onSelectLaserMode: (LaserMode) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val track = uiState.playback.currentTrack ?: uiState.tracks.firstOrNull()

  var viewMode by remember { mutableStateOf(NowPlayingViewMode.COVER) }
  var optionsMenuExpanded by remember { mutableStateOf(false) }

  var showQualitySheet by remember { mutableStateOf(false) }
  var showViernesQuickSheet by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }
  var showLyricsEditorSheet by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var showTagEditor by remember { mutableStateOf(false) }
  var showAddToPlaylistDialog by remember { mutableStateOf(false) }

  var isDraggingSlider by remember { mutableStateOf(false) }
  var dragPositionMs by remember { mutableFloatStateOf(0f) }

  // Animación spring sutil para el botón de Favorito
  var heartBounceTrigger by remember { mutableStateOf(false) }
  val heartScale by
    animateFloatAsState(
      targetValue = if (heartBounceTrigger) 1.24f else 1.0f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 550f),
      label = "heart_bounce",
    )
  LaunchedEffect(heartBounceTrigger) {
    if (heartBounceTrigger) {
      delay(160L)
      heartBounceTrigger = false
    }
  }

  // Atmósfera ambiental profundamente desaturada (máximo 12% de opacidad hacia negro puro #000000)
  val fallbackGraphite = Color(0xFF1F232A)
  var rawDominantTone by remember { mutableStateOf(fallbackGraphite) }
  LaunchedEffect(track?.id, track?.artworkUri, track?.artworkResId) {
    val extracted = extractDominantTone(context, track)
    rawDominantTone =
      if (extracted.red + extracted.green + extracted.blue < 0.15f) fallbackGraphite
      else extracted
  }
  val animatedAmbientColor by
    animateColorAsState(
      targetValue = rawDominantTone,
      animationSpec = tween(durationMillis = 600),
      label = "now_playing_ambient",
    )

  // Escala animada de portada (1.0f reproduciendo, 0.92f en pausa)
  val coverScale by
    animateFloatAsState(
      targetValue = if (uiState.playback.isPlaying) 1.0f else 0.92f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 240f),
      label = "cover_play_scale",
    )

  // Señal audiorítmica compartida a 60/120 fps (attack ~60ms, release ~220ms, reposo < 300ms)
  val reactiveSignal =
    rememberAudioReactiveSignal(
      isPlaying = uiState.playback.isPlaying,
      rmsLeft = dspTelemetry.rmsLeft,
      rmsRight = dspTelemetry.rmsRight,
      peakEnergy = dspTelemetry.peakEnergy,
      bpm = track?.bpm ?: 118,
      bassEnergy = dspTelemetry.bassEnergy,
      midEnergy = dspTelemetry.midEnergy,
      trebleEnergy = dspTelemetry.trebleEnergy,
    )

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

  Box(modifier = modifier.fillMaxSize().background(MonolithBlack)) {
    // Degradado ambiental muy contenido (máx. 12% de opacidad fundido a negro puro #000000)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colorStops =
                arrayOf(
                  0.0f to animatedAmbientColor.copy(alpha = 0.12f),
                  0.36f to animatedAmbientColor.copy(alpha = 0.05f),
                  0.66f to MonolithBlack,
                  1.0f to MonolithBlack,
                )
            )
          )
    )
    // Halo radial superior tenue (8%)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(380.dp)
          .background(
            Brush.radialGradient(
              colors = listOf(animatedAmbientColor.copy(alpha = 0.08f), Color.Transparent),
              center = Offset(520f, 160f),
              radius = 860f,
            )
          )
    )

    // Láseres audiorítmicos 3D con mapeo independiente de 3 bandas (bajos, medios y agudos)
    AudioReactiveLaserBackground(
      enabled = uiState.dspSettings.laserEnabled,
      mode = uiState.dspSettings.laserMode,
      intensity = uiState.dspSettings.laserIntensity,
      isPlaying = uiState.playback.isPlaying,
      bpm = track?.bpm ?: 118,
      reactiveSignal = reactiveSignal,
      bassStrobeEnabled = uiState.dspSettings.laserBassStrobeEnabled,
      strobeIntensity =
        if (uiState.dspSettings.laserBassStrobeEnabled) uiState.dspSettings.laserStrobeIntensity
        else 0f,
      reactivitySensitivity = uiState.dspSettings.laserReactivitySensitivity,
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
        // 1. ENCABEZADO MINIMALISTA
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onCollapse,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_collapse_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.KeyboardArrowDown,
              contentDescription = "Colapsar reproductor",
              tint = InkPrimary,
              modifier = Modifier.size(28.dp),
            )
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

          // Selector píldora (Portada | Letras) + Menú de opciones
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(MonolithDockSurface)
                  .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
                  .padding(2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TopViewPillOption(
                label = "Portada",
                selected = viewMode == NowPlayingViewMode.COVER,
                onClick = { viewMode = NowPlayingViewMode.COVER },
                testTag = "pill_mode_cover",
              )
              TopViewPillOption(
                label = "Letras",
                selected = viewMode == NowPlayingViewMode.LYRICS,
                onClick = { viewMode = NowPlayingViewMode.LYRICS },
                testTag = "pill_mode_lyrics",
              )
            }

            Box {
              IconButton(
                onClick = { optionsMenuExpanded = true },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("player_options_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = "Más opciones",
                  tint = InkPrimary,
                  modifier = Modifier.size(22.dp),
                )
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
                DropdownMenuItem(
                  text = {
                    Text(
                      text =
                        if (uiState.dspSettings.laserEnabled) "Desactivar láseres"
                        else "Activar láseres",
                      color = InkPrimary,
                    )
                  },
                  leadingIcon = {
                    Icon(
                      Icons.Outlined.Flare,
                      contentDescription = null,
                      tint =
                        if (uiState.dspSettings.laserEnabled) com.example.ui.theme.GoogleBlueAccent
                        else InkSecondary,
                    )
                  },
                  onClick = {
                    optionsMenuExpanded = false
                    onToggleLaser(!uiState.dspSettings.laserEnabled)
                  },
                )
                if (uiState.dspSettings.laserEnabled) {
                  val modes = LaserMode.entries
                  val nextMode =
                    modes[(modes.indexOf(uiState.dspSettings.laserMode) + 1) % modes.size]
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = "Forma láser: ${uiState.dspSettings.laserMode.label} → ${nextMode.label}",
                        color = InkPrimary,
                      )
                    },
                    leadingIcon = {
                      Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = com.example.ui.theme.GoogleCyanAccent,
                      )
                    },
                    onClick = {
                      optionsMenuExpanded = false
                      onSelectLaserMode(nextMode)
                    },
                  )
                }
              }
            }
          }
        }

        // 2. ZONA CENTRAL ELÁSTICA — Portada + Onda Monocromática ↔ Letras Sincronizadas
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
            NowPlayingViewMode.COVER -> {
              Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Box(
                  modifier = Modifier.fillMaxWidth().weight(1f),
                  contentAlignment = Alignment.Center,
                ) {
                  // 1. Halo ambiental audiorítmico: plata titanio (#C4CCD6) + matiz cálido RoseQuartz (0.06f)
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.98f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                          val presence = reactiveSignal.presenceState.value
                          val energy = reactiveSignal.energyState.value
                          alpha = (presence * (0.03f + 0.08f * energy)).coerceIn(0f, 0.11f)
                          val haloScale = 0.98f + 0.07f * (presence * energy)
                          scaleX = haloScale
                          scaleY = haloScale
                        }
                        .background(
                          brush =
                            Brush.radialGradient(
                              colorStops =
                                arrayOf(
                                  0.0f to TitaniumAccent,
                                  0.50f to TitaniumAccent.copy(alpha = 0.56f),
                                  0.78f to TitaniumAccent.copy(alpha = 0.16f),
                                  1.0f to Color.Transparent,
                                )
                            ),
                          shape = CircleShape,
                        )
                  )
                  // Matiz cálido translúcido RoseQuartz (respira suavemente solo mientras reproduce)
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.95f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                          val presence = reactiveSignal.presenceState.value
                          val energy = reactiveSignal.energyState.value
                          alpha = (presence * (0.04f + 0.05f * energy)).coerceIn(0f, 0.09f)
                          val warmScale = 0.97f + 0.06f * (presence * energy)
                          scaleX = warmScale
                          scaleY = warmScale
                        }
                        .background(
                          brush =
                            Brush.radialGradient(
                              colorStops =
                                arrayOf(
                                  0.0f to RoseQuartz,
                                  0.58f to RoseQuartz.copy(alpha = 0.50f),
                                  1.0f to Color.Transparent,
                                )
                            ),
                          shape = CircleShape,
                        )
                  )

                  // Portada cuadrada (aspectRatio 1f) con Rim Light reactivo + destello sutil al reproducir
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
                      modifier =
                        Modifier.fillMaxSize()
                          .shadow(
                            elevation = 20.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = Color.Black,
                            spotColor = Color.Black,
                          ),
                    )
                    // 2. Rim Light monocromático (0.08f -> 0.24f) + contorno shimmer solo reproduciendo
                    Box(
                      modifier =
                        Modifier.fillMaxSize()
                          .obsidianContourShimmer(
                            cornerRadius = 20.dp,
                            intensity = if (uiState.playback.isPlaying) 0.72f else 0f,
                          )
                          .graphicsLayer {
                            val pulse =
                              reactiveSignal.presenceState.value * reactiveSignal.energyState.value
                            alpha = (0.08f + 0.16f * pulse).coerceIn(0.08f, 0.24f)
                          }
                          .border(
                            width = 0.75.dp,
                            brush =
                              Brush.verticalGradient(
                                listOf(IvoryAccent, TitaniumAccent.copy(alpha = 0.72f))
                              ),
                            shape = RoundedCornerShape(20.dp),
                          )
                    )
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
                modifier = Modifier.fillMaxWidth().basicMarquee(),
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
                tint = if (track?.isFavorite == true) RoseQuartz else InkNavInactive,
                modifier = Modifier.size(25.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Píldora arquitectónica limpia que abre la hoja "Perfil de sonido"
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .background(MonolithDockSurface)
                  .border(0.75.dp, MonolithHairline, RoundedCornerShape(8.dp))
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
                        brush =
                          Brush.radialGradient(
                            colors = listOf(RoseQuartz.copy(alpha = 0.18f), Color.Transparent)
                          ),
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
                      .background(RoseQuartz)
                )
              }
              Text(
                text =
                  buildString {
                    append(if (isLiveStream) "En vivo" else activeProfileName)
                    if (uiState.dspSettings.dspEnabled && uiState.dspSettings.spatialSurroundEnabled) {
                      append(" · THX 360°")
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
          }

          Spacer(modifier = Modifier.height(10.dp))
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

        // 5. CONTROLES PRINCIPALES DE TRANSPORTE (Monocromáticos)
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
                tint = if (uiState.playback.shuffleEnabled) InkPrimary else InkNavInactive,
                modifier = Modifier.size(21.dp),
              )
            }
            Box(
              modifier =
                Modifier.size(4.dp)
                  .clip(CircleShape)
                  .background(
                    if (uiState.playback.shuffleEnabled) IvoryAccent else Color.Transparent
                  )
            )
          }

          IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.SkipPrevious,
              contentDescription = "Pista anterior",
              tint = InkPrimary,
              modifier = Modifier.size(34.dp),
            )
          }

          // Botón Play / Pause protagonista: círculo blanco marfil 68.dp
          Box(
            modifier =
              Modifier.size(68.dp)
                .scale(playButtonScale)
                .shadow(14.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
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
              tint = MonolithBlack,
              modifier = Modifier.size(34.dp),
            )
          }

          IconButton(
            onClick = onSkipNext,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("next_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.SkipNext,
              contentDescription = "Siguiente pista",
              tint = InkPrimary,
              modifier = Modifier.size(34.dp),
            )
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
                tint = if (repeatActive) InkPrimary else InkNavInactive,
                modifier = Modifier.size(21.dp),
              )
            }
            Box(
              modifier =
                Modifier.size(4.dp)
                  .clip(CircleShape)
                  .background(if (repeatActive) IvoryAccent else Color.Transparent)
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 6. DOCK INFERIOR FLOTANTE MATE (#111318, esquinas 22.dp, destello fino en el contorno)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(bottom = 8.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(MonolithDockSurface)
              .border(0.75.dp, MonolithHairline, RoundedCornerShape(22.dp))
              .obsidianContourShimmer(
                cornerRadius = 22.dp,
                intensity = if (uiState.playback.isPlaying) 1.0f else 0.78f,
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
                if (viewMode == NowPlayingViewMode.LYRICS) NowPlayingViewMode.COVER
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
            showDot = uiState.playbackSourceLabel.startsWith("Sesión Viernes"),
            onClick = { showViernesQuickSheet = true },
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
      targetValue = if (selected) com.example.ui.theme.GoogleBlueContainer else Color.Transparent,
      animationSpec = tween(200),
      label = "pill_bg_$label",
    )
  val border by
    animateColorAsState(
      targetValue = if (selected) com.example.ui.theme.GoogleBlueBorder else Color.Transparent,
      animationSpec = tween(200),
      label = "pill_border_$label",
    )
  val fg by
    animateColorAsState(
      targetValue = if (selected) com.example.ui.theme.GoogleBlueAccent else InkSecondary,
      animationSpec = tween(200),
      label = "pill_fg_$label",
    )

  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(bg)
        .border(0.75.dp, border, RoundedCornerShape(50))
        .clickable(onClick = onClick)
        .padding(horizontal = 11.dp, vertical = 5.dp)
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
) {
  val capsuleColor by
    animateColorAsState(
      targetValue = if (active) Color.White.copy(alpha = 0.10f) else Color.Transparent,
      animationSpec = tween(180),
      label = "dock_capsule_$label",
    )
  val iconTint by
    animateColorAsState(
      targetValue = if (active) Color.White else InkDockIcon,
      animationSpec = tween(180),
      label = "dock_tint_$label",
    )
  val labelTint by
    animateColorAsState(
      targetValue = if (active) Color.White else InkSecondary,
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
        RoseQuartzLiveDot(dotSize = 5.dp, haloSize = 11.dp)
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
 * Scrubber de precisión Obsidian Monolith:
 * Pista ultrafina de 3.dp en reposo que crece suavemente a 5.dp en titanio/blanco marfil al arrastrar.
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
      targetValue = if (isDragging) 7.dp else 4.5.dp,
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
      color = Color.White.copy(alpha = 0.16f),
      topLeft = Offset(pad, cy - trackH * 0.5f),
      size = Size(usable, trackH),
      cornerRadius = CornerRadius(trackH, trackH),
    )

    // Pista activa (blanco marfil al arrastrar, titanio en reposo)
    val activeW = (thumbX - pad).coerceAtLeast(0f)
    if (activeW > 0f) {
      drawRoundRect(
        color = if (isDragging) Color.White else TitaniumAccent,
        topLeft = Offset(pad, cy - trackH * 0.5f),
        size = Size(activeW, trackH),
        cornerRadius = CornerRadius(trackH, trackH),
      )
    }

    if (enabled) {
      if (isDragging) {
        drawCircle(
          color = RoseQuartz.copy(alpha = 0.22f),
          radius = 13.dp.toPx(),
          center = Offset(thumbX, cy),
        )
      }
      drawCircle(
        color = Color.White,
        radius = thumbRadius.toPx(),
        center = Offset(thumbX, cy),
      )
    }
  }
}

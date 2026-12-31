package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.AppRoute
import com.example.model.ViernesMood
import com.example.ui.ProMusicViewModel
import com.example.ui.components.AjustesYAcercaSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.ViernesAiCommandSheet
import com.example.ui.components.ViernesAiFloatingPill
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.ViernesScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.GoogleBlueAccent
import com.example.ui.theme.GoogleBlueBorder
import com.example.ui.theme.GoogleBlueContainer
import com.example.ui.theme.InkNavInactive
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithBottomBar
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.ProMusicTheme
import com.example.ui.theme.RoseQuartz

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent { ProMusicTheme { ProMusicApp() } }
  }
}

private data class NavTabItem(
  val route: AppRoute,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
  val isSearchTab: Boolean = false,
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ProMusicApp(viewModel: ProMusicViewModel = viewModel()) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val dspTelemetry by viewModel.dspTelemetry.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  var showSettingsAboutSheet by remember { mutableStateOf(false) }
  var showViernesAiSheet by remember { mutableStateOf(false) }
  var showWelcome by remember { mutableStateOf(true) }
  var focusSearchTrigger by remember { mutableIntStateOf(0) }
  var searchTabActive by remember { mutableStateOf(false) }

  val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  val permissionsToRequest =
    remember(audioPermission) {
      buildList {
        add(audioPermission)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          add(Manifest.permission.POST_NOTIFICATIONS)
        }
      }.toTypedArray()
    }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
      val granted = results[audioPermission] == true
      viewModel.onPermissionEvaluated(granted)
    }

  LaunchedEffect(showWelcome) {
    val alreadyGranted =
      ContextCompat.checkSelfPermission(context, audioPermission) ==
        PackageManager.PERMISSION_GRANTED
    if (alreadyGranted) {
      viewModel.onPermissionEvaluated(true)
    } else if (!showWelcome) {
      viewModel.onPermissionEvaluated(false)
      permissionLauncher.launch(permissionsToRequest)
    }
  }

  LaunchedEffect(uiState.statusBannerMessage) {
    val msg = uiState.statusBannerMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearBanner()
  }

  LaunchedEffect(uiState.playback.errorMessage) {
    val err = uiState.playback.errorMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(err)
    viewModel.clearPlaybackError()
  }

  val navItems =
    listOf(
      NavTabItem(
        route = AppRoute.Library,
        label = "Inicio",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_library",
      ),
      NavTabItem(
        route = AppRoute.Library,
        label = "Buscar",
        selectedIcon = Icons.Filled.Search,
        unselectedIcon = Icons.Outlined.Search,
        testTag = "nav_search",
        isSearchTab = true,
      ),
      NavTabItem(
        route = AppRoute.Player,
        label = "Player",
        selectedIcon = Icons.Filled.PlayCircle,
        unselectedIcon = Icons.Outlined.PlayCircle,
        testTag = "nav_player",
      ),
      NavTabItem(
        route = AppRoute.Studio,
        label = "Sonido",
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_studio",
      ),
      NavTabItem(
        route = AppRoute.Viernes,
        label = "Viernes",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_viernes",
      ),
    )

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = backStackEntry?.destination
  val isOnPlayerRoute = currentDest?.hasRoute<AppRoute.Player>() == true

  fun navigateToTab(route: AppRoute, openSearch: Boolean = false) {
    searchTabActive = openSearch && route == AppRoute.Library
    if (openSearch) {
      focusSearchTrigger++
    }
    if (route == AppRoute.Player) {
      navController.navigate(AppRoute.Player) { launchSingleTop = true }
    } else {
      navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  fun isNavItemSelected(item: NavTabItem): Boolean {
    val onRoute = currentDest?.hasRoute(item.route::class) == true
    return if (item.route == AppRoute.Library) {
      onRoute && (item.isSearchTab == searchTabActive)
    } else {
      onRoute
    }
  }

  fun collapsePlayer() {
    if (!navController.popBackStack()) {
      navigateToTab(AppRoute.Library)
    }
  }

  val activeTrack = uiState.playback.currentTrack

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(MonolithBlack)
        .semantics { testTagsAsResourceId = true }
  ) {
    val isExpandedWidth = maxWidth >= 840.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (isExpandedWidth && !isOnPlayerRoute) {
        NavigationRail(
          containerColor = MonolithSurface,
          contentColor = InkPrimary,
          modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        ) {
          navItems.forEach { item ->
            val selected = isNavItemSelected(item)
            NavigationRailItem(
              selected = selected,
              onClick = { navigateToTab(item.route, openSearch = item.isSearchTab) },
              icon = {
                Icon(
                  imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                  contentDescription = item.label,
                )
              },
              label = {
                Text(
                  text = item.label,
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 11.sp,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
              },
              colors =
                NavigationRailItemDefaults.colors(
                  selectedIconColor = GoogleBlueAccent,
                  selectedTextColor = InkPrimary,
                  indicatorColor = GoogleBlueContainer,
                  unselectedIconColor = InkNavInactive,
                  unselectedTextColor = InkNavInactive,
                ),
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).fillMaxSize(),
        containerColor = MonolithBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
          SnackbarHost(
            hostState = snackbarHostState,
            modifier =
              Modifier.navigationBarsPadding()
                .padding(bottom = if (isOnPlayerRoute) 82.dp else 86.dp),
          ) { data ->
            Snackbar(
              snackbarData = data,
              containerColor = MonolithSurfaceActive,
              contentColor = InkPrimary,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.border(0.75.dp, MonolithHairline, RoundedCornerShape(12.dp)),
            )
          }
        },
      ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = AppRoute.Library,
            modifier = Modifier.fillMaxSize(),
          ) {
            composable<AppRoute.Library> {
              LibraryScreen(
                uiState = uiState,
                onRequestAudioPermission = { permissionLauncher.launch(permissionsToRequest) },
                onRefreshLibrary = viewModel::refreshLocalLibrary,
                onSearchChange = viewModel::onSearchQueryChange,
                onSearchSubmit = viewModel::onSearchSubmit,
                onSelectSourceMode = viewModel::onSelectSourceMode,
                onRetryStreaming = viewModel::retryAudiusStreaming,
                onSelectTab = viewModel::onSelectTab,
                onSelectPlaylist = viewModel::onSelectPlaylist,
                onPlayTrack = { track, list -> viewModel.playTrackFromList(track, list) },
                onToggleFavorite = viewModel::toggleFavorite,
                onCreatePlaylist = viewModel::createPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                onSaveTagEdit = viewModel::saveTagEdit,
                onAddStream = viewModel::addStreamStation,
                onDeleteStream = viewModel::deleteStreamStation,
                onToggleOfflineMode = viewModel::setOfflineMode,
                onOpenSettings = { showSettingsAboutSheet = true },
                onSignInProfile = viewModel::signInProfile,
                onSignOutProfile = viewModel::signOutProfile,
                focusSearchTrigger = focusSearchTrigger,
              )
            }

            composable<AppRoute.Player> {
              NowPlayingScreen(
                uiState = uiState,
                dspTelemetry = dspTelemetry,
                onCollapse = ::collapsePlayer,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onPlayQueueIndex = viewModel::playQueueIndex,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                onSaveTagEdit = viewModel::saveTagEdit,
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onCreatePlaylistWithTrack = { name, trackId ->
                  viewModel.createPlaylist(name, trackId)
                },
                onSaveTrackLyrics = viewModel::saveTrackLyrics,
                onStartViernesMix = viewModel::startViernesMix,
                onOpenStudio = { navigateToTab(AppRoute.Studio) },
                onOpenViernes = { navigateToTab(AppRoute.Viernes) },
                onToggleLaser = viewModel::setLaserEnabled,
                onSelectLaserMode = viewModel::setLaserMode,
              )
            }

            composable<AppRoute.Studio> {
              AudioStudioScreen(
                uiState = uiState,
                dspTelemetry = dspTelemetry,
                onSelectPreset = viewModel::selectEqPreset,
                onUpdateBand = viewModel::updateEqBand,
                onSaveCustomPreset = viewModel::saveCustomEqPreset,
                onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
                onSetBassBoost = viewModel::setBassBoost,
                onSetSpatialEnabled = viewModel::setSpatialSurround,
                onSetSpatialStrength = viewModel::setSpatialStrength,
                onSetPreAmpDb = viewModel::setPreAmpDb,
                onSetAutoPreAmpEnabled = viewModel::setAutoPreAmpEnabled,
                onSetCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                onSetGaplessEnabled = viewModel::setGaplessEnabled,
                onSetDspEnabled = viewModel::setDspEnabled,
                onSetEqEnabled = viewModel::setEqEnabled,
                onSetBassBoostEnabled = viewModel::setBassBoostEnabled,
                onResetEqToFlat = viewModel::resetEqToFlat,
              )
            }

            composable<AppRoute.Viernes> {
              ViernesScreen(
                uiState = uiState,
                onSelectMood = viewModel::selectViernesMood,
                onStartViernesMix = viewModel::startViernesMix,
                onPlayTrackFromMix = { track, list ->
                  val moodLabel =
                    when (uiState.selectedViernesMood) {
                      ViernesMood.FOCUS -> "Enfoque"
                      else -> uiState.selectedViernesMood.title
                    }
                  viewModel.playTrackFromList(
                    track = track,
                    list = list,
                    sourceLabel = "Sesión Viernes · $moodLabel",
                  )
                },
                onOpenViernesAi = { showViernesAiSheet = true },
              )
            }
          }

          // Dock inferior global: píldora Viernes AI + Mini-Player + BottomNav (oculto en Reproductor)
          androidx.compose.animation.AnimatedVisibility(
            visible = !isOnPlayerRoute,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Box(
                modifier = Modifier.fillMaxWidth().padding(end = 14.dp, bottom = 2.dp),
                contentAlignment = Alignment.CenterEnd,
              ) {
                ViernesAiFloatingPill(
                  isProcessing = uiState.viernesAi.isProcessing,
                  onClick = { showViernesAiSheet = true },
                )
              }

              AnimatedVisibility(
                visible = activeTrack != null,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(220)),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(180)),
              ) {
                activeTrack?.let { track ->
                  MiniPlayerBar(
                    track = track,
                    isPlaying = uiState.playback.isPlaying,
                    positionMs = uiState.playback.positionMs,
                    durationMs = uiState.playback.durationMs,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onOpenPlayer = { navigateToTab(AppRoute.Player) },
                  )
                }
              }

              if (!isExpandedWidth) {
                MonolithBottomNavBar(
                  items = navItems,
                  isItemSelected = ::isNavItemSelected,
                  onSelectItem = { item -> navigateToTab(item.route, openSearch = item.isSearchTab) },
                )
              }
            }
          }

          if (showViernesAiSheet) {
            ViernesAiCommandSheet(
              aiState = uiState.viernesAi,
              geminiKeyStatus = uiState.geminiKeyStatus,
              currentTrack = uiState.playback.currentTrack,
              onSubmitCommand = viewModel::submitViernesAiCommand,
              onOpenSettings = {
                showViernesAiSheet = false
                showSettingsAboutSheet = true
              },
              onDismiss = { showViernesAiSheet = false },
            )
          }

          if (showSettingsAboutSheet) {
            AjustesYAcercaSheet(
              crossfadeSeconds = uiState.dspSettings.crossfadeSeconds,
              sleepTimerRemainingSec = uiState.playback.sleepTimerRemainingSec,
              geminiKeyStatus = uiState.geminiKeyStatus,
              onSetCrossfadeSeconds = viewModel::setCrossfadeSeconds,
              onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
              onSaveGeminiApiKey = viewModel::saveUserGeminiApiKey,
              onClearGeminiApiKey = viewModel::clearUserGeminiApiKey,
              laserEnabled = uiState.dspSettings.laserEnabled,
              laserMode = uiState.dspSettings.laserMode,
              laserIntensity = uiState.dspSettings.laserIntensity,
              laserBassStrobeEnabled = uiState.dspSettings.laserBassStrobeEnabled,
              laserStrobeIntensity = uiState.dspSettings.laserStrobeIntensity,
              laserReactivitySensitivity = uiState.dspSettings.laserReactivitySensitivity,
              isPlaying = uiState.playback.isPlaying,
              onSetLaserEnabled = viewModel::setLaserEnabled,
              onSetLaserMode = viewModel::setLaserMode,
              onSetLaserIntensity = viewModel::setLaserIntensity,
              onSetLaserBassStrobeEnabled = viewModel::setLaserBassStrobeEnabled,
              onSetLaserStrobeIntensity = viewModel::setLaserStrobeIntensity,
              onSetLaserReactivitySensitivity = viewModel::setLaserReactivitySensitivity,
              onDismiss = { showSettingsAboutSheet = false },
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = showWelcome,
      enter = fadeIn(tween(240)),
      exit = fadeOut(tween(420)),
      modifier = Modifier.fillMaxSize(),
    ) {
      WelcomeScreen(onStart = { showWelcome = false })
    }
  }
}

/**
 * Barra de navegación inferior Obsidian Monolith:
 * Fondo translúcido #08090C al 94%, línea superior de 0.5.dp en blanco al 8%,
 * y color activo unificado en blanco puro #FFFFFF con indicador superior de 20.dp x 2.dp.
 */
@Composable
private fun MonolithBottomNavBar(
  items: List<NavTabItem>,
  isItemSelected: (NavTabItem) -> Boolean,
  onSelectItem: (NavTabItem) -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(MonolithBottomBar)
        .navigationBarsPadding()
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(MonolithHairline))

    Row(
      modifier = Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceAround,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      items.forEach { item ->
        val selected = isItemSelected(item)
        val iconColor by
          animateColorAsState(
            targetValue = if (selected) GoogleBlueAccent else InkNavInactive,
            animationSpec = tween(200),
            label = "bottom_nav_icon_${item.testTag}",
          )
        val labelColor by
          animateColorAsState(
            targetValue = if (selected) InkPrimary else InkNavInactive,
            animationSpec = tween(200),
            label = "bottom_nav_label_${item.testTag}",
          )
        val pillColor by
          animateColorAsState(
            targetValue = if (selected) GoogleBlueContainer else Color.Transparent,
            animationSpec = tween(200),
            label = "bottom_nav_pill_${item.testTag}",
          )
        val pillBorder by
          animateColorAsState(
            targetValue = if (selected) GoogleBlueBorder else Color.Transparent,
            animationSpec = tween(200),
            label = "bottom_nav_border_${item.testTag}",
          )

        Column(
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .testTag(item.testTag)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onSelectItem(item) },
              )
              .padding(vertical = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Box(
            modifier =
              Modifier.width(48.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(50))
                .background(pillColor)
                .border(0.75.dp, pillBorder, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
              contentDescription = item.label,
              tint = iconColor,
              modifier = Modifier.size(21.dp),
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = item.label,
            fontFamily = FontFamily.SansSerif,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

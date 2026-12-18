package com.example

import android.content.Context
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SettingsDataStore
import com.example.model.GeminiKeyStatus
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.VisualRenderMode
import com.example.ui.ProMusicUiState
import com.example.ui.components.AjustesYAcercaSheet
import com.example.ui.components.AudioReactiveSignal
import com.example.ui.components.MonolithCoverStyle
import com.example.ui.components.NanoBananaAmbientLayer
import com.example.ui.components.NanoBananaRenderBackend
import com.example.ui.components.NanoBananaVisualState
import com.example.ui.components.rememberAudioReactiveSignal
import com.example.ui.components.rememberNanoBananaVisualState
import com.example.ui.components.resolveNanoBananaRenderBackend
import com.example.ui.components.resolveVisualRenderMode
import com.example.ui.components.shouldAnimateVisuals
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.ProMusicTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class NanoBananaVisualsTest {

  @get:Rule val composeTestRule = createComposeRule()
  @get:Rule val tempFolder = TemporaryFolder()

  private class TestLifecycleOwner(initialState: Lifecycle.State = Lifecycle.State.RESUMED) :
    LifecycleOwner {
    val registry = LifecycleRegistry(this).apply { currentState = initialState }
    override val lifecycle: Lifecycle
      get() = registry
  }

  private fun hasStateDescription(expected: String): SemanticsMatcher =
    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected)

  private fun advanceFramesAndLooper(ms: Long = 160L) {
    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(ms)
    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(32L)
    ShadowLooper.idleMainLooper()
  }

  @Test
  fun `visual lifecycle and api guard rules enforce battery saving and api 33 protection`() {
    // Solo anima con modo dinámico + reproduciendo + al menos STARTED
    assertTrue(shouldAnimateVisuals(staticVisualMode = false, isPlaying = true, Lifecycle.State.STARTED))
    assertTrue(shouldAnimateVisuals(staticVisualMode = false, isPlaying = true, Lifecycle.State.RESUMED))

    // Bloqueo estricto en modo estático, pausa o background
    assertFalse(shouldAnimateVisuals(staticVisualMode = true, isPlaying = true, Lifecycle.State.RESUMED))
    assertFalse(shouldAnimateVisuals(staticVisualMode = false, isPlaying = false, Lifecycle.State.RESUMED))
    assertFalse(shouldAnimateVisuals(staticVisualMode = false, isPlaying = true, Lifecycle.State.CREATED))
    assertFalse(shouldAnimateVisuals(staticVisualMode = false, isPlaying = true, Lifecycle.State.INITIALIZED))
    assertFalse(shouldAnimateVisuals(staticVisualMode = false, isPlaying = true, Lifecycle.State.DESTROYED))

    assertEquals(VisualRenderMode.DYNAMIC, resolveVisualRenderMode(false))
    assertEquals(VisualRenderMode.STATIC, resolveVisualRenderMode(true))

    // Protección AGSL API >= 33 (TIRAMISU) con fallback Canvas/graphicsLayer para API 24..32
    assertEquals(
      NanoBananaRenderBackend.CANVAS_GRAPHICS_LAYER,
      resolveNanoBananaRenderBackend(sdkInt = Build.VERSION_CODES.N, shaderAvailable = true),
    )
    assertEquals(
      NanoBananaRenderBackend.CANVAS_GRAPHICS_LAYER,
      resolveNanoBananaRenderBackend(sdkInt = Build.VERSION_CODES.S_V2, shaderAvailable = true),
    )
    assertEquals(
      NanoBananaRenderBackend.AGSL_RUNTIME_SHADER,
      resolveNanoBananaRenderBackend(sdkInt = Build.VERSION_CODES.TIRAMISU, shaderAvailable = true),
    )
    assertEquals(
      NanoBananaRenderBackend.CANVAS_GRAPHICS_LAYER,
      resolveNanoBananaRenderBackend(sdkInt = Build.VERSION_CODES.TIRAMISU, shaderAvailable = false),
    )
  }

  @Test
  fun `settings datastore persists staticVisualMode default false and updates reactively`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storeFile = File(tempFolder.newFolder("ds_persist"), "promusic_dsp.preferences_pb")

    // 1. Verificar default false y escritura true en disco
    val scope1 = CoroutineScope(Dispatchers.IO + SupervisorJob())
    try {
      val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { storeFile })
      val store1 = SettingsDataStore(context, ds1)
      runBlocking {
        assertFalse(store1.staticVisualMode.first())
        store1.setStaticVisualMode(true)
        assertTrue(store1.staticVisualMode.first())
      }
    } finally {
      scope1.cancel()
    }

    // 2. Reabrir el mismo archivo en una nueva instancia y confirmar persistencia real
    val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
    try {
      val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { storeFile })
      val store2 = SettingsDataStore(context, ds2)
      runBlocking {
        assertTrue(store2.staticVisualMode.first())
        store2.setStaticVisualMode(false)
        assertFalse(store2.staticVisualMode.first())
      }
    } finally {
      scope2.cancel()
    }
  }

  @Test
  fun `ajustes sheet toggles static visual mode and persists value in datastore`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storeFile = File(tempFolder.newFolder("ds_sheet"), "promusic_dsp.preferences_pb")
    val dsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val dataStore = PreferenceDataStoreFactory.create(scope = dsScope, produceFile = { storeFile })
    val store = SettingsDataStore(context, dataStore)

    try {
      val staticModeUiState = mutableStateOf(false)
      composeTestRule.setContent {
        ProMusicTheme {
          AjustesYAcercaSheet(
            crossfadeSeconds = 3,
            sleepTimerRemainingSec = null,
            geminiKeyStatus = GeminiKeyStatus(),
            staticVisualMode = staticModeUiState.value,
            onSetCrossfadeSeconds = {},
            onSetSleepTimerMinutes = {},
            onSetStaticVisualMode = { enabled ->
              staticModeUiState.value = enabled
              runBlocking { store.setStaticVisualMode(enabled) }
            },
            onSaveGeminiApiKey = {},
            onClearGeminiApiKey = {},
            onDismiss = {},
          )
        }
      }
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithText("Visuales estáticos (ahorro de batería)").assertExists()
      composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").assertIsOff()

      // Activar toggle en la hoja de ajustes y verificar persistencia en DataStore
      composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").assertIsOn()
      assertTrue(runBlocking { store.staticVisualMode.first() })

      // Desactivar toggle y verificar retorno a modo dinámico (false)
      composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").assertIsOff()
      assertFalse(runBlocking { store.staticVisualMode.first() })
    } finally {
      dsScope.cancel()
    }
  }

  @Test
  fun `static mode pause and background lifecycle completely stop animation loops and resume smoothly`() {
    val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
    val isPlayingState = mutableStateOf(true)
    val staticModeState = mutableStateOf(false)

    var capturedVisualState: NanoBananaVisualState? = null
    var capturedReactiveSignal: AudioReactiveSignal? = null

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
        ProMusicTheme {
          val signal =
            rememberAudioReactiveSignal(
              isPlaying = isPlayingState.value,
              rmsLeft = 0.45f,
              rmsRight = 0.42f,
              peakEnergy = 0.65f,
              bpm = 120,
              staticVisualMode = staticModeState.value,
            )
          val visualState =
            rememberNanoBananaVisualState(
              isPlaying = isPlayingState.value,
              staticVisualMode = staticModeState.value,
              reactiveSignal = signal,
            )
          capturedReactiveSignal = signal
          capturedVisualState = visualState

          NanoBananaAmbientLayer(
            coverStyle = MonolithCoverStyle.ECLIPSE,
            isPlaying = isPlayingState.value,
            staticVisualMode = staticModeState.value,
            reactiveSignal = signal,
            visualState = visualState,
          )
        }
      }
    }

    // 1. Modo Dinámico + reproduciendo + foreground (RESUMED): animación activa avanzando frames
    advanceFramesAndLooper(160L)

    val visual = capturedVisualState!!
    val signal = capturedReactiveSignal!!
    assertTrue(visual.isAnimationActiveState.value)
    assertTrue(signal.isAnimationActiveState.value)
    assertTrue("phaseSec debería avanzar en modo dinámico", visual.phaseSecState.value > 0f)
    assertTrue("presence debería elevarse en modo dinámico", visual.presenceState.value > 0f)
    assertTrue("frameTickCount debería incrementarse", visual.frameTickCountState.value > 0)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("dinamico_activo"))

    // 2. Activar staticVisualMode = true bloquea y cancela inmediatamente el loop animado
    staticModeState.value = true
    advanceFramesAndLooper(32L)

    val ticksAtStatic = visual.frameTickCountState.value
    val phaseAtStatic = visual.phaseSecState.value
    assertFalse(visual.isAnimationActiveState.value)
    assertFalse(signal.isAnimationActiveState.value)
    assertEquals(0f, visual.presenceState.value, 0.0001f)
    assertEquals(0f, signal.presenceState.value, 0.0001f)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("estatico_detenido"))

    // Avanzar reloj: cero frames adicionales ejecutados
    advanceFramesAndLooper(400L)
    assertEquals(ticksAtStatic, visual.frameTickCountState.value)
    assertEquals(phaseAtStatic, visual.phaseSecState.value, 0.0001f)

    // 3. Desactivar modo estático pero pausar reproducción (!isPlaying): sigue bloqueado
    isPlayingState.value = false
    staticModeState.value = false
    advanceFramesAndLooper(240L)

    assertFalse(visual.isAnimationActiveState.value)
    assertFalse(signal.isAnimationActiveState.value)
    assertEquals(ticksAtStatic, visual.frameTickCountState.value)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("estatico_detenido"))

    // 4. Reanudar reproducción en foreground con modo dinámico -> reanuda suavemente desde fase guardada
    isPlayingState.value = true
    advanceFramesAndLooper(160L)

    assertTrue(visual.isAnimationActiveState.value)
    assertTrue(signal.isAnimationActiveState.value)
    assertTrue(visual.frameTickCountState.value > ticksAtStatic)
    assertTrue(visual.phaseSecState.value > phaseAtStatic)

    // 5. Pasar a background / pantalla apagada (CREATED < STARTED) -> detiene completamente loops
    composeTestRule.runOnUiThread { lifecycleOwner.registry.currentState = Lifecycle.State.CREATED }
    advanceFramesAndLooper(32L)

    val ticksAtBackground = visual.frameTickCountState.value
    val phaseAtBackground = visual.phaseSecState.value
    assertFalse(visual.isAnimationActiveState.value)
    assertFalse(signal.isAnimationActiveState.value)
    assertEquals(0f, visual.presenceState.value, 0.0001f)

    advanceFramesAndLooper(400L)
    assertEquals(ticksAtBackground, visual.frameTickCountState.value)
    assertEquals(phaseAtBackground, visual.phaseSecState.value, 0.0001f)

    // 6. Volver a foreground (STARTED) con reproducción activa y modo dinámico -> reanuda suavemente
    composeTestRule.runOnUiThread { lifecycleOwner.registry.currentState = Lifecycle.State.STARTED }
    advanceFramesAndLooper(160L)

    assertTrue(visual.isAnimationActiveState.value)
    assertTrue(signal.isAnimationActiveState.value)
    assertTrue(visual.frameTickCountState.value > ticksAtBackground)
    assertTrue(visual.phaseSecState.value > phaseAtBackground)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("dinamico_activo"))
  }

  @Test
  fun `now playing screen blocks nano banana animation when paused or in static visual mode`() {
    val sampleTrack =
      Track(
        id = "demo_subgrave_estudio",
        uri = "file:///demo/subgrave.wav",
        title = "Forma & Silencio",
        artist = "Monolith Lab",
        album = "Obsidian Sessions",
        genre = "Ambient",
        durationMs = 180_000L,
        source = TrackSource.DEMO,
      )
    val uiState =
      mutableStateOf(
        ProMusicUiState(
          tracks = listOf(sampleTrack),
          playback =
            PlaybackUiState(
              currentTrack = sampleTrack,
              queue = listOf(sampleTrack),
              currentIndex = 0,
              isPlaying = true,
              durationMs = 180_000L,
            ),
          staticVisualMode = false,
        )
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        NowPlayingScreen(
          uiState = uiState.value,
          onCollapse = {},
          onTogglePlayPause = {},
          onSeekTo = {},
          onSkipNext = {},
          onSkipPrevious = {},
          onPlayQueueIndex = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onToggleFavorite = {},
          onSetSleepTimerMinutes = {},
          onSaveTagEdit = { _, _, _, _, _, _ -> },
          onAddTrackToPlaylist = { _, _ -> },
          onCreatePlaylistWithTrack = { _, _ -> },
          onSaveTrackLyrics = { _, _ -> },
          onStartViernesMix = {},
          onOpenStudio = {},
          onOpenViernes = {},
        )
      }
    }

    advanceFramesAndLooper(120L)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assertIsDisplayed()
      .assert(hasStateDescription("dinamico_activo"))

    // Activar modo estático detiene el estado animado en NowPlayingScreen
    uiState.value = uiState.value.copy(staticVisualMode = true)
    advanceFramesAndLooper(80L)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("estatico_detenido"))

    // Modo dinámico pero en pausa también mantiene el estado detenido
    uiState.value =
      uiState.value.copy(
        staticVisualMode = false,
        playback = uiState.value.playback.copy(isPlaying = false),
      )
    advanceFramesAndLooper(80L)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("estatico_detenido"))
  }
}

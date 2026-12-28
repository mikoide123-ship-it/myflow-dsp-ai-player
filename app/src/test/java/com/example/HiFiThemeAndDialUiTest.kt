package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.ProMusicUiState
import com.example.ui.components.resolveAdaptiveTrackPaletteFallback
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.ProMusicTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class HiFiThemeAndDialUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleTrack =
    Track(
      id = "demo_subgrave_estudio",
      uri = "file:///demo/subgrave.wav",
      title = "Crossing Paths",
      artist = "Live at the Noir",
      album = "Obsidian Master",
      genre = "Electronic",
      durationMs = 258_000L,
      formatLabel = "FLAC",
      sampleRateHz = 96_000,
      source = TrackSource.DEMO,
    )

  private fun hasStateDescription(expected: String): SemanticsMatcher =
    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected)

  private fun advanceFrames(ms: Long = 160L) {
    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(ms)
    ShadowLooper.idleMainLooper()
  }

  @Test
  fun `adaptive track palette fallback returns distinct visible colors for tracks`() {
    val pNull = resolveAdaptiveTrackPaletteFallback(null)
    assertEquals(4, pNull.stops.size)
    pNull.stops.forEach { color ->
      assertTrue("Color must be opaque", color.alpha >= 0.99f)
      assertTrue("Color must not be pitch black", color.red + color.green + color.blue > 0.5f)
    }

    val p1 = resolveAdaptiveTrackPaletteFallback(sampleTrack.copy(id = "demo_pulso_neon"))
    val p2 = resolveAdaptiveTrackPaletteFallback(sampleTrack.copy(id = "demo_autopista_nocturna"))
    val p3 = resolveAdaptiveTrackPaletteFallback(sampleTrack.copy(id = "demo_subgrave_estudio"))
    assertTrue("Distinct demo styles should resolve distinct palettes", p1.cacheKey != p2.cacheKey)
    assertTrue("Distinct demo styles should resolve distinct palettes", p2.cacheKey != p3.cacheKey)
  }

  @Test
  fun `now playing defaults to hifi 3d dial switches cover and lyrics and keeps controls`() {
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
              positionMs = 102_000L,
              durationMs = 258_000L,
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

    advanceFrames(180L)

    // Por defecto abre en el Dial Hi-Fi 3D con la malla Ola de fondo
    composeTestRule.onNodeWithTag("hifi_ribbon_wireframe_layer").assertExists()
    composeTestRule.onNodeWithTag("hifi_3d_dial_stage").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_ultrahd_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("play_pause_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_seek_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_fav_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Crossing Paths").assertIsDisplayed()

    // Modo dinámico reproduciendo anima la capa de fondo
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("dinamico_activo"))

    // Cambiar a modo estático detiene de inmediato la animación
    uiState.value = uiState.value.copy(staticVisualMode = true)
    advanceFrames(100L)
    composeTestRule
      .onNodeWithTag("nano_banana_ambient_layer")
      .assert(hasStateDescription("estatico_detenido"))

    // Alternar Portada -> Letras -> Dial
    composeTestRule.onNodeWithTag("pill_mode_cover").performClick()
    advanceFrames(350L)
    composeTestRule.onNodeWithTag("reactive_wave_visualizer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_ultrahd_badge").assertIsDisplayed()

    composeTestRule.onNodeWithTag("pill_mode_lyrics").performClick()
    advanceFrames(350L)
    composeTestRule.onNodeWithTag("pill_mode_dial").performClick()
    advanceFrames(350L)
    composeTestRule.onNodeWithTag("hifi_3d_dial_stage").assertIsDisplayed()
  }
}

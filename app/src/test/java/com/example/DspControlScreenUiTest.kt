package com.example

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performSemanticsAction
import com.example.audio.DspPresets
import com.example.audio.DspTelemetryState
import com.example.model.DspSettings
import com.example.model.EqPreset
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.ProMusicUiState
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.ProMusicTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class DspControlScreenUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleTrack =
    Track(
      id = "local_dsp_1",
      uri = "content://media/external/audio/media/99",
      title = "Obsidian Cinema",
      artist = "MyFlow Lab",
      album = "THX Master",
      genre = "Electronic",
      durationMs = 240_000L,
      formatLabel = "FLAC",
      source = TrackSource.LOCAL,
    )

  private fun baseDspUiState(
    dspSettings: DspSettings = DspSettings(),
    audioSessionId: Int = 88,
  ): ProMusicUiState =
    ProMusicUiState(
      tracks = listOf(sampleTrack),
      eqPresets = DspPresets.toEqPresets(),
      dspSettings = dspSettings,
      playback =
        PlaybackUiState(
          currentTrack = sampleTrack,
          queue = listOf(sampleTrack),
          currentIndex = 0,
          isPlaying = true,
          positionMs = 30_000L,
          durationMs = 240_000L,
          activeAudioSessionId = audioSessionId,
        ),
    )

  @Test
  fun `dsp control screen renders session badge quick switches thx 360 presets and all 10 frequency bands`() {
    composeTestRule.setContent {
      ProMusicTheme {
        AudioStudioScreen(
          uiState = baseDspUiState(audioSessionId = 88),
          dspTelemetry = DspTelemetryState(activeAudioSessionId = 88, isSessionBound = true),
          onSelectPreset = {},
          onUpdateBand = { _, _ -> },
          onSaveCustomPreset = {},
          onDeleteCustomPreset = {},
          onSetBassBoost = {},
          onSetSpatialEnabled = {},
          onSetSpatialStrength = {},
          onSetCrossfadeSeconds = {},
          onSetGaplessEnabled = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("dsp_control_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Control DSP").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_session_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sesión #88").assertIsDisplayed()

    composeTestRule.onNodeWithTag("dsp_quick_switches").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_system_audio_tip_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_open_system_audio_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_dismiss_system_audio_tip").performClick()
    composeTestRule.onNodeWithTag("dsp_system_audio_tip_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("dsp_master_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_eq_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_bass_boost_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dsp_virtualizer_quick_switch").assertIsDisplayed()

    // Verificar las 10 bandas exactas de 31Hz a 16kHz
    val expectedLabels =
      listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
    expectedLabels.forEachIndexed { idx, label ->
      composeTestRule.onNodeWithTag("eq_band_$idx").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("eq_band_label_$idx").assertExists()
      composeTestRule.onNodeWithText(label).assertIsDisplayed()
    }
  }

  @Test
  fun `dsp control screen quick switches invoke master dsp eq bass boost and virtualizer callbacks`() {
    var masterVal = true
    var eqVal = true
    var bassVal = true
    var virtVal = true

    composeTestRule.setContent {
      ProMusicTheme {
        AudioStudioScreen(
          uiState = baseDspUiState(),
          onSelectPreset = {},
          onUpdateBand = { _, _ -> },
          onSaveCustomPreset = {},
          onDeleteCustomPreset = {},
          onSetBassBoost = {},
          onSetSpatialEnabled = { virtVal = it },
          onSetSpatialStrength = {},
          onSetCrossfadeSeconds = {},
          onSetGaplessEnabled = {},
          onSetDspEnabled = { masterVal = it },
          onSetEqEnabled = { eqVal = it },
          onSetBassBoostEnabled = { bassVal = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("dsp_master_switch").performClick()
    composeTestRule.onNodeWithTag("dsp_eq_switch").performClick()
    composeTestRule.onNodeWithTag("dsp_bass_boost_switch").performClick()
    composeTestRule.onNodeWithTag("dsp_virtualizer_quick_switch").performClick()

    assertFalse(masterVal)
    assertFalse(eqVal)
    assertFalse(bassVal)
    assertFalse(virtVal)
  }

  @Test
  fun `dsp control screen selects thx 360 presets Spatial Cinema Bass Arena Vocal Clarity and Flat`() {
    val selectedPresets = mutableListOf<EqPreset>()
    var resetFlatCalled = false

    composeTestRule.setContent {
      ProMusicTheme {
        AudioStudioScreen(
          uiState = baseDspUiState(),
          onSelectPreset = { selectedPresets.add(it) },
          onUpdateBand = { _, _ -> },
          onSaveCustomPreset = {},
          onDeleteCustomPreset = {},
          onSetBassBoost = {},
          onSetSpatialEnabled = {},
          onSetSpatialStrength = {},
          onSetCrossfadeSeconds = {},
          onSetGaplessEnabled = {},
          onResetEqToFlat = { resetFlatCalled = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("eq_preset_${DspPresets.ID_FLAT}").assertIsDisplayed().performClick()
    composeTestRule
      .onNodeWithTag("eq_preset_${DspPresets.ID_SPATIAL_CINEMA}")
      .assertIsDisplayed()
      .performClick()
    composeTestRule
      .onNodeWithTag("dsp_preset_lazy_row")
      .performScrollToKey(DspPresets.ID_BASS_ARENA)
    composeTestRule
      .onNodeWithTag("eq_preset_${DspPresets.ID_BASS_ARENA}")
      .assertIsDisplayed()
      .performClick()
    composeTestRule
      .onNodeWithTag("dsp_preset_lazy_row")
      .performScrollToKey(DspPresets.ID_VOCAL_CLARITY)
    composeTestRule
      .onNodeWithTag("eq_preset_${DspPresets.ID_VOCAL_CLARITY}")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.onNodeWithTag("eq_reset_flat_button").performClick()

    assertEquals(
      listOf(
        DspPresets.ID_FLAT,
        DspPresets.ID_SPATIAL_CINEMA,
        DspPresets.ID_BASS_ARENA,
        DspPresets.ID_VOCAL_CLARITY,
      ),
      selectedPresets.map { it.id },
    )
    assertTrue(resetFlatCalled)
  }

  @Test
  fun `dsp control screen vertical band sliders and bass virtualizer sliders report accurate values`() {
    val updatedBands = mutableMapOf<Int, Int>()
    var bassValue = -1
    var virtualizerValue = -1

    composeTestRule.setContent {
      ProMusicTheme {
        AudioStudioScreen(
          uiState = baseDspUiState(),
          onSelectPreset = {},
          onUpdateBand = { index, mb -> updatedBands[index] = mb },
          onSaveCustomPreset = {},
          onDeleteCustomPreset = {},
          onSetBassBoost = { bassValue = it },
          onSetSpatialEnabled = {},
          onSetSpatialStrength = { virtualizerValue = it },
          onSetCrossfadeSeconds = {},
          onSetGaplessEnabled = {},
        )
      }
    }

    // Ajustar banda 0 (31Hz) a +600 mB (+6.0 dB) y banda 9 (16kHz) a -350 mB (-3.5 dB)
    composeTestRule
      .onNodeWithTag("eq_band_0")
      .performScrollTo()
      .performSemanticsAction(SemanticsActions.SetProgress) { it(600f) }
    composeTestRule
      .onNodeWithTag("eq_band_9")
      .performScrollTo()
      .performSemanticsAction(SemanticsActions.SetProgress) { it(-350f) }

    // Ajustar Virtualizer y Bass Boost
    composeTestRule
      .onNodeWithTag("spatial_strength_slider")
      .performScrollTo()
      .performSemanticsAction(SemanticsActions.SetProgress) { it(820f) }
    composeTestRule
      .onNodeWithTag("bass_boost_slider")
      .performScrollTo()
      .performSemanticsAction(SemanticsActions.SetProgress) { it(740f) }

    assertEquals(600, updatedBands[0])
    assertEquals(-350, updatedBands[9])
    assertEquals(820, virtualizerValue)
    assertEquals(740, bassValue)
  }

  @Test
  fun `now playing screen opens dsp screen from dock button and sound profile sheet`() {
    var openStudioCount = 0

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        NowPlayingScreen(
          uiState = baseDspUiState(),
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
          onOpenStudio = { openStudioCount++ },
          onOpenViernes = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(150L)

    // Acceso directo desde el dock de NowPlayingScreen
    composeTestRule.onNodeWithTag("player_studio_button").assertIsDisplayed().performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(1, openStudioCount)

    // Acceso alternativo desde la píldora de perfil acústico -> hoja modal -> "Ajustar sonido"
    composeTestRule.onNodeWithTag("player_ultrahd_badge").assertIsDisplayed().performClick()
    repeat(8) {
      ShadowLooper.idleMainLooper()
      composeTestRule.mainClock.advanceTimeBy(100L)
    }
    ShadowLooper.idleMainLooper()
    composeTestRule.onNodeWithTag("quality_sheet_open_studio").assertExists().performClick()
    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(2, openStudioCount)
  }

  @Test
  fun `audio studio ab comparator switches instantly between dsp active and flat bypass`() {
    val events = mutableListOf<Boolean>()
    val dspState = androidx.compose.runtime.mutableStateOf(DspSettings(dspEnabled = true, spatialSurroundEnabled = true))

    composeTestRule.setContent {
      ProMusicTheme {
        AudioStudioScreen(
          uiState = baseDspUiState(dspSettings = dspState.value),
          onSelectPreset = {},
          onUpdateBand = { _, _ -> },
          onSaveCustomPreset = {},
          onDeleteCustomPreset = {},
          onSetBassBoost = {},
          onSetSpatialEnabled = {},
          onSetSpatialStrength = {},
          onSetCrossfadeSeconds = {},
          onSetGaplessEnabled = {},
          onSetDspEnabled = { enabled ->
            events.add(enabled)
            dspState.value = dspState.value.copy(dspEnabled = enabled)
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("studio_dsp_ab_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_dsp_ab_active").assertIsDisplayed()
    composeTestRule.onNodeWithTag("studio_dsp_ab_bypass").assertIsDisplayed()

    composeTestRule.onNodeWithTag("studio_dsp_ab_bypass").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("studio_dsp_ab_active").performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(false, true), events)
  }

  @Test
  fun `now playing ab pill toggles dsp bypass in both dial and cover modes`() {
    val dspEnabledState = androidx.compose.runtime.mutableStateOf(true)
    val calls = mutableListOf<Boolean>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        NowPlayingScreen(
          uiState =
            baseDspUiState(
              dspSettings = DspSettings(dspEnabled = dspEnabledState.value, spatialSurroundEnabled = true)
            ).copy(staticVisualMode = true),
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
          onSetDspEnabled = { enabled ->
            calls.add(enabled)
            dspEnabledState.value = enabled
          },
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(120L)
    ShadowLooper.idleMainLooper()

    // Modo Dial por defecto
    composeTestRule.onNodeWithTag("player_dsp_ab_toggle").assertIsDisplayed().performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)
    ShadowLooper.idleMainLooper()
    composeTestRule.onNodeWithText("A/B · Bypass").assertIsDisplayed()

    // Alternar a modo Portada y volver a activar DSP
    composeTestRule.onNodeWithTag("pill_mode_cover").performClick()
    composeTestRule.mainClock.advanceTimeBy(320L)
    ShadowLooper.idleMainLooper()
    composeTestRule.onNodeWithTag("player_dsp_ab_toggle").assertIsDisplayed().performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)
    ShadowLooper.idleMainLooper()

    assertEquals(listOf(false, true), calls)
  }
}

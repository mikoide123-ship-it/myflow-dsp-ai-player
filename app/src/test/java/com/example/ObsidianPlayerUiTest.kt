package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.ProMusicUiState
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TrackRowItem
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
class ObsidianPlayerUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleTracks =
    listOf(
      Track(
        id = "local_1",
        uri = "content://media/external/audio/media/1",
        title = "Obsidian Pulse",
        artist = "MyFlow Collective",
        album = "Dark Sessions",
        genre = "Electronic",
        durationMs = 210_000L,
        formatLabel = "FLAC",
        source = TrackSource.LOCAL,
      ),
      Track(
        id = "local_2",
        uri = "content://media/external/audio/media/2",
        title = "Sub Zero Echo",
        artist = "Monolith Audio",
        album = "Midnight Master",
        genre = "Ambient",
        durationMs = 195_000L,
        formatLabel = "WAV",
        source = TrackSource.LOCAL,
      ),
    )

  @Test
  fun `track row renders title artist album and triggers click`() {
    var clicked = false
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        TrackRowItem(
          track = sampleTracks[0],
          isActive = false,
          isPlaying = false,
          onClick = { clicked = true },
          onToggleFavorite = {},
          onAddToPlaylist = {},
          onEditTags = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(100L)

    composeTestRule.onNodeWithText("Obsidian Pulse").assertIsDisplayed()
    composeTestRule.onNodeWithText("MyFlow Collective · Dark Sessions · 03:30").assertIsDisplayed()
    composeTestRule.onNodeWithTag("track_card_local_1").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertTrue(clicked)
  }

  @Test
  fun `mini player bar renders metadata and handles play pause and open player`() {
    var toggled = false
    var opened = false
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        MiniPlayerBar(
          track = sampleTracks[0],
          isPlaying = false,
          positionMs = 45_000L,
          durationMs = 210_000L,
          onTogglePlayPause = { toggled = true },
          onOpenPlayer = { opened = true },
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(100L)

    composeTestRule.onNodeWithText("Obsidian Pulse").assertIsDisplayed()
    composeTestRule.onNodeWithText("MyFlow Collective · Dark Sessions").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mini_play_pause_button").performClick()
    composeTestRule.onNodeWithTag("mini_player_card").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)

    assertTrue(toggled)
    assertTrue(opened)
  }

  @Test
  fun `now playing screen displays controls progress scrubber and selects track from queue`() {
    var toggledPlayPause = false
    var skippedNext = false
    var skippedPrev = false
    var selectedQueueIndex = -1

    val uiState =
      ProMusicUiState(
        tracks = sampleTracks,
        playback =
          PlaybackUiState(
            currentTrack = sampleTracks[0],
            queue = sampleTracks,
            currentIndex = 0,
            isPlaying = false,
            positionMs = 60_000L,
            durationMs = 210_000L,
            activeAudioSessionId = 42,
          ),
      )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        NowPlayingScreen(
          uiState = uiState,
          onCollapse = {},
          onTogglePlayPause = { toggledPlayPause = true },
          onSeekTo = {},
          onSkipNext = { skippedNext = true },
          onSkipPrevious = { skippedPrev = true },
          onPlayQueueIndex = { selectedQueueIndex = it },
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
    composeTestRule.mainClock.advanceTimeBy(100L)

    composeTestRule.onNodeWithText("Obsidian Pulse").assertIsDisplayed()
    composeTestRule.onNodeWithText("MyFlow Collective · Dark Sessions").assertIsDisplayed()
    composeTestRule.onNodeWithTag("player_seek_slider").assertIsDisplayed()
    composeTestRule.onNodeWithText("01:00").assertIsDisplayed()
    composeTestRule.onNodeWithText("03:30").assertIsDisplayed()

    composeTestRule.onNodeWithTag("play_pause_button").performClick()
    composeTestRule.onNodeWithTag("next_button").performClick()
    composeTestRule.onNodeWithTag("prev_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)

    assertTrue(toggledPlayPause)
    assertTrue(skippedNext)
    assertTrue(skippedPrev)

    // Open queue track selector and pick track #2
    composeTestRule.onNodeWithTag("player_queue_button").performClick()
    repeat(10) {
      ShadowLooper.idleMainLooper()
      composeTestRule.mainClock.advanceTimeBy(100L)
    }
    ShadowLooper.idleMainLooper()
    composeTestRule.onNodeWithTag("queue_track_local_2").assertExists().performClick()
    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(100L)

    assertEquals(1, selectedQueueIndex)
  }
}

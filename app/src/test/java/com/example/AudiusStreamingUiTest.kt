package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.StreamingUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.AudiusStreamingContent
import com.example.ui.theme.ProMusicTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class AudiusStreamingUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `audius streaming content renders initial loading state instead of blank list before first load`() {
    composeTestRule.setContent {
      ProMusicTheme {
        AudiusStreamingContent(
          streamingState = StreamingUiState(isLoading = false, hasLoadedOnce = false, tracks = emptyList()),
          offlineModeEnabled = false,
          searchQuery = "",
          currentTrackId = null,
          isPlaying = false,
          onGoOnline = {},
          onRetry = {},
          onPlayTrack = { _, _ -> },
          onToggleFavorite = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Cargando tendencias de Audius...").assertIsDisplayed()
  }

  @Test
  fun `audius streaming content renders results and invokes direct playback without viernes ai`() {
    var playedTrackId: String? = null
    val sampleStream =
      Track(
        id = "audius_demo1",
        uri = "https://api.audius.co/v1/tracks/demo1/stream?app_name=MyFlow",
        title = "Horizonte Analógico",
        artist = "Estudio Audius",
        album = "Audius · Electronic",
        genre = "Electronic",
        durationMs = 205_000L,
        formatLabel = "MP3",
        bitrateKbps = 320,
        source = TrackSource.STREAM,
      )

    composeTestRule.setContent {
      ProMusicTheme {
        AudiusStreamingContent(
          streamingState =
            StreamingUiState(
              isLoading = false,
              tracks = listOf(sampleStream),
              errorMessage = null,
              hasLoadedOnce = true,
              activeQuery = "horizonte",
            ),
          offlineModeEnabled = false,
          searchQuery = "horizonte",
          currentTrackId = null,
          isPlaying = false,
          onGoOnline = {},
          onRetry = {},
          onPlayTrack = { track, _ -> playedTrackId = track.id },
          onToggleFavorite = {},
        )
      }
    }

    composeTestRule.onNodeWithText("RESULTADOS · 1").assertIsDisplayed()
    composeTestRule.onNodeWithText("Horizonte Analógico").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audius_track_card_audius_demo1").performClick()
    assertEquals("audius_demo1", playedTrackId)
  }

  @Test
  fun `audius streaming content renders error card with retry action`() {
    var retried = false
    composeTestRule.setContent {
      ProMusicTheme {
        AudiusStreamingContent(
          streamingState =
            StreamingUiState(
              isLoading = false,
              tracks = emptyList(),
              errorMessage = "Audius rechazó temporalmente la solicitud (HTTP 403). Intenta de nuevo.",
              hasLoadedOnce = true,
              activeQuery = "lofi",
            ),
          offlineModeEnabled = false,
          searchQuery = "lofi",
          currentTrackId = null,
          isPlaying = false,
          onGoOnline = {},
          onRetry = { retried = true },
          onPlayTrack = { _, _ -> },
          onToggleFavorite = {},
        )
      }
    }

    composeTestRule.onNodeWithText("No se pudo cargar Audius").assertIsDisplayed()
    composeTestRule.onNodeWithTag("streaming_retry_button").performClick()
    assertTrue(retried)
  }
}

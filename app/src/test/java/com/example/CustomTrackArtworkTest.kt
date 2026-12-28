package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.MusicRepository
import com.example.data.local.ProMusicDatabase
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.ProMusicUiState
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.theme.ProMusicTheme
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CustomTrackArtworkTest {

  @get:Rule val composeTestRule = createComposeRule()
  @get:Rule val tempFolder = TemporaryFolder()

  private lateinit var context: Context
  private lateinit var database: ProMusicDatabase
  private lateinit var repository: MusicRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database =
      Room.inMemoryDatabaseBuilder(context, ProMusicDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository = MusicRepository(context, database.proMusicDao())
  }

  @After
  fun tearDown() {
    database.close()
    File(context.filesDir, MusicRepository.CUSTOM_ARTWORK_DIR).deleteRecursively()
  }

  @Test
  fun `repository saves custom artwork internally preserves tags and restores original cleanly`() =
    runBlocking {
      val sampleTrack =
        Track(
          id = "audius_cover_test",
          uri = "https://stream.example/track.mp3",
          title = "Original Title",
          artist = "Original Artist",
          album = "Original Album",
          genre = "Electronic",
          durationMs = 180_000L,
          artworkUri = "https://original.example/cover.jpg",
          bpm = 120,
          source = TrackSource.STREAM,
        )
      database.proMusicDao().upsertSavedStreamingTrack(
        com.example.data.local.SavedStreamingTrackEntity(
          trackId = sampleTrack.id,
          streamUrl = sampleTrack.uri,
          title = sampleTrack.title,
          artist = sampleTrack.artist,
          album = sampleTrack.album,
          genre = sampleTrack.genre,
          durationMs = sampleTrack.durationMs,
          artworkUrl = sampleTrack.artworkUri,
          bitrateKbps = 320,
        )
      )
      database.proMusicDao().addFavorite(
        com.example.data.local.FavoriteTrackEntity(trackId = sampleTrack.id)
      )

      // 1. Guardar edición de etiquetas previa
      repository.saveTrackTagOverride(
        trackId = sampleTrack.id,
        title = "Mi Remix",
        artist = "DJ Test",
        album = "Obsidian Live",
        genre = "House",
        bpm = 128,
      )

      // 2. Crear una imagen temporal en disco como si viniera de la galería
      val sourceFile = File(tempFolder.newFolder("gallery"), "picked_cover.jpg")
      val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
      bmp.eraseColor(Color.rgb(79, 142, 247))
      FileOutputStream(sourceFile).use { out ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
      }
      bmp.recycle()

      val savedUriString = repository.saveTrackCustomArtwork(sampleTrack, Uri.fromFile(sourceFile))
      assertNotNull("Expected saved custom artwork URI", savedUriString)
      val savedFile = File(Uri.parse(savedUriString).path!!)
      assertTrue("Saved file must live inside internal storage", savedFile.exists())
      assertTrue(savedFile.absolutePath.contains(MusicRepository.CUSTOM_ARTWORK_DIR))

      // 3. Confirmar que el override preserva etiquetas y sobrescribe artworkUri en allTracks
      val storedOverride = database.proMusicDao().getTagOverride(sampleTrack.id)
      assertNotNull(storedOverride)
      assertEquals("Mi Remix", storedOverride!!.title)
      assertEquals("DJ Test", storedOverride.artist)
      assertEquals(128, storedOverride.bpm)
      assertEquals(savedUriString, storedOverride.customArtworkUri)

      val mergedTrack = repository.allTracks.first().first { it.id == sampleTrack.id }
      assertEquals("Mi Remix", mergedTrack.title)
      assertEquals(savedUriString, mergedTrack.artworkUri)

      // 4. Editar etiquetas de nuevo NO debe borrar la portada personalizada
      repository.saveTrackTagOverride(
        trackId = sampleTrack.id,
        title = "Mi Remix v2",
        artist = "DJ Test",
        album = "Obsidian Live",
        genre = "Tech House",
        bpm = 130,
      )
      assertEquals(savedUriString, database.proMusicDao().getTagOverride(sampleTrack.id)?.customArtworkUri)

      // 5. Restaurar portada original elimina el archivo interno y limpia customArtworkUri
      repository.clearTrackCustomArtwork(mergedTrack)
      assertNull(database.proMusicDao().getTagOverride(sampleTrack.id)?.customArtworkUri)
      assertFalse("Old internal artwork file should be deleted", savedFile.exists())

      val restoredTrack = repository.allTracks.first().first { it.id == sampleTrack.id }
      assertEquals("https://original.example/cover.jpg", restoredTrack.artworkUri)
      assertEquals("Mi Remix v2", restoredTrack.title)
    }

  @Test
  fun `now playing cover mode shows cambiar portada pill button`() {
    val sampleTrack =
      Track(
        id = "demo_subgrave_estudio",
        uri = "file:///demo/subgrave.wav",
        title = "Crossing Paths",
        artist = "Live at the Noir",
        album = "Obsidian Master",
        genre = "Electronic",
        durationMs = 200_000L,
        source = TrackSource.DEMO,
      )

    composeTestRule.setContent {
      ProMusicTheme {
        NowPlayingScreen(
          uiState =
            ProMusicUiState(
              tracks = listOf(sampleTrack),
              playback =
                PlaybackUiState(
                  currentTrack = sampleTrack,
                  queue = listOf(sampleTrack),
                  currentIndex = 0,
                  isPlaying = false,
                  durationMs = 200_000L,
                ),
              staticVisualMode = true,
            ),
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
    composeTestRule.waitForIdle()

    // Cambiar a vista Portada y verificar que aparezca el acceso "Cambiar portada"
    composeTestRule.onNodeWithTag("pill_mode_cover").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_change_artwork_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cambiar portada").assertIsDisplayed()
  }
}

package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.media3.common.C
import androidx.media3.session.MediaSessionService
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioSessionIdNormalizer
import com.example.audio.DspController
import com.example.audio.ProMusicPlaybackService
import com.example.data.audio.MediaStoreScanner
import com.example.model.TrackSource
import com.example.ui.theme.DarkObsidianBlack
import com.example.ui.theme.DarkObsidianCanvas
import com.example.ui.theme.DarkObsidianSurface
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithCanvas
import com.example.ui.theme.MonolithSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalPlaybackCoreTest {

  @Test
  fun `mediastore scanner supports flac mp3 wav aac and rejects unsupported formats`() {
    assertTrue(MediaStoreScanner.isSupportedAudioFormat("flac", "audio/flac"))
    assertTrue(MediaStoreScanner.isSupportedAudioFormat("mp3", "audio/mpeg"))
    assertTrue(MediaStoreScanner.isSupportedAudioFormat("wav", "audio/x-wav"))
    assertTrue(MediaStoreScanner.isSupportedAudioFormat("aac", "audio/aac"))
    assertTrue(MediaStoreScanner.isSupportedAudioFormat("", "audio/aac-adts"))

    assertEquals("FLAC", MediaStoreScanner.detectFormatLabel("flac", "audio/flac"))
    assertEquals("MP3", MediaStoreScanner.detectFormatLabel("mp3", "audio/mpeg"))
    assertEquals("WAV", MediaStoreScanner.detectFormatLabel("wav", "audio/wav"))
    assertEquals("AAC", MediaStoreScanner.detectFormatLabel("aac", "audio/aac"))
    assertEquals("AAC", MediaStoreScanner.detectFormatLabel("", "audio/mp4a-latm"))

    assertFalse(MediaStoreScanner.isSupportedAudioFormat("mp4", "video/mp4"))
    assertFalse(MediaStoreScanner.isSupportedAudioFormat("txt", "text/plain"))
    assertFalse(MediaStoreScanner.isSupportedAudioFormat("amr", "audio/amr"))
  }

  @Test
  fun `mediastore cursor parser extracts title artist album artwork and format for local tracks`() {
    val columns =
      arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.MIME_TYPE,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.GENRE,
      )
    val cursor = MatrixCursor(columns)
    cursor.addRow(
      arrayOf<Any>(101L, "Midnight Pulse", "Solaris", "Obsidian LP", 501L, 215_000L, "audio/flac", "midnight.flac", "Electronic")
    )
    cursor.addRow(
      arrayOf<Any>(102L, "Analog Drift", "Kova", "Warm Tape", 502L, 184_000L, "audio/mpeg", "drift.mp3", "Ambient")
    )
    cursor.addRow(
      arrayOf<Any>(103L, "Studio Master", "Daft Lab", "Raw Sessions", 503L, 240_000L, "audio/wav", "master.wav", "House")
    )
    cursor.addRow(
      arrayOf<Any>(104L, "", "<unknown>", "<unknown>", 0L, 192_000L, "audio/aac", "night_drive.aac", "")
    )
    cursor.addRow(
      arrayOf<Any>(105L, "Ignored Video", "Nobody", "None", 0L, 60_000L, "video/mp4", "clip.mp4", "")
    )

    val collection = Uri.parse("content://media/external/audio/media")
    val tracks = cursor.use { MediaStoreScanner.parseCursor(it, collection) }

    assertEquals(4, tracks.size)

    val flac = tracks[0]
    assertEquals("local_101", flac.id)
    assertEquals("Midnight Pulse", flac.title)
    assertEquals("Solaris", flac.artist)
    assertEquals("Obsidian LP", flac.album)
    assertEquals("content://media/external/audio/albumart/501", flac.artworkUri)
    assertEquals("FLAC", flac.formatLabel)
    assertEquals(TrackSource.LOCAL, flac.source)
    assertEquals("content://media/external/audio/media/101", flac.uri)

    assertEquals("MP3", tracks[1].formatLabel)
    assertEquals("content://media/external/audio/albumart/502", tracks[1].artworkUri)

    assertEquals("WAV", tracks[2].formatLabel)
    assertEquals("Raw Sessions", tracks[2].album)

    val aac = tracks[3]
    assertEquals("AAC", aac.formatLabel)
    assertEquals("night_drive", aac.title)
    assertEquals("Artista desconocido", aac.artist)
    assertEquals("Álbum local", aac.album)
    assertNull(aac.artworkUri)
  }

  @Test
  fun `audioSessionId normalizer and dsp controller expose valid session id for dsp effects`() {
    assertEquals(0, AudioSessionIdNormalizer.normalize(C.AUDIO_SESSION_ID_UNSET))
    assertEquals(0, AudioSessionIdNormalizer.normalize(0))
    assertEquals(0, AudioSessionIdNormalizer.normalize(-1))
    assertEquals(73, AudioSessionIdNormalizer.normalize(73))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val dspController = DspController.getInstance(context)
    dspController.updateAudioSessionId(914)

    assertEquals(914, dspController.audioSessionId.value)
    assertEquals(914, dspController.telemetry.value.activeAudioSessionId)

    dspController.updateAudioSessionId(C.AUDIO_SESSION_ID_UNSET)
    assertEquals(0, dspController.audioSessionId.value)
    assertEquals(0, dspController.telemetry.value.activeAudioSessionId)
  }

  @Test
  fun `playback service is declared in manifest as MediaSessionService with mediaPlayback type`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent =
      Intent(MediaSessionService.SERVICE_INTERFACE).setPackage(context.packageName)
    val resolved = context.packageManager.queryIntentServices(intent, 0)

    val serviceInfo =
      resolved.firstOrNull { it.serviceInfo.name == ProMusicPlaybackService::class.java.name }?.serviceInfo
    assertNotNull("ProMusicPlaybackService must expose MediaSessionService intent", serviceInfo)
    assertTrue(
      "Service must declare mediaPlayback foreground service type",
      (serviceInfo!!.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) != 0,
    )
  }

  @Test
  fun `dark obsidian palette matches required hex tokens`() {
    assertEquals(Color(0xFF000000), MonolithBlack)
    assertEquals(Color(0xFF050506), MonolithCanvas)
    assertEquals(Color(0xFF0B0D12), MonolithSurface)
    assertEquals(Color(0xFF000000), DarkObsidianBlack)
    assertEquals(Color(0xFF050506), DarkObsidianCanvas)
    assertEquals(Color(0xFF0B0D12), DarkObsidianSurface)
  }
}

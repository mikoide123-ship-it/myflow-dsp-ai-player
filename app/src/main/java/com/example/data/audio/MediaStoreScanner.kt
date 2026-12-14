package com.example.data.audio

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Escáner de audio local mediante MediaStore compatible con Android 7+ hasta Android 16.
 * Detecta FLAC, MP3, WAV, AAC (además de M4A/OGG/OPUS) y extrae metadatos y carátulas.
 */
object MediaStoreScanner {

  private val supportedExtensions = setOf("flac", "mp3", "wav", "aac", "m4a", "ogg", "opus")
  private val supportedMimeTypes =
    setOf(
      "audio/flac",
      "audio/x-flac",
      "audio/mpeg",
      "audio/mp3",
      "audio/x-mp3",
      "audio/wav",
      "audio/x-wav",
      "audio/wave",
      "audio/vnd.wave",
      "audio/aac",
      "audio/aac-adts",
      "audio/x-aac",
      "audio/mp4a-latm",
      "audio/mp4",
      "audio/ogg",
      "audio/vorbis",
      "audio/opus",
    )

  suspend fun scanLocalAudio(context: Context): List<Track> =
    withContext(Dispatchers.IO) {
      val collection =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

      val projection = buildList {
        add(MediaStore.Audio.Media._ID)
        add(MediaStore.Audio.Media.TITLE)
        add(MediaStore.Audio.Media.ARTIST)
        add(MediaStore.Audio.Media.ALBUM)
        add(MediaStore.Audio.Media.ALBUM_ID)
        add(MediaStore.Audio.Media.DURATION)
        add(MediaStore.Audio.Media.MIME_TYPE)
        add(MediaStore.Audio.Media.DISPLAY_NAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          add(MediaStore.Audio.Media.GENRE)
        }
      }.toTypedArray()

      val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
      val selectionArgs = arrayOf("5000")
      val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

      runCatching {
          context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
            ?.use { cursor -> parseCursor(cursor, collection) }
        }
        .getOrNull()
        .orEmpty()
    }

  internal fun parseCursor(cursor: Cursor, collection: Uri): List<Track> {
    val tracks = mutableListOf<Track>()
    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
    val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
    val genreCol =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
      } else {
        -1
      }

    while (cursor.moveToNext()) {
      val mediaId = cursor.getLong(idCol)
      val displayName = cursor.getString(displayNameCol).orEmpty()
      val mime = cursor.getString(mimeCol).orEmpty().lowercase()
      val ext = displayName.substringAfterLast('.', "").lowercase()

      if (!isSupportedAudioFormat(ext, mime)) {
        continue
      }

      val contentUri = ContentUris.withAppendedId(collection, mediaId)
      val albumId = cursor.getLong(albumIdCol)
      val artworkUri = buildAlbumArtworkUri(albumId)

      val title =
        cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
          ?: displayName.substringBeforeLast('.').ifBlank { "Pista local" }
      val artist =
        cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
          ?: "Artista desconocido"
      val album =
        cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
          ?: "Álbum local"
      val genre =
        if (genreCol >= 0) {
          cursor.getString(genreCol)?.takeIf { it.isNotBlank() } ?: inferGenre(title, artist)
        } else {
          inferGenre(title, artist)
        }
      val durationMs = cursor.getLong(durationCol).coerceAtLeast(1000L)
      val format = detectFormatLabel(ext, mime)
      val isLossless = format in setOf("FLAC", "WAV", "ALAC")

      tracks.add(
        Track(
          id = "local_$mediaId",
          uri = contentUri.toString(),
          title = title,
          artist = artist,
          album = album,
          genre = genre,
          durationMs = durationMs,
          artworkUri = artworkUri,
          artworkResId = null,
          formatLabel = format,
          sampleRateHz = if (format == "FLAC") 96000 else 44100,
          bitDepth = if (format == "FLAC") 24 else 16,
          bitrateKbps = if (isLossless) 1411 else 320,
          bpm = estimateBpm(genre, title),
          energy = estimateEnergy(genre, title),
          source = TrackSource.LOCAL,
        )
      )
    }

    return tracks
  }

  internal fun isSupportedAudioFormat(ext: String, mime: String): Boolean {
    val cleanExt = ext.trim().lowercase()
    val cleanMime = mime.trim().lowercase()
    if (cleanExt in supportedExtensions) return true
    if (cleanMime in supportedMimeTypes) return true
    return cleanExt.isEmpty() && cleanMime.startsWith("audio/")
  }

  internal fun buildAlbumArtworkUri(albumId: Long): String? =
    if (albumId > 0L) {
      ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
        .toString()
    } else {
      null
    }

  internal fun detectFormatLabel(ext: String, mime: String): String {
    val cleanExt = ext.trim().lowercase()
    val cleanMime = mime.trim().lowercase()
    return when {
      cleanExt == "flac" || cleanMime.contains("flac") -> "FLAC"
      cleanExt == "wav" || cleanMime.contains("wav") || cleanMime.contains("wave") -> "WAV"
      cleanExt == "aac" || cleanMime.contains("aac") || cleanMime.contains("mp4a") -> "AAC"
      cleanExt == "m4a" || cleanMime.contains("mp4") -> "M4A"
      cleanExt == "opus" || cleanMime.contains("opus") -> "OPUS"
      cleanExt == "ogg" || cleanMime.contains("ogg") || cleanMime.contains("vorbis") -> "OGG"
      else -> "MP3"
    }
  }

  private fun inferGenre(title: String, artist: String): String {
    val text = "$title $artist".lowercase()
    return when {
      text.contains("salsa") || text.contains("cumbia") || text.contains("clave") -> "Salsa"
      text.contains("corrido") || text.contains("banda") || text.contains("sierra") ->
        "Regional / Corridos"
      text.contains("techno") || text.contains("house") || text.contains("electro") ||
        text.contains("synth") -> "Electrónica"
      text.contains("chill") || text.contains("ambient") || text.contains("lofi") ||
        text.contains("piano") -> "Ambient / Concentración"
      text.contains("rock") || text.contains("metal") -> "Rock"
      else -> "Música Local"
    }
  }

  private fun estimateBpm(genre: String, title: String): Int {
    val combined = "$genre $title".lowercase()
    return when {
      combined.contains("electr") || combined.contains("techno") || combined.contains("workout") ->
        128
      combined.contains("salsa") || combined.contains("fiesta") -> 122
      combined.contains("corrido") || combined.contains("regional") -> 105
      combined.contains("ambient") || combined.contains("chill") || combined.contains("piano") -> 84
      else -> 114
    }
  }

  private fun estimateEnergy(genre: String, title: String): Float {
    val combined = "$genre $title".lowercase()
    return when {
      combined.contains("electr") || combined.contains("bass") || combined.contains("rock") -> 0.88f
      combined.contains("salsa") || combined.contains("fiesta") -> 0.84f
      combined.contains("ambient") || combined.contains("chill") || combined.contains("focus") ->
        0.35f
      else -> 0.65f
    }
  }
}

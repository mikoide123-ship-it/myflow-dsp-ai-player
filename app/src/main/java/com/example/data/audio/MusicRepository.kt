package com.example.data.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.local.BuiltInEqPresets
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.HistoryEntryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.ProMusicDao
import com.example.data.local.SavedStreamingTrackEntity
import com.example.data.local.StreamStationEntity
import com.example.data.local.TrackTagOverrideEntity
import com.example.model.EqPreset
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.model.TrackSource
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MusicRepository(
  private val context: Context,
  private val dao: ProMusicDao,
) {
  private val scannedDeviceTracks = MutableStateFlow<List<Track>>(emptyList())
  private val demoTracks = MutableStateFlow<List<Track>>(emptyList())

  val favoriteTrackIds: Flow<Set<String>> =
    dao.observeFavorites().map { list -> list.map { it.trackId }.toSet() }

  val allTracks: Flow<List<Track>> =
    combine(
      scannedDeviceTracks,
      demoTracks,
      dao.observeStreamStations(),
      dao.observeSavedStreamingTracks(),
      dao.observeFavorites(),
      dao.observeHistory(),
      dao.observeTagOverrides(),
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val local = values[0] as List<Track>
      @Suppress("UNCHECKED_CAST")
      val demos = values[1] as List<Track>
      @Suppress("UNCHECKED_CAST")
      val stations = values[2] as List<StreamStationEntity>
      @Suppress("UNCHECKED_CAST")
      val savedStreams = values[3] as List<SavedStreamingTrackEntity>
      @Suppress("UNCHECKED_CAST")
      val favorites = values[4] as List<FavoriteTrackEntity>
      @Suppress("UNCHECKED_CAST")
      val history = values[5] as List<HistoryEntryEntity>
      @Suppress("UNCHECKED_CAST")
      val overrides = values[6] as List<TrackTagOverrideEntity>

      val favoriteIds = favorites.map { it.trackId }.toSet()
      val historyMap = history.associateBy { it.trackId }
      val overrideMap = overrides.associateBy { it.trackId }

      val streamTracks =
        stations.map { station ->
          Track(
            id = "stream_${station.id}",
            uri = station.streamUrl,
            title = station.name,
            artist = "Radio en vivo",
            album = station.genre,
            genre = station.genre,
            durationMs = 0L,
            artworkUri = null,
            artworkResId = null,
            formatLabel = "MP3",
            sampleRateHz = 44100,
            bitDepth = 16,
            bitrateKbps = station.bitrateKbps,
            bpm = station.bpm,
            energy = 0.72f,
            source = TrackSource.STREAM,
          )
        }

      val savedAudiusFavorites =
        savedStreams
          .filter { it.trackId in favoriteIds }
          .map { saved ->
            Track(
              id = saved.trackId,
              uri = saved.streamUrl,
              title = saved.title,
              artist = saved.artist,
              album = saved.album,
              genre = saved.genre,
              durationMs = saved.durationMs,
              artworkUri = saved.artworkUrl,
              artworkResId = null,
              formatLabel = "MP3",
              sampleRateHz = 44100,
              bitDepth = 16,
              bitrateKbps = saved.bitrateKbps,
              bpm = 118,
              energy = 0.75f,
              source = TrackSource.STREAM,
            )
          }

      val baseAudio = if (local.isNotEmpty()) local + demos else demos
      (baseAudio + streamTracks + savedAudiusFavorites)
        .distinctBy { it.id }
        .map { track ->
          val ov = overrideMap[track.id]
          val hist = historyMap[track.id]
          track.copy(
            title = ov?.title ?: track.title,
            artist = ov?.artist ?: track.artist,
            album = ov?.album ?: track.album,
            genre = ov?.genre ?: track.genre,
            bpm = ov?.bpm ?: track.bpm,
            artworkUri = ov?.customArtworkUri?.takeIf { it.isNotBlank() } ?: track.artworkUri,
            isFavorite = track.id in favoriteIds,
            playCount = hist?.playCount ?: 0,
            lastPlayedAt = hist?.lastPlayedAt ?: 0L,
            isEditedTag = ov != null,
          )
        }
    }

  val playlists: Flow<List<PlaylistSummary>> =
    combine(dao.observePlaylists(), dao.observeAllPlaylistTracks()) { lists, refs ->
      val grouped = refs.groupBy { it.playlistId }
      lists.map { entity ->
        PlaylistSummary(
          id = entity.id,
          name = entity.name,
          trackIds = grouped[entity.id]?.map { it.trackId }.orEmpty(),
        )
      }
    }

  val recentTrackIds: Flow<List<String>> =
    dao.observeHistory().map { entries -> entries.map { it.trackId } }

  val allEqPresets: Flow<List<EqPreset>> =
    dao.observeCustomEqPresets().map { customEntities ->
      val custom =
        customEntities.mapNotNull { entity ->
          val levels =
            entity.bandsSerialized
              .split(",")
              .mapNotNull { it.trim().toIntOrNull() }
              .takeIf { it.size == 10 } ?: return@mapNotNull null
          EqPreset(id = entity.id, name = entity.name, bandLevelsMb = levels, isCustom = true)
        }
      BuiltInEqPresets.all + custom
    }

  suspend fun initializeLibrary(hasAudioPermission: Boolean) {
    demoTracks.value = DemoAudioSynthesizer.ensureDemoTracks(context)
    seedDefaultStationsIfNeeded()
    if (hasAudioPermission) {
      refreshMediaStore()
    }
  }

  suspend fun refreshMediaStore() {
    scannedDeviceTracks.value = MediaStoreScanner.scanLocalAudio(context)
  }

  private suspend fun seedDefaultStationsIfNeeded() {
    if (dao.countStreamStations() == 0) {
      val defaults =
        listOf(
          StreamStationEntity(
            name = "SomaFM Groove Salad (Ambient / Chill)",
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            genre = "Ambient / Concentración",
            bitrateKbps = 128,
            bpm = 92,
            isBuiltIn = true,
          ),
          StreamStationEntity(
            name = "SomaFM DEF CON Radio (Electrónica)",
            streamUrl = "https://ice1.somafm.com/defcon-128-mp3",
            genre = "Electrónica",
            bitrateKbps = 128,
            bpm = 126,
            isBuiltIn = true,
          ),
          StreamStationEntity(
            name = "SomaFM Vaporwaves (Synthwave)",
            streamUrl = "https://ice1.somafm.com/vaporwaves-128-mp3",
            genre = "Synthwave",
            bitrateKbps = 128,
            bpm = 108,
            isBuiltIn = true,
          ),
        )
      defaults.forEach { dao.insertStreamStation(it) }
    }
  }

  suspend fun toggleFavorite(track: Track) {
    if (track.isFavorite) {
      dao.removeFavorite(track.id)
      if (track.id.startsWith("audius_")) {
        dao.deleteSavedStreamingTrack(track.id)
      }
    } else {
      if (track.id.startsWith("audius_")) {
        dao.upsertSavedStreamingTrack(
          SavedStreamingTrackEntity(
            trackId = track.id,
            streamUrl = track.uri,
            title = track.title,
            artist = track.artist,
            album = track.album,
            genre = track.genre,
            durationMs = track.durationMs,
            artworkUrl = track.artworkUri,
            bitrateKbps = track.bitrateKbps,
          )
        )
      }
      dao.addFavorite(FavoriteTrackEntity(trackId = track.id))
    }
  }

  suspend fun recordPlayback(trackId: String) {
    val existing = dao.getHistoryEntry(trackId)
    dao.upsertHistory(
      HistoryEntryEntity(
        trackId = trackId,
        playCount = (existing?.playCount ?: 0) + 1,
        lastPlayedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun createPlaylist(name: String, initialTrackId: String? = null) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val id = dao.insertPlaylist(PlaylistEntity(name = trimmed))
    if (initialTrackId != null) {
      dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = id, trackId = initialTrackId))
    }
  }

  suspend fun deletePlaylist(playlistId: Long) {
    dao.deletePlaylistTracks(playlistId)
    dao.deletePlaylist(playlistId)
  }

  suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) {
    dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId))
  }

  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
    dao.removeTrackFromPlaylist(playlistId, trackId)
  }

  suspend fun saveTrackTagOverride(
    trackId: String,
    title: String,
    artist: String,
    album: String,
    genre: String,
    bpm: Int,
  ) {
    val existing = dao.getTagOverride(trackId)
    dao.upsertTagOverride(
      TrackTagOverrideEntity(
        trackId = trackId,
        title = title.trim(),
        artist = artist.trim(),
        album = album.trim(),
        genre = genre.trim(),
        bpm = bpm.coerceIn(50, 200),
        customArtworkUri = existing?.customArtworkUri,
      )
    )
  }

  /**
   * Copia una imagen elegida del dispositivo hacia almacenamiento interno (`filesDir/custom_artwork`),
   * redimensionada a <= 1024 px en JPEG 88% para carga instantánea sin depender de permisos temporales.
   */
  suspend fun saveTrackCustomArtwork(
    track: Track,
    sourceUri: Uri,
  ): String? =
    withContext(Dispatchers.IO) {
      val artworkDir = File(context.filesDir, CUSTOM_ARTWORK_DIR).apply { mkdirs() }
      val decoded = decodeDownsampledBitmap(sourceUri, maxDimensionPx = 1024) ?: return@withContext null
      val safeId = track.id.hashCode().toUInt().toString(16)
      val outFile = File(artworkDir, "cover_${safeId}_${System.currentTimeMillis()}.jpg")

      val saved =
        try {
          FileOutputStream(outFile).use { out ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
          }
          true
        } catch (_: Throwable) {
          runCatching { outFile.delete() }
          false
        } finally {
          runCatching { decoded.recycle() }
        }

      if (!saved || !outFile.exists()) return@withContext null

      val existing = dao.getTagOverride(track.id)
      deleteOwnedCustomArtworkFile(artworkDir, existing?.customArtworkUri)

      val newUriString = Uri.fromFile(outFile).toString()
      dao.upsertTagOverride(
        TrackTagOverrideEntity(
          trackId = track.id,
          title = existing?.title ?: track.title,
          artist = existing?.artist ?: track.artist,
          album = existing?.album ?: track.album,
          genre = existing?.genre ?: track.genre,
          bpm = (existing?.bpm ?: track.bpm).coerceIn(50, 200),
          customArtworkUri = newUriString,
          updatedAt = System.currentTimeMillis(),
        )
      )
      newUriString
    }

  suspend fun clearTrackCustomArtwork(track: Track) {
    withContext(Dispatchers.IO) {
      val existing = dao.getTagOverride(track.id) ?: return@withContext
      val artworkDir = File(context.filesDir, CUSTOM_ARTWORK_DIR)
      deleteOwnedCustomArtworkFile(artworkDir, existing.customArtworkUri)
      dao.upsertTagOverride(
        existing.copy(
          customArtworkUri = null,
          updatedAt = System.currentTimeMillis(),
        )
      )
    }
  }

  private fun decodeDownsampledBitmap(uri: Uri, maxDimensionPx: Int): Bitmap? =
    runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null

        var sampleSize = 1
        while (rawW / sampleSize > maxDimensionPx || rawH / sampleSize > maxDimensionPx) {
          sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
      }
      .getOrNull()

  private fun deleteOwnedCustomArtworkFile(artworkDir: File, uriString: String?) {
    if (uriString.isNullOrBlank()) return
    runCatching {
      val path = Uri.parse(uriString).path ?: return
      val file = File(path)
      if (file.exists() && file.parentFile?.canonicalPath == artworkDir.canonicalPath) {
        file.delete()
      }
    }
  }

  companion object {
    const val CUSTOM_ARTWORK_DIR = "custom_artwork"
  }

  suspend fun addStreamStation(name: String, url: String, genre: String) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return
    dao.insertStreamStation(
      StreamStationEntity(
        name = name.trim().ifEmpty { "Emisora Personalizada" },
        streamUrl = cleanUrl,
        genre = genre.trim().ifEmpty { "Radio Online" },
        bitrateKbps = 192,
        bpm = 118,
        isBuiltIn = false,
      )
    )
  }

  suspend fun deleteStreamStation(trackId: String) {
    val numericId = trackId.removePrefix("stream_").toLongOrNull() ?: return
    dao.deleteStreamStation(numericId)
  }

  suspend fun saveCustomEqPreset(name: String, bandsMb: List<Int>): String {
    val cleanName = name.trim().ifEmpty { "Mi Preset" }
    val id = "custom_${System.currentTimeMillis()}"
    dao.upsertCustomEqPreset(
      CustomEqPresetEntity(
        id = id,
        name = cleanName,
        bandsSerialized = bandsMb.take(10).joinToString(","),
      )
    )
    return id
  }

  suspend fun deleteCustomEqPreset(presetId: String) {
    dao.deleteCustomEqPreset(presetId)
  }
}

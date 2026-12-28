package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
  @PrimaryKey val trackId: String,
  val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history_entries")
data class HistoryEntryEntity(
  @PrimaryKey val trackId: String,
  val playCount: Int = 1,
  val lastPlayedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_tracks",
  primaryKeys = ["playlistId", "trackId"],
  indices = [Index(value = ["playlistId"])],
)
data class PlaylistTrackCrossRef(
  val playlistId: Long,
  val trackId: String,
  val position: Int = 0,
  val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "track_tag_overrides")
data class TrackTagOverrideEntity(
  @PrimaryKey val trackId: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val bpm: Int,
  val customArtworkUri: String? = null,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "stream_stations")
data class StreamStationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val streamUrl: String,
  val genre: String,
  val bitrateKbps: Int = 128,
  val bpm: Int = 118,
  val isBuiltIn: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "custom_eq_presets")
data class CustomEqPresetEntity(
  @PrimaryKey val id: String,
  val name: String,
  val bandsSerialized: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_streaming_tracks")
data class SavedStreamingTrackEntity(
  @PrimaryKey val trackId: String,
  val streamUrl: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val artworkUrl: String?,
  val bitrateKbps: Int = 320,
  val savedAt: Long = System.currentTimeMillis(),
)

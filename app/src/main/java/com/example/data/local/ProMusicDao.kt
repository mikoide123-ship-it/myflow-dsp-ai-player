package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProMusicDao {

  @Query("SELECT * FROM favorite_tracks ORDER BY addedAt DESC")
  fun observeFavorites(): Flow<List<FavoriteTrackEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addFavorite(entity: FavoriteTrackEntity)

  @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
  suspend fun removeFavorite(trackId: String)

  @Query("SELECT * FROM history_entries ORDER BY lastPlayedAt DESC")
  fun observeHistory(): Flow<List<HistoryEntryEntity>>

  @Query("SELECT * FROM history_entries WHERE trackId = :trackId LIMIT 1")
  suspend fun getHistoryEntry(trackId: String): HistoryEntryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHistory(entity: HistoryEntryEntity)

  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Query("SELECT * FROM playlist_tracks ORDER BY position ASC, addedAt ASC")
  fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(entity: PlaylistEntity): Long

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylist(playlistId: Long)

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun deletePlaylistTracks(playlistId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

  @Query("SELECT * FROM track_tag_overrides")
  fun observeTagOverrides(): Flow<List<TrackTagOverrideEntity>>

  @Query("SELECT * FROM track_tag_overrides WHERE trackId = :trackId LIMIT 1")
  suspend fun getTagOverride(trackId: String): TrackTagOverrideEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTagOverride(entity: TrackTagOverrideEntity)

  @Query("SELECT * FROM stream_stations ORDER BY isBuiltIn DESC, createdAt DESC")
  fun observeStreamStations(): Flow<List<StreamStationEntity>>

  @Query("SELECT COUNT(*) FROM stream_stations")
  suspend fun countStreamStations(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertStreamStation(entity: StreamStationEntity): Long

  @Query("DELETE FROM stream_stations WHERE id = :stationId")
  suspend fun deleteStreamStation(stationId: Long)

  @Query("SELECT * FROM custom_eq_presets ORDER BY createdAt DESC")
  fun observeCustomEqPresets(): Flow<List<CustomEqPresetEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCustomEqPreset(entity: CustomEqPresetEntity)

  @Query("DELETE FROM custom_eq_presets WHERE id = :presetId")
  suspend fun deleteCustomEqPreset(presetId: String)

  @Query("SELECT * FROM saved_streaming_tracks ORDER BY savedAt DESC")
  fun observeSavedStreamingTracks(): Flow<List<SavedStreamingTrackEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSavedStreamingTrack(entity: SavedStreamingTrackEntity)

  @Query("DELETE FROM saved_streaming_tracks WHERE trackId = :trackId")
  suspend fun deleteSavedStreamingTrack(trackId: String)
}

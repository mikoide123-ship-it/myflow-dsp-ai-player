package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      FavoriteTrackEntity::class,
      HistoryEntryEntity::class,
      PlaylistEntity::class,
      PlaylistTrackCrossRef::class,
      TrackTagOverrideEntity::class,
      StreamStationEntity::class,
      CustomEqPresetEntity::class,
      SavedStreamingTrackEntity::class,
    ],
  version = 2,
  exportSchema = false,
)
abstract class ProMusicDatabase : RoomDatabase() {
  abstract fun proMusicDao(): ProMusicDao

  companion object {
    @Volatile private var instance: ProMusicDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `saved_streaming_tracks` (
              `trackId` TEXT NOT NULL,
              `streamUrl` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `artist` TEXT NOT NULL,
              `album` TEXT NOT NULL,
              `genre` TEXT NOT NULL,
              `durationMs` INTEGER NOT NULL,
              `artworkUrl` TEXT,
              `bitrateKbps` INTEGER NOT NULL,
              `savedAt` INTEGER NOT NULL,
              PRIMARY KEY(`trackId`)
            )
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): ProMusicDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                ProMusicDatabase::class.java,
                "promusic_local.db",
              )
              .addMigrations(MIGRATION_1_2)
              .fallbackToDestructiveMigration()
              .build()
              .also { instance = it }
        }
    }
  }
}

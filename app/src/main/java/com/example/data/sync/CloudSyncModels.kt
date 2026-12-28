package com.example.data.sync

import com.example.model.DspSettings
import com.example.model.PlaylistSummary
import com.example.model.SpatialMode

enum class CloudSyncStatus {
  GUEST,
  IDLE,
  SYNCING,
  SYNCED,
  OFFLINE,
  ERROR,
}

data class CloudSyncState(
  val status: CloudSyncStatus = CloudSyncStatus.GUEST,
  val lastSyncedAtMs: Long? = null,
  val errorMessage: String? = null,
  val aiPersonalizationEnabled: Boolean = true,
) {
  val statusLabel: String
    get() =
      when (status) {
        CloudSyncStatus.GUEST -> "Modo invitado · Solo local"
        CloudSyncStatus.IDLE -> "Respaldo listo"
        CloudSyncStatus.SYNCING -> "Sincronizando…"
        CloudSyncStatus.SYNCED -> "Sincronizado en la nube"
        CloudSyncStatus.OFFLINE -> "Sin conexión · Guardado local"
        CloudSyncStatus.ERROR -> errorMessage?.take(64) ?: "Error de sincronización"
      }
}

data class CloudAudioSnapshot(
  val activePresetId: String = "flat",
  val spatialModeId: String = SpatialMode.THX.id,
  val bandLevelsMb: List<Int> = List(10) { 0 },
  val preAmpDb: Float = 0.0f,
  val autoPreAmpEnabled: Boolean = true,
  val bassBoostEnabled: Boolean = true,
  val bassBoostStrength: Int = 250,
  val spatialSurroundEnabled: Boolean = true,
  val spatialStrength: Int = 650,
) {
  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "activePresetId" to activePresetId.take(64),
      "spatialModeId" to spatialModeId.take(32),
      "bandLevelsMb" to List(10) { idx -> bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1200, 1200) },
      "preAmpDb" to preAmpDb.coerceIn(-12.0f, 6.0f).toDouble(),
      "autoPreAmpEnabled" to autoPreAmpEnabled,
      "bassBoostEnabled" to bassBoostEnabled,
      "bassBoostStrength" to bassBoostStrength.coerceIn(0, 1000),
      "spatialSurroundEnabled" to spatialSurroundEnabled,
      "spatialStrength" to spatialStrength.coerceIn(0, 1000),
    )

  companion object {
    fun fromDspSettings(settings: DspSettings): CloudAudioSnapshot =
      CloudAudioSnapshot(
        activePresetId = settings.activePresetId,
        spatialModeId = settings.spatialMode.id,
        bandLevelsMb = List(10) { idx -> settings.bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(-1200, 1200) },
        preAmpDb = settings.preAmpDb.coerceIn(-12.0f, 6.0f),
        autoPreAmpEnabled = settings.autoPreAmpEnabled,
        bassBoostEnabled = settings.bassBoostEnabled,
        bassBoostStrength = settings.bassBoostStrength.coerceIn(0, 1000),
        spatialSurroundEnabled = settings.spatialSurroundEnabled,
        spatialStrength = settings.spatialStrength.coerceIn(0, 1000),
      )

    fun fromFirestoreMap(raw: Map<*, *>?): CloudAudioSnapshot {
      if (raw == null) return CloudAudioSnapshot()
      val rawBands = (raw["bandLevelsMb"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }
      val bands =
        if (rawBands != null && rawBands.size == 10) {
          rawBands.map { it.coerceIn(-1200, 1200) }
        } else {
          List(10) { 0 }
        }
      return CloudAudioSnapshot(
        activePresetId = (raw["activePresetId"] as? String)?.trim()?.take(64).orEmpty().ifBlank { "flat" },
        spatialModeId = SpatialMode.fromId(raw["spatialModeId"] as? String).id,
        bandLevelsMb = bands,
        preAmpDb = ((raw["preAmpDb"] as? Number)?.toFloat() ?: 0.0f).coerceIn(-12.0f, 6.0f),
        autoPreAmpEnabled = (raw["autoPreAmpEnabled"] as? Boolean) ?: true,
        bassBoostEnabled = (raw["bassBoostEnabled"] as? Boolean) ?: true,
        bassBoostStrength = ((raw["bassBoostStrength"] as? Number)?.toInt() ?: 250).coerceIn(0, 1000),
        spatialSurroundEnabled = (raw["spatialSurroundEnabled"] as? Boolean) ?: true,
        spatialStrength = ((raw["spatialStrength"] as? Number)?.toInt() ?: 650).coerceIn(0, 1000),
      )
    }
  }
}

data class CloudPlaylistRef(
  val name: String,
  val trackIds: List<String>,
) {
  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "name" to name.trim().take(64),
      "trackIds" to trackIds.take(200),
    )

  companion object {
    fun fromSummary(summary: PlaylistSummary): CloudPlaylistRef =
      CloudPlaylistRef(name = summary.name.trim().take(64), trackIds = summary.trackIds.take(200))

    fun fromFirestoreMap(raw: Map<*, *>): CloudPlaylistRef? {
      val name = (raw["name"] as? String)?.trim()?.take(64)?.takeIf { it.isNotEmpty() } ?: return null
      val ids =
        (raw["trackIds"] as? List<*>)
          ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
          ?.take(200)
          .orEmpty()
      return CloudPlaylistRef(name = name, trackIds = ids)
    }
  }
}

data class CloudLibrarySnapshot(
  val favoriteTrackIds: List<String> = emptyList(),
  val playlists: List<CloudPlaylistRef> = emptyList(),
) {
  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "favoriteTrackIds" to favoriteTrackIds.distinct().take(500),
      "playlists" to playlists.take(100).map { it.toFirestoreMap() },
    )

  companion object {
    fun fromFirestoreMap(raw: Map<*, *>?): CloudLibrarySnapshot {
      if (raw == null) return CloudLibrarySnapshot()
      val favs =
        (raw["favoriteTrackIds"] as? List<*>)
          ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
          ?.distinct()
          ?.take(500)
          .orEmpty()
      val pls =
        (raw["playlists"] as? List<*>)
          ?.mapNotNull { (it as? Map<*, *>)?.let(CloudPlaylistRef::fromFirestoreMap) }
          ?.take(100)
          .orEmpty()
      return CloudLibrarySnapshot(favoriteTrackIds = favs, playlists = pls)
    }
  }
}

data class CloudUiPreferencesSnapshot(
  val staticVisualMode: Boolean = false,
  val aiPersonalizationEnabled: Boolean = true,
) {
  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "staticVisualMode" to staticVisualMode,
      "aiPersonalizationEnabled" to aiPersonalizationEnabled,
    )

  companion object {
    fun fromFirestoreMap(raw: Map<*, *>?): CloudUiPreferencesSnapshot {
      if (raw == null) return CloudUiPreferencesSnapshot()
      return CloudUiPreferencesSnapshot(
        staticVisualMode = (raw["staticVisualMode"] as? Boolean) ?: false,
        aiPersonalizationEnabled = (raw["aiPersonalizationEnabled"] as? Boolean) ?: true,
      )
    }
  }
}

/**
 * Documento ligero de respaldo por usuario almacenado en Cloud Firestore (`users/{uid}`).
 * Room y DataStore permanecen siempre como fuente de verdad local.
 */
data class UserCloudBackup(
  val uid: String,
  val displayName: String,
  val updatedAt: Long,
  val audio: CloudAudioSnapshot = CloudAudioSnapshot(),
  val library: CloudLibrarySnapshot = CloudLibrarySnapshot(),
  val uiPreferences: CloudUiPreferencesSnapshot = CloudUiPreferencesSnapshot(),
  val recentAudiusSearches: List<String> = emptyList(),
) {
  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "uid" to uid,
      "displayName" to displayName.trim().take(80),
      "updatedAt" to updatedAt.coerceAtLeast(1L),
      "audio" to audio.toFirestoreMap(),
      "library" to library.toFirestoreMap(),
      "uiPreferences" to uiPreferences.toFirestoreMap(),
      "recentAudiusSearches" to
        recentAudiusSearches
          .map { it.trim().take(80) }
          .filter { it.isNotEmpty() }
          .distinct()
          .take(MAX_RECENT_SEARCHES),
    )

  companion object {
    const val MAX_RECENT_SEARCHES = 10

    fun fromFirestoreMap(uid: String, raw: Map<String, Any?>?): UserCloudBackup? {
      if (raw == null) return null
      val updatedAt = (raw["updatedAt"] as? Number)?.toLong() ?: return null
      if (updatedAt <= 0L) return null
      val docUid = (raw["uid"] as? String)?.takeIf { it.isNotBlank() } ?: uid
      val displayName = (raw["displayName"] as? String)?.trim()?.take(80).orEmpty()
      val recentSearches =
        (raw["recentAudiusSearches"] as? List<*>)
          ?.mapNotNull { (it as? String)?.trim()?.take(80)?.takeIf { s -> s.isNotEmpty() } }
          ?.distinct()
          ?.take(MAX_RECENT_SEARCHES)
          .orEmpty()
      return UserCloudBackup(
        uid = docUid,
        displayName = displayName,
        updatedAt = updatedAt,
        audio = CloudAudioSnapshot.fromFirestoreMap(raw["audio"] as? Map<*, *>),
        library = CloudLibrarySnapshot.fromFirestoreMap(raw["library"] as? Map<*, *>),
        uiPreferences = CloudUiPreferencesSnapshot.fromFirestoreMap(raw["uiPreferences"] as? Map<*, *>),
        recentAudiusSearches = recentSearches,
      )
    }
  }
}

sealed interface CloudSyncResolution {
  data class ApplyRemote(val remote: UserCloudBackup) : CloudSyncResolution
  data class PushLocal(val local: UserCloudBackup) : CloudSyncResolution
}

/**
 * Resolución determinista de conflictos Last-Write-Wins basada en [UserCloudBackup.updatedAt].
 */
object CloudSyncConflictResolver {
  fun resolve(local: UserCloudBackup, remote: UserCloudBackup?): CloudSyncResolution {
    if (remote == null) return CloudSyncResolution.PushLocal(local)
    return if (remote.updatedAt > local.updatedAt) {
      CloudSyncResolution.ApplyRemote(remote)
    } else {
      CloudSyncResolution.PushLocal(local)
    }
  }
}

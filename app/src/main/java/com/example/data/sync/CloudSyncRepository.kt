package com.example.data.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fuente remota abstracta de respaldo para `users/{uid}` en Cloud Firestore,
 * permitiendo pruebas unitarias puras sin depender de red ni credenciales reales.
 */
interface FirestoreBackupDataSource {
  fun isAvailable(): Boolean
  suspend fun fetchUserBackup(uid: String): UserCloudBackup?
  suspend fun saveUserBackup(backup: UserCloudBackup)
}

class FirebaseFirestoreBackupDataSource(
  private val appContext: Context,
) : FirestoreBackupDataSource {

  companion object {
    const val COLLECTION_USERS = "users"
  }

  override fun isAvailable(): Boolean {
    return runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)
  }

  override suspend fun fetchUserBackup(uid: String): UserCloudBackup? {
    if (!isAvailable() || uid.isBlank()) return null
    val snapshot =
      FirebaseFirestore.getInstance()
        .collection(COLLECTION_USERS)
        .document(uid)
        .get()
        .awaitNonBlocking()
    if (!snapshot.exists()) return null
    return UserCloudBackup.fromFirestoreMap(uid = uid, raw = snapshot.data)
  }

  override suspend fun saveUserBackup(backup: UserCloudBackup) {
    if (!isAvailable() || backup.uid.isBlank()) return
    FirebaseFirestore.getInstance()
      .collection(COLLECTION_USERS)
      .document(backup.uid)
      .set(backup.toFirestoreMap(), SetOptions.merge())
      .awaitNonBlocking()
  }
}

sealed interface CloudSyncOutcome {
  data class RestoredFromCloud(
    val backup: UserCloudBackup,
    val syncedAtMs: Long,
  ) : CloudSyncOutcome

  data class UploadedToCloud(
    val backup: UserCloudBackup,
    val syncedAtMs: Long,
  ) : CloudSyncOutcome

  data class Offline(val reason: String) : CloudSyncOutcome
  data class Unavailable(val reason: String) : CloudSyncOutcome
  data class Error(val message: String) : CloudSyncOutcome
}

/**
 * Repositorio desacoplado de sincronización en segundo plano (`users/{uid}`).
 *
 * - Opera siempre en [ioDispatcher] (nunca bloquea el hilo principal ni la reproducción).
 * - Room y DataStore siguen siendo la fuente de verdad local; Firestore es respaldo/espejo.
 * - Aplica resolución Last-Write-Wins mediante [CloudSyncConflictResolver] con `updatedAt`.
 */
class CloudSyncRepository(
  private val dataSource: FirestoreBackupDataSource,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  constructor(
    context: Context,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  ) : this(
    dataSource = FirebaseFirestoreBackupDataSource(context.applicationContext),
    ioDispatcher = ioDispatcher,
  )

  suspend fun syncUserBackup(localBackup: UserCloudBackup): CloudSyncOutcome =
    withContext(ioDispatcher) {
      if (localBackup.uid.isBlank()) {
        return@withContext CloudSyncOutcome.Unavailable("Sesión en modo invitado.")
      }
      if (!dataSource.isAvailable()) {
        return@withContext CloudSyncOutcome.Unavailable(
          "Firebase no configurado localmente; tus datos permanecen a salvo en el dispositivo."
        )
      }

      try {
        val remote = dataSource.fetchUserBackup(localBackup.uid)
        when (val resolution = CloudSyncConflictResolver.resolve(local = localBackup, remote = remote)) {
          is CloudSyncResolution.ApplyRemote -> {
            CloudSyncOutcome.RestoredFromCloud(
              backup = resolution.remote,
              syncedAtMs = clock(),
            )
          }
          is CloudSyncResolution.PushLocal -> {
            dataSource.saveUserBackup(resolution.local)
            CloudSyncOutcome.UploadedToCloud(
              backup = resolution.local,
              syncedAtMs = clock(),
            )
          }
        }
      } catch (err: Exception) {
        if (isOfflineException(err)) {
          CloudSyncOutcome.Offline("Sin conexión; los cambios se sincronizarán al volver en línea.")
        } else {
          CloudSyncOutcome.Error(err.message ?: "No se pudo sincronizar con Cloud Firestore.")
        }
      }
    }

  suspend fun pushLocalBackup(localBackup: UserCloudBackup): CloudSyncOutcome =
    withContext(ioDispatcher) {
      if (localBackup.uid.isBlank()) {
        return@withContext CloudSyncOutcome.Unavailable("Sesión en modo invitado.")
      }
      if (!dataSource.isAvailable()) {
        return@withContext CloudSyncOutcome.Unavailable("Firebase no configurado localmente.")
      }
      try {
        dataSource.saveUserBackup(localBackup)
        CloudSyncOutcome.UploadedToCloud(backup = localBackup, syncedAtMs = clock())
      } catch (err: Exception) {
        if (isOfflineException(err)) {
          CloudSyncOutcome.Offline("Sin conexión; respaldo guardado localmente.")
        } else {
          CloudSyncOutcome.Error(err.message ?: "Error al respaldar en Cloud Firestore.")
        }
      }
    }

  private fun isOfflineException(err: Throwable): Boolean {
    if (err is IOException) return true
    if (err is FirebaseFirestoreException && err.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
      return true
    }
    val msg = err.message.orEmpty().lowercase()
    return msg.contains("offline") || msg.contains("unavailable") || msg.contains("network")
  }
}

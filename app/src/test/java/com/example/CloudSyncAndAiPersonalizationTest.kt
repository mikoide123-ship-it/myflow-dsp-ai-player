package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.GeminiAgentProtocol
import com.example.data.ai.GeminiAudioAgentContext
import com.example.data.ai.GeminiUserPersonalizationContext
import com.example.data.local.SettingsDataStore
import com.example.data.sync.CloudAudioSnapshot
import com.example.data.sync.CloudLibrarySnapshot
import com.example.data.sync.CloudPlaylistRef
import com.example.data.sync.CloudSyncConflictResolver
import com.example.data.sync.CloudSyncOutcome
import com.example.data.sync.CloudSyncRepository
import com.example.data.sync.CloudSyncResolution
import com.example.data.sync.CloudUiPreferencesSnapshot
import com.example.data.sync.FirestoreBackupDataSource
import com.example.data.sync.UserCloudBackup
import com.example.model.SpatialMode
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncAndAiPersonalizationTest {

  @get:Rule val tempFolder = TemporaryFolder()

  private class FakeFirestoreDataSource(
    var available: Boolean = true,
    var simulateOffline: Boolean = false,
  ) : FirestoreBackupDataSource {
    val store = mutableMapOf<String, UserCloudBackup>()
    var saveCount = 0

    override fun isAvailable(): Boolean = available

    override suspend fun fetchUserBackup(uid: String): UserCloudBackup? {
      if (simulateOffline) throw IOException("Network offline")
      return store[uid]
    }

    override suspend fun saveUserBackup(backup: UserCloudBackup) {
      if (simulateOffline) throw IOException("Network offline")
      saveCount++
      store[backup.uid] = backup
    }
  }

  @Test
  fun `last write wins conflict resolver and repository handle remote newer local newer offline and guest`() =
    runBlocking {
      val fakeDs = FakeFirestoreDataSource()
      val repo = CloudSyncRepository(dataSource = fakeDs, ioDispatcher = Dispatchers.Unconfined, clock = { 9999L })

      val localOlder =
        UserCloudBackup(
          uid = "uid_123",
          displayName = "Alex",
          updatedAt = 1_000L,
          audio = CloudAudioSnapshot(activePresetId = "flat", spatialModeId = SpatialMode.THX.id),
        )
      val remoteNewer =
        UserCloudBackup(
          uid = "uid_123",
          displayName = "Alex",
          updatedAt = 2_000L,
          audio =
            CloudAudioSnapshot(
              activePresetId = "spatial_cinema",
              spatialModeId = SpatialMode.LIVE_AUDITORIUM.id,
              bandLevelsMb = listOf(400, 300, 100, 0, -100, 100, 200, 300, 200, 100),
            ),
          recentAudiusSearches = listOf("salsa clasica", "corridos belicos"),
        )

      assertTrue(CloudSyncConflictResolver.resolve(localOlder, remoteNewer) is CloudSyncResolution.ApplyRemote)
      assertTrue(CloudSyncConflictResolver.resolve(remoteNewer, localOlder) is CloudSyncResolution.PushLocal)
      assertTrue(CloudSyncConflictResolver.resolve(localOlder, null) is CloudSyncResolution.PushLocal)

      // 1. Remote más reciente -> RestoredFromCloud sin sobrescribir nube
      fakeDs.store["uid_123"] = remoteNewer
      val restoreOutcome = repo.syncUserBackup(localOlder)
      assertTrue(restoreOutcome is CloudSyncOutcome.RestoredFromCloud)
      val restored = (restoreOutcome as CloudSyncOutcome.RestoredFromCloud).backup
      assertEquals("spatial_cinema", restored.audio.activePresetId)
      assertEquals(SpatialMode.LIVE_AUDITORIUM.id, restored.audio.spatialModeId)
      assertEquals(0, fakeDs.saveCount)

      // 2. Local más reciente -> UploadedToCloud
      val localNewer = remoteNewer.copy(updatedAt = 3_000L, recentAudiusSearches = listOf("cumbia sonidera"))
      val uploadOutcome = repo.syncUserBackup(localNewer)
      assertTrue(uploadOutcome is CloudSyncOutcome.UploadedToCloud)
      assertEquals(1, fakeDs.saveCount)
      assertEquals(listOf("cumbia sonidera"), fakeDs.store["uid_123"]?.recentAudiusSearches)

      // 3. Sin conexión -> Offline (no lanza excepción ni bloquea)
      fakeDs.simulateOffline = true
      val offlineOutcome = repo.syncUserBackup(localNewer)
      assertTrue(offlineOutcome is CloudSyncOutcome.Offline)

      // 4. Modo invitado (uid vacío) -> Unavailable
      val guestOutcome = repo.syncUserBackup(localNewer.copy(uid = ""))
      assertTrue(guestOutcome is CloudSyncOutcome.Unavailable)
    }

  @Test
  fun `user cloud backup firestore map serialization round trips cleanly with bounds`() {
    val original =
      UserCloudBackup(
        uid = "user_abc",
        displayName = "Carlos",
        updatedAt = 1_700_000_000L,
        audio =
          CloudAudioSnapshot(
            activePresetId = "bass_arena",
            spatialModeId = SpatialMode.MODE_360.id,
            bandLevelsMb = listOf(600, 500, 300, 100, 0, 100, 200, 300, 200, 100),
            preAmpDb = -1.5f,
            autoPreAmpEnabled = true,
            bassBoostEnabled = true,
            bassBoostStrength = 800,
            spatialSurroundEnabled = true,
            spatialStrength = 750,
          ),
        library =
          CloudLibrarySnapshot(
            favoriteTrackIds = listOf("audius_1", "local_2"),
            playlists = listOf(CloudPlaylistRef("Gym Mix", listOf("audius_1", "local_2"))),
          ),
        uiPreferences =
          CloudUiPreferencesSnapshot(
            staticVisualMode = true,
            aiPersonalizationEnabled = false,
          ),
        recentAudiusSearches = (1..14).map { "query_$it" },
      )

    val map = original.toFirestoreMap()
    val decoded = UserCloudBackup.fromFirestoreMap("user_abc", map)
    assertNotNull(decoded)
    assertEquals("bass_arena", decoded!!.audio.activePresetId)
    assertEquals(SpatialMode.MODE_360.id, decoded.audio.spatialModeId)
    assertEquals(10, decoded.audio.bandLevelsMb.size)
    assertEquals(-1.5f, decoded.audio.preAmpDb, 0.01f)
    assertEquals(listOf("audius_1", "local_2"), decoded.library.favoriteTrackIds)
    assertEquals(1, decoded.library.playlists.size)
    assertTrue(decoded.uiPreferences.staticVisualMode)
    assertFalse(decoded.uiPreferences.aiPersonalizationEnabled)
    assertEquals(10, decoded.recentAudiusSearches.size)
  }

  @Test
  fun `viernes ai injects personalization block only when signed in and enabled`() {
    val baseContext =
      GeminiAudioAgentContext(
        currentTrackTitle = "Noche en CDMX",
        currentTrackArtist = "MyFlow",
        currentTrackGenre = "Electronic",
        currentBandsDb = List(10) { 0f },
        bassBoostStrength = 300,
        spatialEnabled = true,
        offlineModeEnabled = false,
        localCatalogSample = emptyList(),
        userPersonalization = null,
      )

    // Modo invitado o personalización desactivada -> sin bloque de perfil
    val guestInstruction = GeminiAgentProtocol.buildSystemInstruction(baseContext)
    assertFalse(guestInstruction.contains("PERFIL PERSONALIZADO DEL USUARIO"))

    // Sesión iniciada + personalización activa -> inyecta nombre corto, preset y búsquedas recientes
    val personalizedContext =
      baseContext.copy(
        userPersonalization =
          GeminiUserPersonalizationContext(
            shortName = "Miguel",
            preferredEqPreset = "Bass Arena (THX)",
            recentAudiusSearches = listOf("cumbia sonidera", "salsa dura"),
          )
      )
    val personalizedInstruction = GeminiAgentProtocol.buildSystemInstruction(personalizedContext)
    assertTrue(personalizedInstruction.contains("PERFIL PERSONALIZADO DEL USUARIO"))
    assertTrue(personalizedInstruction.contains("Usuario: Miguel"))
    assertTrue(personalizedInstruction.contains("Preset EQ preferido: Bass Arena (THX)"))
    assertTrue(personalizedInstruction.contains("cumbia sonidera, salsa dura"))
  }

  @Test
  fun `datastore caps recent audius searches to 10 and applies cloud backup snapshot`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(tempFolder.newFolder("cloud_sync_ds"), "test.preferences_pb") },
        )
      val store = SettingsDataStore(context, dataStore)

      // Guardar 12 búsquedas -> debe conservar solo las últimas 10 sin duplicados
      for (i in 1..12) {
        store.recordRecentAudiusSearch("busqueda_$i")
      }
      store.recordRecentAudiusSearch("BUSQUEDA_12")
      val searches = store.recentAudiusSearches.first()
      assertEquals(10, searches.size)
      assertEquals("BUSQUEDA_12", searches.first())

      // Aplicar snapshot de la nube
      val backup =
        UserCloudBackup(
          uid = "uid_cloud",
          displayName = "Miguel",
          updatedAt = 5_000L,
          audio =
            CloudAudioSnapshot(
              activePresetId = "vocal_clarity",
              spatialModeId = SpatialMode.MODE_3D.id,
              bandLevelsMb = listOf(0, 100, 200, 300, 400, 500, 300, 200, 100, 0),
              preAmpDb = -2.5f,
            ),
          uiPreferences =
            CloudUiPreferencesSnapshot(
              staticVisualMode = true,
              aiPersonalizationEnabled = false,
            ),
          recentAudiusSearches = listOf("baladas pop", "salsa"),
        )
      store.applyCloudBackupSnapshot(backup)

      val dsp = store.dspSettings.first()
      assertEquals("vocal_clarity", dsp.activePresetId)
      assertEquals(SpatialMode.MODE_3D, dsp.spatialMode)
      assertEquals(-2.5f, dsp.preAmpDb, 0.01f)
      assertTrue(store.staticVisualMode.first())
      assertFalse(store.aiPersonalizationEnabled.first())
      assertEquals(listOf("baladas pop", "salsa"), store.recentAudiusSearches.first())
    } finally {
      scope.cancel()
    }
  }
}

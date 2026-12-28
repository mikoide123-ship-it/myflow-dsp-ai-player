package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.DspPresetProfile
import com.example.audio.DspPresets
import com.example.data.sync.UserCloudBackup
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DeviceAcousticProfile
import com.example.model.DspSettings
import com.example.model.EqPreset
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.model.SpatialMode
import com.example.model.UserProfile
import com.example.model.VisualizerMode
import com.example.model.WinampSkin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dspDataStore: DataStore<Preferences> by preferencesDataStore(name = "promusic_dsp")

object BuiltInEqPresets {
  val bandLabels = DspPresets.bandLabels

  val all: List<EqPreset> = DspPresets.toEqPresets()
}

class SettingsDataStore(
  private val context: Context,
  private val dataStore: DataStore<Preferences> = context.dspDataStore,
) {

  private object Keys {
    val DSP_ENABLED = booleanPreferencesKey("dsp_master_enabled")
    val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
    val ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
    val BAND_LEVELS = stringPreferencesKey("band_levels_mb")
    val PRE_AMP_DB = floatPreferencesKey("pre_amp_db")
    val AUTO_PRE_AMP = booleanPreferencesKey("auto_pre_amp_enabled")
    val BASS_BOOST_ENABLED = booleanPreferencesKey("bass_boost_enabled")
    val BASS_BOOST = intPreferencesKey("bass_boost_strength")
    val SPATIAL_ENABLED = booleanPreferencesKey("spatial_surround_enabled")
    val SPATIAL_STRENGTH = intPreferencesKey("spatial_strength")
    val SPATIAL_MODE = stringPreferencesKey("spatial_mode")
    val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
    val GAPLESS_ENABLED = booleanPreferencesKey("gapless_enabled")
    val OFFLINE_MODE = booleanPreferencesKey("offline_mode_enabled")
    val WINAMP_SKIN = stringPreferencesKey("selected_winamp_skin")
    val VISUALIZER_MODE = stringPreferencesKey("visualizer_mode")
    val USER_IS_SIGNED_IN = booleanPreferencesKey("user_is_signed_in")
    val USER_UID = stringPreferencesKey("user_uid")
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val USER_PHOTO_URL = stringPreferencesKey("user_photo_url")
    val USER_PROVIDER = stringPreferencesKey("user_provider")
    val USER_GEMINI_API_KEY = stringPreferencesKey("user_gemini_api_key")
    val STATIC_VISUAL_MODE = booleanPreferencesKey("static_visual_mode")
    val HAS_SEEN_WELCOME_ONBOARDING = booleanPreferencesKey("has_seen_welcome_onboarding")
    val INVERT_HORIZONTAL_SWIPE = booleanPreferencesKey("invert_horizontal_swipe")
    val FLOATING_BUBBLE_ENABLED = booleanPreferencesKey("floating_bubble_enabled")
    val AI_PERSONALIZATION_ENABLED = booleanPreferencesKey("ai_personalization_enabled")
    val RECENT_AUDIUS_SEARCHES = stringPreferencesKey("recent_audius_searches_json")
    val LOCAL_BACKUP_UPDATED_AT = longPreferencesKey("local_backup_updated_at")
    val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
  }

  private val profileJson = Json { ignoreUnknownKeys = true }

  val dspSettings: Flow<DspSettings> =
    dataStore.data.map { prefs ->
      val parsedBands =
        prefs[Keys.BAND_LEVELS]
          ?.split(",")
          ?.mapNotNull { it.trim().toIntOrNull()?.coerceIn(-1200, 1200) }
          ?.takeIf { it.size == 10 } ?: List(10) { 0 }

      val skin =
        prefs[Keys.WINAMP_SKIN]?.let { name -> WinampSkin.entries.firstOrNull { it.name == name } }
          ?: WinampSkin.CLASSIC_NEON

      val visMode =
        prefs[Keys.VISUALIZER_MODE]?.let { name ->
          VisualizerMode.entries.firstOrNull { it.name == name }
        } ?: VisualizerMode.SPECTRUM_BARS

      val rawPresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: DspPresets.ID_FLAT
      val resolvedPresetId = DspPresets.findById(rawPresetId)?.id ?: rawPresetId
      val resolvedSpatialMode = SpatialMode.fromId(prefs[Keys.SPATIAL_MODE])

      DspSettings(
        dspEnabled = prefs[Keys.DSP_ENABLED] ?: true,
        eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
        activePresetId = resolvedPresetId,
        bandLevelsMb = parsedBands,
        preAmpDb = (prefs[Keys.PRE_AMP_DB] ?: 0.0f).coerceIn(-12.0f, 6.0f),
        autoPreAmpEnabled = prefs[Keys.AUTO_PRE_AMP] ?: true,
        bassBoostEnabled = prefs[Keys.BASS_BOOST_ENABLED] ?: true,
        bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: 250).coerceIn(0, 1000),
        spatialSurroundEnabled = prefs[Keys.SPATIAL_ENABLED] ?: true,
        spatialStrength = (prefs[Keys.SPATIAL_STRENGTH] ?: 650).coerceIn(0, 1000),
        spatialMode = resolvedSpatialMode,
        crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 4).coerceIn(0, 12),
        gaplessEnabled = prefs[Keys.GAPLESS_ENABLED] ?: true,
        offlineModeEnabled = prefs[Keys.OFFLINE_MODE] ?: false,
        selectedSkin = skin,
        visualizerMode = visMode,
      )
    }

  suspend fun setDspEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.DSP_ENABLED] = enabled }
  }

  suspend fun setEqEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.EQ_ENABLED] = enabled }
  }

  suspend fun setBassBoostEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.BASS_BOOST_ENABLED] = enabled }
  }

  suspend fun updateEqPreset(presetId: String, bandLevelsMb: List<Int>) {
    val clean = bandLevelsMb.take(10).map { it.coerceIn(-1200, 1200) }
    dataStore.edit { prefs ->
      prefs[Keys.DSP_ENABLED] = true
      prefs[Keys.EQ_ENABLED] = true
      prefs[Keys.ACTIVE_PRESET_ID] = presetId
      prefs[Keys.BAND_LEVELS] = clean.joinToString(",")
    }
  }

  suspend fun applyPresetProfile(profile: DspPresetProfile) {
    val clean = profile.toEqPreset().bandLevelsMb.take(10).map { it.coerceIn(-1200, 1200) }
    dataStore.edit { prefs ->
      prefs[Keys.DSP_ENABLED] = true
      prefs[Keys.EQ_ENABLED] = true
      prefs[Keys.ACTIVE_PRESET_ID] = profile.id
      prefs[Keys.BAND_LEVELS] = clean.joinToString(",")
      prefs[Keys.BASS_BOOST_ENABLED] = profile.bassBoostEnabled
      prefs[Keys.BASS_BOOST] = profile.bassBoostStrength.coerceIn(0, 1000)
      prefs[Keys.SPATIAL_ENABLED] = profile.spatialEnabled
      prefs[Keys.SPATIAL_STRENGTH] = profile.spatialStrength.coerceIn(0, 1000)
    }
  }

  suspend fun applyAiEqualizerConfig(
    presetId: String,
    bandLevelsMb: List<Int>,
    bassBoostStrength: Int,
    spatialSurroundEnabled: Boolean,
    preAmpDb: Float? = null,
    autoPreAmpEnabled: Boolean? = null,
  ) {
    val clean = bandLevelsMb.take(10).map { it.coerceIn(-1200, 1200) }
    val cleanBass = bassBoostStrength.coerceIn(0, 1000)
    dataStore.edit { prefs ->
      prefs[Keys.DSP_ENABLED] = true
      prefs[Keys.EQ_ENABLED] = true
      prefs[Keys.ACTIVE_PRESET_ID] = presetId
      prefs[Keys.BAND_LEVELS] = clean.joinToString(",")
      prefs[Keys.BASS_BOOST_ENABLED] = cleanBass > 0
      prefs[Keys.BASS_BOOST] = cleanBass
      prefs[Keys.SPATIAL_ENABLED] = spatialSurroundEnabled
      if (preAmpDb != null && preAmpDb.isFinite()) {
        prefs[Keys.PRE_AMP_DB] = preAmpDb.coerceIn(-12.0f, 6.0f)
      }
      if (autoPreAmpEnabled != null) {
        prefs[Keys.AUTO_PRE_AMP] = autoPreAmpEnabled
      }
    }
  }

  suspend fun setPreAmpDb(preAmpDb: Float) {
    val clean = if (preAmpDb.isFinite()) preAmpDb.coerceIn(-12.0f, 6.0f) else 0.0f
    dataStore.edit { it[Keys.PRE_AMP_DB] = clean }
  }

  suspend fun setAutoPreAmpEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.AUTO_PRE_AMP] = enabled }
  }

  suspend fun saveDeviceAcousticProfile(
    device: AudioOutputDeviceInfo,
    settings: DspSettings,
  ) {
    val profile =
      DeviceAcousticProfile(
        profileKey = device.profileKey,
        categoryId = device.category.id,
        deviceName = device.deviceName,
        dspEnabled = settings.dspEnabled,
        eqEnabled = settings.eqEnabled,
        presetId = settings.activePresetId,
        bandLevelsMb = settings.bandLevelsMb.take(10).map { it.coerceIn(-1200, 1200) },
        preAmpDb = settings.preAmpDb.coerceIn(-12.0f, 6.0f),
        autoPreAmpEnabled = settings.autoPreAmpEnabled,
        bassBoostEnabled = settings.bassBoostEnabled,
        bassBoostStrength = settings.bassBoostStrength.coerceIn(0, 1000),
        spatialSurroundEnabled = settings.spatialSurroundEnabled,
        spatialStrength = settings.spatialStrength.coerceIn(0, 1000),
        spatialModeId = settings.spatialMode.id,
      )
    val encoded = runCatching { profileJson.encodeToString(profile) }.getOrNull() ?: return
    val deviceKey = stringPreferencesKey("device_profile_${device.profileKey}")
    val categoryKey = stringPreferencesKey("device_cat_${device.category.id}")
    dataStore.edit { prefs ->
      prefs[deviceKey] = encoded
      prefs[categoryKey] = encoded
    }
  }

  suspend fun loadDeviceAcousticProfile(device: AudioOutputDeviceInfo): DeviceAcousticProfile? {
    val prefs = dataStore.data.first()
    val deviceKey = stringPreferencesKey("device_profile_${device.profileKey}")
    val categoryKey = stringPreferencesKey("device_cat_${device.category.id}")
    val raw = prefs[deviceKey] ?: prefs[categoryKey] ?: return null
    return runCatching { profileJson.decodeFromString<DeviceAcousticProfile>(raw) }.getOrNull()
  }

  suspend fun applyDeviceAcousticProfile(profile: DeviceAcousticProfile) {
    val cleanBands =
      if (profile.bandLevelsMb.size == 10) {
        profile.bandLevelsMb.map { it.coerceIn(-1200, 1200) }
      } else {
        List(10) { 0 }
      }
    dataStore.edit { prefs ->
      prefs[Keys.DSP_ENABLED] = profile.dspEnabled
      prefs[Keys.EQ_ENABLED] = profile.eqEnabled
      prefs[Keys.ACTIVE_PRESET_ID] = profile.presetId
      prefs[Keys.BAND_LEVELS] = cleanBands.joinToString(",")
      prefs[Keys.PRE_AMP_DB] = profile.preAmpDb.coerceIn(-12.0f, 6.0f)
      prefs[Keys.AUTO_PRE_AMP] = profile.autoPreAmpEnabled
      prefs[Keys.BASS_BOOST_ENABLED] = profile.bassBoostEnabled
      prefs[Keys.BASS_BOOST] = profile.bassBoostStrength.coerceIn(0, 1000)
      prefs[Keys.SPATIAL_ENABLED] = profile.spatialSurroundEnabled
      prefs[Keys.SPATIAL_STRENGTH] = profile.spatialStrength.coerceIn(0, 1000)
      prefs[Keys.SPATIAL_MODE] = SpatialMode.fromId(profile.spatialModeId).id
    }
  }

  suspend fun updateBandLevel(bandIndex: Int, levelMb: Int) {
    if (bandIndex !in 0..9) return
    dataStore.edit { prefs ->
      val current =
        prefs[Keys.BAND_LEVELS]
          ?.split(",")
          ?.mapNotNull { it.trim().toIntOrNull() }
          ?.toMutableList()
          ?.takeIf { it.size == 10 } ?: MutableList(10) { 0 }
      current[bandIndex] = levelMb.coerceIn(-1200, 1200)
      prefs[Keys.ACTIVE_PRESET_ID] = "manual"
      prefs[Keys.BAND_LEVELS] = current.joinToString(",")
    }
  }

  suspend fun setBassBoost(strength: Int) {
    val clean = strength.coerceIn(0, 1000)
    dataStore.edit { prefs ->
      prefs[Keys.BASS_BOOST] = clean
      if (clean > 0) {
        prefs[Keys.BASS_BOOST_ENABLED] = true
      }
    }
  }

  suspend fun setSpatialSurround(enabled: Boolean) {
    dataStore.edit { it[Keys.SPATIAL_ENABLED] = enabled }
  }

  suspend fun setSpatialStrength(strength: Int) {
    dataStore.edit { it[Keys.SPATIAL_STRENGTH] = strength.coerceIn(0, 1000) }
  }

  suspend fun setSpatialMode(mode: SpatialMode) {
    dataStore.edit { it[Keys.SPATIAL_MODE] = mode.id }
  }

  suspend fun setCrossfadeSeconds(seconds: Int) {
    dataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
  }

  suspend fun setGaplessEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.GAPLESS_ENABLED] = enabled }
  }

  suspend fun setOfflineMode(enabled: Boolean) {
    dataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
  }

  suspend fun setWinampSkin(skin: WinampSkin) {
    dataStore.edit { it[Keys.WINAMP_SKIN] = skin.name }
  }

  suspend fun setVisualizerMode(mode: VisualizerMode) {
    dataStore.edit { it[Keys.VISUALIZER_MODE] = mode.name }
  }

  val staticVisualMode: Flow<Boolean> =
    dataStore.data.map { prefs -> prefs[Keys.STATIC_VISUAL_MODE] ?: false }

  suspend fun setStaticVisualMode(enabled: Boolean) {
    dataStore.edit { it[Keys.STATIC_VISUAL_MODE] = enabled }
  }

  val hasSeenWelcomeOnboarding: Flow<Boolean> =
    dataStore.data.map { prefs -> prefs[Keys.HAS_SEEN_WELCOME_ONBOARDING] ?: false }

  suspend fun setHasSeenWelcomeOnboarding(seen: Boolean) {
    dataStore.edit { it[Keys.HAS_SEEN_WELCOME_ONBOARDING] = seen }
  }

  val invertHorizontalSwipe: Flow<Boolean> =
    dataStore.data.map { prefs -> prefs[Keys.INVERT_HORIZONTAL_SWIPE] ?: false }

  suspend fun setInvertHorizontalSwipe(inverted: Boolean) {
    dataStore.edit { it[Keys.INVERT_HORIZONTAL_SWIPE] = inverted }
  }

  val floatingBubbleEnabled: Flow<Boolean> =
    dataStore.data.map { prefs -> prefs[Keys.FLOATING_BUBBLE_ENABLED] ?: false }

  suspend fun setFloatingBubbleEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.FLOATING_BUBBLE_ENABLED] = enabled }
  }

  val localLyrics: Flow<Map<String, String>> =
    dataStore.data.map { prefs ->
      prefs.asMap()
        .entries
        .mapNotNull { (key, value) ->
          val keyName = key.name
          if (keyName.startsWith("lyrics_") && value is String) {
            keyName.removePrefix("lyrics_") to value
          } else {
            null
          }
        }
        .toMap()
    }

  suspend fun saveTrackLyrics(trackId: String, lyrics: String) {
    val prefKey = stringPreferencesKey("lyrics_$trackId")
    dataStore.edit { prefs ->
      val trimmed = lyrics.trim()
      if (trimmed.isEmpty()) {
        prefs.remove(prefKey)
      } else {
        prefs[prefKey] = trimmed
      }
    }
  }

  val aiPersonalizationEnabled: Flow<Boolean> =
    dataStore.data.map { prefs -> prefs[Keys.AI_PERSONALIZATION_ENABLED] ?: true }

  suspend fun setAiPersonalizationEnabled(enabled: Boolean) {
    dataStore.edit { prefs ->
      prefs[Keys.AI_PERSONALIZATION_ENABLED] = enabled
      prefs[Keys.LOCAL_BACKUP_UPDATED_AT] = System.currentTimeMillis()
    }
  }

  val recentAudiusSearches: Flow<List<String>> =
    dataStore.data.map { prefs ->
      val raw = prefs[Keys.RECENT_AUDIUS_SEARCHES] ?: return@map emptyList()
      runCatching { profileJson.decodeFromString<List<String>>(raw) }
        .getOrDefault(emptyList())
        .map { it.trim().take(80) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(UserCloudBackup.MAX_RECENT_SEARCHES)
    }

  suspend fun recordRecentAudiusSearch(query: String) {
    val clean = query.trim().take(80)
    if (clean.length < 2) return
    dataStore.edit { prefs ->
      val existing =
        prefs[Keys.RECENT_AUDIUS_SEARCHES]?.let { raw ->
          runCatching { profileJson.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()
      val updated =
        (listOf(clean) + existing.filterNot { it.equals(clean, ignoreCase = true) })
          .take(UserCloudBackup.MAX_RECENT_SEARCHES)
      prefs[Keys.RECENT_AUDIUS_SEARCHES] = profileJson.encodeToString(updated)
      prefs[Keys.LOCAL_BACKUP_UPDATED_AT] = System.currentTimeMillis()
    }
  }

  val localBackupUpdatedAt: Flow<Long> =
    dataStore.data.map { prefs -> prefs[Keys.LOCAL_BACKUP_UPDATED_AT] ?: 0L }

  suspend fun touchLocalBackupTimestamp(timestampMs: Long = System.currentTimeMillis()) {
    dataStore.edit { it[Keys.LOCAL_BACKUP_UPDATED_AT] = timestampMs }
  }

  val lastCloudSyncAt: Flow<Long?> =
    dataStore.data.map { prefs -> prefs[Keys.LAST_CLOUD_SYNC_AT]?.takeIf { it > 0L } }

  suspend fun setLastCloudSyncAt(timestampMs: Long) {
    dataStore.edit { it[Keys.LAST_CLOUD_SYNC_AT] = timestampMs }
  }

  suspend fun applyCloudBackupSnapshot(backup: UserCloudBackup) {
    val cleanBands =
      if (backup.audio.bandLevelsMb.size == 10) {
        backup.audio.bandLevelsMb.map { it.coerceIn(-1200, 1200) }
      } else {
        List(10) { 0 }
      }
    val cleanSearches =
      backup.recentAudiusSearches
        .map { it.trim().take(80) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(UserCloudBackup.MAX_RECENT_SEARCHES)

    dataStore.edit { prefs ->
      prefs[Keys.ACTIVE_PRESET_ID] = backup.audio.activePresetId.ifBlank { DspPresets.ID_FLAT }
      prefs[Keys.SPATIAL_MODE] = SpatialMode.fromId(backup.audio.spatialModeId).id
      prefs[Keys.BAND_LEVELS] = cleanBands.joinToString(",")
      prefs[Keys.PRE_AMP_DB] = backup.audio.preAmpDb.coerceIn(-12.0f, 6.0f)
      prefs[Keys.AUTO_PRE_AMP] = backup.audio.autoPreAmpEnabled
      prefs[Keys.BASS_BOOST_ENABLED] = backup.audio.bassBoostEnabled
      prefs[Keys.BASS_BOOST] = backup.audio.bassBoostStrength.coerceIn(0, 1000)
      prefs[Keys.SPATIAL_ENABLED] = backup.audio.spatialSurroundEnabled
      prefs[Keys.SPATIAL_STRENGTH] = backup.audio.spatialStrength.coerceIn(0, 1000)
      prefs[Keys.STATIC_VISUAL_MODE] = backup.uiPreferences.staticVisualMode
      prefs[Keys.AI_PERSONALIZATION_ENABLED] = backup.uiPreferences.aiPersonalizationEnabled
      prefs[Keys.RECENT_AUDIUS_SEARCHES] = profileJson.encodeToString(cleanSearches)
      prefs[Keys.LOCAL_BACKUP_UPDATED_AT] = backup.updatedAt.coerceAtLeast(1L)
      prefs[Keys.LAST_CLOUD_SYNC_AT] = System.currentTimeMillis()
    }
  }

  val userProfile: Flow<UserProfile> =
    dataStore.data.map { prefs ->
      UserProfile(
        isSignedIn = prefs[Keys.USER_IS_SIGNED_IN] ?: false,
        uid = prefs[Keys.USER_UID].orEmpty(),
        userName = prefs[Keys.USER_NAME].orEmpty(),
        userEmail = prefs[Keys.USER_EMAIL].orEmpty(),
        photoUrl = prefs[Keys.USER_PHOTO_URL]?.takeIf { it.isNotBlank() },
        provider = prefs[Keys.USER_PROVIDER] ?: "guest",
      )
    }

  suspend fun signInUser(
    name: String,
    email: String,
    provider: String = "local",
    uid: String = "",
    photoUrl: String? = null,
  ) {
    dataStore.edit { prefs ->
      prefs[Keys.USER_IS_SIGNED_IN] = true
      prefs[Keys.USER_UID] = uid.trim()
      prefs[Keys.USER_NAME] = name.trim()
      prefs[Keys.USER_EMAIL] = email.trim()
      if (!photoUrl.isNullOrBlank()) {
        prefs[Keys.USER_PHOTO_URL] = photoUrl.trim()
      } else {
        prefs.remove(Keys.USER_PHOTO_URL)
      }
      prefs[Keys.USER_PROVIDER] = provider
    }
  }

  suspend fun signOutUser() {
    dataStore.edit { prefs ->
      prefs[Keys.USER_IS_SIGNED_IN] = false
      prefs.remove(Keys.USER_UID)
      prefs.remove(Keys.USER_NAME)
      prefs.remove(Keys.USER_EMAIL)
      prefs.remove(Keys.USER_PHOTO_URL)
      prefs.remove(Keys.USER_PROVIDER)
      prefs.remove(Keys.LAST_CLOUD_SYNC_AT)
    }
  }

  // Gestión segura de Gemini API Key (BYOK en DataStore con prioridad sobre BuildConfig)
  val userGeminiApiKey: Flow<String?> =
    dataStore.data.map { prefs ->
      prefs[Keys.USER_GEMINI_API_KEY]?.trim()?.takeIf { it.isNotEmpty() }
    }

  suspend fun saveUserGeminiApiKey(apiKey: String) {
    val trimmed = apiKey.trim()
    dataStore.edit { prefs ->
      if (trimmed.isEmpty()) {
        prefs.remove(Keys.USER_GEMINI_API_KEY)
      } else {
        prefs[Keys.USER_GEMINI_API_KEY] = trimmed
      }
    }
  }

  suspend fun clearUserGeminiApiKey() {
    dataStore.edit { prefs -> prefs.remove(Keys.USER_GEMINI_API_KEY) }
  }

  companion object {
    private val PLACEHOLDER_KEYS =
      setOf(
        "MY_GEMINI_API_KEY",
        "GEMINI_API_KEY_DEFAULT_VALUE",
        "YOUR_API_KEY",
        "REPLACE_ME",
        "TODO",
      )

    fun resolveGeminiApiKey(
      userKey: String?,
      buildConfigKey: String?,
      allowBuildConfigFallback: Boolean = true,
      proxyBaseUrl: String? = null,
    ): Pair<String?, GeminiKeyStatus> {
      val cleanUser = userKey?.trim()?.takeIf { it.isNotEmpty() }
      if (cleanUser != null) {
        return cleanUser to
          GeminiKeyStatus(
            source = GeminiKeySource.USER_DATASTORE,
            maskedPreview = maskApiKey(cleanUser),
          )
      }

      if (allowBuildConfigFallback) {
        val cleanBuild =
          buildConfigKey
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.uppercase() !in PLACEHOLDER_KEYS }
        if (cleanBuild != null) {
          return cleanBuild to
            GeminiKeyStatus(
              source = GeminiKeySource.BUILD_CONFIG,
              maskedPreview = maskApiKey(cleanBuild),
            )
        }
      }

      val cleanProxy = proxyBaseUrl?.trim()?.takeIf { it.isNotEmpty() }
      if (cleanProxy != null && com.example.data.ai.GeminiInteractionsClient.isCustomProxyUrl(cleanProxy)) {
        val proxyHost =
          cleanProxy.removePrefix("https://").removePrefix("http://").substringBefore("/")
        return null to
          GeminiKeyStatus(
            source = GeminiKeySource.PROXY_BACKEND,
            maskedPreview = proxyHost.ifBlank { "Cloud Run" },
          )
      }

      return null to GeminiKeyStatus(source = GeminiKeySource.NONE, maskedPreview = "")
    }

    fun maskApiKey(rawKey: String): String {
      val clean = rawKey.trim()
      if (clean.length <= 8) return "••••••••"
      return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
  }
}

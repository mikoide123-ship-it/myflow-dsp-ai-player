package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.DspPresetProfile
import com.example.audio.DspPresets
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DeviceAcousticProfile
import com.example.model.DspSettings
import com.example.model.EqPreset
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.model.LaserMode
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

class SettingsDataStore(private val context: Context) {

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
    val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
    val GAPLESS_ENABLED = booleanPreferencesKey("gapless_enabled")
    val OFFLINE_MODE = booleanPreferencesKey("offline_mode_enabled")
    val WINAMP_SKIN = stringPreferencesKey("selected_winamp_skin")
    val VISUALIZER_MODE = stringPreferencesKey("visualizer_mode")
    val LASER_ENABLED = booleanPreferencesKey("laser_enabled")
    val LASER_MODE = stringPreferencesKey("laser_mode")
    val LASER_INTENSITY = floatPreferencesKey("laser_intensity")
    val LASER_BASS_STROBE = booleanPreferencesKey("laser_bass_strobe")
    val LASER_STROBE_INTENSITY = floatPreferencesKey("laser_strobe_intensity")
    val LASER_REACTIVITY_SENSITIVITY = floatPreferencesKey("laser_reactivity_sensitivity")
    val USER_IS_SIGNED_IN = booleanPreferencesKey("user_is_signed_in")
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val USER_PROVIDER = stringPreferencesKey("user_provider")
    val USER_GEMINI_API_KEY = stringPreferencesKey("user_gemini_api_key")
  }

  private val profileJson = Json { ignoreUnknownKeys = true }

  val dspSettings: Flow<DspSettings> =
    context.dspDataStore.data.map { prefs ->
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

      val laserMode =
        prefs[Keys.LASER_MODE]?.let { name ->
          LaserMode.entries.firstOrNull { it.name == name }
        } ?: LaserMode.AUTO

      val rawPresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: DspPresets.ID_FLAT
      val resolvedPresetId = DspPresets.findById(rawPresetId)?.id ?: rawPresetId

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
        crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 4).coerceIn(0, 12),
        gaplessEnabled = prefs[Keys.GAPLESS_ENABLED] ?: true,
        offlineModeEnabled = prefs[Keys.OFFLINE_MODE] ?: false,
        selectedSkin = skin,
        visualizerMode = visMode,
        laserEnabled = prefs[Keys.LASER_ENABLED] ?: true,
        laserMode = laserMode,
        laserIntensity = (prefs[Keys.LASER_INTENSITY] ?: 0.72f).coerceIn(0.25f, 1.0f),
        laserBassStrobeEnabled = prefs[Keys.LASER_BASS_STROBE] ?: true,
        laserStrobeIntensity = (prefs[Keys.LASER_STROBE_INTENSITY] ?: 0.75f).coerceIn(0f, 1.0f),
        laserReactivitySensitivity =
          (prefs[Keys.LASER_REACTIVITY_SENSITIVITY] ?: 0.68f).coerceIn(0.2f, 1.0f),
      )
    }

  suspend fun setDspEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.DSP_ENABLED] = enabled }
  }

  suspend fun setEqEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
  }

  suspend fun setBassBoostEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.BASS_BOOST_ENABLED] = enabled }
  }

  suspend fun updateEqPreset(presetId: String, bandLevelsMb: List<Int>) {
    val clean = bandLevelsMb.take(10).map { it.coerceIn(-1200, 1200) }
    context.dspDataStore.edit { prefs ->
      prefs[Keys.DSP_ENABLED] = true
      prefs[Keys.EQ_ENABLED] = true
      prefs[Keys.ACTIVE_PRESET_ID] = presetId
      prefs[Keys.BAND_LEVELS] = clean.joinToString(",")
    }
  }

  suspend fun applyPresetProfile(profile: DspPresetProfile) {
    val clean = profile.toEqPreset().bandLevelsMb.take(10).map { it.coerceIn(-1200, 1200) }
    context.dspDataStore.edit { prefs ->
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
    context.dspDataStore.edit { prefs ->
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
    context.dspDataStore.edit { it[Keys.PRE_AMP_DB] = clean }
  }

  suspend fun setAutoPreAmpEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.AUTO_PRE_AMP] = enabled }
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
      )
    val encoded = runCatching { profileJson.encodeToString(profile) }.getOrNull() ?: return
    val deviceKey = stringPreferencesKey("device_profile_${device.profileKey}")
    val categoryKey = stringPreferencesKey("device_cat_${device.category.id}")
    context.dspDataStore.edit { prefs ->
      prefs[deviceKey] = encoded
      prefs[categoryKey] = encoded
    }
  }

  suspend fun loadDeviceAcousticProfile(device: AudioOutputDeviceInfo): DeviceAcousticProfile? {
    val prefs = context.dspDataStore.data.first()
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
    context.dspDataStore.edit { prefs ->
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
    }
  }

  suspend fun updateBandLevel(bandIndex: Int, levelMb: Int) {
    if (bandIndex !in 0..9) return
    context.dspDataStore.edit { prefs ->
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
    context.dspDataStore.edit { prefs ->
      prefs[Keys.BASS_BOOST] = clean
      if (clean > 0) {
        prefs[Keys.BASS_BOOST_ENABLED] = true
      }
    }
  }

  suspend fun setSpatialSurround(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.SPATIAL_ENABLED] = enabled }
  }

  suspend fun setSpatialStrength(strength: Int) {
    context.dspDataStore.edit { it[Keys.SPATIAL_STRENGTH] = strength.coerceIn(0, 1000) }
  }

  suspend fun setCrossfadeSeconds(seconds: Int) {
    context.dspDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
  }

  suspend fun setGaplessEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.GAPLESS_ENABLED] = enabled }
  }

  suspend fun setOfflineMode(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
  }

  suspend fun setWinampSkin(skin: WinampSkin) {
    context.dspDataStore.edit { it[Keys.WINAMP_SKIN] = skin.name }
  }

  suspend fun setVisualizerMode(mode: VisualizerMode) {
    context.dspDataStore.edit { it[Keys.VISUALIZER_MODE] = mode.name }
  }

  suspend fun setLaserEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.LASER_ENABLED] = enabled }
  }

  suspend fun setLaserMode(mode: LaserMode) {
    context.dspDataStore.edit { it[Keys.LASER_MODE] = mode.name }
  }

  suspend fun setLaserIntensity(intensity: Float) {
    val clean = if (intensity.isFinite()) intensity.coerceIn(0.25f, 1.0f) else 0.72f
    context.dspDataStore.edit { it[Keys.LASER_INTENSITY] = clean }
  }

  suspend fun setLaserBassStrobeEnabled(enabled: Boolean) {
    context.dspDataStore.edit { it[Keys.LASER_BASS_STROBE] = enabled }
  }

  suspend fun setLaserStrobeIntensity(intensity: Float) {
    val clean = if (intensity.isFinite()) intensity.coerceIn(0f, 1.0f) else 0.75f
    context.dspDataStore.edit { it[Keys.LASER_STROBE_INTENSITY] = clean }
  }

  suspend fun setLaserReactivitySensitivity(sensitivity: Float) {
    val clean = if (sensitivity.isFinite()) sensitivity.coerceIn(0.2f, 1.0f) else 0.68f
    context.dspDataStore.edit { it[Keys.LASER_REACTIVITY_SENSITIVITY] = clean }
  }

  val localLyrics: Flow<Map<String, String>> =
    context.dspDataStore.data.map { prefs ->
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
    context.dspDataStore.edit { prefs ->
      val trimmed = lyrics.trim()
      if (trimmed.isEmpty()) {
        prefs.remove(prefKey)
      } else {
        prefs[prefKey] = trimmed
      }
    }
  }

  val userProfile: Flow<UserProfile> =
    context.dspDataStore.data.map { prefs ->
      UserProfile(
        isSignedIn = prefs[Keys.USER_IS_SIGNED_IN] ?: false,
        userName = prefs[Keys.USER_NAME].orEmpty(),
        userEmail = prefs[Keys.USER_EMAIL].orEmpty(),
        provider = prefs[Keys.USER_PROVIDER] ?: "local",
      )
    }

  suspend fun signInUser(name: String, email: String, provider: String = "local") {
    context.dspDataStore.edit { prefs ->
      prefs[Keys.USER_IS_SIGNED_IN] = true
      prefs[Keys.USER_NAME] = name.trim()
      prefs[Keys.USER_EMAIL] = email.trim()
      prefs[Keys.USER_PROVIDER] = provider
    }
  }

  suspend fun signOutUser() {
    context.dspDataStore.edit { prefs ->
      prefs[Keys.USER_IS_SIGNED_IN] = false
      prefs.remove(Keys.USER_NAME)
      prefs.remove(Keys.USER_EMAIL)
      prefs.remove(Keys.USER_PROVIDER)
    }
  }

  // Gestión segura de Gemini API Key (BYOK en DataStore con prioridad sobre BuildConfig)
  val userGeminiApiKey: Flow<String?> =
    context.dspDataStore.data.map { prefs ->
      prefs[Keys.USER_GEMINI_API_KEY]?.trim()?.takeIf { it.isNotEmpty() }
    }

  suspend fun saveUserGeminiApiKey(apiKey: String) {
    val trimmed = apiKey.trim()
    context.dspDataStore.edit { prefs ->
      if (trimmed.isEmpty()) {
        prefs.remove(Keys.USER_GEMINI_API_KEY)
      } else {
        prefs[Keys.USER_GEMINI_API_KEY] = trimmed
      }
    }
  }

  suspend fun clearUserGeminiApiKey() {
    context.dspDataStore.edit { prefs -> prefs.remove(Keys.USER_GEMINI_API_KEY) }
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
    ): Pair<String?, GeminiKeyStatus> {
      val cleanUser = userKey?.trim()?.takeIf { it.isNotEmpty() }
      if (cleanUser != null) {
        return cleanUser to
          GeminiKeyStatus(
            source = GeminiKeySource.USER_DATASTORE,
            maskedPreview = maskApiKey(cleanUser),
          )
      }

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

      return null to GeminiKeyStatus(source = GeminiKeySource.NONE, maskedPreview = "")
    }

    fun maskApiKey(rawKey: String): String {
      val clean = rawKey.trim()
      if (clean.length <= 8) return "••••••••"
      return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
  }
}

package com.example.model

import androidx.annotation.DrawableRes
import kotlinx.serialization.Serializable

enum class TrackSource {
  LOCAL,
  DEMO,
  STREAM,
}

enum class WinampSkin(val displayName: String, val codeBadge: String, val subtitle: String) {
  CLASSIC_NEON(
    displayName = "Winamp Clásico Neón",
    codeBadge = "WIN-2.9",
    subtitle = "Chasis carbón con LED cian y agujas retro",
  ),
  CYAN_STUDIO_RACK(
    displayName = "Rack Cian Estudio",
    codeBadge = "HI-RES",
    subtitle = "Panel técnico de estudio con espectro fino",
  ),
  MAGENTA_LED_CONSOLE(
    displayName = "Consola Magenta LED",
    codeBadge = "THX-360",
    subtitle = "Consola nocturna de alto contraste magenta",
  ),
}

enum class ViernesMood(
  val title: String,
  val subtitle: String,
  val targetBpmRange: IntRange,
  val preferredEnergy: Float,
) {
  WORKOUT(
    title = "Entrenar",
    subtitle = "Impulso alto, bajos contundentes y ritmo rápido",
    targetBpmRange = 122..165,
    preferredEnergy = 0.90f,
  ),
  DRIVE(
    title = "Manejar",
    subtitle = "Flujo constante de carretera y melodía envolvente",
    targetBpmRange = 96..126,
    preferredEnergy = 0.68f,
  ),
  FOCUS(
    title = "Concentración",
    subtitle = "Frecuencias equilibradas sin fatiga ni sobresaltos",
    targetBpmRange = 70..108,
    preferredEnergy = 0.38f,
  ),
  PARTY(
    title = "Fiesta",
    subtitle = "Máxima energía, favoritos y transiciones activas",
    targetBpmRange = 116..148,
    preferredEnergy = 0.85f,
  ),
}

enum class LibrarySourceMode(val label: String) {
  LOCAL("Local"),
  STREAMING("Streaming"),
}

enum class LibraryTab(val label: String) {
  SONGS("Canciones"),
  ALBUMS("Álbumes"),
  ARTISTS("Artistas"),
  FAVORITES("Favoritos"),
  PLAYLISTS("Listas"),
  STREAMS("Streams"),
}

enum class VisualizerMode(val label: String) {
  SPECTRUM_BARS("Espectro LED"),
  WINAMP_SCOPE("Osciloscopio"),
  HALO_360("Halo 360°"),
}

enum class VisualRenderMode {
  DYNAMIC,
  STATIC,
}

@Serializable
sealed interface AppRoute {
  @Serializable data object Library : AppRoute

  @Serializable data object Player : AppRoute

  @Serializable data object Studio : AppRoute

  @Serializable data object Viernes : AppRoute
}

data class Track(
  val id: String,
  val uri: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val artworkUri: String? = null,
  @DrawableRes val artworkResId: Int? = null,
  val formatLabel: String = "WAV",
  val sampleRateHz: Int = 44100,
  val bitDepth: Int = 16,
  val bitrateKbps: Int = 1411,
  val bpm: Int = 115,
  val energy: Float = 0.65f,
  val source: TrackSource = TrackSource.LOCAL,
  val isFavorite: Boolean = false,
  val playCount: Int = 0,
  val lastPlayedAt: Long = 0L,
  val isEditedTag: Boolean = false,
) {
  val isHighRes: Boolean
    get() = formatLabel in setOf("FLAC", "WAV", "ALAC", "DSD") || sampleRateHz > 48000 || bitDepth > 16

  val technicalBadge: String
    get() =
      when (source) {
        TrackSource.STREAM -> "$formatLabel • STREAM"
        else -> {
          val khz =
            if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000} kHz"
            else String.format("%.1f kHz", sampleRateHz / 1000f)
          "$formatLabel • ${bitDepth}-bit • $khz"
        }
      }
}

data class PlaylistSummary(
  val id: Long,
  val name: String,
  val trackIds: List<String>,
) {
  val trackCount: Int
    get() = trackIds.size
}

data class EqPreset(
  val id: String,
  val name: String,
  val bandLevelsMb: List<Int>,
  val isCustom: Boolean = false,
  val isThx360Profile: Boolean = false,
)

enum class SpatialMode(
  val id: String,
  val label: String,
  val shortLabel: String,
) {
  MODE_3D("3d", "3D", "3D"),
  MODE_360("360", "360°", "360°"),
  THX("thx", "THX", "THX"),
  LIVE_AUDITORIUM("live_auditorium", "Auditorio en Vivo", "Auditorio");

  companion object {
    fun fromId(raw: String?): SpatialMode {
      if (raw.isNullOrBlank()) return THX
      return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) || it.name.equals(raw.trim(), ignoreCase = true) }
        ?: THX
    }
  }
}

data class DspSettings(
  val dspEnabled: Boolean = true,
  val eqEnabled: Boolean = true,
  val activePresetId: String = "flat",
  val bandLevelsMb: List<Int> = List(10) { 0 },
  val preAmpDb: Float = 0.0f,
  val autoPreAmpEnabled: Boolean = true,
  val bassBoostEnabled: Boolean = true,
  val bassBoostStrength: Int = 250,
  val spatialSurroundEnabled: Boolean = true,
  val spatialStrength: Int = 650,
  val spatialMode: SpatialMode = SpatialMode.THX,
  val crossfadeSeconds: Int = 4,
  val gaplessEnabled: Boolean = true,
  val offlineModeEnabled: Boolean = false,
  val selectedSkin: WinampSkin = WinampSkin.CLASSIC_NEON,
  val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM_BARS,
) {
  val virtualizerEnabled: Boolean
    get() = spatialSurroundEnabled

  val virtualizerStrength: Int
    get() = spatialStrength
}

data class ViernesMixResult(
  val mood: ViernesMood,
  val tracks: List<Track>,
  val rationale: String,
  val averageBpm: Int,
)

data class LyricLine(
  val timestampMs: Long,
  val text: String,
)

data class PlaybackUiState(
  val currentTrack: Track? = null,
  val queue: List<Track> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: Int = 0,
  val sleepTimerRemainingSec: Int? = null,
  val errorMessage: String? = null,
  val isSpatializerHardwareSupported: Boolean = false,
  val activeAudioSessionId: Int = 0,
)

data class UserProfile(
  val isSignedIn: Boolean = false,
  val uid: String = "",
  val userName: String = "",
  val userEmail: String = "",
  val photoUrl: String? = null,
  val provider: String = "guest",
) {
  val initial: String
    get() =
      userName.trim().firstOrNull()?.uppercase()
        ?: userEmail.trim().firstOrNull()?.uppercase()
        ?: "M"

  val shortFirstName: String?
    get() = userName.trim().split(Regex("\\s+")).firstOrNull()?.take(24)?.takeIf { it.isNotBlank() }
}

data class StreamingUiState(
  val isLoading: Boolean = false,
  val tracks: List<Track> = emptyList(),
  val errorMessage: String? = null,
  val hasLoadedOnce: Boolean = false,
  val activeQuery: String = "",
)

enum class GeminiKeySource {
  USER_DATASTORE,
  BUILD_CONFIG,
  PROXY_BACKEND,
  NONE,
}

data class GeminiKeyStatus(
  val source: GeminiKeySource = GeminiKeySource.NONE,
  val maskedPreview: String = "",
) {
  val isConfigured: Boolean
    get() = source != GeminiKeySource.NONE
}

sealed interface ViernesAiActionResult {
  data class EqualizerApplied(
    val presetName: String,
    val bandGainsDb: List<Float>,
    val bassBoostEnabled: Boolean,
    val thx360Enabled: Boolean,
  ) : ViernesAiActionResult

  data class AudiusLoaded(
    val query: String,
    val trackCount: Int,
    val topTitles: List<String>,
    val autoPlayed: Boolean,
  ) : ViernesAiActionResult

  data class HybridSessionBuilt(
    val moodDescription: String,
    val localCount: Int,
    val audiusCount: Int,
    val totalCount: Int,
  ) : ViernesAiActionResult

  data class LocalLaneExecuted(
    val presetName: String,
    val sourceLabel: String,
    val trackCount: Int,
    val topTitles: List<String>,
  ) : ViernesAiActionResult
}

data class ViernesAiUiState(
  val isProcessing: Boolean = false,
  val lastPrompt: String = "",
  val assistantMessage: String? = null,
  val actions: List<ViernesAiActionResult> = emptyList(),
  val errorMessage: String? = null,
  val errorSuggestsSettings: Boolean = false,
)

enum class AudioOutputCategory(val id: String, val label: String) {
  SPEAKER("speaker", "Altavoz"),
  WIRED("wired", "Auriculares"),
  BLUETOOTH("bluetooth", "Bluetooth"),
  USB("usb", "USB-C DAC"),
}

data class AudioOutputDeviceInfo(
  val category: AudioOutputCategory = AudioOutputCategory.SPEAKER,
  val deviceName: String = "Altavoz del dispositivo",
  val profileKey: String = "speaker_default",
  val isAutoProfileActive: Boolean = false,
)

@Serializable
data class DeviceAcousticProfile(
  val profileKey: String,
  val categoryId: String,
  val deviceName: String,
  val dspEnabled: Boolean = true,
  val eqEnabled: Boolean = true,
  val presetId: String = "flat",
  val bandLevelsMb: List<Int> = List(10) { 0 },
  val preAmpDb: Float = 0.0f,
  val autoPreAmpEnabled: Boolean = true,
  val bassBoostEnabled: Boolean = true,
  val bassBoostStrength: Int = 250,
  val spatialSurroundEnabled: Boolean = true,
  val spatialStrength: Int = 650,
  val spatialModeId: String = SpatialMode.THX.id,
)




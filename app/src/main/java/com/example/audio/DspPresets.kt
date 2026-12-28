package com.example.audio

import com.example.model.EqPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Perfil psicoacústico completo para el motor ProAudioDspEngine.
 * Define curva musical de 10 bandas (dB), refuerzo sub-bass THX Punch,
 * escena espacial 360°, crossfeed binaural y aire Hi-Res.
 */
data class DspPresetProfile(
  val id: String,
  val name: String,
  val description: String,
  val bandGainsDb: List<Float>,
  val bassBoostAmount: Float,
  val spatialEnabled: Boolean,
  val spatialWidth: Float,
  val crossfeedAmount: Float = 0.11f,
  val airExtraDb: Float = 0.0f,
  val isThx360Profile: Boolean = false,
  val bassBoostEnabled: Boolean = bassBoostAmount > 0.01f,
) {
  fun toEqPreset(): EqPreset {
    return EqPreset(
      id = id,
      name = name,
      bandLevelsMb = bandGainsDb.map { (it * 100f).roundToInt().coerceIn(-1200, 1200) },
      isCustom = false,
      isThx360Profile = isThx360Profile,
    )
  }

  val bassBoostStrength: Int
    get() = (bassBoostAmount.coerceIn(0f, 1f) * 1000f).roundToInt()

  val spatialStrength: Int
    get() = (spatialWidth.coerceIn(0f, 1f) * 1000f).roundToInt()
}

/**
 * Catálogo profesional de perfiles psicoacústicos calibrados sin escalones bruscos,
 * incluyendo la suite espacial THX 360° (Spatial Cinema, Bass Arena, Vocal Clarity y Flat).
 * Frecuencias de banda: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz.
 */
object DspPresets {

  const val ID_FLAT = "flat"
  const val ID_SPATIAL_CINEMA = "thx_spatial_cinema"
  const val ID_BASS_ARENA = "thx_bass_arena"
  const val ID_VOCAL_CLARITY = "thx_vocal_clarity"

  val bandLabels = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

  val bandLabelsWithUnit =
    listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")

  val all: List<DspPresetProfile> =
    listOf(
      DspPresetProfile(
        id = ID_FLAT,
        name = "Flat",
        description = "Respuesta neutra de estudio sin coloración ni espacialización",
        bandGainsDb = listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
        bassBoostAmount = 0.0f,
        spatialEnabled = false,
        spatialWidth = 0.0f,
        crossfeedAmount = 0.08f,
        airExtraDb = 0.0f,
        isThx360Profile = false,
        bassBoostEnabled = false,
      ),
      DspPresetProfile(
        id = ID_SPATIAL_CINEMA,
        name = "Spatial Cinema",
        description = "THX 360° · Escena cinematográfica amplia, subgraves cálidos y diálogo nítido",
        bandGainsDb = listOf(4.6f, 3.8f, 1.8f, 0.2f, -0.4f, 1.4f, 3.0f, 3.8f, 2.8f, 3.4f),
        bassBoostAmount = 0.58f,
        spatialEnabled = true,
        spatialWidth = 0.90f,
        crossfeedAmount = 0.11f,
        airExtraDb = 1.0f,
        isThx360Profile = true,
        bassBoostEnabled = true,
      ),
      DspPresetProfile(
        id = ID_BASS_ARENA,
        name = "Bass Arena",
        description = "THX 360° · Subgraves profundos de estadio con pegada controlada y amplitud",
        bandGainsDb = listOf(7.8f, 6.8f, 4.4f, 1.6f, -0.6f, 0.4f, 1.6f, 2.4f, 3.2f, 2.8f),
        bassBoostAmount = 0.92f,
        spatialEnabled = true,
        spatialWidth = 0.78f,
        crossfeedAmount = 0.10f,
        airExtraDb = 0.6f,
        isThx360Profile = true,
        bassBoostEnabled = true,
      ),
      DspPresetProfile(
        id = ID_VOCAL_CLARITY,
        name = "Vocal Clarity",
        description = "THX 360° · Presencia vocal cristalina, medios articulados y aire natural",
        bandGainsDb = listOf(-1.6f, -1.0f, 0.0f, 1.5f, 3.2f, 4.2f, 3.8f, 2.6f, 1.4f, 0.8f),
        bassBoostAmount = 0.12f,
        spatialEnabled = true,
        spatialWidth = 0.52f,
        crossfeedAmount = 0.12f,
        airExtraDb = 0.5f,
        isThx360Profile = true,
        bassBoostEnabled = false,
      ),
      DspPresetProfile(
        id = "thx_360",
        name = "THX 360° Studio",
        description = "Escenario amplio 360°, pegada definida en 62 Hz y aire Hi-Res",
        bandGainsDb = listOf(3.2f, 4.6f, 2.2f, 0.2f, -0.4f, 1.0f, 2.2f, 2.8f, 3.6f, 4.0f),
        bassBoostAmount = 0.56f,
        spatialEnabled = true,
        spatialWidth = 0.95f,
        crossfeedAmount = 0.10f,
        airExtraDb = 1.2f,
        isThx360Profile = true,
        bassBoostEnabled = true,
      ),
      DspPresetProfile(
        id = "binaural_audifonos",
        name = "Binaural",
        description = "Crossfeed natural ITD/ILD con atenuación suave en 4 kHz para cero fatiga",
        bandGainsDb = listOf(1.6f, 1.8f, 1.0f, 0.4f, 0.0f, 0.4f, 0.6f, -1.8f, 0.8f, 1.4f),
        bassBoostAmount = 0.20f,
        spatialEnabled = true,
        spatialWidth = 0.60f,
        crossfeedAmount = 0.14f,
        airExtraDb = 0.2f,
        isThx360Profile = false,
        bassBoostEnabled = true,
      ),
      DspPresetProfile(
        id = "electronica",
        name = "Electrónica",
        description = "Pegada de club en graves, transición limpia en medios y agudos cristalinos",
        bandGainsDb = listOf(5.6f, 4.4f, 2.2f, -0.6f, -1.2f, 0.8f, 2.4f, 3.8f, 5.0f, 5.4f),
        bassBoostAmount = 0.50f,
        spatialEnabled = true,
        spatialWidth = 0.65f,
        crossfeedAmount = 0.10f,
        airExtraDb = 0.4f,
        isThx360Profile = false,
        bassBoostEnabled = true,
      ),
      DspPresetProfile(
        id = "regional",
        name = "Regional",
        description = "Cuerpo en bajo quinto y tuba con brillo natural en cuerdas y metales",
        bandGainsDb = listOf(4.2f, 3.6f, 2.2f, 0.8f, -0.4f, 1.8f, 3.2f, 3.6f, 2.4f, 1.6f),
        bassBoostAmount = 0.35f,
        spatialEnabled = true,
        spatialWidth = 0.50f,
        crossfeedAmount = 0.10f,
        airExtraDb = 0.2f,
        isThx360Profile = false,
        bassBoostEnabled = true,
      ),
      DspPresetProfile(
        id = "salsa",
        name = "Salsa",
        description = "Percusión definida, tumbadora cálida y sección de metales espaciosa",
        bandGainsDb = listOf(3.2f, 2.8f, 1.6f, 0.8f, 2.0f, 2.8f, 3.4f, 3.8f, 3.0f, 2.2f),
        bassBoostAmount = 0.30f,
        spatialEnabled = true,
        spatialWidth = 0.60f,
        crossfeedAmount = 0.11f,
        airExtraDb = 0.3f,
        isThx360Profile = false,
        bassBoostEnabled = true,
      ),
    )

  val thx360Profiles: List<DspPresetProfile>
    get() = all.filter { it.isThx360Profile }

  fun findById(id: String): DspPresetProfile? {
    val canonicalId =
      when (id) {
        "cine_inmersivo" -> ID_SPATIAL_CINEMA
        "bass_boost" -> ID_BASS_ARENA
        "vocal" -> ID_VOCAL_CLARITY
        else -> id
      }
    return all.firstOrNull { it.id == canonicalId }
  }

  fun toEqPresets(): List<EqPreset> = all.map { it.toEqPreset() }
}

/**
 * Curva de mezcla de potencia constante para transiciones entre pistas sin caída de volumen percibido:
 * gainOut(t)^2 + gainIn(t)^2 = cos^2(t * PI/2) + sin^2(t * PI/2) = 1.0
 */
object ConstantPowerCrossfade {
  fun gainOut(progress: Float): Float {
    val t = progress.coerceIn(0f, 1f).toDouble()
    return cos(t * PI * 0.5).toFloat().coerceIn(0f, 1f)
  }

  fun gainIn(progress: Float): Float {
    val t = progress.coerceIn(0f, 1f).toDouble()
    return sin(t * PI * 0.5).toFloat().coerceIn(0f, 1f)
  }
}

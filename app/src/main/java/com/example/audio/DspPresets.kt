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
) {
  fun toEqPreset(): EqPreset {
    return EqPreset(
      id = id,
      name = name,
      bandLevelsMb = bandGainsDb.map { (it * 100f).roundToInt().coerceIn(-1200, 1200) },
      isCustom = false,
    )
  }

  val bassBoostStrength: Int
    get() = (bassBoostAmount.coerceIn(0f, 1f) * 1000f).roundToInt()

  val spatialStrength: Int
    get() = (spatialWidth.coerceIn(0f, 1f) * 1000f).roundToInt()
}

/**
 * Catálogo profesional de perfiles psicoacústicos calibrados sin escalones bruscos.
 * Frecuencias de banda: 31, 62, 125, 250, 500, 1K, 2K, 4K, 8K, 16K Hz.
 */
object DspPresets {

  val bandLabels = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

  val all: List<DspPresetProfile> =
    listOf(
      DspPresetProfile(
        id = "flat",
        name = "Flat (Referencia)",
        description = "Respuesta neutra de estudio sin coloración ni espacialización",
        bandGainsDb = listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
        bassBoostAmount = 0.0f,
        spatialEnabled = false,
        spatialWidth = 0.0f,
        crossfeedAmount = 0.08f,
        airExtraDb = 0.0f,
      ),
      DspPresetProfile(
        id = "cine_inmersivo",
        name = "Cine Inmersivo",
        description = "Escena 360° estilo sala premium, subgraves cálidos y claridad de diálogo",
        bandGainsDb = listOf(3.5f, 2.6f, 1.6f, 0.4f, 0.0f, 0.8f, 2.2f, 2.8f, 1.8f, 2.5f),
        bassBoostAmount = 0.30f,
        spatialEnabled = true,
        spatialWidth = 0.70f,
        crossfeedAmount = 0.11f,
        airExtraDb = 0.5f,
      ),
      DspPresetProfile(
        id = "thx_360",
        name = "THX 360°",
        description = "Escenario amplio 360°, pegada definida en 62 Hz y aire Hi-Res",
        bandGainsDb = listOf(2.2f, 3.8f, 2.0f, 0.4f, -0.2f, 0.6f, 1.4f, 1.8f, 2.6f, 3.0f),
        bassBoostAmount = 0.45f,
        spatialEnabled = true,
        spatialWidth = 0.80f,
        crossfeedAmount = 0.10f,
        airExtraDb = 0.6f,
      ),
      DspPresetProfile(
        id = "binaural_audifonos",
        name = "Binaural Audífonos",
        description = "Crossfeed natural ITD/ILD con atenuación suave en 4 kHz para cero fatiga",
        bandGainsDb = listOf(1.6f, 1.8f, 1.0f, 0.4f, 0.0f, 0.4f, 0.6f, -1.8f, 0.8f, 1.4f),
        bassBoostAmount = 0.20f,
        spatialEnabled = true,
        spatialWidth = 0.60f,
        crossfeedAmount = 0.14f,
        airExtraDb = 0.2f,
      ),
      DspPresetProfile(
        id = "bass_boost",
        name = "Bass Boost",
        description = "Curva musical de subgraves profundos con armónicos controlados",
        bandGainsDb = listOf(6.4f, 5.6f, 3.8f, 1.8f, 0.4f, 0.0f, 0.6f, 1.2f, 1.8f, 1.4f),
        bassBoostAmount = 0.65f,
        spatialEnabled = true,
        spatialWidth = 0.45f,
        crossfeedAmount = 0.10f,
        airExtraDb = 0.0f,
      ),
      DspPresetProfile(
        id = "vocal",
        name = "Vocal",
        description = "Presencia íntima en medios y articulación vocal sin estridencia",
        bandGainsDb = listOf(-1.8f, -1.2f, 0.0f, 1.6f, 3.4f, 4.2f, 3.8f, 2.2f, 1.0f, 0.5f),
        bassBoostAmount = 0.10f,
        spatialEnabled = true,
        spatialWidth = 0.40f,
        crossfeedAmount = 0.11f,
        airExtraDb = 0.3f,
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
      ),
      DspPresetProfile(
        id = "regional",
        name = "Corridos/Regional",
        description = "Cuerpo en bajo quinto y tuba con brillo natural en cuerdas y metales",
        bandGainsDb = listOf(4.2f, 3.6f, 2.2f, 0.8f, -0.4f, 1.8f, 3.2f, 3.6f, 2.4f, 1.6f),
        bassBoostAmount = 0.35f,
        spatialEnabled = true,
        spatialWidth = 0.50f,
        crossfeedAmount = 0.10f,
        airExtraDb = 0.2f,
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
      ),
    )

  fun findById(id: String): DspPresetProfile? = all.firstOrNull { it.id == id }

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

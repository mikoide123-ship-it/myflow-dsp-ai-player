package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ai.GeminiDiagnostics
import com.example.data.ai.GeminiModels
import com.example.model.DspSettings
import com.example.model.EqPreset
import com.example.model.Track
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlin.math.PI
import kotlin.math.sin

/**
 * Fase honesta de latencia derivada del estado real de [GeminiDiagnostics]
 * (`FastWithFallback`: `gemini-4-hydrogen` -> `gemini-3.5-flash-lite`) sin exponer errores crudos.
 */
enum class ViernesLatencyPhase {
  IDLE,
  FAST_PRIMARY,
  EXTENDED_THINKING,
  FALLBACK_ACTIVE,
}

data class ViernesLatencyVisualSpec(
  val phase: ViernesLatencyPhase,
  val statusLabel: String,
  val modelBadge: String,
  val wavePeriodMs: Int,
  val waveAlpha: Float,
  val useWarmTint: Boolean,
)

data class ViernesContextualChip(
  val id: String,
  val label: String,
  val prompt: String,
)

const val VIERNES_EXTENDED_LATENCY_THRESHOLD_MS: Long = 2_200L

/**
 * Resuelve la cadencia, opacidad y etiqueta discreta del indicador de voz/pulso según el
 * estado real de [GeminiDiagnostics] y el tiempo transcurrido de la consulta activa.
 */
fun resolveViernesLatencyVisualSpec(
  isProcessing: Boolean,
  elapsedMs: Long,
  diagnostics: GeminiDiagnostics,
): ViernesLatencyVisualSpec {
  val isFallbackActive =
    diagnostics.usedFallback || diagnostics.activeModel == GeminiModels.FLASH_LITE

  val modelBadge =
    when {
      isFallbackActive -> "Flash-Lite · Respaldo"
      diagnostics.activeModel == GeminiModels.NEON -> "Neon · Pro"
      else -> "Hydrogen · Rápido"
    }

  if (!isProcessing) {
    return ViernesLatencyVisualSpec(
      phase = ViernesLatencyPhase.IDLE,
      statusLabel = "Listo para escucharte",
      modelBadge = modelBadge,
      wavePeriodMs = 1_800,
      waveAlpha = 0.45f,
      useWarmTint = false,
    )
  }

  return when {
    isFallbackActive ->
      ViernesLatencyVisualSpec(
        phase = ViernesLatencyPhase.FALLBACK_ACTIVE,
        statusLabel = "Ajustando por ruta de respaldo…",
        modelBadge = "Flash-Lite · Respaldo",
        wavePeriodMs = 1_750,
        waveAlpha = 0.64f,
        useWarmTint = false,
      )
    elapsedMs >= VIERNES_EXTENDED_LATENCY_THRESHOLD_MS ->
      ViernesLatencyVisualSpec(
        phase = ViernesLatencyPhase.EXTENDED_THINKING,
        statusLabel = "Afinando respuesta acústica…",
        modelBadge = modelBadge,
        wavePeriodMs = 1_400,
        waveAlpha = 0.76f,
        useWarmTint = true,
      )
    else ->
      ViernesLatencyVisualSpec(
        phase = ViernesLatencyPhase.FAST_PRIMARY,
        statusLabel = "Analizando tu petición…",
        modelBadge = modelBadge,
        wavePeriodMs = 880,
        waveAlpha = 0.94f,
        useWarmTint = true,
      )
  }
}

/**
 * Genera 3 chips contextuales dinámicos según la pista actual y el estado del ecualizador DSP.
 */
fun buildContextualViernesChips(
  currentTrack: Track?,
  dspSettings: DspSettings,
  eqPresets: List<EqPreset> = emptyList(),
): List<ViernesContextualChip> {
  val presetName =
    eqPresets.firstOrNull { it.id == dspSettings.activePresetId }?.name
      ?: when (dspSettings.activePresetId) {
        "flat" -> "Flat"
        "manual" -> "Personalizado"
        else -> dspSettings.activePresetId
      }

  val trackGenre = currentTrack?.genre?.trim()?.takeIf { it.isNotBlank() }
  val isBassLow = !dspSettings.bassBoostEnabled || dspSettings.bassBoostStrength < 400
  val isEqFlat = dspSettings.bandLevelsMb.all { it == 0 }

  // Chip 1: Acción acústica adaptada al estado del EQ / bajos
  val eqChip =
    when {
      isBassLow ->
        ViernesContextualChip(
          id = "eq_bass",
          label = "Ajustar EQ para bajos",
          prompt =
            if (trackGenre != null) {
              "Ajusta las 10 bandas del ecualizador y activa Sub-Bass para lograr bajos profundos y limpios en el género $trackGenre sin saturar."
            } else {
              "Ajusta las 10 bandas del ecualizador y refuerza los subgraves con control de headroom para bajos potentes y definidos."
            },
        )
      isEqFlat ->
        ViernesContextualChip(
          id = "eq_genre",
          label = if (trackGenre != null) "Calibrar EQ · ${trackGenre.take(14)}" else "Calibrar EQ actual",
          prompt =
            if (currentTrack != null) {
              "Calibra las 10 bandas del ecualizador para \"${currentTrack.title}\" de ${currentTrack.artist} (${trackGenre ?: "su género"})."
            } else {
              "Calibra las 10 bandas del ecualizador con un balance cálido de alta fidelidad y escena espacial."
            },
        )
      else ->
        ViernesContextualChip(
          id = "eq_clarity",
          label = "Pulir voces y detalle",
          prompt =
            "Refina las bandas medias y agudas del ecualizador actual ($presetName) para mayor claridad vocal y aire Hi-Res manteniendo los graves controlados.",
        )
    }

  // Chip 2: Descubrimiento / siguiente vibe según la pista activa
  val vibeChip =
    if (currentTrack != null) {
      ViernesContextualChip(
        id = "next_vibe",
        label = "Siguiente vibe similar",
        prompt =
          "Busca y reproduce el siguiente vibe similar a \"${currentTrack.title}\" de ${currentTrack.artist} (${trackGenre ?: "mismo estilo"}) combinando Audius y mi biblioteca.",
      )
    } else {
      ViernesContextualChip(
        id = "next_vibe",
        label = "Siguiente vibe nocturno",
        prompt =
          "Busca en Audius un vibe nocturno moderno con gran producción y reproduce la primera pista.",
      )
    }

  // Chip 3: Explicación concisa del preset / configuración DSP actual
  val explainChip =
    ViernesContextualChip(
      id = "explain_preset",
      label = "Explicar este preset",
      prompt =
        "Explica brevemente cómo suena el preset actual \"$presetName\" con modo espacial ${dspSettings.spatialMode.label} y qué frecuencias está resaltando en mi equipo.",
    )

  return listOf(eqChip, vibeChip, explainChip)
}

/**
 * Sanitiza mensajes técnicos crudos para mostrar textos discretos y útiles al usuario.
 */
fun sanitizeViernesErrorMessage(rawError: String?): String? {
  val clean = rawError?.trim()?.takeIf { it.isNotEmpty() } ?: return null
  val lower = clean.lowercase()
  return when {
    lower.contains("503") || lower.contains("unavailable") || lower.contains("overloaded") ->
      "El servicio está recibiendo mucha demanda en este momento. Intenta de nuevo en unos segundos."
    lower.contains("timeout") || lower.contains("timed out") ->
      "La respuesta tardó más de lo habitual. Puedes reintentar o usar un género del carril instantáneo."
    lower.contains("unknownhost") || lower.contains("failed to connect") || lower.contains("network") ->
      "Sin conexión en este momento. El carril local de 0 tokens sigue disponible."
    else -> clean
  }
}

/**
 * Indicador minimalista de onda de voz (5 cápsulas monolíticas) para Latency Masking honesto.
 * En modo estático o inactivo permanece quieto sin consumir ciclos de animación.
 */
@Composable
fun ViernesVoiceWaveIndicator(
  spec: ViernesLatencyVisualSpec,
  active: Boolean,
  staticVisualMode: Boolean = false,
  width: Dp = 28.dp,
  height: Dp = 18.dp,
  modifier: Modifier = Modifier,
) {
  val phaseValue =
    if (active && !staticVisualMode) {
      val transition = rememberInfiniteTransition(label = "viernes_voice_wave")
      val animated by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = (2.0 * PI).toFloat(),
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = spec.wavePeriodMs, easing = LinearEasing),
              repeatMode = RepeatMode.Restart,
            ),
          label = "viernes_wave_phase",
        )
      animated
    } else {
      0.8f
    }

  Canvas(modifier = modifier.width(width).height(height)) {
    val barCount = 5
    val barWidth = (size.width / (barCount * 2f - 1f)).coerceAtLeast(2f)
    val gap = barWidth
    val centerY = size.height * 0.5f
    val corner = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
    val alpha = spec.waveAlpha.coerceIn(0.25f, 1f)

    for (i in 0 until barCount) {
      val distFromCenter = kotlin.math.abs(i - 2)
      val envelope =
        when (distFromCenter) {
          0 -> 1.0f
          1 -> 0.78f
          else -> 0.52f
        }
      val wave =
        if (active && !staticVisualMode) {
          0.35f + 0.65f * ((sin(phaseValue + i * 0.95f) + 1f) * 0.5f)
        } else {
          0.32f + 0.28f * envelope
        }
      val barH = (size.height * envelope * wave).coerceIn(barWidth, size.height)
      val x = i * (barWidth + gap)
      val barColor =
        when {
          i == 2 && spec.useWarmTint && active -> RoseQuartz.copy(alpha = alpha)
          i == 2 -> IvoryAccent.copy(alpha = alpha)
          else -> TitaniumAccent.copy(alpha = alpha * 0.85f)
        }
      drawRoundRect(
        color = barColor,
        topLeft = Offset(x, centerY - barH * 0.5f),
        size = Size(barWidth, barH),
        cornerRadius = corner,
      )
    }
  }
}

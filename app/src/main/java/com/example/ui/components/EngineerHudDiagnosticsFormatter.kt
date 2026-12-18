package com.example.ui.components

import com.example.BuildConfig
import com.example.audio.DspTelemetryState
import com.example.data.ai.GeminiDiagnostics
import com.example.data.streaming.AudiusDiagnostics
import com.example.model.AudioOutputCategory
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspSettings
import com.example.model.GeminiKeySource
import com.example.model.Track
import com.example.model.TrackSource
import java.util.Locale

/**
 * Formateador puro y sanitizador para la Ficha Técnica (Modo Ingeniero HUD)
 * y el botón "Copiar diagnóstico" dentro de [DiagnosticsMicroPanelCard].
 *
 * - Cero secretos: redacta cualquier API key, Bearer token o parámetro sensible (`AIza...`,
 *   `sk-...`, `x-goog-api-key`, `Authorization`, `api_key=`, `token=`, query strings en URLs).
 * - Nunca imprime la clave de Gemini ni fragmentos; expone únicamente su origen semántico
 *   (`DataStore`, `BuildConfig Debug`, `Proxy Backend` o `Sin clave`).
 */
object EngineerHudDiagnosticsFormatter {

  private val GOOGLE_API_KEY_REGEX = Regex("""AIza[0-9A-Za-z_\-]{16,}""")
  private val GENERIC_SK_KEY_REGEX = Regex("""\bsk-[0-9A-Za-z_\-]{12,}\b""")
  private val BEARER_TOKEN_REGEX = Regex("""(?i)Bearer\s+[0-9A-Za-z._\-+/=]+""")
  private val HEADER_OR_PARAM_SECRET_REGEX =
    Regex(
      """(?i)\b(x-goog-api-key|api[_-]?key|access[_-]?token|auth[_-]?token|authorization|secret|password|token|key)\s*([:=])\s*([^\s,&;\]}"']+)"""
    )

  fun sanitize(raw: String): String {
    if (raw.isEmpty()) return raw
    var clean = GOOGLE_API_KEY_REGEX.replace(raw, "[REDACTADO]")
    clean = GENERIC_SK_KEY_REGEX.replace(clean, "[REDACTADO]")
    clean = BEARER_TOKEN_REGEX.replace(clean, "Bearer [REDACTADO]")
    clean =
      HEADER_OR_PARAM_SECRET_REGEX.replace(clean) { match ->
        "${match.groupValues[1]}${match.groupValues[2]}[REDACTADO]"
      }
    return clean
  }

  fun formatOutputCategory(category: AudioOutputCategory): String =
    when (category) {
      AudioOutputCategory.SPEAKER -> "Altavoz"
      AudioOutputCategory.WIRED -> "Cableado/Aux"
      AudioOutputCategory.BLUETOOTH -> "Bluetooth"
      AudioOutputCategory.USB -> "DAC USB-C"
    }

  fun formatAudioOutputLine(device: AudioOutputDeviceInfo): String {
    val categoryLabel = formatOutputCategory(device.category)
    val cleanName = sanitize(device.deviceName.trim())
    return if (cleanName.isBlank() || cleanName.equals(categoryLabel, ignoreCase = true)) {
      categoryLabel
    } else {
      "$categoryLabel · $cleanName"
    }
  }

  fun formatTrackStreamLine(
    track: Track?,
    telemetrySampleRateHz: Int = 0,
  ): String {
    if (track == null) return "Sin pista activa"
    val codec = sanitize(track.formatLabel.ifBlank { "PCM" })
    val effectiveSampleRate =
      when {
        track.sampleRateHz > 0 -> track.sampleRateHz
        telemetrySampleRateHz > 0 -> telemetrySampleRateHz
        else -> 44100
      }
    val bitratePart =
      if (track.bitrateKbps > 0) "${track.bitrateKbps} kbps" else "Bitrate N/D"
    val sourceTag = if (track.source == TrackSource.STREAM) "Stream" else "Local"
    return "$codec · $effectiveSampleRate Hz · $bitratePart ($sourceTag)"
  }

  fun formatDspPipelineLine(
    dspSettings: DspSettings,
    dspTelemetry: DspTelemetryState,
  ): String {
    val modeLabel = if (dspSettings.dspEnabled) "Activo" else "Bypass"
    val preAmpFormatted = String.format(Locale.US, "%+.1f dB", dspSettings.preAmpDb)
    val headroomFormatted = String.format(Locale.US, "%+.1f dB", dspTelemetry.activeHeadroomDb)
    val limiterLabel =
      if (!dspSettings.dspEnabled) {
        "Bypass"
      } else if (dspTelemetry.isLimiterActive) {
        val gr = String.format(Locale.US, "-%.1f dB", kotlin.math.abs(dspTelemetry.gainReductionDb))
        "Limitando ($gr)"
      } else {
        "En espera"
      }
    return "$modeLabel · Pre-Amp $preAmpFormatted · Headroom $headroomFormatted · Limitador: $limiterLabel"
  }

  fun formatGeminiKeySource(source: GeminiKeySource): String =
    when (source) {
      GeminiKeySource.USER_DATASTORE -> "DataStore"
      GeminiKeySource.BUILD_CONFIG -> "BuildConfig Debug"
      GeminiKeySource.PROXY_BACKEND -> "Proxy Backend"
      GeminiKeySource.NONE -> "Sin clave"
    }

  fun formatDiagnosticReport(
    audiusDiagnostics: AudiusDiagnostics,
    geminiDiagnostics: GeminiDiagnostics,
    audioOutputDevice: AudioOutputDeviceInfo,
    currentTrack: Track?,
    dspSettings: DspSettings,
    dspTelemetry: DspTelemetryState,
    geminiKeySource: GeminiKeySource,
    isPlaying: Boolean,
    appVersionName: String = BuildConfig.VERSION_NAME,
    appVersionCode: Int = BuildConfig.VERSION_CODE,
  ): String {
    val audiusHttp = audiusDiagnostics.lastHttpCode?.let { "HTTP $it" } ?: "En espera"
    val audiusHost =
      audiusDiagnostics.activeHost
        ?.substringBefore("?")
        ?.substringBefore("#")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let(::sanitize)
        ?: "Sin host activo"
    val audiusErr =
      audiusDiagnostics.lastErrorMessage?.trim()?.takeIf { it.isNotEmpty() }?.let(::sanitize)
        ?: "Sin errores"
    val audiusTs = formatDiagnosticsTimestamp(audiusDiagnostics.lastUpdatedAtMs)

    val geminiHttp = geminiDiagnostics.lastHttpCode?.let { "HTTP $it" } ?: "En espera"
    val geminiModel =
      geminiDiagnostics.activeModel?.trim()?.takeIf { it.isNotEmpty() }?.let(::sanitize)
        ?: "Sin modelo activo"
    val geminiLatency = geminiDiagnostics.lastLatencyMs?.let { "$it ms" } ?: "— ms"
    val geminiFallback = if (geminiDiagnostics.usedFallback) "Sí (Respaldo)" else "No"
    val geminiErr =
      geminiDiagnostics.lastErrorMessage?.trim()?.takeIf { it.isNotEmpty() }?.let(::sanitize)
        ?: "Sin errores"
    val geminiTs = formatDiagnosticsTimestamp(geminiDiagnostics.lastUpdatedAtMs)

    return buildString {
      appendLine("=== MYFLOW · FICHA TÉCNICA (MODO INGENIERO HUD) ===")
      appendLine("App: MyFlow v${sanitize(appVersionName)} (build $appVersionCode)")
      appendLine("Reproducción: ${if (isPlaying) "Activa" else "En pausa / Reposo"}")
      appendLine()
      appendLine("[Audio & DSP]")
      appendLine("Salida activa: ${formatAudioOutputLine(audioOutputDevice)}")
      appendLine("Pista / Stream: ${formatTrackStreamLine(currentTrack, dspTelemetry.sampleRateHz)}")
      appendLine("Pipeline DSP: ${formatDspPipelineLine(dspSettings, dspTelemetry)}")
      appendLine()
      appendLine("[Audius Directo]")
      appendLine("Estado: $audiusHttp ($audiusTs)")
      appendLine("Host: $audiusHost")
      appendLine("Detalle: $audiusErr")
      appendLine()
      appendLine("[Gemini AI]")
      appendLine("Origen clave: ${formatGeminiKeySource(geminiKeySource)}")
      appendLine("Estado: $geminiHttp ($geminiTs) · Latencia: $geminiLatency · Fallback: $geminiFallback")
      appendLine("Modelo: $geminiModel")
      appendLine("Detalle: $geminiErr")
    }.trimEnd()
  }
}

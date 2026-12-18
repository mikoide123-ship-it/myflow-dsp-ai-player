package com.example.data.feedback

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import com.example.data.ai.GeminiDiagnostics
import com.example.data.streaming.AudiusDiagnostics
import java.util.Locale

/**
 * Categorías exclusivas del Buzón de Feedback por Voz (comentarios hacia el desarrollador;
 * este módulo NO ejecuta comandos de reproducción).
 */
enum class FeedbackCategory(
  val label: String,
  val subjectTag: String,
) {
  COMMENT(label = "Comentario", subjectTag = "Comentario"),
  SUGGESTION(label = "Sugerencia", subjectTag = "Sugerencia"),
  BUG_REPORT(label = "Problema/Bug", subjectTag = "Problema/Bug"),
}

/**
 * Metadatos técnicos del dispositivo y versión de MyFlow adjuntados automáticamente
 * al reporte de feedback (cero secretos ni datos personales del usuario).
 */
data class DeviceFeedbackMetadata(
  val manufacturer: String,
  val model: String,
  val androidRelease: String,
  val sdkInt: Int,
  val appVersionName: String,
  val appVersionCode: Int,
) {
  val formattedDeviceName: String
    get() {
      val cleanMan = manufacturer.trim()
      val cleanMod = model.trim()
      return when {
        cleanMan.isEmpty() && cleanMod.isEmpty() -> "Dispositivo Android"
        cleanMan.isEmpty() -> cleanMod
        cleanMod.isEmpty() -> cleanMan
        cleanMod.startsWith(cleanMan, ignoreCase = true) -> cleanMod
        else -> {
          val normalizedMan =
            cleanMan.replaceFirstChar { ch ->
              if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
          "$normalizedMan $cleanMod"
        }
      }
    }

  companion object {
    fun fromSystem(): DeviceFeedbackMetadata =
      DeviceFeedbackMetadata(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        androidRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "Desconocida" },
        sdkInt = Build.VERSION.SDK_INT,
        appVersionName = BuildConfig.VERSION_NAME,
        appVersionCode = BuildConfig.VERSION_CODE,
      )
  }
}

/**
 * Resumen técnico de solo lectura derivado de los diagnósticos de red/IA (sin claves ni tokens).
 */
data class FeedbackDiagnosticsSnapshot(
  val audiusHost: String? = null,
  val audiusHttpCode: Int? = null,
  val audiusError: String? = null,
  val geminiModel: String? = null,
  val geminiHttpCode: Int? = null,
  val geminiLatencyMs: Long? = null,
  val geminiUsedFallback: Boolean = false,
  val geminiError: String? = null,
) {
  companion object {
    fun fromDiagnostics(
      audiusDiagnostics: AudiusDiagnostics,
      geminiDiagnostics: GeminiDiagnostics,
    ): FeedbackDiagnosticsSnapshot =
      FeedbackDiagnosticsSnapshot(
        audiusHost = audiusDiagnostics.activeHost,
        audiusHttpCode = audiusDiagnostics.lastHttpCode,
        audiusError = audiusDiagnostics.lastErrorMessage,
        geminiModel = geminiDiagnostics.activeModel,
        geminiHttpCode = geminiDiagnostics.lastHttpCode,
        geminiLatencyMs = geminiDiagnostics.lastLatencyMs,
        geminiUsedFallback = geminiDiagnostics.usedFallback,
        geminiError = geminiDiagnostics.lastErrorMessage,
      )
  }
}

/**
 * Formateador puro y sanitizador de reportes del Buzón de Feedback por Voz.
 *
 * Garantiza:
 * - Estructura clara con categoría, mensaje del usuario, modelo del dispositivo, versión de Android
 *   y versión de MyFlow.
 * - Resumen técnico opcional de solo lectura.
 * - Redacción estricta de cualquier API key, Bearer token o parámetro sensible (`AIza...`,
 *   `x-goog-api-key`, `Authorization`, `key=`, `token=`, etc.) para evitar filtraciones.
 */
object FeedbackReportFormatter {

  private val GOOGLE_API_KEY_REGEX = Regex("""AIza[0-9A-Za-z_\-]{16,}""")
  private val GENERIC_SK_KEY_REGEX = Regex("""\bsk-[0-9A-Za-z_\-]{12,}\b""")
  private val BEARER_TOKEN_REGEX = Regex("""(?i)Bearer\s+[0-9A-Za-z._\-+/=]+""")
  private val HEADER_OR_PARAM_SECRET_REGEX =
    Regex(
      """(?i)\b(x-goog-api-key|api[_-]?key|access[_-]?token|auth[_-]?token|authorization|secret|password|token|key)\s*([:=])\s*([^\s,&;\]}"']+)"""
    )

  fun sanitizeSecrets(raw: String): String {
    if (raw.isEmpty()) return raw
    var sanitized = GOOGLE_API_KEY_REGEX.replace(raw, "[REDACTADO]")
    sanitized = GENERIC_SK_KEY_REGEX.replace(sanitized, "[REDACTADO]")
    sanitized = BEARER_TOKEN_REGEX.replace(sanitized, "Bearer [REDACTADO]")
    sanitized =
      HEADER_OR_PARAM_SECRET_REGEX.replace(sanitized) { match ->
        val fieldName = match.groupValues[1]
        val separator = match.groupValues[2]
        "$fieldName$separator[REDACTADO]"
      }
    return sanitized
  }

  fun formatSubject(
    category: FeedbackCategory,
    appVersionName: String = BuildConfig.VERSION_NAME,
  ): String = "[MyFlow v$appVersionName] Feedback · ${category.subjectTag}"

  fun formatReport(
    category: FeedbackCategory,
    message: String,
    metadata: DeviceFeedbackMetadata = DeviceFeedbackMetadata.fromSystem(),
    diagnostics: FeedbackDiagnosticsSnapshot? = null,
  ): String {
    val safeMessage = sanitizeSecrets(message.trim()).ifBlank { "(Sin mensaje redactado)" }
    val safeDevice = sanitizeSecrets(metadata.formattedDeviceName)
    val safeAndroid = sanitizeSecrets(metadata.androidRelease.ifBlank { "Desconocida" })
    val safeVersionName = sanitizeSecrets(metadata.appVersionName.ifBlank { "1.0" })

    return buildString {
      appendLine("=== MYFLOW · BUZÓN DE FEEDBACK ===")
      appendLine("Tipo: ${category.label}")
      appendLine()
      appendLine("Mensaje:")
      appendLine(safeMessage)
      appendLine()
      appendLine("--- Información del equipo ---")
      appendLine("Equipo: $safeDevice")
      appendLine("Android: $safeAndroid (SDK ${metadata.sdkInt})")
      appendLine("Versión de MyFlow: v$safeVersionName (build ${metadata.appVersionCode})")

      if (diagnostics != null) {
        appendLine()
        appendLine("--- Resumen técnico (solo lectura, sin claves) ---")
        val audiusStatus = diagnostics.audiusHttpCode?.let { "HTTP $it" } ?: "En espera"
        val audiusHost =
          diagnostics.audiusHost?.takeIf { it.isNotBlank() }?.let { sanitizeHostOnly(it) }
            ?: "Sin host activo"
        val audiusErr =
          diagnostics.audiusError?.takeIf { it.isNotBlank() }?.let { " · Error: ${sanitizeSecrets(it)}" }
            ?: " · Sin errores"
        appendLine("Audius: $audiusStatus · Host: $audiusHost$audiusErr")

        val geminiStatus = diagnostics.geminiHttpCode?.let { "HTTP $it" } ?: "En espera"
        val geminiModel =
          diagnostics.geminiModel?.takeIf { it.isNotBlank() }?.let(::sanitizeSecrets)
            ?: "Sin modelo activo"
        val geminiLatency = diagnostics.geminiLatencyMs?.let { " · Latencia: ${it} ms" }.orEmpty()
        val geminiFallback = if (diagnostics.geminiUsedFallback) " · Respaldo" else ""
        val geminiErr =
          diagnostics.geminiError?.takeIf { it.isNotBlank() }?.let { " · Error: ${sanitizeSecrets(it)}" }
            ?: " · Sin errores"
        appendLine("Gemini: $geminiStatus · Modelo: $geminiModel$geminiLatency$geminiFallback$geminiErr")
      }
    }.trimEnd()
  }

  fun buildShareIntent(
    category: FeedbackCategory,
    reportBody: String,
    appVersionName: String = BuildConfig.VERSION_NAME,
  ): Intent {
    val subject = formatSubject(category, appVersionName)
    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, sanitizeSecrets(reportBody))
      }
    return Intent.createChooser(sendIntent, "Enviar feedback de MyFlow")
  }

  fun buildEmailIntent(
    category: FeedbackCategory,
    reportBody: String,
    recipientEmail: String = "",
    appVersionName: String = BuildConfig.VERSION_NAME,
  ): Intent {
    val subject = formatSubject(category, appVersionName)
    return Intent(Intent.ACTION_SENDTO).apply {
      data = Uri.parse("mailto:${Uri.encode(recipientEmail.trim())}")
      putExtra(Intent.EXTRA_SUBJECT, subject)
      putExtra(Intent.EXTRA_TEXT, sanitizeSecrets(reportBody))
    }
  }

  private fun sanitizeHostOnly(rawUrl: String): String {
    val withoutQuery = rawUrl.substringBefore("?").substringBefore("#").trim()
    return sanitizeSecrets(withoutQuery)
  }
}

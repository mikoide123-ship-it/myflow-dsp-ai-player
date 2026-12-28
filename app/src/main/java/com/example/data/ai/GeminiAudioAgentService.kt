package com.example.data.ai

import java.util.Locale
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient

data class LocalTrackHint(
  val id: String,
  val title: String,
  val artist: String,
  val genre: String,
)

data class GeminiUserPersonalizationContext(
  val shortName: String? = null,
  val preferredEqPreset: String? = null,
  val recentAudiusSearches: List<String> = emptyList(),
)

data class GeminiAudioAgentContext(
  val currentTrackTitle: String?,
  val currentTrackArtist: String?,
  val currentTrackGenre: String?,
  val currentBandsDb: List<Float>,
  val bassBoostStrength: Int,
  val spatialEnabled: Boolean,
  val offlineModeEnabled: Boolean,
  val localCatalogSample: List<LocalTrackHint>,
  val outputDeviceCategory: String = "Altavoz",
  val outputDeviceName: String = "Altavoz del dispositivo",
  val playbackSourceType: String = "Biblioteca Local",
  val preAmpDb: Float = 0.0f,
  val autoPreAmpEnabled: Boolean = true,
  val limiterActive: Boolean = false,
  val gainReductionDb: Float = 0.0f,
  val userPersonalization: GeminiUserPersonalizationContext? = null,
)

sealed interface GeminiToolCall {
  data class SetEqualizer10Bands(
    val gainsDb: List<Float>,
    val presetName: String,
    val enableBassBoost: Boolean,
    val enableThx360: Boolean,
    val preAmpDb: Float? = null,
  ) : GeminiToolCall

  data class SearchAndPlayAudius(
    val query: String,
    val autoPlayFirst: Boolean,
  ) : GeminiToolCall

  data class BuildHybridSession(
    val moodDescription: String,
    val localTrackIds: List<String>,
    val audiusSearchQuery: String,
  ) : GeminiToolCall
}

data class GeminiAgentResponse(
  val textReply: String?,
  val toolCalls: List<GeminiToolCall>,
  val modelUsed: String = GeminiModels.HYDROGEN,
  val latencyMs: Long = 0L,
  val usedFallback: Boolean = false,
)

class GeminiAgentException(
  override val message: String,
  val suggestsSettings: Boolean = false,
  val httpCode: Int? = null,
  cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Servicio acústico de Viernes AI respaldado por [GeminiInteractionsClient] (Interactions API).
 *
 * - Usa por defecto [GeminiExecutionPolicy.FastWithFallback] (`gemini-4-hydrogen` con timeout corto
 *   y fallback automático inmediato a `gemini-3.5-flash-lite` ante HTTP 503 o timeout).
 * - Mantiene soporte explícito para tareas largas con `gemini-4-hydrogen` o `gemini-4-neon` vía
 *   [sendLongTaskCommand] o pasando [GeminiExecutionPolicy.LongTask] a [sendCommand].
 * - Expone [diagnostics] como [StateFlow] de solo lectura.
 */
class GeminiAudioAgentService(
  private val interactionsClient: GeminiInteractionsClient = GeminiInteractionsClient(),
) {

  constructor(okHttpClient: OkHttpClient) : this(
    interactionsClient = GeminiInteractionsClient(okHttpClient = okHttpClient)
  )

  val diagnostics: StateFlow<GeminiDiagnostics> = interactionsClient.diagnostics

  val isProxyBackend: Boolean
    get() = interactionsClient.isProxyBackend

  suspend fun sendCommand(
    apiKey: String?,
    userPrompt: String,
    context: GeminiAudioAgentContext,
    policy: GeminiExecutionPolicy = GeminiExecutionPolicy.FastWithFallback(),
  ): Result<GeminiAgentResponse> {
    val cleanPrompt = userPrompt.trim().take(500)
    if (cleanPrompt.isEmpty()) {
      return Result.failure(
        GeminiAgentException("Escribe o dicta una instrucción para Viernes AI.")
      )
    }

    val request = GeminiAgentProtocol.buildInteractionRequest(cleanPrompt, context)
    return interactionsClient
      .createInteraction(apiKey = apiKey, request = request, policy = policy)
      .map { interaction -> GeminiAgentProtocol.mapInteractionResult(interaction) }
  }

  suspend fun sendLongTaskCommand(
    apiKey: String?,
    userPrompt: String,
    context: GeminiAudioAgentContext,
    model: GeminiLongTaskModel = GeminiLongTaskModel.NEON,
    thinkingLevel: String = GeminiInteractionsClient.THINKING_LEVEL_HIGH,
    timeoutMs: Long = GeminiInteractionsClient.DEFAULT_LONG_TASK_TIMEOUT_MS,
    background: Boolean = false,
  ): Result<GeminiAgentResponse> =
    sendCommand(
      apiKey = apiKey,
      userPrompt = userPrompt,
      context = context,
      policy =
        GeminiExecutionPolicy.LongTask(
          model = model,
          timeoutMs = timeoutMs,
          thinkingLevel = thinkingLevel,
          background = background,
        ),
    )

  companion object {
    const val MODEL_ID = GeminiModels.HYDROGEN
    const val FALLBACK_MODEL_ID = GeminiModels.FLASH_LITE
    const val LONG_TASK_MODEL_ID = GeminiModels.NEON
    const val THINKING_LEVEL = GeminiInteractionsClient.THINKING_LEVEL_LOW
  }
}

/**
 * Serialización y validación pura del protocolo Interactions API de Viernes AI
 * (sin dependencias de `org.json` para máxima portabilidad y pruebas unitarias JVM).
 */
object GeminiAgentProtocol {

  const val TOOL_SET_EQ = "set_equalizer_10_bands"
  const val TOOL_SEARCH_AUDIUS = "search_and_play_audius"
  const val TOOL_BUILD_HYBRID = "build_hybrid_session"

  private const val SYSTEM_INSTRUCTION =
    "Eres Viernes AI, asistente acústico de alta precisión y DJ inteligente de MyFlow. " +
      "Responde siempre en español natural, técnico, preciso y muy conciso (máximo 2 frases breves). " +
      "Interpretas intenciones musicales, géneros, estados de ánimo y calibración de frecuencias. " +
      "Recibes telemetría de hardware en vivo: dispositivo de salida activo (Altavoz, Auriculares, Bluetooth o DAC USB-C), " +
      "fuente de reproducción (Biblioteca Local, Audius Streaming o Radio), curva EQ actual, Pre-Amp/Auto-PreAmp y estado del limitador Soft-Knee. " +
      "Adapta siempre tus curvas de EQ y Pre-Amp al hardware conectado (por ejemplo, protege contra saturación en altavoz bajando subgraves y preAmpDb, " +
      "o abre escenario y precisión en audífonos/DAC USB). " +
      "Tienes 3 herramientas ejecutables: " +
      "1) set_equalizer_10_bands para ajustar exactamente las 10 bandas del ecualizador " +
      "(31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz en rango -12.0 a +12.0 dB), " +
      "Sub-Bass/Epicenter, THX 360 y opcionalmente preAmpDb (-12.0 a +6.0 dB). " +
      "2) search_and_play_audius para buscar música gratuita en Audius y reproducirla al instante. " +
      "3) build_hybrid_session para mezclar pistas de la biblioteca local (usando solo localTrackIds válidos " +
      "del contexto provisto) junto con resultados de Audius en una cola dinámica continua. " +
      "Siempre que el usuario pida calibrar sonido para su dispositivo, evitar saturación, buscar música en streaming o armar una mezcla, " +
      "invoca la herramienta correspondiente (puedes invocar más de una si la petición combina EQ y música)."

  fun buildSystemInstruction(context: GeminiAudioAgentContext): String {
    val personalization = context.userPersonalization ?: return SYSTEM_INSTRUCTION
    val parts = buildList {
      personalization.shortName?.trim()?.take(24)?.takeIf { it.isNotEmpty() }?.let {
        add("Usuario: $it")
      }
      personalization.preferredEqPreset?.trim()?.take(48)?.takeIf { it.isNotEmpty() }?.let {
        add("Preset EQ preferido: $it")
      }
      val searches =
        personalization.recentAudiusSearches
          .map { it.trim().take(48) }
          .filter { it.isNotEmpty() }
          .distinct()
          .take(10)
      if (searches.isNotEmpty()) {
        add("Búsquedas recientes en Audius: ${searches.joinToString(", ")}")
      }
    }
    if (parts.isEmpty()) return SYSTEM_INSTRUCTION
    return "$SYSTEM_INSTRUCTION\nPERFIL PERSONALIZADO DEL USUARIO: ${parts.joinToString(" | ")}."
  }

  fun buildInteractionRequest(
    userPrompt: String,
    context: GeminiAudioAgentContext,
  ): GeminiInteractionRequest {
    val contextBlock = buildContextSummary(context)
    val fullPrompt =
      buildString {
        appendLine("CONTEXTO ACTUAL DE MYFLOW:")
        appendLine(contextBlock)
        appendLine()
        append("SOLICITUD DEL USUARIO: ")
        append(userPrompt.trim())
      }

    return GeminiInteractionRequest(
      input = fullPrompt,
      systemInstruction = buildSystemInstruction(context),
      tools =
        listOf(
          buildSetEqDeclaration(),
          buildSearchAudiusDeclaration(),
          buildHybridSessionDeclaration(),
        ),
      store = false,
    )
  }

  fun buildRequestBody(
    userPrompt: String,
    context: GeminiAudioAgentContext,
    model: String = GeminiModels.HYDROGEN,
    thinkingLevel: String = GeminiInteractionsClient.THINKING_LEVEL_LOW,
  ): String =
    GeminiInteractionsClient.buildInteractionPayload(
      model = model,
      request = buildInteractionRequest(userPrompt, context),
      thinkingLevel = thinkingLevel,
    )

  fun mapInteractionResult(interaction: GeminiInteractionResult): GeminiAgentResponse {
    val mappedCalls = interaction.functionCalls.mapNotNull { parseFunctionCall(it.name, it.arguments) }
    return GeminiAgentResponse(
      textReply = interaction.outputText,
      toolCalls = mappedCalls,
      modelUsed = interaction.modelUsed,
      latencyMs = interaction.latencyMs,
      usedFallback = interaction.usedFallback,
    )
  }

  fun parseResponseBody(
    rawJson: String,
    requestedModel: String = GeminiModels.HYDROGEN,
  ): GeminiAgentResponse {
    val interaction =
      GeminiInteractionsClient.parseInteractionResponse(
        rawJson = rawJson,
        requestedModel = requestedModel,
      )
    return mapInteractionResult(interaction)
  }

  private fun parseFunctionCall(name: String, args: JsonObject): GeminiToolCall? {
    return when (name.trim()) {
      TOOL_SET_EQ -> {
        val rawGains =
          (args["gains"] as? JsonArray)
            ?.mapNotNull { el ->
              val v = (el as? JsonPrimitive)?.floatOrNull
              if (v != null && v.isFinite()) v.coerceIn(-12.0f, 12.0f) else null
            }
            .orEmpty()
        val normalizedGains =
          List(10) { idx -> rawGains.getOrElse(idx) { 0.0f }.coerceIn(-12.0f, 12.0f) }
        val presetName =
          args["presetName"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.take(32)
            ?.takeIf { it.isNotEmpty() } ?: "Viernes AI"
        val enableBass = args["enableBassBoost"]?.jsonPrimitive?.booleanOrNull ?: false
        val enableThx = args["enableThx360"]?.jsonPrimitive?.booleanOrNull ?: true
        val rawPreAmp = args["preAmpDb"]?.jsonPrimitive?.floatOrNull
        val cleanPreAmp =
          if (rawPreAmp != null && rawPreAmp.isFinite()) rawPreAmp.coerceIn(-12.0f, 6.0f) else null
        GeminiToolCall.SetEqualizer10Bands(
          gainsDb = normalizedGains,
          presetName = presetName,
          enableBassBoost = enableBass,
          enableThx360 = enableThx,
          preAmpDb = cleanPreAmp,
        )
      }
      TOOL_SEARCH_AUDIUS -> {
        val query =
          args["query"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotEmpty() } ?: return null
        val autoPlayFirst = args["autoPlayFirst"]?.jsonPrimitive?.booleanOrNull ?: true
        GeminiToolCall.SearchAndPlayAudius(query = query, autoPlayFirst = autoPlayFirst)
      }
      TOOL_BUILD_HYBRID -> {
        val mood =
          args["moodDescription"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.take(40)
            ?.takeIf { it.isNotEmpty() } ?: "Sesión Híbrida"
        val localIds =
          (args["localTrackIds"] as? JsonArray)
            ?.mapNotNull { it.asNonBlankString() }
            ?.distinct()
            ?.take(16)
            .orEmpty()
        val audiusQuery =
          args["audiusSearchQuery"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.take(80)
            ?.takeIf { it.isNotEmpty() } ?: mood
        GeminiToolCall.BuildHybridSession(
          moodDescription = mood,
          localTrackIds = localIds,
          audiusSearchQuery = audiusQuery,
        )
      }
      else -> null
    }
  }

  private fun JsonElement.asNonBlankString(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

  private fun buildContextSummary(ctx: GeminiAudioAgentContext): String =
    buildString {
      appendLine(
        "- Hardware de salida activo: ${ctx.outputDeviceCategory} (${ctx.outputDeviceName})"
      )
      appendLine("- Fuente de audio activa: ${ctx.playbackSourceType}")
      if (!ctx.currentTrackTitle.isNullOrBlank()) {
        appendLine(
          "- Pista actual: \"${ctx.currentTrackTitle}\" de ${ctx.currentTrackArtist.orEmpty()} (Género: ${ctx.currentTrackGenre.orEmpty()})"
        )
      } else {
        appendLine("- Pista actual: ninguna en reproducción")
      }
      val bandsSummary =
        ctx.currentBandsDb.take(10).joinToString(", ") {
          String.format(Locale.US, "%+.1f", it)
        }
      appendLine("- EQ 10 bandas actual (dB): [$bandsSummary]")
      val preAmpStr = String.format(Locale.US, "%+.1f dB", ctx.preAmpDb)
      val limiterStr =
        if (ctx.limiterActive) {
          String.format(Locale.US, "ACTIVO (reducción -%.1f dB)", ctx.gainReductionDb)
        } else {
          "En reposo (sin recorte)"
        }
      appendLine(
        "- Protección y DSP: PreAmp=$preAmpStr, AutoPreAmp=${ctx.autoPreAmpEnabled}, LimitadorSoftKnee=$limiterStr, Epicenter=${ctx.bassBoostStrength}/1000, THX360=${ctx.spatialEnabled}, ModoSinRed=${ctx.offlineModeEnabled}"
      )
      if (ctx.localCatalogSample.isNotEmpty()) {
        appendLine("- Catálogo local disponible (usa estos IDs en build_hybrid_session):")
        ctx.localCatalogSample.take(35).forEach { track ->
          appendLine("  * id=${track.id} | ${track.title} - ${track.artist} [${track.genre}]")
        }
      } else {
        appendLine("- Catálogo local disponible: vacío")
      }
    }

  private fun buildSetEqDeclaration(): JsonObject =
    buildJsonObject {
      put("type", "function")
      put("name", TOOL_SET_EQ)
      put(
        "description",
        "Calibra el ecualizador paramétrico de 10 bandas de ProAudioDspEngine (31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz), ajusta Sub-Bass/Epicenter, THX 360 y opcionalmente Pre-Amp, guardando el preset.",
      )
      putJsonObject("parameters") {
        put("type", "object")
        putJsonObject("properties") {
          putJsonObject("gains") {
            put("type", "array")
            put(
              "description",
              "Exactamente 10 valores numéricos en decibelios (-12.0 a +12.0) ordenados para 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz y 16kHz.",
            )
            putJsonObject("items") { put("type", "number") }
          }
          putJsonObject("presetName") {
            put("type", "string")
            put("description", "Nombre breve y elegante en español para el preset aplicado.")
          }
          putJsonObject("enableBassBoost") {
            put("type", "boolean")
            put("description", "Activa o desactiva el refuerzo Sub-Bass/Epicenter.")
          }
          putJsonObject("enableThx360") {
            put("type", "boolean")
            put("description", "Activa o desactiva la espacialización envolvente THX 360.")
          }
          putJsonObject("preAmpDb") {
            put("type", "number")
            put(
              "description",
              "Ganancia opcional de Pre-Amp en dB (-12.0 a +6.0). Redúcela (ej. -3.0 a -6.0 dB) para evitar saturación en bocina o cuando el limitador esté activo.",
            )
          }
        }
        putJsonArray("required") {
          add("gains")
          add("presetName")
          add("enableBassBoost")
          add("enableThx360")
        }
      }
    }

  private fun buildSearchAudiusDeclaration(): JsonObject =
    buildJsonObject {
      put("type", "function")
      put("name", TOOL_SEARCH_AUDIUS)
      put(
        "description",
        "Busca pistas gratuitas en la API de Audius por género, artista o ambiente, las carga en la pestaña Streaming y opcionalmente reproduce la primera pista.",
      )
      putJsonObject("parameters") {
        put("type", "object")
        putJsonObject("properties") {
          putJsonObject("query") {
            put("type", "string")
            put("description", "Término de búsqueda musical limpio y efectivo para Audius.")
          }
          putJsonObject("autoPlayFirst") {
            put("type", "boolean")
            put("description", "Si es true, inicia la reproducción inmediata de la primera pista encontrada.")
          }
        }
        putJsonArray("required") {
          add("query")
          add("autoPlayFirst")
        }
      }
    }

  private fun buildHybridSessionDeclaration(): JsonObject =
    buildJsonObject {
      put("type", "function")
      put("name", TOOL_BUILD_HYBRID)
      put(
        "description",
        "Crea una cola dinámica continua combinando pistas seleccionadas de la biblioteca local con pistas frescas de Audius según el ambiente solicitado.",
      )
      putJsonObject("parameters") {
        put("type", "object")
        putJsonObject("properties") {
          putJsonObject("moodDescription") {
            put("type", "string")
            put("description", "Título corto en español del ambiente o sesión creada.")
          }
          putJsonObject("localTrackIds") {
            put("type", "array")
            put("description", "Lista de IDs exactos del catálogo local provisto en el contexto.")
            putJsonObject("items") { put("type", "string") }
          }
          putJsonObject("audiusSearchQuery") {
            put("type", "string")
            put("description", "Consulta para obtener pistas complementarias en Audius.")
          }
        }
        putJsonArray("required") {
          add("moodDescription")
          add("localTrackIds")
          add("audiusSearchQuery")
        }
      }
    }
}

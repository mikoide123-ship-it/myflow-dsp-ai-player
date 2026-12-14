package com.example.data.ai

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class LocalTrackHint(
  val id: String,
  val title: String,
  val artist: String,
  val genre: String,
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
)

class GeminiAgentException(
  override val message: String,
  val suggestsSettings: Boolean = false,
  cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Cliente HTTP de baja latencia para Google Generative Language API (v1beta) usando
 * el modelo `gemini-4-hydrogen` con `thinkingConfig.thinkingLevel = "LOW"` y
 * Function Calling directo hacia el motor DSP de 10 bandas y Audius.
 */
class GeminiAudioAgentService(
  private val okHttpClient: OkHttpClient = createDefaultClient(),
) {

  suspend fun sendCommand(
    apiKey: String,
    userPrompt: String,
    context: GeminiAudioAgentContext,
  ): Result<GeminiAgentResponse> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isEmpty()) {
        return@withContext Result.failure(
          GeminiAgentException(
            message = "No hay una clave de Gemini configurada. Configúrala en Ajustes.",
            suggestsSettings = true,
          )
        )
      }

      val cleanPrompt = userPrompt.trim().take(500)
      if (cleanPrompt.isEmpty()) {
        return@withContext Result.failure(
          GeminiAgentException("Escribe o dicta una instrucción para Viernes AI.")
        )
      }

      try {
        val payload = GeminiAgentProtocol.buildRequestBody(cleanPrompt, context)
        val request =
          Request.Builder()
            .url(ENDPOINT_URL)
            .header("x-goog-api-key", cleanKey)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        okHttpClient.newCall(request).execute().use { response ->
          val bodyString = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            return@withContext Result.failure(mapHttpError(response.code, bodyString))
          }
          val parsed = GeminiAgentProtocol.parseResponseBody(bodyString)
          Result.success(parsed)
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Result.failure(mapNetworkError(t))
      }
    }

  private fun mapHttpError(code: Int, rawBody: String): GeminiAgentException {
    return when (code) {
      400 -> {
        val lower = rawBody.lowercase(Locale.ROOT)
        val keyRelated = lower.contains("api_key_invalid") || lower.contains("api key")
        GeminiAgentException(
          message =
            if (keyRelated) {
              "La clave de Gemini no es válida. Revísala o actualízala en Ajustes."
            } else {
              "No se pudo interpretar la solicitud con Gemini (HTTP 400). Intenta redactarla de otra forma."
            },
          suggestsSettings = keyRelated,
        )
      }
      401, 403 ->
        GeminiAgentException(
          message = "Tu clave de Gemini fue rechazada o no tiene permisos (HTTP $code). Revísala en Ajustes.",
          suggestsSettings = true,
        )
      404 ->
        GeminiAgentException(
          message = "El modelo gemini-4-hydrogen no está disponible para esta clave (HTTP 404).",
          suggestsSettings = true,
        )
      429 ->
        GeminiAgentException(
          message = "Se alcanzó el límite temporal de cuota de tu clave Gemini (HTTP 429). Intenta de nuevo en unos segundos.",
          suggestsSettings = false,
        )
      in 500..599 ->
        GeminiAgentException(
          message = "El servicio de Gemini está saturado en este momento (HTTP $code). Intenta en unos segundos.",
          suggestsSettings = false,
        )
      else ->
        GeminiAgentException(
          message = "Error de conexión con Gemini (HTTP $code). Intenta nuevamente.",
          suggestsSettings = false,
        )
    }
  }

  private fun mapNetworkError(error: Throwable): GeminiAgentException =
    when (error) {
      is GeminiAgentException -> error
      is UnknownHostException ->
        GeminiAgentException("Sin conexión a internet para contactar a Viernes AI.")
      is SocketTimeoutException ->
        GeminiAgentException("Viernes AI tardó demasiado en responder. Intenta nuevamente.")
      is IOException ->
        GeminiAgentException("Error de red al comunicarse con Gemini. Verifica tu conexión.")
      else ->
        GeminiAgentException("No se pudo procesar tu solicitud con Viernes AI en este momento.")
    }

  companion object {
    const val MODEL_ID = "gemini-4-hydrogen"
    const val THINKING_LEVEL = "LOW"
    const val ENDPOINT_URL =
      "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_ID:generateContent"

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun createDefaultClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
  }
}

/**
 * Serialización y validación pura del protocolo REST v1beta de Gemini 4 Hydrogen
 * (sin dependencias de `org.json` para máxima portabilidad y pruebas unitarias JVM).
 */
object GeminiAgentProtocol {

  private val json = Json { ignoreUnknownKeys = true }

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

  fun buildRequestBody(
    userPrompt: String,
    context: GeminiAudioAgentContext,
  ): String {
    val contextBlock = buildContextSummary(context)
    val fullPrompt =
      buildString {
        appendLine("CONTEXTO ACTUAL DE MYFLOW:")
        appendLine(contextBlock)
        appendLine()
        append("SOLICITUD DEL USUARIO: ")
        append(userPrompt.trim())
      }

    val payload =
      buildJsonObject {
        putJsonObject("systemInstruction") {
          putJsonArray("parts") { add(buildJsonObject { put("text", SYSTEM_INSTRUCTION) }) }
        }
        putJsonArray("contents") {
          add(
            buildJsonObject {
              put("role", "user")
              putJsonArray("parts") { add(buildJsonObject { put("text", fullPrompt) }) }
            }
          )
        }
        putJsonArray("tools") {
          add(
            buildJsonObject {
              putJsonArray("functionDeclarations") {
                add(buildSetEqDeclaration())
                add(buildSearchAudiusDeclaration())
                add(buildHybridSessionDeclaration())
              }
            }
          )
        }
        putJsonObject("generationConfig") {
          put("temperature", 0.4)
          putJsonObject("thinkingConfig") {
            put("thinkingLevel", GeminiAudioAgentService.THINKING_LEVEL)
          }
        }
      }
    return payload.toString()
  }

  fun parseResponseBody(rawJson: String): GeminiAgentResponse {
    if (rawJson.isBlank()) {
      throw GeminiAgentException("La respuesta de Gemini llegó vacía. Intenta nuevamente.")
    }

    val root =
      try {
        json.parseToJsonElement(rawJson).jsonObject
      } catch (e: Exception) {
        throw GeminiAgentException("No se pudo leer la respuesta de Gemini.", cause = e)
      }

    val candidates = root["candidates"] as? JsonArray
    val firstCandidate = candidates?.firstOrNull() as? JsonObject
    val content = firstCandidate?.get("content") as? JsonObject
    val parts = content?.get("parts") as? JsonArray ?: JsonArray(emptyList())

    val textChunks = mutableListOf<String>()
    val toolCalls = mutableListOf<GeminiToolCall>()

    for (partElement in parts) {
      val partObj = partElement as? JsonObject ?: continue
      val isThought = partObj["thought"]?.jsonPrimitive?.booleanOrNull == true
      if (isThought) continue

      val text = partObj["text"]?.jsonPrimitive?.contentOrNull?.trim()
      if (!text.isNullOrEmpty()) {
        textChunks.add(text)
      }

      val fnCall = partObj["functionCall"] as? JsonObject
      if (fnCall != null) {
        parseFunctionCall(fnCall)?.let { toolCalls.add(it) }
      }
    }

    val joinedText = textChunks.joinToString("\n").trim().takeIf { it.isNotEmpty() }
    return GeminiAgentResponse(textReply = joinedText, toolCalls = toolCalls)
  }

  private fun parseFunctionCall(fnCall: JsonObject): GeminiToolCall? {
    val name = fnCall["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: return null
    val args = fnCall["args"] as? JsonObject ?: JsonObject(emptyMap())

    return when (name) {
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
      put("name", TOOL_SET_EQ)
      put(
        "description",
        "Calibra el ecualizador paramétrico de 10 bandas de ProAudioDspEngine (31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz), ajusta Sub-Bass/Epicenter, THX 360 y opcionalmente Pre-Amp, guardando el preset.",
      )
      putJsonObject("parameters") {
        put("type", "OBJECT")
        putJsonObject("properties") {
          putJsonObject("gains") {
            put("type", "ARRAY")
            put(
              "description",
              "Exactamente 10 valores numéricos en decibelios (-12.0 a +12.0) ordenados para 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz y 16kHz.",
            )
            putJsonObject("items") { put("type", "NUMBER") }
          }
          putJsonObject("presetName") {
            put("type", "STRING")
            put("description", "Nombre breve y elegante en español para el preset aplicado.")
          }
          putJsonObject("enableBassBoost") {
            put("type", "BOOLEAN")
            put("description", "Activa o desactiva el refuerzo Sub-Bass/Epicenter.")
          }
          putJsonObject("enableThx360") {
            put("type", "BOOLEAN")
            put("description", "Activa o desactiva la espacialización envolvente THX 360.")
          }
          putJsonObject("preAmpDb") {
            put("type", "NUMBER")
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
      put("name", TOOL_SEARCH_AUDIUS)
      put(
        "description",
        "Busca pistas gratuitas en la API de Audius por género, artista o ambiente, las carga en la pestaña Streaming y opcionalmente reproduce la primera pista.",
      )
      putJsonObject("parameters") {
        put("type", "OBJECT")
        putJsonObject("properties") {
          putJsonObject("query") {
            put("type", "STRING")
            put("description", "Término de búsqueda musical limpio y efectivo para Audius.")
          }
          putJsonObject("autoPlayFirst") {
            put("type", "BOOLEAN")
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
      put("name", TOOL_BUILD_HYBRID)
      put(
        "description",
        "Crea una cola dinámica continua combinando pistas seleccionadas de la biblioteca local con pistas frescas de Audius según el ambiente solicitado.",
      )
      putJsonObject("parameters") {
        put("type", "OBJECT")
        putJsonObject("properties") {
          putJsonObject("moodDescription") {
            put("type", "STRING")
            put("description", "Título corto en español del ambiente o sesión creada.")
          }
          putJsonObject("localTrackIds") {
            put("type", "ARRAY")
            put("description", "Lista de IDs exactos del catálogo local provisto en el contexto.")
            putJsonObject("items") { put("type", "STRING") }
          }
          putJsonObject("audiusSearchQuery") {
            put("type", "STRING")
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

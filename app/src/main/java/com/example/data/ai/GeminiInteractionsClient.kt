package com.example.data.ai

import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Identificadores oficiales vigentes de modelos Gemini compatibles con Interactions API.
 */
object GeminiModels {
  const val HYDROGEN = "gemini-4-hydrogen"
  const val FLASH_LITE = "gemini-3.5-flash-lite"
  const val NEON = "gemini-4-neon"
}

/**
 * Modelos explícitos habilitados para tareas largas / razonamiento profundo sin downgrade silencioso.
 */
enum class GeminiLongTaskModel(val modelId: String) {
  HYDROGEN(GeminiModels.HYDROGEN),
  NEON(GeminiModels.NEON),
}

/**
 * Política de enrutamiento de modelos para [GeminiInteractionsClient].
 */
sealed interface GeminiExecutionPolicy {
  /**
   * Ruta rápida predeterminada con fallback automático:
   * - Intenta primero [primaryModel] (`gemini-4-hydrogen`) con [primaryTimeoutMs] corto.
   * - Ante HTTP 503 o timeout conmuta inmediatamente a [fallbackModel] (`gemini-3.5-flash-lite`).
   */
  data class FastWithFallback(
    val primaryModel: String = GeminiModels.HYDROGEN,
    val fallbackModel: String = GeminiModels.FLASH_LITE,
    val primaryTimeoutMs: Long = GeminiInteractionsClient.DEFAULT_PRIMARY_SHORT_TIMEOUT_MS,
    val fallbackTimeoutMs: Long = GeminiInteractionsClient.DEFAULT_FALLBACK_TIMEOUT_MS,
    val thinkingLevel: String = GeminiInteractionsClient.THINKING_LEVEL_LOW,
  ) : GeminiExecutionPolicy

  /**
   * Opción explícita para tareas largas o análisis profundos sin fallback silencioso a Flash-Lite.
   * Permite seleccionar explícitamente `gemini-4-hydrogen` o `gemini-4-neon` con timeout extendido.
   */
  data class LongTask(
    val model: GeminiLongTaskModel = GeminiLongTaskModel.HYDROGEN,
    val timeoutMs: Long = GeminiInteractionsClient.DEFAULT_LONG_TASK_TIMEOUT_MS,
    val thinkingLevel: String = GeminiInteractionsClient.THINKING_LEVEL_HIGH,
    val background: Boolean = false,
  ) : GeminiExecutionPolicy
}

/**
 * Estado observable de diagnóstico del cliente Gemini para depuración y micro-panel en Ajustes.
 */
data class GeminiDiagnostics(
  val activeModel: String? = null,
  val lastLatencyMs: Long? = null,
  val lastHttpCode: Int? = null,
  val lastErrorMessage: String? = null,
  val lastUpdatedAtMs: Long = 0L,
  val usedFallback: Boolean = false,
)

data class GeminiInteractionRequest(
  val input: String,
  val systemInstruction: String? = null,
  val tools: List<JsonObject> = emptyList(),
  val previousInteractionId: String? = null,
  val store: Boolean? = null,
  val maxOutputTokens: Int? = null,
  val apiVersion: String = GeminiInteractionsClient.DEFAULT_API_VERSION,
)

data class GeminiFunctionCallStep(
  val id: String?,
  val name: String,
  val arguments: JsonObject,
)

data class GeminiInteractionResult(
  val interactionId: String?,
  val status: String,
  val modelUsed: String,
  val outputText: String?,
  val functionCalls: List<GeminiFunctionCallStep>,
  val rawJson: String,
  val httpCode: Int,
  val latencyMs: Long,
  val usedFallback: Boolean,
)

/**
 * Cliente HTTP centralizado para Gemini Interactions API (`POST /{apiVersion}/interactions`).
 *
 * Características:
 * - Autenticación exclusiva mediante cabecera `x-goog-api-key` (nunca en query params ni
 *   hardcodeada en Kotlin) y compatibilidad transparente con proxy/backend en Cloud Run
 *   configurando [baseUrl] y opcionalmente [additionalHeadersProvider].
 * - Cabecera `Api-Revision: 2026-05-20` requerida por Interactions API REST.
 * - Enrutador con fallback automático: `gemini-4-hydrogen` (timeout corto) ->
 *   `gemini-3.5-flash-lite` ante HTTP 503 o timeout, más política explícita [GeminiExecutionPolicy.LongTask]
 *   para `gemini-4-hydrogen` / `gemini-4-neon`.
 * - Expone [diagnostics] como [StateFlow] de solo lectura con modelo que respondió, latencia en ms,
 *   último código y mensaje de error HTTP y marca de tiempo.
 */
class GeminiInteractionsClient(
  baseUrl: String = DEFAULT_BASE_URL,
  private val okHttpClient: OkHttpClient = createDefaultClient(),
  private val additionalHeadersProvider: () -> Map<String, String> = { emptyMap() },
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val elapsedMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {

  private sealed interface AttemptOutcome {
    data class Success(val result: GeminiInteractionResult) : AttemptOutcome

    data class Failure(
      val exception: GeminiAgentException,
      val httpCode: Int?,
      val diagnosticMessage: String,
      val latencyMs: Long,
      val shouldTriggerFallback: Boolean,
    ) : AttemptOutcome
  }

  val normalizedBaseUrl: String = normalizeBaseUrl(baseUrl)
  val isProxyBackend: Boolean = isCustomProxyUrl(normalizedBaseUrl)

  private val _diagnostics = MutableStateFlow(GeminiDiagnostics())
  val diagnostics: StateFlow<GeminiDiagnostics> = _diagnostics.asStateFlow()

  suspend fun createInteraction(
    apiKey: String?,
    request: GeminiInteractionRequest,
    policy: GeminiExecutionPolicy = GeminiExecutionPolicy.FastWithFallback(),
  ): Result<GeminiInteractionResult> =
    withContext(ioDispatcher) {
      val cleanKey = apiKey?.trim().orEmpty()
      if (cleanKey.isEmpty() && !isProxyBackend) {
        return@withContext Result.failure(
          GeminiAgentException(
            message = "No hay una clave de Gemini configurada. Configúrala en Ajustes.",
            suggestsSettings = true,
          )
        )
      }

      if (request.input.isBlank()) {
        return@withContext Result.failure(
          GeminiAgentException("Escribe o dicta una instrucción para Viernes AI.")
        )
      }

      when (policy) {
        is GeminiExecutionPolicy.FastWithFallback ->
          executeFastWithFallback(
            cleanKey = cleanKey,
            request = request,
            policy = policy,
          )
        is GeminiExecutionPolicy.LongTask ->
          executeSingleModel(
            cleanKey = cleanKey,
            request = request,
            model = policy.model.modelId,
            timeoutMs = policy.timeoutMs,
            thinkingLevel = policy.thinkingLevel,
            background = policy.background,
            usedFallback = false,
          )
      }
    }

  suspend fun getInteraction(
    apiKey: String?,
    interactionId: String,
    apiVersion: String = DEFAULT_API_VERSION,
    timeoutMs: Long = DEFAULT_FALLBACK_TIMEOUT_MS,
  ): Result<GeminiInteractionResult> =
    withContext(ioDispatcher) {
      val cleanKey = apiKey?.trim().orEmpty()
      if (cleanKey.isEmpty() && !isProxyBackend) {
        return@withContext Result.failure(
          GeminiAgentException(
            message = "No hay una clave de Gemini configurada. Configúrala en Ajustes.",
            suggestsSettings = true,
          )
        )
      }
      val cleanId = interactionId.trim()
      if (cleanId.isEmpty()) {
        return@withContext Result.failure(GeminiAgentException("El ID de interacción es inválido."))
      }

      val endpoint = "${resolveInteractionsUrl(normalizedBaseUrl, apiVersion)}/$cleanId"
      val attemptStart = elapsedMs()
      try {
        val httpRequest =
          buildBaseRequest(endpoint = endpoint, cleanKey = cleanKey)
            .get()
            .build()

        val attemptClient = clientWithTimeout(timeoutMs)
        attemptClient.newCall(httpRequest).execute().use { response ->
          val latency = (elapsedMs() - attemptStart).coerceAtLeast(0L)
          val bodyString = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            val diagMsg = formatHttpDiagnosticMessage(response.code, bodyString, model = null)
            recordFailureDiagnostics(
              latencyMs = latency,
              httpCode = response.code,
              errorMessage = diagMsg,
              usedFallback = false,
            )
            return@withContext Result.failure(
              mapHttpError(code = response.code, rawBody = bodyString, model = "Gemini")
            )
          }

          val parsed =
            parseInteractionResponse(
              rawJson = bodyString,
              requestedModel = "",
              httpCode = response.code,
              latencyMs = latency,
              usedFallback = false,
            )
          recordSuccessDiagnostics(parsed)
          Result.success(parsed)
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        val latency = (elapsedMs() - attemptStart).coerceAtLeast(0L)
        val diagMsg = formatThrowableDiagnostic(t, model = null)
        recordFailureDiagnostics(
          latencyMs = latency,
          httpCode = (t as? GeminiAgentException)?.httpCode,
          errorMessage = diagMsg,
          usedFallback = false,
        )
        Result.failure(mapNetworkError(t))
      }
    }

  private fun executeFastWithFallback(
    cleanKey: String,
    request: GeminiInteractionRequest,
    policy: GeminiExecutionPolicy.FastWithFallback,
  ): Result<GeminiInteractionResult> {
    val primaryOutcome =
      executeAttempt(
        cleanKey = cleanKey,
        request = request,
        model = policy.primaryModel,
        timeoutMs = policy.primaryTimeoutMs,
        thinkingLevel = policy.thinkingLevel,
        background = false,
        usedFallback = false,
      )

    return when (primaryOutcome) {
      is AttemptOutcome.Success -> {
        recordSuccessDiagnostics(primaryOutcome.result)
        Result.success(primaryOutcome.result)
      }
      is AttemptOutcome.Failure -> {
        if (!primaryOutcome.shouldTriggerFallback || policy.fallbackModel == policy.primaryModel) {
          recordFailureDiagnostics(
            latencyMs = primaryOutcome.latencyMs,
            httpCode = primaryOutcome.httpCode,
            errorMessage = primaryOutcome.diagnosticMessage,
            usedFallback = false,
          )
          return Result.failure(primaryOutcome.exception)
        }

        val fallbackOutcome =
          executeAttempt(
            cleanKey = cleanKey,
            request = request,
            model = policy.fallbackModel,
            timeoutMs = policy.fallbackTimeoutMs,
            thinkingLevel = policy.thinkingLevel,
            background = false,
            usedFallback = true,
          )

        when (fallbackOutcome) {
          is AttemptOutcome.Success -> {
            recordSuccessDiagnostics(fallbackOutcome.result)
            Result.success(fallbackOutcome.result)
          }
          is AttemptOutcome.Failure -> {
            recordFailureDiagnostics(
              latencyMs = fallbackOutcome.latencyMs,
              httpCode = fallbackOutcome.httpCode ?: primaryOutcome.httpCode,
              errorMessage = fallbackOutcome.diagnosticMessage,
              usedFallback = true,
            )
            Result.failure(fallbackOutcome.exception)
          }
        }
      }
    }
  }

  private fun executeSingleModel(
    cleanKey: String,
    request: GeminiInteractionRequest,
    model: String,
    timeoutMs: Long,
    thinkingLevel: String,
    background: Boolean,
    usedFallback: Boolean,
  ): Result<GeminiInteractionResult> {
    return when (
      val outcome =
        executeAttempt(
          cleanKey = cleanKey,
          request = request,
          model = model,
          timeoutMs = timeoutMs,
          thinkingLevel = thinkingLevel,
          background = background,
          usedFallback = usedFallback,
        )
    ) {
      is AttemptOutcome.Success -> {
        recordSuccessDiagnostics(outcome.result)
        Result.success(outcome.result)
      }
      is AttemptOutcome.Failure -> {
        recordFailureDiagnostics(
          latencyMs = outcome.latencyMs,
          httpCode = outcome.httpCode,
          errorMessage = outcome.diagnosticMessage,
          usedFallback = usedFallback,
        )
        Result.failure(outcome.exception)
      }
    }
  }

  private fun executeAttempt(
    cleanKey: String,
    request: GeminiInteractionRequest,
    model: String,
    timeoutMs: Long,
    thinkingLevel: String,
    background: Boolean,
    usedFallback: Boolean,
  ): AttemptOutcome {
    val endpoint = resolveInteractionsUrl(normalizedBaseUrl, request.apiVersion)
    val payload =
      buildInteractionPayload(
        model = model,
        request = request,
        thinkingLevel = normalizeThinkingLevelForModel(model, thinkingLevel),
        background = background,
      )
    val attemptStart = elapsedMs()

    return try {
      val httpRequest =
        buildBaseRequest(endpoint = endpoint, cleanKey = cleanKey)
          .post(payload.toRequestBody(JSON_MEDIA_TYPE))
          .build()

      val attemptClient = clientWithTimeout(timeoutMs)
      attemptClient.newCall(httpRequest).execute().use { response ->
        val latency = (elapsedMs() - attemptStart).coerceAtLeast(0L)
        val bodyString = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val exception = mapHttpError(code = response.code, rawBody = bodyString, model = model)
          val diagMsg = formatHttpDiagnosticMessage(response.code, bodyString, model = model)
          return AttemptOutcome.Failure(
            exception = exception,
            httpCode = response.code,
            diagnosticMessage = diagMsg,
            latencyMs = latency,
            shouldTriggerFallback = response.code == HTTP_SERVICE_UNAVAILABLE,
          )
        }

        val parsed =
          parseInteractionResponse(
            rawJson = bodyString,
            requestedModel = model,
            httpCode = response.code,
            latencyMs = latency,
            usedFallback = usedFallback,
          )
        AttemptOutcome.Success(parsed)
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (t: Throwable) {
      val latency = (elapsedMs() - attemptStart).coerceAtLeast(0L)
      val isTimeout = isTimeoutThrowable(t)
      val exception = mapNetworkError(t)
      val diagMsg = formatThrowableDiagnostic(t, model = model)
      AttemptOutcome.Failure(
        exception = exception,
        httpCode = (t as? GeminiAgentException)?.httpCode,
        diagnosticMessage = diagMsg,
        latencyMs = latency,
        shouldTriggerFallback = isTimeout,
      )
    }
  }

  private fun buildBaseRequest(endpoint: String, cleanKey: String): Request.Builder {
    val builder =
      Request.Builder()
        .url(endpoint)
        .header("Accept", "application/json")
        .header(HEADER_API_REVISION, API_REVISION_VALUE)

    if (cleanKey.isNotEmpty()) {
      builder.header(HEADER_API_KEY, cleanKey)
    }

    val extraHeaders = additionalHeadersProvider()
    for ((name, value) in extraHeaders) {
      val trimmedName = name.trim()
      val trimmedValue = value.trim()
      if (
        trimmedName.isNotEmpty() &&
          trimmedValue.isNotEmpty() &&
          !trimmedName.equals(HEADER_API_KEY, ignoreCase = true)
      ) {
        builder.header(trimmedName, trimmedValue)
      }
    }
    return builder
  }

  private fun clientWithTimeout(timeoutMs: Long): OkHttpClient {
    val safeTimeout = timeoutMs.coerceAtLeast(1L)
    return okHttpClient
      .newBuilder()
      .connectTimeout(safeTimeout.coerceAtMost(DEFAULT_CONNECT_TIMEOUT_MS), TimeUnit.MILLISECONDS)
      .writeTimeout(safeTimeout.coerceAtMost(DEFAULT_WRITE_TIMEOUT_MS), TimeUnit.MILLISECONDS)
      .readTimeout(safeTimeout, TimeUnit.MILLISECONDS)
      .callTimeout(safeTimeout, TimeUnit.MILLISECONDS)
      .build()
  }

  private fun recordSuccessDiagnostics(result: GeminiInteractionResult) {
    _diagnostics.value =
      GeminiDiagnostics(
        activeModel = result.modelUsed,
        lastLatencyMs = result.latencyMs,
        lastHttpCode = result.httpCode,
        lastErrorMessage = null,
        lastUpdatedAtMs = clockMs(),
        usedFallback = result.usedFallback,
      )
  }

  private fun recordFailureDiagnostics(
    latencyMs: Long,
    httpCode: Int?,
    errorMessage: String,
    usedFallback: Boolean,
  ) {
    _diagnostics.value =
      GeminiDiagnostics(
        activeModel = null,
        lastLatencyMs = latencyMs,
        lastHttpCode = httpCode,
        lastErrorMessage = errorMessage,
        lastUpdatedAtMs = clockMs(),
        usedFallback = usedFallback,
      )
  }

  companion object {
    const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"
    const val OFFICIAL_HOST = "generativelanguage.googleapis.com"
    const val DEFAULT_API_VERSION = "v1"
    const val HEADER_API_KEY = "x-goog-api-key"
    const val HEADER_API_REVISION = "Api-Revision"
    const val API_REVISION_VALUE = "2026-05-20"

    const val THINKING_LEVEL_LOW = "low"
    const val THINKING_LEVEL_MEDIUM = "medium"
    const val THINKING_LEVEL_HIGH = "high"
    const val THINKING_LEVEL_XHIGH = "xhigh"

    const val HTTP_SERVICE_UNAVAILABLE = 503

    const val DEFAULT_PRIMARY_SHORT_TIMEOUT_MS = 12_000L
    const val DEFAULT_FALLBACK_TIMEOUT_MS = 15_000L
    const val DEFAULT_LONG_TASK_TIMEOUT_MS = 120_000L
    private const val DEFAULT_CONNECT_TIMEOUT_MS = 10_000L
    private const val DEFAULT_WRITE_TIMEOUT_MS = 15_000L

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }

    private fun createDefaultClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(DEFAULT_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(DEFAULT_FALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .writeTimeout(DEFAULT_WRITE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    fun normalizeBaseUrl(rawBaseUrl: String): String {
      val trimmed = rawBaseUrl.trim().trimEnd('/')
      if (trimmed.isEmpty()) return DEFAULT_BASE_URL
      val parsed = trimmed.toHttpUrlOrNull() ?: return DEFAULT_BASE_URL
      val isLocalhost =
        parsed.host.equals("localhost", ignoreCase = true) ||
          parsed.host == "127.0.0.1" ||
          parsed.host == "::1"
      return if (parsed.isHttps || isLocalhost) trimmed else DEFAULT_BASE_URL
    }

    fun isCustomProxyUrl(rawBaseUrl: String): Boolean {
      val parsed = normalizeBaseUrl(rawBaseUrl).toHttpUrlOrNull() ?: return false
      return !parsed.host.equals(OFFICIAL_HOST, ignoreCase = true)
    }

    fun resolveInteractionsUrl(
      baseUrl: String = DEFAULT_BASE_URL,
      apiVersion: String = DEFAULT_API_VERSION,
    ): String {
      val cleanBase = normalizeBaseUrl(baseUrl)
      if (cleanBase.endsWith("/interactions", ignoreCase = true)) {
        return cleanBase
      }
      val cleanVersion = apiVersion.trim().trim('/').ifEmpty { DEFAULT_API_VERSION }
      return "$cleanBase/$cleanVersion/interactions"
    }

    fun normalizeThinkingLevelForModel(model: String, rawLevel: String): String {
      val clean = rawLevel.trim().lowercase(Locale.ROOT)
      return if (model == GeminiModels.FLASH_LITE) {
        when (clean) {
          "minimal", "low", "medium", "high" -> clean
          "xhigh" -> THINKING_LEVEL_HIGH
          else -> THINKING_LEVEL_LOW
        }
      } else {
        when (clean) {
          "low", "medium", "high", "xhigh" -> clean
          "minimal" -> THINKING_LEVEL_LOW
          else -> THINKING_LEVEL_LOW
        }
      }
    }

    fun buildInteractionPayload(
      model: String,
      request: GeminiInteractionRequest,
      thinkingLevel: String = THINKING_LEVEL_LOW,
      background: Boolean = false,
    ): String {
      val effectiveStore =
        if (background || !request.previousInteractionId.isNullOrBlank()) {
          true
        } else {
          request.store ?: false
        }

      val payload =
        buildJsonObject {
          put("model", model)
          put("store", effectiveStore)
          if (background) {
            put("background", true)
          }
          request.previousInteractionId?.trim()?.takeIf { it.isNotEmpty() }?.let { prevId ->
            put("previous_interaction_id", prevId)
          }
          request.systemInstruction?.trim()?.takeIf { it.isNotEmpty() }?.let { sys ->
            put("system_instruction", sys)
          }
          put("input", request.input)
          if (request.tools.isNotEmpty()) {
            put("tools", buildJsonArray { request.tools.forEach { add(it) } })
          }
          putJsonObject("generation_config") {
            put("thinking_level", normalizeThinkingLevelForModel(model, thinkingLevel))
            request.maxOutputTokens?.takeIf { it > 0 }?.let { maxTokens ->
              put("max_output_tokens", maxTokens)
            }
          }
        }
      return payload.toString()
    }

    fun parseInteractionResponse(
      rawJson: String,
      requestedModel: String,
      httpCode: Int = 200,
      latencyMs: Long = 0L,
      usedFallback: Boolean = false,
    ): GeminiInteractionResult {
      if (rawJson.isBlank()) {
        throw GeminiAgentException(
          message = "La respuesta de Gemini llegó vacía. Intenta nuevamente.",
          httpCode = httpCode,
        )
      }

      val root =
        try {
          json.parseToJsonElement(rawJson).jsonObject
        } catch (e: Exception) {
          throw GeminiAgentException(
            message = "No se pudo leer la respuesta de Gemini.",
            httpCode = httpCode,
            cause = e,
          )
        }

      val interactionId = root["id"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
      val status = root["status"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { "completed" }
      val resolvedModel =
        root["model"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
          ?: requestedModel.ifBlank { GeminiModels.HYDROGEN }

      if (status.equals("failed", ignoreCase = true)) {
        val errorSummary = extractErrorSummary(root) ?: "La interacción de Gemini falló en el servidor."
        throw GeminiAgentException(message = errorSummary, httpCode = httpCode)
      }

      val steps = root["steps"] as? JsonArray ?: JsonArray(emptyList())
      val textChunks = mutableListOf<String>()
      val functionCalls = mutableListOf<GeminiFunctionCallStep>()

      for (stepEl in steps) {
        val stepObj = stepEl as? JsonObject ?: continue
        when (stepObj["type"]?.jsonPrimitive?.contentOrNull?.trim()) {
          "thought" -> continue
          "model_output" -> {
            val contentArray = stepObj["content"] as? JsonArray ?: continue
            for (contentEl in contentArray) {
              val contentObj = contentEl as? JsonObject ?: continue
              val contentType = contentObj["type"]?.jsonPrimitive?.contentOrNull?.trim()
              if (contentType == null || contentType == "text") {
                val text = contentObj["text"]?.jsonPrimitive?.contentOrNull?.trim()
                if (!text.isNullOrEmpty()) {
                  textChunks.add(text)
                }
              }
            }
          }
          "function_call" -> {
            val fnName = stepObj["name"]?.jsonPrimitive?.contentOrNull?.trim() ?: continue
            val fnId = stepObj["id"]?.jsonPrimitive?.contentOrNull?.trim()
            val args =
              (stepObj["arguments"] as? JsonObject)
                ?: (stepObj["args"] as? JsonObject)
                ?: JsonObject(emptyMap())
            functionCalls.add(GeminiFunctionCallStep(id = fnId, name = fnName, arguments = args))
          }
        }
      }

      return GeminiInteractionResult(
        interactionId = interactionId,
        status = status,
        modelUsed = resolvedModel,
        outputText = textChunks.joinToString("\n").trim().takeIf { it.isNotEmpty() },
        functionCalls = functionCalls,
        rawJson = rawJson,
        httpCode = httpCode,
        latencyMs = latencyMs,
        usedFallback = usedFallback,
      )
    }

    private fun isTimeoutThrowable(error: Throwable): Boolean {
      var current: Throwable? = error
      while (current != null) {
        if (current is SocketTimeoutException || current is InterruptedIOException) {
          return true
        }
        current = current.cause
      }
      return false
    }

    private fun extractErrorSummary(root: JsonObject): String? {
      val errorObj = root["error"] as? JsonObject
      if (errorObj != null) {
        val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull?.trim()
        val code = errorObj["status"]?.jsonPrimitive?.contentOrNull?.trim()
          ?: errorObj["code"]?.jsonPrimitive?.contentOrNull?.trim()
        if (!msg.isNullOrEmpty()) {
          return if (!code.isNullOrEmpty()) "$code: $msg" else msg
        }
      }
      val errorsArr = root["errors"] as? JsonArray
      val firstErr = errorsArr?.firstOrNull() as? JsonObject
      if (firstErr != null) {
        val msg = firstErr["message"]?.jsonPrimitive?.contentOrNull?.trim()
        val code = firstErr["code"]?.jsonPrimitive?.contentOrNull?.trim()
        if (!msg.isNullOrEmpty()) {
          return if (!code.isNullOrEmpty()) "$code: $msg" else msg
        }
      }
      return null
    }

    private fun formatHttpDiagnosticMessage(code: Int, rawBody: String, model: String?): String {
      val parsedDetail =
        runCatching {
          val obj = json.parseToJsonElement(rawBody).jsonObject
          extractErrorSummary(obj)
        }.getOrNull()
      val modelPrefix = if (!model.isNullOrBlank()) "$model · " else ""
      val detail = parsedDetail?.take(120) ?: rawBody.trim().take(120).ifEmpty { "Error HTTP" }
      return "${modelPrefix}HTTP $code: $detail"
    }

    private fun formatThrowableDiagnostic(error: Throwable, model: String?): String {
      val modelPrefix = if (!model.isNullOrBlank()) "$model · " else ""
      return when {
        error is GeminiAgentException -> "${modelPrefix}${error.message}".take(160)
        isTimeoutThrowable(error) -> "${modelPrefix}Timeout agotado"
        error is UnknownHostException -> "${modelPrefix}Sin conexión / DNS"
        error is IOException -> "${modelPrefix}Error de red (${error.message ?: "IO"})".take(160)
        else -> "${modelPrefix}${error.message ?: "Error inesperado"}".take(160)
      }
    }

    private fun mapHttpError(code: Int, rawBody: String, model: String): GeminiAgentException {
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
            httpCode = code,
          )
        }
        401, 403 ->
          GeminiAgentException(
            message = "Tu clave de Gemini fue rechazada o no tiene permisos (HTTP $code). Revísala en Ajustes.",
            suggestsSettings = true,
            httpCode = code,
          )
        404 ->
          GeminiAgentException(
            message = "El modelo $model no está disponible para esta clave (HTTP 404).",
            suggestsSettings = true,
            httpCode = code,
          )
        429 ->
          GeminiAgentException(
            message = "Se alcanzó el límite temporal de cuota de tu clave Gemini (HTTP 429). Intenta de nuevo en unos segundos.",
            suggestsSettings = false,
            httpCode = code,
          )
        in 500..599 ->
          GeminiAgentException(
            message = "El servicio de Gemini está saturado en este momento (HTTP $code). Intenta en unos segundos.",
            suggestsSettings = false,
            httpCode = code,
          )
        else ->
          GeminiAgentException(
            message = "Error de conexión con Gemini (HTTP $code). Intenta nuevamente.",
            suggestsSettings = false,
            httpCode = code,
          )
      }
    }

    private fun mapNetworkError(error: Throwable): GeminiAgentException =
      when {
        error is GeminiAgentException -> error
        error is UnknownHostException ->
          GeminiAgentException("Sin conexión a internet para contactar a Viernes AI.", cause = error)
        isTimeoutThrowable(error) ->
          GeminiAgentException(
            "Viernes AI tardó demasiado en responder. Intenta nuevamente.",
            cause = error,
          )
        error is IOException ->
          GeminiAgentException(
            "Error de red al comunicarse con Gemini. Verifica tu conexión.",
            cause = error,
          )
        else ->
          GeminiAgentException(
            "No se pudo procesar tu solicitud con Viernes AI en este momento.",
            cause = error,
          )
      }
  }
}

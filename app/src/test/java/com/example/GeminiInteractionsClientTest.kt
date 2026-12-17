package com.example

import com.example.data.ai.GeminiAgentException
import com.example.data.ai.GeminiAudioAgentContext
import com.example.data.ai.GeminiAudioAgentService
import com.example.data.ai.GeminiExecutionPolicy
import com.example.data.ai.GeminiInteractionRequest
import com.example.data.ai.GeminiInteractionsClient
import com.example.data.ai.GeminiLongTaskModel
import com.example.data.ai.GeminiModels
import com.example.data.ai.GeminiToolCall
import com.example.data.local.SettingsDataStore
import com.example.model.GeminiKeySource
import java.net.SocketTimeoutException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiInteractionsClientTest {

  private val json = Json { ignoreUnknownKeys = true }

  private fun jsonResponse(
    request: Request,
    code: Int,
    body: String,
    contentType: String = "application/json",
  ): Response =
    Response.Builder()
      .request(request)
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message(if (code in 200..299) "OK" else "Error $code")
      .body(body.toResponseBody(contentType.toMediaType()))
      .build()

  private fun Request.readBodyText(): String {
    val buffer = Buffer()
    body?.writeTo(buffer)
    return buffer.readUtf8()
  }

  private fun sampleContext(): GeminiAudioAgentContext =
    GeminiAudioAgentContext(
      currentTrackTitle = "Obsidian Pulse",
      currentTrackArtist = "MyFlow Collective",
      currentTrackGenre = "Electronic",
      currentBandsDb = List(10) { 0f },
      bassBoostStrength = 300,
      spatialEnabled = true,
      offlineModeEnabled = false,
      localCatalogSample = emptyList(),
    )

  @Test
  fun `primary gemini-4-hydrogen sends x-goog-api-key header to interactions v1 and updates diagnostics`() =
    runTest {
      var capturedUrl = ""
      var capturedApiKeyHeader: String? = null
      var capturedRevisionHeader: String? = null
      var capturedBody = ""
      var fakeClock = 1_700_000_001_000L
      var fakeElapsed = 5_000L

      val interceptor = Interceptor { chain ->
        val req = chain.request()
        capturedUrl = req.url.toString()
        capturedApiKeyHeader = req.header("x-goog-api-key")
        capturedRevisionHeader = req.header("Api-Revision")
        capturedBody = req.readBodyText()
        fakeElapsed += 185L
        jsonResponse(
          req,
          200,
          """
          {
            "id": "v1_inter_1",
            "status": "completed",
            "model": "gemini-4-hydrogen",
            "steps": [
              { "type": "thought", "signature": "enc_sig" },
              {
                "type": "model_output",
                "content": [{ "type": "text", "text": "Curva calibrada para estudio." }]
              }
            ]
          }
          """.trimIndent(),
        )
      }

      val client =
        GeminiInteractionsClient(
          okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
          ioDispatcher = StandardTestDispatcher(testScheduler),
          clockMs = { fakeClock },
          elapsedMs = { fakeElapsed },
        )

      val result =
        client.createInteraction(
          apiKey = "test-runtime-key-1234",
          request = GeminiInteractionRequest(input = "Ajusta sonido limpio"),
        )

      assertTrue(result.isSuccess)
      assertEquals("https://generativelanguage.googleapis.com/v1/interactions", capturedUrl)
      assertFalse("API key must never appear in URL query params", capturedUrl.contains("key="))
      assertEquals("test-runtime-key-1234", capturedApiKeyHeader)
      assertEquals(GeminiInteractionsClient.API_REVISION_VALUE, capturedRevisionHeader)
      assertTrue(capturedBody.contains("\"model\":\"gemini-4-hydrogen\""))
      assertFalse(capturedBody.contains("\"temperature\""))

      val response = result.getOrThrow()
      assertEquals(GeminiModels.HYDROGEN, response.modelUsed)
      assertEquals("Curva calibrada para estudio.", response.outputText)
      assertEquals(185L, response.latencyMs)
      assertFalse(response.usedFallback)

      val diag = client.diagnostics.value
      assertEquals(GeminiModels.HYDROGEN, diag.activeModel)
      assertEquals(185L, diag.lastLatencyMs)
      assertEquals(200, diag.lastHttpCode)
      assertNull(diag.lastErrorMessage)
      assertEquals(1_700_000_001_000L, diag.lastUpdatedAtMs)
      assertFalse(diag.usedFallback)
    }

  @Test
  fun `router automatically falls back from gemini-4-hydrogen to gemini-3_5-flash-lite on HTTP 503`() =
    runTest {
      val requestedModels = mutableListOf<String>()
      var fakeClock = 1_700_000_010_000L
      var fakeElapsed = 10_000L

      val interceptor = Interceptor { chain ->
        val req = chain.request()
        val bodyObj = json.parseToJsonElement(req.readBodyText()).jsonObject
        val model = bodyObj["model"]!!.jsonPrimitive.content
        requestedModels.add(model)

        if (model == GeminiModels.HYDROGEN) {
          fakeElapsed += 120L
          jsonResponse(
            req,
            503,
            """{"error":{"code":503,"status":"UNAVAILABLE","message":"Model overloaded"}}""",
          )
        } else {
          fakeElapsed += 240L
          jsonResponse(
            req,
            200,
            """
            {
              "id": "v1_fallback_503",
              "status": "requires_action",
              "model": "gemini-3.5-flash-lite",
              "steps": [
                {
                  "type": "function_call",
                  "id": "call_fb",
                  "name": "set_equalizer_10_bands",
                  "arguments": {
                    "gains": [4.0, 3.0, 1.5, 0.0, 0.0, 0.5, 1.0, 2.0, 2.5, 2.0],
                    "presetName": "Respaldo Rápido",
                    "enableBassBoost": true,
                    "enableThx360": true
                  }
                }
              ]
            }
            """.trimIndent(),
          )
        }
      }

      val client =
        GeminiInteractionsClient(
          okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
          ioDispatcher = StandardTestDispatcher(testScheduler),
          clockMs = { fakeClock },
          elapsedMs = { fakeElapsed },
        )
      val service = GeminiAudioAgentService(interactionsClient = client)

      val result =
        service.sendCommand(
          apiKey = "test-runtime-key-1234",
          userPrompt = "Más pegada en graves",
          context = sampleContext(),
        )

      assertTrue(result.isSuccess)
      assertEquals(listOf(GeminiModels.HYDROGEN, GeminiModels.FLASH_LITE), requestedModels)

      val agentResponse = result.getOrThrow()
      assertEquals(GeminiModels.FLASH_LITE, agentResponse.modelUsed)
      assertTrue(agentResponse.usedFallback)
      assertEquals(1, agentResponse.toolCalls.size)
      val eq = agentResponse.toolCalls[0] as GeminiToolCall.SetEqualizer10Bands
      assertEquals("Respaldo Rápido", eq.presetName)

      val diag = service.diagnostics.value
      assertEquals(GeminiModels.FLASH_LITE, diag.activeModel)
      assertEquals(240L, diag.lastLatencyMs)
      assertEquals(200, diag.lastHttpCode)
      assertNull(diag.lastErrorMessage)
      assertEquals(1_700_000_010_000L, diag.lastUpdatedAtMs)
      assertTrue(diag.usedFallback)
    }

  @Test
  fun `router automatically falls back to gemini-3_5-flash-lite on primary timeout`() = runTest {
    val requestedModels = mutableListOf<String>()
    var fakeElapsed = 20_000L

    val interceptor = Interceptor { chain ->
      val req = chain.request()
      val model = json.parseToJsonElement(req.readBodyText()).jsonObject["model"]!!.jsonPrimitive.content
      requestedModels.add(model)
      if (model == GeminiModels.HYDROGEN) {
        fakeElapsed += 12_000L
        throw SocketTimeoutException("Simulated short primary timeout")
      }
      fakeElapsed += 310L
      jsonResponse(
        req,
        200,
        """
        {
          "id": "v1_fallback_timeout",
          "status": "completed",
          "model": "gemini-3.5-flash-lite",
          "steps": [
            {
              "type": "model_output",
              "content": [{ "type": "text", "text": "Respuesta inmediata desde respaldo." }]
            }
          ]
        }
        """.trimIndent(),
      )
    }

    val client =
      GeminiInteractionsClient(
        okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
        ioDispatcher = StandardTestDispatcher(testScheduler),
        clockMs = { 1_700_000_020_000L },
        elapsedMs = { fakeElapsed },
      )

    val result =
      client.createInteraction(
        apiKey = "test-runtime-key-1234",
        request = GeminiInteractionRequest(input = "Hola Viernes"),
      )

    assertTrue(result.isSuccess)
    assertEquals(listOf(GeminiModels.HYDROGEN, GeminiModels.FLASH_LITE), requestedModels)
    assertEquals(GeminiModels.FLASH_LITE, client.diagnostics.value.activeModel)
    assertEquals(310L, client.diagnostics.value.lastLatencyMs)
    assertEquals(200, client.diagnostics.value.lastHttpCode)
    assertNull(client.diagnostics.value.lastErrorMessage)
    assertTrue(client.diagnostics.value.usedFallback)
  }

  @Test
  fun `router fails fast without fallback on HTTP 401 and records http error in diagnostics`() =
    runTest {
      var attempts = 0
      var fakeElapsed = 1_000L

      val interceptor = Interceptor { chain ->
        attempts++
        fakeElapsed += 95L
        jsonResponse(
          chain.request(),
          401,
          """{"error":{"code":401,"status":"UNAUTHENTICATED","message":"Invalid API key"}}""",
        )
      }

      val client =
        GeminiInteractionsClient(
          okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
          ioDispatcher = StandardTestDispatcher(testScheduler),
          clockMs = { 1_700_000_030_000L },
          elapsedMs = { fakeElapsed },
        )

      val result =
        client.createInteraction(
          apiKey = "bad-key",
          request = GeminiInteractionRequest(input = "Prueba clave"),
        )

      assertTrue(result.isFailure)
      assertEquals(1, attempts)
      val err = result.exceptionOrNull() as GeminiAgentException
      assertEquals(401, err.httpCode)
      assertTrue(err.suggestsSettings)

      val diag = client.diagnostics.value
      assertNull(diag.activeModel)
      assertEquals(95L, diag.lastLatencyMs)
      assertEquals(401, diag.lastHttpCode)
      assertNotNull(diag.lastErrorMessage)
      assertTrue(diag.lastErrorMessage!!.contains("401"))
      assertEquals(1_700_000_030_000L, diag.lastUpdatedAtMs)
      assertFalse(diag.usedFallback)
    }

  @Test
  fun `long task policy routes explicitly to gemini-4-neon or gemini-4-hydrogen without silent downgrade`() =
    runTest {
      val requestedPayloads = mutableListOf<String>()
      var failNeonWith503 = false

      val interceptor = Interceptor { chain ->
        val req = chain.request()
        val body = req.readBodyText()
        requestedPayloads.add(body)
        if (failNeonWith503) {
          jsonResponse(req, 503, """{"error":{"message":"Busy"}}""")
        } else {
          val model = json.parseToJsonElement(body).jsonObject["model"]!!.jsonPrimitive.content
          jsonResponse(
            req,
            200,
            """
            {
              "id": "v1_long_1",
              "status": "completed",
              "model": "$model",
              "steps": [
                {
                  "type": "model_output",
                  "content": [{ "type": "text", "text": "Análisis acústico profundo listo." }]
                }
              ]
            }
            """.trimIndent(),
          )
        }
      }

      val client =
        GeminiInteractionsClient(
          okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
          ioDispatcher = StandardTestDispatcher(testScheduler),
          clockMs = { 1_700_000_040_000L },
          elapsedMs = { 100L },
        )

      val neonResult =
        client.createInteraction(
          apiKey = "test-runtime-key-1234",
          request = GeminiInteractionRequest(input = "Diseña una sesión audiófila de 2 horas"),
          policy =
            GeminiExecutionPolicy.LongTask(
              model = GeminiLongTaskModel.NEON,
              thinkingLevel = GeminiInteractionsClient.THINKING_LEVEL_HIGH,
              background = true,
            ),
        )
      assertTrue(neonResult.isSuccess)
      assertEquals(GeminiModels.NEON, neonResult.getOrThrow().modelUsed)
      assertTrue(requestedPayloads.last().contains("\"model\":\"gemini-4-neon\""))
      assertTrue(requestedPayloads.last().contains("\"background\":true"))
      assertTrue(requestedPayloads.last().contains("\"store\":true"))

      // LongTask must NOT downgrade to gemini-3.5-flash-lite even on 503
      failNeonWith503 = true
      val beforeAttempts = requestedPayloads.size
      val failedLongTask =
        client.createInteraction(
          apiKey = "test-runtime-key-1234",
          request = GeminiInteractionRequest(input = "Tarea larga con Hydrogen"),
          policy = GeminiExecutionPolicy.LongTask(model = GeminiLongTaskModel.HYDROGEN),
        )
      assertTrue(failedLongTask.isFailure)
      assertEquals(beforeAttempts + 1, requestedPayloads.size)
      assertTrue(requestedPayloads.last().contains("\"model\":\"gemini-4-hydrogen\""))
      assertEquals(503, client.diagnostics.value.lastHttpCode)
      assertFalse(client.diagnostics.value.usedFallback)
    }

  @Test
  fun `cloud run proxy backend works without client api key and forwards custom auth headers`() =
    runTest {
      var capturedUrl = ""
      var capturedApiKeyHeader: String? = "unexpected"
      var capturedAuthHeader: String? = null

      val interceptor = Interceptor { chain ->
        val req = chain.request()
        capturedUrl = req.url.toString()
        capturedApiKeyHeader = req.header("x-goog-api-key")
        capturedAuthHeader = req.header("Authorization")
        jsonResponse(
          req,
          200,
          """
          {
            "id": "v1_proxy_1",
            "status": "completed",
            "model": "gemini-4-hydrogen",
            "steps": [
              {
                "type": "model_output",
                "content": [{ "type": "text", "text": "Proxy Cloud Run OK." }]
              }
            ]
          }
          """.trimIndent(),
        )
      }

      val client =
        GeminiInteractionsClient(
          baseUrl = "https://myflow-gemini-proxy-uc.a.run.app/",
          okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
          additionalHeadersProvider = { mapOf("Authorization" to "Bearer cloud-run-id-token") },
          ioDispatcher = StandardTestDispatcher(testScheduler),
          clockMs = { 1_700_000_050_000L },
          elapsedMs = { 500L },
        )

      assertTrue(client.isProxyBackend)
      val result =
        client.createInteraction(
          apiKey = null,
          request = GeminiInteractionRequest(input = "Hola vía Cloud Run"),
        )

      assertTrue(result.isSuccess)
      assertEquals("https://myflow-gemini-proxy-uc.a.run.app/v1/interactions", capturedUrl)
      assertNull("x-goog-api-key must be omitted when proxy injects key server-side", capturedApiKeyHeader)
      assertEquals("Bearer cloud-run-id-token", capturedAuthHeader)
    }

  @Test
  fun `key resolver blocks buildconfig in release mode and supports cloud run proxy status`() {
    val (releaseKey, releaseStatus) =
      SettingsDataStore.resolveGeminiApiKey(
        userKey = null,
        buildConfigKey = "AIzaDebugOnlyKey9876",
        allowBuildConfigFallback = false,
        proxyBaseUrl = "",
      )
    assertNull(releaseKey)
    assertEquals(GeminiKeySource.NONE, releaseStatus.source)
    assertFalse(releaseStatus.isConfigured)

    val (proxyKey, proxyStatus) =
      SettingsDataStore.resolveGeminiApiKey(
        userKey = null,
        buildConfigKey = "AIzaDebugOnlyKey9876",
        allowBuildConfigFallback = false,
        proxyBaseUrl = "https://myflow-proxy.run.app",
      )
    assertNull(proxyKey)
    assertEquals(GeminiKeySource.PROXY_BACKEND, proxyStatus.source)
    assertTrue(proxyStatus.isConfigured)
    assertEquals("myflow-proxy.run.app", proxyStatus.maskedPreview)
  }
}

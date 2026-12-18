package com.example

import com.example.data.ai.GeminiAudioAgentContext
import com.example.data.ai.GeminiAudioAgentService
import com.example.data.ai.GeminiInteractionsClient
import com.example.data.ai.ViernesHybridExecutionResult
import com.example.data.ai.ViernesHybridRouter
import com.example.data.ai.ViernesLocalPreset
import com.example.data.ai.ViernesRouteDecision
import com.example.model.Track
import com.example.model.TrackSource
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViernesHybridRouterTest {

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

  private fun sampleLocalTracks(): List<Track> =
    listOf(
      Track(
        id = "loc_regional_1",
        uri = "content://media/1",
        title = "Corrido de la Sierra",
        artist = "Banda Norte",
        album = "Beliconas Vol. 1",
        genre = "Regional Mexicano",
        durationMs = 190_000L,
        bpm = 132,
        energy = 0.85f,
        source = TrackSource.LOCAL,
      ),
      Track(
        id = "loc_salsa_1",
        uri = "content://media/2",
        title = "Clave Brava",
        artist = "Orquesta Caribe",
        album = "Salsa en Vivo",
        genre = "Salsa",
        durationMs = 215_000L,
        bpm = 112,
        energy = 0.82f,
        source = TrackSource.LOCAL,
      ),
      Track(
        id = "loc_cumbia_1",
        uri = "content://media/3",
        title = "Cumbia del Barrio",
        artist = "Sonido Estelar",
        album = "Cumbia Sonidera",
        genre = "Cumbia Sonidera",
        durationMs = 205_000L,
        bpm = 104,
        energy = 0.78f,
        source = TrackSource.LOCAL,
      ),
      Track(
        id = "loc_balada_1",
        uri = "content://media/4",
        title = "Luz de Otoño",
        artist = "Sofía Mar",
        album = "Baladas Pop",
        genre = "Balada Pop",
        durationMs = 230_000L,
        bpm = 82,
        energy = 0.42f,
        source = TrackSource.LOCAL,
      ),
    )

  private fun createSpyRouter(
    geminiCallCount: AtomicInteger,
    testDispatcher: kotlinx.coroutines.CoroutineDispatcher,
    replyText: String = "Listo, calibré tu sonido y preparé la recomendación.",
  ): ViernesHybridRouter {
    val interceptor = Interceptor { chain ->
      geminiCallCount.incrementAndGet()
      val req = chain.request()
      val body =
        """
        {
          "id": "v1_inter_hybrid_test",
          "status": "completed",
          "model": "gemini-4-hydrogen",
          "steps": [
            {
              "type": "model_output",
              "content": [{ "type": "text", "text": "$replyText" }]
            }
          ]
        }
        """.trimIndent()
      Response.Builder()
        .request(req)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()
    }
    val client =
      GeminiInteractionsClient(
        okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
        ioDispatcher = testDispatcher,
      )
    val agentService = GeminiAudioAgentService(interactionsClient = client)
    return ViernesHybridRouter(geminiAgentService = agentService)
  }

  @Test
  fun `all six preloaded local presets resolve on local instant lane with zero gemini calls and no api key`() =
    runTest {
      val geminiCalls = AtomicInteger(0)
      val router = createSpyRouter(geminiCalls, StandardTestDispatcher(testScheduler))
      val tracks = sampleLocalTracks()

      val cases =
        listOf(
          "Pon beliconas" to ViernesLocalPreset.BELICONAS_REGIONAL,
          "Regional Mexicano" to ViernesLocalPreset.BELICONAS_REGIONAL,
          "Reproduce salsa" to ViernesLocalPreset.SALSA,
          "Pon cumbia" to ViernesLocalPreset.CUMBIA,
          "Quiero escuchar cumbia sonidera" to ViernesLocalPreset.SONIDERA,
          "Sonidera" to ViernesLocalPreset.SONIDERA,
          "Baladas Pop" to ViernesLocalPreset.BALADAS_POP,
          "Activa el Modo DJ" to ViernesLocalPreset.MODO_DJ,
        )

      for ((prompt, expectedPreset) in cases) {
        val result =
          router.routeCommand(
            apiKey = null, // Sin API key: el carril local no la necesita
            userPrompt = prompt,
            context = sampleContext(),
            localTracks = tracks,
            offlineModeEnabled = false,
          )
        assertTrue("Expected success for '$prompt'", result.isSuccess)
        val action = result.getOrThrow()
        assertTrue(
          "Expected LocalInstantAction for '$prompt', got $action",
          action is ViernesHybridExecutionResult.LocalInstantAction,
        )
        val localAction = action as ViernesHybridExecutionResult.LocalInstantAction
        assertEquals("Wrong preset for '$prompt'", expectedPreset, localAction.preset)
        assertTrue("Expected non-empty audiusQuery for '$prompt'", localAction.audiusQuery.isNotBlank())
        assertTrue(
          "Expected local tracks matched for '$prompt'",
          localAction.localMatchedTracks.isNotEmpty(),
        )
      }

      // Confirmación estricta: 0 llamadas a Gemini en todos los presets locales
      assertEquals(0, geminiCalls.get())
    }

  @Test
  fun `complex natural language acoustic calibration and recent hits delegate to gemini agent service`() =
    runTest {
      val geminiCalls = AtomicInteger(0)
      val router =
        createSpyRouter(
          geminiCalls,
          StandardTestDispatcher(testScheduler),
          replyText = "Recomendación y ajuste preparados.",
        )

      val delegatedPrompts =
        listOf(
          "Recomiéndame éxitos recientes de regional mexicano y mezcla con algo tranquilo para manejar de noche",
          "Calibra las 10 bandas del ecualizador para salsa con más subgraves y THX 360",
          "Quiero música ambiental relajante parecida a bandas sonoras para estudiar",
        )

      for (prompt in delegatedPrompts) {
        val decision = router.classify(prompt)
        assertTrue(
          "Expected DelegateToGemini for '$prompt', got $decision",
          decision is ViernesRouteDecision.DelegateToGemini,
        )
      }

      val routed =
        router.routeCommand(
          apiKey = "test-key-for-delegation",
          userPrompt = delegatedPrompts.first(),
          context = sampleContext(),
          localTracks = sampleLocalTracks(),
          offlineModeEnabled = false,
        )
      assertTrue("Expected delegated Gemini call to succeed", routed.isSuccess)
      val payload = routed.getOrThrow()
      assertTrue(payload is ViernesHybridExecutionResult.GeminiAgentAction)
      assertEquals(
        "Recomendación y ajuste preparados.",
        (payload as ViernesHybridExecutionResult.GeminiAgentAction).response.textReply,
      )
      assertEquals(1, geminiCalls.get())
    }
}

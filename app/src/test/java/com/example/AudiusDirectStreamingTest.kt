package com.example

import com.example.data.streaming.AudiusApiException
import com.example.data.streaming.AudiusApiService
import com.example.data.streaming.AudiusRepository
import com.example.data.streaming.AudiusResponseParser
import com.example.data.streaming.AudiusTrackDto
import com.example.data.streaming.AudiusTracksResponse
import com.example.data.streaming.AudiusUserDto
import com.example.ui.DirectAudiusStreamingStore
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudiusDirectStreamingTest {

  private fun jsonResponse(request: Request, code: Int, body: String, contentType: String = "application/json"): Response =
    Response.Builder()
      .request(request)
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message(if (code == 200) "OK" else "Error")
      .body(body.toResponseBody(contentType.toMediaType()))
      .build()

  @Test
  fun `audius response parser skips malformed items and gated tracks without losing valid results`() {
    val rawJson =
      """
      {
        "data": [
          {
            "id": "good1",
            "title": "Valid Track",
            "duration": 214.6,
            "genre": "House",
            "is_streamable": true,
            "access": { "stream": true },
            "artwork": {
              "150x150": "https://cdn.example/150.jpg",
              "480x480": "https://cdn.example/480.jpg"
            },
            "user": { "name": "DJ Valid", "handle": "djvalid" }
          },
          {
            "id": "malformed_artwork",
            "title": "Track With String Artwork",
            "duration": "180",
            "genre": "Lo-Fi",
            "is_streamable": true,
            "artwork": "",
            "user": { "handle": "lofi_handle" }
          },
          {
            "id": "gated_track",
            "title": "USDC Gated Track",
            "duration": 200,
            "is_streamable": true,
            "access": { "stream": false },
            "user": { "name": "Locked Artist" }
          },
          {
            "id": "unlisted_track",
            "title": "Hidden Track",
            "duration": 150,
            "is_streamable": true,
            "is_unlisted": true,
            "user": { "name": "Hidden" }
          },
          "not_even_an_object",
          {
            "id": "bad/../../id",
            "title": "Invalid ID",
            "duration": 120
          }
        ]
      }
      """.trimIndent()

    val dtos = AudiusResponseParser.parseTracksResponse(rawJson)
    assertEquals(5, dtos.size)

    val mapped =
      dtos.mapNotNull {
        com.example.data.streaming.AudiusTrackMapper.toDomainTrack(it)
      }
    assertEquals(2, mapped.size)

    assertEquals("audius_good1", mapped[0].id)
    assertEquals(215_000L, mapped[0].durationMs)
    assertEquals("DJ Valid", mapped[0].artist)
    assertEquals("https://cdn.example/480.jpg", mapped[0].artworkUri)

    assertEquals("audius_malformed_artwork", mapped[1].id)
    assertEquals(180_000L, mapped[1].durationMs)
    assertEquals("lofi_handle", mapped[1].artist)
    assertNull(mapped[1].artworkUri)
  }

  @Test
  fun `audius response parser rejects html challenge page with retryable exception`() {
    val htmlChallenge = "<!DOCTYPE html><html><title>Just a moment...</title></html>"
    var caught: AudiusApiException? = null
    try {
      AudiusResponseParser.parseTracksResponse(htmlChallenge)
    } catch (e: AudiusApiException) {
      caught = e
    }
    assertNotNull(caught)
    assertTrue(caught!!.isRetryable)
  }

  @Test
  fun `audius repository fails over from blocked primary host to healthy discovery mirror and caches preferred host`() =
    runTest {
      val seenHosts = mutableListOf<String>()
      val seenUrls = mutableListOf<String>()
      val seenAccept = mutableListOf<String?>()
      val seenUserAgent = mutableListOf<String?>()

      val interceptor = Interceptor { chain ->
        val req = chain.request()
        seenHosts.add(req.url.host)
        seenUrls.add(req.url.toString())
        seenAccept.add(req.header("Accept"))
        seenUserAgent.add(req.header("User-Agent"))

        when (req.url.host) {
          "primary.audius.test" ->
            jsonResponse(
              req,
              403,
              "<html>Cloudflare challenge</html>",
              contentType = "text/html",
            )
          "mirror.audius.test" ->
            jsonResponse(
              req,
              200,
              """
              {
                "data": [
                  {
                    "id": "trackOk1",
                    "title": "Noche Electrónica",
                    "duration": 240,
                    "genre": "Electronic",
                    "is_streamable": true,
                    "user": { "name": "Solario" }
                  }
                ]
              }
              """.trimIndent(),
            )
          else -> throw IOException("Unexpected host ${req.url.host}")
        }
      }

      val client = OkHttpClient.Builder().addInterceptor(interceptor).build()
      val repo =
        AudiusRepository(
          okHttpClient = client,
          candidateHosts = listOf("https://primary.audius.test", "https://mirror.audius.test"),
        )

      val firstResult = repo.searchTracks("música electrónica")
      assertTrue("Expected failover success, got $firstResult", firstResult.isSuccess)
      val tracks = firstResult.getOrThrow()
      assertEquals(1, tracks.size)
      assertEquals("audius_trackOk1", tracks[0].id)
      assertEquals(
        "https://mirror.audius.test/v1/tracks/trackOk1/stream?app_name=MyFlow",
        tracks[0].uri,
      )
      assertEquals(listOf("primary.audius.test", "mirror.audius.test"), seenHosts)
      assertTrue(seenUrls.last().contains("limit=${AudiusApiService.DEFAULT_SEARCH_LIMIT}"))
      assertTrue(seenUrls.last().contains("app_name=MyFlow"))
      assertEquals("application/json", seenAccept.last())
      assertEquals(AudiusRepository.USER_AGENT, seenUserAgent.last())

      // Segunda llamada debe ir directo al nodo saludable recordado sin perder tiempo en el bloqueado
      seenHosts.clear()
      val secondResult = repo.fetchTrending()
      assertTrue(secondResult.isSuccess)
      assertEquals(listOf("mirror.audius.test"), seenHosts)
      assertTrue(seenUrls.last().contains("/v1/tracks/trending"))
      assertTrue(seenUrls.last().contains("limit=${AudiusApiService.DEFAULT_TRENDING_LIMIT}"))
    }

  @Test
  fun `direct streaming store clears stale trending tracks on query change and discards out-of-order responses`() =
    runTest {
      val slowSearchDeferred = CompletableDeferred<AudiusTracksResponse>()
      val fastSearchDeferred = CompletableDeferred<AudiusTracksResponse>()
      val trendingCalls = AtomicInteger(0)

      val fakeService =
        object : AudiusApiService {
          override suspend fun getTrendingTracks(appName: String, limit: Int): AudiusTracksResponse {
            trendingCalls.incrementAndGet()
            return AudiusTracksResponse(
              data =
                listOf(
                  AudiusTrackDto(
                    id = "trend1",
                    title = "Trending Track",
                    duration = 200,
                    isStreamable = true,
                    user = AudiusUserDto(name = "Trend Artist"),
                  )
                )
            )
          }

          override suspend fun searchTracks(
            query: String,
            appName: String,
            limit: Int,
          ): AudiusTracksResponse {
            return when (query) {
              "slow" -> slowSearchDeferred.await()
              "fast" -> fastSearchDeferred.await()
              else -> AudiusTracksResponse(data = emptyList())
            }
          }
        }

      val testDispatcher = StandardTestDispatcher(testScheduler)
      val repo = AudiusRepository(fakeService, ioDispatcher = testDispatcher)
      val store = DirectAudiusStreamingStore(repo, this, searchDebounceMs = 300L)

      // 1. Abrir pestaña Streaming carga tendencias sin requerir Viernes AI ni clave Gemini
      store.onStreamingTabVisibilityChanged(true)
      advanceUntilIdle()
      assertEquals(
        "state=${store.streamingState.value}, calls=${trendingCalls.get()}",
        1,
        trendingCalls.get(),
      )
      assertEquals(
        "state=${store.streamingState.value}",
        1,
        store.streamingState.value.tracks.size,
      )
      assertEquals("audius_trend1", store.streamingState.value.tracks.first().id)
      assertEquals("", store.streamingState.value.activeQuery)
      assertFalse(store.streamingState.value.isLoading)

      // 2. Cambiar a búsqueda "slow" limpia inmediatamente las tendencias obsoletas y marca isLoading
      store.onSearchQueryChange("slow")
      assertTrue(store.streamingState.value.isLoading)
      assertTrue(
        "Stale trending tracks must be cleared when query changes",
        store.streamingState.value.tracks.isEmpty(),
      )
      assertEquals("slow", store.streamingState.value.activeQuery)

      advanceTimeBy(350L)
      runCurrent()

      // 3. Usuario cambia a "fast" y envía inmediatamente (IME Search) antes de que termine "slow"
      store.onSearchQueryChange("fast")
      store.submitSearchNow()
      runCurrent()

      fastSearchDeferred.complete(
        AudiusTracksResponse(
          data =
            listOf(
              AudiusTrackDto(
                id = "fast1",
                title = "Fast Search Hit",
                duration = 190,
                isStreamable = true,
                user = AudiusUserDto(name = "Fast Artist"),
              )
            )
        )
      )
      // Completar "slow" después no debe sobrescribir "fast"
      slowSearchDeferred.complete(
        AudiusTracksResponse(
          data =
            listOf(
              AudiusTrackDto(
                id = "slow1",
                title = "Stale Slow Result",
                duration = 180,
                isStreamable = true,
                user = AudiusUserDto(name = "Old Artist"),
              )
            )
        )
      )
      advanceUntilIdle()

      assertEquals("fast", store.streamingState.value.activeQuery)
      assertEquals(1, store.streamingState.value.tracks.size)
      assertEquals("audius_fast1", store.streamingState.value.tracks.first().id)
      assertFalse(store.streamingState.value.isLoading)

      // 4. Limpiar búsqueda regresa a Tendencias inmediatamente
      store.onSearchQueryChange("")
      advanceUntilIdle()
      assertEquals("", store.streamingState.value.activeQuery)
      assertEquals("audius_trend1", store.streamingState.value.tracks.first().id)
      assertEquals(2, trendingCalls.get())
      store.clear()
    }

  @Test
  fun `direct streaming store cancels in-flight fetch when going offline and reloads when back online`() =
    runTest {
      val hangingFetch = CompletableDeferred<AudiusTracksResponse>()
      val calls = AtomicInteger(0)

      val fakeService =
        object : AudiusApiService {
          override suspend fun getTrendingTracks(appName: String, limit: Int): AudiusTracksResponse {
            return if (calls.incrementAndGet() == 1) {
              hangingFetch.await()
            } else {
              AudiusTracksResponse(
                data =
                  listOf(
                    AudiusTrackDto(
                      id = "online1",
                      title = "Back Online Track",
                      duration = 210,
                      isStreamable = true,
                      user = AudiusUserDto(name = "Audius Artist"),
                    )
                  )
              )
            }
          }

          override suspend fun searchTracks(
            query: String,
            appName: String,
            limit: Int,
          ): AudiusTracksResponse = AudiusTracksResponse(emptyList())
        }

      val testDispatcher = StandardTestDispatcher(testScheduler)
      val store =
        DirectAudiusStreamingStore(
          AudiusRepository(fakeService, ioDispatcher = testDispatcher),
          this,
          searchDebounceMs = 0L,
        )
      store.onStreamingTabVisibilityChanged(true)
      runCurrent()
      assertTrue(store.streamingState.value.isLoading)

      // Activar modo sin conexión cancela la descarga y apaga isLoading
      store.onOfflineModeChanged(true)
      hangingFetch.complete(
        AudiusTracksResponse(
          data = listOf(AudiusTrackDto(id = "stale_offline", title = "Should Ignore", duration = 100))
        )
      )
      advanceUntilIdle()
      assertFalse(store.streamingState.value.isLoading)
      assertTrue(store.streamingState.value.tracks.isEmpty())

      // Volver en línea recarga automáticamente las tendencias
      store.onOfflineModeChanged(false)
      advanceUntilIdle()
      assertFalse(store.streamingState.value.isLoading)
      assertEquals(1, store.streamingState.value.tracks.size)
      assertEquals("audius_online1", store.streamingState.value.tracks.first().id)
      store.clear()
    }

  @Test
  fun `audius repository diagnostics stateflow tracks active host http code error message and timestamp`() =
    runTest {
      var shouldFailAll = false
      var fakeNow = 1_700_000_000_000L

      val interceptor = Interceptor { chain ->
        val req = chain.request()
        if (shouldFailAll) {
          return@Interceptor jsonResponse(req, 503, "Service Unavailable", contentType = "text/plain")
        }
        when (req.url.host) {
          "node1.audius.test" ->
            jsonResponse(req, 429, "Too Many Requests", contentType = "text/plain")
          "node2.audius.test" ->
            jsonResponse(
              req,
              200,
              """
              {
                "data": [
                  {
                    "id": "diag1",
                    "title": "Diagnostic Track",
                    "duration": 180,
                    "genre": "Electronic",
                    "is_streamable": true,
                    "user": { "name": "Test Artist" }
                  }
                ]
              }
              """.trimIndent(),
            )
          else -> jsonResponse(req, 503, "Unavailable", contentType = "text/plain")
        }
      }

      val repo =
        AudiusRepository(
          okHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
          candidateHosts = listOf("https://node1.audius.test", "https://node2.audius.test"),
          ioDispatcher = StandardTestDispatcher(testScheduler),
          clockMs = { fakeNow },
        )

      // Estado inicial limpio
      assertEquals(null, repo.diagnostics.value.activeHost)
      assertEquals(null, repo.diagnostics.value.lastHttpCode)
      assertEquals(null, repo.diagnostics.value.lastErrorMessage)
      assertEquals(0L, repo.diagnostics.value.lastUpdatedAtMs)

      // 1. Failover exitoso (node1 -> 429, node2 -> 200)
      fakeNow = 1_700_000_001_000L
      val okResult = repo.fetchTrending()
      assertTrue(okResult.isSuccess)
      assertEquals("https://node2.audius.test", repo.diagnostics.value.activeHost)
      assertEquals(200, repo.diagnostics.value.lastHttpCode)
      assertNull(repo.diagnostics.value.lastErrorMessage)
      assertEquals(1_700_000_001_000L, repo.diagnostics.value.lastUpdatedAtMs)

      // 2. Fallo total (503 en todos los nodos) actualiza lastHttpCode, lastErrorMessage y timestamp
      shouldFailAll = true
      fakeNow = 1_700_000_002_500L
      val failResult = repo.searchTracks("techno")
      assertTrue(failResult.isFailure)
      assertNull(repo.diagnostics.value.activeHost)
      assertEquals(503, repo.diagnostics.value.lastHttpCode)
      assertNotNull(repo.diagnostics.value.lastErrorMessage)
      assertTrue(repo.diagnostics.value.lastErrorMessage!!.contains("503"))
      assertEquals(1_700_000_002_500L, repo.diagnostics.value.lastUpdatedAtMs)

      // 3. Recuperación limpia lastErrorMessage y actualiza activeHost y lastHttpCode
      shouldFailAll = false
      fakeNow = 1_700_000_005_000L
      val recovered = repo.searchTracks("techno")
      assertTrue(recovered.isSuccess)
      assertEquals("https://node2.audius.test", repo.diagnostics.value.activeHost)
      assertEquals(200, repo.diagnostics.value.lastHttpCode)
      assertNull(repo.diagnostics.value.lastErrorMessage)
      assertEquals(1_700_000_005_000L, repo.diagnostics.value.lastUpdatedAtMs)
    }
}

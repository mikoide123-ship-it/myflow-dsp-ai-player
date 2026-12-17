package com.example.data.streaming

import android.util.Log
import com.example.model.Track
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException

/**
 * Estado observable de diagnóstico del cliente Audius para depuración y micro-paneles en Ajustes.
 */
data class AudiusDiagnostics(
  val activeHost: String? = null,
  val lastHttpCode: Int? = null,
  val lastErrorMessage: String? = null,
  val lastUpdatedAtMs: Long = 0L,
)

/**
 * Repositorio directo para consultar tendencias y búsquedas en la API pública de Audius v1.
 *
 * - Deserialización libre de reflexión vía [AudiusResponseParser] (sin `kotlin-reflect` ni fallos
 *   atómicos de lista cuando una pista individual llega malformada).
 * - Conmutación automática (failover) entre nodos oficiales de Audius ante HTTP 403/429/5xx,
 *   retos HTML intermedios, timeouts o fallos de conexión, recordando el último nodo saludable.
 * - Cabeceras HTTP explícitas (`Accept: application/json`, `User-Agent`) y parámetro `limit` para
 *   reducir latencia y evitar payloads inflados en redes móviles.
 * - Expone [diagnostics] en un [StateFlow] de solo lectura con el último host activo, código HTTP,
 *   mensaje de error y marca de tiempo.
 * - Mantiene compatibilidad con inyección opcional de [AudiusApiService] para pruebas.
 */
class AudiusRepository {

  private data class HostFetchResult(
    val tracks: List<Track>,
    val httpCode: Int,
  )

  private val injectedApiService: AudiusApiService?
  private val okHttpClient: OkHttpClient
  private val candidateHosts: List<String>
  private val ioDispatcher: CoroutineDispatcher
  private val clockMs: () -> Long

  @Volatile private var preferredHost: String? = null

  private val _diagnostics = MutableStateFlow(AudiusDiagnostics())
  val diagnostics: StateFlow<AudiusDiagnostics> = _diagnostics.asStateFlow()

  constructor(
    okHttpClient: OkHttpClient = createDefaultClient(),
    candidateHosts: List<String> = AudiusApiService.DISCOVERY_HOSTS,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    clockMs: () -> Long = { System.currentTimeMillis() },
  ) {
    this.injectedApiService = null
    this.okHttpClient = okHttpClient
    this.ioDispatcher = ioDispatcher
    this.clockMs = clockMs
    this.candidateHosts =
      candidateHosts
        .map { it.trim().trimEnd('/') }
        .filter { it.startsWith("https://", ignoreCase = true) }
        .distinct()
        .ifEmpty { AudiusApiService.DISCOVERY_HOSTS }
  }

  constructor(
    apiService: AudiusApiService,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    clockMs: () -> Long = { System.currentTimeMillis() },
  ) {
    this.injectedApiService = apiService
    this.okHttpClient = createDefaultClient()
    this.candidateHosts = AudiusApiService.DISCOVERY_HOSTS
    this.ioDispatcher = ioDispatcher
    this.clockMs = clockMs
  }

  suspend fun fetchTrending(): Result<List<Track>> =
    withContext(ioDispatcher) {
      val customService = injectedApiService
      if (customService != null) {
        return@withContext executeViaInjectedService {
          customService.getTrendingTracks(
            appName = AudiusApiService.AUDIUS_APP_NAME,
            limit = AudiusApiService.DEFAULT_TRENDING_LIMIT,
          )
        }
      }

      executeWithFailover(
        pathSegments = listOf("v1", "tracks", "trending"),
        queryParams =
          mapOf(
            "app_name" to AudiusApiService.AUDIUS_APP_NAME,
            "limit" to AudiusApiService.DEFAULT_TRENDING_LIMIT.toString(),
          ),
      )
    }

  suspend fun searchTracks(query: String): Result<List<Track>> =
    withContext(ioDispatcher) {
      val cleanQuery = query.trim().take(80)
      if (cleanQuery.isEmpty()) {
        return@withContext fetchTrending()
      }

      val customService = injectedApiService
      if (customService != null) {
        return@withContext executeViaInjectedService {
          customService.searchTracks(
            query = cleanQuery,
            appName = AudiusApiService.AUDIUS_APP_NAME,
            limit = AudiusApiService.DEFAULT_SEARCH_LIMIT,
          )
        }
      }

      executeWithFailover(
        pathSegments = listOf("v1", "tracks", "search"),
        queryParams =
          mapOf(
            "query" to cleanQuery,
            "app_name" to AudiusApiService.AUDIUS_APP_NAME,
            "limit" to AudiusApiService.DEFAULT_SEARCH_LIMIT.toString(),
          ),
      )
    }

  private suspend fun executeViaInjectedService(
    call: suspend () -> AudiusTracksResponse,
  ): Result<List<Track>> {
    return try {
      val response = call()
      val tracks =
        response.data
          .orEmpty()
          .mapNotNull { AudiusTrackMapper.toDomainTrack(it, AudiusApiService.BASE_URL) }
          .distinctBy { it.id }
          .take(MAX_TRACKS)
      recordDiagnosticsSuccess(host = AudiusApiService.DEFAULT_HOST, httpCode = 200)
      Result.success(tracks)
    } catch (ce: CancellationException) {
      throw ce
    } catch (t: Throwable) {
      logWarning("Audius injected service failed: ${t.javaClass.simpleName}: ${t.message}")
      val userMessage = toUserFriendlyError(t)
      recordDiagnosticsFailure(error = t, userMessage = userMessage)
      Result.failure(Exception(userMessage, t))
    }
  }

  private fun executeWithFailover(
    pathSegments: List<String>,
    queryParams: Map<String, String>,
  ): Result<List<Track>> {
    val hostsToTry = buildOrderedHosts()
    var lastError: Throwable? = null

    for (host in hostsToTry) {
      try {
        val fetched = fetchFromHost(host, pathSegments, queryParams)
        preferredHost = host
        recordDiagnosticsSuccess(host = host, httpCode = fetched.httpCode)
        return Result.success(fetched.tracks)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        lastError = t
        if (preferredHost == host) {
          preferredHost = null
        }
        logWarning("Audius host $host failed: ${t.javaClass.simpleName}: ${t.message}")
        if (!shouldTryNextHost(t)) {
          break
        }
      }
    }

    // Último intento: consultar el índice de descubrimiento de Audius por si hay nodos frescos
    val dynamicHosts = fetchDynamicDiscoveryHosts().filter { it !in hostsToTry }
    for (host in dynamicHosts) {
      try {
        val fetched = fetchFromHost(host, pathSegments, queryParams)
        preferredHost = host
        recordDiagnosticsSuccess(host = host, httpCode = fetched.httpCode)
        return Result.success(fetched.tracks)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        lastError = t
        logWarning("Audius dynamic host $host failed: ${t.javaClass.simpleName}: ${t.message}")
      }
    }

    val failure = lastError ?: IOException("No se encontró ningún nodo saludable de Audius.")
    val userMessage = toUserFriendlyError(failure)
    recordDiagnosticsFailure(error = failure, userMessage = userMessage)
    return Result.failure(Exception(userMessage, failure))
  }

  private fun recordDiagnosticsSuccess(host: String, httpCode: Int) {
    _diagnostics.value =
      AudiusDiagnostics(
        activeHost = host,
        lastHttpCode = httpCode,
        lastErrorMessage = null,
        lastUpdatedAtMs = clockMs(),
      )
  }

  private fun recordDiagnosticsFailure(error: Throwable, userMessage: String) {
    _diagnostics.value =
      AudiusDiagnostics(
        activeHost = preferredHost,
        lastHttpCode = extractHttpCode(error),
        lastErrorMessage = userMessage,
        lastUpdatedAtMs = clockMs(),
      )
  }

  private fun extractHttpCode(error: Throwable): Int? =
    when (error) {
      is AudiusApiException -> error.httpCode
      is HttpException -> error.code()
      else -> null
    }

  private fun buildOrderedHosts(): List<String> {
    val cached = preferredHost
    if (cached == null) return candidateHosts
    return buildList {
      add(cached)
      candidateHosts.forEach { if (it != cached) add(it) }
    }
  }

  private fun fetchFromHost(
    host: String,
    pathSegments: List<String>,
    queryParams: Map<String, String>,
  ): HostFetchResult {
    val baseHttpUrl =
      host.toHttpUrlOrNull()
        ?: throw AudiusApiException("Host de Audius inválido: $host", isRetryable = true)

    val urlBuilder = baseHttpUrl.newBuilder()
    pathSegments.forEach { segment -> urlBuilder.addPathSegment(segment) }
    queryParams.forEach { (key, value) -> urlBuilder.addQueryParameter(key, value) }

    val request =
      Request.Builder()
        .url(urlBuilder.build())
        .header("Accept", "application/json")
        .header("User-Agent", USER_AGENT)
        .get()
        .build()

    okHttpClient.newCall(request).execute().use { response ->
      val bodyText = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        val code = response.code
        val retryable = code == 403 || code == 408 || code == 429 || code in 500..599
        throw AudiusApiException(
          message = "Audius respondió HTTP $code en $host.",
          httpCode = code,
          isRetryable = retryable,
        )
      }

      val dtos = AudiusResponseParser.parseTracksResponse(bodyText)
      val apiV1BaseUrl = AudiusTrackMapper.normalizeApiV1BaseUrl(host)
      val tracks =
        dtos
          .mapNotNull { AudiusTrackMapper.toDomainTrack(it, apiV1BaseUrl) }
          .distinctBy { it.id }
          .take(MAX_TRACKS)
      return HostFetchResult(tracks = tracks, httpCode = response.code)
    }
  }

  private fun fetchDynamicDiscoveryHosts(): List<String> {
    return runCatching {
        val request =
          Request.Builder()
            .url(AudiusApiService.DEFAULT_HOST)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@use emptyList()
          AudiusResponseParser.parseDiscoveryHosts(response.body?.string().orEmpty())
        }
      }
      .getOrDefault(emptyList())
  }

  private fun shouldTryNextHost(error: Throwable): Boolean =
    when (error) {
      is AudiusApiException -> error.isRetryable
      is SocketTimeoutException -> true
      is UnknownHostException -> true
      is SSLException -> true
      is IOException -> true
      else -> false
    }

  private fun toUserFriendlyError(error: Throwable): String =
    when (error) {
      is UnknownHostException ->
        "No se pudo conectar con Audius. Verifica tu conexión a internet."
      is SocketTimeoutException ->
        "La respuesta de Audius tardó demasiado. Intenta nuevamente."
      is SSLException ->
        "No se pudo establecer una conexión segura con Audius. Verifica fecha/hora o red."
      is AudiusApiException -> {
        when (error.httpCode) {
          403 -> "Audius rechazó temporalmente la solicitud (HTTP 403). Intenta de nuevo."
          429 -> "Demasiadas solicitudes a Audius (HTTP 429). Espera unos segundos e intenta de nuevo."
          in 500..599 ->
            "Los servidores de Audius no están disponibles en este momento (HTTP ${error.httpCode})."
          null -> "Audius devolvió una respuesta inesperada. Intenta nuevamente."
          else -> "El servicio de Audius devolvió un error (HTTP ${error.httpCode})."
        }
      }
      is HttpException ->
        "El servicio de Audius no está disponible en este momento (HTTP ${error.code()})."
      is IOException ->
        "Error de red al cargar el catálogo de Audius. Intenta nuevamente."
      else ->
        "No se pudo cargar el catálogo de Audius en este momento."
    }

  private fun logWarning(message: String) {
    runCatching { Log.w(TAG, message) }
  }

  companion object {
    private const val TAG = "AudiusRepository"
    private const val MAX_TRACKS = 40
    const val USER_AGENT = "MyFlow/1.0 (Android; AudiusClient)"

    private fun createDefaultClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
  }
}

package com.example.data.streaming

import com.example.model.Track
import com.example.model.TrackSource
import com.squareup.moshi.Json
import kotlinx.serialization.json.Json as KotlinxJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.roundToInt
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Interfaz Retrofit para los endpoints públicos de Audius REST API v1 (sin autenticación).
 */
interface AudiusApiService {

  @GET("tracks/trending")
  suspend fun getTrendingTracks(
    @Query("app_name") appName: String = AUDIUS_APP_NAME,
    @Query("limit") limit: Int = DEFAULT_TRENDING_LIMIT,
  ): AudiusTracksResponse

  @GET("tracks/search")
  suspend fun searchTracks(
    @Query("query") query: String,
    @Query("app_name") appName: String = AUDIUS_APP_NAME,
    @Query("limit") limit: Int = DEFAULT_SEARCH_LIMIT,
  ): AudiusTracksResponse

  companion object {
    const val DEFAULT_HOST = "https://api.audius.co"
    const val BASE_URL = "$DEFAULT_HOST/v1/"
    const val AUDIUS_APP_NAME = "MyFlow"
    const val DEFAULT_TRENDING_LIMIT = 40
    const val DEFAULT_SEARCH_LIMIT = 30

    /**
     * Nodos oficiales de descubrimiento de Audius ordenados por prioridad para conmutación
     * automática ante bloqueos temporales, timeouts o respuestas HTTP 403/429/5xx.
     */
    val DISCOVERY_HOSTS: List<String> =
      listOf(
        DEFAULT_HOST,
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co",
      )
  }
}

data class AudiusTracksResponse(
  val data: List<AudiusTrackDto>? = null,
)

data class AudiusAccessDto(
  val stream: Boolean? = true,
)

data class AudiusTrackDto(
  val id: String? = null,
  val title: String? = null,
  val duration: Int? = null,
  val genre: String? = null,
  @Json(name = "is_streamable") val isStreamable: Boolean? = true,
  val artwork: AudiusArtworkDto? = null,
  val user: AudiusUserDto? = null,
  val access: AudiusAccessDto? = null,
  @Json(name = "is_unlisted") val isUnlisted: Boolean? = false,
)

data class AudiusArtworkDto(
  @Json(name = "150x150") val small: String? = null,
  @Json(name = "480x480") val medium: String? = null,
  @Json(name = "1000x1000") val large: String? = null,
)

data class AudiusUserDto(
  val name: String? = null,
  val handle: String? = null,
)

/**
 * Excepción tipada del cliente Audius para distinguir fallos recuperables entre nodos
 * (HTTP 403/429/5xx, retos HTML de Cloudflare o respuestas malformadas) de errores fatales.
 */
class AudiusApiException(
  override val message: String,
  val httpCode: Int? = null,
  val isRetryable: Boolean = false,
  cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Parser tolerante a fallos sin reflexión (`kotlinx.serialization.json`) para respuestas
 * de Audius REST API v1. Evita depender de `kotlin-reflect` y garantiza que una pista
 * malformada jamás bloquee el resto de resultados.
 */
object AudiusResponseParser {

  private val json = KotlinxJson {
    ignoreUnknownKeys = true
    isLenient = true
  }

  fun parseTracksResponse(rawBody: String): List<AudiusTrackDto> {
    val trimmed = rawBody.trim()
    if (trimmed.isEmpty()) {
      throw AudiusApiException(
        message = "Audius devolvió una respuesta vacía.",
        isRetryable = true,
      )
    }
    if (!trimmed.startsWith("{")) {
      throw AudiusApiException(
        message = "El nodo de Audius devolvió una respuesta no JSON (posible reto temporal de red).",
        isRetryable = true,
      )
    }

    val rootElement =
      try {
        json.parseToJsonElement(trimmed)
      } catch (e: Exception) {
        throw AudiusApiException(
          message = "No se pudo interpretar la respuesta JSON de Audius.",
          isRetryable = true,
          cause = e,
        )
      }

    val rootObj =
      rootElement as? JsonObject
        ?: throw AudiusApiException(
          message = "La respuesta de Audius no contiene un objeto raíz válido.",
          isRetryable = true,
        )

    val dataElement = rootObj["data"] ?: return emptyList()
    val dataArray =
      dataElement as? JsonArray
        ?: throw AudiusApiException(
          message = "El campo 'data' de Audius no es una lista válida.",
          isRetryable = true,
        )

    return dataArray.mapNotNull { item -> parseTrackItem(item) }
  }

  fun parseDiscoveryHosts(rawBody: String): List<String> {
    val trimmed = rawBody.trim()
    if (!trimmed.startsWith("{")) return emptyList()
    val rootObj = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
      ?: return emptyList()
    val dataArray = rootObj["data"] as? JsonArray ?: return emptyList()
    return dataArray
      .mapNotNull { element ->
        val raw = (element as? JsonPrimitive)?.contentOrNull?.trim()?.trimEnd('/')
        if (raw != null && raw.startsWith("https://", ignoreCase = true)) raw else null
      }
      .distinct()
  }

  private fun parseTrackItem(element: JsonElement): AudiusTrackDto? {
    val obj = element as? JsonObject ?: return null

    val id = obj["id"].asNonBlankString() ?: return null
    val title = obj["title"].asNonBlankString() ?: return null
    val duration = obj["duration"].asDurationSeconds()
    val genre = obj["genre"].asNonBlankString()
    val isStreamable = obj["is_streamable"].asBooleanOrNull() ?: true
    val isUnlisted = obj["is_unlisted"].asBooleanOrNull() ?: false

    val accessObj = obj["access"] as? JsonObject
    val access =
      accessObj?.let { acc ->
        AudiusAccessDto(stream = acc["stream"].asBooleanOrNull() ?: true)
      }

    val artworkObj = obj["artwork"] as? JsonObject
    val artwork =
      artworkObj?.let { art ->
        AudiusArtworkDto(
          small = art["150x150"].asNonBlankString(),
          medium = art["480x480"].asNonBlankString(),
          large = art["1000x1000"].asNonBlankString(),
        )
      }

    val userObj = obj["user"] as? JsonObject
    val user =
      userObj?.let { u ->
        AudiusUserDto(
          name = u["name"].asNonBlankString(),
          handle = u["handle"].asNonBlankString(),
        )
      }

    return AudiusTrackDto(
      id = id,
      title = title,
      duration = duration,
      genre = genre,
      isStreamable = isStreamable,
      artwork = artwork,
      user = user,
      access = access,
      isUnlisted = isUnlisted,
    )
  }

  private fun JsonElement?.asNonBlankString(): String? {
    val prim = this as? JsonPrimitive ?: return null
    if (!prim.isString && prim.contentOrNull == "null") return null
    return prim.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
  }

  private fun JsonElement?.asBooleanOrNull(): Boolean? {
    val prim = this as? JsonPrimitive ?: return null
    return prim.booleanOrNull
  }

  private fun JsonElement?.asDurationSeconds(): Int? {
    val prim = this as? JsonPrimitive ?: return null
    prim.intOrNull?.let { return it }
    prim.doubleOrNull?.takeIf { it.isFinite() }?.let { return it.roundToInt() }
    return prim.contentOrNull?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToInt()
  }
}

/**
 * Valida y convierte DTOs de la API pública de Audius al modelo interno [Track],
 * garantizando URLs HTTPS seguras e identificadores saneados para streaming en ExoPlayer.
 */
object AudiusTrackMapper {

  private val validTrackIdRegex = Regex("^[A-Za-z0-9_-]{1,64}$")

  fun isValidTrackId(rawId: String?): Boolean {
    if (rawId.isNullOrBlank()) return false
    return validTrackIdRegex.matches(rawId.trim())
  }

  fun normalizeApiV1BaseUrl(rawBaseUrl: String?): String {
    val clean = rawBaseUrl?.trim()?.trimEnd('/')
    if (clean.isNullOrEmpty() || !clean.startsWith("https://", ignoreCase = true)) {
      return AudiusApiService.BASE_URL
    }
    return if (clean.endsWith("/v1", ignoreCase = true)) {
      "$clean/"
    } else {
      "$clean/v1/"
    }
  }

  fun buildStreamUrl(
    rawTrackId: String,
    baseUrl: String = AudiusApiService.BASE_URL,
  ): String? {
    val cleanId = rawTrackId.trim()
    if (!isValidTrackId(cleanId)) return null
    val normalizedBase = normalizeApiV1BaseUrl(baseUrl)
    return "${normalizedBase}tracks/$cleanId/stream?app_name=${AudiusApiService.AUDIUS_APP_NAME}"
  }

  fun sanitizeHttpsUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (trimmed.startsWith("https://", ignoreCase = true)) {
      trimmed
    } else {
      null
    }
  }

  fun toDomainTrack(
    dto: AudiusTrackDto,
    baseUrl: String = AudiusApiService.BASE_URL,
  ): Track? {
    if (dto.isStreamable == false) return null
    if (dto.isUnlisted == true) return null
    if (dto.access?.stream == false) return null

    val rawId = dto.id?.trim() ?: return null
    val streamUrl = buildStreamUrl(rawId, baseUrl) ?: return null

    val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val artist =
      dto.user?.name?.trim()?.takeIf { it.isNotEmpty() }
        ?: dto.user?.handle?.trim()?.takeIf { it.isNotEmpty() }
        ?: "Artista de Audius"
    val genre = dto.genre?.trim()?.takeIf { it.isNotEmpty() } ?: "Streaming"
    val durationMs = ((dto.duration ?: 0).coerceAtLeast(0)) * 1000L

    val artworkUrl =
      sanitizeHttpsUrl(dto.artwork?.medium)
        ?: sanitizeHttpsUrl(dto.artwork?.small)
        ?: sanitizeHttpsUrl(dto.artwork?.large)

    return Track(
      id = "audius_$rawId",
      uri = streamUrl,
      title = title,
      artist = artist,
      album = "Audius · $genre",
      genre = genre,
      durationMs = durationMs,
      artworkUri = artworkUrl,
      artworkResId = null,
      formatLabel = "MP3",
      sampleRateHz = 44100,
      bitDepth = 16,
      bitrateKbps = 320,
      bpm = 118,
      energy = 0.75f,
      source = TrackSource.STREAM,
    )
  }
}

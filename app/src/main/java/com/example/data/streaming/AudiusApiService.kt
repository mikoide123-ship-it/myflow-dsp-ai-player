package com.example.data.streaming

import com.example.model.Track
import com.example.model.TrackSource
import com.squareup.moshi.Json
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Interfaz Retrofit para los endpoints públicos de Audius REST API v1 (sin autenticación).
 */
interface AudiusApiService {

  @GET("tracks/trending")
  suspend fun getTrendingTracks(
    @Query("app_name") appName: String = AUDIUS_APP_NAME,
  ): AudiusTracksResponse

  @GET("tracks/search")
  suspend fun searchTracks(
    @Query("query") query: String,
    @Query("app_name") appName: String = AUDIUS_APP_NAME,
  ): AudiusTracksResponse

  companion object {
    const val BASE_URL = "https://api.audius.co/v1/"
    const val AUDIUS_APP_NAME = "MyFlow"
  }
}

data class AudiusTracksResponse(
  val data: List<AudiusTrackDto>? = null,
)

data class AudiusTrackDto(
  val id: String? = null,
  val title: String? = null,
  val duration: Int? = null,
  val genre: String? = null,
  @Json(name = "is_streamable") val isStreamable: Boolean? = true,
  val artwork: AudiusArtworkDto? = null,
  val user: AudiusUserDto? = null,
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
 * Valida y convierte DTOs de la API pública de Audius al modelo interno [Track],
 * garantizando URLs HTTPS seguras e identificadores saneados para streaming en ExoPlayer.
 */
object AudiusTrackMapper {

  private val validTrackIdRegex = Regex("^[A-Za-z0-9_-]{1,64}$")

  fun isValidTrackId(rawId: String?): Boolean {
    if (rawId.isNullOrBlank()) return false
    return validTrackIdRegex.matches(rawId.trim())
  }

  fun buildStreamUrl(rawTrackId: String): String? {
    val cleanId = rawTrackId.trim()
    if (!isValidTrackId(cleanId)) return null
    return "${AudiusApiService.BASE_URL}tracks/$cleanId/stream?app_name=${AudiusApiService.AUDIUS_APP_NAME}"
  }

  fun sanitizeHttpsUrl(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return if (trimmed.startsWith("https://", ignoreCase = true)) {
      trimmed
    } else {
      null
    }
  }

  fun toDomainTrack(dto: AudiusTrackDto): Track? {
    if (dto.isStreamable == false) return null
    val rawId = dto.id?.trim() ?: return null
    val streamUrl = buildStreamUrl(rawId) ?: return null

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

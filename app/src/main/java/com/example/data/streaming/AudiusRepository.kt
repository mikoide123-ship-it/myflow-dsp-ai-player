package com.example.data.streaming

import com.example.model.Track
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

/**
 * Repositorio para consultar tendencias y búsquedas en la API pública de Audius con manejo
 * limpio de errores de red y timeouts adecuados sin afectar el catálogo local.
 */
class AudiusRepository(
  private val apiService: AudiusApiService = createDefaultService(),
) {

  suspend fun fetchTrending(): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      try {
        val response = apiService.getTrendingTracks(appName = AudiusApiService.AUDIUS_APP_NAME)
        val tracks =
          response.data
            .orEmpty()
            .mapNotNull { AudiusTrackMapper.toDomainTrack(it) }
            .distinctBy { it.id }
            .take(40)
        Result.success(tracks)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Result.failure(Exception(toUserFriendlyError(t), t))
      }
    }

  suspend fun searchTracks(query: String): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim().take(80)
      if (cleanQuery.isEmpty()) {
        return@withContext fetchTrending()
      }
      try {
        val response =
          apiService.searchTracks(
            query = cleanQuery,
            appName = AudiusApiService.AUDIUS_APP_NAME,
          )
        val tracks =
          response.data
            .orEmpty()
            .mapNotNull { AudiusTrackMapper.toDomainTrack(it) }
            .distinctBy { it.id }
            .take(40)
        Result.success(tracks)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Result.failure(Exception(toUserFriendlyError(t), t))
      }
    }

  private fun toUserFriendlyError(error: Throwable): String =
    when (error) {
      is UnknownHostException ->
        "No se pudo conectar con Audius. Verifica tu conexión a internet."
      is SocketTimeoutException ->
        "La respuesta de Audius tardó demasiado. Intenta nuevamente."
      is HttpException ->
        "El servicio de Audius no está disponible en este momento (HTTP ${error.code()})."
      is IOException ->
        "Error de red al cargar el catálogo de Audius. Intenta nuevamente."
      else ->
        "No se pudo cargar el catálogo de Audius en este momento."
    }

  companion object {
    private fun createDefaultService(): AudiusApiService {
      val okHttpClient =
        OkHttpClient.Builder()
          .connectTimeout(12, TimeUnit.SECONDS)
          .readTimeout(15, TimeUnit.SECONDS)
          .writeTimeout(15, TimeUnit.SECONDS)
          .retryOnConnectionFailure(true)
          .build()

      val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

      return Retrofit.Builder()
        .baseUrl(AudiusApiService.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(AudiusApiService::class.java)
    }
  }
}

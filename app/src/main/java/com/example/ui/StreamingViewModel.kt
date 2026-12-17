package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.streaming.AudiusDiagnostics
import com.example.data.streaming.AudiusRepository
import com.example.model.StreamingUiState
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Controlador de estado para el flujo directo de Audius (tendencias y búsqueda manual).
 *
 * Mantiene el ciclo de vida, la consulta y las peticiones completamente separados de Viernes AI,
 * de la clave de Gemini y del filtro de la Biblioteca Local para evitar sobrescrituras,
 * condiciones de carrera o resultados obsoletos.
 */
class DirectAudiusStreamingStore(
  private val audiusRepository: AudiusRepository,
  private val scope: CoroutineScope,
  private val searchDebounceMs: Long = DEFAULT_SEARCH_DEBOUNCE_MS,
) {

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _streamingState = MutableStateFlow(StreamingUiState())
  val streamingState: StateFlow<StreamingUiState> = _streamingState.asStateFlow()

  val diagnostics: StateFlow<AudiusDiagnostics> = audiusRepository.diagnostics

  private val requestSeq = AtomicLong(0L)
  private var activeFetchJob: Job? = null

  @Volatile private var isStreamingVisible: Boolean = false
  @Volatile private var offlineModeEnabled: Boolean = false

  fun onStreamingTabVisibilityChanged(visible: Boolean) {
    isStreamingVisible = visible
    if (!visible || offlineModeEnabled) return

    val currentQuery = _searchQuery.value.trim()
    val currentState = _streamingState.value
    val needsFetch =
      (!currentState.hasLoadedOnce && !currentState.isLoading) ||
        currentState.activeQuery != currentQuery ||
        currentState.errorMessage != null ||
        (currentState.tracks.isEmpty() && !currentState.isLoading)

    if (needsFetch) {
      launchFetch(rawQuery = currentQuery, debounceMs = 0L)
    }
  }

  fun onOfflineModeChanged(offline: Boolean) {
    val previous = offlineModeEnabled
    offlineModeEnabled = offline
    if (offline) {
      cancelPendingFetch()
      _streamingState.update { it.copy(isLoading = false) }
    } else if (previous && isStreamingVisible) {
      launchFetch(rawQuery = _searchQuery.value, debounceMs = 0L)
    } else if (!previous && isStreamingVisible && !_streamingState.value.hasLoadedOnce && !_streamingState.value.isLoading) {
      launchFetch(rawQuery = _searchQuery.value, debounceMs = 0L)
    }
  }

  fun onSearchQueryChange(rawQuery: String) {
    val previousClean = _searchQuery.value.trim()
    _searchQuery.value = rawQuery
    if (offlineModeEnabled) return

    val cleanQuery = rawQuery.trim()
    val state = _streamingState.value
    if (
      cleanQuery == state.activeQuery &&
        state.hasLoadedOnce &&
        state.errorMessage == null &&
        !state.isLoading &&
        state.tracks.isNotEmpty()
    ) {
      return
    }

    val effectiveDebounce =
      if (cleanQuery.isEmpty() && previousClean.isNotEmpty()) 0L else searchDebounceMs
    launchFetch(rawQuery = cleanQuery, debounceMs = effectiveDebounce)
  }

  fun submitSearchNow() {
    if (offlineModeEnabled) return
    launchFetch(rawQuery = _searchQuery.value, debounceMs = 0L)
  }

  fun retry() {
    if (offlineModeEnabled) return
    launchFetch(rawQuery = _searchQuery.value, debounceMs = 0L)
  }

  fun refresh() {
    if (offlineModeEnabled) return
    launchFetch(rawQuery = _searchQuery.value, debounceMs = 0L)
  }

  fun clear() {
    cancelPendingFetch()
  }

  private fun cancelPendingFetch() {
    requestSeq.incrementAndGet()
    activeFetchJob?.cancel()
    activeFetchJob = null
  }

  private fun launchFetch(rawQuery: String, debounceMs: Long) {
    val cleanQuery = rawQuery.trim()
    activeFetchJob?.cancel()
    val token = requestSeq.incrementAndGet()

    _streamingState.update { prev ->
      val queryChanged = prev.activeQuery != cleanQuery
      prev.copy(
        isLoading = true,
        tracks = if (queryChanged) emptyList() else prev.tracks,
        errorMessage = null,
        activeQuery = cleanQuery,
      )
    }

    activeFetchJob =
      scope.launch {
        if (debounceMs > 0L) {
          delay(debounceMs)
        }
        if (offlineModeEnabled || token != requestSeq.get()) return@launch

        val result =
          if (cleanQuery.isEmpty()) {
            audiusRepository.fetchTrending()
          } else {
            audiusRepository.searchTracks(cleanQuery)
          }

        if (offlineModeEnabled || token != requestSeq.get()) return@launch

        result
          .onSuccess { tracks ->
            _streamingState.value =
              StreamingUiState(
                isLoading = false,
                tracks = tracks,
                errorMessage = null,
                hasLoadedOnce = true,
                activeQuery = cleanQuery,
              )
          }
          .onFailure { err ->
            _streamingState.update { prev ->
              prev.copy(
                isLoading = false,
                errorMessage = err.message ?: DEFAULT_ERROR_MESSAGE,
                hasLoadedOnce = true,
                activeQuery = cleanQuery,
              )
            }
          }
      }
  }

  companion object {
    const val DEFAULT_SEARCH_DEBOUNCE_MS = 350L
    private const val DEFAULT_ERROR_MESSAGE = "No se pudo cargar el catálogo de Audius."
  }
}

/**
 * ViewModel dedicado exclusivamente al flujo directo de streaming en Audius,
 * desacoplado de Viernes AI y del catálogo local.
 */
class StreamingViewModel(
  audiusRepository: AudiusRepository = AudiusRepository(),
) : ViewModel() {

  private val store = DirectAudiusStreamingStore(audiusRepository, viewModelScope)

  val searchQuery: StateFlow<String> = store.searchQuery
  val streamingState: StateFlow<StreamingUiState> = store.streamingState
  val diagnostics: StateFlow<AudiusDiagnostics> = store.diagnostics

  fun onStreamingTabVisibilityChanged(visible: Boolean) =
    store.onStreamingTabVisibilityChanged(visible)

  fun onOfflineModeChanged(offline: Boolean) = store.onOfflineModeChanged(offline)

  fun onSearchQueryChange(query: String) = store.onSearchQueryChange(query)

  fun submitSearchNow() = store.submitSearchNow()

  fun retry() = store.retry()

  fun refresh() = store.refresh()

  override fun onCleared() {
    store.clear()
    super.onCleared()
  }
}

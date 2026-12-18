package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.model.DspSettings
import com.example.model.Track
import com.example.model.TrackSource
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ControllerSnapshot(
  val currentTrackId: String? = null,
  val currentQueueIds: List<String> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: Int = Player.REPEAT_MODE_OFF,
  val sleepTimerRemainingSec: Int? = null,
  val isSpatializerSupported: Boolean = false,
  val audioSessionId: Int = 0,
  val errorMessage: String? = null,
)

class PlaybackController(
  private val context: Context,
  private val onTrackStarted: (String) -> Unit,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null
  private var progressJob: Job? = null

  private val _snapshot = MutableStateFlow(ControllerSnapshot())
  val snapshot: StateFlow<ControllerSnapshot> = _snapshot.asStateFlow()

  private var pendingDsp: DspSettings? = null
  private var lastReportedTrackId: String? = null

  fun connect() {
    if (controllerFuture != null) return
    val token =
      SessionToken(context, ComponentName(context, ProMusicPlaybackService::class.java))
    val future =
      MediaController.Builder(context, token)
        .setListener(
          object : MediaController.Listener {
            override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
              applySessionExtras(extras)
            }
          }
        )
        .buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching {
          val controller = future.get()
          mediaController = controller
          attachListener(controller)
          applySessionExtras(controller.sessionExtras)
          syncFromController(controller)
          requestAudioSessionId(controller)
          pendingDsp?.let { applyDspSettings(it) }
        }
      },
      MoreExecutors.directExecutor(),
    )
  }

  private fun applySessionExtras(extras: Bundle) {
    val sleepSec = extras.getInt(ProMusicPlaybackService.EXTRA_SLEEP_REMAINING_SEC, -1)
    val spatialSupported =
      extras.getBoolean(ProMusicPlaybackService.EXTRA_SPATIALIZER_SUPPORTED, false)
    val sessionId =
      AudioSessionIdNormalizer.normalize(
        extras.getInt(ProMusicPlaybackService.EXTRA_AUDIO_SESSION_ID, 0)
      )
    _snapshot.update {
      it.copy(
        sleepTimerRemainingSec = if (sleepSec >= 0) sleepSec else null,
        isSpatializerSupported = spatialSupported,
        audioSessionId = if (sessionId > 0) sessionId else it.audioSessionId,
      )
    }
  }

  private fun requestAudioSessionId(controller: MediaController) {
    val future =
      controller.sendCustomCommand(
        SessionCommand(ProMusicPlaybackService.ACTION_GET_AUDIO_SESSION_ID, Bundle.EMPTY),
        Bundle.EMPTY,
      )
    future.addListener(
      {
        runCatching {
          val result = future.get()
          val sessionId =
            AudioSessionIdNormalizer.normalize(
              result.extras.getInt(ProMusicPlaybackService.EXTRA_AUDIO_SESSION_ID, 0)
            )
          if (sessionId > 0) {
            _snapshot.update { it.copy(audioSessionId = sessionId) }
          }
        }
      },
      MoreExecutors.directExecutor(),
    )
  }

  fun disconnect() {
    progressJob?.cancel()
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    mediaController = null
  }

  private fun attachListener(controller: MediaController) {
    controller.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          syncFromController(controller)
          applySessionExtras(controller.sessionExtras)
          if (isPlaying) startProgressPolling() else progressJob?.cancel()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          syncFromController(controller)
          applySessionExtras(controller.sessionExtras)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          syncFromController(controller)
          val id = mediaItem?.mediaId
          if (id != null && id != lastReportedTrackId) {
            lastReportedTrackId = id
            onTrackStarted(id)
          }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
          syncFromController(controller)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
          syncFromController(controller)
        }

        override fun onPlayerError(error: PlaybackException) {
          _snapshot.update {
            it.copy(
              isPlaying = false,
              isBuffering = false,
              errorMessage =
                "No se pudo reproducir el audio (${error.errorCodeName}). Verifica tu conexión o archivo.",
            )
          }
        }
      }
    )

    // Sincronizar extras de la sesión (Sleep Timer, Spatializer y audioSessionId)
    scope.launch {
      while (isActive && mediaController != null) {
        applySessionExtras(controller.sessionExtras)
        delay(500L)
      }
    }
  }

  private fun startProgressPolling() {
    progressJob?.cancel()
    progressJob =
      scope.launch {
        while (isActive) {
          val controller = mediaController ?: break
          _snapshot.update {
            it.copy(
              positionMs = controller.currentPosition.coerceAtLeast(0L),
              durationMs = controller.duration.takeIf { d -> d > 0 } ?: it.durationMs,
            )
          }
          delay(120L)
        }
      }
  }

  private fun syncFromController(controller: MediaController) {
    val currentId = controller.currentMediaItem?.mediaId
    val queueIds =
      (0 until controller.mediaItemCount).mapNotNull { idx ->
        controller.getMediaItemAt(idx).mediaId.takeIf { it.isNotBlank() }
      }
    _snapshot.update {
      it.copy(
        currentTrackId = currentId,
        currentQueueIds = queueIds,
        currentIndex = controller.currentMediaItemIndex,
        isPlaying = controller.isPlaying,
        isBuffering = controller.playbackState == Player.STATE_BUFFERING,
        positionMs = controller.currentPosition.coerceAtLeast(0L),
        durationMs = controller.duration.takeIf { d -> d > 0 } ?: 0L,
        shuffleEnabled = controller.shuffleModeEnabled,
        repeatMode = controller.repeatMode,
        errorMessage = null,
      )
    }
    if (controller.isPlaying) {
      startProgressPolling()
    }
  }

  fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
    val controller = mediaController ?: return
    if (tracks.isEmpty()) return
    val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)

    val mediaItems =
      tracks.map { track ->
        val metadata =
          MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setGenre(track.genre)
            .apply {
              if (!track.artworkUri.isNullOrBlank()) {
                setArtworkUri(Uri.parse(track.artworkUri))
              }
            }
            .build()

        MediaItem.Builder()
          .setMediaId(track.id)
          .setUri(track.uri)
          .setMediaMetadata(metadata)
          .build()
      }

    controller.setMediaItems(mediaItems, safeIndex, 0L)
    controller.prepare()
    controller.play()
    val chosenId = tracks[safeIndex].id
    lastReportedTrackId = chosenId
    onTrackStarted(chosenId)
    syncFromController(controller)
  }

  fun togglePlayPause() {
    val controller = mediaController ?: return
    if (controller.isPlaying) {
      controller.pause()
    } else {
      if (controller.playbackState == Player.STATE_ENDED) {
        controller.seekTo(0, 0L)
      }
      controller.play()
    }
  }

  fun seekTo(positionMs: Long) {
    val controller = mediaController ?: return
    val currentTrack = _snapshot.value.currentTrackId
    if (currentTrack?.startsWith("stream_") == true && controller.duration <= 0L) return
    controller.seekTo(positionMs.coerceAtLeast(0L))
    _snapshot.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
  }

  fun skipNext() {
    val controller = mediaController ?: return
    if (controller.hasNextMediaItem()) {
      controller.seekToNextMediaItem()
    } else if (controller.mediaItemCount > 0) {
      controller.seekTo(0, 0L)
    }
  }

  fun skipPrevious() {
    val controller = mediaController ?: return
    if (controller.currentPosition > 3500L) {
      controller.seekTo(0L)
    } else if (controller.hasPreviousMediaItem()) {
      controller.seekToPreviousMediaItem()
    }
  }

  fun seekToQueueIndex(index: Int) {
    val controller = mediaController ?: return
    if (index in 0 until controller.mediaItemCount) {
      controller.seekTo(index, 0L)
      controller.play()
      syncFromController(controller)
    }
  }

  fun toggleShuffle() {
    val controller = mediaController ?: return
    controller.shuffleModeEnabled = !controller.shuffleModeEnabled
  }

  fun cycleRepeatMode() {
    val controller = mediaController ?: return
    controller.repeatMode =
      when (controller.repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
      }
  }

  fun clearError() {
    _snapshot.update { it.copy(errorMessage = null) }
  }

  fun applyDspSettings(settings: DspSettings) {
    pendingDsp = settings
    val controller = mediaController ?: return
    val args =
      Bundle().apply {
        putBoolean(ProMusicPlaybackService.EXTRA_DSP_ENABLED, settings.dspEnabled)
        putBoolean(ProMusicPlaybackService.EXTRA_EQ_ENABLED, settings.eqEnabled)
        putString(ProMusicPlaybackService.EXTRA_PRESET_ID, settings.activePresetId)
        putIntArray(ProMusicPlaybackService.EXTRA_BANDS, settings.bandLevelsMb.toIntArray())
        putFloat(ProMusicPlaybackService.EXTRA_PRE_AMP_DB, settings.preAmpDb)
        putBoolean(ProMusicPlaybackService.EXTRA_AUTO_PRE_AMP, settings.autoPreAmpEnabled)
        putBoolean(ProMusicPlaybackService.EXTRA_BASS_BOOST_ENABLED, settings.bassBoostEnabled)
        putInt(ProMusicPlaybackService.EXTRA_BASS_BOOST, settings.bassBoostStrength)
        putBoolean(ProMusicPlaybackService.EXTRA_SPATIAL_ENABLED, settings.spatialSurroundEnabled)
        putInt(ProMusicPlaybackService.EXTRA_SPATIAL_STRENGTH, settings.spatialStrength)
        putString(ProMusicPlaybackService.EXTRA_SPATIAL_MODE, settings.spatialMode.id)
        putInt(ProMusicPlaybackService.EXTRA_CROSSFADE_SEC, settings.crossfadeSeconds)
        putBoolean(ProMusicPlaybackService.EXTRA_GAPLESS, settings.gaplessEnabled)
      }
    controller.sendCustomCommand(
      SessionCommand(ProMusicPlaybackService.ACTION_APPLY_DSP, Bundle.EMPTY),
      args,
    )
  }

  fun setSleepTimerMinutes(minutes: Int) {
    val controller = mediaController ?: return
    val args =
      Bundle().apply { putInt(ProMusicPlaybackService.EXTRA_SLEEP_MINUTES, minutes.coerceAtLeast(0)) }
    controller.sendCustomCommand(
      SessionCommand(ProMusicPlaybackService.ACTION_SET_SLEEP_TIMER, Bundle.EMPTY),
      args,
    )
  }

  fun stopPlaybackIfStreamWhenOffline(tracksById: Map<String, Track>, offlineMode: Boolean) {
    if (!offlineMode) return
    val currentId = _snapshot.value.currentTrackId ?: return
    if (tracksById[currentId]?.source == TrackSource.STREAM) {
      mediaController?.pause()
    }
  }
}

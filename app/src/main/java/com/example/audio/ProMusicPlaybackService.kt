package com.example.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.data.local.SettingsDataStore
import com.example.model.DspSettings
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Servicio de reproducción Media3 (ExoPlayer + MediaSessionService) optimizado para dispositivos
 * físicos Android:
 * - Búfer de salida AudioTrack ampliado (mínimo 250 ms, factor PCM 4x) para absorber DVFS/GC.
 * - Audio offload desactivado en DefaultAudioSink y TrackSelectionParameters mientras el DSP PCM
 *   personalizado está en la cadena, eliminando conflictos hardware/software.
 * - Lectura directa de pistas locales (`content://` y `file://`) vía [DefaultDataSource] sin
 *   restricciones ni timeouts de red.
 * - WakeLock local (`C.WAKE_MODE_LOCAL`), manejo de audio ruidoso y notificación en primer plano
 *   (`foregroundServiceType="mediaPlayback"`).
 * - Exposición reactiva del `audioSessionId` de ExoPlayer vía [DspController] y extras de
 *   [MediaSession] para futuros efectos DSP.
 */
class ProMusicPlaybackService : MediaSessionService() {

  companion object {
    const val ACTION_APPLY_DSP = "com.example.promusic.ACTION_APPLY_DSP"
    const val ACTION_SET_SLEEP_TIMER = "com.example.promusic.ACTION_SET_SLEEP_TIMER"
    const val ACTION_GET_AUDIO_SESSION_ID = "com.example.promusic.ACTION_GET_AUDIO_SESSION_ID"

    const val EXTRA_DSP_ENABLED = "extra_dsp_enabled"
    const val EXTRA_EQ_ENABLED = "extra_eq_enabled"
    const val EXTRA_PRESET_ID = "extra_preset_id"
    const val EXTRA_BANDS = "extra_bands"
    const val EXTRA_PRE_AMP_DB = "extra_pre_amp_db"
    const val EXTRA_AUTO_PRE_AMP = "extra_auto_pre_amp"
    const val EXTRA_BASS_BOOST_ENABLED = "extra_bass_boost_enabled"
    const val EXTRA_BASS_BOOST = "extra_bass_boost"
    const val EXTRA_SPATIAL_ENABLED = "extra_spatial_enabled"
    const val EXTRA_SPATIAL_STRENGTH = "extra_spatial_strength"
    const val EXTRA_SPATIAL_MODE = "extra_spatial_mode"
    const val EXTRA_CROSSFADE_SEC = "extra_crossfade_sec"
    const val EXTRA_GAPLESS = "extra_gapless"
    const val EXTRA_SLEEP_MINUTES = "extra_sleep_minutes"
    const val EXTRA_SLEEP_REMAINING_SEC = "extra_sleep_remaining_sec"
    const val EXTRA_SPATIALIZER_SUPPORTED = "extra_spatializer_supported"
    const val EXTRA_AUDIO_SESSION_ID = "extra_audio_session_id"

    // Búfer PCM amplio para eliminar buffer underruns en dispositivos móviles físicos
    private const val MIN_PCM_BUFFER_DURATION_US = 250_000 // 250 ms (>= 220 ms)
    private const val MAX_PCM_BUFFER_DURATION_US = 750_000 // 750 ms
    private const val PCM_BUFFER_MULTIPLICATION_FACTOR = 4

    // Timeouts de red dedicados exclusivamente a streams HTTP/HTTPS (Audius y Radio)
    private const val STREAM_CONNECT_TIMEOUT_MS = 12_000
    private const val STREAM_READ_TIMEOUT_MS = 15_000
    private const val STREAM_USER_AGENT = "MyFlow/1.0 (Android; Media3)"
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var player: ExoPlayer
  private lateinit var dspController: DspController
  private lateinit var settingsDataStore: SettingsDataStore
  private var mediaSession: MediaSession? = null

  private var latestDspSettings = DspSettings()
  private var sleepTimerJob: Job? = null
  private var sleepRemainingSec: Int? = null
  private var crossfadeMonitorJob: Job? = null
  private var activeAudioSessionId: Int = 0
  private var floatingBubbleController: FloatingBubbleOverlayController? = null

  /**
   * Devuelve el `audioSessionId` activo de ExoPlayer (o `0` si aún no está asignado).
   */
  fun currentAudioSessionId(): Int = activeAudioSessionId

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    dspController = DspController.getInstance(this)
    settingsDataStore = SettingsDataStore(this)

    // Garantiza notificación multimedia en primer plano (foregroundServiceType="mediaPlayback")
    setMediaNotificationProvider(DefaultMediaNotificationProvider(this))

    val audioAttributes =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    // Búfer de AudioTrack reforzado (4x PCM y >= 250 ms) para evitar micro-cortes por escalado CPU
    val audioTrackBufferSizeProvider =
      DefaultAudioTrackBufferSizeProvider.Builder()
        .setMinPcmBufferDurationUs(MIN_PCM_BUFFER_DURATION_US)
        .setMaxPcmBufferDurationUs(MAX_PCM_BUFFER_DURATION_US)
        .setPcmBufferMultiplicationFactor(PCM_BUFFER_MULTIPLICATION_FACTOR)
        .build()

    // RenderersFactory personalizado: inserta ImmersiveDspAudioProcessor y desactiva offload hardware
    val dspRenderersFactory =
      object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
          return DefaultAudioSink.Builder(context)
            .setAudioTrackBufferSizeProvider(audioTrackBufferSizeProvider)
            .setAudioOffloadSupportProvider { _, _ -> AudioOffloadSupport.DEFAULT_UNSUPPORTED }
            .setEnableFloatOutput(true)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf(dspController.audioProcessor))
            .build()
        }
      }.setEnableDecoderFallback(true)

    // DefaultHttpDataSource configurado para streaming fluido (Audius redirige a nodos de contenido)
    // mientras DefaultDataSource sigue leyendo content:// y file:// localmente sin timeouts de red.
    val httpDataSourceFactory =
      DefaultHttpDataSource.Factory()
        .setUserAgent(STREAM_USER_AGENT)
        .setConnectTimeoutMs(STREAM_CONNECT_TIMEOUT_MS)
        .setReadTimeoutMs(STREAM_READ_TIMEOUT_MS)
        .setAllowCrossProtocolRedirects(true)

    val directDataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
    val mediaSourceFactory = DefaultMediaSourceFactory(directDataSourceFactory)

    // LoadControl holgado para reproducción local instantánea y sin pausas por I/O
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 15_000,
          /* maxBufferMs = */ 50_000,
          /* bufferForPlaybackMs = */ 500,
          /* bufferForPlaybackAfterRebufferMs = */ 1_000,
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    player =
      ExoPlayer.Builder(this, dspRenderersFactory)
        .setMediaSourceFactory(mediaSourceFactory)
        .setLoadControl(loadControl)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()
        .apply {
          pauseAtEndOfMediaItems = false
          // Deshabilitar Audio Offload a nivel de selección de pistas mientras el DSP software opera
          trackSelectionParameters =
            trackSelectionParameters
              .buildUpon()
              .setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                  .setAudioOffloadMode(
                    TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                  )
                  .build()
              )
              .build()
        }

    floatingBubbleController =
      FloatingBubbleOverlayController(
        context = applicationContext,
        onTogglePlayPause = {
          if (player.isPlaying) {
            player.pause()
          } else {
            if (player.playbackState == Player.STATE_ENDED) {
              player.seekTo(0, 0L)
            }
            player.play()
          }
        },
        onSkipNext = {
          if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
          } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L)
          }
        },
        onOpenPlayer = {
          val openIntent =
            Intent(this, MainActivity::class.java).apply {
              flags =
                Intent.FLAG_ACTIVITY_NEW_TASK or
                  Intent.FLAG_ACTIVITY_SINGLE_TOP or
                  Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
          runCatching { startActivity(openIntent) }
        },
      )

    publishAudioSessionId(player.audioSessionId)

    player.addAnalyticsListener(
      object : AnalyticsListener {
        override fun onAudioSessionIdChanged(
          eventTime: AnalyticsListener.EventTime,
          audioSessionId: Int,
        ) {
          publishAudioSessionId(audioSessionId)
        }
      }
    )

    serviceScope.launch {
      latestDspSettings = settingsDataStore.dspSettings.first()
      player.pauseAtEndOfMediaItems = !latestDspSettings.gaplessEnabled
      dspController.applySettings(latestDspSettings)
      broadcastSessionExtras()
    }

    serviceScope.launch {
      settingsDataStore.floatingBubbleEnabled.collect { enabled ->
        floatingBubbleController?.setEnabled(enabled)
        syncFloatingBubbleState()
      }
    }

    player.addListener(
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          publishAudioSessionId(player.audioSessionId)
          syncFloatingBubbleState()
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
          syncFloatingBubbleState()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
          publishAudioSessionId(player.audioSessionId)
          dspController.setPlaybackActive(isPlaying)
          syncFloatingBubbleState()
          if (isPlaying) {
            if (latestDspSettings.crossfadeSeconds > 0) {
              startCrossfadeMonitor()
            }
          } else {
            crossfadeMonitorJob?.cancel()
            dspController.setTransitionGain(1.0f)
            player.volume = 1f
          }
        }
      }
    )

    val launchIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val sessionActivityPendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    mediaSession =
      MediaSession.Builder(this, player)
        .setSessionActivity(sessionActivityPendingIntent)
        .setCallback(SessionCallback())
        .build()
    broadcastSessionExtras()
  }

  private fun syncFloatingBubbleState() {
    val hasMedia = player.mediaItemCount > 0 && player.playbackState != Player.STATE_IDLE
    val title = player.currentMediaItem?.mediaMetadata?.title?.toString()
    floatingBubbleController?.updatePlaybackState(
      isPlaying = player.isPlaying,
      hasActiveMedia = hasMedia,
      title = title,
    )
  }

  private fun publishAudioSessionId(rawSessionId: Int) {
    val normalized = AudioSessionIdNormalizer.normalize(rawSessionId)
    if (normalized == activeAudioSessionId) return
    activeAudioSessionId = normalized
    dspController.updateAudioSessionId(normalized)
    broadcastSessionExtras()
  }

  /**
   * Motor de transición de potencia constante (cos(t * PI/2) / sin(t * PI/2))
   * aplicado sobre la etapa de pre-ganancia suavizada del procesador DSP para evitar saltos.
   */
  private fun startCrossfadeMonitor() {
    crossfadeMonitorJob?.cancel()
    crossfadeMonitorJob =
      serviceScope.launch {
        while (isActive && player.isPlaying) {
          val cfSec = latestDspSettings.crossfadeSeconds
          if (cfSec <= 0) {
            dspController.setTransitionGain(1.0f)
            break
          }
          val duration = player.duration
          val pos = player.currentPosition
          if (duration != C.TIME_UNSET && duration > cfSec * 1000L + 1500L) {
            val fadeMs = cfSec * 1000f
            val fadeInWindowMs = fadeMs * 0.5f
            val remaining = (duration - pos).coerceAtLeast(0L)
            val targetGain =
              when {
                pos < fadeInWindowMs && player.currentMediaItemIndex > 0 -> {
                  val progress = (pos / fadeInWindowMs).coerceIn(0f, 1f)
                  ConstantPowerCrossfade.gainIn(progress).coerceIn(0.18f, 1.0f)
                }
                remaining < fadeMs && player.hasNextMediaItem() -> {
                  val progress = (1f - (remaining / fadeMs)).coerceIn(0f, 1f)
                  ConstantPowerCrossfade.gainOut(progress).coerceIn(0.12f, 1.0f)
                }
                else -> 1.0f
              }
            dspController.setTransitionGain(targetGain)
          } else {
            dspController.setTransitionGain(1.0f)
          }
          delay(80L)
        }
      }
  }

  private fun updateSleepTimer(minutes: Int) {
    sleepTimerJob?.cancel()
    if (minutes <= 0) {
      sleepRemainingSec = null
      dspController.setTransitionGain(1.0f)
      player.volume = 1f
      broadcastSessionExtras()
      return
    }
    sleepRemainingSec = minutes * 60
    broadcastSessionExtras()
    sleepTimerJob =
      serviceScope.launch {
        while (isActive && (sleepRemainingSec ?: 0) > 0) {
          delay(1000L)
          val next = (sleepRemainingSec ?: 0) - 1
          sleepRemainingSec = next
          if (next in 1..5 && player.isPlaying) {
            val fadeProgress = 1f - (next / 5f)
            dspController.setTransitionGain(
              ConstantPowerCrossfade.gainOut(fadeProgress).coerceIn(0.08f, 1.0f)
            )
          }
          broadcastSessionExtras()
        }
        if ((sleepRemainingSec ?: 0) <= 0) {
          player.pause()
          dspController.setTransitionGain(1.0f)
          player.volume = 1f
          sleepRemainingSec = null
          broadcastSessionExtras()
        }
      }
  }

  private fun broadcastSessionExtras() {
    val extras =
      Bundle().apply {
        putInt(EXTRA_SLEEP_REMAINING_SEC, sleepRemainingSec ?: -1)
        putBoolean(EXTRA_SPATIALIZER_SUPPORTED, dspController.isHardwareSpatializerAvailable())
        putInt(EXTRA_AUDIO_SESSION_ID, activeAudioSessionId)
      }
    mediaSession?.setSessionExtras(extras)
  }

  private inner class SessionCallback : MediaSession.Callback {
    override fun onConnect(
      session: MediaSession,
      controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
      val customCommands =
        MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
          .add(SessionCommand(ACTION_APPLY_DSP, Bundle.EMPTY))
          .add(SessionCommand(ACTION_SET_SLEEP_TIMER, Bundle.EMPTY))
          .add(SessionCommand(ACTION_GET_AUDIO_SESSION_ID, Bundle.EMPTY))
          .build()
      return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
        .setAvailableSessionCommands(customCommands)
        .build()
    }

    @OptIn(UnstableApi::class)
    override fun onCustomCommand(
      session: MediaSession,
      controller: MediaSession.ControllerInfo,
      customCommand: SessionCommand,
      args: Bundle,
    ): ListenableFuture<SessionResult> {
      when (customCommand.customAction) {
        ACTION_APPLY_DSP -> {
          val dspEnabled = args.getBoolean(EXTRA_DSP_ENABLED, latestDspSettings.dspEnabled)
          val eqEnabled = args.getBoolean(EXTRA_EQ_ENABLED, latestDspSettings.eqEnabled)
          val presetId = args.getString(EXTRA_PRESET_ID) ?: latestDspSettings.activePresetId
          val bands = args.getIntArray(EXTRA_BANDS)?.toList() ?: latestDspSettings.bandLevelsMb
          val preAmpDb = args.getFloat(EXTRA_PRE_AMP_DB, latestDspSettings.preAmpDb)
          val autoPreAmp = args.getBoolean(EXTRA_AUTO_PRE_AMP, latestDspSettings.autoPreAmpEnabled)
          val bassEnabled =
            args.getBoolean(EXTRA_BASS_BOOST_ENABLED, latestDspSettings.bassBoostEnabled)
          val bass = args.getInt(EXTRA_BASS_BOOST, latestDspSettings.bassBoostStrength)
          val spatialEnabled =
            args.getBoolean(EXTRA_SPATIAL_ENABLED, latestDspSettings.spatialSurroundEnabled)
          val spatialStrength =
            args.getInt(EXTRA_SPATIAL_STRENGTH, latestDspSettings.spatialStrength)
          val spatialMode =
            args.getString(EXTRA_SPATIAL_MODE)?.let { com.example.model.SpatialMode.fromId(it) }
              ?: latestDspSettings.spatialMode
          val crossfade = args.getInt(EXTRA_CROSSFADE_SEC, latestDspSettings.crossfadeSeconds)
          val gapless = args.getBoolean(EXTRA_GAPLESS, latestDspSettings.gaplessEnabled)

          latestDspSettings =
            latestDspSettings.copy(
              dspEnabled = dspEnabled,
              eqEnabled = eqEnabled,
              activePresetId = presetId,
              bandLevelsMb = bands,
              preAmpDb = preAmpDb,
              autoPreAmpEnabled = autoPreAmp,
              bassBoostEnabled = bassEnabled,
              bassBoostStrength = bass,
              spatialSurroundEnabled = spatialEnabled,
              spatialStrength = spatialStrength,
              spatialMode = spatialMode,
              crossfadeSeconds = crossfade,
              gaplessEnabled = gapless,
            )
          player.pauseAtEndOfMediaItems = !gapless
          dspController.applySettings(latestDspSettings)
          if (player.isPlaying) {
            if (crossfade > 0) {
              startCrossfadeMonitor()
            } else {
              crossfadeMonitorJob?.cancel()
              dspController.setTransitionGain(1.0f)
            }
          }
        }
        ACTION_SET_SLEEP_TIMER -> {
          val mins = args.getInt(EXTRA_SLEEP_MINUTES, 0)
          updateSleepTimer(mins)
        }
        ACTION_GET_AUDIO_SESSION_ID -> {
          publishAudioSessionId(player.audioSessionId)
          val resultBundle = Bundle().apply { putInt(EXTRA_AUDIO_SESSION_ID, activeAudioSessionId) }
          return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, resultBundle))
        }
      }
      return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
    mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val currentPlayer = mediaSession?.player
    if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    floatingBubbleController?.release()
    floatingBubbleController = null
    dspController.setPlaybackActive(false)
    dspController.releaseSessionEffects()
    activeAudioSessionId = 0
    crossfadeMonitorJob?.cancel()
    sleepTimerJob?.cancel()
    serviceScope.cancel()
    dspController.setTransitionGain(1.0f)
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }
}

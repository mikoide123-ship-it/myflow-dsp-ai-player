package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VoiceErrorKind {
  PERMISSION_DENIED,
  NETWORK,
  NO_SPEECH,
  UNAVAILABLE,
  UNKNOWN,
}

sealed interface VoiceDictationState {
  data object Idle : VoiceDictationState

  data object Listening : VoiceDictationState

  data class Transcribed(val text: String) : VoiceDictationState

  data class Error(
    val kind: VoiceErrorKind,
    val message: String,
  ) : VoiceDictationState
}

/**
 * Controlador de [SpeechRecognizer] exclusivo para el Buzón de Feedback por Voz.
 *
 * - Retiene únicamente `applicationContext` para evitar fugas de Activity.
 * - Libera completamente recursos del reconocedor nativo en [release] (invocado automáticamente
 *   en `onDispose` y ante `ON_STOP` para evitar memory leaks o retención del micrófono).
 */
class VoiceFeedbackRecognizerController(
  context: Context,
  private val availabilityChecker: (Context) -> Boolean = { SpeechRecognizer.isRecognitionAvailable(it) },
  private val recognizerFactory: (Context) -> SpeechRecognizer = { SpeechRecognizer.createSpeechRecognizer(it) },
) {

  private val appContext = context.applicationContext
  private var speechRecognizer: SpeechRecognizer? = null
  private var onFinalTranscriptCallback: ((String) -> Unit)? = null
  private var isReleased: Boolean = false

  private val _state = MutableStateFlow<VoiceDictationState>(VoiceDictationState.Idle)
  val state: StateFlow<VoiceDictationState> = _state.asStateFlow()

  private val _partialTranscript = MutableStateFlow("")
  val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

  private val listener =
    object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) {
        if (!isReleased) {
          _state.value = VoiceDictationState.Listening
        }
      }

      override fun onBeginningOfSpeech() {
        if (!isReleased) {
          _state.value = VoiceDictationState.Listening
        }
      }

      override fun onRmsChanged(rmsdB: Float) = Unit

      override fun onBufferReceived(buffer: ByteArray?) = Unit

      override fun onEndOfSpeech() = Unit

      override fun onError(error: Int) {
        if (isReleased) return
        _partialTranscript.value = ""
        _state.value = mapSpeechError(error)
      }

      override fun onResults(results: Bundle?) {
        if (isReleased) return
        val spoken =
          results
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        _partialTranscript.value = ""
        if (spoken.isNotEmpty()) {
          _state.value = VoiceDictationState.Transcribed(spoken)
          onFinalTranscriptCallback?.invoke(spoken)
        } else {
          _state.value =
            VoiceDictationState.Error(
              kind = VoiceErrorKind.NO_SPEECH,
              message = "No se reconoció texto. Intenta dictar de nuevo o escribe manualmente.",
            )
        }
      }

      override fun onPartialResults(partialResults: Bundle?) {
        if (isReleased) return
        val partial =
          partialResults
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (partial.isNotEmpty()) {
          _partialTranscript.value = partial
        }
      }

      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

  fun startListening(
    languageTag: String = Locale.getDefault().toLanguageTag().ifBlank { "es-MX" },
    onFinalResult: (String) -> Unit,
  ) {
    if (isReleased) return
    onFinalTranscriptCallback = onFinalResult
    _partialTranscript.value = ""

    if (!availabilityChecker(appContext)) {
      _state.value =
        VoiceDictationState.Error(
          kind = VoiceErrorKind.UNAVAILABLE,
          message = "El reconocimiento de voz no está disponible en este equipo. Puedes escribir tu reporte abajo.",
        )
      return
    }

    runCatching {
        val recognizer =
          speechRecognizer
            ?: recognizerFactory(appContext).also { created ->
              created.setRecognitionListener(listener)
              speechRecognizer = created
            }

        val intent =
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
              RecognizerIntent.EXTRA_LANGUAGE_MODEL,
              RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
          }

        _state.value = VoiceDictationState.Listening
        recognizer.startListening(intent)
      }
      .onFailure {
        _state.value =
          VoiceDictationState.Error(
            kind = VoiceErrorKind.UNAVAILABLE,
            message = "No se pudo iniciar el micrófono. Escribe tu comentario manualmente.",
          )
      }
  }

  fun stopListening() {
    if (isReleased) return
    runCatching { speechRecognizer?.stopListening() }
    if (_state.value is VoiceDictationState.Listening) {
      _partialTranscript.value = ""
      _state.value = VoiceDictationState.Idle
    }
  }

  fun onPermissionDenied() {
    if (isReleased) return
    _partialTranscript.value = ""
    _state.value =
      VoiceDictationState.Error(
        kind = VoiceErrorKind.PERMISSION_DENIED,
        message = "Permiso de micrófono (RECORD_AUDIO) denegado. Puedes escribir tu feedback manualmente.",
      )
  }

  fun resetToIdle() {
    if (isReleased) return
    _partialTranscript.value = ""
    _state.value = VoiceDictationState.Idle
  }

  fun release() {
    if (isReleased) return
    isReleased = true
    onFinalTranscriptCallback = null
    _partialTranscript.value = ""
    val instance = speechRecognizer
    speechRecognizer = null
    if (instance != null) {
      runCatching { instance.cancel() }
      runCatching { instance.stopListening() }
      runCatching { instance.setRecognitionListener(null) }
      runCatching { instance.destroy() }
    }
    _state.value = VoiceDictationState.Idle
  }

  companion object {
    internal fun mapSpeechError(errorCode: Int): VoiceDictationState.Error =
      when (errorCode) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
          VoiceDictationState.Error(
            kind = VoiceErrorKind.PERMISSION_DENIED,
            message = "Error de permiso: concede acceso al micrófono para dictar feedback.",
          )
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER ->
          VoiceDictationState.Error(
            kind = VoiceErrorKind.NETWORK,
            message = "Error de red al transcribir voz. Reintenta o edita el texto manualmente.",
          )
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
          VoiceDictationState.Error(
            kind = VoiceErrorKind.NO_SPEECH,
            message = "No se detectó voz clara. Intenta de nuevo o escribe tu mensaje.",
          )
        SpeechRecognizer.ERROR_AUDIO,
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
          VoiceDictationState.Error(
            kind = VoiceErrorKind.UNAVAILABLE,
            message = "El micrófono está ocupado en este momento. Intenta de nuevo en unos segundos.",
          )
        else ->
          VoiceDictationState.Error(
            kind = VoiceErrorKind.UNKNOWN,
            message = "No se pudo completar el dictado por voz (código $errorCode). Puedes escribir abajo.",
          )
      }
  }
}

@Composable
fun rememberVoiceFeedbackController(): VoiceFeedbackRecognizerController {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val controller = remember(context.applicationContext) { VoiceFeedbackRecognizerController(context) }

  DisposableEffect(controller, lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) {
        controller.stopListening()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      controller.release()
    }
  }

  return controller
}

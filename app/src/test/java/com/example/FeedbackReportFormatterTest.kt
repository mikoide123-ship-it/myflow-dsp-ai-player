package com.example

import android.content.Context
import android.content.Intent
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import com.example.data.feedback.DeviceFeedbackMetadata
import com.example.data.feedback.FeedbackCategory
import com.example.data.feedback.FeedbackDiagnosticsSnapshot
import com.example.data.feedback.FeedbackReportFormatter
import com.example.ui.components.VoiceDictationState
import com.example.ui.components.VoiceErrorKind
import com.example.ui.components.VoiceFeedbackRecognizerController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FeedbackReportFormatterTest {

  @Test
  fun `feedback report includes category message device model android version app version and strips secrets`() {
    val metadata =
      DeviceFeedbackMetadata(
        manufacturer = "Google",
        model = "Pixel 8 Pro",
        androidRelease = "15",
        sdkInt = 35,
        appVersionName = "1.1",
        appVersionCode = 2,
      )
    val fakeApiKey = "AIzaSyD9876543210FakeSecretKeyValueXYZ"
    val fakeBearer = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.fake.sig"
    val diagnostics =
      FeedbackDiagnosticsSnapshot(
        audiusHost = "https://api.audius.co?api_key=super_secret_audius_123",
        audiusHttpCode = 200,
        audiusError = null,
        geminiModel = "gemini-4-hydrogen",
        geminiHttpCode = 401,
        geminiLatencyMs = 215L,
        geminiUsedFallback = false,
        geminiError = "HTTP 401 x-goog-api-key:$fakeApiKey Bearer $fakeBearer",
      )

    val report =
      FeedbackReportFormatter.formatReport(
        category = FeedbackCategory.BUG_REPORT,
        message =
          "Al cambiar a Bluetooth con el ecualizador activo se escucha un micro corte. token=priv_tok_999",
        metadata = metadata,
        diagnostics = diagnostics,
      )

    // Verifica todos los campos obligatorios del reporte
    assertTrue(report.contains("Tipo: Problema/Bug"))
    assertTrue(report.contains("Al cambiar a Bluetooth con el ecualizador activo se escucha un micro corte."))
    assertTrue(report.contains("Equipo: Google Pixel 8 Pro"))
    assertTrue(report.contains("Android: 15 (SDK 35)"))
    assertTrue(report.contains("Versión de MyFlow: v1.1 (build 2)"))
    assertTrue(report.contains("Audius: HTTP 200 · Host: https://api.audius.co"))
    assertTrue(report.contains("Gemini: HTTP 401 · Modelo: gemini-4-hydrogen · Latencia: 215 ms"))

    // Verifica que NINGUNA clave, token ni query sensible se filtre al reporte
    assertFalse("Google API key must not leak", report.contains(fakeApiKey))
    assertFalse("Bearer token must not leak", report.contains(fakeBearer))
    assertFalse("Audius query secret must not leak", report.contains("super_secret_audius_123"))
    assertFalse("Inline token must not leak", report.contains("priv_tok_999"))
    assertTrue(report.contains("[REDACTADO]"))

    // Verifica que el Intent de envío conserva estructura sin secretos
    val shareChooser =
      FeedbackReportFormatter.buildShareIntent(
        category = FeedbackCategory.BUG_REPORT,
        reportBody = report,
        appVersionName = metadata.appVersionName,
      )
    assertEquals(Intent.ACTION_CHOOSER, shareChooser.action)
    @Suppress("DEPRECATION")
    val innerIntent = shareChooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
    assertEquals(Intent.ACTION_SEND, innerIntent?.action)
    assertEquals("[MyFlow v1.1] Feedback · Problema/Bug", innerIntent?.getStringExtra(Intent.EXTRA_SUBJECT))
    val sharedBody = innerIntent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
    assertFalse(sharedBody.contains(fakeApiKey))
    assertTrue(sharedBody.contains("Google Pixel 8 Pro"))
  }

  @Test
  fun `voice feedback recognizer controller maps permission and network errors and releases cleanly`() {
    val permErr =
      VoiceFeedbackRecognizerController.mapSpeechError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
    assertEquals(VoiceErrorKind.PERMISSION_DENIED, permErr.kind)

    val netErr = VoiceFeedbackRecognizerController.mapSpeechError(SpeechRecognizer.ERROR_NETWORK)
    assertEquals(VoiceErrorKind.NETWORK, netErr.kind)

    val noSpeechErr =
      VoiceFeedbackRecognizerController.mapSpeechError(SpeechRecognizer.ERROR_NO_MATCH)
    assertEquals(VoiceErrorKind.NO_SPEECH, noSpeechErr.kind)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val controller =
      VoiceFeedbackRecognizerController(
        context = context,
        availabilityChecker = { false },
      )
    assertEquals(VoiceDictationState.Idle, controller.state.value)

    controller.onPermissionDenied()
    val deniedState = controller.state.value
    assertTrue(deniedState is VoiceDictationState.Error)
    assertEquals(VoiceErrorKind.PERMISSION_DENIED, (deniedState as VoiceDictationState.Error).kind)

    controller.startListening {}
    val unavailableState = controller.state.value
    assertTrue(unavailableState is VoiceDictationState.Error)
    assertEquals(VoiceErrorKind.UNAVAILABLE, (unavailableState as VoiceDictationState.Error).kind)

    controller.release()
    assertEquals(VoiceDictationState.Idle, controller.state.value)
  }
}

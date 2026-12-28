package com.example

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.audio.DspTelemetryState
import com.example.data.ai.GeminiDiagnostics
import com.example.data.ai.GeminiModels
import com.example.data.local.SettingsDataStore
import com.example.data.streaming.AudiusDiagnostics
import com.example.model.AudioOutputCategory
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspSettings
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.AjustesYAcercaSheet
import com.example.ui.components.DiagnosticsMicroPanelCard
import com.example.ui.components.EngineerHudDiagnosticsFormatter
import com.example.ui.components.WelcomeOnboardingDialog
import com.example.ui.theme.ProMusicTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class SettingsDiagnosticsUiTest {

  @get:Rule val composeTestRule = createComposeRule()
  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun `diagnostics micro panel reflects live audius and gemini stateflows including fallback and errors`() {
    val audiusFlow = MutableStateFlow(AudiusDiagnostics())
    val geminiFlow = MutableStateFlow(GeminiDiagnostics())

    composeTestRule.setContent {
      ProMusicTheme {
        val audius by audiusFlow.collectAsState()
        val gemini by geminiFlow.collectAsState()
        DiagnosticsMicroPanelCard(
          audiusDiagnostics = audius,
          geminiDiagnostics = gemini,
        )
      }
    }

    // Estado inicial vacío
    composeTestRule.onNodeWithTag("settings_diagnostics_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Host: Sin host activo").assertIsDisplayed()
    composeTestRule.onNodeWithText("Modelo: Sin modelo activo").assertIsDisplayed()

    // Actualización reactiva: Audius saludable + Gemini en respaldo con latencia
    audiusFlow.value =
      AudiusDiagnostics(
        activeHost = "https://api.audius.co",
        lastHttpCode = 200,
        lastErrorMessage = null,
        lastUpdatedAtMs = 1_700_000_005_000L,
      )
    geminiFlow.value =
      GeminiDiagnostics(
        activeModel = GeminiModels.FLASH_LITE,
        lastLatencyMs = 245L,
        lastHttpCode = 200,
        lastErrorMessage = null,
        lastUpdatedAtMs = 1_700_000_006_000L,
        usedFallback = true,
      )
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Host: https://api.audius.co").assertIsDisplayed()
    composeTestRule.onNodeWithText("Modelo: gemini-3.5-flash-lite").assertIsDisplayed()
    composeTestRule.onNodeWithText("245 ms").assertIsDisplayed()
    composeTestRule.onNodeWithTag("diagnostics_gemini_fallback_badge").assertIsDisplayed()

    // Actualización con errores HTTP en ambos clientes
    audiusFlow.value =
      AudiusDiagnostics(
        activeHost = null,
        lastHttpCode = 503,
        lastErrorMessage = "HTTP 503 en nodos Audius",
        lastUpdatedAtMs = 1_700_000_010_000L,
      )
    geminiFlow.value =
      GeminiDiagnostics(
        activeModel = null,
        lastLatencyMs = 510L,
        lastHttpCode = 429,
        lastErrorMessage = "gemini-4-hydrogen · HTTP 429: Quota exceeded",
        lastUpdatedAtMs = 1_700_000_011_000L,
        usedFallback = false,
      )
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("HTTP 503").assertIsDisplayed()
    composeTestRule.onNodeWithText("HTTP 503 en nodos Audius").assertIsDisplayed()
    composeTestRule.onNodeWithText("HTTP 429").assertIsDisplayed()
    composeTestRule.onNodeWithText("510 ms").assertIsDisplayed()
    composeTestRule.onNodeWithText("gemini-4-hydrogen · HTTP 429: Quota exceeded").assertIsDisplayed()
  }

  @Test
  fun `ajustes sheet displays diagnostics card proxy status welcome trigger and copy diagnostics button`() {
    var reopenedWelcome = false
    val showWelcomeDialog = mutableStateOf(false)

    val sampleTrack =
      Track(
        id = "local_hi_res",
        uri = "content://media/audio/99",
        title = "Master Reference",
        artist = "Studio Lab",
        album = "Obsidian",
        genre = "Electronic",
        durationMs = 200_000L,
        formatLabel = "FLAC",
        sampleRateHz = 96000,
        bitDepth = 24,
        bitrateKbps = 2450,
        source = TrackSource.LOCAL,
      )

    composeTestRule.setContent {
      ProMusicTheme {
        AjustesYAcercaSheet(
          crossfadeSeconds = 3,
          sleepTimerRemainingSec = null,
          geminiKeyStatus =
            GeminiKeyStatus(
              source = GeminiKeySource.PROXY_BACKEND,
              maskedPreview = "myflow-proxy.run.app",
            ),
          audiusDiagnostics =
            AudiusDiagnostics(
              activeHost = "https://discoveryprovider.audius.co",
              lastHttpCode = 200,
              lastErrorMessage = null,
              lastUpdatedAtMs = 1_700_000_000_000L,
            ),
          geminiDiagnostics =
            GeminiDiagnostics(
              activeModel = GeminiModels.HYDROGEN,
              lastLatencyMs = 180L,
              lastHttpCode = 200,
              lastErrorMessage = null,
              lastUpdatedAtMs = 1_700_000_001_000L,
            ),
          audioOutputDevice =
            AudioOutputDeviceInfo(
              category = AudioOutputCategory.USB,
              deviceName = "FiiO KA13",
            ),
          currentTrack = sampleTrack,
          dspSettings = DspSettings(dspEnabled = true, preAmpDb = -1.5f),
          dspTelemetry =
            DspTelemetryState(
              sampleRateHz = 96000,
              isLimiterActive = false,
              activeHeadroomDb = -2.0f,
            ),
          isPlaying = false,
          onSetCrossfadeSeconds = {},
          onSetSleepTimerMinutes = {},
          onOpenWelcomeOnboarding = {
            reopenedWelcome = true
            showWelcomeDialog.value = true
          },
          onSaveGeminiApiKey = {},
          onClearGeminiApiKey = {},
          onDismiss = {},
        )

        if (showWelcomeDialog.value) {
          WelcomeOnboardingDialog(onComplete = { showWelcomeDialog.value = false })
        }
      }
    }
    composeTestRule.waitForIdle()

    // Diagnóstico base + HUD Modo Ingeniero + botón Copiar diagnóstico
    composeTestRule.onNodeWithText("DIAGNÓSTICO DE RED E IA").assertExists()
    composeTestRule.onNodeWithTag("settings_diagnostics_card").assertExists()
    composeTestRule.onNodeWithText("Proxy Cloud Run · myflow-proxy.run.app").assertExists()
    composeTestRule.onNodeWithText("Host: https://discoveryprovider.audius.co").assertExists()
    composeTestRule.onNodeWithText("Modelo: gemini-4-hydrogen").assertExists()
    composeTestRule.onNodeWithText("180 ms").assertExists()

    composeTestRule.onNodeWithTag("diagnostics_copy_button").assertExists()
    composeTestRule.onNodeWithText("Copiar diagnóstico").assertExists()
    composeTestRule.onNodeWithTag("diagnostics_audio_output").assertExists()
    composeTestRule.onNodeWithTag("diagnostics_track_stream").assertExists()
    composeTestRule.onNodeWithTag("diagnostics_dsp_pipeline").assertExists()
    composeTestRule.onNodeWithTag("diagnostics_gemini_key_source").assertExists()
    composeTestRule.onNodeWithText("Proxy Backend").assertExists()

    // Botón para reactivar mensaje de bienvenida
    composeTestRule.onNodeWithText("Ver bienvenida / Guía rápida").assertExists()
    composeTestRule.onNodeWithTag("settings_reopen_welcome_button").assertExists().performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertTrue(reopenedWelcome)
    composeTestRule.onNodeWithTag("welcome_onboarding_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Audio Pro DSP Zero-GC").assertIsDisplayed()
    composeTestRule.onNodeWithText("Streaming directo con Audius").assertIsDisplayed()
    composeTestRule.onNodeWithText("Viernes AI híbrido").assertIsDisplayed()
    composeTestRule.onNodeWithTag("welcome_onboarding_start_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertFalse(showWelcomeDialog.value)
  }

  @Test
  fun `engineer hud diagnostic formatter includes output dsp audius gemini and never leaks api keys`() {
    val leakedGoogleKey = "AIzaSyA1234567890SecretHudKeyShouldNotAppear"
    val leakedBearer = "eyJhbGciOiJIUzI1NiJ9.secret.token"

    val report =
      EngineerHudDiagnosticsFormatter.formatDiagnosticReport(
        audiusDiagnostics =
          AudiusDiagnostics(
            activeHost = "https://api.audius.co?api_key=audius_secret_777",
            lastHttpCode = 200,
            lastErrorMessage = null,
            lastUpdatedAtMs = 1_700_000_005_000L,
          ),
        geminiDiagnostics =
          GeminiDiagnostics(
            activeModel = GeminiModels.FLASH_LITE,
            lastLatencyMs = 210L,
            lastHttpCode = 401,
            lastErrorMessage = "HTTP 401 x-goog-api-key:$leakedGoogleKey Bearer $leakedBearer",
            lastUpdatedAtMs = 1_700_000_006_000L,
            usedFallback = true,
          ),
        audioOutputDevice =
          AudioOutputDeviceInfo(
            category = AudioOutputCategory.BLUETOOTH,
            deviceName = "Sony WH-1000XM5",
          ),
        currentTrack =
          Track(
            id = "audius_1",
            uri = "https://api.audius.co/v1/tracks/1/stream",
            title = "Midnight Drive",
            artist = "Neon Pulse",
            album = "Audius",
            genre = "Synthwave",
            durationMs = 240_000L,
            formatLabel = "MP3",
            sampleRateHz = 48000,
            bitrateKbps = 320,
            source = TrackSource.STREAM,
          ),
        dspSettings = DspSettings(dspEnabled = true, preAmpDb = -2.0f),
        dspTelemetry =
          DspTelemetryState(
            sampleRateHz = 48000,
            isLimiterActive = true,
            gainReductionDb = -1.4f,
            activeHeadroomDb = -3.0f,
          ),
        geminiKeySource = GeminiKeySource.USER_DATASTORE,
        isPlaying = true,
        appVersionName = "1.1",
        appVersionCode = 2,
      )

    assertTrue(report.contains("Salida activa: Bluetooth · Sony WH-1000XM5"))
    assertTrue(report.contains("Pista / Stream: MP3 · 48000 Hz · 320 kbps (Stream)"))
    assertTrue(report.contains("Pipeline DSP: Activo · Pre-Amp -2.0 dB · Headroom -3.0 dB · Limitador: Limitando (-1.4 dB)"))
    assertTrue(report.contains("Host: https://api.audius.co"))
    assertTrue(report.contains("Origen clave: DataStore"))
    assertTrue(report.contains("Modelo: gemini-3.5-flash-lite"))
    assertTrue(report.contains("Latencia: 210 ms"))
    assertTrue(report.contains("Fallback: Sí (Respaldo)"))

    // Cero filtración de secretos
    assertFalse("Google API key must never appear", report.contains(leakedGoogleKey))
    assertFalse("Bearer token must never appear", report.contains(leakedBearer))
    assertFalse("Query api_key must never appear", report.contains("audius_secret_777"))
    assertTrue(report.contains("[REDACTADO]"))

    // Verificar todas las etiquetas de origen de clave
    assertEquals("DataStore", EngineerHudDiagnosticsFormatter.formatGeminiKeySource(GeminiKeySource.USER_DATASTORE))
    assertEquals("BuildConfig Debug", EngineerHudDiagnosticsFormatter.formatGeminiKeySource(GeminiKeySource.BUILD_CONFIG))
    assertEquals("Proxy Backend", EngineerHudDiagnosticsFormatter.formatGeminiKeySource(GeminiKeySource.PROXY_BACKEND))
    assertEquals("Sin clave", EngineerHudDiagnosticsFormatter.formatGeminiKeySource(GeminiKeySource.NONE))
  }

  @Test
  fun `settings datastore persists hasSeenWelcomeOnboarding default false and updates to true`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storeFile = File(tempFolder.newFolder("ds_onboarding"), "promusic_dsp.preferences_pb")

    val scope1 = CoroutineScope(Dispatchers.IO + SupervisorJob())
    try {
      val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { storeFile })
      val store1 = SettingsDataStore(context, ds1)
      runBlocking {
        assertFalse(store1.hasSeenWelcomeOnboarding.first())
        store1.setHasSeenWelcomeOnboarding(true)
        assertTrue(store1.hasSeenWelcomeOnboarding.first())
      }
    } finally {
      scope1.cancel()
    }

    val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
    try {
      val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { storeFile })
      val store2 = SettingsDataStore(context, ds2)
      runBlocking {
        assertTrue(store2.hasSeenWelcomeOnboarding.first())
      }
    } finally {
      scope2.cancel()
    }
  }

  @Test
  fun `ajustes sheet tabbed navigation filters audio visuals ai account and tech spec sections`() {
    composeTestRule.setContent {
      ProMusicTheme {
        AjustesYAcercaSheet(
          crossfadeSeconds = 3,
          sleepTimerRemainingSec = null,
          geminiKeyStatus = GeminiKeyStatus(),
          onSetCrossfadeSeconds = {},
          onSetSleepTimerMinutes = {},
          onSaveGeminiApiKey = {},
          onClearGeminiApiKey = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Barra de pestañas y las 5 pestañas presentes
    composeTestRule.onNodeWithTag("settings_tab_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tab_all").assertExists()
    composeTestRule.onNodeWithTag("settings_tab_audio").assertExists()
    composeTestRule.onNodeWithTag("settings_tab_visuales").assertExists()
    composeTestRule.onNodeWithTag("settings_tab_ai_account").assertExists()
    composeTestRule.onNodeWithTag("settings_tab_tech_spec").assertExists()

    // Estado inicial "Todo" muestra todas las secciones
    composeTestRule.onNodeWithTag("settings_section_audio").assertExists()
    composeTestRule.onNodeWithTag("settings_section_visuals").assertExists()
    composeTestRule.onNodeWithTag("settings_section_ai_account").assertExists()
    composeTestRule.onNodeWithTag("settings_section_tech_spec").assertExists()

    // Pestaña Visuales -> solo toggle de visuales estáticos
    composeTestRule.onNodeWithTag("settings_tab_visuales").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").assertExists()
    composeTestRule.onNodeWithTag("settings_diagnostics_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_cloud_account_card").assertDoesNotExist()

    // Pestaña Ficha técnica -> diagnóstico HUD + botón bienvenida
    composeTestRule.onNodeWithTag("settings_tab_tech_spec").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_diagnostics_card").assertExists()
    composeTestRule.onNodeWithTag("settings_reopen_welcome_button").assertExists()
    composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").assertDoesNotExist()

    // Pestaña Audio -> controles de gestos horizontales y burbuja flotante
    composeTestRule.onNodeWithTag("settings_tab_audio").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_invert_horizontal_swipe_toggle").assertExists()
    composeTestRule.onNodeWithTag("settings_floating_bubble_toggle").assertExists()
    composeTestRule.onNodeWithTag("settings_diagnostics_card").assertDoesNotExist()

    // Pestaña IA y Cuenta -> tarjeta cloud y fila de clave Gemini
    composeTestRule.onNodeWithTag("settings_tab_ai_account").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_cloud_account_card").assertExists()
    composeTestRule.onNodeWithTag("settings_gemini_key_row").assertExists()
    composeTestRule.onNodeWithTag("settings_static_visual_mode_toggle").assertDoesNotExist()

    // Volver a "Todo" restaura las 4 secciones
    composeTestRule.onNodeWithTag("settings_tab_all").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_section_audio").assertExists()
    composeTestRule.onNodeWithTag("settings_section_visuals").assertExists()
    composeTestRule.onNodeWithTag("settings_section_ai_account").assertExists()
    composeTestRule.onNodeWithTag("settings_section_tech_spec").assertExists()
  }
}

package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.ai.GeminiDiagnostics
import com.example.data.ai.GeminiModels
import com.example.data.streaming.AudiusDiagnostics
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.ui.components.AjustesYAcercaSheet
import com.example.ui.components.DiagnosticsMicroPanelCard
import com.example.ui.theme.ProMusicTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class SettingsDiagnosticsUiTest {

  @get:Rule val composeTestRule = createComposeRule()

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
  fun `ajustes sheet displays diagnostics card and proxy status`() {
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
          onSetCrossfadeSeconds = {},
          onSetSleepTimerMinutes = {},
          onSaveGeminiApiKey = {},
          onClearGeminiApiKey = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("DIAGNÓSTICO DE RED E IA").assertExists()
    composeTestRule.onNodeWithTag("settings_diagnostics_card").assertExists()
    composeTestRule.onNodeWithText("Proxy Cloud Run · myflow-proxy.run.app").assertExists()
    composeTestRule.onNodeWithText("Host: https://discoveryprovider.audius.co").assertExists()
    composeTestRule.onNodeWithText("Modelo: gemini-4-hydrogen").assertExists()
    composeTestRule.onNodeWithText("180 ms").assertExists()
  }
}

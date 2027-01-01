package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.model.LaserMode
import com.example.ui.components.AjustesYAcercaSheet
import com.example.ui.theme.ProMusicTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Prueba de UI en Jetpack Compose verificando la navegación entre las 3 pestañas de Ajustes:
 * `Audio`, `Láser` y `Acerca` (incluyendo la Ficha Técnica Google Play Original).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class AjustesYAcercaSheetUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `ajustes sheet switches cleanly between Audio Laser and Acerca tabs`() {
    var selectedLaserMode = LaserMode.AUTO

    composeTestRule.setContent {
      ProMusicTheme {
        AjustesYAcercaSheet(
          crossfadeSeconds = 4,
          sleepTimerRemainingSec = null,
          geminiKeyStatus =
            GeminiKeyStatus(
              source = GeminiKeySource.BUILD_CONFIG,
              maskedPreview = "AIza••••1234",
            ),
          onSetCrossfadeSeconds = {},
          onSetSleepTimerMinutes = {},
          onSaveGeminiApiKey = {},
          onClearGeminiApiKey = {},
          laserEnabled = true,
          laserMode = selectedLaserMode,
          laserIntensity = 0.75f,
          laserBassStrobeEnabled = true,
          laserStrobeIntensity = 0.80f,
          laserReactivitySensitivity = 0.70f,
          isPlaying = false,
          onSetLaserMode = { selectedLaserMode = it },
          onDismiss = {},
        )
      }
    }

    // Pausar el reloj automático porque LaserModePreviewCard anima continuamente en la pestaña Láser
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.mainClock.advanceTimeBy(300)

    // 1. Pestaña inicial: Audio
    composeTestRule.onNodeWithTag("settings_tab_audio").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("4s")[0].assertIsDisplayed()

    // 2. Cambiar a pestaña: Láser
    composeTestRule.onNodeWithTag("settings_tab_visuals").performClick()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.onNodeWithTag("settings_laser_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_laser_strobe_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_laser_mode_beams").performClick()
    composeTestRule.mainClock.advanceTimeBy(200)
    assertEquals(LaserMode.BEAMS, selectedLaserMode)

    // 3. Cambiar a pestaña: Acerca (Ficha Técnica Google Play Original)
    composeTestRule.onNodeWithTag("settings_tab_about").performClick()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.onNodeWithTag("developer_spec_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("MyFlow").assertIsDisplayed()
    composeTestRule.onNodeWithTag("developer_linkedin_button").assertIsDisplayed()
  }
}

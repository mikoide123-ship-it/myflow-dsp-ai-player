package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.components.INFINITY_CURVE_SAMPLES
import com.example.ui.components.InfinityCurveLut
import com.example.ui.components.WelcomeOnboardingDialog
import com.example.ui.components.bakeGlassInfinityBitmap
import com.example.ui.theme.ProMusicTheme
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class WelcomeInfinityOnboardingTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `infinity curve lut generates unit normals and bakes glass bitmap safely`() {
    val lut = InfinityCurveLut(INFINITY_CURVE_SAMPLES)
    assertEquals(INFINITY_CURVE_SAMPLES, lut.xNorm.size)
    assertEquals(INFINITY_CURVE_SAMPLES, lut.yNorm.size)
    for (i in 0 until lut.sampleCount) {
      assertTrue(lut.xNorm[i].isFinite())
      assertTrue(lut.yNorm[i].isFinite())
      val nLen = hypot(lut.nx[i], lut.ny[i])
      assertEquals(1.0f, nLen, 0.01f)
    }

    val bitmap = bakeGlassInfinityBitmap(widthPx = 320, heightPx = 200, lut = lut)
    assertNotNull("Expected pre-baked 3D glass infinity bitmap", bitmap)
    assertEquals(320, bitmap!!.width)
    assertEquals(200, bitmap.height)
  }

  @Test
  fun `welcome onboarding renders 3d infinity cover and completes immediately in static mode`() {
    var completed = false

    composeTestRule.setContent {
      ProMusicTheme {
        WelcomeOnboardingDialog(
          onComplete = { completed = true },
          staticVisualMode = true,
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("welcome_onboarding_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("welcome_infinity_3d_stage").assertIsDisplayed()
    composeTestRule.onNodeWithText("BIENVENIDO A").assertIsDisplayed()
    composeTestRule.onNodeWithText("MyFlow").assertIsDisplayed()
    composeTestRule.onNodeWithText("Tu música, en alta precisión.").assertIsDisplayed()
    composeTestRule.onNodeWithText("Audio Pro DSP Zero-GC").assertIsDisplayed()
    composeTestRule.onNodeWithText("Streaming directo con Audius").assertIsDisplayed()
    composeTestRule.onNodeWithText("Viernes AI híbrido").assertIsDisplayed()
    composeTestRule.onNodeWithText("Comenzar").assertIsDisplayed()

    composeTestRule.onNodeWithTag("welcome_onboarding_start_button").performClick()
    composeTestRule.waitForIdle()

    assertTrue("Static mode should complete immediately on tap", completed)
  }

  @Test
  fun `welcome onboarding plays hyper dynamic zoom exit transition before completing`() {
    var completed = false

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      ProMusicTheme {
        WelcomeOnboardingDialog(
          onComplete = { completed = true },
          staticVisualMode = false,
        )
      }
    }

    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(120L)
    ShadowLooper.idleMainLooper()

    composeTestRule.onNodeWithTag("welcome_onboarding_start_button").performClick()
    ShadowLooper.idleMainLooper()
    composeTestRule.mainClock.advanceTimeBy(150L)
    ShadowLooper.idleMainLooper()

    // Durante el primer tramo del zoom hiperdinámico aún no debe haber cerrado
    assertFalse("Dynamic zoom transition should still be animating at 150 ms", completed)

    // Avanzar más allá de 520 ms para finalizar la transición
    repeat(10) {
      composeTestRule.mainClock.advanceTimeBy(60L)
      ShadowLooper.idleMainLooper()
    }

    assertTrue("Dynamic zoom transition should invoke onComplete after ~520 ms", completed)
  }
}

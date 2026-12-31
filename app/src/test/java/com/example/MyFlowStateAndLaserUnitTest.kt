package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.DspPresets
import com.example.data.local.SettingsDataStore
import com.example.model.LaserMode
import com.example.ui.components.LaserAudioReactiveEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pruebas unitarias de lógica crítica para **MyFlow**:
 * - Rangos límite de las 10 bandas del EQ y pre-amp
 * - Aplicación de presets psicoacústicos (incluyendo Flat y Bass Arena)
 * - Persistencia y clamping de preferencias del sistema láser 3D
 * - Comportamiento y asentamiento del motor `LaserAudioReactiveEngine`
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MyFlowStateAndLaserUnitTest {

  private lateinit var store: SettingsDataStore

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    store = SettingsDataStore(context)
  }

  @Test
  fun `updateBandLevel clamps millibels to -1200_1200 and marks manual preset`() = runBlocking {
    store.updateBandLevel(bandIndex = 0, levelMb = 5000)
    store.updateBandLevel(bandIndex = 9, levelMb = -5000)
    store.updateBandLevel(bandIndex = 4, levelMb = 350)

    val settings = store.dspSettings.first()
    assertEquals("manual", settings.activePresetId)
    assertEquals(1200, settings.bandLevelsMb[0])
    assertEquals(350, settings.bandLevelsMb[4])
    assertEquals(-1200, settings.bandLevelsMb[9])
  }

  @Test
  fun `updateBandLevel ignores invalid indices outside 0_9`() = runBlocking {
    val flat = DspPresets.findById(DspPresets.ID_FLAT)!!
    store.applyPresetProfile(flat)

    store.updateBandLevel(bandIndex = -1, levelMb = 600)
    store.updateBandLevel(bandIndex = 10, levelMb = -600)

    val settings = store.dspSettings.first()
    assertEquals(DspPresets.ID_FLAT, settings.activePresetId)
    assertTrue(settings.bandLevelsMb.all { it == 0 })
  }

  @Test
  fun `applyPresetProfile updates all 10 bands bass boost and spatial state`() = runBlocking {
    val bassArena = DspPresets.findById(DspPresets.ID_BASS_ARENA)!!
    store.applyPresetProfile(bassArena)

    val settings = store.dspSettings.first()
    assertEquals(DspPresets.ID_BASS_ARENA, settings.activePresetId)
    assertEquals(bassArena.toEqPreset().bandLevelsMb, settings.bandLevelsMb)
    assertEquals(bassArena.bassBoostEnabled, settings.bassBoostEnabled)
    assertEquals(bassArena.bassBoostStrength, settings.bassBoostStrength)
    assertEquals(bassArena.spatialEnabled, settings.spatialSurroundEnabled)
    assertEquals(bassArena.spatialStrength, settings.spatialStrength)
  }

  @Test
  fun `setPreAmpDb clamps finite values and resets NaN or Infinity to zero`() = runBlocking {
    store.setPreAmpDb(25.0f)
    assertEquals(6.0f, store.dspSettings.first().preAmpDb, 0.001f)

    store.setPreAmpDb(-30.0f)
    assertEquals(-12.0f, store.dspSettings.first().preAmpDb, 0.001f)

    store.setPreAmpDb(Float.NaN)
    assertEquals(0.0f, store.dspSettings.first().preAmpDb, 0.001f)

    store.setPreAmpDb(Float.POSITIVE_INFINITY)
    assertEquals(0.0f, store.dspSettings.first().preAmpDb, 0.001f)
  }

  @Test
  fun `laser preferences update StateFlow cleanly for mode and switches`() = runBlocking {
    store.setLaserEnabled(false)
    store.setLaserMode(LaserMode.BEAMS)
    store.setLaserBassStrobeEnabled(false)

    val settings = store.dspSettings.first()
    assertFalse(settings.laserEnabled)
    assertEquals(LaserMode.BEAMS, settings.laserMode)
    assertFalse(settings.laserBassStrobeEnabled)
  }

  @Test
  fun `laser numeric sliders clamp out-of-bounds and sanitize non-finite inputs`() = runBlocking {
    store.setLaserIntensity(2.5f)
    store.setLaserStrobeIntensity(-0.5f)
    store.setLaserReactivitySensitivity(0.01f)

    val clamped = store.dspSettings.first()
    assertEquals(1.0f, clamped.laserIntensity, 0.001f)
    assertEquals(0.0f, clamped.laserStrobeIntensity, 0.001f)
    assertEquals(0.2f, clamped.laserReactivitySensitivity, 0.001f)

    store.setLaserIntensity(Float.NaN)
    store.setLaserStrobeIntensity(Float.NEGATIVE_INFINITY)
    store.setLaserReactivitySensitivity(Float.NaN)

    val sanitized = store.dspSettings.first()
    assertEquals(0.72f, sanitized.laserIntensity, 0.001f)
    assertEquals(0.75f, sanitized.laserStrobeIntensity, 0.001f)
    assertEquals(0.68f, sanitized.laserReactivitySensitivity, 0.001f)
  }

  @Test
  fun `LaserAudioReactiveEngine triggers bass strobe and settles when paused`() {
    val engine = LaserAudioReactiveEngine()

    // Impulso fuerte de bajos para disparar el detector de onsets
    repeat(12) {
      engine.step(
        rawBass = 0.92f,
        rawMid = 0.55f,
        rawHigh = 0.70f,
        dt = 0.016f,
        isPlaying = true,
        bpm = 128,
        mode = LaserMode.AUTO,
        strobeIntensity = 0.9f,
        reactivitySensitivity = 0.8f,
        presence = 1f,
      )
    }

    assertTrue("Bass level should rise on strong input", engine.bassLevel > 0.3f)
    assertTrue("Strobe envelope should react to bass onset", engine.strobeEnvelope > 0.1f)
    assertFalse("Engine should not be settled while active", engine.isSettled())

    // Simular pausa prolongada hasta convergencia
    repeat(120) {
      engine.step(
        rawBass = 0f,
        rawMid = 0f,
        rawHigh = 0f,
        dt = 0.03f,
        isPlaying = false,
        bpm = 128,
        mode = LaserMode.AUTO,
        strobeIntensity = 0.9f,
        reactivitySensitivity = 0.8f,
        presence = 0f,
      )
    }

    assertTrue("Engine should settle back to idle after pause", engine.isSettled())
  }
}

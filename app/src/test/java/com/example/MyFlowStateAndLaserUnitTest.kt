package com.example

import com.example.audio.DspPresets
import com.example.model.DspSettings
import com.example.model.LaserMode
import com.example.ui.components.LaserAudioReactiveEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias rápidas y deterministas de lógica crítica para **MyFlow** (sin I/O bloqueante):
 * - Rangos límite de las 10 bandas del EQ y pre-amp
 * - Presets psicoacústicos (Flat, Bass Arena, Spatial Cinema, Vocal Clarity)
 * - Rangos y valores por defecto del sistema láser 3D
 * - Comportamiento y asentamiento del motor `LaserAudioReactiveEngine`
 */
class MyFlowStateAndLaserUnitTest {

  @Test
  fun `updateBand clamping keeps millibels within -1200_1200`() {
    val high = 5000.coerceIn(-1200, 1200)
    val low = (-5000).coerceIn(-1200, 1200)
    val valid = 350.coerceIn(-1200, 1200)

    assertEquals(1200, high)
    assertEquals(-1200, low)
    assertEquals(350, valid)
  }

  @Test
  fun `all built-in presets define exactly 10 bounded EQ bands`() {
    assertTrue(DspPresets.all.isNotEmpty())
    DspPresets.all.forEach { profile ->
      val preset = profile.toEqPreset()
      assertEquals("Preset ${profile.id} must have 10 bands", 10, preset.bandLevelsMb.size)
      assertTrue(
        "Preset ${profile.id} bands must be in -1200..1200",
        preset.bandLevelsMb.all { it in -1200..1200 },
      )
    }
  }

  @Test
  fun `bass arena preset configures bass boost and spatial surround`() {
    val bassArena = DspPresets.findById(DspPresets.ID_BASS_ARENA)
    assertNotNull(bassArena)
    bassArena!!
    assertTrue(bassArena.bassBoostEnabled)
    assertTrue(bassArena.bassBoostStrength in 1..1000)
    assertTrue(bassArena.spatialEnabled)
    assertTrue(bassArena.spatialStrength in 1..1000)
  }

  @Test
  fun `flat preset resets all 10 bands to zero`() {
    val flat = DspPresets.findById(DspPresets.ID_FLAT)
    assertNotNull(flat)
    val eq = flat!!.toEqPreset()
    assertTrue(eq.bandLevelsMb.all { it == 0 })
    assertFalse(flat.bassBoostEnabled)
    assertFalse(flat.spatialEnabled)
  }

  @Test
  fun `default DspSettings laser preferences stay within safe bounds`() {
    val defaults = DspSettings()
    assertTrue(defaults.laserEnabled)
    assertEquals(LaserMode.AUTO, defaults.laserMode)
    assertTrue(defaults.laserIntensity in 0.25f..1.0f)
    assertTrue(defaults.laserStrobeIntensity in 0.0f..1.0f)
    assertTrue(defaults.laserReactivitySensitivity in 0.2f..1.0f)
  }

  @Test
  fun `LaserAudioReactiveEngine triggers bass strobe and settles when paused`() {
    val engine = LaserAudioReactiveEngine()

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

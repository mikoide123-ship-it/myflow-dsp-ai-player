package com.example

import com.example.data.ai.GeminiDiagnostics
import com.example.data.ai.GeminiModels
import com.example.model.DspSettings
import com.example.model.SpatialMode
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.VIERNES_EXTENDED_LATENCY_THRESHOLD_MS
import com.example.ui.components.ViernesLatencyPhase
import com.example.ui.components.buildContextualViernesChips
import com.example.ui.components.resolveViernesLatencyVisualSpec
import com.example.ui.components.sanitizeViernesErrorMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViernesOverlayUxTest {

  @Test
  fun `latency masking adapts cadence and opacity across primary extended and fallback states`() {
    val idleSpec =
      resolveViernesLatencyVisualSpec(
        isProcessing = false,
        elapsedMs = 0L,
        diagnostics = GeminiDiagnostics(activeModel = GeminiModels.HYDROGEN),
      )
    assertEquals(ViernesLatencyPhase.IDLE, idleSpec.phase)

    val fastSpec =
      resolveViernesLatencyVisualSpec(
        isProcessing = true,
        elapsedMs = 450L,
        diagnostics = GeminiDiagnostics(activeModel = GeminiModels.HYDROGEN, usedFallback = false),
      )
    assertEquals(ViernesLatencyPhase.FAST_PRIMARY, fastSpec.phase)
    assertTrue(fastSpec.modelBadge.contains("Hydrogen"))

    val extendedSpec =
      resolveViernesLatencyVisualSpec(
        isProcessing = true,
        elapsedMs = VIERNES_EXTENDED_LATENCY_THRESHOLD_MS + 300L,
        diagnostics = GeminiDiagnostics(activeModel = GeminiModels.HYDROGEN, usedFallback = false),
      )
    assertEquals(ViernesLatencyPhase.EXTENDED_THINKING, extendedSpec.phase)
    assertTrue(extendedSpec.wavePeriodMs > fastSpec.wavePeriodMs)
    assertTrue(extendedSpec.waveAlpha < fastSpec.waveAlpha)

    val fallbackSpec =
      resolveViernesLatencyVisualSpec(
        isProcessing = true,
        elapsedMs = 2_800L,
        diagnostics = GeminiDiagnostics(activeModel = GeminiModels.FLASH_LITE, usedFallback = true),
      )
    assertEquals(ViernesLatencyPhase.FALLBACK_ACTIVE, fallbackSpec.phase)
    assertTrue(fallbackSpec.modelBadge.contains("Flash-Lite"))
    assertTrue(fallbackSpec.wavePeriodMs > extendedSpec.wavePeriodMs)
    assertTrue(fallbackSpec.waveAlpha < extendedSpec.waveAlpha)
  }

  @Test
  fun `contextual action chips adapt dynamically to track and equalizer state`() {
    val sampleTrack =
      Track(
        id = "track_1",
        title = "Brisa Nocturna",
        artist = "MyFlow Duo",
        album = "Obsidian",
        durationMs = 210_000L,
        uri = "content://media/1",
        genre = "Salsa",
        source = TrackSource.LOCAL,
      )

    // 1. Bass bajo -> sugiere "Ajustar EQ para bajos" + "Siguiente vibe similar" + "Explicar este preset"
    val lowBassChips =
      buildContextualViernesChips(
        currentTrack = sampleTrack,
        dspSettings =
          DspSettings(
            activePresetId = "flat",
            bassBoostEnabled = false,
            bassBoostStrength = 100,
            spatialMode = SpatialMode.THX,
          ),
      )
    assertEquals(3, lowBassChips.size)
    assertEquals("Ajustar EQ para bajos", lowBassChips[0].label)
    assertTrue(lowBassChips[0].prompt.contains("Salsa"))
    assertEquals("Siguiente vibe similar", lowBassChips[1].label)
    assertTrue(lowBassChips[1].prompt.contains("Brisa Nocturna"))
    assertEquals("Explicar este preset", lowBassChips[2].label)
    assertTrue(lowBassChips[2].prompt.contains("THX"))

    // 2. Bass ya alto y EQ esculpido -> sugiere pulir voces y detalle
    val sculptedChips =
      buildContextualViernesChips(
        currentTrack = sampleTrack,
        dspSettings =
          DspSettings(
            activePresetId = "bass_arena",
            bandLevelsMb = listOf(600, 400, 200, 0, 0, 100, 200, 200, 100, 100),
            bassBoostEnabled = true,
            bassBoostStrength = 750,
            spatialMode = SpatialMode.LIVE_AUDITORIUM,
          ),
      )
    assertEquals(3, sculptedChips.size)
    assertEquals("Pulir voces y detalle", sculptedChips[0].label)
    assertTrue(sculptedChips[2].prompt.contains("Auditorio en Vivo"))
  }

  @Test
  fun `error sanitizer hides raw http codes and stack details`() {
    val msg503 = sanitizeViernesErrorMessage("HTTP 503 Service Unavailable from upstream")!!
    assertFalse(msg503.contains("503"))
    assertTrue(msg503.contains("demanda", ignoreCase = true))

    val msgTimeout = sanitizeViernesErrorMessage("SocketTimeoutException: timed out after 5500ms")!!
    assertFalse(msgTimeout.contains("SocketTimeoutException"))
    assertTrue(msgTimeout.contains("tardó", ignoreCase = true))
  }
}

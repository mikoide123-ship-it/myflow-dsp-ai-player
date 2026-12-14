package com.example

import android.app.Application
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioSessionBindingState
import com.example.audio.AudioSessionEffectBridge
import com.example.audio.DspController
import com.example.audio.DspPresets
import com.example.audio.ImmersiveDspAudioProcessor
import com.example.data.local.SettingsDataStore
import com.example.model.DspSettings
import com.example.ui.ProMusicViewModel
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DspEngineAndPresetsTest {

  private class FakeAudioSessionEffectBridge(
    private val simulateNativeAttach: Boolean = true,
  ) : AudioSessionEffectBridge {
    private val _bindingState = MutableStateFlow(AudioSessionBindingState())
    override val bindingState: StateFlow<AudioSessionBindingState> = _bindingState.asStateFlow()

    val boundSessionHistory = mutableListOf<Int>()
    var releaseCount = 0
    var applyCount = 0
    var lastSettings: DspSettings? = null

    override fun bindToSession(audioSessionId: Int, settings: DspSettings) {
      boundSessionHistory.add(audioSessionId)
      _bindingState.value =
        AudioSessionBindingState(
          audioSessionId = audioSessionId,
          isBound = audioSessionId > 0,
          nativeBassBoostAttached = simulateNativeAttach && audioSessionId > 0,
          nativeVirtualizerAttached = simulateNativeAttach && audioSessionId > 0,
        )
      applySettings(settings)
    }

    override fun applySettings(settings: DspSettings) {
      applyCount++
      lastSettings = settings
      val masterOn = settings.dspEnabled
      val bassOn = masterOn && settings.bassBoostEnabled && settings.bassBoostStrength > 0
      val virtOn = masterOn && settings.virtualizerEnabled && settings.virtualizerStrength > 0
      _bindingState.value =
        _bindingState.value.copy(
          lastAppliedDspEnabled = masterOn,
          lastAppliedBassEnabled = bassOn,
          lastAppliedBassStrength =
            if (bassOn) settings.bassBoostStrength.coerceIn(0, 1000).toShort() else 0,
          lastAppliedVirtualizerEnabled = virtOn,
          lastAppliedVirtualizerStrength =
            if (virtOn) settings.virtualizerStrength.coerceIn(0, 1000).toShort() else 0,
        )
    }

    override fun release() {
      releaseCount++
      _bindingState.value = AudioSessionBindingState()
    }
  }

  @Test
  fun `ten band equalizer center frequencies and labels match required 31Hz to 16kHz spec`() {
    val expectedHz =
      doubleArrayOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    assertEquals(10, ImmersiveDspAudioProcessor.EQ_FREQUENCIES_HZ.size)
    for (i in expectedHz.indices) {
      assertEquals(expectedHz[i], ImmersiveDspAudioProcessor.EQ_FREQUENCIES_HZ[i], 0.001)
    }

    val expectedLabels =
      listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
    assertEquals(expectedLabels, DspPresets.bandLabelsWithUnit)
  }

  @Test
  fun `zero gc processor reuses output buffer across steady state blocks with bounded finite output`() {
    val processor = ImmersiveDspAudioProcessor()
    val format = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
    processor.configure(format)
    processor.flush()

    val cinema = DspPresets.findById(DspPresets.ID_SPATIAL_CINEMA)!!
    processor.setEqBandGainsDb(cinema.bandGainsDb.toFloatArray())
    processor.setSpatialAndBassParams(
      bassBoostAmount = cinema.bassBoostAmount,
      spatialEnabled = cinema.spatialEnabled,
      spatialWidth = cinema.spatialWidth,
      crossfeedAmount = cinema.crossfeedAmount,
      airExtraDb = cinema.airExtraDb,
      bassBoostEnabled = cinema.bassBoostEnabled,
    )

    val frames = 1024
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())

    var firstOutputRef: ByteBuffer? = null
    for (block in 0 until 60) {
      input.clear()
      for (i in 0 until frames) {
        val sampleIndex = block * frames + i
        val l = (0.35 * sin(2.0 * PI * 125.0 * sampleIndex / 48_000.0)).toFloat()
        val r = (0.35 * sin(2.0 * PI * 2_000.0 * sampleIndex / 48_000.0)).toFloat()
        input.putFloat(l)
        input.putFloat(r)
      }
      input.flip()

      processor.queueInput(input)
      val output = processor.output
      if (firstOutputRef == null) {
        firstOutputRef = output
      } else {
        // BaseAudioProcessor debe reutilizar exactamente el mismo ByteBuffer directo en estado estacionario
        assertSame("Expected Zero-GC reuse of direct output ByteBuffer", firstOutputRef, output)
      }
      assertEquals(frames * 8, output.remaining())
      while (output.remaining() >= 4) {
        val s = output.float
        assertTrue("Sample must be finite", s.isFinite())
        assertTrue("Sample must stay strictly below clipping ceiling", abs(s) < 1.0f)
      }
    }
    assertTrue(processor.telemetryBlockCounter >= 25L)
  }

  @Test
  fun `master dsp eq and bass boost toggles bypass audio cleanly while preserving configured curve`() {
    val sr = 48_000
    val frames = 4096
    val processor = ImmersiveDspAudioProcessor()
    processor.configure(AudioFormat(sr, 2, C.ENCODING_PCM_FLOAT))
    processor.flush()
    processor.setPreAmpParams(preAmpDb = 0.0f, autoPreAmpEnabled = false)
    processor.setSpatialAndBassParams(
      bassBoostAmount = 0.0f,
      spatialEnabled = false,
      spatialWidth = 0.0f,
      bassBoostEnabled = false,
    )

    // Impulsar 1 kHz a +9 dB y verificar incremento de energía
    processor.setEqBandGainDb(5, 9.0f)
    val boostedRms = measureSineRms(processor, sr, 1000.0, 0.15f, frames)

    // Apagar EQ sin borrar el target guardado
    processor.setEqEnabled(false)
    val eqBypassedRms = measureSineRms(processor, sr, 1000.0, 0.15f, frames)
    val storedGains = FloatArray(10)
    processor.copyTargetBandGainsDb(storedGains)
    assertEquals(9.0f, storedGains[5], 0.001f)
    assertFalse(processor.isEqEnabled)
    assertTrue(
      "EQ active RMS ($boostedRms) must be substantially greater than EQ bypassed RMS ($eqBypassedRms)",
      boostedRms > eqBypassedRms * 1.8f,
    )

    // Volver a activar EQ y luego probar Master DSP bypass completo
    processor.setEqEnabled(true)
    val reEnabledRms = measureSineRms(processor, sr, 1000.0, 0.15f, frames)
    assertTrue(reEnabledRms > eqBypassedRms * 1.8f)

    processor.setDspEnabled(false)
    val masterBypassedRms = measureSineRms(processor, sr, 1000.0, 0.15f, frames)
    assertFalse(processor.isDspEnabled)
    assertEquals(0.15f / sqrt(2f), masterBypassedRms, 0.015f)
  }

  @Test
  fun `bass boost increases 60Hz energy and virtualizer widens stereo separation`() {
    val sr = 48_000
    val frames = 4096
    val processor = ImmersiveDspAudioProcessor()
    processor.configure(AudioFormat(sr, 2, C.ENCODING_PCM_FLOAT))
    processor.flush()
    processor.setPreAmpParams(preAmpDb = 0.0f, autoPreAmpEnabled = false)

    // Bass Boost desactivado vs activado en 60 Hz
    processor.setSpatialAndBassParams(
      bassBoostAmount = 0.85f,
      spatialEnabled = false,
      spatialWidth = 0.0f,
      bassBoostEnabled = false,
    )
    val bassOffRms = measureSineRms(processor, sr, 60.0, 0.15f, frames)

    processor.setBassBoostEnabled(true)
    val bassOnRms = measureSineRms(processor, sr, 60.0, 0.15f, frames)
    assertTrue(
      "Bass Boost enabled ($bassOnRms) must boost 60Hz energy over disabled ($bassOffRms)",
      bassOnRms > bassOffRms * 1.35f,
    )

    // Virtualizer / THX 360° aumenta energía Side (L - R) en 2 kHz
    processor.setBassBoostEnabled(false)
    processor.setSpatialAndBassParams(
      bassBoostAmount = 0.0f,
      spatialEnabled = false,
      spatialWidth = 0.0f,
      bassBoostEnabled = false,
    )
    val sideOff = measureStereoSideRms(processor, sr, 2000.0, frames)

    processor.setSpatialAndBassParams(
      bassBoostAmount = 0.0f,
      spatialEnabled = true,
      spatialWidth = 0.90f,
      bassBoostEnabled = false,
    )
    val sideOn = measureStereoSideRms(processor, sr, 2000.0, frames)
    assertTrue(
      "Virtualizer enabled ($sideOn) should widen stereo side energy over off ($sideOff)",
      sideOn > sideOff * 1.15f,
    )
  }

  @Test
  fun `thx 360 presets include Spatial Cinema Bass Arena Vocal Clarity and Flat with valid curves`() {
    val flat = DspPresets.findById(DspPresets.ID_FLAT)
    val cinema = DspPresets.findById(DspPresets.ID_SPATIAL_CINEMA)
    val arena = DspPresets.findById(DspPresets.ID_BASS_ARENA)
    val vocal = DspPresets.findById(DspPresets.ID_VOCAL_CLARITY)

    assertNotNull(flat)
    assertNotNull(cinema)
    assertNotNull(arena)
    assertNotNull(vocal)

    assertEquals("Flat", flat!!.name)
    assertFalse(flat.isThx360Profile)
    assertTrue(flat.bandGainsDb.all { it == 0f })
    assertFalse(flat.spatialEnabled)
    assertFalse(flat.bassBoostEnabled)

    assertEquals("Spatial Cinema", cinema!!.name)
    assertTrue(cinema.isThx360Profile)
    assertTrue(cinema.spatialEnabled)
    assertEquals(10, cinema.bandGainsDb.size)

    assertEquals("Bass Arena", arena!!.name)
    assertTrue(arena.isThx360Profile)
    assertTrue(arena.bassBoostEnabled)
    assertTrue(arena.bassBoostStrength >= 700)
    assertTrue(arena.bandGainsDb[0] >= 5.0f)

    assertEquals("Vocal Clarity", vocal!!.name)
    assertTrue(vocal.isThx360Profile)
    assertTrue(vocal.spatialEnabled)
    assertTrue(vocal.bandGainsDb[5] >= 3.5f) // 1 kHz presence peak
  }

  @Test
  fun `settings datastore persists thx 360 preset band levels and quick switches`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SettingsDataStore(context)

    val bassArena = DspPresets.findById(DspPresets.ID_BASS_ARENA)!!
    store.applyPresetProfile(bassArena)

    val loadedPreset = store.dspSettings.first()
    assertEquals(DspPresets.ID_BASS_ARENA, loadedPreset.activePresetId)
    assertTrue(loadedPreset.dspEnabled)
    assertTrue(loadedPreset.eqEnabled)
    assertTrue(loadedPreset.bassBoostEnabled)
    assertEquals(bassArena.bassBoostStrength, loadedPreset.bassBoostStrength)
    assertEquals(bassArena.spatialEnabled, loadedPreset.spatialSurroundEnabled)
    assertEquals(bassArena.spatialStrength, loadedPreset.spatialStrength)
    assertEquals(bassArena.toEqPreset().bandLevelsMb, loadedPreset.bandLevelsMb)

    store.updateBandLevel(3, 450)
    store.setBassBoostEnabled(false)
    store.setEqEnabled(false)
    store.setDspEnabled(false)

    val reloaded = store.dspSettings.first()
    assertEquals("manual", reloaded.activePresetId)
    assertEquals(450, reloaded.bandLevelsMb[3])
    assertFalse(reloaded.bassBoostEnabled)
    assertFalse(reloaded.eqEnabled)
    assertFalse(reloaded.dspEnabled)

    // Restore clean defaults
    store.applyPresetProfile(DspPresets.findById(DspPresets.ID_FLAT)!!)
  }

  @Test
  fun `dsp controller binds rebinds and releases session effects for active audioSessionId`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val fakeBridge = FakeAudioSessionEffectBridge(simulateNativeAttach = true)
    val controller = DspController.createForTesting(context, fakeBridge)

    val cinema = DspPresets.findById(DspPresets.ID_SPATIAL_CINEMA)!!
    controller.applyPresetProfile(cinema)
    controller.updateAudioSessionId(77)

    assertEquals(77, controller.audioSessionId.value)
    assertEquals(77, controller.telemetry.value.activeAudioSessionId)
    assertTrue(controller.telemetry.value.isSessionBound)
    assertTrue(controller.sessionBindingState.value.isBound)
    assertEquals(77, controller.sessionBindingState.value.audioSessionId)
    assertEquals(listOf(77), fakeBridge.boundSessionHistory)
    assertTrue(controller.sessionBindingState.value.lastAppliedBassEnabled)
    assertTrue(controller.sessionBindingState.value.lastAppliedVirtualizerEnabled)
    assertEquals(
      cinema.bassBoostStrength.toShort(),
      controller.sessionBindingState.value.lastAppliedBassStrength,
    )

    // Desactivar Master DSP debe deshabilitar efectos nativos de la sesión inmediatamente
    controller.setDspEnabled(false)
    assertFalse(controller.sessionBindingState.value.lastAppliedDspEnabled)
    assertFalse(controller.sessionBindingState.value.lastAppliedBassEnabled)
    assertFalse(controller.sessionBindingState.value.lastAppliedVirtualizerEnabled)

    // Cambiar a una nueva sesión re-acopla al nuevo audioSessionId
    controller.setDspEnabled(true)
    controller.updateAudioSessionId(128)
    assertEquals(128, controller.audioSessionId.value)
    assertEquals(128, controller.sessionBindingState.value.audioSessionId)
    assertEquals(listOf(77, 128), fakeBridge.boundSessionHistory)

    // Liberar al recibir AUDIO_SESSION_ID_UNSET / 0
    controller.updateAudioSessionId(C.AUDIO_SESSION_ID_UNSET)
    assertEquals(0, controller.audioSessionId.value)
    assertFalse(controller.telemetry.value.isSessionBound)
    assertFalse(controller.sessionBindingState.value.isBound)
    assertTrue(fakeBridge.releaseCount >= 1)
  }

  @Test
  fun `pro music viewmodel binds audioSessionId and applies thx 360 presets with persistence`() =
    runBlocking {
      val app = ApplicationProvider.getApplicationContext<Application>()
      val dspController = DspController.getInstance(app)
      val viewModel = ProMusicViewModel(app)

      viewModel.bindAudioSessionId(512)
      assertEquals(512, viewModel.activeAudioSessionId.value)
      assertEquals(512, dspController.audioSessionId.value)
      assertTrue(viewModel.dspSessionBinding.value.isBound)

      val vocalClarity = DspPresets.findById(DspPresets.ID_VOCAL_CLARITY)!!
      viewModel.selectEqPreset(vocalClarity.toEqPreset())
      assertEquals(DspPresets.ID_VOCAL_CLARITY, dspController.activeSettings.value.activePresetId)
      assertTrue(dspController.activeSettings.value.spatialSurroundEnabled)
      assertEquals(
        vocalClarity.toEqPreset().bandLevelsMb,
        dspController.activeSettings.value.bandLevelsMb,
      )

      viewModel.setBassBoostEnabled(true)
      viewModel.setBassBoost(600)
      assertEquals(600, dspController.activeSettings.value.bassBoostStrength)
      assertTrue(dspController.activeSettings.value.bassBoostEnabled)

      viewModel.resetEqToFlat()
      assertEquals(DspPresets.ID_FLAT, dspController.activeSettings.value.activePresetId)
      assertTrue(dspController.activeSettings.value.bandLevelsMb.all { it == 0 })

      viewModel.bindAudioSessionId(0)
      assertEquals(0, viewModel.activeAudioSessionId.value)
    }

  private fun measureSineRms(
    processor: ImmersiveDspAudioProcessor,
    sampleRate: Int,
    freqHz: Double,
    amplitude: Float,
    frames: Int,
  ): Float {
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    // Dos bloques: el primero permite estabilizar la rampa de 12 ms y el segundo mide estado estacionario
    var sumSq = 0.0
    var measured = 0
    for (pass in 0 until 2) {
      input.clear()
      for (i in 0 until frames) {
        val n = pass * frames + i
        val s = (amplitude * sin(2.0 * PI * freqHz * n / sampleRate.toDouble())).toFloat()
        input.putFloat(s)
        input.putFloat(s)
      }
      input.flip()
      processor.queueInput(input)
      val out = processor.output
      while (out.remaining() >= 8) {
        val l = out.float
        out.float
        if (pass == 1) {
          sumSq += (l * l).toDouble()
          measured++
        }
      }
    }
    return sqrt(sumSq / measured.coerceAtLeast(1)).toFloat()
  }

  private fun measureStereoSideRms(
    processor: ImmersiveDspAudioProcessor,
    sampleRate: Int,
    freqHz: Double,
    frames: Int,
  ): Float {
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    var sumSideSq = 0.0
    var measured = 0
    for (pass in 0 until 2) {
      input.clear()
      for (i in 0 until frames) {
        val n = pass * frames + i
        val l = (0.30 * sin(2.0 * PI * freqHz * n / sampleRate.toDouble())).toFloat()
        val r = (0.10 * sin(2.0 * PI * freqHz * n / sampleRate.toDouble())).toFloat()
        input.putFloat(l)
        input.putFloat(r)
      }
      input.flip()
      processor.queueInput(input)
      val out = processor.output
      while (out.remaining() >= 8) {
        val l = out.float
        val r = out.float
        if (pass == 1) {
          val side = (l - r) * 0.5f
          sumSideSq += (side * side).toDouble()
          measured++
        }
      }
    }
    return sqrt(sumSideSq / measured.coerceAtLeast(1)).toFloat()
  }
}

package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.test.core.app.ApplicationProvider
import com.example.audio.FloatingBubbleOverlayController
import com.example.audio.ImmersiveDspAudioProcessor
import com.example.data.local.SettingsDataStore
import com.example.model.AudioOutputCategory
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspSettings
import com.example.model.SpatialMode
import com.example.ui.components.HorizontalSwipeAction
import com.example.ui.components.VOLUME_HOLD_DELAY_MS
import com.example.ui.components.VerticalSwipeAction
import com.example.ui.components.computeTargetVolumeIndex
import com.example.ui.components.resolveHorizontalSwipeAction
import com.example.ui.components.resolveVerticalSwipeAction
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DspModesAndGesturesTest {

  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun `all four spatial modes process audio zero gc with distinct acoustic signatures`() {
    val sr = 48_000
    val frames = 4096

    val sideEnergies = mutableMapOf<SpatialMode, Float>()
    val tailEnergies = mutableMapOf<SpatialMode, Float>()

    for (mode in SpatialMode.entries) {
      val processor = ImmersiveDspAudioProcessor()
      processor.configure(AudioFormat(sr, 2, C.ENCODING_PCM_FLOAT))
      processor.flush()
      processor.setPreAmpParams(preAmpDb = 0.0f, autoPreAmpEnabled = false)
      processor.setSpatialMode(mode)
      processor.setSpatialAndBassParams(
        bassBoostAmount = 0.0f,
        spatialEnabled = true,
        spatialWidth = 0.90f,
        crossfeedAmount = 0.11f,
        bassBoostEnabled = false,
      )
      assertEquals(mode, processor.activeSpatialMode)

      // 1. Medir energía Side (L - R) en estado estacionario y confirmar reutilización de ByteBuffer Zero-GC
      val (sideRms, reusedBuffer) = measureStereoSideAndZeroGcReuse(processor, sr, 2_000.0, frames)
      assertTrue("Expected Zero-GC direct buffer reuse for mode $mode", reusedBuffer)
      assertTrue("Side RMS must be finite and positive for mode $mode", sideRms.isFinite() && sideRms > 0.02f)
      sideEnergies[mode] = sideRms

      // 2. Medir cola de reflexiones (20 ms a 58 ms tras un impulso)
      processor.flush()
      val tailRms = measureHallTailRms(processor, sr)
      assertTrue("Tail RMS must be finite for mode $mode", tailRms.isFinite())
      tailEnergies[mode] = tailRms
    }

    // 360° debe abrir la imagen estéreo Side más que 3D (que prioriza crossfeed binaural cercano)
    val side3d = sideEnergies.getValue(SpatialMode.MODE_3D)
    val side360 = sideEnergies.getValue(SpatialMode.MODE_360)
    val sideThx = sideEnergies.getValue(SpatialMode.THX)
    assertTrue("Expected 360° side energy ($side360) > THX ($sideThx)", side360 > sideThx * 1.05f)
    assertTrue("Expected THX side energy ($sideThx) > 3D ($side3d)", sideThx > side3d * 1.02f)

    // Auditorio en Vivo debe producir mayor cola de reflexiones de sala (20..58 ms) que 3D
    val tail3d = tailEnergies.getValue(SpatialMode.MODE_3D)
    val tailAuditorium = tailEnergies.getValue(SpatialMode.LIVE_AUDITORIUM)
    assertTrue(
      "Expected Auditorio en Vivo reflection tail ($tailAuditorium) > 3D ($tail3d)",
      tailAuditorium > tail3d * 1.4f,
    )
  }

  @Test
  fun `soft knee true peak limiter enforces -1dBFS threshold -0_3dBFS ceiling and timing spec`() {
    // Verificar constantes exactas del contrato DSP
    val thresholdDb = 20.0 * log10(ImmersiveDspAudioProcessor.LIMITER_THRESHOLD_LINEAR.toDouble())
    val ceilingDb = 20.0 * log10(ImmersiveDspAudioProcessor.LIMITER_CEILING_LINEAR.toDouble())
    assertEquals(-1.0, thresholdDb, 0.02)
    assertEquals(-0.3, ceilingDb, 0.02)
    assertEquals(0.0015, ImmersiveDspAudioProcessor.LIMITER_ATTACK_SEC, 0.0001)
    assertEquals(0.060, ImmersiveDspAudioProcessor.LIMITER_RELEASE_SEC, 0.001)

    val sr = 48_000
    val frames = 2048
    val processor = ImmersiveDspAudioProcessor()
    processor.configure(AudioFormat(sr, 2, C.ENCODING_PCM_FLOAT))
    processor.flush()
    processor.setSpatialAndBassParams(
      bassBoostAmount = 0.0f,
      spatialEnabled = false,
      spatialWidth = 0.0f,
      bassBoostEnabled = false,
    )

    // 1. Señal moderada por debajo de -1.0 dBFS debe pasar sin limitación
    processor.setPreAmpParams(preAmpDb = 0.0f, autoPreAmpEnabled = false)
    val quietPeak = processToneAndMeasureMaxPeak(processor, sr, 1000.0, 0.25f, frames, passes = 2)
    val quietTelemetry = processor.readTelemetrySnapshot()
    assertTrue("Quiet peak ($quietPeak) should remain near 0.25", quietPeak in 0.20f..0.30f)
    assertFalse("Limiter should not engage below -1.0 dBFS", quietTelemetry.isLimiterActive)
    assertEquals(0.0f, quietTelemetry.gainReductionDb, 0.01f)

    // 2. Señal muy caliente (+6 dB Pre-Amp + amplitud 1.8f) debe quedar estrictamente <= -0.3 dBFS
    processor.setPreAmpParams(preAmpDb = 6.0f, autoPreAmpEnabled = false)
    val hotPeak = processToneAndMeasureMaxPeak(processor, sr, 1000.0, 1.8f, frames, passes = 4)
    val hotTelemetry = processor.readTelemetrySnapshot()
    assertTrue(
      "Output peak ($hotPeak) must never exceed -0.3 dBFS ceiling (${ImmersiveDspAudioProcessor.LIMITER_CEILING_LINEAR})",
      hotPeak <= ImmersiveDspAudioProcessor.LIMITER_CEILING_LINEAR + 0.0002f,
    )
    assertTrue("Limiter must engage on hot signal", hotTelemetry.isLimiterActive)
    assertTrue(
      "Limiter gain reduction (${hotTelemetry.gainReductionDb} dB) must be > 0.5 dB",
      hotTelemetry.gainReductionDb > 0.5f,
    )
  }

  @Test
  fun `horizontal swipe inversion vertical swipe and volume drag helpers follow contract`() {
    // Normal: izquierda -> siguiente, derecha -> anterior
    assertEquals(
      HorizontalSwipeAction.NEXT_TRACK,
      resolveHorizontalSwipeAction(deltaX = -120f, invertHorizontalSwipe = false),
    )
    assertEquals(
      HorizontalSwipeAction.PREVIOUS_TRACK,
      resolveHorizontalSwipeAction(deltaX = 120f, invertHorizontalSwipe = false),
    )

    // Invertido: izquierda -> anterior, derecha -> siguiente
    assertEquals(
      HorizontalSwipeAction.PREVIOUS_TRACK,
      resolveHorizontalSwipeAction(deltaX = -120f, invertHorizontalSwipe = true),
    )
    assertEquals(
      HorizontalSwipeAction.NEXT_TRACK,
      resolveHorizontalSwipeAction(deltaX = 120f, invertHorizontalSwipe = true),
    )

    // Zona muerta por debajo del umbral no dispara acción
    assertNull(resolveHorizontalSwipeAction(deltaX = 35f, invertHorizontalSwipe = false))
    assertNull(resolveHorizontalSwipeAction(deltaX = -40f, invertHorizontalSwipe = true))

    // Gestos verticales: arriba -> Cola, abajo -> Playlists / Biblioteca
    assertEquals(VerticalSwipeAction.OPEN_QUEUE, resolveVerticalSwipeAction(deltaY = -110f))
    assertEquals(
      VerticalSwipeAction.OPEN_LIBRARY_PLAYLISTS,
      resolveVerticalSwipeAction(deltaY = 110f),
    )
    assertNull(resolveVerticalSwipeAction(deltaY = 20f))

    // Hold de volumen ~220 ms y cálculo de nivel discreto acotado
    assertEquals(220L, VOLUME_HOLD_DELAY_MS)
    val raised = computeTargetVolumeIndex(startVolume = 7, maxVolume = 15, cumulativeDragY = -140f, fullRangePx = 300f)
    val lowered = computeTargetVolumeIndex(startVolume = 7, maxVolume = 15, cumulativeDragY = 140f, fullRangePx = 300f)
    assertTrue("Upward drag must raise volume ($raised > 7)", raised > 7)
    assertTrue("Downward drag must lower volume ($lowered < 7)", lowered < 7)
    assertEquals(15, computeTargetVolumeIndex(startVolume = 12, maxVolume = 15, cumulativeDragY = -900f, fullRangePx = 300f))
    assertEquals(0, computeTargetVolumeIndex(startVolume = 3, maxVolume = 15, cumulativeDragY = 900f, fullRangePx = 300f))
  }

  @Test
  fun `floating bubble gating enforces permission and low power idle opacity range`() {
    assertFalse(FloatingBubbleOverlayController.canShowFloatingBubble(enabled = false, hasOverlayPermission = true, hasActiveMedia = true))
    assertFalse(FloatingBubbleOverlayController.canShowFloatingBubble(enabled = true, hasOverlayPermission = false, hasActiveMedia = true))
    assertFalse(FloatingBubbleOverlayController.canShowFloatingBubble(enabled = true, hasOverlayPermission = true, hasActiveMedia = false))
    assertTrue(FloatingBubbleOverlayController.canShowFloatingBubble(enabled = true, hasOverlayPermission = true, hasActiveMedia = true))

    assertTrue(
      "Idle opacity (${FloatingBubbleOverlayController.IDLE_OPACITY}) must stay within 25%..30%",
      FloatingBubbleOverlayController.IDLE_OPACITY in 0.25f..0.30f,
    )
  }

  @Test
  fun `datastore persists spatial mode per audio output device and gesture bubble toggles`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(tempFolder.newFolder("dsp_modes_ds"), "test.preferences_pb") },
        )
      val store = SettingsDataStore(context, dataStore)

      // Valores por defecto
      assertFalse(store.invertHorizontalSwipe.first())
      assertFalse(store.floatingBubbleEnabled.first())
      assertEquals(SpatialMode.THX, store.dspSettings.first().spatialMode)

      // Persistir toggles de gestos y burbuja flotante
      store.setInvertHorizontalSwipe(true)
      store.setFloatingBubbleEnabled(true)
      assertTrue(store.invertHorizontalSwipe.first())
      assertTrue(store.floatingBubbleEnabled.first())

      // Persistir y recargar perfiles DSP distintos por dispositivo de salida
      val btDevice =
        AudioOutputDeviceInfo(
          category = AudioOutputCategory.BLUETOOTH,
          deviceName = "Sony WH-1000XM5",
          profileKey = "bt_sony_xm5",
        )
      val usbDevice =
        AudioOutputDeviceInfo(
          category = AudioOutputCategory.USB,
          deviceName = "DAC USB-C Hi-Res",
          profileKey = "usb_dac_hires",
        )

      val btSettings =
        DspSettings(
          preAmpDb = -2.0f,
          spatialSurroundEnabled = true,
          spatialStrength = 800,
          spatialMode = SpatialMode.LIVE_AUDITORIUM,
        )
      val usbSettings =
        DspSettings(
          preAmpDb = 1.5f,
          spatialSurroundEnabled = true,
          spatialStrength = 550,
          spatialMode = SpatialMode.MODE_3D,
        )

      store.saveDeviceAcousticProfile(btDevice, btSettings)
      store.saveDeviceAcousticProfile(usbDevice, usbSettings)

      val loadedBt = store.loadDeviceAcousticProfile(btDevice)
      assertNotNull(loadedBt)
      store.applyDeviceAcousticProfile(loadedBt!!)
      assertEquals(SpatialMode.LIVE_AUDITORIUM, store.dspSettings.first().spatialMode)
      assertEquals(-2.0f, store.dspSettings.first().preAmpDb, 0.01f)

      val loadedUsb = store.loadDeviceAcousticProfile(usbDevice)
      assertNotNull(loadedUsb)
      store.applyDeviceAcousticProfile(loadedUsb!!)
      assertEquals(SpatialMode.MODE_3D, store.dspSettings.first().spatialMode)
      assertEquals(1.5f, store.dspSettings.first().preAmpDb, 0.01f)
    } finally {
      scope.cancel()
    }
  }

  private fun measureStereoSideAndZeroGcReuse(
    processor: ImmersiveDspAudioProcessor,
    sampleRate: Int,
    freqHz: Double,
    frames: Int,
  ): Pair<Float, Boolean> {
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    var sumSideSq = 0.0
    var measured = 0
    var firstOut: ByteBuffer? = null
    var reused = true
    for (pass in 0 until 3) {
      input.clear()
      for (i in 0 until frames) {
        val n = pass * frames + i
        val l = (0.32 * sin(2.0 * PI * freqHz * n / sampleRate.toDouble())).toFloat()
        val r = (0.08 * sin(2.0 * PI * freqHz * n / sampleRate.toDouble())).toFloat()
        input.putFloat(l)
        input.putFloat(r)
      }
      input.flip()
      processor.queueInput(input)
      val out = processor.output
      if (firstOut == null) {
        firstOut = out
      } else if (firstOut !== out) {
        reused = false
      }
      while (out.remaining() >= 8) {
        val l = out.float
        val r = out.float
        assertTrue(l.isFinite() && r.isFinite())
        assertTrue(abs(l) <= ImmersiveDspAudioProcessor.LIMITER_CEILING_LINEAR + 0.0002f)
        assertTrue(abs(r) <= ImmersiveDspAudioProcessor.LIMITER_CEILING_LINEAR + 0.0002f)
        if (pass == 2) {
          val side = (l - r) * 0.5f
          sumSideSq += (side * side).toDouble()
          measured++
        }
      }
    }
    return sqrt(sumSideSq / measured.coerceAtLeast(1)).toFloat() to reused
  }

  private fun measureHallTailRms(
    processor: ImmersiveDspAudioProcessor,
    sampleRate: Int,
  ): Float {
    // 65 ms de ventana total tras un breve burst estéreo de 2 ms
    val totalFrames = (sampleRate * 0.065).toInt()
    val burstFrames = (sampleRate * 0.002).toInt()
    val tailStartFrame = (sampleRate * 0.020).toInt()
    val input = ByteBuffer.allocateDirect(totalFrames * 8).order(ByteOrder.nativeOrder())
    for (i in 0 until totalFrames) {
      val s =
        if (i < burstFrames) (0.55 * sin(2.0 * PI * 1200.0 * i / sampleRate.toDouble())).toFloat()
        else 0f
      input.putFloat(s)
      input.putFloat(s * 0.6f)
    }
    input.flip()
    processor.queueInput(input)
    val out = processor.output
    var frameIdx = 0
    var sumSq = 0.0
    var count = 0
    while (out.remaining() >= 8) {
      val l = out.float
      val r = out.float
      if (frameIdx >= tailStartFrame) {
        sumSq += (l * l + r * r) * 0.5
        count++
      }
      frameIdx++
    }
    return sqrt(sumSq / count.coerceAtLeast(1)).toFloat()
  }

  private fun processToneAndMeasureMaxPeak(
    processor: ImmersiveDspAudioProcessor,
    sampleRate: Int,
    freqHz: Double,
    amplitude: Float,
    frames: Int,
    passes: Int,
  ): Float {
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    var maxPeak = 0f
    for (pass in 0 until passes) {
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
        val r = out.float
        assertTrue(l.isFinite() && r.isFinite())
        val p = maxOf(abs(l), abs(r))
        if (p > maxPeak) maxPeak = p
      }
    }
    return maxPeak
  }
}

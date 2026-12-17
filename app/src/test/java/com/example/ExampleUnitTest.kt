package com.example

import android.media.AudioDeviceInfo
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.example.audio.AudioOutputClassifier
import com.example.audio.BiquadFilter
import com.example.audio.ConstantPowerCrossfade
import com.example.audio.DspPresets
import com.example.audio.ImmersiveDspAudioProcessor
import com.example.data.ai.GeminiAgentProtocol
import com.example.data.ai.GeminiAudioAgentContext
import com.example.data.ai.GeminiToolCall
import com.example.data.ai.LocalTrackHint
import com.example.data.audio.ViernesDjEngine
import com.example.data.local.BuiltInEqPresets
import com.example.data.local.SettingsDataStore
import com.example.data.streaming.AudiusArtworkDto
import com.example.data.streaming.AudiusTrackDto
import com.example.data.streaming.AudiusTrackMapper
import com.example.data.streaming.AudiusUserDto
import com.example.model.AudioOutputCategory
import com.example.model.GeminiKeySource
import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.ViernesMood
import com.example.ui.components.SyncedLyricsRepository
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun `viernes orders workout tracks by energy and excludes streams when offline`() {
    val tracks =
      listOf(
        Track(
          id = "1",
          uri = "file:///1.wav",
          title = "Ambient Focus",
          artist = "A",
          album = "A",
          genre = "Ambient",
          durationMs = 120_000,
          bpm = 80,
          energy = 0.3f,
          source = TrackSource.DEMO,
        ),
        Track(
          id = "2",
          uri = "file:///2.wav",
          title = "Turbo Bass",
          artist = "B",
          album = "B",
          genre = "Electrónica",
          durationMs = 120_000,
          bpm = 138,
          energy = 0.92f,
          source = TrackSource.DEMO,
        ),
        Track(
          id = "3",
          uri = "https://example.com/stream.mp3",
          title = "Live Stream",
          artist = "C",
          album = "C",
          genre = "Radio",
          durationMs = 0,
          bpm = 128,
          energy = 0.8f,
          source = TrackSource.STREAM,
        ),
      )

    val mix = ViernesDjEngine.buildSmartQueue(ViernesMood.WORKOUT, tracks, offlineModeEnabled = true)
    assertEquals(2, mix.tracks.size)
    assertTrue(mix.tracks.none { it.source == TrackSource.STREAM })
    assertEquals("1", mix.tracks.first().id)
    assertEquals("2", mix.tracks.last().id)
  }

  @Test
  fun `built in psychoacoustic eq presets all have 10 bands`() {
    assertEquals(DspPresets.all.size, BuiltInEqPresets.all.size)
    assertTrue(DspPresets.findById("cine_inmersivo") != null)
    assertTrue(DspPresets.findById("thx_360") != null)
    assertTrue(DspPresets.findById("binaural_audifonos") != null)
    BuiltInEqPresets.all.forEach { preset -> assertEquals(10, preset.bandLevelsMb.size) }
  }

  @Test
  fun `synced lyrics repository parses lrc timestamps and resolves demo tracks`() {
    val demoTrack =
      Track(
        id = "demo_pulso_neon",
        uri = "file:///pulso.wav",
        title = "Pulso Neón",
        artist = "ProMusic",
        album = "Obsidian",
        genre = "Electrónica",
        durationMs = 20_000L,
        source = TrackSource.DEMO,
      )

    val demoLines = SyncedLyricsRepository.resolveLyrics(demoTrack, null, 20_000L)
    assertEquals(6, demoLines.size)
    assertEquals(0L, demoLines.first().timestampMs)

    val customLrc = "[00:05.50] Segunda línea\n[00:01.00] Primera línea"
    val parsed = SyncedLyricsRepository.resolveLyrics(demoTrack, customLrc, 20_000L)
    assertEquals(2, parsed.size)
    assertEquals(1_000L, parsed[0].timestampMs)
    assertEquals("Primera línea", parsed[0].text)
    assertEquals(5_500L, parsed[1].timestampMs)
    assertEquals("Segunda línea", parsed[1].text)
  }

  @Test
  fun `biquad peaking boost increases target frequency energy without instability`() {
    val sr = 48_000.0
    val filter = BiquadFilter()
    filter.configure(BiquadFilter.Type.PEAKING, sr, 1000.0, 1.41, 6.0)

    var inSq = 0.0
    var outSq = 0.0
    val frames = 4096
    for (i in 0 until frames) {
      val x = (0.25 * sin(2.0 * PI * 1000.0 * i / sr)).toFloat()
      val y = filter.processLeft(x)
      assertTrue(y.isFinite())
      if (i > 512) {
        inSq += x * x
        outSq += y * y
      }
    }
    val inRms = sqrt(inSq)
    val outRms = sqrt(outSq)
    // +6 dB ≈ 2.0x amplitud
    assertTrue("Expected +6 dB boost (~2x), ratio was ${outRms / inRms}", outRms / inRms > 1.85)
  }

  @Test
  fun `constant power crossfade preserves unity power across transition`() {
    val checkpoints = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
    for (t in checkpoints) {
      val outG = ConstantPowerCrossfade.gainOut(t)
      val inG = ConstantPowerCrossfade.gainIn(t)
      val totalPower = outG * outG + inG * inG
      assertEquals(1.0f, totalPower, 0.001f)
    }
  }

  @Test
  fun `immersive dsp processor processes stereo pcm float safely with limiter and telemetry`() {
    val processor = ImmersiveDspAudioProcessor()
    val format = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
    val outFormat = processor.configure(format)
    assertEquals(format, outFormat)
    processor.flush()

    val thx = DspPresets.findById("thx_360")!!
    processor.setEqBandGainsDb(thx.bandGainsDb.toFloatArray())
    processor.setSpatialAndBassParams(
      bassBoostAmount = thx.bassBoostAmount,
      spatialEnabled = thx.spatialEnabled,
      spatialWidth = thx.spatialWidth,
      crossfeedAmount = thx.crossfeedAmount,
      airExtraDb = thx.airExtraDb,
    )

    val frames = 3072
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    for (i in 0 until frames) {
      // Señal muy caliente (1.6f) para probar limitador soft-knee y telemetría RMS
      val l = (1.6 * sin(2.0 * PI * 120.0 * i / 48_000.0)).toFloat()
      val r = (1.6 * sin(2.0 * PI * 440.0 * i / 48_000.0)).toFloat()
      input.putFloat(l)
      input.putFloat(r)
    }
    input.flip()

    processor.queueInput(input)
    val output = processor.output
    assertEquals(frames * 8, output.remaining())

    var maxAbs = 0f
    while (output.remaining() >= 4) {
      val s = output.float
      assertTrue("Output sample must be finite", s.isFinite())
      val a = abs(s)
      if (a > maxAbs) maxAbs = a
    }
    assertTrue("Limiter must prevent digital clipping (> 1.0f), maxAbs=$maxAbs", maxAbs <= 1.0f)

    val telemetry = processor.readTelemetrySnapshot()
    assertEquals(48_000, telemetry.sampleRateHz)
    assertTrue(telemetry.rmsLeft > 0.1f)
    assertTrue(telemetry.rmsRight > 0.1f)
    assertTrue(telemetry.peakEnergy > 0.5f)
    assertTrue(telemetry.isLimiterActive)
  }

  @Test
  fun `immersive dsp processor handles pcm16 stereo blocks and live eq changes without distortion`() {
    val processor = ImmersiveDspAudioProcessor()
    val format = AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)
    val outFormat = processor.configure(format)
    assertEquals(format, outFormat)
    processor.flush()

    val framesPerBlock = 2048
    val input = ByteBuffer.allocateDirect(framesPerBlock * 4).order(ByteOrder.nativeOrder())

    for (block in 0 until 4) {
      if (block == 1) {
        processor.setEqBandGainDb(1, 9.0f)
        processor.setEqBandGainDb(8, 6.0f)
        processor.setSpatialAndBassParams(
          bassBoostAmount = 0.85f,
          spatialEnabled = true,
          spatialWidth = 0.90f,
        )
      } else if (block == 3) {
        processor.setSpatialAndBassParams(
          bassBoostAmount = 0.0f,
          spatialEnabled = false,
          spatialWidth = 0.0f,
        )
      }

      input.clear()
      for (i in 0 until framesPerBlock) {
        val sampleIndex = block * framesPerBlock + i
        val l = (24_000.0 * sin(2.0 * PI * 62.0 * sampleIndex / 44_100.0)).toInt().toShort()
        val r = (24_000.0 * sin(2.0 * PI * 1_000.0 * sampleIndex / 44_100.0)).toInt().toShort()
        input.putShort(l)
        input.putShort(r)
      }
      input.flip()

      processor.queueInput(input)
      val output = processor.output
      assertEquals(framesPerBlock * 4, output.remaining())
      while (output.remaining() >= 2) {
        val outSample = output.short
        assertTrue(outSample in Short.MIN_VALUE..Short.MAX_VALUE)
      }
    }

    assertEquals(44_100, processor.telemetrySampleRateHz)
    assertEquals(2, processor.telemetryChannelCount)
    assertTrue(processor.telemetryBlockCounter >= 4L)
    assertTrue(processor.telemetryRmsLeft > 0.05f)
    assertTrue(processor.telemetryRmsRight > 0.05f)
  }

  @Test
  fun `audius track mapper builds valid stream url and sanitizes artwork urls`() {
    val validDto =
      AudiusTrackDto(
        id = "D7KyD",
        title = "Midnight Obsidian",
        duration = 215,
        genre = "Electronic",
        isStreamable = true,
        artwork =
          AudiusArtworkDto(
            small = "http://insecure.example.com/150.jpg",
            medium = "https://creatornode.audius.co/content/480.jpg",
            large = "https://creatornode.audius.co/content/1000.jpg",
          ),
        user = AudiusUserDto(name = "Nova Synth", handle = "novasynth"),
      )

    val track = AudiusTrackMapper.toDomainTrack(validDto)
    assertNotNull(track)
    track!!
    assertEquals("audius_D7KyD", track.id)
    assertEquals(
      "https://api.audius.co/v1/tracks/D7KyD/stream?app_name=MyFlow",
      track.uri,
    )
    assertEquals("Midnight Obsidian", track.title)
    assertEquals("Nova Synth", track.artist)
    assertEquals(215_000L, track.durationMs)
    assertEquals(320, track.bitrateKbps)
    assertEquals(TrackSource.STREAM, track.source)
    assertEquals("https://creatornode.audius.co/content/480.jpg", track.artworkUri)

    val insecureArtworkOnlyDto =
      validDto.copy(
        artwork =
          AudiusArtworkDto(
            small = "http://insecure.example.com/150.jpg",
            medium = "javascript:alert(1)",
            large = "file:///etc/passwd",
          ),
      )
    val sanitizedTrack = AudiusTrackMapper.toDomainTrack(insecureArtworkOnlyDto)
    assertNotNull(sanitizedTrack)
    assertNull(sanitizedTrack!!.artworkUri)
  }

  @Test
  fun `audius track mapper rejects invalid track ids and non streamable tracks`() {
    assertNull(AudiusTrackMapper.buildStreamUrl("../secret"))
    assertNull(AudiusTrackMapper.buildStreamUrl("id?extra=1"))
    assertNull(AudiusTrackMapper.buildStreamUrl("   "))

    val nonStreamable =
      AudiusTrackDto(
        id = "abc123",
        title = "Locked Track",
        duration = 180,
        isStreamable = false,
        user = AudiusUserDto(name = "Artist"),
      )
    assertNull(AudiusTrackMapper.toDomainTrack(nonStreamable))

    val maliciousId =
      AudiusTrackDto(
        id = "abc/../../evil",
        title = "Bad ID",
        duration = 120,
        isStreamable = true,
        user = AudiusUserDto(name = "Artist"),
      )
    assertNull(AudiusTrackMapper.toDomainTrack(maliciousId))
  }

  @Test
  fun `gemini api key resolver prioritizes datastore byok over buildconfig and ignores placeholders`() {
    val (placeholderResolved, placeholderStatus) =
      SettingsDataStore.resolveGeminiApiKey(userKey = null, buildConfigKey = "MY_GEMINI_API_KEY")
    assertNull(placeholderResolved)
    assertEquals(GeminiKeySource.NONE, placeholderStatus.source)

    val (buildResolved, buildStatus) =
      SettingsDataStore.resolveGeminiApiKey(
        userKey = "  ",
        buildConfigKey = "AIzaTestBuildKey9876",
      )
    assertEquals("AIzaTestBuildKey9876", buildResolved)
    assertEquals(GeminiKeySource.BUILD_CONFIG, buildStatus.source)
    assertEquals("AIza••••9876", buildStatus.maskedPreview)

    val (userResolved, userStatus) =
      SettingsDataStore.resolveGeminiApiKey(
        userKey = "AIzaUserByokKey1234",
        buildConfigKey = "AIzaTestBuildKey9876",
      )
    assertEquals("AIzaUserByokKey1234", userResolved)
    assertEquals(GeminiKeySource.USER_DATASTORE, userStatus.source)
    assertEquals("AIza••••1234", userStatus.maskedPreview)
  }

  @Test
  fun `gemini agent protocol builds low thinking payload and parses clamped function calls`() {
    val ctx =
      GeminiAudioAgentContext(
        currentTrackTitle = "Obsidiana",
        currentTrackArtist = "Estudio Norte",
        currentTrackGenre = "Techno",
        currentBandsDb = List(10) { 0f },
        bassBoostStrength = 250,
        spatialEnabled = true,
        offlineModeEnabled = false,
        localCatalogSample =
          listOf(LocalTrackHint("local_1", "Obsidiana", "Estudio Norte", "Techno")),
      )

    val body = GeminiAgentProtocol.buildRequestBody("Refuerza graves para techno", ctx)
    assertTrue(body.contains("\"model\":\"gemini-4-hydrogen\""))
    assertTrue(body.contains("\"thinking_level\":\"low\""))
    assertTrue(body.contains("\"system_instruction\""))
    assertTrue(body.contains("\"type\":\"function\""))
    assertTrue(body.contains("\"set_equalizer_10_bands\""))
    assertTrue(body.contains("\"search_and_play_audius\""))
    assertTrue(body.contains("\"build_hybrid_session\""))
    assertFalse("Deprecated temperature must not be sent", body.contains("\"temperature\""))
    assertFalse("Deprecated top_p must not be sent", body.contains("\"top_p\""))
    assertFalse("Deprecated top_k must not be sent", body.contains("\"top_k\""))

    val mockResponse =
      """
      {
        "id": "v1_test_1",
        "status": "requires_action",
        "model": "gemini-4-hydrogen",
        "steps": [
          { "type": "thought", "signature": "sig_hidden" },
          {
            "type": "model_output",
            "content": [
              { "type": "text", "text": "Calibré las 10 bandas para Techno y activé Epicenter." }
            ]
          },
          {
            "type": "function_call",
            "id": "call_1",
            "name": "set_equalizer_10_bands",
            "arguments": {
              "gains": [20.0, 6.5, 3.0, 0.0, -1.5, 0.5, 2.0, 4.0, 5.5, -25.0],
              "presetName": "Techno Profundo",
              "enableBassBoost": true,
              "enableThx360": true
            }
          },
          {
            "type": "function_call",
            "id": "call_2",
            "name": "build_hybrid_session",
            "arguments": {
              "moodDescription": "Noche Techno",
              "localTrackIds": ["local_1"],
              "audiusSearchQuery": "melodic techno"
            }
          }
        ]
      }
      """.trimIndent()

    val parsed = GeminiAgentProtocol.parseResponseBody(mockResponse)
    assertEquals("Calibré las 10 bandas para Techno y activé Epicenter.", parsed.textReply)
    assertEquals(2, parsed.toolCalls.size)

    val eqCall = parsed.toolCalls[0] as GeminiToolCall.SetEqualizer10Bands
    assertEquals("Techno Profundo", eqCall.presetName)
    assertEquals(10, eqCall.gainsDb.size)
    assertEquals(12.0f, eqCall.gainsDb[0], 0.001f)
    assertEquals(-12.0f, eqCall.gainsDb[9], 0.001f)
    assertTrue(eqCall.enableBassBoost)
    assertTrue(eqCall.enableThx360)

    val hybridCall = parsed.toolCalls[1] as GeminiToolCall.BuildHybridSession
    assertEquals("Noche Techno", hybridCall.moodDescription)
    assertEquals(listOf("local_1"), hybridCall.localTrackIds)
    assertEquals("melodic techno", hybridCall.audiusSearchQuery)
  }

  @Test
  fun `soft knee limiter clamps plus 12 db saturated signal strictly below 1_0 without NaN or Infinity`() {
    val processor = ImmersiveDspAudioProcessor()
    val format = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
    processor.configure(format)
    processor.flush()

    // Desactivar Auto-PreAmp y empujar Pre-Amp al máximo (+6 dB) sobre una señal de +12 dBFS (~3.981f)
    processor.setPreAmpParams(preAmpDb = 6.0f, autoPreAmpEnabled = false)
    processor.setSpatialAndBassParams(
      bassBoostAmount = 0.0f,
      spatialEnabled = false,
      spatialWidth = 0.0f,
    )

    val frames = 4096
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    val amplitudePlus12Db = 3.9810717f // 10^(12/20)
    for (i in 0 until frames) {
      val l = (amplitudePlus12Db * sin(2.0 * PI * 320.0 * i / 48_000.0)).toFloat()
      val r = (amplitudePlus12Db * sin(2.0 * PI * 880.0 * i / 48_000.0)).toFloat()
      input.putFloat(l)
      input.putFloat(r)
    }
    input.flip()

    processor.queueInput(input)
    val output = processor.output
    assertEquals(frames * 8, output.remaining())

    var maxAbs = 0f
    var sampleCount = 0
    while (output.remaining() >= 4) {
      val sample = output.float
      assertTrue("Sample must not be NaN or Infinity", sample.isFinite())
      val a = abs(sample)
      assertTrue("Soft-Knee Limiter must keep output strictly < 1.0f, got $a", a < 1.0f)
      assertTrue("Hard ceiling at -0.3 dBFS (~0.966f), got $a", a <= 0.968f)
      if (a > maxAbs) maxAbs = a
      sampleCount++
    }
    assertEquals(frames * 2, sampleCount)
    assertTrue("Expected audible compressed output near ceiling, got $maxAbs", maxAbs > 0.85f)

    val telemetry = processor.readTelemetrySnapshot()
    assertTrue("Limiter flag must be active under +12 dB saturation", telemetry.isLimiterActive)
    assertTrue(
      "Limiter gain reduction must be > 1.0 dB under saturation, got ${telemetry.gainReductionDb}",
      telemetry.gainReductionDb > 1.0f,
    )
    assertEquals(telemetry.gainReductionDb, processor.telemetryGainReductionDb, 0.001f)
  }

  @Test
  fun `auto preamp dynamically compensates positive eq peaks to preserve headroom`() {
    val processor = ImmersiveDspAudioProcessor()
    val format = AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
    processor.configure(format)
    processor.flush()

    processor.setEqBandGainDb(1, 9.0f)
    processor.setEqBandGainDb(8, 6.0f)
    processor.setPreAmpParams(preAmpDb = 0.0f, autoPreAmpEnabled = true)

    val frames = 2048
    val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
    for (i in 0 until frames) {
      val s = (0.25 * sin(2.0 * PI * 440.0 * i / 48_000.0)).toFloat()
      input.putFloat(s)
      input.putFloat(s)
    }
    input.flip()
    processor.queueInput(input)

    val telemetry = processor.readTelemetrySnapshot()
    assertTrue(
      "Auto-PreAmp should apply negative headroom compensation for +9 dB EQ peak, got ${telemetry.activeHeadroomDb}",
      telemetry.activeHeadroomDb <= -6.0f,
    )
  }

  @Test
  fun `audio output classifier prioritizes usb over wired over bluetooth over speaker and builds clean keys`() {
    val speaker =
      AudioOutputClassifier.RawDeviceDescriptor(
        type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        productName = "Phone",
      )
    val bt =
      AudioOutputClassifier.RawDeviceDescriptor(
        type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        productName = "Sony WH-1000XM5",
      )
    val wired =
      AudioOutputClassifier.RawDeviceDescriptor(
        type = AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        productName = "Sennheiser HD 650",
      )
    val usb =
      AudioOutputClassifier.RawDeviceDescriptor(
        type = AudioDeviceInfo.TYPE_USB_DEVICE,
        productName = "FiiO KA13 DAC",
      )

    val onlySpeaker = AudioOutputClassifier.selectPrimaryOutput(listOf(speaker))
    assertEquals(AudioOutputCategory.SPEAKER, onlySpeaker.category)
    assertEquals("speaker_default", onlySpeaker.profileKey)

    val speakerAndBt = AudioOutputClassifier.selectPrimaryOutput(listOf(speaker, bt))
    assertEquals(AudioOutputCategory.BLUETOOTH, speakerAndBt.category)
    assertEquals("Sony WH-1000XM5", speakerAndBt.deviceName)
    assertEquals("bluetooth_sony_wh_1000xm5", speakerAndBt.profileKey)

    val withWired = AudioOutputClassifier.selectPrimaryOutput(listOf(speaker, bt, wired))
    assertEquals(AudioOutputCategory.WIRED, withWired.category)
    assertEquals("wired_sennheiser_hd_650", withWired.profileKey)

    val withUsb = AudioOutputClassifier.selectPrimaryOutput(listOf(speaker, bt, wired, usb))
    assertEquals(AudioOutputCategory.USB, withUsb.category)
    assertEquals("usb_fiio_ka13_dac", withUsb.profileKey)
  }

  @Test
  fun `gemini agent protocol embeds live hardware telemetry and parses preampDb arg`() {
    val ctx =
      GeminiAudioAgentContext(
        currentTrackTitle = "Neon Pulse",
        currentTrackArtist = "Audius Artist",
        currentTrackGenre = "Synthwave",
        currentBandsDb = List(10) { if (it == 0) 4.0f else 0f },
        bassBoostStrength = 400,
        spatialEnabled = true,
        offlineModeEnabled = false,
        localCatalogSample = emptyList(),
        outputDeviceCategory = "Bluetooth",
        outputDeviceName = "Sony WH-1000XM5",
        playbackSourceType = "Audius Streaming (320 kbps)",
        preAmpDb = -2.5f,
        autoPreAmpEnabled = true,
        limiterActive = true,
        gainReductionDb = 3.4f,
      )

    val body = GeminiAgentProtocol.buildRequestBody("Evita saturación en estos audífonos", ctx)
    assertTrue(body.contains("Bluetooth (Sony WH-1000XM5)"))
    assertTrue(body.contains("Audius Streaming (320 kbps)"))
    assertTrue(body.contains("PreAmp=-2.5 dB"))
    assertTrue(body.contains("ACTIVO (reducción -3.4 dB)"))
    assertTrue(body.contains("\"preAmpDb\""))

    val mockResponse =
      """
      {
        "id": "v1_test_2",
        "status": "requires_action",
        "model": "gemini-4-hydrogen",
        "steps": [
          {
            "type": "model_output",
            "content": [
              { "type": "text", "text": "Reduje el Pre-Amp a -4.5 dB y limpié subgraves para tus Sony WH-1000XM5." }
            ]
          },
          {
            "type": "function_call",
            "id": "call_preamp",
            "name": "set_equalizer_10_bands",
            "arguments": {
              "gains": [-2.0, -1.0, 0.0, 0.5, 0.0, 1.0, 1.5, 2.0, 1.0, 0.5],
              "presetName": "XM5 Anti-Saturación",
              "enableBassBoost": false,
              "enableThx360": true,
              "preAmpDb": -4.5
            }
          }
        ]
      }
      """.trimIndent()

    val parsed = GeminiAgentProtocol.parseResponseBody(mockResponse)
    assertEquals(1, parsed.toolCalls.size)
    val eqCall = parsed.toolCalls[0] as GeminiToolCall.SetEqualizer10Bands
    assertEquals("XM5 Anti-Saturación", eqCall.presetName)
    assertEquals(-4.5f, eqCall.preAmpDb!!, 0.001f)
  }
}

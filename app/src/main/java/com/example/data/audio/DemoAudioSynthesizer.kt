package com.example.data.audio

import android.content.Context
import android.net.Uri
import com.example.model.Track
import com.example.model.TrackSource
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Genera pistas de demostración WAV estéreo polifónicas en el almacenamiento interno
 * para probar la reproducción, el visualizador y el ecualizador inmediatamente si el dispositivo
 * o emulador no contiene archivos de audio cargados.
 */
object DemoAudioSynthesizer {

  private data class DemoRecipe(
    val id: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val bpm: Int,
    val energy: Float,
    val durationSec: Int,
    val rootHz: Double,
    val chordOffsets: List<Double>,
    val beatPattern: Boolean,
  )

  private val recipes =
    listOf(
      DemoRecipe(
        id = "demo_pulso_neon",
        fileName = "demo_pulso_neon.wav",
        title = "Obsidiana",
        artist = "Estudio Norte",
        album = "Sesiones de Estudio",
        genre = "Electrónica",
        bpm = 128,
        energy = 0.88f,
        durationSec = 20,
        rootHz = 110.0,
        chordOffsets = listOf(1.0, 1.1892, 1.4983, 2.0),
        beatPattern = true,
      ),
      DemoRecipe(
        id = "demo_autopista_nocturna",
        fileName = "demo_autopista_nocturna.wav",
        title = "Deriva Nocturna",
        artist = "Nora Valdés",
        album = "Horizonte",
        genre = "Electrónica Ambiental",
        bpm = 110,
        energy = 0.70f,
        durationSec = 22,
        rootHz = 98.0,
        chordOffsets = listOf(1.0, 1.2599, 1.4983, 1.8877),
        beatPattern = true,
      ),
      DemoRecipe(
        id = "demo_subgrave_estudio",
        fileName = "demo_subgrave_estudio.wav",
        title = "Forma y Silencio",
        artist = "Klang & Forma",
        album = "Arquitectura Sonora",
        genre = "Minimal",
        bpm = 138,
        energy = 0.94f,
        durationSec = 18,
        rootHz = 65.41,
        chordOffsets = listOf(1.0, 1.3348, 1.4983, 2.0),
        beatPattern = true,
      ),
      DemoRecipe(
        id = "demo_brisa_binaural",
        fileName = "demo_brisa_binaural.wav",
        title = "Gravedad Serena",
        artist = "Alba Miró",
        album = "Nocturno",
        genre = "Ambient",
        bpm = 82,
        energy = 0.34f,
        durationSec = 24,
        rootHz = 130.81,
        chordOffsets = listOf(1.0, 1.2599, 1.4983, 1.8877),
        beatPattern = false,
      ),
      DemoRecipe(
        id = "demo_sierra_dorada",
        fileName = "demo_sierra_dorada.wav",
        title = "Luz de Sierra",
        artist = "Taller Acústico",
        album = "Cuerdas en Calma",
        genre = "Acústica",
        bpm = 104,
        energy = 0.66f,
        durationSec = 20,
        rootHz = 146.83,
        chordOffsets = listOf(1.0, 1.2599, 1.4983, 1.6818),
        beatPattern = true,
      ),
      DemoRecipe(
        id = "demo_clave_caribena",
        fileName = "demo_clave_caribena.wav",
        title = "Cadencia Sur",
        artist = "Ensamble Bruma",
        album = "Noche Abierta",
        genre = "Ritmo Latino",
        bpm = 124,
        energy = 0.86f,
        durationSec = 20,
        rootHz = 123.47,
        chordOffsets = listOf(1.0, 1.1892, 1.4983, 1.7818),
        beatPattern = true,
      ),
    )

  suspend fun ensureDemoTracks(context: Context): List<Track> =
    withContext(Dispatchers.IO) {
      val demoDir = File(context.filesDir, "demos").apply { if (!exists()) mkdirs() }
      recipes.map { recipe ->
        val file = File(demoDir, recipe.fileName)
        if (!file.exists() || file.length() < 1024L) {
          writeSynthWav(file, recipe)
        }
        Track(
          id = recipe.id,
          uri = Uri.fromFile(file).toString(),
          title = recipe.title,
          artist = recipe.artist,
          album = recipe.album,
          genre = recipe.genre,
          durationMs = recipe.durationSec * 1000L,
          artworkUri = null,
          artworkResId = null,
          formatLabel = "WAV",
          sampleRateHz = 44100,
          bitDepth = 16,
          bitrateKbps = 1411,
          bpm = recipe.bpm,
          energy = recipe.energy,
          source = TrackSource.DEMO,
        )
      }
    }

  private fun writeSynthWav(targetFile: File, recipe: DemoRecipe) {
    val sampleRate = 44100
    val channels = 2
    val bitsPerSample = 16
    val totalSamples = sampleRate * recipe.durationSec
    val dataSize = totalSamples * channels * (bitsPerSample / 8)
    val byteRate = sampleRate * channels * (bitsPerSample / 8)
    val blockAlign = channels * (bitsPerSample / 8)

    val beatSec = 60.0 / recipe.bpm.coerceAtLeast(60)
    val twoPi = 2.0 * PI

    BufferedOutputStream(FileOutputStream(targetFile), 32768).use { out ->
      val header =
        ByteBuffer.allocate(44)
          .order(ByteOrder.LITTLE_ENDIAN)
          .apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
          }
          .array()
      out.write(header)

      val chunkFrames = 2048
      val buffer = ByteBuffer.allocate(chunkFrames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
      var frameIndex = 0

      while (frameIndex < totalSamples) {
        buffer.clear()
        val framesToWrite = minOf(chunkFrames, totalSamples - frameIndex)
        for (i in 0 until framesToWrite) {
          val n = frameIndex + i
          val t = n.toDouble() / sampleRate
          val step = (t / beatSec).toInt()
          val beatPos = (t % beatSec) / beatSec

          // Progresión armónica cada 4 tiempos
          val progressionMultiplier =
            when ((step / 4) % 4) {
              0 -> 1.0
              1 -> 1.12246
              2 -> 1.33484
              else -> 1.49831
            }

          // Arpegio y pad estéreo
          val arpNote = recipe.chordOffsets[step % recipe.chordOffsets.size]
          val arpFreq = recipe.rootHz * progressionMultiplier * arpNote * 2.0
          val bassFreq = recipe.rootHz * progressionMultiplier * 0.5

          val arpEnv = exp(-beatPos * if (recipe.beatPattern) 4.2 else 1.8)
          val padWave =
            0.22 * sin(twoPi * recipe.rootHz * progressionMultiplier * t) +
              0.16 * sin(twoPi * recipe.rootHz * progressionMultiplier * 1.4983 * t)
          val arpLeft = 0.26 * arpEnv * sin(twoPi * arpFreq * t)
          val arpRight = 0.26 * arpEnv * sin(twoPi * arpFreq * t + 0.35)

          // Pulso de bombo sintetizado cuando beatPattern está activo
          val kick =
            if (recipe.beatPattern) {
              val kickEnv = exp(-beatPos * 14.0)
              val kickFreq = 48.0 + 92.0 * exp(-beatPos * 22.0)
              0.38 * kickEnv * sin(twoPi * kickFreq * t)
            } else {
              0.0
            }

          val bassLine = 0.25 * sin(twoPi * bassFreq * t)

          // Fade in/out suave en los extremos de la pista
          val fadeIn = (t / 0.35).coerceIn(0.0, 1.0)
          val fadeOut = ((recipe.durationSec - t) / 0.5).coerceIn(0.0, 1.0)
          val masterEnv = fadeIn * fadeOut

          // Ligera amplitud binaural entre canal izquierdo y derecho para resaltar audio espacial
          val spatialMod = 0.08 * sin(twoPi * 0.25 * t)
          val leftSample =
            ((padWave + bassLine + kick + arpLeft) * (1.0 + spatialMod) * masterEnv)
              .coerceIn(-0.95, 0.95)
          val rightSample =
            ((padWave + bassLine + kick + arpRight) * (1.0 - spatialMod) * masterEnv)
              .coerceIn(-0.95, 0.95)

          buffer.putShort((leftSample * Short.MAX_VALUE).toInt().toShort())
          buffer.putShort((rightSample * Short.MAX_VALUE).toInt().toShort())
        }
        out.write(buffer.array(), 0, framesToWrite * channels * 2)
        frameIndex += framesToWrite
      }
    }
  }
}

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.LaserMode

/**
 * Fondo láser 3D audiorítmico (Wireframe Point-Cloud & Filament Mesh) sobre negro puro OLED.
 * Delega el renderizado Zero-GC a [LaserMeshVisualizer] manteniendo compatibilidad total con
 * [com.example.ui.screens.NowPlayingScreen].
 */
@Composable
fun AudioReactiveLaserBackground(
  enabled: Boolean,
  mode: LaserMode,
  intensity: Float,
  isPlaying: Boolean,
  bpm: Int,
  reactiveSignal: AudioReactiveSignal,
  bassStrobeEnabled: Boolean = true,
  strobeIntensity: Float = 0.75f,
  reactivitySensitivity: Float = 0.68f,
  modifier: Modifier = Modifier,
) {
  if (!enabled) return
  LaserMeshVisualizer(
    enabled = enabled,
    mode = mode,
    intensity = intensity,
    strobeIntensity = if (bassStrobeEnabled) strobeIntensity else 0f,
    reactivitySensitivity = reactivitySensitivity,
    isPlaying = isPlaying,
    bpm = bpm,
    reactiveSignal = reactiveSignal,
    modifier = modifier.fillMaxSize().testTag("laser_background_canvas"),
  )
}

/**
 * Vista previa compacta animada del visualizador 3D para la pestaña "Láser" en Ajustes.
 */
@Composable
fun LaserModePreviewCard(
  enabled: Boolean,
  mode: LaserMode,
  intensity: Float,
  isPlaying: Boolean,
  strobeIntensity: Float = 0.75f,
  reactivitySensitivity: Float = 0.68f,
  modifier: Modifier = Modifier,
) {
  val dummySignal =
    rememberAudioReactiveSignal(
      isPlaying = false,
      rmsLeft = 0f,
      rmsRight = 0f,
      peakEnergy = 0f,
      bpm = 120,
    )
  val shape = remember { RoundedCornerShape(16.dp) }
  LaserMeshVisualizer(
    enabled = enabled,
    mode = mode,
    intensity = intensity,
    strobeIntensity = strobeIntensity,
    reactivitySensitivity = reactivitySensitivity,
    isPlaying = isPlaying,
    bpm = 120,
    reactiveSignal = dummySignal,
    isPreview = true,
    modifier =
      modifier
        .fillMaxWidth()
        .height(88.dp)
        .clip(shape)
        .background(Color.Black)
        .border(0.75.dp, Color.White.copy(alpha = 0.06f), shape)
        .testTag("laser_preview_strip"),
  )
}

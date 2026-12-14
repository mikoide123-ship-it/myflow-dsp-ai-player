package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RoseHighlight
import com.example.ui.theme.RoseQuartz

/**
 * Micro-interacción táctil Obsidian Monolith: compresión elástica sutil al presionar.
 */
fun Modifier.obsidianPress(
  targetScale: Float = 0.96f,
  enabled: Boolean = true,
  role: Role? = null,
  onClick: () -> Unit,
): Modifier = composed {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && enabled) targetScale else 1f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMediumLow,
        ),
      label = "obsidian_press_scale",
    )

  this.scale(scale).clickable(
    interactionSource = interactionSource,
    indication = null,
    enabled = enabled,
    role = role,
    onClick = onClick,
  )
}

/**
 * Destello fino en rosa cuarzo translúcido que recorre el contorno redondeado de superficies clave.
 * Usa doble pasada (haz nítido + micro-aura suave) con `SweepGradient` centrado en `size.center`
 * para girar simétricamente sobre cualquier ancho (360dp-412dp+) sin recomposiciones a 60/120 fps.
 */
fun Modifier.obsidianContourShimmer(
  cornerRadius: Dp,
  strokeWidth: Dp = 1.0.dp,
  intensity: Float = 1f,
  durationMillis: Int = 6500,
): Modifier = composed {
  val intensityState =
    animateFloatAsState(
      targetValue = intensity.coerceIn(0f, 1f),
      animationSpec = tween(durationMillis = 280),
      label = "contour_shimmer_intensity",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "contour_shimmer_rotation")
  val angleState =
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = durationMillis, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "contour_shimmer_angle",
    )

  val shaderMatrix = remember { Matrix() }

  this.drawWithContent {
    drawContent()
    val effIntensity = intensityState.value
    if (effIntensity <= 0.01f) return@drawWithContent

    val angle = angleState.value
    val strokePx = strokeWidth.toPx()
    val halfStroke = strokePx * 0.5f
    val rPx = (cornerRadius.toPx() - halfStroke).coerceAtLeast(0f)
    val rectW = (size.width - strokePx).coerceAtLeast(0f)
    val rectH = (size.height - strokePx).coerceAtLeast(0f)

    // 72% transparente -> subida suave a RoseQuartz -> pico RoseHighlight -> desvanecido
    val stops = floatArrayOf(0.0f, 0.72f, 0.82f, 0.89f, 0.96f, 1.0f)

    // Pasada 1: Micro-aura translúcida suave alrededor del haz (2.8.dp)
    val bloomBrush =
      object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
          val colors =
            intArrayOf(
              Color.Transparent.toArgb(),
              Color.Transparent.toArgb(),
              RoseQuartz.copy(alpha = 0.14f * effIntensity).toArgb(),
              RoseQuartz.copy(alpha = 0.24f * effIntensity).toArgb(),
              RoseQuartz.copy(alpha = 0.14f * effIntensity).toArgb(),
              Color.Transparent.toArgb(),
            )
          val center = size.center
          val shader = SweepGradient(center.x, center.y, colors, stops)
          shaderMatrix.reset()
          shaderMatrix.setRotate(angle, center.x, center.y)
          shader.setLocalMatrix(shaderMatrix)
          return shader
        }
      }

    // Pasada 2: Filo nítido del destello recorriendo el borde redondeado
    val coreBrush =
      object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
          val colors =
            intArrayOf(
              Color.Transparent.toArgb(),
              Color.Transparent.toArgb(),
              RoseQuartz.copy(alpha = 0.48f * effIntensity).toArgb(),
              RoseHighlight.copy(alpha = 0.84f * effIntensity).toArgb(),
              RoseQuartz.copy(alpha = 0.48f * effIntensity).toArgb(),
              Color.Transparent.toArgb(),
            )
          val center = size.center
          val shader = SweepGradient(center.x, center.y, colors, stops)
          shaderMatrix.reset()
          shaderMatrix.setRotate(angle, center.x, center.y)
          shader.setLocalMatrix(shaderMatrix)
          return shader
        }
      }

    drawRoundRect(
      brush = bloomBrush,
      topLeft = Offset(halfStroke, halfStroke),
      size = Size(rectW, rectH),
      cornerRadius = CornerRadius(rPx, rPx),
      style = Stroke(width = (strokeWidth * 2.8f).toPx()),
    )

    drawRoundRect(
      brush = coreBrush,
      topLeft = Offset(halfStroke, halfStroke),
      size = Size(rectW, rectH),
      cornerRadius = CornerRadius(rPx, rPx),
      style = Stroke(width = strokePx),
    )
  }
}

/**
 * Micro-indicador de estado vivo en rosa cuarzo con halo radial suave al 22% de opacidad.
 */
@Composable
fun RoseQuartzLiveDot(
  dotSize: Dp = 5.dp,
  haloSize: Dp = 14.dp,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.size(haloSize),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(haloSize)
          .background(
            brush =
              Brush.radialGradient(
                colors = listOf(RoseQuartz.copy(alpha = 0.24f), Color.Transparent)
              ),
            shape = CircleShape,
          )
    )
    Box(
      modifier = Modifier.size(dotSize).clip(CircleShape).background(RoseQuartz)
    )
  }
}

package com.example.ui.components

import android.graphics.Matrix
import android.graphics.Paint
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueLight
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
 * - Ciclo de vida estricto: la transición infinita solo existe en composición cuando
 *   `enabled && !LocalStaticVisualMode.current && intensity > 0.01f && lifecycle >= STARTED`.
 *   En modo estático, pausa o background se cancela y desmonta por completo.
 * - Cero asignaciones por frame: `SweepGradient`, `Paint` y `Matrix` se pre-asignan en `drawWithCache`.
 */
fun Modifier.obsidianContourShimmer(
  cornerRadius: Dp,
  strokeWidth: Dp = 1.0.dp,
  intensity: Float = 1f,
  durationMillis: Int = 6500,
  enabled: Boolean = true,
  accentColor: Color = GeminiBlue,
  highlightColor: Color = GeminiBlueLight,
): Modifier = composed {
  val lifecycleState by rememberLifecycleState()
  val isStaticVisualMode = LocalStaticVisualMode.current
  val effectiveEnabled = enabled && !isStaticVisualMode
  val clampedTarget = if (effectiveEnabled) intensity.coerceIn(0f, 1f) else 0f
  val shouldRunLoop =
    effectiveEnabled && clampedTarget > 0.01f && lifecycleState.isAtLeast(Lifecycle.State.STARTED)

  val intensityState =
    if (effectiveEnabled) {
      animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = tween(durationMillis = 280),
        label = "contour_shimmer_intensity",
      )
    } else {
      remember { mutableFloatStateOf(0f) }
    }

  val safeDurationMs = durationMillis.coerceAtLeast(1000)
  val angleState =
    if (shouldRunLoop) {
      val infiniteTransition = rememberInfiniteTransition(label = "contour_shimmer_rotation")
      infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = safeDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "contour_shimmer_angle",
      )
    } else {
      remember { mutableFloatStateOf(0f) }
    }

  val shaderMatrix = remember { Matrix() }

  this.drawWithCache {
    val strokePx = strokeWidth.toPx()
    val halfStroke = strokePx * 0.5f
    val rPx = (cornerRadius.toPx() - halfStroke).coerceAtLeast(0f)
    val left = halfStroke
    val top = halfStroke
    val right = (size.width - halfStroke).coerceAtLeast(left)
    val bottom = (size.height - halfStroke).coerceAtLeast(top)
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f

    val stops = floatArrayOf(0.0f, 0.72f, 0.82f, 0.89f, 0.96f, 1.0f)
    val bloomColors =
      intArrayOf(
        Color.Transparent.toArgb(),
        Color.Transparent.toArgb(),
        accentColor.copy(alpha = 0.16f).toArgb(),
        accentColor.copy(alpha = 0.28f).toArgb(),
        accentColor.copy(alpha = 0.16f).toArgb(),
        Color.Transparent.toArgb(),
      )
    val coreColors =
      intArrayOf(
        Color.Transparent.toArgb(),
        Color.Transparent.toArgb(),
        accentColor.copy(alpha = 0.54f).toArgb(),
        highlightColor.copy(alpha = 0.88f).toArgb(),
        accentColor.copy(alpha = 0.54f).toArgb(),
        Color.Transparent.toArgb(),
      )

    val bloomShader = SweepGradient(cx, cy, bloomColors, stops)
    val coreShader = SweepGradient(cx, cy, coreColors, stops)

    val bloomPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = (strokeWidth * 2.8f).toPx()
        shader = bloomShader
      }
    val corePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokePx
        shader = coreShader
      }

    onDrawWithContent {
      drawContent()
      val effIntensity = intensityState.value
      if (!effectiveEnabled || effIntensity <= 0.01f) return@onDrawWithContent

      val angle = angleState.value
      shaderMatrix.reset()
      shaderMatrix.setRotate(angle, cx, cy)
      bloomShader.setLocalMatrix(shaderMatrix)
      coreShader.setLocalMatrix(shaderMatrix)
      bloomPaint.shader = bloomShader
      corePaint.shader = coreShader
      val paintAlpha = (effIntensity * 255f).toInt().coerceIn(0, 255)
      bloomPaint.alpha = paintAlpha
      corePaint.alpha = paintAlpha

      drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.drawRoundRect(left, top, right, bottom, rPx, rPx, bloomPaint)
        nc.drawRoundRect(left, top, right, bottom, rPx, rPx, corePaint)
      }
    }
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
  val haloBrush =
    remember {
      Brush.radialGradient(colors = listOf(RoseQuartz.copy(alpha = 0.24f), Color.Transparent))
    }

  Box(
    modifier = modifier.size(haloSize),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(haloSize)
          .background(
            brush = haloBrush,
            shape = CircleShape,
          )
    )
    Box(
      modifier = Modifier.size(dotSize).clip(CircleShape).background(RoseQuartz)
    )
  }
}

/**
 * Micro-indicador de estado activo en Azul Gemini con halo radial suave.
 */
@Composable
fun GeminiLiveDot(
  dotSize: Dp = 5.dp,
  haloSize: Dp = 14.dp,
  modifier: Modifier = Modifier,
) {
  val haloBrush =
    remember {
      Brush.radialGradient(colors = listOf(GeminiBlue.copy(alpha = 0.28f), Color.Transparent))
    }

  Box(
    modifier = modifier.size(haloSize),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(haloSize)
          .background(
            brush = haloBrush,
            shape = CircleShape,
          )
    )
    Box(
      modifier = Modifier.size(dotSize).clip(CircleShape).background(GeminiBlueLight)
    )
  }
}

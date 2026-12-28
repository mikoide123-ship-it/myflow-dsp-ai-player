package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import com.example.BuildConfig
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.ObsidianGlassSurface
import com.example.ui.theme.TitaniumAccent
import kotlin.math.pow

private const val WELCOME_ZOOM_DURATION_MS = 520

/**
 * Portada de bienvenida a pantalla completa en estética **Obsidian Hi-Fi 3D + Azul Gemini**:
 * - Fondo AMOLED `#000000` con malla Ola muy sutil
 * - Escenario 3D interactivo con infinito de cristal y 4 circuitos sutiles en colores Google
 * - Transición de zoom hiperdinámico (~520 ms) atravesando el infinito al pulsar **Comenzar →**
 * - Respeta estrictamente `staticVisualMode` y `Lifecycle.State.STARTED` (0 loops en reposo/background)
 * - Reactivable manualmente en cualquier momento desde Ajustes
 */
@Composable
fun WelcomeOnboardingDialog(
  onComplete: () -> Unit,
  staticVisualMode: Boolean = LocalStaticVisualMode.current,
) {
  val haptic = LocalHapticFeedback.current
  val lifecycleState by rememberLifecycleState()
  val animateAmbient = !staticVisualMode && lifecycleState.isAtLeast(Lifecycle.State.STARTED)

  var isExiting by remember { mutableStateOf(false) }
  val exitProgress = remember { Animatable(0f) }

  // Loop continuo ligero solo cuando modo dinámico está activo y el host está en STARTED
  val ambientPhaseState =
    if (animateAmbient && !isExiting) {
      val transition = rememberInfiniteTransition(label = "welcome_3d_infinity_loop")
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "welcome_ambient_phase",
      )
    } else {
      remember { mutableFloatStateOf(0.12f) }
    }

  val triggerExit: () -> Unit = {
    if (!isExiting) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
      if (staticVisualMode) {
        onComplete()
      } else {
        isExiting = true
      }
    }
  }

  LaunchedEffect(isExiting) {
    if (isExiting) {
      exitProgress.animateTo(
        targetValue = 1f,
        animationSpec =
          tween(
            durationMillis = WELCOME_ZOOM_DURATION_MS,
            easing = CubicBezierEasing(0.20f, 0f, 0.08f, 1f),
          ),
      )
      onComplete()
    }
  }

  val wordmarkText =
    remember {
      buildAnnotatedString {
        withStyle(SpanStyle(color = InkPrimary, fontWeight = FontWeight.Bold)) { append("My") }
        withStyle(
          SpanStyle(
            brush = Brush.horizontalGradient(listOf(GeminiBlue, GeminiBlueLight)),
            fontWeight = FontWeight.Bold,
          )
        ) {
          append("Flow")
        }
      }
    }

  val buttonBorderBrush =
    remember {
      Brush.horizontalGradient(
        colors = listOf(GeminiBlue.copy(alpha = 0.72f), GeminiBlueLight, GeminiBlue.copy(alpha = 0.72f))
      )
    }

  val buttonFillBrush =
    remember {
      Brush.radialGradient(
        colors = listOf(Color(0xFF1A2945), ObsidianGlassSurface.copy(alpha = 0.94f))
      )
    }

  val exitVal = exitProgress.value
  val uiFade = (1f - (exitVal / 0.35f)).coerceIn(0f, 1f)
  val bgFade = (1f - exitVal.pow(1.8f)).coerceIn(0f, 1f)

  Dialog(
    onDismissRequest = triggerExit,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer { alpha = bgFade }
          .background(MonolithBlack)
          .testTag("welcome_onboarding_dialog"),
      contentAlignment = Alignment.Center,
    ) {
      HiFiAmbientRibbonBackdrop(alpha = 0.14f)

      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 500.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // 1. ENCABEZADO (se disuelve al iniciar el zoom hiperdinámico)
        Spacer(modifier = Modifier.height(14.dp))
        Column(
          modifier =
            Modifier.fillMaxWidth().graphicsLayer {
              alpha = uiFade
              translationY = -exitVal * 46f
            },
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "BIENVENIDO A",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 2.8.sp,
            color = TitaniumAccent.copy(alpha = 0.78f),
          )
          Text(
            text = wordmarkText,
            fontFamily = FontFamily.SansSerif,
            fontSize = 44.sp,
            lineHeight = 48.sp,
            letterSpacing = (-1.0).sp,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Tu música, en alta precisión.",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = InkSecondary,
            textAlign = TextAlign.Center,
          )
        }

        // 2. ESCENARIO CENTRAL 3D: Infinito de cristal + circuitos sutiles Google
        WelcomeInfinity3DStage(
          ambientPhase = ambientPhaseState.value,
          exitProgress = exitVal,
          staticVisualMode = staticVisualMode,
          modifier = Modifier.fillMaxWidth().weight(1f),
        )

        // 3. FRANJA COMPACTA DE 3 PILARES (se disuelve al iniciar el zoom)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .graphicsLayer {
                alpha = uiFade
                translationY = exitVal * 38f
              }
              .clip(RoundedCornerShape(18.dp))
              .background(ObsidianGlassSurface.copy(alpha = 0.80f))
              .border(0.75.dp, MonolithHairline, RoundedCornerShape(18.dp))
              .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WelcomePillarCompactRow(
            icon = Icons.Outlined.GraphicEq,
            title = "Audio Pro DSP Zero-GC",
          )
          WelcomePillarCompactRow(
            icon = Icons.Outlined.Podcasts,
            title = "Streaming directo con Audius",
          )
          WelcomePillarCompactRow(
            icon = Icons.Outlined.AutoAwesome,
            title = "Viernes AI híbrido",
          )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // 4. BOTÓN PROTAGONISTA "Comenzar →" en cristal oscuro con aro Azul Gemini
        val pillShape = RoundedCornerShape(50)
        Row(
          modifier =
            Modifier.graphicsLayer {
                alpha = uiFade
                scaleX = 1f - exitVal * 0.14f
                scaleY = 1f - exitVal * 0.14f
                translationY = exitVal * 52f
              }
              .shadow(
                elevation = 18.dp,
                shape = pillShape,
                ambientColor = GeminiBlue,
                spotColor = GeminiBlue,
              )
              .clip(pillShape)
              .background(buttonFillBrush)
              .border(1.25.dp, buttonBorderBrush, pillShape)
              .obsidianContourShimmer(
                cornerRadius = 28.dp,
                intensity = if (staticVisualMode || isExiting) 0f else 0.90f,
                enabled = !staticVisualMode && !isExiting,
              )
              .obsidianPress(targetScale = 0.95f, role = Role.Button, onClick = triggerExit)
              .padding(horizontal = 34.dp, vertical = 14.dp)
              .testTag("welcome_onboarding_start_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = "Comenzar",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.5.sp,
            letterSpacing = 0.2.sp,
            color = InkPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = GeminiBlueLight,
            modifier = Modifier.size(18.dp),
          )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 5. PIE DISCRETO
        Text(
          text = "Audio Hi-Fi · v${BuildConfig.VERSION_NAME}",
          fontFamily = FontFamily.SansSerif,
          fontSize = 11.5.sp,
          letterSpacing = 0.4.sp,
          color = InkMuted,
          modifier = Modifier.graphicsLayer { alpha = uiFade },
        )
      }
    }
  }
}

@Composable
private fun WelcomePillarCompactRow(
  icon: ImageVector,
  title: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = GeminiBlueLight,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = title,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 12.5.sp,
      color = InkPrimary.copy(alpha = 0.90f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

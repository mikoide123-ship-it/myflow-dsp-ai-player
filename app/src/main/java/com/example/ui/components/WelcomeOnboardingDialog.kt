package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithCanvas
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent

/**
 * Diálogo compacto de bienvenida / guía rápida en estética Obsidian Monolith.
 * Se muestra automáticamente en el primer arranque (`hasSeenWelcomeOnboarding == false`)
 * y puede reactivarse manualmente en cualquier momento desde Ajustes.
 */
@Composable
fun WelcomeOnboardingDialog(
  onComplete: () -> Unit,
) {
  val cardShape = RoundedCornerShape(24.dp)

  Dialog(
    onDismissRequest = onComplete,
    properties = DialogProperties(usePlatformDefaultWidth = true),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(cardShape)
          .background(MonolithCanvas)
          .border(0.75.dp, MonolithHairline, cardShape)
          .padding(horizontal = 20.dp, vertical = 20.dp)
          .testTag("welcome_onboarding_dialog"),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Encabezado sobrio Obsidian Monolith + micro-acento RoseQuartz (<= 2%)
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          RoseQuartzLiveDot(dotSize = 5.dp, haloSize = 12.dp)
          Text(
            text = "BIENVENIDO A MYFLOW",
            style = SectionOverlineStyle,
            color = TitaniumAccent,
          )
        }
        Text(
          text = "Audio de alta precisión en tu bolsillo",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.SemiBold,
          fontSize = 18.sp,
          lineHeight = 23.sp,
          letterSpacing = (-0.25).sp,
          color = InkPrimary,
        )
        Text(
          text = "Tres pilares diseñados para sonar limpio, responder al instante y cuidar tu batería.",
          fontFamily = FontFamily.SansSerif,
          fontSize = 12.sp,
          lineHeight = 16.5.sp,
          color = InkMuted,
        )
      }

      // 3 capacidades clave
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OnboardingCapabilityRow(
          icon = Icons.Outlined.GraphicEq,
          title = "Audio Pro DSP Zero-GC",
          description =
            "Ecualizador de 10 bandas, Pre-Amp inteligente, limitador Soft-Knee y THX 360° sin cortes.",
        )
        OnboardingCapabilityRow(
          icon = Icons.Outlined.Podcasts,
          title = "Streaming directo con Audius",
          description =
            "Explora tendencias y busca música gratis al instante, sin depender de claves de IA.",
        )
        OnboardingCapabilityRow(
          icon = Icons.Outlined.AutoAwesome,
          title = "Viernes AI híbrido",
          description =
            "Carril local de 0 tokens para géneros y Modo DJ, más calibración acústica con Gemini.",
        )
      }

      // CTA principal en IvoryAccent sobre MonolithBlack
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(IvoryAccent)
            .obsidianPress(targetScale = 0.97f, role = Role.Button, onClick = onComplete)
            .testTag("welcome_onboarding_start_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Empezar",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.5.sp,
          color = MonolithBlack,
        )
      }
    }
  }
}

@Composable
private fun OnboardingCapabilityRow(
  icon: ImageVector,
  title: String,
  description: String,
) {
  val rowShape = RoundedCornerShape(14.dp)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(rowShape)
        .background(MonolithSurface)
        .border(0.75.dp, MonolithHairline, rowShape)
        .padding(horizontal = 12.dp, vertical = 11.dp),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(11.dp),
  ) {
    Box(
      modifier =
        Modifier.size(34.dp)
          .clip(CircleShape)
          .background(MonolithSurfaceActive)
          .border(0.75.dp, MonolithHairline, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(17.dp),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = description,
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.5.sp,
        lineHeight = 15.5.sp,
        color = InkSecondary,
      )
    }
  }
}

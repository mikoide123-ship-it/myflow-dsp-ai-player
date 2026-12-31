package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.DspTelemetryState
import com.example.model.DspSettings
import com.example.model.EqPreset
import com.example.model.Track
import com.example.model.TrackSource
import com.example.model.ViernesMood
import com.example.ui.screens.cleanPresetDisplayName
import com.example.ui.screens.moodDisplayTitle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithHairlineStrong
import com.example.ui.theme.MonolithSelectedSurface
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent

/**
 * Hoja modal monocromática "Perfil de sonido" en Obsidian Monolith.
 * Presenta el origen del audio y el ajuste acústico activo en lenguaje claro, sin jerga técnica.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioQualityBottomSheet(
  track: Track?,
  dspSettings: DspSettings,
  eqPresets: List<EqPreset>,
  dspTelemetry: DspTelemetryState = DspTelemetryState(),
  onOpenStudio: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val activePreset = eqPresets.firstOrNull { it.id == dspSettings.activePresetId }
  val activePresetName =
    when {
      !dspSettings.dspEnabled -> "DSP Bypass"
      activePreset != null -> cleanPresetDisplayName(activePreset)
      dspSettings.activePresetId == "manual" -> "Personalizado"
      else -> "Flat"
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MonolithSurface,
    contentColor = InkPrimary,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "PERFIL DE SONIDO",
          style = SectionOverlineStyle,
        )
        Text(
          text = track?.title ?: "Audio activo",
          style = MaterialTheme.typography.titleLarge,
          color = InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      SoundDetailRow(
        icon = Icons.Outlined.Album,
        title = "Origen de reproducción",
        detail =
          when {
            track == null -> "Biblioteca local"
            track.source == TrackSource.STREAM -> "Emisora en vivo"
            else -> "Archivo en el dispositivo"
          },
      )

      HorizontalDivider(thickness = 0.75.dp, color = MonolithDivider)

      val spatialSummary =
        when {
          !dspSettings.dspEnabled -> "Motor DSP en bypass"
          dspSettings.spatialSurroundEnabled ->
            "Virtualizer THX 360° al ${dspSettings.spatialStrength / 10}%"
          else -> "Estéreo natural"
        }
      val bassSummary =
        if (dspSettings.dspEnabled && dspSettings.bassBoostEnabled && dspSettings.bassBoostStrength > 0) {
          " · Bass Boost al ${dspSettings.bassBoostStrength / 10}%"
        } else {
          ""
        }
      val protectionSummary =
        if (dspSettings.dspEnabled && dspTelemetry.isLimiterActive) " · Limitador activo" else ""

      SoundDetailRow(
        icon = Icons.Outlined.SurroundSound,
        title = "Perfil acústico · $activePresetName",
        detail = "$spatialSummary$bassSummary$protectionSummary",
      )

      Spacer(modifier = Modifier.height(2.dp))

      Button(
        onClick = {
          onDismiss()
          onOpenStudio()
        },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = com.example.ui.theme.GoogleBlueAccent,
            contentColor = MonolithBlack,
          ),
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quality_sheet_open_studio"),
      ) {
        Icon(
          imageVector = Icons.Filled.GraphicEq,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Ajustar sonido", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun SoundDetailRow(
  icon: ImageVector,
  title: String,
  detail: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier =
        Modifier.size(40.dp)
          .clip(CircleShape)
          .background(MonolithSurfaceActive)
          .border(0.75.dp, MonolithHairline, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(20.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = InkSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Hoja modal rápida de Viernes accesible desde el dock del Reproductor.
 * Sigue estrictamente el mismo lenguaje monocromático de la pantalla principal de Viernes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViernesQuickBottomSheet(
  selectedMood: ViernesMood,
  @Suppress("UNUSED_PARAMETER") crossfadeSeconds: Int,
  onStartMoodMix: (ViernesMood) -> Unit,
  onOpenFullViernes: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MonolithSurface,
    contentColor = InkPrimary,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "VIERNES",
          style = SectionOverlineStyle,
        )
        Text(
          text = "Cambiar ambiente",
          style = MaterialTheme.typography.titleLarge,
          color = InkPrimary,
        )
        Text(
          text = "Mezcla fluida adaptada a tu momento",
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
        )
      }

      val rows = ViernesMood.entries.chunked(2)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            pair.forEach { mood ->
              val isCurrent = mood == selectedMood
              val icon =
                when (mood) {
                  ViernesMood.WORKOUT -> Icons.Outlined.FitnessCenter
                  ViernesMood.DRIVE -> Icons.Outlined.DirectionsCar
                  ViernesMood.FOCUS -> Icons.Outlined.Psychology
                  ViernesMood.PARTY -> Icons.Outlined.Celebration
                }
              val subtitle =
                when (mood) {
                  ViernesMood.WORKOUT -> "Ritmo constante"
                  ViernesMood.DRIVE -> "Ruta sin pausa"
                  ViernesMood.FOCUS -> "Calma y claridad"
                  ViernesMood.PARTY -> "Energía continua"
                }

              Surface(
                modifier =
                  Modifier.weight(1f)
                    .testTag("viernes_quick_${mood.name.lowercase()}")
                    .border(
                      width = if (isCurrent) 1.dp else 0.75.dp,
                      color = if (isCurrent) MonolithHairlineStrong else MonolithHairline,
                      shape = RoundedCornerShape(16.dp),
                    )
                    .clickable {
                      onStartMoodMix(mood)
                      onDismiss()
                    },
                color = if (isCurrent) MonolithSelectedSurface else MonolithSurfaceActive,
                shape = RoundedCornerShape(16.dp),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isCurrent) Color.White else TitaniumAccent,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = moodDisplayTitle(mood),
                      style = MaterialTheme.typography.titleMedium,
                      color = InkPrimary,
                      maxLines = 1,
                    )
                    Text(
                      text = subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = InkMuted,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }

      TextButton(
        onClick = {
          onDismiss()
          onOpenFullViernes()
        },
        modifier = Modifier.align(Alignment.CenterHorizontally),
      ) {
        Text("Ver sesión completa en Viernes", color = IvoryAccent)
      }
    }
  }
}

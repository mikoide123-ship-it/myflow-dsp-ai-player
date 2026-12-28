package com.example.ui.screens

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SpatialAudioOff
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.DspPresets
import com.example.audio.DspTelemetryState
import com.example.model.AudioOutputCategory
import com.example.model.AudioOutputDeviceInfo
import com.example.model.EqPreset
import com.example.ui.ProMusicUiState
import com.example.ui.components.EqualizerCanvas
import com.example.ui.components.HiFiAmbientRibbonBackdrop
import com.example.ui.components.ObsidianSlider
import com.example.ui.components.SaveEqPresetDialog
import com.example.ui.theme.DarkObsidianBlack
import com.example.ui.theme.DarkObsidianCanvas
import com.example.ui.theme.DarkObsidianSurface
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueBorderSubtle
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithHairlineSelected
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pantalla de control DSP de MyFlow bajo la estética Obsidian Hi-Fi + Azul Gemini.
 * Conecta directamente al motor Zero-GC de 10 bandas, Bass Boost, Virtualizer THX 360°
 * y el `audioSessionId` activo de [com.example.audio.DspController].
 */
@Composable
fun AudioStudioScreen(
  uiState: ProMusicUiState,
  dspTelemetry: DspTelemetryState = DspTelemetryState(),
  onSelectPreset: (EqPreset) -> Unit,
  onUpdateBand: (Int, Int) -> Unit,
  onSaveCustomPreset: (String) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onSetBassBoost: (Int) -> Unit,
  onSetSpatialEnabled: (Boolean) -> Unit,
  onSetSpatialStrength: (Int) -> Unit,
  onSetSpatialMode: (com.example.model.SpatialMode) -> Unit = {},
  onSetPreAmpDb: (Float) -> Unit = {},
  onSetAutoPreAmpEnabled: (Boolean) -> Unit = {},
  onSetCrossfadeSeconds: (Int) -> Unit,
  onSetGaplessEnabled: (Boolean) -> Unit,
  onSetDspEnabled: (Boolean) -> Unit = {},
  onSetEqEnabled: (Boolean) -> Unit = {},
  onSetBassBoostEnabled: (Boolean) -> Unit = {},
  onResetEqToFlat: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val dsp = uiState.dspSettings
  val outputDevice = uiState.audioOutputDevice
  val activeSessionId =
    uiState.playback.activeAudioSessionId.takeIf { it > 0 } ?: dspTelemetry.activeAudioSessionId
  val displayPresets =
    remember(uiState.eqPresets) {
      uiState.eqPresets.ifEmpty { DspPresets.toEqPresets() }
    }
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  var showSavePresetDialog by remember { mutableStateOf(false) }
  var showSystemAudioTip by rememberSaveable { mutableStateOf(true) }

  Box(modifier = modifier.fillMaxSize().background(DarkObsidianBlack).testTag("dsp_control_screen")) {
    HiFiAmbientRibbonBackdrop(alpha = 0.16f)

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(bottom = 184.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(26.dp),
      ) {
        // 1. Encabezado editorial Dark Obsidian + badge de sesión de audio activa
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Control DSP",
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
              color = InkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Motor Zero-GC de 10 bandas · THX 360°",
              style = MaterialTheme.typography.bodyMedium,
              color = InkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val sessionBadgeText =
            when {
              !dsp.dspEnabled -> "DSP Bypass"
              activeSessionId > 0 -> "Sesión #$activeSessionId"
              else -> "Zero-GC Activo"
            }
          val sessionDotColor =
            when {
              !dsp.dspEnabled -> InkTertiary
              activeSessionId > 0 -> GeminiBlueLight
              dspTelemetry.peakEnergy > 0.04f -> GeminiBlue
              else -> TitaniumAccent
            }

          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(DarkObsidianSurface)
                .border(0.75.dp, if (dsp.dspEnabled) GeminiBlueBorderSubtle else MonolithHairline, RoundedCornerShape(50))
                .padding(horizontal = 11.dp, vertical = 6.dp)
                .testTag("dsp_session_badge"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier.size(6.dp).clip(CircleShape).background(sessionDotColor)
            )
            Text(
              text = sessionBadgeText,
              style = MaterialTheme.typography.labelMedium,
              color = if (dsp.dspEnabled) InkPrimary else InkSecondary,
              maxLines = 1,
            )
          }
        }

        // 1b. Chip discreto de dispositivo de salida y perfil automático
        AudioOutputDeviceChip(
          device = outputDevice,
          modifier = Modifier.padding(horizontal = 20.dp),
        )

        // 1b2. Comparador instantáneo A/B (DSP activo vs Bypass plano)
        DspAbComparatorBar(
          dspEnabled = dsp.dspEnabled,
          activeModeLabel =
            if (dsp.spatialSurroundEnabled) dsp.spatialMode.label else "EQ 10B",
          onSelectDspEnabled = { enabled ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSetDspEnabled(enabled)
          },
          modifier = Modifier.padding(horizontal = 20.dp),
        )

        // 1c. Recomendación descartable sobre Dolby Atmos / mejoras del sistema
        if (showSystemAudioTip) {
          SystemAudioEnhancementTipCard(
            onOpenSystemAudio = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              val panelIntent =
                Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                  putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                  putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
              val openedPanel = runCatching { context.startActivity(panelIntent) }.isSuccess
              if (!openedPanel) {
                runCatching {
                  context.startActivity(
                    Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                  )
                }
              }
            },
            onDismiss = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showSystemAudioTip = false
            },
            modifier = Modifier.padding(horizontal = 20.dp),
          )
        }

        // 2. Interruptores rápidos de módulos DSP (Master, EQ 10B, Bass Boost, Virtualizer)
        Column(
          modifier = Modifier.padding(horizontal = 20.dp).testTag("dsp_quick_switches"),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "INTERRUPTORES RÁPIDOS",
            style = SectionOverlineStyle,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            DspQuickSwitchCard(
              title = "Motor DSP",
              subtitle = if (dsp.dspEnabled) "Zero-GC activo" else "En bypass",
              icon = Icons.Outlined.PowerSettingsNew,
              checked = dsp.dspEnabled,
              enabled = true,
              accentActive = GeminiBlue,
              onCheckedChange = onSetDspEnabled,
              switchTestTag = "dsp_master_switch",
              modifier = Modifier.weight(1f),
            )
            DspQuickSwitchCard(
              title = "EQ 10 Bandas",
              subtitle = if (dsp.dspEnabled && dsp.eqEnabled) "31Hz – 16kHz" else "Desactivado",
              icon = Icons.Outlined.Equalizer,
              checked = dsp.eqEnabled,
              enabled = dsp.dspEnabled,
              accentActive = GeminiBlueLight,
              onCheckedChange = onSetEqEnabled,
              switchTestTag = "dsp_eq_switch",
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            DspQuickSwitchCard(
              title = "Bass Boost",
              subtitle =
                if (dsp.dspEnabled && dsp.bassBoostEnabled) "${dsp.bassBoostStrength / 10}% activo"
                else "Apagado",
              icon = Icons.Outlined.Speaker,
              checked = dsp.bassBoostEnabled,
              enabled = dsp.dspEnabled,
              accentActive = TitaniumAccent,
              onCheckedChange = onSetBassBoostEnabled,
              switchTestTag = "dsp_bass_boost_switch",
              modifier = Modifier.weight(1f),
            )
            DspQuickSwitchCard(
              title = "Virtualizer",
              subtitle =
                if (dsp.dspEnabled && dsp.spatialSurroundEnabled) "THX 360° · ${dsp.spatialStrength / 10}%"
                else "Estéreo base",
              icon = Icons.Outlined.SurroundSound,
              checked = dsp.spatialSurroundEnabled,
              enabled = dsp.dspEnabled,
              accentActive = TitaniumAccent,
              onCheckedChange = onSetSpatialEnabled,
              switchTestTag = "dsp_virtualizer_quick_switch",
              modifier = Modifier.weight(1f),
            )
          }
        }

        // 3. Selector de presets acústicos incluyendo perfiles THX 360°
        Column(
          modifier = Modifier.testTag("dsp_preset_selector"),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "PRESETS ACÚSTICOS · THX 360°",
              style = SectionOverlineStyle,
            )
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(DarkObsidianCanvas)
                  .border(0.5.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(50))
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onResetEqToFlat()
                  }
                  .padding(horizontal = 10.dp, vertical = 4.dp)
                  .testTag("eq_reset_flat_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = "Restablecer a Flat",
                tint = InkSecondary,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = "Flat",
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary,
              )
            }
          }

          LazyRow(
            modifier = Modifier.fillMaxWidth().testTag("dsp_preset_lazy_row"),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            items(displayPresets, key = { it.id }) { preset ->
              val isSelected = dsp.activePresetId == preset.id
              val bgColor by
                animateColorAsState(
                  targetValue = if (isSelected) IvoryAccent else Color(0xFF0B0B0E),
                  animationSpec = tween(200),
                  label = "preset_bg_${preset.id}",
                )
              val fgColor by
                animateColorAsState(
                  targetValue = if (isSelected) MonolithBlack else InkSecondary,
                  animationSpec = tween(200),
                  label = "preset_fg_${preset.id}",
                )
              val borderColor by
                animateColorAsState(
                  targetValue =
                    when {
                      isSelected -> IvoryAccent
                      preset.isThx360Profile -> Color.White.copy(alpha = 0.10f)
                      else -> Color.White.copy(alpha = 0.055f)
                    },
                  animationSpec = tween(200),
                  label = "preset_border_${preset.id}",
                )

              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(50))
                    .background(bgColor)
                    .border(0.5.dp, borderColor, RoundedCornerShape(50))
                    .clickable {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onSelectPreset(preset)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("eq_preset_${preset.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (preset.isThx360Profile) {
                  Text(
                    text = "360°",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MonolithBlack else GeminiBlueLight,
                    maxLines = 1,
                  )
                }
                Text(
                  text = cleanPresetDisplayName(preset),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                  color = fgColor,
                  maxLines = 1,
                )
                if (preset.isCustom) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Eliminar perfil",
                    tint = fgColor.copy(alpha = 0.7f),
                    modifier =
                      Modifier.size(14.dp).clickable { onDeleteCustomPreset(preset.id) },
                  )
                }
              }
            }

            item {
              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(50))
                    .background(DarkObsidianCanvas)
                    .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
                    .clickable { showSavePresetDialog = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("save_eq_preset_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = null,
                  tint = InkPrimary,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Guardar",
                  style = MaterialTheme.typography.labelLarge,
                  color = InkPrimary,
                  maxLines = 1,
                )
              }
            }
          }

          Text(
            text = cleanPresetDescription(dsp.activePresetId),
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
        }

        // 4. Ecualizador de 10 bandas con sliders verticales precisos + telemetría estéreo
        Column(
          modifier = Modifier.padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          EqualizerCanvas(
            bandLevelsMb = dsp.bandLevelsMb,
            onUpdateBand = onUpdateBand,
            enabled = dsp.dspEnabled && dsp.eqEnabled,
          )

          Surface(
            color = DarkObsidianSurface,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(14.dp)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                MonolithLevelBar(label = "I", level = dspTelemetry.rmsLeft, accent = IvoryAccent)
                MonolithLevelBar(label = "D", level = dspTelemetry.rmsRight, accent = TitaniumAccent)
              }
              Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.testTag("limiter_active_indicator"),
              ) {
                Text(
                  text = "LIMITER",
                  style = SectionOverlineStyle,
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(6.dp)
                        .clip(CircleShape)
                        .background(
                          if (dspTelemetry.isLimiterActive) GeminiBlueLight
                          else TitaniumAccent.copy(alpha = 0.55f)
                        )
                  )
                  Text(
                    text =
                      if (dspTelemetry.isLimiterActive) {
                        val grText = String.format(Locale.US, "-%.1f dB", dspTelemetry.gainReductionDb)
                        "Limiter activo ($grText)"
                      } else {
                        "Sin recorte"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (dspTelemetry.isLimiterActive) FontWeight.Medium else FontWeight.Normal,
                    color = if (dspTelemetry.isLimiterActive) GeminiBlueLight else InkSecondary,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          // Tarjeta de Pre-Amp y protección acústica Soft-Knee
          Surface(
            color = DarkObsidianSurface,
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp))
                .alpha(if (dsp.dspEnabled) 1f else 0.55f),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(DarkObsidianCanvas)
                      .border(0.75.dp, MonolithHairline, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = if (dspTelemetry.isLimiterActive) GeminiBlueLight else InkPrimary,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Pre-Amp y protección",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Ganancia previa y limitador Soft-Knee (-0.3 dBFS)",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = String.format(Locale.US, "%+.1f dB", dsp.preAmpDb),
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = if (dsp.preAmpDb > 0.1f) GeminiBlueLight else InkPrimary,
                )
              }

              ObsidianSlider(
                value = dsp.preAmpDb,
                valueRange = -12.0f..6.0f,
                enabled = dsp.dspEnabled,
                onValueChange = { raw ->
                  val stepped = (raw * 2f).roundToInt() / 2f
                  onSetPreAmpDb(stepped.coerceIn(-12.0f, 6.0f))
                },
                accentColor = GeminiBlueLight,
                modifier = Modifier.testTag("preamp_slider"),
              )

              HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(
                  modifier = Modifier.weight(1f).padding(end = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Auto-PreAmp",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (dsp.autoPreAmpEnabled) {
                        val hr = String.format(Locale.US, "%.1f dB", dspTelemetry.activeHeadroomDb)
                        "Compensa picos del EQ automáticamente ($hr)"
                      } else {
                        "Control manual puro de ganancia previa"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Switch(
                  checked = dsp.autoPreAmpEnabled,
                  enabled = dsp.dspEnabled,
                  onCheckedChange = onSetAutoPreAmpEnabled,
                  colors = monolithSwitchColors(),
                  modifier = Modifier.testTag("auto_preamp_switch"),
                )
              }
            }
          }
        }

        // 5. Controles de precisión: Virtualizer THX 360° y Bass Boost
        Column(
          modifier = Modifier.padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(text = "BASS BOOST Y VIRTUALIZER", style = SectionOverlineStyle)

          // Virtualizer / THX 360°
          Surface(
            color = DarkObsidianSurface,
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp))
                .alpha(if (dsp.dspEnabled) 1f else 0.55f),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(DarkObsidianCanvas)
                      .border(0.75.dp, MonolithHairline, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector =
                      if (dsp.spatialSurroundEnabled) Icons.Outlined.SurroundSound
                      else Icons.Outlined.SpatialAudioOff,
                    contentDescription = null,
                    tint = if (dsp.spatialSurroundEnabled && dsp.dspEnabled) InkPrimary else InkTertiary,
                    modifier = Modifier.size(20.dp),
                  )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Virtualizer · ${dsp.spatialMode.label}",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Escena espacial multi-modo (3D · 360° · THX · Auditorio)",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Switch(
                  checked = dsp.spatialSurroundEnabled,
                  enabled = dsp.dspEnabled,
                  onCheckedChange = onSetSpatialEnabled,
                  colors = monolithSwitchColors(),
                  modifier = Modifier.testTag("spatial_360_switch"),
                )
              }

              // Selector compacto de modo espacial (3D | 360° | THX | Auditorio)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                com.example.model.SpatialMode.entries.forEach { mode ->
                  val isSelected = dsp.spatialMode == mode
                  val pillEnabled = dsp.dspEnabled && dsp.spatialSurroundEnabled
                  Box(
                    modifier =
                      Modifier.weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                          when {
                            isSelected && pillEnabled -> IvoryAccent
                            isSelected -> MonolithSurfaceActive
                            else -> DarkObsidianCanvas
                          }
                        )
                        .border(
                          width = 0.75.dp,
                          color = if (isSelected && pillEnabled) IvoryAccent else MonolithHairline,
                          shape = RoundedCornerShape(10.dp),
                        )
                        .clickable(enabled = pillEnabled) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onSetSpatialMode(mode)
                        }
                        .padding(vertical = 8.dp)
                        .testTag("spatial_mode_${mode.id}"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = mode.shortLabel,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                      color =
                        when {
                          isSelected && pillEnabled -> MonolithBlack
                          pillEnabled -> InkPrimary
                          else -> InkTertiary
                        },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                ObsidianSlider(
                  value = dsp.spatialStrength.toFloat(),
                  valueRange = 0f..1000f,
                  enabled = dsp.dspEnabled && dsp.spatialSurroundEnabled,
                  onValueChange = { onSetSpatialStrength(it.roundToInt()) },
                  accentColor = TitaniumAccent,
                  modifier = Modifier.weight(1f).testTag("spatial_strength_slider"),
                )
                Text(
                  text = "${dsp.spatialStrength / 10}%",
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (dsp.dspEnabled && dsp.spatialSurroundEnabled) InkPrimary else InkTertiary,
                  modifier = Modifier.width(36.dp),
                )
              }
            }
          }

          // Bass Boost
          Surface(
            color = DarkObsidianSurface,
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp))
                .alpha(if (dsp.dspEnabled) 1f else 0.55f),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(DarkObsidianCanvas)
                      .border(0.75.dp, MonolithHairline, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.GraphicEq,
                    contentDescription = null,
                    tint = if (dsp.bassBoostEnabled && dsp.dspEnabled) InkPrimary else InkTertiary,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Bass Boost",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                  )
                  Text(
                    text = "Sub-Bass 60 Hz y refuerzo armónico THX Punch",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Switch(
                  checked = dsp.bassBoostEnabled,
                  enabled = dsp.dspEnabled,
                  onCheckedChange = onSetBassBoostEnabled,
                  colors = monolithSwitchColors(),
                  modifier = Modifier.testTag("bass_boost_card_switch"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                ObsidianSlider(
                  value = dsp.bassBoostStrength.toFloat(),
                  valueRange = 0f..1000f,
                  enabled = dsp.dspEnabled && dsp.bassBoostEnabled,
                  onValueChange = { onSetBassBoost(it.roundToInt()) },
                  accentColor = TitaniumAccent,
                  modifier = Modifier.weight(1f).testTag("bass_boost_slider"),
                )
                Text(
                  text = "${dsp.bassBoostStrength / 10}%",
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (dsp.dspEnabled && dsp.bassBoostEnabled) InkPrimary else InkTertiary,
                  modifier = Modifier.width(36.dp),
                )
              }
            }
          }
        }

        // 6. Transiciones y continuidad
        Column(
          modifier = Modifier.padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(text = "REPRODUCCIÓN", style = SectionOverlineStyle)

          Surface(
            color = DarkObsidianSurface,
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp)),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(DarkObsidianCanvas)
                      .border(0.75.dp, MonolithHairline, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = InkPrimary,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Transición entre canciones",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                  )
                  Text(
                    text = "Enlaza el final y el inicio de forma fluida",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = if (dsp.crossfadeSeconds == 0) "No" else "${dsp.crossfadeSeconds} s",
                  style = MaterialTheme.typography.bodySmall,
                  color = InkPrimary,
                )
              }

              ObsidianSlider(
                value = dsp.crossfadeSeconds.toFloat(),
                valueRange = 0f..12f,
                onValueChange = { onSetCrossfadeSeconds(it.roundToInt()) },
                accentColor = TitaniumAccent,
                modifier = Modifier.testTag("crossfade_slider"),
              )

              HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(
                  modifier = Modifier.weight(1f).padding(end = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Reproducción continua",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Elimina silencios entre pistas de un álbum",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Switch(
                  checked = dsp.gaplessEnabled,
                  onCheckedChange = onSetGaplessEnabled,
                  colors = monolithSwitchColors(),
                  modifier = Modifier.testTag("gapless_switch"),
                )
              }
            }
          }
        }
      }
    }
  }

  if (showSavePresetDialog) {
    SaveEqPresetDialog(
      onDismiss = { showSavePresetDialog = false },
      onSave = onSaveCustomPreset,
    )
  }
}

@Composable
private fun DspQuickSwitchCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  checked: Boolean,
  enabled: Boolean,
  accentActive: Color,
  onCheckedChange: (Boolean) -> Unit,
  switchTestTag: String,
  modifier: Modifier = Modifier,
) {
  val isActive = enabled && checked
  val borderColor by
    animateColorAsState(
      targetValue = if (isActive) MonolithHairlineSelected else MonolithHairline,
      animationSpec = tween(180),
      label = "quick_switch_border_$switchTestTag",
    )

  Surface(
    color = DarkObsidianSurface,
    shape = RoundedCornerShape(16.dp),
    modifier =
      modifier
        .border(0.75.dp, borderColor, RoundedCornerShape(16.dp))
        .clip(RoundedCornerShape(16.dp))
        .clickable(enabled = enabled) { onCheckedChange(!checked) }
        .alpha(if (enabled) 1f else 0.50f),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(DarkObsidianCanvas)
              .border(0.75.dp, MonolithHairline, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (isActive) accentActive else InkTertiary,
            modifier = Modifier.size(17.dp),
          )
        }
        Switch(
          checked = checked,
          enabled = enabled,
          onCheckedChange = onCheckedChange,
          colors = monolithSwitchColors(),
          modifier = Modifier.testTag(switchTestTag),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = if (isActive) InkPrimary else InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = if (isActive) InkSecondary else InkTertiary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun AudioOutputDeviceChip(
  device: AudioOutputDeviceInfo,
  modifier: Modifier = Modifier,
) {
  val icon =
    when (device.category) {
      AudioOutputCategory.SPEAKER -> Icons.Outlined.Speaker
      AudioOutputCategory.WIRED -> Icons.Outlined.Headphones
      AudioOutputCategory.BLUETOOTH -> Icons.Outlined.BluetoothAudio
      AudioOutputCategory.USB -> Icons.Outlined.Usb
    }
  val subtitle =
    if (device.isAutoProfileActive) {
      "Salida: ${device.category.label} · Perfil automático"
    } else {
      "Salida: ${device.category.label} · ${device.deviceName}"
    }

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(50))
        .background(DarkObsidianSurface)
        .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
        .padding(horizontal = 12.dp, vertical = 7.dp)
        .testTag("audio_output_device_chip"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = "Dispositivo de salida activo",
      tint = if (device.isAutoProfileActive) GeminiBlueLight else TitaniumAccent,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.labelMedium,
      color = InkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    if (device.isAutoProfileActive) {
      Box(
        modifier =
          Modifier.size(5.dp)
            .clip(CircleShape)
            .background(GeminiBlueLight)
      )
    }
  }
}

@Composable
private fun monolithSwitchColors() =
  SwitchDefaults.colors(
    checkedThumbColor = MonolithBlack,
    checkedTrackColor = GeminiBlueLight,
    uncheckedThumbColor = InkSecondary,
    uncheckedTrackColor = DarkObsidianCanvas,
    uncheckedBorderColor = MonolithHairline,
    disabledCheckedThumbColor = MonolithBlack,
    disabledCheckedTrackColor = MonolithSurfaceActive,
    disabledUncheckedThumbColor = InkTertiary,
    disabledUncheckedTrackColor = DarkObsidianCanvas,
  )

@Composable
private fun MonolithLevelBar(
  label: String,
  level: Float,
  accent: Color,
) {
  val fraction = (level * 1.65f).coerceIn(0f, 1f)
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = InkTertiary,
      modifier = Modifier.width(12.dp),
    )
    Box(
      modifier =
        Modifier.weight(1f)
          .height(4.dp)
          .clip(RoundedCornerShape(50))
          .background(DarkObsidianCanvas)
    ) {
      if (fraction > 0.01f) {
        Box(
          modifier =
            Modifier.fillMaxWidth(fraction)
              .height(4.dp)
              .clip(RoundedCornerShape(50))
              .background(accent)
        )
      }
    }
  }
}

internal fun cleanPresetDisplayName(preset: EqPreset): String {
  if (preset.isCustom) return preset.name
  return when (preset.id) {
    DspPresets.ID_FLAT -> "Flat"
    DspPresets.ID_SPATIAL_CINEMA, "cine_inmersivo" -> "Spatial Cinema"
    DspPresets.ID_BASS_ARENA, "bass_boost" -> "Bass Arena"
    DspPresets.ID_VOCAL_CLARITY, "vocal" -> "Vocal Clarity"
    "thx_360" -> "THX 360° Studio"
    "binaural_audifonos" -> "Binaural"
    "electronica" -> "Electrónica"
    "regional" -> "Regional"
    "salsa" -> "Salsa"
    else -> preset.name
  }
}

internal fun cleanPresetDescription(presetId: String): String =
  when (presetId) {
    DspPresets.ID_FLAT ->
      "Respuesta neutra de estudio sin coloración ni espacialización."
    DspPresets.ID_SPATIAL_CINEMA, "cine_inmersivo" ->
      "THX 360° · Escena cinematográfica amplia, subgraves cálidos y diálogos claros."
    DspPresets.ID_BASS_ARENA, "bass_boost" ->
      "THX 360° · Subgraves profundos de estadio con pegada controlada y espacialidad."
    DspPresets.ID_VOCAL_CLARITY, "vocal" ->
      "THX 360° · Presencia vocal cristalina, medios articulados y aire natural."
    "thx_360" ->
      "THX 360° · Escenario envolvente de referencia con pegada definida en 62 Hz."
    "binaural_audifonos" ->
      "Balance suave con crossfeed ITD/ILD pensado para sesiones largas en auriculares."
    "electronica" ->
      "Graves contundentes y agudos limpios con gran energía."
    "regional" ->
      "Resalta cuerdas, metales y cuerpo en el acompañamiento."
    "salsa" ->
      "Percusión nítida y presencia natural en cada sección."
    "manual" ->
      "Ajuste personalizado en el ecualizador de 10 bandas."
    else -> "Perfil acústico personalizado."
  }

@Composable
private fun SystemAudioEnhancementTipCard(
  onOpenSystemAudio: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardShape = RoundedCornerShape(14.dp)
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(cardShape)
        .background(DarkObsidianSurface)
        .border(0.75.dp, GeminiBlueBorderSubtle, cardShape)
        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        .testTag("dsp_system_audio_tip_card"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(30.dp)
          .clip(CircleShape)
          .background(DarkObsidianCanvas)
          .border(0.75.dp, GeminiBlueBorderSubtle, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.Tune,
        contentDescription = null,
        tint = GeminiBlueLight,
        modifier = Modifier.size(15.dp),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text =
          "Para sentir al máximo THX, 360°, 3D y Epicentro, desactiva Dolby Atmos o mejoras de audio del sistema.",
        style = MaterialTheme.typography.bodySmall,
        color = InkSecondary,
        lineHeight = 15.5.sp,
      )
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .background(DarkObsidianCanvas)
            .border(0.75.dp, GeminiBlueBorderSubtle, RoundedCornerShape(50))
            .clickable(onClick = onOpenSystemAudio)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("dsp_open_system_audio_button"),
      ) {
        Text(
          text = "Ajustes de audio",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Medium,
          color = GeminiBlueLight,
          maxLines = 1,
        )
      }
    }

    Box(
      modifier =
        Modifier.size(30.dp)
          .clip(CircleShape)
          .clickable(onClick = onDismiss)
          .testTag("dsp_dismiss_system_audio_tip"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.Close,
        contentDescription = "Cerrar recomendación",
        tint = InkTertiary,
        modifier = Modifier.size(15.dp),
      )
    }
  }
}

/**
 * Comparador segmentado A/B en Estudio DSP para alternar al instante entre el motor activo
 * (`THX`, `360°`, `3D`, `Auditorio`, `EQ 10B`) y la señal plana (`Bypass`).
 */
@Composable
private fun DspAbComparatorBar(
  dspEnabled: Boolean,
  activeModeLabel: String,
  onSelectDspEnabled: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(DarkObsidianSurface)
        .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp))
        .padding(4.dp)
        .testTag("studio_dsp_ab_bar"),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier.weight(1f)
          .clip(RoundedCornerShape(12.dp))
          .background(if (dspEnabled) GeminiBlue.copy(alpha = 0.22f) else Color.Transparent)
          .border(
            width = if (dspEnabled) 0.75.dp else 0.dp,
            color = if (dspEnabled) GeminiBlueLight.copy(alpha = 0.58f) else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
          )
          .clickable { onSelectDspEnabled(true) }
          .padding(horizontal = 10.dp, vertical = 10.dp)
          .testTag("studio_dsp_ab_active"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.size(6.dp)
            .clip(CircleShape)
            .background(if (dspEnabled) GeminiBlueLight else InkTertiary)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "A · DSP ($activeModeLabel)",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (dspEnabled) FontWeight.SemiBold else FontWeight.Medium,
        color = if (dspEnabled) IvoryAccent else InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Row(
      modifier =
        Modifier.weight(1f)
          .clip(RoundedCornerShape(12.dp))
          .background(if (!dspEnabled) MonolithSurfaceActive else Color.Transparent)
          .border(
            width = if (!dspEnabled) 0.75.dp else 0.dp,
            color = if (!dspEnabled) MonolithHairlineSelected else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
          )
          .clickable { onSelectDspEnabled(false) }
          .padding(horizontal = 10.dp, vertical = 10.dp)
          .testTag("studio_dsp_ab_bypass"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier.size(6.dp)
            .clip(CircleShape)
            .background(if (!dspEnabled) TitaniumAccent else InkTertiary)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "B · Bypass Plano",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (!dspEnabled) FontWeight.SemiBold else FontWeight.Medium,
        color = if (!dspEnabled) IvoryAccent else InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}


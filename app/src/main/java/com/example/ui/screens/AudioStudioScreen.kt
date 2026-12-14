package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Headphones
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.DspTelemetryState
import com.example.model.AudioOutputCategory
import com.example.model.AudioOutputDeviceInfo
import com.example.model.EqPreset
import com.example.ui.ProMusicUiState
import com.example.ui.components.EqualizerCanvas
import com.example.ui.components.ObsidianSlider
import com.example.ui.components.SaveEqPresetDialog
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pantalla "Sonido" (anteriormente Estudio) bajo el sistema Obsidian Monolith.
 * Mantiene conectado al 100% el motor ProAudioDspEngine en tiempo real con lenguaje natural y humano.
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
  onSetPreAmpDb: (Float) -> Unit = {},
  onSetAutoPreAmpEnabled: (Boolean) -> Unit = {},
  onSetCrossfadeSeconds: (Int) -> Unit,
  onSetGaplessEnabled: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dsp = uiState.dspSettings
  val outputDevice = uiState.audioOutputDevice
  var showSavePresetDialog by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize().background(MonolithBlack)) {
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
        verticalArrangement = Arrangement.spacedBy(24.dp),
      ) {
        // 1. Encabezado editorial limpio
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Sonido",
              style = MaterialTheme.typography.headlineMedium,
              color = InkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Perfil acústico y ecualizador a tu medida",
              style = MaterialTheme.typography.bodyMedium,
              color = InkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(MonolithSurface)
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier =
                Modifier.size(6.dp)
                  .clip(CircleShape)
                  .background(if (dspTelemetry.peakEnergy > 0.04f) IvoryAccent else TitaniumAccent)
            )
            Text(
              text = "Activo",
              style = MaterialTheme.typography.labelMedium,
              color = InkSecondary,
              maxLines = 1,
            )
          }
        }

        // 1b. Chip discreto de dispositivo de salida y perfil automático
        AudioOutputDeviceChip(
          device = outputDevice,
          modifier = Modifier.padding(horizontal = 20.dp),
        )

        // 2. Perfiles de sonido con etiquetas limpias
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "PERFILES",
            style = SectionOverlineStyle,
            modifier = Modifier.padding(horizontal = 20.dp),
          )

          LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            items(uiState.eqPresets, key = { it.id }) { preset ->
              val isSelected = dsp.activePresetId == preset.id
              val bgColor by
                animateColorAsState(
                  targetValue = if (isSelected) IvoryAccent else MonolithSurface,
                  animationSpec = tween(200),
                  label = "preset_bg",
                )
              val fgColor by
                animateColorAsState(
                  targetValue = if (isSelected) MonolithBlack else InkSecondary,
                  animationSpec = tween(200),
                  label = "preset_fg",
                )
              val borderColor by
                animateColorAsState(
                  targetValue = if (isSelected) IvoryAccent else MonolithHairline,
                  animationSpec = tween(200),
                  label = "preset_border",
                )

              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(50))
                    .background(bgColor)
                    .border(0.75.dp, borderColor, RoundedCornerShape(50))
                    .clickable { onSelectPreset(preset) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("eq_preset_${preset.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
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
                    .background(MonolithSurfaceActive)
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

        // 3. Curva del ecualizador en blanco/titanio + nivel estéreo sutil
        Column(
          modifier = Modifier.padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          EqualizerCanvas(
            bandLevelsMb = dsp.bandLevelsMb,
            onUpdateBand = onUpdateBand,
          )

          Surface(
            color = MonolithSurface,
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
                          if (dspTelemetry.isLimiterActive) RoseQuartz else TitaniumAccent.copy(alpha = 0.55f)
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
                    color = if (dspTelemetry.isLimiterActive) RoseQuartz else InkSecondary,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          // Tarjeta compacta de Pre-Amp y protección acústica Soft-Knee
          Surface(
            color = Color(0xFF13161C),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp)),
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
                      .background(MonolithSurfaceActive),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = if (dspTelemetry.isLimiterActive) RoseQuartz else InkPrimary,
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
                  color = if (dsp.preAmpDb > 0.1f) RoseQuartz else InkPrimary,
                )
              }

              ObsidianSlider(
                value = dsp.preAmpDb,
                valueRange = -12.0f..6.0f,
                onValueChange = { raw ->
                  val stepped = (raw * 2f).roundToInt() / 2f
                  onSetPreAmpDb(stepped.coerceIn(-12.0f, 6.0f))
                },
                accentColor = RoseQuartz,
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
                  onCheckedChange = onSetAutoPreAmpEnabled,
                  colors = monolithSwitchColors(),
                  modifier = Modifier.testTag("auto_preamp_switch"),
                )
              }
            }
          }
        }

        // 4. Ajustes acústicos en tarjetas sobrias
        Column(
          modifier = Modifier.padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(text = "ESCENA Y CUERPO", style = SectionOverlineStyle)

          // Sonido envolvente
          Surface(
            color = MonolithSurface,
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
                      .background(MonolithSurfaceActive),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector =
                      if (dsp.spatialSurroundEnabled) Icons.Outlined.SurroundSound
                      else Icons.Outlined.SpatialAudioOff,
                    contentDescription = null,
                    tint = if (dsp.spatialSurroundEnabled) InkPrimary else InkTertiary,
                    modifier = Modifier.size(20.dp),
                  )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Sonido envolvente",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Escenario amplio y natural para auriculares",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Switch(
                  checked = dsp.spatialSurroundEnabled,
                  onCheckedChange = onSetSpatialEnabled,
                  colors = monolithSwitchColors(),
                  modifier = Modifier.testTag("spatial_360_switch"),
                )
              }

              if (dsp.spatialSurroundEnabled) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  ObsidianSlider(
                    value = dsp.spatialStrength.toFloat(),
                    valueRange = 0f..1000f,
                    onValueChange = { onSetSpatialStrength(it.toInt()) },
                    accentColor = TitaniumAccent,
                    modifier = Modifier.weight(1f).testTag("spatial_strength_slider"),
                  )
                  Text(
                    text = "${dsp.spatialStrength / 10}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    modifier = Modifier.width(34.dp),
                  )
                }
              }
            }
          }

          // Profundidad de graves
          Surface(
            color = MonolithSurface,
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(16.dp)),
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
                      .background(MonolithSurfaceActive),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Speaker,
                    contentDescription = null,
                    tint = InkPrimary,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Profundidad de graves",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                  )
                  Text(
                    text = "Cuerpo cálido y controlado en bajas frecuencias",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "${dsp.bassBoostStrength / 10}%",
                  style = MaterialTheme.typography.bodySmall,
                  color = InkPrimary,
                )
              }

              ObsidianSlider(
                value = dsp.bassBoostStrength.toFloat(),
                valueRange = 0f..1000f,
                onValueChange = { onSetBassBoost(it.toInt()) },
                accentColor = TitaniumAccent,
                modifier = Modifier.testTag("bass_boost_slider"),
              )
            }
          }
        }

        // 5. Transiciones y continuidad
        Column(
          modifier = Modifier.padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(text = "REPRODUCCIÓN", style = SectionOverlineStyle)

          Surface(
            color = MonolithSurface,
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
                      .background(MonolithSurfaceActive),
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
        .background(Color(0xFF13161C))
        .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
        .padding(horizontal = 12.dp, vertical = 7.dp)
        .testTag("audio_output_device_chip"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = "Dispositivo de salida activo",
      tint = if (device.isAutoProfileActive) RoseQuartz else TitaniumAccent,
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
            .background(RoseQuartz)
      )
    }
  }
}

@Composable
private fun monolithSwitchColors() =
  SwitchDefaults.colors(
    checkedThumbColor = MonolithBlack,
    checkedTrackColor = IvoryAccent,
    uncheckedThumbColor = InkSecondary,
    uncheckedTrackColor = MonolithSurfaceActive,
    uncheckedBorderColor = MonolithHairline,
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
          .background(MonolithSurfaceActive)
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
    "flat" -> "Equilibrado"
    "cine_inmersivo" -> "Cine"
    "thx_360" -> "Envolvente"
    "binaural_audifonos" -> "Auriculares"
    "bass_boost" -> "Graves"
    "vocal" -> "Voz"
    "electronica" -> "Electrónica"
    "regional" -> "Regional"
    "salsa" -> "Salsa"
    else -> preset.name
  }
}

internal fun cleanPresetDescription(presetId: String): String =
  when (presetId) {
    "flat" -> "Sonido fiel y natural, tal como fue grabado en estudio."
    "cine_inmersivo" -> "Escena amplia con graves cálidos y diálogos claros."
    "thx_360" -> "Sensación de espacio envolvente con cuerpo definido."
    "binaural_audifonos" -> "Balance suave pensado para escuchar con auriculares durante horas."
    "bass_boost" -> "Refuerzo musical en graves profundos sin perder nitidez."
    "vocal" -> "Realza la calidez de la voz y los instrumentos acústicos."
    "electronica" -> "Graves contundentes y agudos limpios con gran energía."
    "regional" -> "Resalta cuerdas, metales y cuerpo en el acompañamiento."
    "salsa" -> "Percusión nítida y presencia natural en cada sección."
    "manual" -> "Ajuste personalizado según tu ecualización actual."
    else -> "Perfil acústico personalizado."
  }

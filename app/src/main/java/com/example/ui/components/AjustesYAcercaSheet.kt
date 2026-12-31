package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flare
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.os.Build
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.model.LaserMode
import com.example.ui.theme.GooglePlayBlue
import com.example.ui.theme.GooglePlayGreen
import com.example.ui.theme.GooglePlayRed
import com.example.ui.theme.GooglePlayStoreGreen
import com.example.ui.theme.GooglePlayYellow
import com.example.ui.theme.MonolithError
import java.util.Locale
import kotlin.math.roundToInt

// =============================================================================
// PALETA EDITORIAL OBSIDIAN MONOLITH + ACENTOS GEMINI 4
// =============================================================================
private val SheetOledBlack = Color(0xFF000000)
private val ObsidianCardSurface = Color(0xFF0B0B0E)
private val ControlTrackSurface = Color(0xFF141419)
private val HairlineBorder = Color.White.copy(alpha = 0.06f)
private val SubtleDivider = Color.White.copy(alpha = 0.06f)
private val CloseButtonFill = Color.White.copy(alpha = 0.06f)
private val DragHandleFill = Color.White.copy(alpha = 0.16f)

private val GeminiAccent = Color(0xFF90B8FF)
private val GeminiAccentPillBg = Color(0xFF9B72CB).copy(alpha = 0.16f)
private val GeminiAccentHairline = GeminiAccent.copy(alpha = 0.30f)

private val TextActive = Color(0xFFE8EAED)
private val TextInactive = Color(0xFF8E9196)
private val TextOverline = Color(0xFF72767D)

private val SlidingPillSpring =
  spring<androidx.compose.ui.unit.Dp>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
  )

private val CROSSFADE_PRESETS = listOf(0 to "Apagado", 3 to "3s", 4 to "4s", 5 to "5s")
private val SLEEP_TIMER_PRESETS = listOf(0 to "Apagado", 15 to "15m", 30 to "30m", 60 to "60m")

private const val DEVELOPER_LINKEDIN_URL = "https://www.linkedin.com/in/rt-innovation-studio159"

private enum class SettingsSheetTab(
  val label: String,
  val icon: ImageVector,
  val testTag: String,
) {
  AUDIO("Audio", Icons.Outlined.Tune, "settings_tab_audio"),
  VISUALS("Láser", Icons.Outlined.Flare, "settings_tab_visuals"),
  ABOUT("Acerca", Icons.Outlined.Info, "settings_tab_about"),
}

/**
 * Botón circular minimalista de tres puntos (⋮) para la Top Bar de Biblioteca.
 */
@Composable
fun LibraryOverflowButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .semantics { contentDescription = "Abrir ajustes y acerca de MyFlow" }
        .obsidianPress(targetScale = 0.92f, role = Role.Button, onClick = onClick)
        .testTag("library_more_options_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(34.dp)
          .clip(CircleShape)
          .background(ObsidianCardSurface)
          .border(0.75.dp, HairlineBorder, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.MoreVert,
        contentDescription = null,
        tint = TextActive,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

/**
 * Hoja modal editorial "Ajustes y acerca de" con estética Obsidian Monolith
 * (Google Developer / Google Builders) en 3 pestañas con indicador deslizante compartido.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesYAcercaSheet(
  crossfadeSeconds: Int,
  sleepTimerRemainingSec: Int?,
  geminiKeyStatus: GeminiKeyStatus,
  onSetCrossfadeSeconds: (Int) -> Unit,
  onSetSleepTimerMinutes: (Int) -> Unit,
  onSaveGeminiApiKey: (String) -> Unit,
  onClearGeminiApiKey: () -> Unit,
  laserEnabled: Boolean = true,
  laserMode: LaserMode = LaserMode.AUTO,
  laserIntensity: Float = 0.72f,
  laserBassStrobeEnabled: Boolean = true,
  laserStrobeIntensity: Float = 0.75f,
  laserReactivitySensitivity: Float = 0.68f,
  isPlaying: Boolean = false,
  onSetLaserEnabled: (Boolean) -> Unit = {},
  onSetLaserMode: (LaserMode) -> Unit = {},
  onSetLaserIntensity: (Float) -> Unit = {},
  onSetLaserBassStrobeEnabled: (Boolean) -> Unit = {},
  onSetLaserStrobeIntensity: (Float) -> Unit = {},
  onSetLaserReactivitySensitivity: (Float) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var activeTab by remember { mutableStateOf(SettingsSheetTab.AUDIO) }
  var lastSelectedTimerMinutes by remember { mutableStateOf<Int?>(null) }
  var showGeminiKeyDialog by remember { mutableStateOf(false) }

  val remainingSeconds = sleepTimerRemainingSec ?: 0
  val isSleepTimerActive = remainingSeconds > 0
  val activeTimerPreset =
    if (!isSleepTimerActive) {
      0
    } else {
      lastSelectedTimerMinutes ?: inferSleepTimerBucketMinutes(remainingSeconds)
    }

  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetOledBlack,
    contentColor = TextActive,
    shape = sheetShape,
    dragHandle = null,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .border(width = 0.75.dp, color = HairlineBorder, shape = sheetShape)
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState()),
    ) {
      // Manija superior minimalista
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(32.dp)
              .height(3.5.dp)
              .clip(RoundedCornerShape(50))
              .background(DragHandleFill)
        )
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        // Cabecera editorial Obsidian Monolith
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
              Text(
                text = "Ajustes",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                letterSpacing = (-0.4).sp,
                color = TextActive,
              )
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(50))
                    .background(Color.Transparent)
                    .border(0.75.dp, GeminiAccentHairline, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.5.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "OLED PRO",
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Medium,
                  fontSize = 10.sp,
                  letterSpacing = 0.08.em,
                  color = GeminiAccent,
                )
              }
            }
            Text(
              text = "Audio, láser e información del sistema",
              fontFamily = FontFamily.SansSerif,
              fontSize = 12.sp,
              color = TextInactive,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(CloseButtonFill)
                .obsidianPress(targetScale = 0.92f, role = Role.Button, onClick = onDismiss)
                .testTag("settings_close_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Cerrar ajustes",
              tint = TextActive,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        // Barra de pestañas con indicador flotante deslizante (no bouncy)
        OledSettingsTabBar(
          selectedTab = activeTab,
          onSelectTab = { activeTab = it },
        )

        // Contenido animado con transición direccional limpia
        AnimatedContent(
          targetState = activeTab,
          transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            val dir = if (forward) 1 else -1
            (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { w -> dir * (w / 14) }) togetherWith
              (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { w -> -dir * (w / 16) })
          },
          label = "settings_sheet_tab_content",
        ) { tab ->
          when (tab) {
            SettingsSheetTab.AUDIO -> {
              AudioPreferencesTab(
                crossfadeSeconds = crossfadeSeconds,
                isSleepTimerActive = isSleepTimerActive,
                remainingSeconds = remainingSeconds,
                activeTimerPreset = activeTimerPreset,
                geminiKeyStatus = geminiKeyStatus,
                onSetCrossfadeSeconds = onSetCrossfadeSeconds,
                onSelectTimerMinutes = { minutes ->
                  lastSelectedTimerMinutes = if (minutes == 0) null else minutes
                  onSetSleepTimerMinutes(minutes)
                },
                onOpenGeminiDialog = { showGeminiKeyDialog = true },
              )
            }

            SettingsSheetTab.VISUALS -> {
              VisualsLaserTab(
                laserEnabled = laserEnabled,
                laserMode = laserMode,
                laserIntensity = laserIntensity,
                laserBassStrobeEnabled = laserBassStrobeEnabled,
                laserStrobeIntensity = laserStrobeIntensity,
                laserReactivitySensitivity = laserReactivitySensitivity,
                isPlaying = isPlaying,
                onSetLaserEnabled = onSetLaserEnabled,
                onSetLaserMode = onSetLaserMode,
                onSetLaserIntensity = onSetLaserIntensity,
                onSetLaserBassStrobeEnabled = onSetLaserBassStrobeEnabled,
                onSetLaserStrobeIntensity = onSetLaserStrobeIntensity,
                onSetLaserReactivitySensitivity = onSetLaserReactivitySensitivity,
              )
            }

            SettingsSheetTab.ABOUT -> {
              AboutDeveloperTab()
            }
          }
        }
      }
    }
  }

  if (showGeminiKeyDialog) {
    GeminiApiKeyDialog(
      geminiKeyStatus = geminiKeyStatus,
      onSave = { newKey ->
        onSaveGeminiApiKey(newKey)
        showGeminiKeyDialog = false
      },
      onClear = {
        onClearGeminiApiKey()
        showGeminiKeyDialog = false
      },
      onDismiss = { showGeminiKeyDialog = false },
    )
  }
}

/**
 * Barra de pestañas con un único indicador tipo píldora deslizante compartido
 * usando [animateDpAsState] y resorte no elástico estilo Google Builders.
 */
@Composable
private fun OledSettingsTabBar(
  selectedTab: SettingsSheetTab,
  onSelectTab: (SettingsSheetTab) -> Unit,
) {
  val tabs = SettingsSheetTab.entries
  val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
  val trackShape = RoundedCornerShape(14.dp)

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxWidth()
        .clip(trackShape)
        .background(ControlTrackSurface)
        .border(0.75.dp, HairlineBorder, trackShape)
        .padding(4.dp)
  ) {
    val tabWidth = maxWidth / tabs.size
    val indicatorOffset by
      animateDpAsState(
        targetValue = tabWidth * selectedIndex,
        animationSpec = SlidingPillSpring,
        label = "settings_tab_indicator_offset",
      )

    // Píldora flotante única compartida detrás de las pestañas
    val pillShape = RoundedCornerShape(10.dp)
    Box(
      modifier =
        Modifier.width(tabWidth)
          .height(38.dp)
          .offset(x = indicatorOffset)
          .clip(pillShape)
          .background(GeminiAccentPillBg)
          .border(0.75.dp, GeminiAccentHairline, pillShape)
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tabs.forEach { tab ->
        val selected = selectedTab == tab
        val contentColor by
          animateColorAsState(
            targetValue = if (selected) GeminiAccent else TextInactive,
            animationSpec = tween(160),
            label = "tab_content_${tab.name}",
          )
        val labelColor by
          animateColorAsState(
            targetValue = if (selected) TextActive else TextInactive,
            animationSpec = tween(160),
            label = "tab_label_${tab.name}",
          )

        Row(
          modifier =
            Modifier.weight(1f)
              .height(38.dp)
              .clip(pillShape)
              .obsidianPress(targetScale = 0.97f, role = Role.Tab, onClick = { onSelectTab(tab) })
              .padding(horizontal = 6.dp)
              .testTag(tab.testTag),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(15.5.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = tab.label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 12.5.sp,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun AudioPreferencesTab(
  crossfadeSeconds: Int,
  isSleepTimerActive: Boolean,
  remainingSeconds: Int,
  activeTimerPreset: Int,
  geminiKeyStatus: GeminiKeyStatus,
  onSetCrossfadeSeconds: (Int) -> Unit,
  onSelectTimerMinutes: (Int) -> Unit,
  onOpenGeminiDialog: () -> Unit,
) {
  val isCustomCrossfade =
    crossfadeSeconds != 0 && CROSSFADE_PRESETS.none { it.first == crossfadeSeconds }
  val crossfadeBadgeText =
    when {
      crossfadeSeconds == 0 -> "Apagado"
      isCustomCrossfade -> "${crossfadeSeconds}s · Custom"
      else -> "${crossfadeSeconds}s"
    }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsOverline("PREFERENCIAS DE REPRODUCCIÓN")

    val cardShape = RoundedCornerShape(20.dp)
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(cardShape)
          .background(ObsidianCardSurface)
          .border(0.75.dp, HairlineBorder, cardShape)
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Transición suave (Crossfade) con estado único sincronizado
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          ) {
            SettingsIconBadge(
              icon = Icons.Outlined.GraphicEq,
              active = crossfadeSeconds > 0,
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = "Transición suave",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 14.5.sp,
                color = TextActive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Mezcla gradual entre pistas",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = TextInactive,
                maxLines = 1,
              )
            }
          }
          StatusPill(
            text = crossfadeBadgeText,
            active = crossfadeSeconds > 0,
            monospace = crossfadeSeconds > 0 && !isCustomCrossfade,
          )
        }

        SegmentedOptionRail(
          options = CROSSFADE_PRESETS,
          selectedValue = crossfadeSeconds,
          tagPrefix = "settings_crossfade",
          tagSuffix = "s",
          onSelect = onSetCrossfadeSeconds,
        )
      }

      HorizontalDivider(thickness = 0.75.dp, color = SubtleDivider)

      // Temporizador de apagado
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          ) {
            SettingsIconBadge(
              icon = Icons.Outlined.Timer,
              active = isSleepTimerActive,
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = "Temporizador",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 14.5.sp,
                color = TextActive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Apagado automático programado",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = TextInactive,
                maxLines = 1,
              )
            }
          }

          if (isSleepTimerActive) {
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(GeminiAccentPillBg)
                  .border(0.75.dp, GeminiAccentHairline, RoundedCornerShape(50))
                  .padding(horizontal = 9.dp, vertical = 3.5.dp)
                  .testTag("settings_sleep_timer_countdown"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Box(
                modifier = Modifier.size(5.dp).clip(CircleShape).background(GeminiAccent)
              )
              Text(
                text = formatCountdownSeconds(remainingSeconds),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = GeminiAccent,
                maxLines = 1,
              )
            }
          } else {
            StatusPill(text = "Apagado", active = false)
          }
        }

        SegmentedOptionRail(
          options = SLEEP_TIMER_PRESETS,
          selectedValue = activeTimerPreset,
          tagPrefix = "settings_sleep_timer",
          tagSuffix = "m",
          onSelect = onSelectTimerMinutes,
        )
      }
    }

    SettingsOverline(
      text = "INTELIGENCIA ARTIFICIAL",
      modifier = Modifier.padding(top = 6.dp),
    )

    val keyRowShape = RoundedCornerShape(20.dp)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(keyRowShape)
          .background(ObsidianCardSurface)
          .border(0.75.dp, HairlineBorder, keyRowShape)
          .obsidianPress(
            targetScale = 0.98f,
            role = Role.Button,
            onClick = onOpenGeminiDialog,
          )
          .padding(horizontal = 16.dp, vertical = 14.dp)
          .testTag("settings_gemini_key_row"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SettingsIconBadge(
        icon = Icons.Outlined.Key,
        active = geminiKeyStatus.isConfigured,
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "Gemini API Key (Viernes AI)",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Medium,
          fontSize = 14.sp,
          color = TextActive,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            when (geminiKeyStatus.source) {
              GeminiKeySource.USER_DATASTORE ->
                "Clave personal · ${geminiKeyStatus.maskedPreview}"
              GeminiKeySource.BUILD_CONFIG ->
                "Clave integrada · ${geminiKeyStatus.maskedPreview}"
              GeminiKeySource.NONE -> "Toca para ingresar tu clave de Gemini"
            },
          fontFamily = FontFamily.SansSerif,
          fontSize = 11.5.sp,
          color = TextInactive,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val badgeText =
          when (geminiKeyStatus.source) {
            GeminiKeySource.USER_DATASTORE -> "Activa"
            GeminiKeySource.BUILD_CONFIG -> "Base"
            GeminiKeySource.NONE -> "Configurar"
          }
        StatusPill(text = badgeText, active = geminiKeyStatus.isConfigured)
        Icon(
          imageVector = Icons.Rounded.ChevronRight,
          contentDescription = null,
          tint = TextInactive,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun VisualsLaserTab(
  laserEnabled: Boolean,
  laserMode: LaserMode,
  laserIntensity: Float,
  laserBassStrobeEnabled: Boolean,
  laserStrobeIntensity: Float,
  laserReactivitySensitivity: Float,
  isPlaying: Boolean,
  onSetLaserEnabled: (Boolean) -> Unit,
  onSetLaserMode: (LaserMode) -> Unit,
  onSetLaserIntensity: (Float) -> Unit,
  onSetLaserBassStrobeEnabled: (Boolean) -> Unit,
  onSetLaserStrobeIntensity: (Float) -> Unit,
  onSetLaserReactivitySensitivity: (Float) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsOverline("ESCULTURA DE LUZ 3D · ANTIGRAVITY")

    LaserModePreviewCard(
      enabled = laserEnabled,
      mode = laserMode,
      intensity = laserIntensity,
      isPlaying = isPlaying,
      strobeIntensity = if (laserBassStrobeEnabled) laserStrobeIntensity else 0f,
      reactivitySensitivity = laserReactivitySensitivity,
    )

    val cardShape = RoundedCornerShape(20.dp)
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(cardShape)
          .background(ObsidianCardSurface)
          .border(0.75.dp, HairlineBorder, cardShape)
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Switch maestro
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(11.dp),
          modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
          SettingsIconBadge(
            icon = Icons.Outlined.AutoAwesome,
            active = laserEnabled,
          )
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Escultura de luz 3D",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 14.5.sp,
              color = TextActive,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (laserEnabled) "Cian bajos · Violeta/coral medios · Núcleo glacial"
                else "Solo halo ambiental mínimo",
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.5.sp,
              color = TextInactive,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Switch(
          checked = laserEnabled,
          onCheckedChange = onSetLaserEnabled,
          colors = oledSwitchColors(),
          modifier = Modifier.testTag("settings_laser_switch"),
        )
      }

      HorizontalDivider(thickness = 0.75.dp, color = SubtleDivider)

      // Switch estrobo de bajos + slider strobeIntensity
      Column(
        modifier = Modifier.fillMaxWidth().alpha(if (laserEnabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier.weight(1f).padding(end = 10.dp),
          ) {
            SettingsIconBadge(
              icon = Icons.Outlined.Flare,
              active = laserEnabled && laserBassStrobeEnabled,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Estrobo en bajos (Onda externa)",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = TextActive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (laserBassStrobeEnabled) "Añil → cian eléctrico + reflejo en piso"
                  else "Solo ondas fluidas sin destello",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = TextInactive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Switch(
            checked = laserBassStrobeEnabled,
            enabled = laserEnabled,
            onCheckedChange = onSetLaserBassStrobeEnabled,
            colors = oledSwitchColors(),
            modifier = Modifier.testTag("settings_laser_strobe_switch"),
          )
        }

        Column(
          modifier = Modifier.alpha(if (laserEnabled && laserBassStrobeEnabled) 1f else 0.45f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Intensidad del estrobo",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 13.sp,
              color = TextActive,
            )
            StatusPill(
              text = "${(laserStrobeIntensity * 100f).roundToInt()}%",
              active = laserEnabled && laserBassStrobeEnabled,
              monospace = true,
            )
          }

          Slider(
            value = laserStrobeIntensity.coerceIn(0f, 1.0f),
            onValueChange = { onSetLaserStrobeIntensity(it.coerceIn(0f, 1.0f)) },
            valueRange = 0f..1.0f,
            enabled = laserEnabled && laserBassStrobeEnabled,
            colors =
              SliderDefaults.colors(
                thumbColor = TextActive,
                activeTrackColor = GeminiAccent,
                inactiveTrackColor = ControlTrackSurface,
                disabledThumbColor = TextOverline,
                disabledActiveTrackColor = TextOverline.copy(alpha = 0.4f),
              ),
            modifier = Modifier.fillMaxWidth().testTag("settings_laser_strobe_intensity_slider"),
          )
        }
      }

      HorizontalDivider(thickness = 0.75.dp, color = SubtleDivider)

      // Selector de topologías 3D
      Column(
        modifier = Modifier.alpha(if (laserEnabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Topología 3D",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            color = TextActive,
          )
          Text(
            text = laserMode.subtitle,
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.sp,
            color = GeminiAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(LaserMode.AUTO, LaserMode.PRISMS, LaserMode.WAVES).forEach { mode ->
            LaserModeChip(
              mode = mode,
              selected = laserMode == mode,
              enabled = laserEnabled,
              onClick = { onSetLaserMode(mode) },
              modifier = Modifier.weight(1f),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(LaserMode.TUNNEL, LaserMode.BEAMS).forEach { mode ->
            LaserModeChip(
              mode = mode,
              selected = laserMode == mode,
              enabled = laserEnabled,
              onClick = { onSetLaserMode(mode) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      HorizontalDivider(thickness = 0.75.dp, color = SubtleDivider)

      // Sensibilidad audiorítmica
      Column(
        modifier = Modifier.alpha(if (laserEnabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Sensibilidad audiorítmica",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            color = TextActive,
          )
          StatusPill(
            text = "${(laserReactivitySensitivity * 100f).roundToInt()}%",
            active = laserEnabled,
            monospace = true,
          )
        }

        Slider(
          value = laserReactivitySensitivity.coerceIn(0.2f, 1.0f),
          onValueChange = { onSetLaserReactivitySensitivity(it.coerceIn(0.2f, 1.0f)) },
          valueRange = 0.2f..1.0f,
          enabled = laserEnabled,
          colors =
            SliderDefaults.colors(
              thumbColor = TextActive,
              activeTrackColor = GeminiAccent,
              inactiveTrackColor = ControlTrackSurface,
              disabledThumbColor = TextOverline,
              disabledActiveTrackColor = TextOverline.copy(alpha = 0.4f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("settings_laser_sensitivity_slider"),
        )
      }

      HorizontalDivider(thickness = 0.75.dp, color = SubtleDivider)

      // Intensidad luminosa
      Column(
        modifier = Modifier.alpha(if (laserEnabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Intensidad luminosa",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            color = TextActive,
          )
          StatusPill(
            text = "${(laserIntensity * 100f).roundToInt()}%",
            active = laserEnabled,
            monospace = true,
          )
        }

        Slider(
          value = laserIntensity.coerceIn(0.25f, 1.0f),
          onValueChange = { onSetLaserIntensity(it.coerceIn(0.25f, 1.0f)) },
          valueRange = 0.25f..1.0f,
          enabled = laserEnabled,
          colors =
            SliderDefaults.colors(
              thumbColor = TextActive,
              activeTrackColor = GeminiAccent,
              inactiveTrackColor = ControlTrackSurface,
              disabledThumbColor = TextOverline,
              disabledActiveTrackColor = TextOverline.copy(alpha = 0.4f),
            ),
          modifier = Modifier.fillMaxWidth().testTag("settings_laser_intensity_slider"),
        )
      }
    }
  }
}

@Composable
private fun LaserModeChip(
  mode: LaserMode,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue = if (selected) GeminiAccentPillBg else ControlTrackSurface,
      animationSpec = tween(160),
      label = "laser_chip_bg_${mode.name}",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (selected) GeminiAccentHairline else HairlineBorder,
      animationSpec = tween(160),
      label = "laser_chip_border_${mode.name}",
    )
  val textColor by
    animateColorAsState(
      targetValue = if (selected) GeminiAccent else TextInactive,
      animationSpec = tween(160),
      label = "laser_chip_fg_${mode.name}",
    )

  val chipShape = RoundedCornerShape(12.dp)
  Box(
    modifier =
      modifier
        .height(38.dp)
        .clip(chipShape)
        .background(bgColor)
        .border(0.75.dp, borderColor, chipShape)
        .obsidianPress(
          targetScale = 0.96f,
          enabled = enabled,
          role = Role.Button,
          onClick = onClick,
        )
        .padding(horizontal = 8.dp)
        .testTag("settings_laser_mode_${mode.name.lowercase()}"),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = mode.label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      fontSize = 12.5.sp,
      color = textColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Suppress("DEPRECATION")
@Composable
private fun AboutDeveloperTab() {
  val uriHandler = LocalUriHandler.current
  val clipboardManager = LocalClipboardManager.current
  var linkedInError by remember { mutableStateOf<String?>(null) }
  var copiedFeedback by remember { mutableStateOf(false) }

  val deviceLabel = remember {
    val maker =
      Build.MANUFACTURER.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
      }
    "$maker ${Build.MODEL}"
  }
  val versionLabel = "${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})"
  val apiLabel = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}"
  val packageLabel = BuildConfig.APPLICATION_ID

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SettingsOverline("FICHA TÉCNICA · GOOGLE PLAY")

    val heroCardShape = RoundedCornerShape(22.dp)
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(heroCardShape)
          .background(ObsidianCardSurface)
          .border(0.75.dp, HairlineBorder, heroCardShape)
          .testTag("developer_spec_card"),
    ) {
      // Franja superior icónica de 4 colores originales de Google Play
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(3.dp)
            .background(
              Brush.horizontalGradient(
                listOf(GooglePlayBlue, GooglePlayGreen, GooglePlayYellow, GooglePlayRed)
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Cabecera estilo Google Play con prisma oficial de 4 colores
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF101318))
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
          ) {
            GooglePlayPrismLogo(modifier = Modifier.size(26.dp))
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "MyFlow",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.5.sp,
                letterSpacing = (-0.3).sp,
                color = TextActive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(50))
                    .background(GooglePlayStoreGreen.copy(alpha = 0.18f))
                    .border(
                      0.75.dp,
                      GooglePlayStoreGreen.copy(alpha = 0.55f),
                      RoundedCornerShape(50),
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp),
              ) {
                Text(
                  text = "v${BuildConfig.VERSION_NAME}",
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 10.sp,
                  color = Color(0xFF6DD5A0),
                )
              }
            }
            Text(
              text = "Google Play Original · Audio Hi-Res & Antigravity 3D",
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.5.sp,
              color = TextInactive,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Tarjeta del desarrollador
        val authorCardShape = RoundedCornerShape(16.dp)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(authorCardShape)
              .background(ControlTrackSurface)
              .border(0.75.dp, HairlineBorder, authorCardShape)
              .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(40.dp)
                  .clip(CircleShape)
                  .background(
                    Brush.linearGradient(
                      listOf(
                        GooglePlayBlue.copy(alpha = 0.25f),
                        GooglePlayGreen.copy(alpha = 0.22f),
                      )
                    )
                  )
                  .border(0.75.dp, GooglePlayBlue.copy(alpha = 0.45f), CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "RT",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.04.em,
                color = Color(0xFFE8F0FE),
              )
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(1.5.dp),
            ) {
              Text(
                text = "DESARROLLADOR",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.5.sp,
                letterSpacing = 1.2.sp,
                color = GooglePlayBlue,
                maxLines = 1,
              )
              Text(
                text = "Jose Alberto Rodríguez Tellez",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                letterSpacing = (-0.15).sp,
                color = TextActive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Alberto RT · Digital Innovation & AI Solutions",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = TextInactive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                linkedInError = null
                runCatching { uriHandler.openUri(DEVELOPER_LINKEDIN_URL) }
                  .onFailure {
                    linkedInError =
                      "No se encontró un navegador disponible para abrir LinkedIn."
                  }
              },
              shape = RoundedCornerShape(50),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = GooglePlayStoreGreen,
                  contentColor = Color.White,
                ),
              modifier =
                Modifier.weight(1f)
                  .height(40.dp)
                  .testTag("developer_linkedin_button"),
            ) {
              Text(
                text = "LinkedIn",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White,
                maxLines = 1,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
              )
            }

            Button(
              onClick = {
                val summary =
                  "MyFlow $versionLabel\nDesarrollador: Jose Alberto Rodríguez Tellez\nDispositivo: $deviceLabel ($apiLabel)\nPaquete: $packageLabel\nMotor: DSP 10 bandas · Antigravity 3D OLED"
                clipboardManager.setText(AnnotatedString(summary))
                copiedFeedback = true
              },
              shape = RoundedCornerShape(50),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = Color.White.copy(alpha = 0.08f),
                  contentColor = TextActive,
                ),
              border =
                androidx.compose.foundation.BorderStroke(
                  0.75.dp,
                  Color.White.copy(alpha = 0.14f),
                ),
              modifier = Modifier.height(40.dp),
            ) {
              Text(
                text = if (copiedFeedback) "Copiada" else "Copiar ficha",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = if (copiedFeedback) GooglePlayGreen else TextActive,
                maxLines = 1,
              )
            }
          }

          if (linkedInError != null) {
            Text(
              text = linkedInError.orEmpty(),
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.5.sp,
              color = MonolithError,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
          }
        }

        // Especificaciones técnicas en los 4 colores originales de Google Play
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BentoSpecTile(
              icon = Icons.Outlined.Smartphone,
              label = "Plataforma",
              value = apiLabel,
              accentColor = GooglePlayBlue,
              modifier = Modifier.weight(1f),
            )
            BentoSpecTile(
              icon = Icons.Outlined.GraphicEq,
              label = "Acústica",
              value = "DSP 10 bandas",
              accentColor = GooglePlayGreen,
              modifier = Modifier.weight(1f),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BentoSpecTile(
              icon = Icons.Outlined.Layers,
              label = "Visual 3D",
              value = "Antigravity OLED",
              accentColor = GooglePlayYellow,
              modifier = Modifier.weight(1f),
            )
            BentoSpecTile(
              icon = Icons.Outlined.AutoAwesome,
              label = "IA Asistente",
              value = "Viernes · Gemini 4",
              accentColor = GooglePlayRed,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // Bloque inferior centrado estilo editorial (VERSIÓN / DISPOSITIVO / PAQUETE)
    Column(
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "VERSIÓN",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          letterSpacing = 1.4.sp,
          color = GeminiAccent,
        )
        Text(
          text = versionLabel,
          fontFamily = FontFamily.Monospace,
          fontSize = 12.5.sp,
          color = TextActive,
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "DISPOSITIVO",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          letterSpacing = 1.4.sp,
          color = GeminiAccent,
        )
        Text(
          text = "$deviceLabel · ${Build.DEVICE}",
          fontFamily = FontFamily.Monospace,
          fontSize = 12.sp,
          color = TextActive,
          textAlign = TextAlign.Center,
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "ID. DEL PAQUETE",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          letterSpacing = 1.4.sp,
          color = GeminiAccent,
        )
        Text(
          text = packageLabel,
          fontFamily = FontFamily.Monospace,
          fontSize = 11.sp,
          color = TextInactive,
          textAlign = TextAlign.Center,
        )
      }

      // Micro-emblema lineal de 4 colores Google Play
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        listOf(GooglePlayBlue, GooglePlayRed, GooglePlayYellow, GooglePlayGreen).forEach { dot ->
          Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dot))
        }
      }
    }
  }
}

/**
 * Logo vectorial prismático original de Google Play en sus 4 colores oficiales.
 */
@Composable
private fun GooglePlayPrismLogo(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val leftX = w * 0.12f
    val tipX = w * 0.92f
    val topY = h * 0.06f
    val botY = h * 0.94f
    val midX = w * 0.56f
    val midY = h * 0.50f
    val rightMidX = w * 0.72f
    val rightTopY = h * 0.28f
    val rightBotY = h * 0.72f

    // Triángulo izquierdo azul
    drawPath(
      path =
        Path().apply {
          moveTo(leftX, topY)
          lineTo(midX, midY)
          lineTo(leftX, botY)
          close()
        },
      color = GooglePlayBlue,
    )
    // Franja superior verde
    drawPath(
      path =
        Path().apply {
          moveTo(leftX, topY)
          lineTo(rightMidX, rightTopY)
          lineTo(midX, midY)
          close()
        },
      color = GooglePlayGreen,
    )
    // Punta derecha amarilla
    drawPath(
      path =
        Path().apply {
          moveTo(rightMidX, rightTopY)
          lineTo(tipX, midY)
          lineTo(rightMidX, rightBotY)
          lineTo(midX, midY)
          close()
        },
      color = GooglePlayYellow,
    )
    // Franja inferior roja
    drawPath(
      path =
        Path().apply {
          moveTo(midX, midY)
          lineTo(rightMidX, rightBotY)
          lineTo(leftX, botY)
          close()
        },
      color = GooglePlayRed,
    )
  }
}

@Composable
private fun SettingsOverline(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = text,
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    letterSpacing = 1.2.sp,
    color = GeminiAccent,
    modifier = modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsIconBadge(
  icon: ImageVector,
  active: Boolean,
) {
  Box(
    modifier =
      Modifier.size(34.dp)
        .clip(CircleShape)
        .background(if (active) GeminiAccentPillBg else ControlTrackSurface),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (active) GeminiAccent else TextInactive,
      modifier = Modifier.size(16.5.dp),
    )
  }
}

@Composable
private fun StatusPill(
  text: String,
  active: Boolean,
  monospace: Boolean = false,
) {
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(if (active) GeminiAccentPillBg else ControlTrackSurface)
        .border(
          width = 0.75.dp,
          color = if (active) GeminiAccentHairline else HairlineBorder,
          shape = RoundedCornerShape(50),
        )
        .padding(horizontal = 9.dp, vertical = 3.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 10.5.sp,
      color = if (active) GeminiAccent else TextInactive,
      maxLines = 1,
    )
  }
}

@Composable
private fun oledSwitchColors() =
  SwitchDefaults.colors(
    checkedThumbColor = SheetOledBlack,
    checkedTrackColor = GeminiAccent,
    uncheckedThumbColor = TextInactive,
    uncheckedTrackColor = ControlTrackSurface,
    uncheckedBorderColor = Color.White.copy(alpha = 0.12f),
    disabledCheckedThumbColor = SheetOledBlack,
    disabledCheckedTrackColor = ControlTrackSurface,
    disabledUncheckedThumbColor = TextOverline,
    disabledUncheckedTrackColor = ControlTrackSurface,
  )

@Composable
private fun GeminiApiKeyDialog(
  geminiKeyStatus: GeminiKeyStatus,
  onSave: (String) -> Unit,
  onClear: () -> Unit,
  onDismiss: () -> Unit,
) {
  var keyInput by remember { mutableStateOf("") }
  var showKeyText by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ObsidianCardSurface,
    titleContentColor = TextActive,
    textContentColor = TextInactive,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = "Gemini API Key (Viernes AI)",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        color = TextActive,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            "Tu clave personal se guarda localmente en este dispositivo y tiene prioridad sobre la clave predeterminada de compilación.",
          fontFamily = FontFamily.SansSerif,
          fontSize = 12.sp,
          lineHeight = 17.sp,
          color = TextInactive,
        )

        if (geminiKeyStatus.isConfigured) {
          Text(
            text =
              when (geminiKeyStatus.source) {
                GeminiKeySource.USER_DATASTORE ->
                  "Clave actual guardada: ${geminiKeyStatus.maskedPreview}"
                GeminiKeySource.BUILD_CONFIG ->
                  "Usando clave predeterminada: ${geminiKeyStatus.maskedPreview}"
                GeminiKeySource.NONE -> ""
              },
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = GeminiAccent,
          )
        }

        OutlinedTextField(
          value = keyInput,
          onValueChange = { keyInput = it },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          label = { Text("Nueva API Key de Google Gemini", fontSize = 12.sp) },
          placeholder = { Text("Pega tu clave aquí...", color = TextOverline, fontSize = 13.sp) },
          visualTransformation =
            if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showKeyText = !showKeyText }) {
              Icon(
                imageVector =
                  if (showKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (showKeyText) "Ocultar clave" else "Mostrar clave",
                tint = TextInactive,
                modifier = Modifier.size(18.dp),
              )
            }
          },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = TextActive,
              unfocusedTextColor = TextActive,
              focusedBorderColor = GeminiAccentHairline,
              unfocusedBorderColor = HairlineBorder,
              focusedLabelColor = GeminiAccent,
              unfocusedLabelColor = TextInactive,
              cursorColor = GeminiAccent,
              focusedContainerColor = ControlTrackSurface,
              unfocusedContainerColor = ControlTrackSurface,
            ),
          modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(keyInput) },
        enabled = keyInput.trim().isNotEmpty(),
        shape = RoundedCornerShape(50),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = GeminiAccentPillBg,
            contentColor = GeminiAccent,
            disabledContainerColor = ControlTrackSurface,
            disabledContentColor = TextOverline,
          ),
        border =
          if (keyInput.trim().isNotEmpty()) {
            androidx.compose.foundation.BorderStroke(0.75.dp, GeminiAccentHairline)
          } else {
            null
          },
        modifier = Modifier.testTag("gemini_api_key_save_button"),
      ) {
        Text(text = "Guardar", fontWeight = FontWeight.Medium)
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (geminiKeyStatus.source == GeminiKeySource.USER_DATASTORE) {
          TextButton(
            onClick = onClear,
            modifier = Modifier.testTag("gemini_api_key_delete_button"),
          ) {
            Text(text = "Borrar", color = MonolithError)
          }
        }
        TextButton(onClick = onDismiss) {
          Text(text = "Cancelar", color = TextInactive)
        }
      }
    },
  )
}

/**
 * Riel segmentado Obsidian Monolith con indicador deslizante compartido (no bouncy).
 * Si el valor actual no coincide con ningún preset (p. ej. duración custom), oculta el indicador
 * suavemente en lugar de resaltar una opción incorrecta.
 */
@Composable
private fun SegmentedOptionRail(
  options: List<Pair<Int, String>>,
  selectedValue: Int,
  tagPrefix: String,
  tagSuffix: String,
  onSelect: (Int) -> Unit,
) {
  val selectedIndex = options.indexOfFirst { it.first == selectedValue }
  val railShape = RoundedCornerShape(12.dp)

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxWidth()
        .clip(railShape)
        .background(ControlTrackSurface)
        .border(0.75.dp, HairlineBorder, railShape)
        .padding(3.dp)
  ) {
    val slotWidth = maxWidth / options.size.coerceAtLeast(1)
    val clampedIndex = selectedIndex.coerceAtLeast(0)
    val indicatorOffset by
      animateDpAsState(
        targetValue = slotWidth * clampedIndex,
        animationSpec = SlidingPillSpring,
        label = "segment_offset_$tagPrefix",
      )
    val indicatorAlpha by
      animateFloatAsState(
        targetValue = if (selectedIndex >= 0) 1f else 0f,
        animationSpec = tween(160),
        label = "segment_alpha_$tagPrefix",
      )

    val pillShape = RoundedCornerShape(9.dp)
    if (indicatorAlpha > 0.01f) {
      Box(
        modifier =
          Modifier.width(slotWidth)
            .height(34.dp)
            .offset(x = indicatorOffset)
            .alpha(indicatorAlpha)
            .clip(pillShape)
            .background(GeminiAccentPillBg)
            .border(0.75.dp, GeminiAccentHairline, pillShape)
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      options.forEach { (value, label) ->
        val selected = selectedValue == value
        val fgColor by
          animateColorAsState(
            targetValue = if (selected) GeminiAccent else TextInactive,
            animationSpec = tween(160),
            label = "segment_fg_${tagPrefix}_$value",
          )

        Box(
          modifier =
            Modifier.weight(1f)
              .height(34.dp)
              .clip(pillShape)
              .obsidianPress(targetScale = 0.96f, role = Role.Button, onClick = { onSelect(value) })
              .padding(horizontal = 4.dp)
              .testTag("${tagPrefix}_${value}${tagSuffix}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 12.sp,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/**
 * Emblema geométrico minimalista de onda acústica en monocromo + pico pervinca Gemini.
 */
@Composable
private fun AcousticWaveEmblem(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val heights = floatArrayOf(0.36f, 0.72f, 1.0f, 0.64f, 0.34f)
    val count = heights.size
    val barWidth = size.width * 0.115f
    val totalBarsWidth = barWidth * count
    val gap = (size.width - totalBarsWidth) / (count - 1)
    val radius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

    for (i in 0 until count) {
      val barH = size.height * heights[i]
      val x = i * (barWidth + gap)
      val y = (size.height - barH) * 0.5f
      val color =
        when (i) {
          2 -> GeminiAccent
          1, 3 -> TextActive.copy(alpha = 0.85f)
          else -> TextInactive.copy(alpha = 0.55f)
        }
      drawRoundRect(
        color = color,
        topLeft = Offset(x, y),
        size = Size(barWidth, barH),
        cornerRadius = radius,
      )
    }
  }
}

@Composable
private fun BentoSpecTile(
  icon: ImageVector,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  accentColor: Color = GeminiAccent,
) {
  val tileShape = RoundedCornerShape(14.dp)
  Column(
    modifier =
      modifier
        .clip(tileShape)
        .background(ControlTrackSurface)
        .border(0.75.dp, accentColor.copy(alpha = 0.22f), tileShape)
        .padding(11.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        color = TextOverline,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Text(
      text = value,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 12.sp,
      color = TextActive,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun BentoWideSpecTile(
  icon: ImageVector,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  val tileShape = RoundedCornerShape(14.dp)
  Row(
    modifier =
      modifier
        .clip(tileShape)
        .background(ControlTrackSurface)
        .border(0.75.dp, HairlineBorder, tileShape)
        .padding(horizontal = 12.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = GeminiAccent,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        color = TextOverline,
        maxLines = 1,
      )
    }
    Text(
      text = value,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 12.sp,
      color = TextActive,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

private fun inferSleepTimerBucketMinutes(remainingSec: Int): Int {
  val remainingMin = (remainingSec + 59) / 60
  return when {
    remainingMin <= 0 -> 0
    remainingMin <= 15 -> 15
    remainingMin <= 30 -> 30
    else -> 60
  }
}

private fun formatCountdownSeconds(remainingSec: Int): String {
  val totalSeconds = remainingSec.coerceAtLeast(0)
  val minutes = totalSeconds / 60
  val seconds = totalSeconds % 60
  return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

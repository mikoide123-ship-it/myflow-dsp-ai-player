package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.audio.DspTelemetryState
import com.example.audio.FloatingBubbleOverlayController
import com.example.data.ai.GeminiDiagnostics
import com.example.data.streaming.AudiusDiagnostics
import com.example.data.sync.CloudSyncState
import com.example.model.AudioOutputDeviceInfo
import com.example.model.DspSettings
import com.example.model.GeminiKeySource
import com.example.model.GeminiKeyStatus
import com.example.model.Track
import com.example.model.UserProfile
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithError
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import com.example.ui.theme.TitaniumMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetBackdrop = Color(0xFF000000)
internal val FrostedInnerFill = Color.White.copy(alpha = 0.06f)
internal val FrostedInnerBorder = Color.White.copy(alpha = 0.11f)
private val SegmentedRailSurface = Color(0xFF080B12).copy(alpha = 0.72f)
private val SegmentedRailBorder = Color.White.copy(alpha = 0.10f)
private val InnerTonalSurface = FrostedInnerFill
private val InnerTonalBorder = FrostedInnerBorder
private val SubtleHairline = Color.White.copy(alpha = 0.10f)
private val SubtleDividerColor = Color.White.copy(alpha = 0.08f)
private val EmblemSurface = Color.White.copy(alpha = 0.08f)
private val VersionPillSurface = Color(0xFF151C2A).copy(alpha = 0.82f)
private val AuthorMonogramSurface = Color.White.copy(alpha = 0.09f)
private val AuthorSubtitleInk = Color(0xB3FFFFFF) // ~70% opacidad para metadatos sobre cristal
private val SpecValueInk = Color(0xFFEAF0F8)
private val TopBarActionBorder = Color.White.copy(alpha = 0.14f)
private val DragHandleColor = Color.White.copy(alpha = 0.24f)

private const val DEVELOPER_LINKEDIN_URL = "https://www.linkedin.com/in/rt-innovation-studio159"

/**
 * Categorías de pestañas estilo ficha técnica Play Store dentro de Ajustes.
 * `ALL` es el estado inicial para permitir vista completa y compatibilidad inmediata con pruebas.
 */
enum class SettingsSheetTab(
  val label: String,
  val tag: String,
  val icon: ImageVector,
) {
  ALL("Todo", "settings_tab_all", Icons.Outlined.Dashboard),
  AUDIO("Audio", "settings_tab_audio", Icons.Outlined.Tune),
  VISUALES("Visuales", "settings_tab_visuales", Icons.Outlined.Waves),
  IA_CUENTA("IA y Cuenta", "settings_tab_ai_account", Icons.Outlined.AutoAwesome),
  FICHA_TECNICA("Ficha técnica", "settings_tab_tech_spec", Icons.Outlined.Info),
}

/**
 * Tarjeta tipo cristal esmerilado blanquecino-azulado sobre `#000000` con sutil iluminación
 * inferior Gemini Blue (`#4F8EF7`). Sin `Modifier.blur()` en vivo para scroll fluido a 60/120 fps.
 */
@Composable
internal fun FrostedGlassSettingsCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 20.dp,
  glowIntensity: Float = 1f,
  contentPaddingHorizontal: Dp = 16.dp,
  contentPaddingVertical: Dp = 15.dp,
  contentArrangement: Arrangement.Vertical = Arrangement.spacedBy(14.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  val shape = RoundedCornerShape(cornerRadius)
  val borderBrush =
    remember {
      Brush.verticalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.White.copy(alpha = 0.26f),
            0.42f to Color.White.copy(alpha = 0.10f),
            1.0f to GeminiBlueLight.copy(alpha = 0.34f),
          )
      )
    }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .drawWithCache {
          val w = size.width
          val h = size.height
          val frostedBase =
            Brush.verticalGradient(
              colorStops =
                arrayOf(
                  0.0f to Color(0xFF1F2633).copy(alpha = 0.78f),
                  0.45f to Color(0xFF141924).copy(alpha = 0.86f),
                  1.0f to Color(0xFF0D111A).copy(alpha = 0.93f),
                )
            )
          val topSheen =
            Brush.verticalGradient(
              colorStops =
                arrayOf(
                  0.0f to Color.White.copy(alpha = 0.13f),
                  0.24f to Color.White.copy(alpha = 0.035f),
                  0.52f to Color.Transparent,
                )
            )
          val bottomGlowAlpha = (0.24f * glowIntensity).coerceIn(0f, 0.32f)
          val bottomBlueGlow =
            Brush.radialGradient(
              colorStops =
                arrayOf(
                  0.0f to GeminiBlue.copy(alpha = bottomGlowAlpha),
                  0.46f to GeminiBlueLight.copy(alpha = bottomGlowAlpha * 0.36f),
                  1.0f to Color.Transparent,
                ),
              center = Offset(w * 0.5f, h * 1.06f),
              radius = maxOf(w * 0.72f, 120f),
            )
          val edgeStripHeight = 1.6.dp.toPx()
          val bottomAccentEdge =
            Brush.horizontalGradient(
              colorStops =
                arrayOf(
                  0.0f to Color.Transparent,
                  0.22f to GeminiBlueLight.copy(alpha = (0.36f * glowIntensity).coerceIn(0f, 0.45f)),
                  0.50f to GeminiBlue.copy(alpha = (0.58f * glowIntensity).coerceIn(0f, 0.65f)),
                  0.78f to GeminiBlueLight.copy(alpha = (0.36f * glowIntensity).coerceIn(0f, 0.45f)),
                  1.0f to Color.Transparent,
                )
            )
          onDrawBehind {
            drawRect(brush = frostedBase)
            drawRect(brush = topSheen)
            drawRect(brush = bottomBlueGlow)
            drawRect(
              brush = bottomAccentEdge,
              topLeft = Offset(0f, size.height - edgeStripHeight),
              size = Size(size.width, edgeStripHeight),
            )
          }
        }
        .border(width = 0.85.dp, brush = borderBrush, shape = shape)
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = contentPaddingHorizontal, vertical = contentPaddingVertical),
      verticalArrangement = contentArrangement,
      content = content,
    )
  }
}

/**
 * Botón circular minimalista de tres puntos (⋮) de 34.dp para la Top Bar de Biblioteca,
 * con área táctil accesible de 48.dp y respuesta elástica Obsidian Monolith.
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
        .semantics { contentDescription = "Abrir ajustes y acerca de ProMusic" }
        .obsidianPress(targetScale = 0.92f, role = Role.Button, onClick = onClick)
        .testTag("library_more_options_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(34.dp)
          .clip(CircleShape)
          .background(MonolithSurfaceActive)
          .border(0.75.dp, TopBarActionBorder, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.MoreVert,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

/**
 * Hoja modal flagship "Ajustes y acerca de" con estética Google Pixel / Material 3
 * integrada a la paleta Obsidian Monolith + 2% rosa cuarzo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesYAcercaSheet(
  crossfadeSeconds: Int,
  sleepTimerRemainingSec: Int?,
  geminiKeyStatus: GeminiKeyStatus,
  staticVisualMode: Boolean = false,
  invertHorizontalSwipe: Boolean = false,
  floatingBubbleEnabled: Boolean = false,
  userProfile: UserProfile = UserProfile(),
  cloudSync: CloudSyncState = CloudSyncState(),
  audiusDiagnostics: AudiusDiagnostics = AudiusDiagnostics(),
  geminiDiagnostics: GeminiDiagnostics = GeminiDiagnostics(),
  audioOutputDevice: AudioOutputDeviceInfo = AudioOutputDeviceInfo(),
  currentTrack: Track? = null,
  dspSettings: DspSettings = DspSettings(),
  dspTelemetry: DspTelemetryState = DspTelemetryState(),
  isPlaying: Boolean = false,
  onSetCrossfadeSeconds: (Int) -> Unit,
  onSetSleepTimerMinutes: (Int) -> Unit,
  onSetStaticVisualMode: (Boolean) -> Unit = {},
  onSetInvertHorizontalSwipe: (Boolean) -> Unit = {},
  onSetFloatingBubbleEnabled: (Boolean) -> Unit = {},
  onSignInWithGoogle: () -> Unit = {},
  onSyncCloudNow: () -> Unit = {},
  onSetAiPersonalizationEnabled: (Boolean) -> Unit = {},
  onSignOutCloud: () -> Unit = {},
  onOpenWelcomeOnboarding: () -> Unit = {},
  onSaveGeminiApiKey: (String) -> Unit,
  onClearGeminiApiKey: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current
  val haptic = LocalHapticFeedback.current
  var selectedTab by remember { mutableStateOf(SettingsSheetTab.ALL) }
  var linkedInError by remember { mutableStateOf<String?>(null) }
  var overlayPermissionHint by remember { mutableStateOf<String?>(null) }
  var lastSelectedTimerMinutes by remember { mutableStateOf<Int?>(null) }
  var showGeminiKeyDialog by remember { mutableStateOf(false) }
  var showVoiceFeedbackSheet by remember { mutableStateOf(false) }

  val showAudio = selectedTab == SettingsSheetTab.ALL || selectedTab == SettingsSheetTab.AUDIO
  val showVisuals = selectedTab == SettingsSheetTab.ALL || selectedTab == SettingsSheetTab.VISUALES
  val showAiAccount = selectedTab == SettingsSheetTab.ALL || selectedTab == SettingsSheetTab.IA_CUENTA
  val showTechSpec = selectedTab == SettingsSheetTab.ALL || selectedTab == SettingsSheetTab.FICHA_TECNICA

  val remainingSeconds = sleepTimerRemainingSec ?: 0
  val isSleepTimerActive = remainingSeconds > 0
  val activeTimerPreset =
    if (!isSleepTimerActive) {
      0
    } else {
      lastSelectedTimerMinutes ?: inferSleepTimerBucketMinutes(remainingSeconds)
    }

  val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBackdrop,
    contentColor = InkPrimary,
    shape = sheetShape,
    dragHandle = null,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .border(width = 0.75.dp, color = MonolithHairline, shape = sheetShape)
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState()),
    ) {
      // Manija superior limpia estilo Google Sheet (32.dp x 4.dp)
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(32.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(50))
              .background(DragHandleColor)
        )
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        // =========================================================================
        // ENCABEZADO ESTILO FICHA TÉCNICA PLAY STORE + RESUMEN EN VIVO
        // =========================================================================
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f).padding(end = 10.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Ajustes y ficha técnica",
                  fontFamily = FontFamily.SansSerif,
                  fontWeight = FontWeight.Bold,
                  fontSize = 18.sp,
                  letterSpacing = (-0.3).sp,
                  color = InkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(50))
                      .background(VersionPillSurface)
                      .border(
                        width = 0.75.dp,
                        color = GeminiBlueLight.copy(alpha = 0.30f),
                        shape = RoundedCornerShape(50),
                      )
                      .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    color = GeminiBlueLight,
                    maxLines = 1,
                  )
                }
              }
              Text(
                text = "Salida: ${EngineerHudDiagnosticsFormatter.formatAudioOutputLine(audioOutputDevice)}",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = AuthorSubtitleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // Barra horizontal de pestañas estilo Play Store
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("settings_tab_bar"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            SettingsSheetTab.entries.forEach { tab ->
              val isSelected = selectedTab == tab
              val pillShape = RoundedCornerShape(50)
              val bgColor by
                animateColorAsState(
                  targetValue =
                    if (isSelected) GeminiBlue.copy(alpha = 0.22f)
                    else Color.White.copy(alpha = 0.06f),
                  animationSpec = tween(180),
                  label = "settings_tab_bg_${tab.name}",
                )
              val borderColor by
                animateColorAsState(
                  targetValue =
                    if (isSelected) GeminiBlueLight.copy(alpha = 0.58f)
                    else Color.White.copy(alpha = 0.12f),
                  animationSpec = tween(180),
                  label = "settings_tab_border_${tab.name}",
                )
              val contentColor by
                animateColorAsState(
                  targetValue = if (isSelected) IvoryAccent else InkSecondary,
                  animationSpec = tween(180),
                  label = "settings_tab_fg_${tab.name}",
                )

              Row(
                modifier =
                  Modifier.clip(pillShape)
                    .background(bgColor)
                    .border(0.75.dp, borderColor, pillShape)
                    .obsidianPress(
                      targetScale = 0.96f,
                      role = Role.Tab,
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = tab
                      },
                    )
                    .padding(horizontal = 13.dp, vertical = 8.dp)
                    .testTag(tab.tag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = null,
                  tint = if (isSelected) GeminiBlueLight else TitaniumAccent,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = tab.label,
                  fontFamily = FontFamily.SansSerif,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                  fontSize = 12.sp,
                  color = contentColor,
                  maxLines = 1,
                )
              }
            }
          }
        }

        // =========================================================================
        // PESTAÑA: AUDIO — PREFERENCIAS DE REPRODUCCIÓN Y CONTROLES
        // =========================================================================
        if (showAudio) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("settings_section_audio"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "AUDIO Y REPRODUCCIÓN",
              style = SectionOverlineStyle,
              modifier = Modifier.padding(horizontal = 4.dp),
            )

            FrostedGlassSettingsCard(
              contentPaddingHorizontal = 16.dp,
              contentPaddingVertical = 16.dp,
              contentArrangement = Arrangement.spacedBy(16.dp),
            ) {
              // Bloque 1: Transición suave
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Transición suave",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Text(
                    text = if (crossfadeSeconds > 0) "${crossfadeSeconds}s activo" else "Apagado",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = if (crossfadeSeconds > 0) GeminiBlueLight else InkSectionLabel,
                    maxLines = 1,
                  )
                }

                SegmentedOptionRail(
                  options = listOf(0 to "Apagado", 3 to "3s", 5 to "5s"),
                  selectedValue = crossfadeSeconds,
                  tagPrefix = "settings_crossfade",
                  tagSuffix = "s",
                  onSelect = onSetCrossfadeSeconds,
                )
              }

              HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

              // Bloque 2: Temporizador de apagado
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Temporizador",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )

                  if (isSleepTimerActive) {
                    Row(
                      modifier =
                        Modifier.clip(RoundedCornerShape(50))
                          .background(VersionPillSurface)
                          .border(
                            width = 0.75.dp,
                            color = GeminiBlueLight.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(50),
                          )
                          .padding(horizontal = 8.dp, vertical = 3.dp)
                          .testTag("settings_sleep_timer_countdown"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      GeminiLiveDot(dotSize = 4.5.dp, haloSize = 10.dp)
                      Text(
                        text = formatCountdownSeconds(remainingSeconds),
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = GeminiBlueLight,
                        maxLines = 1,
                      )
                    }
                  } else {
                    Text(
                      text = "Apagado",
                      fontFamily = FontFamily.SansSerif,
                      fontWeight = FontWeight.Medium,
                      fontSize = 11.5.sp,
                      color = InkSectionLabel,
                      maxLines = 1,
                    )
                  }
                }

                SegmentedOptionRail(
                  options = listOf(0 to "Apagado", 15 to "15m", 30 to "30m", 60 to "60m"),
                  selectedValue = activeTimerPreset,
                  tagPrefix = "settings_sleep_timer",
                  tagSuffix = "m",
                  onSelect = { minutes ->
                    lastSelectedTimerMinutes = if (minutes == 0) null else minutes
                    onSetSleepTimerMinutes(minutes)
                  },
                )
              }

              HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

              // Bloque 3: Invertir dirección de gestos horizontales en NowPlayingScreen
              val swipeModeRowShape = RoundedCornerShape(14.dp)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(swipeModeRowShape)
                    .background(FrostedInnerFill)
                    .border(0.75.dp, FrostedInnerBorder, swipeModeRowShape)
                    .toggleable(
                      value = invertHorizontalSwipe,
                      role = Role.Switch,
                      onValueChange = onSetInvertHorizontalSwipe,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_invert_horizontal_swipe_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Invertir gestos horizontales",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (invertHorizontalSwipe) {
                        "Invertido · Izquierda = Anterior · Derecha = Siguiente"
                      } else {
                        "Estándar · Izquierda = Siguiente · Derecha = Anterior"
                      },
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    color = AuthorSubtitleInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Switch(
                  checked = invertHorizontalSwipe,
                  onCheckedChange = null,
                  colors =
                    SwitchDefaults.colors(
                      checkedThumbColor = MonolithBlack,
                      checkedTrackColor = GeminiBlueLight,
                      checkedBorderColor = GeminiBlueLight,
                      uncheckedThumbColor = TitaniumAccent,
                      uncheckedTrackColor = MonolithSurfaceActive,
                      uncheckedBorderColor = FrostedInnerBorder,
                    ),
                )
              }

              HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

              // Bloque 4: Burbuja flotante opcional de bajo consumo (SYSTEM_ALERT_WINDOW)
              val bubbleRowShape = RoundedCornerShape(14.dp)
              val hasOverlayPermissionNow = FloatingBubbleOverlayController.hasOverlayPermission(context)
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(bubbleRowShape)
                      .background(FrostedInnerFill)
                      .border(0.75.dp, FrostedInnerBorder, bubbleRowShape)
                      .toggleable(
                        value = floatingBubbleEnabled,
                        role = Role.Switch,
                        onValueChange = { requested ->
                          if (requested) {
                            if (FloatingBubbleOverlayController.hasOverlayPermission(context)) {
                              overlayPermissionHint = null
                              onSetFloatingBubbleEnabled(true)
                            } else {
                              overlayPermissionHint =
                                "Concede permiso de superposición en Android y vuelve a activar la burbuja."
                              runCatching {
                                context.startActivity(
                                  FloatingBubbleOverlayController.createOverlayPermissionIntent(context)
                                )
                              }
                            }
                          } else {
                            overlayPermissionHint = null
                            onSetFloatingBubbleEnabled(false)
                          }
                        },
                      )
                      .padding(horizontal = 12.dp, vertical = 10.dp)
                      .testTag("settings_floating_bubble_toggle"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = "Burbuja flotante (overlay)",
                      fontFamily = FontFamily.SansSerif,
                      fontWeight = FontWeight.Medium,
                      fontSize = 13.5.sp,
                      color = InkPrimary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        when {
                          floatingBubbleEnabled && hasOverlayPermissionNow ->
                            "Activa · Modo reposo automático (~28% opacidad)"
                          !hasOverlayPermissionNow ->
                            "Requiere permiso del sistema (mostrar sobre otras apps)"
                          else ->
                            "Mini-reproductor compacto desacoplado de bajo consumo"
                        },
                      fontFamily = FontFamily.SansSerif,
                      fontSize = 11.sp,
                      color = AuthorSubtitleInk,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  Switch(
                    checked = floatingBubbleEnabled,
                    onCheckedChange = null,
                    colors =
                      SwitchDefaults.colors(
                        checkedThumbColor = MonolithBlack,
                        checkedTrackColor = GeminiBlueLight,
                        checkedBorderColor = GeminiBlueLight,
                        uncheckedThumbColor = TitaniumAccent,
                        uncheckedTrackColor = MonolithSurfaceActive,
                        uncheckedBorderColor = FrostedInnerBorder,
                      ),
                  )
                }

                overlayPermissionHint?.let { hint ->
                  Text(
                    text = hint,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    color = TitaniumAccent,
                    modifier =
                      Modifier.padding(horizontal = 4.dp)
                        .testTag("settings_floating_bubble_permission_hint"),
                  )
                }
              }
            }
          }
        }

        // =========================================================================
        // PESTAÑA: VISUALES — MALLA 3D MORFEABLE AUDIORÍTMICA Y AHORRO DE BATERÍA
        // =========================================================================
        if (showVisuals) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("settings_section_visuals"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "VISUALES 3D Y BATERÍA",
              style = SectionOverlineStyle,
              modifier = Modifier.padding(horizontal = 4.dp),
            )

            FrostedGlassSettingsCard(
              contentPaddingHorizontal = 16.dp,
              contentPaddingVertical = 15.dp,
              contentArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Toggle principal de modo visual estático / ahorro de batería
              val visualModeRowShape = RoundedCornerShape(14.dp)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(visualModeRowShape)
                    .background(FrostedInnerFill)
                    .border(0.75.dp, FrostedInnerBorder, visualModeRowShape)
                    .toggleable(
                      value = staticVisualMode,
                      role = Role.Switch,
                      onValueChange = onSetStaticVisualMode,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_static_visual_mode_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Visuales estáticos (ahorro de batería)",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (staticVisualMode) {
                        "Modo estático · Fondo fijo sin animaciones"
                      } else {
                        "Modo dinámico · Malla 3D audiorítmica solo al reproducir"
                      },
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    color = AuthorSubtitleInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Switch(
                  checked = staticVisualMode,
                  onCheckedChange = null,
                  colors =
                    SwitchDefaults.colors(
                      checkedThumbColor = MonolithBlack,
                      checkedTrackColor = GeminiBlueLight,
                      checkedBorderColor = GeminiBlueLight,
                      uncheckedThumbColor = TitaniumAccent,
                      uncheckedTrackColor = MonolithSurfaceActive,
                      uncheckedBorderColor = FrostedInnerBorder,
                    ),
                )
              }

              // Fichas compactas del motor visual estilo Play Store
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                BentoSpecTile(
                  icon = Icons.Outlined.Waves,
                  label = "Malla 3D",
                  value = "Ola · Túnel · Tela · Espiral",
                  modifier = Modifier.weight(1f),
                )
                BentoSpecTile(
                  icon = Icons.Outlined.Layers,
                  label = "Estado",
                  value = if (staticVisualMode) "Ahorro estático" else "Dinámico GPU",
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        // =========================================================================
        // PESTAÑA: IA Y CUENTA — GOOGLE SIGN-IN OPCIONAL + GEMINI API KEY
        // =========================================================================
        if (showAiAccount) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("settings_section_ai_account"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CloudAccountSettingsCard(
              userProfile = userProfile,
              cloudSync = cloudSync,
              onSignInWithGoogle = onSignInWithGoogle,
              onSyncNow = onSyncCloudNow,
              onSetAiPersonalizationEnabled = onSetAiPersonalizationEnabled,
              onSignOut = onSignOutCloud,
            )

            FrostedGlassSettingsCard(
              contentPaddingHorizontal = 14.dp,
              contentPaddingVertical = 12.dp,
              contentArrangement = Arrangement.spacedBy(10.dp),
            ) {
              // Gestión segura BYOK de Gemini API Key (Viernes AI)
              val keyRowShape = RoundedCornerShape(14.dp)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(keyRowShape)
                    .background(FrostedInnerFill)
                    .border(0.5.dp, FrostedInnerBorder, keyRowShape)
                    .obsidianPress(
                      targetScale = 0.98f,
                      role = Role.Button,
                      onClick = { showGeminiKeyDialog = true },
                    )
                    .padding(horizontal = 12.dp, vertical = 11.dp)
                    .testTag("settings_gemini_key_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(32.dp)
                      .clip(CircleShape)
                      .background(EmblemSurface)
                      .border(0.5.dp, TopBarActionBorder, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    tint = if (geminiKeyStatus.isConfigured) GeminiBlueLight else TitaniumAccent,
                    modifier = Modifier.size(16.dp),
                  )
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Gemini API Key (Viernes AI)",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      when (geminiKeyStatus.source) {
                        GeminiKeySource.USER_DATASTORE ->
                          "Clave personal · ${geminiKeyStatus.maskedPreview}"
                        GeminiKeySource.BUILD_CONFIG ->
                          "Prueba local · ${geminiKeyStatus.maskedPreview}"
                        GeminiKeySource.PROXY_BACKEND ->
                          "Proxy Cloud Run · ${geminiKeyStatus.maskedPreview}"
                        GeminiKeySource.NONE -> "Toca para ingresar tu clave de Gemini"
                      },
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    color = AuthorSubtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  val badgeText =
                    when (geminiKeyStatus.source) {
                      GeminiKeySource.USER_DATASTORE -> "Activa"
                      GeminiKeySource.BUILD_CONFIG -> "Local"
                      GeminiKeySource.PROXY_BACKEND -> "Proxy"
                      GeminiKeySource.NONE -> "Sin clave"
                    }
                  val badgeColor =
                    when (geminiKeyStatus.source) {
                      GeminiKeySource.USER_DATASTORE -> GeminiBlueLight
                      GeminiKeySource.BUILD_CONFIG -> TitaniumAccent
                      GeminiKeySource.PROXY_BACKEND -> GeminiBlueLight
                      GeminiKeySource.NONE -> InkSectionLabel
                    }
                  Box(
                    modifier =
                      Modifier.clip(RoundedCornerShape(50))
                        .background(VersionPillSurface)
                        .border(
                          width = 0.5.dp,
                          color =
                            if (geminiKeyStatus.isConfigured) GeminiBlueLight.copy(alpha = 0.28f)
                            else MonolithHairline,
                          shape = RoundedCornerShape(50),
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                  ) {
                    Text(
                      text = badgeText,
                      fontFamily = FontFamily.SansSerif,
                      fontWeight = FontWeight.Medium,
                      fontSize = 10.sp,
                      color = badgeColor,
                      maxLines = 1,
                    )
                  }
                  Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = InkSectionLabel,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
        }

        // =========================================================================
        // PESTAÑA: FICHA TÉCNICA — HUD, FEEDBACK, GUÍA RÁPIDA Y DESARROLLADOR
        // =========================================================================
        if (showTechSpec) {
          Column(
            modifier = Modifier.fillMaxWidth().testTag("settings_section_tech_spec"),
            verticalArrangement = Arrangement.spacedBy(18.dp),
          ) {
            // Diagnóstico de red e IA / Modo Ingeniero HUD
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "DIAGNÓSTICO DE RED E IA",
                style = SectionOverlineStyle,
                modifier = Modifier.padding(horizontal = 4.dp),
              )

              DiagnosticsMicroPanelCard(
                audiusDiagnostics = audiusDiagnostics,
                geminiDiagnostics = geminiDiagnostics,
                audioOutputDevice = audioOutputDevice,
                currentTrack = currentTrack,
                dspSettings = dspSettings,
                dspTelemetry = dspTelemetry,
                geminiKeySource = geminiKeyStatus.source,
                isPlaying = isPlaying,
                onOpenReportFeedback = { showVoiceFeedbackSheet = true },
              )
            }

            // Buzón de Feedback por Voz (exclusivo para desarrollador)
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "FEEDBACK DE USUARIOS",
                style = SectionOverlineStyle,
                modifier = Modifier.padding(horizontal = 4.dp),
              )

              VoiceFeedbackEntryCard(
                onOpenFeedbackBox = { showVoiceFeedbackSheet = true },
              )
            }

            // Reactivar mensaje de bienvenida / guía rápida
            FrostedGlassSettingsCard(
              cornerRadius = 18.dp,
              glowIntensity = 0.7f,
              contentPaddingHorizontal = 12.dp,
              contentPaddingVertical = 10.dp,
              contentArrangement = Arrangement.spacedBy(0.dp),
            ) {
              val welcomeRowShape = RoundedCornerShape(12.dp)
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(welcomeRowShape)
                    .background(FrostedInnerFill)
                    .border(0.5.dp, FrostedInnerBorder, welcomeRowShape)
                    .obsidianPress(
                      targetScale = 0.98f,
                      role = Role.Button,
                      onClick = onOpenWelcomeOnboarding,
                    )
                    .padding(horizontal = 12.dp, vertical = 11.dp)
                    .testTag("settings_reopen_welcome_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(32.dp)
                      .clip(CircleShape)
                      .background(EmblemSurface)
                      .border(0.5.dp, TopBarActionBorder, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = GeminiBlueLight,
                    modifier = Modifier.size(16.dp),
                  )
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "Ver bienvenida / Guía rápida",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Audio Pro DSP, Audius directo y Viernes AI híbrido",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    color = AuthorSubtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Icon(
                  imageVector = Icons.Rounded.ChevronRight,
                  contentDescription = null,
                  tint = InkSectionLabel,
                  modifier = Modifier.size(16.dp),
                )
              }
            }

            // Ficha técnica y desarrollador estilo Play Store + cristal esmerilado
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "FICHA TÉCNICA Y DESARROLLADOR",
                style = SectionOverlineStyle,
                modifier = Modifier.padding(horizontal = 4.dp),
              )

              FrostedGlassSettingsCard(
                cornerRadius = 22.dp,
                contentPaddingHorizontal = 16.dp,
                contentPaddingVertical = 16.dp,
                contentArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                  Modifier.obsidianContourShimmer(
                      cornerRadius = 22.dp,
                      intensity = if (staticVisualMode) 0f else 0.72f,
                      enabled = !staticVisualMode,
                    )
                    .testTag("developer_spec_card"),
              ) {
                // Fila superior de identidad de app
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EmblemSurface)
                        .border(0.75.dp, TopBarActionBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                  ) {
                    AcousticWaveEmblem(modifier = Modifier.size(22.dp))
                  }

                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                      Text(
                        text = "ProMusic",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        letterSpacing = (-0.3).sp,
                        color = InkPrimary,
                        maxLines = 1,
                      )
                      Box(
                        modifier =
                          Modifier.clip(RoundedCornerShape(50))
                            .background(VersionPillSurface)
                            .border(
                              width = 0.75.dp,
                              color = GeminiBlueLight.copy(alpha = 0.28f),
                              shape = RoundedCornerShape(50),
                            )
                            .padding(horizontal = 7.dp, vertical = 1.5.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = "v${BuildConfig.VERSION_NAME}",
                          fontFamily = FontFamily.SansSerif,
                          fontWeight = FontWeight.Medium,
                          fontSize = 10.5.sp,
                          color = GeminiBlueLight,
                          maxLines = 1,
                        )
                      }
                    }
                    Text(
                      text = "Audio de alta precisión",
                      fontFamily = FontFamily.SansSerif,
                      fontWeight = FontWeight.Normal,
                      fontSize = 12.sp,
                      color = AuthorSubtitleInk,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                // Bloque de Autor estilo Credencial
                val authorCardShape = RoundedCornerShape(16.dp)
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(authorCardShape)
                      .background(InnerTonalSurface)
                      .border(0.5.dp, InnerTonalBorder, authorCardShape)
                      .padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                      Box(
                        modifier =
                          Modifier.size(36.dp)
                            .clip(CircleShape)
                            .background(AuthorMonogramSurface)
                            .border(0.75.dp, TopBarActionBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = "RT",
                          fontFamily = FontFamily.SansSerif,
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 12.5.sp,
                          letterSpacing = 0.3.sp,
                          color = IvoryAccent,
                        )
                      }
                      Box(
                        modifier =
                          Modifier.align(Alignment.BottomEnd)
                            .offset(x = 1.dp, y = 1.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141924))
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(GeminiBlueLight)
                      )
                    }

                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(1.5.dp),
                    ) {
                      Text(
                        text = "DESARROLLADO POR",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.2.sp,
                        color = InkSectionLabel,
                        maxLines = 1,
                      )
                      Text(
                        text = "Jose Alberto Rodríguez Tellez",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        letterSpacing = (-0.15).sp,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "Alberto RT · Digital Innovation & AI Solutions",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.5.sp,
                        color = AuthorSubtitleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }

                  // Botón Google Pill de LinkedIn con manejo seguro (runCatching)
                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val linkedInShape = RoundedCornerShape(50)
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .height(40.dp)
                          .clip(linkedInShape)
                          .background(EmblemSurface)
                          .border(0.75.dp, TopBarActionBorder, linkedInShape)
                          .obsidianPress(
                            targetScale = 0.97f,
                            role = Role.Button,
                            onClick = {
                              linkedInError = null
                              runCatching { uriHandler.openUri(DEVELOPER_LINKEDIN_URL) }
                                .onFailure {
                                  linkedInError =
                                    "No se encontró un navegador disponible para abrir LinkedIn."
                                }
                            },
                          )
                          .padding(horizontal = 16.dp)
                          .testTag("developer_linkedin_button"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.Center,
                    ) {
                      Text(
                        text = "Conectar en LinkedIn",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = GeminiBlueLight,
                        modifier = Modifier.size(15.dp),
                      )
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
                }

                // Especificaciones en cuadrícula compacta Bento 2x2 estilo ficha Play Store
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
                      value = "Android · Compose",
                      modifier = Modifier.weight(1f),
                    )
                    BentoSpecTile(
                      icon = Icons.Outlined.GraphicEq,
                      label = "Acústica",
                      value = "DSP 10 bandas",
                      modifier = Modifier.weight(1f),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    BentoSpecTile(
                      icon = Icons.Outlined.Waves,
                      label = "Visuales",
                      value = "Malla 3D · 4 formas",
                      modifier = Modifier.weight(1f),
                    )
                    BentoSpecTile(
                      icon = Icons.Outlined.Layers,
                      label = "Diseño",
                      value = "Obsidian Glass",
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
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

  if (showVoiceFeedbackSheet) {
    VoiceFeedbackModalSheet(
      audiusDiagnostics = audiusDiagnostics,
      geminiDiagnostics = geminiDiagnostics,
      onDismiss = { showVoiceFeedbackSheet = false },
    )
  }
}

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
    containerColor = SheetBackdrop,
    titleContentColor = InkPrimary,
    textContentColor = InkSecondary,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = "Gemini API Key (Viernes AI)",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        color = InkPrimary,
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
          color = InkSecondary,
        )

        if (geminiKeyStatus.isConfigured) {
          Text(
            text =
              when (geminiKeyStatus.source) {
                GeminiKeySource.USER_DATASTORE ->
                  "Clave actual guardada: ${geminiKeyStatus.maskedPreview}"
                GeminiKeySource.BUILD_CONFIG ->
                  "Usando clave local (debug): ${geminiKeyStatus.maskedPreview}"
                GeminiKeySource.PROXY_BACKEND ->
                  "Conectado vía proxy Cloud Run: ${geminiKeyStatus.maskedPreview}"
                GeminiKeySource.NONE -> ""
              },
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.5.sp,
            color = GeminiBlueLight,
          )
        }

        OutlinedTextField(
          value = keyInput,
          onValueChange = { keyInput = it },
          singleLine = true,
          label = { Text("Nueva API Key de Google Gemini", fontSize = 12.sp) },
          placeholder = { Text("Pega tu clave aquí...", color = InkSectionLabel, fontSize = 13.sp) },
          visualTransformation =
            if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showKeyText = !showKeyText }) {
              Icon(
                imageVector =
                  if (showKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (showKeyText) "Ocultar clave" else "Mostrar clave",
                tint = TitaniumAccent,
                modifier = Modifier.size(18.dp),
              )
            }
          },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = InkPrimary,
              unfocusedTextColor = InkPrimary,
              focusedBorderColor = GeminiBlueLight,
              unfocusedBorderColor = MonolithHairline,
              focusedLabelColor = GeminiBlueLight,
              unfocusedLabelColor = InkMuted,
              cursorColor = GeminiBlueLight,
              focusedContainerColor = InnerTonalSurface,
              unfocusedContainerColor = InnerTonalSurface,
            ),
          modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(keyInput) },
        enabled = keyInput.trim().isNotEmpty(),
        modifier = Modifier.testTag("gemini_api_key_save_button"),
      ) {
        Text(
          text = "Guardar",
          fontWeight = FontWeight.SemiBold,
          color = if (keyInput.trim().isNotEmpty()) IvoryAccent else InkSectionLabel,
        )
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
          Text(text = "Cancelar", color = InkSecondary)
        }
      }
    },
  )
}

/**
 * Riel segmentado unificado estilo Material 3 / Google Settings (#090A0D, padding 3.dp).
 */
@Composable
private fun SegmentedOptionRail(
  options: List<Pair<Int, String>>,
  selectedValue: Int,
  tagPrefix: String,
  tagSuffix: String,
  onSelect: (Int) -> Unit,
) {
  val railShape = RoundedCornerShape(14.dp)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(railShape)
        .background(SegmentedRailSurface)
        .border(0.5.dp, SegmentedRailBorder, railShape)
        .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEach { (value, label) ->
      val selected = selectedValue == value
      val bgColor by
        animateColorAsState(
          targetValue = if (selected) IvoryAccent else Color.Transparent,
          animationSpec = tween(180),
          label = "segment_bg_${tagPrefix}_$value",
        )
      val fgColor by
        animateColorAsState(
          targetValue = if (selected) MonolithBlack else InkSecondary,
          animationSpec = tween(180),
          label = "segment_fg_${tagPrefix}_$value",
        )

      val itemShape = RoundedCornerShape(11.dp)
      Box(
        modifier =
          Modifier.weight(1f)
            .height(34.dp)
            .clip(itemShape)
            .background(bgColor)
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

/**
 * Emblema geométrico minimalista de onda acústica en blanco marfil y plata titanio.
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
      val color = if (i == 2) IvoryAccent else TitaniumAccent.copy(alpha = if (i == 1 || i == 3) 0.9f else 0.55f)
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
) {
  val tileShape = RoundedCornerShape(12.dp)
  Column(
    modifier =
      modifier
        .clip(tileShape)
        .background(InnerTonalSurface)
        .border(0.5.dp, InnerTonalBorder, tileShape)
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        color = InkSectionLabel,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Text(
      text = value,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 11.5.sp,
      color = SpecValueInk,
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
  val tileShape = RoundedCornerShape(12.dp)
  Row(
    modifier =
      modifier
        .clip(tileShape)
        .background(InnerTonalSurface)
        .border(0.5.dp, InnerTonalBorder, tileShape)
        .padding(horizontal = 12.dp, vertical = 10.dp),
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
        tint = TitaniumAccent,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        color = InkSectionLabel,
        maxLines = 1,
      )
    }
    Text(
      text = value,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 11.5.sp,
      color = SpecValueInk,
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

/**
 * Ficha Técnica (Modo Ingeniero HUD) en paleta Total Black / Obsidian (#000000),
 * conectada en vivo (sin polling en pausa) a `audiusDiagnostics`, `geminiDiagnostics`,
 * `audioOutputDevice`, `currentTrack`, `dspSettings`, `dspTelemetry` y origen de clave Gemini.
 */
@Composable
fun DiagnosticsMicroPanelCard(
  audiusDiagnostics: AudiusDiagnostics,
  geminiDiagnostics: GeminiDiagnostics,
  audioOutputDevice: AudioOutputDeviceInfo = AudioOutputDeviceInfo(),
  currentTrack: Track? = null,
  dspSettings: DspSettings = DspSettings(),
  dspTelemetry: DspTelemetryState = DspTelemetryState(),
  geminiKeySource: GeminiKeySource = GeminiKeySource.NONE,
  isPlaying: Boolean = false,
  onOpenReportFeedback: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  val haptic = LocalHapticFeedback.current
  var copiedNotice by remember { mutableStateOf(false) }

  FrostedGlassSettingsCard(
    cornerRadius = 20.dp,
    contentPaddingHorizontal = 16.dp,
    contentPaddingVertical = 14.dp,
    contentArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.testTag("settings_diagnostics_card"),
  ) {
    // Encabezado HUD Modo Ingeniero
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "MODO INGENIERO HUD",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
          letterSpacing = 1.1.sp,
          color = TitaniumAccent,
          maxLines = 1,
        )
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(50))
              .background(InnerTonalSurface)
              .border(0.5.dp, SubtleHairline, RoundedCornerShape(50))
              .padding(horizontal = 7.dp, vertical = 1.5.dp),
        ) {
          Text(
            text = if (isPlaying) "En vivo" else "En pausa",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            color = if (isPlaying) GeminiBlueLight else AuthorSubtitleInk,
            maxLines = 1,
          )
        }
      }
    }

    HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

    // Bloque 0 — Telemetría de Audio, Pista/Stream, Pipeline DSP y Proxy / Clave Gemini (monoespaciada)
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      EngineerHudKeyValueRow(
        label = "Salida",
        value = EngineerHudDiagnosticsFormatter.formatAudioOutputLine(audioOutputDevice),
        valueTag = "diagnostics_audio_output",
      )
      EngineerHudKeyValueRow(
        label = "Pista / Stream",
        value =
          EngineerHudDiagnosticsFormatter.formatTrackStreamLine(
            track = currentTrack,
            telemetrySampleRateHz = dspTelemetry.sampleRateHz,
          ),
        valueTag = "diagnostics_track_stream",
      )
      EngineerHudKeyValueRow(
        label = "DSP Pipeline",
        value = EngineerHudDiagnosticsFormatter.formatDspPipelineLine(dspSettings, dspTelemetry),
        valueTag = "diagnostics_dsp_pipeline",
      )
      EngineerHudKeyValueRow(
        label = "Proxy / Clave",
        value = EngineerHudDiagnosticsFormatter.formatGeminiKeySource(geminiKeySource),
        valueTag = "diagnostics_gemini_key_source",
      )
    }

    HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

    // Bloque 1 — Audius
    val audiusHealthy =
      audiusDiagnostics.lastHttpCode in 200..299 && audiusDiagnostics.lastErrorMessage == null
    val audiusHasError =
      !audiusDiagnostics.lastErrorMessage.isNullOrBlank() ||
        (audiusDiagnostics.lastHttpCode != null && audiusDiagnostics.lastHttpCode !in 200..299)
    val audiusDotColor =
      when {
        audiusHasError -> MonolithError
        audiusHealthy -> GeminiBlueLight
        else -> TitaniumMuted
      }

    Column(
      modifier = Modifier.fillMaxWidth().testTag("diagnostics_audius_section"),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Box(
            modifier = Modifier.size(6.dp).clip(CircleShape).background(audiusDotColor)
          )
          Text(
            text = "Audius",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = InkPrimary,
            maxLines = 1,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DiagnosticsStatusPill(
            text = audiusDiagnostics.lastHttpCode?.let { "HTTP $it" } ?: "En espera",
            isHealthy = audiusHealthy,
            isError = audiusHasError,
            tag = "diagnostics_audius_http",
          )
          Text(
            text = formatDiagnosticsTimestamp(audiusDiagnostics.lastUpdatedAtMs),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = AuthorSubtitleInk,
            maxLines = 1,
            modifier = Modifier.testTag("diagnostics_audius_timestamp"),
          )
        }
      }

      Text(
        text = "Host: ${audiusDiagnostics.activeHost ?: "Sin host activo"}",
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        color = AuthorSubtitleInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("diagnostics_audius_host"),
      )

      if (!audiusDiagnostics.lastErrorMessage.isNullOrBlank()) {
        Text(
          text = audiusDiagnostics.lastErrorMessage,
          fontFamily = FontFamily.SansSerif,
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = MonolithError,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("diagnostics_audius_error"),
        )
      } else if (audiusDiagnostics.lastUpdatedAtMs > 0L) {
        Text(
          text = "Sin errores recientes",
          fontFamily = FontFamily.SansSerif,
          fontSize = 10.5.sp,
          color = AuthorSubtitleInk,
          maxLines = 1,
        )
      }
    }

    HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

    // Bloque 2 — Gemini
    val geminiHealthy =
      geminiDiagnostics.lastHttpCode in 200..299 && geminiDiagnostics.lastErrorMessage == null
    val geminiHasError =
      !geminiDiagnostics.lastErrorMessage.isNullOrBlank() ||
        (geminiDiagnostics.lastHttpCode != null && geminiDiagnostics.lastHttpCode !in 200..299)
    val geminiDotColor =
      when {
        geminiHasError -> MonolithError
        geminiHealthy -> GeminiBlueLight
        else -> TitaniumMuted
      }

    Column(
      modifier = Modifier.fillMaxWidth().testTag("diagnostics_gemini_section"),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Box(
            modifier = Modifier.size(6.dp).clip(CircleShape).background(geminiDotColor)
          )
          Text(
            text = "Gemini",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = InkPrimary,
            maxLines = 1,
          )
          if (geminiDiagnostics.usedFallback && geminiHealthy) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(InnerTonalSurface)
                  .border(0.5.dp, SubtleHairline, RoundedCornerShape(50))
                  .padding(horizontal = 6.dp, vertical = 1.dp)
                  .testTag("diagnostics_gemini_fallback_badge"),
            ) {
              Text(
                text = "Respaldo",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 9.5.sp,
                color = TitaniumAccent,
                maxLines = 1,
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DiagnosticsStatusPill(
            text = geminiDiagnostics.lastHttpCode?.let { "HTTP $it" } ?: "En espera",
            isHealthy = geminiHealthy,
            isError = geminiHasError,
            tag = "diagnostics_gemini_http",
          )
          Text(
            text = formatDiagnosticsTimestamp(geminiDiagnostics.lastUpdatedAtMs),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = AuthorSubtitleInk,
            maxLines = 1,
            modifier = Modifier.testTag("diagnostics_gemini_timestamp"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Modelo: ${geminiDiagnostics.activeModel ?: "Sin modelo activo"}",
          fontFamily = FontFamily.Monospace,
          fontSize = 10.5.sp,
          color = AuthorSubtitleInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 8.dp).testTag("diagnostics_gemini_model"),
        )
        Text(
          text = geminiDiagnostics.lastLatencyMs?.let { "${it} ms" } ?: "— ms",
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.5.sp,
          color = IvoryAccent,
          maxLines = 1,
          modifier = Modifier.testTag("diagnostics_gemini_latency"),
        )
      }

      if (!geminiDiagnostics.lastErrorMessage.isNullOrBlank()) {
        Text(
          text = geminiDiagnostics.lastErrorMessage,
          fontFamily = FontFamily.SansSerif,
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = MonolithError,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("diagnostics_gemini_error"),
        )
      } else if (geminiDiagnostics.lastUpdatedAtMs > 0L) {
        Text(
          text = "Sin errores recientes",
          fontFamily = FontFamily.SansSerif,
          fontSize = 10.5.sp,
          color = AuthorSubtitleInk,
          maxLines = 1,
        )
      }
    }

    HorizontalDivider(thickness = 0.5.dp, color = SubtleDividerColor)

    // Acciones discretas de un solo toque: Copiar diagnóstico + Enviar reporte / comentario
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val actionShape = RoundedCornerShape(12.dp)
      Row(
        modifier =
          Modifier.weight(1f)
            .clip(actionShape)
            .background(InnerTonalSurface)
            .border(0.5.dp, SubtleHairline, actionShape)
            .obsidianPress(
              targetScale = 0.97f,
              role = Role.Button,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val report =
                  EngineerHudDiagnosticsFormatter.formatDiagnosticReport(
                    audiusDiagnostics = audiusDiagnostics,
                    geminiDiagnostics = geminiDiagnostics,
                    audioOutputDevice = audioOutputDevice,
                    currentTrack = currentTrack,
                    dspSettings = dspSettings,
                    dspTelemetry = dspTelemetry,
                    geminiKeySource = geminiKeySource,
                    isPlaying = isPlaying,
                  )
                clipboardManager.setText(AnnotatedString(report))
                copiedNotice = true
              },
            )
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("diagnostics_copy_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.ContentCopy,
          contentDescription = null,
          tint = IvoryAccent,
          modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (copiedNotice) "Copiado" else "Copiar diagnóstico",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Medium,
          fontSize = 11.sp,
          color = IvoryAccent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier =
          Modifier.weight(1f)
            .clip(actionShape)
            .background(InnerTonalSurface)
            .border(0.5.dp, SubtleHairline, actionShape)
            .obsidianPress(
              targetScale = 0.97f,
              role = Role.Button,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenReportFeedback()
              },
            )
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("diagnostics_send_report_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.Send,
          contentDescription = null,
          tint = TitaniumAccent,
          modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Enviar reporte",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Medium,
          fontSize = 11.sp,
          color = InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun EngineerHudKeyValueRow(
  label: String,
  value: String,
  valueTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 10.5.sp,
      color = AuthorSubtitleInk,
      maxLines = 1,
      modifier = Modifier.padding(end = 10.dp),
    )
    Text(
      text = value,
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Medium,
      fontSize = 10.5.sp,
      color = SpecValueInk,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false).testTag(valueTag),
    )
  }
}

@Composable
private fun DiagnosticsStatusPill(
  text: String,
  isHealthy: Boolean,
  isError: Boolean,
  tag: String,
) {
  val textColor =
    when {
      isError -> MonolithError
      isHealthy -> GeminiBlueLight
      else -> InkSectionLabel
    }
  val borderColor =
    when {
      isError -> MonolithError.copy(alpha = 0.35f)
      isHealthy -> GeminiBlueLight.copy(alpha = 0.25f)
      else -> MonolithHairline
    }
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(MonolithSurface)
        .border(0.5.dp, borderColor, RoundedCornerShape(50))
        .padding(horizontal = 7.dp, vertical = 1.5.dp)
        .testTag(tag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 9.5.sp,
      color = textColor,
      maxLines = 1,
    )
  }
}

internal fun formatDiagnosticsTimestamp(timestampMs: Long): String {
  if (timestampMs <= 0L) return "Sin registro"
  return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
}


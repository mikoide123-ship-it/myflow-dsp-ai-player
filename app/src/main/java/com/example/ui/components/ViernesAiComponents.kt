package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.DspPresets
import com.example.data.ai.ViernesLocalPreset
import com.example.model.GeminiKeyStatus
import com.example.model.Track
import com.example.model.ViernesAiActionResult
import com.example.model.ViernesAiUiState
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithError
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import java.util.Locale

private val PillSurface = Color(0xFF15171D)
private val SheetBackground = Color(0xFF0D0E12)
private val CardSurface = Color(0xFF13161C)
private val InnerBadgeSurface = Color(0xFF1B1F28)
private val PillHairline = Color.White.copy(alpha = 0.12f)
private val DragHandleTint = Color.White.copy(alpha = 0.18f)

/**
 * Píldora flotante minimalista "Viernes AI" (36.dp de altura visual dentro de área táctil
 * accesible) anclada limpiamente sobre el Mini-Player en Biblioteca, Sonido y Viernes.
 */
@Composable
fun ViernesAiFloatingPill(
  isProcessing: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pillShape = RoundedCornerShape(50)
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .semantics { contentDescription = "Abrir asistente acústico Viernes AI" }
        .obsidianPress(targetScale = 0.94f, role = Role.Button, onClick = onClick)
        .testTag("viernes_ai_floating_pill"),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier =
        Modifier.height(36.dp)
          .clip(pillShape)
          .background(PillSurface)
          .border(0.75.dp, PillHairline, pillShape)
          .obsidianContourShimmer(cornerRadius = 18.dp, intensity = 0.95f)
          .padding(horizontal = 13.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      if (isProcessing) {
        CircularProgressIndicator(
          color = RoseQuartz,
          strokeWidth = 1.6.dp,
          modifier = Modifier.size(13.dp),
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = RoseQuartz,
          modifier = Modifier.size(15.dp),
        )
      }
      Text(
        text = "Viernes AI",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        letterSpacing = 0.1.sp,
        color = InkPrimary,
        maxLines = 1,
      )
    }
  }
}

/**
 * Hoja modal compacta de comando "Viernes AI" (#0D0E12) con entrada por texto, dictado por voz
 * nativo (RecognizerIntent), 3 chips de acción inmediata y tarjeta de confirmación de herramientas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViernesAiCommandSheet(
  aiState: ViernesAiUiState,
  geminiKeyStatus: GeminiKeyStatus,
  currentTrack: Track?,
  onSubmitCommand: (String) -> Unit,
  onOpenSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var promptText by remember { mutableStateOf("") }
  var voiceError by remember { mutableStateOf<String?>(null) }

  val voiceLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spoken =
          result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (spoken.isNotEmpty()) {
          voiceError = null
          promptText = spoken
          onSubmitCommand(spoken)
        }
      }
    }

  fun launchVoiceDictation() {
    voiceError = null
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla con Viernes AI")
      }
    runCatching { voiceLauncher.launch(intent) }
      .onFailure {
        voiceError = "El dictado por voz no está disponible en este dispositivo."
      }
  }

  fun sendCurrentPrompt() {
    val clean = promptText.trim()
    if (clean.isEmpty() || aiState.isProcessing) return
    voiceError = null
    onSubmitCommand(clean)
    promptText = ""
  }

  val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SheetBackground,
    contentColor = InkPrimary,
    shape = sheetShape,
    dragHandle = null,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .border(width = 0.75.dp, color = MonolithHairline, shape = sheetShape)
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(rememberScrollState()),
    ) {
      // Manija superior minimalista
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(32.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(50))
              .background(DragHandleTint)
        )
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Encabezado de Viernes AI + acceso directo a Ajustes
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f),
          ) {
            RoseQuartzLiveDot(dotSize = 6.dp, haloSize = 14.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Text(
                  text = "Viernes AI",
                  fontFamily = FontFamily.SansSerif,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 17.sp,
                  letterSpacing = (-0.25).sp,
                  color = InkPrimary,
                  maxLines = 1,
                )
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(50))
                      .background(InnerBadgeSurface)
                      .border(0.5.dp, MonolithHairline, RoundedCornerShape(50))
                      .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                  Text(
                    text = "Hydrogen · Low",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    color = TitaniumAccent,
                    maxLines = 1,
                  )
                }
              }
              Text(
                text =
                  if (currentTrack != null) {
                    "Activo: ${currentTrack.title} · ${currentTrack.genre}"
                  } else {
                    "Asistente acústico de 10 bandas y DJ híbrido"
                  },
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          IconButton(
            onClick = onOpenSettings,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("viernes_ai_open_settings_icon"),
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(PillSurface)
                  .border(0.75.dp, PillHairline, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = "Configurar Gemini API Key en Ajustes",
                tint = if (geminiKeyStatus.isConfigured) TitaniumAccent else RoseQuartz,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        // Campo de comando rápido + dictado por voz nativo + botón enviar (siempre activo para carril local 0 tokens)
        val inputShape = RoundedCornerShape(16.dp)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(inputShape)
              .background(CardSurface)
              .border(0.75.dp, MonolithHairline, inputShape)
              .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            if (promptText.isEmpty()) {
              Text(
                text =
                  if (geminiKeyStatus.isConfigured) {
                    "Pide un género al instante o ajusta las 10 bandas..."
                  } else {
                    "Pide Beliconas, Salsa, Cumbia, Sonidera, Baladas o Modo DJ..."
                  },
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.5.sp,
                color = InkSectionLabel,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = promptText,
              onValueChange = { promptText = it },
              enabled = !aiState.isProcessing,
              textStyle =
                TextStyle(
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 14.sp,
                  color = InkPrimary,
                ),
              cursorBrush = SolidColor(RoseQuartz),
              maxLines = 3,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
              keyboardActions = KeyboardActions(onSend = { sendCurrentPrompt() }),
              modifier = Modifier.fillMaxWidth().testTag("viernes_ai_input"),
            )
          }

          IconButton(
            onClick = { launchVoiceDictation() },
            enabled = !aiState.isProcessing,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("viernes_ai_voice_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Mic,
              contentDescription = "Dictar comando por voz",
              tint = TitaniumAccent,
              modifier = Modifier.size(19.dp),
            )
          }

          val canSend = promptText.isNotBlank() && !aiState.isProcessing
          IconButton(
            onClick = { sendCurrentPrompt() },
            enabled = canSend,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("viernes_ai_send_button"),
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(if (canSend) IvoryAccent else MonolithSurfaceActive),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.ArrowUpward,
                contentDescription = "Enviar comando a Viernes AI",
                tint = if (canSend) MonolithBlack else InkSectionLabel,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        if (voiceError != null) {
          Text(
            text = voiceError.orEmpty(),
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.5.sp,
            color = MonolithError,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }

        // Carril Local Instantáneo (0 tokens / 0 llamadas a Gemini / sin API key)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "CARRIL LOCAL INSTANTÁNEO · 0 TOKENS",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 1.1.sp,
            color = InkSectionLabel,
            modifier = Modifier.padding(horizontal = 2.dp),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ViernesLocalPreset.entries.forEach { preset ->
              QuickAiActionChip(
                icon = Icons.Rounded.Bolt,
                label = preset.chipLabel,
                enabled = !aiState.isProcessing,
                tag = "viernes_local_chip_${preset.id}",
                onClick = { onSubmitCommand(preset.displayName) },
              )
            }
          }
        }

        // Chips avanzados de Gemini AI (calibración acústica / sesiones híbridas)
        if (geminiKeyStatus.isConfigured) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val activeGenreHint =
              currentTrack?.let { "${it.genre} (${it.title} de ${it.artist})" } ?: "electrónica moderna"

            QuickAiActionChip(
              icon = Icons.Outlined.Tune,
              label = "Calibrar 10 bandas al género",
              enabled = !aiState.isProcessing,
              tag = "viernes_chip_calibrate_eq",
              onClick = {
                onSubmitCommand(
                  "Calibra las 10 bandas del ecualizador para optimizar el género $activeGenreHint, ajustando Sub-Bass y THX 360 según corresponda."
                )
              },
            )
            QuickAiActionChip(
              icon = Icons.Rounded.Waves,
              label = "Buscar en Audius por ambiente",
              enabled = !aiState.isProcessing,
              tag = "viernes_chip_audius_mood",
              onClick = {
                onSubmitCommand(
                  "Busca en Audius música envolvente de ambiente nocturno moderno con excelente producción y reproduce la primera pista."
                )
              },
            )
            QuickAiActionChip(
              icon = Icons.Outlined.LibraryMusic,
              label = "Mezcla Local + Stream",
              enabled = !aiState.isProcessing,
              tag = "viernes_chip_hybrid_mix",
              onClick = {
                onSubmitCommand(
                  "Crea una sesión híbrida fluida combinando pistas de mi biblioteca local con resultados frescos de Audius que mantengan un mismo ambiente."
                )
              },
            )
          }
        }

        // Estado de procesamiento en curso
        AnimatedVisibility(
          visible = aiState.isProcessing,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          val loadingShape = RoundedCornerShape(16.dp)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(loadingShape)
                .background(CardSurface)
                .border(0.75.dp, MonolithHairline, loadingShape)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(
              color = RoseQuartz,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Viernes AI está procesando...",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = InkPrimary,
              )
              if (aiState.lastPrompt.isNotBlank()) {
                Text(
                  text = aiState.lastPrompt,
                  fontFamily = FontFamily.SansSerif,
                  fontSize = 11.5.sp,
                  color = InkMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Tarjeta de error limpio con acceso a Ajustes cuando aplique (401/403/clave)
        if (!aiState.isProcessing && aiState.errorMessage != null) {
          val errorShape = RoundedCornerShape(16.dp)
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(errorShape)
                .background(CardSurface)
                .border(0.75.dp, MonolithError.copy(alpha = 0.45f), errorShape)
                .padding(14.dp)
                .testTag("viernes_ai_error_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = aiState.errorMessage,
              fontFamily = FontFamily.SansSerif,
              fontSize = 12.5.sp,
              lineHeight = 17.sp,
              color = InkPrimary,
            )
            if (aiState.errorSuggestsSettings) {
              Box(
                modifier =
                  Modifier.height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(IvoryAccent)
                    .obsidianPress(targetScale = 0.96f, role = Role.Button, onClick = onOpenSettings)
                    .padding(horizontal = 14.dp)
                    .testTag("viernes_ai_error_settings_button"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Revisar clave en Ajustes",
                  fontFamily = FontFamily.SansSerif,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.sp,
                  color = MonolithBlack,
                )
              }
            }
          }
        }

        // Tarjeta de confirmación breve mostrando herramientas ejecutadas y curva EQ / pistas
        if (!aiState.isProcessing &&
          (aiState.assistantMessage != null || aiState.actions.isNotEmpty())
        ) {
          ViernesConfirmationCard(
            message = aiState.assistantMessage,
            actions = aiState.actions,
          )
        }

        // Aviso opcional si aún no hay clave de Gemini (para calibración EQ y lenguaje natural)
        if (!geminiKeyStatus.isConfigured) {
          MissingGeminiKeyCard(onOpenSettings = onOpenSettings)
        }
      }
    }
  }
}

@Composable
private fun MissingGeminiKeyCard(onOpenSettings: () -> Unit) {
  val cardShape = RoundedCornerShape(18.dp)
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(cardShape)
        .background(CardSurface)
        .border(0.75.dp, MonolithHairline, cardShape)
        .obsidianContourShimmer(cornerRadius = 18.dp, intensity = 0.75f)
        .padding(18.dp)
        .testTag("viernes_ai_missing_key_card"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.size(36.dp)
            .clip(CircleShape)
            .background(InnerBadgeSurface)
            .border(0.75.dp, RoseQuartz.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Key,
          contentDescription = null,
          tint = RoseQuartz,
          modifier = Modifier.size(18.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Configura tu Gemini API Key",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.5.sp,
          color = InkPrimary,
        )
        Text(
          text = "Necesaria para activar Viernes AI",
          fontFamily = FontFamily.SansSerif,
          fontSize = 11.5.sp,
          color = InkMuted,
        )
      }
    }

    Text(
      text =
        "Ingresa tu propia clave desde Ajustes para calibrar las 10 bandas del ecualizador, buscar en Audius o armar mezclas híbridas por voz y texto.",
      fontFamily = FontFamily.SansSerif,
      fontSize = 12.5.sp,
      lineHeight = 18.sp,
      color = InkSecondary,
    )

    Spacer(modifier = Modifier.height(2.dp))

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(42.dp)
          .clip(RoundedCornerShape(50))
          .background(IvoryAccent)
          .obsidianPress(targetScale = 0.97f, role = Role.Button, onClick = onOpenSettings)
          .testTag("viernes_ai_setup_key_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Configurar clave en Ajustes",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = MonolithBlack,
      )
    }
  }
}

@Composable
private fun QuickAiActionChip(
  icon: ImageVector,
  label: String,
  enabled: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  val chipShape = RoundedCornerShape(50)
  Row(
    modifier =
      Modifier.height(34.dp)
        .clip(chipShape)
        .background(CardSurface)
        .border(0.75.dp, MonolithHairline, chipShape)
        .obsidianPress(
          targetScale = 0.96f,
          enabled = enabled,
          role = Role.Button,
          onClick = onClick,
        )
        .padding(horizontal = 12.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = RoseQuartz,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 12.sp,
      color = if (enabled) InkPrimary else InkSectionLabel,
      maxLines = 1,
    )
  }
}

@Composable
private fun ViernesConfirmationCard(
  message: String?,
  actions: List<ViernesAiActionResult>,
) {
  val cardShape = RoundedCornerShape(18.dp)
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(cardShape)
        .background(CardSurface)
        .border(0.75.dp, MonolithHairline, cardShape)
        .obsidianContourShimmer(cornerRadius = 18.dp, intensity = 0.65f)
        .padding(14.dp)
        .testTag("viernes_ai_confirmation_card"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!message.isNullOrBlank()) {
      Text(
        text = message,
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 18.5.sp,
        color = InkPrimary,
      )
    }

    actions.forEachIndexed { idx, action ->
      if (idx > 0 || !message.isNullOrBlank()) {
        HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)
      }
      when (action) {
        is ViernesAiActionResult.EqualizerApplied -> {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Outlined.GraphicEq,
                  contentDescription = null,
                  tint = RoseQuartz,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "EQ 10 bandas · ${action.presetName}",
                  fontFamily = FontFamily.SansSerif,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.5.sp,
                  color = InkPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (action.bassBoostEnabled) {
                  MiniTechPill("Epicenter")
                }
                if (action.thx360Enabled) {
                  MiniTechPill("THX 360°")
                }
              }
            }

            MiniTenBandCurvePreview(gainsDb = action.bandGainsDb)
          }
        }

        is ViernesAiActionResult.AudiusLoaded -> {
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Audius · \"${action.query}\"",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              MiniTechPill(
                if (action.autoPlayed) "${action.trackCount} pistas · En vivo"
                else "${action.trackCount} pistas"
              )
            }
            action.topTitles.forEach { titleLine ->
              Text(
                text = "• $titleLine",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        is ViernesAiActionResult.HybridSessionBuilt -> {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "Sesión Híbrida · ${action.moodDescription}",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  "${action.localCount} locales + ${action.audiusCount} Audius · ${action.totalCount} en cola",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = InkSecondary,
                maxLines = 1,
              )
            }
            MiniTechPill("Activa")
          }
        }

        is ViernesAiActionResult.LocalLaneExecuted -> {
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${action.presetName} · ${action.sourceLabel}",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              MiniTechPill("Local · 0 tokens")
            }
            action.topTitles.forEach { titleLine ->
              Text(
                text = "• $titleLine",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = InkSecondary,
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

@Composable
private fun MiniTechPill(label: String) {
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(InnerBadgeSurface)
        .border(0.5.dp, RoseQuartz.copy(alpha = 0.28f), RoundedCornerShape(50))
        .padding(horizontal = 7.dp, vertical = 2.dp),
  ) {
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 10.sp,
      color = RoseQuartz,
      maxLines = 1,
    )
  }
}

@Composable
private fun MiniTenBandCurvePreview(gainsDb: List<Float>) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
      val centerY = size.height / 2f
      drawLine(
        color = Color.White.copy(alpha = 0.12f),
        start = Offset(0f, centerY),
        end = Offset(size.width, centerY),
        strokeWidth = 1f,
      )
      val count = 10
      val slotW = size.width / count
      val barW = (slotW * 0.42f).coerceAtLeast(4f)
      val maxHalfH = (size.height / 2f) - 3f

      for (i in 0 until count) {
        val db = gainsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
        val norm = db / 12f
        val barH = (kotlin.math.abs(norm) * maxHalfH).coerceAtLeast(2f)
        val x = i * slotW + (slotW - barW) / 2f
        val topY = if (norm >= 0f) centerY - barH else centerY
        val barColor = if (norm >= 0f) IvoryAccent else TitaniumAccent.copy(alpha = 0.65f)
        drawRoundRect(
          color = barColor,
          topLeft = Offset(x, topY),
          size = Size(barW, barH),
          cornerRadius = CornerRadius(barW / 2f, barW / 2f),
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      DspPresets.bandLabels.forEach { freq ->
        Text(
          text = freq,
          fontFamily = FontFamily.SansSerif,
          fontSize = 8.5.sp,
          color = InkSectionLabel,
          maxLines = 1,
        )
      }
    }
    val summary =
      gainsDb.take(10).joinToString(" · ") { v -> String.format(Locale.US, "%+.0f", v) }
    Text(
      text = "Curva dB: $summary",
      fontFamily = FontFamily.SansSerif,
      fontSize = 10.sp,
      color = InkMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

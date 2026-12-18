package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.ai.GeminiDiagnostics
import com.example.data.feedback.DeviceFeedbackMetadata
import com.example.data.feedback.FeedbackCategory
import com.example.data.feedback.FeedbackDiagnosticsSnapshot
import com.example.data.feedback.FeedbackReportFormatter
import com.example.data.streaming.AudiusDiagnostics
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithCanvas
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithError
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent

/**
 * Tarjeta de acceso al "Buzón de Feedback por Voz" integrada en AjustesYAcercaSheet
 * bajo paleta Obsidian Monolith.
 */
@Composable
fun VoiceFeedbackEntryCard(
  onOpenFeedbackBox: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardShape = RoundedCornerShape(18.dp)
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(cardShape)
        .background(MonolithSurface)
        .border(0.75.dp, MonolithHairline, cardShape)
        .obsidianPress(targetScale = 0.98f, role = Role.Button, onClick = onOpenFeedbackBox)
        .padding(horizontal = 14.dp, vertical = 13.dp)
        .testTag("settings_voice_feedback_row"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.size(36.dp)
          .clip(CircleShape)
          .background(MonolithSurfaceActive)
          .border(0.75.dp, MonolithHairline, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.Feedback,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(18.dp),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = "Buzón de Feedback por Voz",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "Dicta o escribe comentarios, sugerencias o bugs al desarrollador",
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.5.sp,
        color = InkMuted,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Icon(
      imageVector = Icons.Rounded.ChevronRight,
      contentDescription = null,
      tint = InkSectionLabel,
      modifier = Modifier.size(18.dp),
    )
  }
}

/**
 * Hoja modal "Buzón de Feedback por Voz" (EXCLUSIVO para comentarios, sugerencias y reporte
 * de fallos al desarrollador — NO ejecuta comandos de reproducción).
 *
 * - Solicita `RECORD_AUDIO` en runtime al dictar con [SpeechRecognizer].
 * - Libera recursos nativos del reconocedor en `onDispose` y `ON_STOP`.
 * - Adjunta automáticamente modelo, versión de Android y versión de MyFlow (sin secretos).
 * - Permite copiar al portapapeles o abrir `ACTION_SEND` / `ACTION_SENDTO` bajo demanda del usuario.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceFeedbackModalSheet(
  audiusDiagnostics: AudiusDiagnostics = AudiusDiagnostics(),
  geminiDiagnostics: GeminiDiagnostics = GeminiDiagnostics(),
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val recognizerController = rememberVoiceFeedbackController()

  val dictationState by recognizerController.state.collectAsState()
  val partialTranscript by recognizerController.partialTranscript.collectAsState()

  var selectedCategory by remember { mutableStateOf(FeedbackCategory.COMMENT) }
  var messageText by remember { mutableStateOf("") }
  var includeDiagnostics by remember { mutableStateOf(true) }
  var actionNotice by remember { mutableStateOf<String?>(null) }
  var actionError by remember { mutableStateOf<String?>(null) }

  val deviceMetadata = remember { DeviceFeedbackMetadata.fromSystem() }
  val diagnosticsSnapshot =
    remember(audiusDiagnostics, geminiDiagnostics) {
      FeedbackDiagnosticsSnapshot.fromDiagnostics(
        audiusDiagnostics = audiusDiagnostics,
        geminiDiagnostics = geminiDiagnostics,
      )
    }

  fun appendTranscribedText(spoken: String) {
    val cleanSpoken = spoken.trim()
    if (cleanSpoken.isEmpty()) return
    messageText =
      if (messageText.isBlank()) cleanSpoken
      else "${messageText.trimEnd()} $cleanSpoken"
  }

  fun beginDictation() {
    actionNotice = null
    actionError = null
    recognizerController.startListening { finalText ->
      appendTranscribedText(finalText)
    }
  }

  val recordAudioLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
      if (granted) {
        beginDictation()
      } else {
        recognizerController.onPermissionDenied()
      }
    }

  fun onMicButtonClick() {
    if (dictationState is VoiceDictationState.Listening) {
      recognizerController.stopListening()
      return
    }
    val hasRecordPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (hasRecordPermission) {
      beginDictation()
    } else {
      recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  fun buildCurrentReport(): String =
    FeedbackReportFormatter.formatReport(
      category = selectedCategory,
      message = messageText,
      metadata = deviceMetadata,
      diagnostics = if (includeDiagnostics) diagnosticsSnapshot else null,
    )

  val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

  ModalBottomSheet(
    onDismissRequest = {
      recognizerController.stopListening()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MonolithCanvas,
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
              .background(Color.White.copy(alpha = 0.18f))
        )
      }

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 22.dp)
            .testTag("voice_feedback_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Encabezado + aclaración explícita de alcance
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Buzón de Feedback por Voz",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            letterSpacing = (-0.25).sp,
            color = InkPrimary,
          )
          val noticeShape = RoundedCornerShape(12.dp)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(noticeShape)
                .background(MonolithSurface)
                .border(0.75.dp, MonolithHairline, noticeShape)
                .padding(horizontal = 11.dp, vertical = 9.dp)
                .testTag("feedback_scope_notice"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = TitaniumAccent,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text =
                "Exclusivo para feedback al desarrollador (no son comandos de reproducción). Nada se envía en segundo plano.",
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.5.sp,
              lineHeight = 15.5.sp,
              color = InkSecondary,
            )
          }
        }

        // a) Selector de tipo: Comentario | Sugerencia | Problema/Bug
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "TIPO DE REPORTE",
            style = SectionOverlineStyle,
            modifier = Modifier.padding(horizontal = 2.dp),
          )
          FeedbackCategoryRail(
            selected = selectedCategory,
            onSelect = { selectedCategory = it },
          )
        }

        // b) Dictado por voz (SpeechRecognizer) con estados claros + campo de texto editable
        val dictationCardShape = RoundedCornerShape(16.dp)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(dictationCardShape)
              .background(MonolithSurface)
              .border(0.75.dp, MonolithHairline, dictationCardShape)
              .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f).padding(end = 10.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = "Dictado por voz",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                color = InkPrimary,
              )
              DictationStatusBadge(state = dictationState)
            }

            val isListening = dictationState is VoiceDictationState.Listening
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(if (isListening) IvoryAccent else MonolithSurfaceActive)
                  .border(
                    width = 0.75.dp,
                    color = if (isListening) RoseQuartz.copy(alpha = 0.65f) else MonolithHairline,
                    shape = CircleShape,
                  )
                  .obsidianPress(targetScale = 0.94f, role = Role.Button, onClick = ::onMicButtonClick)
                  .testTag("feedback_voice_mic_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription =
                  if (isListening) "Detener dictado de feedback" else "Dictar feedback por voz",
                tint = if (isListening) MonolithBlack else IvoryAccent,
                modifier = Modifier.size(20.dp),
              )
            }
          }

          if (partialTranscript.isNotBlank() && dictationState is VoiceDictationState.Listening) {
            Text(
              text = "Transcribiendo: \"$partialTranscript\"",
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.5.sp,
              color = TitaniumAccent,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val errorState = dictationState as? VoiceDictationState.Error
          if (errorState != null) {
            Text(
              text = errorState.message,
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.5.sp,
              lineHeight = 15.5.sp,
              color = MonolithError,
              modifier = Modifier.testTag("feedback_voice_error_text"),
            )
          }

          OutlinedTextField(
            value = messageText,
            onValueChange = { updated ->
              messageText = updated
              actionNotice = null
              actionError = null
              if (dictationState is VoiceDictationState.Error && updated.isNotBlank()) {
                recognizerController.resetToIdle()
              }
            },
            minLines = 3,
            maxLines = 6,
            label = { Text("Tu mensaje (editable)", fontSize = 12.sp) },
            placeholder = {
              Text(
                text = "Dicta con el micrófono o escribe aquí tu comentario, sugerencia o error...",
                fontSize = 12.5.sp,
                color = InkSectionLabel,
              )
            },
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = InkPrimary,
                unfocusedTextColor = InkPrimary,
                focusedBorderColor = IvoryAccent,
                unfocusedBorderColor = MonolithHairline,
                focusedLabelColor = IvoryAccent,
                unfocusedLabelColor = InkMuted,
                cursorColor = RoseQuartz,
                focusedContainerColor = MonolithBlack,
                unfocusedContainerColor = MonolithBlack,
              ),
            modifier = Modifier.fillMaxWidth().testTag("feedback_message_input"),
          )
        }

        // c) Metadatos automáticos del equipo + resumen opcional de diagnóstico (sin claves)
        val metaShape = RoundedCornerShape(16.dp)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(metaShape)
              .background(MonolithBlack)
              .border(0.75.dp, MonolithHairline, metaShape)
              .padding(14.dp)
              .testTag("feedback_metadata_preview"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Smartphone,
              contentDescription = null,
              tint = TitaniumAccent,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "DATOS ADJUNTOS AUTOMÁTICAMENTE (SIN SECRETOS)",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 10.sp,
              letterSpacing = 1.0.sp,
              color = InkSectionLabel,
            )
          }

          Text(
            text =
              "Equipo: ${deviceMetadata.formattedDeviceName}\n" +
                "Android: ${deviceMetadata.androidRelease} (SDK ${deviceMetadata.sdkInt})\n" +
                "MyFlow: v${deviceMetadata.appVersionName} (build ${deviceMetadata.appVersionCode})",
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.5.sp,
            lineHeight = 16.5.sp,
            color = InkSecondary,
          )

          HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .toggleable(
                  value = includeDiagnostics,
                  role = Role.Switch,
                  onValueChange = { includeDiagnostics = it },
                )
                .testTag("feedback_include_diagnostics_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f).padding(end = 10.dp),
              verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
              Text(
                text = "Adjuntar diagnóstico de red e IA",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = InkPrimary,
              )
              Text(
                text = "Solo lectura · Nunca incluye API keys ni tokens",
                fontFamily = FontFamily.SansSerif,
                fontSize = 10.5.sp,
                color = InkMuted,
              )
            }
            Switch(
              checked = includeDiagnostics,
              onCheckedChange = null,
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = MonolithBlack,
                  checkedTrackColor = IvoryAccent,
                  checkedBorderColor = IvoryAccent,
                  uncheckedThumbColor = TitaniumAccent,
                  uncheckedTrackColor = MonolithSurfaceActive,
                  uncheckedBorderColor = MonolithHairline,
                ),
            )
          }
        }

        if (actionNotice != null) {
          Text(
            text = actionNotice.orEmpty(),
            fontFamily = FontFamily.SansSerif,
            fontSize = 12.sp,
            color = TitaniumAccent,
            modifier = Modifier.padding(horizontal = 4.dp).testTag("feedback_action_notice"),
          )
        }
        if (actionError != null) {
          Text(
            text = actionError.orEmpty(),
            fontFamily = FontFamily.SansSerif,
            fontSize = 12.sp,
            color = MonolithError,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }

        // d) Botones de acción: Copiar reporte + Enviar feedback
        val hasMessage = messageText.trim().isNotEmpty()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val copyShape = RoundedCornerShape(14.dp)
          Row(
            modifier =
              Modifier.weight(1f)
                .height(44.dp)
                .clip(copyShape)
                .background(MonolithSurfaceActive)
                .border(0.75.dp, MonolithHairline, copyShape)
                .obsidianPress(
                  targetScale = 0.97f,
                  enabled = hasMessage,
                  role = Role.Button,
                  onClick = {
                    val formatted = buildCurrentReport()
                    clipboardManager.setText(AnnotatedString(formatted))
                    actionError = null
                    actionNotice = "Reporte copiado al portapapeles (sin claves)."
                  },
                )
                .padding(horizontal = 12.dp)
                .testTag("feedback_copy_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.ContentCopy,
              contentDescription = null,
              tint = if (hasMessage) IvoryAccent else InkSectionLabel,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Copiar reporte",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 12.5.sp,
              color = if (hasMessage) InkPrimary else InkSectionLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val sendShape = RoundedCornerShape(14.dp)
          Row(
            modifier =
              Modifier.weight(1f)
                .height(44.dp)
                .clip(sendShape)
                .background(if (hasMessage) IvoryAccent else MonolithSurface)
                .border(
                  width = 0.75.dp,
                  color = if (hasMessage) IvoryAccent else MonolithHairline,
                  shape = sendShape,
                )
                .obsidianPress(
                  targetScale = 0.97f,
                  enabled = hasMessage,
                  role = Role.Button,
                  onClick = {
                    actionNotice = null
                    actionError = null
                    val report = buildCurrentReport()
                    val shareIntent =
                      FeedbackReportFormatter.buildShareIntent(
                        category = selectedCategory,
                        reportBody = report,
                        appVersionName = deviceMetadata.appVersionName,
                      )
                    runCatching { context.startActivity(shareIntent) }
                      .onFailure {
                        val mailIntent =
                          FeedbackReportFormatter.buildEmailIntent(
                            category = selectedCategory,
                            reportBody = report,
                            appVersionName = deviceMetadata.appVersionName,
                          )
                        runCatching { context.startActivity(mailIntent) }
                          .onFailure {
                            actionError =
                              "No se encontró una app para compartir. Usa \"Copiar reporte\"."
                          }
                      }
                  },
                )
                .padding(horizontal = 12.dp)
                .testTag("feedback_send_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = null,
              tint = if (hasMessage) MonolithBlack else InkSectionLabel,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Enviar feedback",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.5.sp,
              color = if (hasMessage) MonolithBlack else InkSectionLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FeedbackCategoryRail(
  selected: FeedbackCategory,
  onSelect: (FeedbackCategory) -> Unit,
) {
  val railShape = RoundedCornerShape(14.dp)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(railShape)
        .background(MonolithBlack)
        .border(0.75.dp, MonolithHairline, railShape)
        .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    FeedbackCategory.entries.forEach { category ->
      val isSelected = category == selected
      val bgColor by
        animateColorAsState(
          targetValue = if (isSelected) IvoryAccent else Color.Transparent,
          animationSpec = tween(160),
          label = "feedback_cat_bg_${category.name}",
        )
      val fgColor by
        animateColorAsState(
          targetValue = if (isSelected) MonolithBlack else InkSecondary,
          animationSpec = tween(160),
          label = "feedback_cat_fg_${category.name}",
        )
      val itemShape = RoundedCornerShape(11.dp)
      Box(
        modifier =
          Modifier.weight(1f)
            .height(34.dp)
            .clip(itemShape)
            .background(bgColor)
            .obsidianPress(targetScale = 0.96f, role = Role.Button, onClick = { onSelect(category) })
            .padding(horizontal = 4.dp)
            .testTag("feedback_category_${category.name.lowercase()}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = category.label,
          fontFamily = FontFamily.SansSerif,
          fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
          fontSize = 11.5.sp,
          color = fgColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun DictationStatusBadge(state: VoiceDictationState) {
  val (label, dotColor, textColor) =
    when (state) {
      VoiceDictationState.Idle -> Triple("Inactivo · Toca el micrófono para dictar", TitaniumAccent, InkMuted)
      VoiceDictationState.Listening -> Triple("Escuchando... habla ahora", RoseQuartz, IvoryAccent)
      is VoiceDictationState.Transcribed -> Triple("Transcrito · Puedes editar el texto", IvoryAccent, TitaniumAccent)
      is VoiceDictationState.Error ->
        when (state.kind) {
          VoiceErrorKind.PERMISSION_DENIED -> Triple("Error de permiso", MonolithError, MonolithError)
          VoiceErrorKind.NETWORK -> Triple("Error de red", MonolithError, MonolithError)
          VoiceErrorKind.NO_SPEECH -> Triple("Sin voz detectada", TitaniumAccent, InkMuted)
          VoiceErrorKind.UNAVAILABLE,
          VoiceErrorKind.UNKNOWN -> Triple("Dictado no disponible", MonolithError, MonolithError)
        }
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier.testTag("feedback_dictation_status"),
  ) {
    Box(
      modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor)
    )
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontSize = 11.5.sp,
      color = textColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

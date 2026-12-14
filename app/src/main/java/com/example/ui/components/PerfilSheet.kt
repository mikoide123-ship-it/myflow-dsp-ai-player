package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.model.ViernesMood
import com.example.ui.screens.moodDisplayTitle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkSectionLabel
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithDockSurface
import com.example.ui.theme.MonolithError
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSelectedSurface
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent

private val ProfileFieldSurface = Color(0xFF14161C)
private val ProfileAvatarBorder = Color.White.copy(alpha = 0.14f)

private enum class ProfileSheetStep {
  GUEST,
  SIGN_IN_FORM,
  SIGNED_IN,
}

/**
 * Avatar minimalista de 34.dp para la Top Bar de Biblioteca (área táctil accesible de 48.dp).
 * Muestra ícono en modo invitado o inicial + micro-punto activo cuando hay sesión iniciada.
 */
@Composable
fun ProfileAvatarButton(
  userProfile: UserProfile,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accessibilityLabel =
    if (userProfile.isSignedIn) "Perfil de ${userProfile.userName.ifBlank { "usuario" }}"
    else "Abrir perfil e inicio de sesión"

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .semantics { contentDescription = accessibilityLabel }
        .obsidianPress(targetScale = 0.92f, role = Role.Button, onClick = onClick)
        .testTag("library_profile_avatar_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
      Box(
        modifier =
          Modifier.size(34.dp)
            .clip(CircleShape)
            .background(MonolithSurfaceActive)
            .border(0.75.dp, ProfileAvatarBorder, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        if (userProfile.isSignedIn) {
          Text(
            text = userProfile.initial,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = InkPrimary,
            maxLines = 1,
          )
        } else {
          Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = TitaniumAccent,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (userProfile.isSignedIn) {
        Box(
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .offset(x = 1.dp, y = 1.dp)
              .size(9.dp)
              .clip(CircleShape)
              .background(MonolithBlack)
              .padding(1.5.dp)
              .clip(CircleShape)
              .background(IvoryAccent)
              .testTag("profile_active_dot")
        )
      }
    }
  }
}

/**
 * Hoja modal de Perfil e Inicio de Sesión opcional ("PerfilSheet") en Obsidian Monolith.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilSheet(
  userProfile: UserProfile,
  localTrackCount: Int,
  playlistCount: Int,
  activeSoundProfileName: String,
  selectedViernesMood: ViernesMood,
  onSignIn: (name: String, email: String, provider: String) -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var currentStep by remember {
    mutableStateOf(
      if (userProfile.isSignedIn) ProfileSheetStep.SIGNED_IN else ProfileSheetStep.GUEST
    )
  }

  LaunchedEffect(userProfile.isSignedIn) {
    currentStep =
      if (userProfile.isSignedIn) ProfileSheetStep.SIGNED_IN
      else if (currentStep == ProfileSheetStep.SIGNED_IN) ProfileSheetStep.GUEST
      else currentStep
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MonolithSurface,
    contentColor = InkPrimary,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    dragHandle = null,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .border(
            width = 0.75.dp,
            color = MonolithHairline,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
          )
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(rememberScrollState()),
    ) {
      // Indicador de arrastre discreto
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(34.dp)
              .height(3.5.dp)
              .clip(RoundedCornerShape(50))
              .background(Color.White.copy(alpha = 0.16f))
        )
      }

      AnimatedContent(
        targetState = currentStep,
        transitionSpec = {
          val forward = targetState.ordinal >= initialState.ordinal
          val offsetDir = if (forward) 1 else -1
          (fadeIn(tween(220)) +
            slideInHorizontally(tween(220)) { width -> offsetDir * (width / 10) }) togetherWith
            (fadeOut(tween(160)) +
              slideOutHorizontally(tween(160)) { width -> -offsetDir * (width / 12) })
        },
        label = "perfil_sheet_step",
      ) { step ->
        when (step) {
          ProfileSheetStep.GUEST -> {
            GuestProfileContent(
              localTrackCount = localTrackCount,
              activeSoundProfileName = activeSoundProfileName,
              viernesMoodLabel = moodDisplayTitle(selectedViernesMood),
              onOpenSignIn = { currentStep = ProfileSheetStep.SIGN_IN_FORM },
            )
          }

          ProfileSheetStep.SIGN_IN_FORM -> {
            SignInFormContent(
              onBack = { currentStep = ProfileSheetStep.GUEST },
              onSubmit = { name, email, provider ->
                onSignIn(name, email, provider)
                currentStep = ProfileSheetStep.SIGNED_IN
              },
            )
          }

          ProfileSheetStep.SIGNED_IN -> {
            SignedInProfileContent(
              userProfile = userProfile,
              localTrackCount = localTrackCount,
              playlistCount = playlistCount,
              activeSoundProfileName = activeSoundProfileName,
              viernesMoodLabel = moodDisplayTitle(selectedViernesMood),
              onSignOut = {
                onSignOut()
                currentStep = ProfileSheetStep.GUEST
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun GuestProfileContent(
  localTrackCount: Int,
  activeSoundProfileName: String,
  viernesMoodLabel: String,
  onOpenSignIn: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.size(56.dp)
          .clip(CircleShape)
          .background(MonolithSurfaceActive)
          .border(0.75.dp, ProfileAvatarBorder, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.Person,
        contentDescription = null,
        tint = TitaniumAccent,
        modifier = Modifier.size(26.dp),
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Text(
      text = "Tu espacio en ProMusic",
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.SemiBold,
      fontSize = 18.sp,
      letterSpacing = (-0.3).sp,
      color = InkPrimary,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = "Guarda tus preferencias de sonido y listas personales.",
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Normal,
      fontSize = 13.sp,
      lineHeight = 19.sp,
      color = InkMuted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 12.dp),
    )

    Spacer(modifier = Modifier.height(20.dp))

    // CTA principal tipo píldora en blanco puro #FFFFFF con texto negro #000000
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(50))
          .background(Color.White)
          .obsidianPress(targetScale = 0.97f, role = Role.Button, onClick = onOpenSignIn)
          .testTag("profile_guest_sign_in_cta"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Iniciar sesión",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = MonolithBlack,
      )
    }

    Spacer(modifier = Modifier.height(22.dp))

    // Tarjeta de resumen local (3 métricas limpias sin bordes entre filas)
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "RESUMEN LOCAL",
        style = SectionOverlineStyle,
        modifier = Modifier.padding(horizontal = 4.dp),
      )

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MonolithDockSurface)
            .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        ProfileMetricRow(
          label = "Pistas locales",
          value = localTrackCount.toString(),
          showDivider = true,
        )
        ProfileMetricRow(
          label = "Perfil de sonido activo",
          value = activeSoundProfileName,
          showDivider = true,
        )
        ProfileMetricRow(
          label = "Modo favorito en Viernes",
          value = viernesMoodLabel,
          showDivider = false,
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
  }
}

@Composable
private fun SignInFormContent(
  onBack: () -> Unit,
  onSubmit: (name: String, email: String, provider: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var selectedProvider by remember { mutableStateOf("local") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var googleHintMessage by remember { mutableStateOf<String?>(null) }

  val nameFocusRequester = remember { FocusRequester() }
  val emailFocusRequester = remember { FocusRequester() }

  fun validateAndSubmit(provider: String) {
    val cleanName = name.trim()
    val cleanEmail = email.trim()
    val isEmailValid =
      cleanEmail.isNotEmpty() &&
        cleanEmail.contains("@") &&
        cleanEmail.substringAfter("@").contains(".") &&
        !cleanEmail.contains(" ")

    when {
      cleanName.isEmpty() -> {
        errorMessage = "Ingresa tu nombre para personalizar tu perfil."
        googleHintMessage = null
        nameFocusRequester.requestFocus()
      }
      !isEmailValid -> {
        errorMessage = "Ingresa un correo electrónico válido."
        googleHintMessage = null
        emailFocusRequester.requestFocus()
      }
      else -> {
        errorMessage = null
        googleHintMessage = null
        onSubmit(cleanName, cleanEmail, provider)
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth().padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Encabezado con botón regresar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_signin_back"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Volver",
          tint = InkPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
      Text(
        text = "Inicio de sesión",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        letterSpacing = (-0.3).sp,
        color = InkPrimary,
      )
    }

    // Botón "Continuar con Google" (#171A21, hairline 0.75.dp, ícono limpio y texto blanco)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(MonolithSelectedSurface)
          .border(0.75.dp, MonolithHairline, RoundedCornerShape(14.dp))
          .obsidianPress(
            targetScale = 0.97f,
            role = Role.Button,
            onClick = {
              selectedProvider = "google"
              if (name.isNotBlank() && email.contains("@") && email.substringAfter("@").contains(".")) {
                validateAndSubmit("google")
              } else {
                errorMessage = null
                googleHintMessage =
                  "Ingresa tu nombre y correo de Google para activar tu perfil local."
                if (name.isBlank()) nameFocusRequester.requestFocus()
                else emailFocusRequester.requestFocus()
              }
            },
          )
          .testTag("profile_continue_google_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      MonochromeGoogleGlyph(modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Continuar con Google",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        color = InkPrimary,
      )
    }

    if (googleHintMessage != null) {
      Text(
        text = googleHintMessage.orEmpty(),
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = TitaniumAccent,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    // Separador sutil "o con tu correo"
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.75.dp, color = MonolithDivider)
      Text(
        text = "o con tu correo",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        color = InkMuted,
      )
      HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.75.dp, color = MonolithDivider)
    }

    // Campos estilizados en #14161C (RoundedCornerShape(14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      MonolithInputField(
        label = "Nombre",
        value = name,
        onValueChange = {
          name = it
          if (errorMessage != null) errorMessage = null
        },
        placeholder = "Tu nombre",
        keyboardOptions =
          KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
          ),
        keyboardActions = KeyboardActions(onNext = { emailFocusRequester.requestFocus() }),
        modifier = Modifier.focusRequester(nameFocusRequester).testTag("profile_name_input"),
      )

      MonolithInputField(
        label = "Correo electrónico",
        value = email,
        onValueChange = {
          email = it
          if (errorMessage != null) errorMessage = null
        },
        placeholder = "nombre@correo.com",
        keyboardOptions =
          KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Done,
          ),
        keyboardActions = KeyboardActions(onDone = { validateAndSubmit(selectedProvider) }),
        modifier = Modifier.focusRequester(emailFocusRequester).testTag("profile_email_input"),
      )
    }

    if (errorMessage != null) {
      Text(
        text = errorMessage.orEmpty(),
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        color = MonolithError,
        modifier = Modifier.padding(horizontal = 4.dp).testTag("profile_form_error"),
      )
    }

    // Botón principal "Entrar" en blanco sólido #FFFFFF
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(50))
          .background(Color.White)
          .obsidianPress(
            targetScale = 0.97f,
            role = Role.Button,
            onClick = { validateAndSubmit(selectedProvider) },
          )
          .testTag("profile_submit_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Entrar",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = MonolithBlack,
      )
    }

    Text(
      text = "Modo local listo para sincronización en la nube",
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Normal,
      fontSize = 11.sp,
      color = InkSectionLabel,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    )
  }
}

@Composable
private fun SignedInProfileContent(
  userProfile: UserProfile,
  localTrackCount: Int,
  playlistCount: Int,
  activeSoundProfileName: String,
  viernesMoodLabel: String,
  onSignOut: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Avatar grande con inicial y micro-punto activo
    Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(CircleShape)
            .background(MonolithSurfaceActive)
            .border(0.75.dp, ProfileAvatarBorder, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = userProfile.initial,
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.SemiBold,
          fontSize = 20.sp,
          color = InkPrimary,
        )
      }
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(x = (-1).dp, y = (-1).dp)
            .size(12.dp)
            .clip(CircleShape)
            .background(MonolithSurface)
            .padding(2.dp)
            .clip(CircleShape)
            .background(IvoryAccent)
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Text(
      text = userProfile.userName.ifBlank { "Usuario de ProMusic" },
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.SemiBold,
      fontSize = 18.sp,
      letterSpacing = (-0.3).sp,
      color = InkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    if (userProfile.userEmail.isNotBlank()) {
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = userProfile.userEmail,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        color = InkMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Insignia discreta "Sincronización activa"
    Row(
      modifier =
        Modifier.clip(RoundedCornerShape(50))
          .background(MonolithSurfaceActive)
          .border(0.75.dp, MonolithHairline, RoundedCornerShape(50))
          .padding(horizontal = 12.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier.size(5.dp).clip(CircleShape).background(IvoryAccent)
      )
      Text(
        text = "Sincronización activa",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        color = TitaniumAccent,
      )
    }

    Spacer(modifier = Modifier.height(22.dp))

    // Preferencias guardadas
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "PREFERENCIAS GUARDADAS",
        style = SectionOverlineStyle,
        modifier = Modifier.padding(horizontal = 4.dp),
      )

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MonolithDockSurface)
            .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        ProfileMetricRow(
          label = "Perfil de sonido",
          value = activeSoundProfileName,
          showDivider = true,
        )
        ProfileMetricRow(
          label = "Modo de Viernes",
          value = viernesMoodLabel,
          showDivider = true,
        )
        ProfileMetricRow(
          label = "Pistas locales",
          value = localTrackCount.toString(),
          showDivider = true,
        )
        ProfileMetricRow(
          label = "Listas personales",
          value = playlistCount.toString(),
          showDivider = false,
        )
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Opción discreta para "Cerrar sesión"
    Box(
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(50))
          .obsidianPress(targetScale = 0.96f, role = Role.Button, onClick = onSignOut)
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("profile_sign_out_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Cerrar sesión",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        color = InkSecondary,
      )
    }
  }
}

@Composable
private fun ProfileMetricRow(
  label: String,
  value: String,
  showDivider: Boolean,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = InkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 12.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (showDivider) {
      HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)
    }
  }
}

@Composable
private fun MonolithInputField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  keyboardOptions: KeyboardOptions,
  keyboardActions: KeyboardActions,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }
  val borderColor by
    animateColorAsState(
      targetValue = if (isFocused) Color.White.copy(alpha = 0.24f) else MonolithHairline,
      animationSpec = tween(180),
      label = "input_border_$label",
    )

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = label,
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Medium,
      fontSize = 12.sp,
      color = InkSecondary,
      modifier = Modifier.padding(start = 2.dp),
    )

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(ProfileFieldSurface)
          .border(0.75.dp, borderColor, RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (value.isEmpty()) {
        Text(
          text = placeholder,
          style = MaterialTheme.typography.bodyMedium,
          color = InkTertiary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
        cursorBrush = SolidColor(IvoryAccent),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier =
          modifier
            .fillMaxWidth()
            .onFocusChanged { focusState -> isFocused = focusState.isFocused },
      )
    }
  }
}

/**
 * Trazo vectorial minimalista monocromático de la marca "G" para el botón de Google.
 */
@Composable
private fun MonochromeGoogleGlyph(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val strokeW = size.minDimension * 0.145f
    val inset = strokeW * 0.7f
    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
    val topLeft = Offset(inset, inset)

    // Arco principal de la "G" (de 42° a 322°)
    drawArc(
      color = IvoryAccent,
      startAngle = 38f,
      sweepAngle = 282f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    // Barra horizontal derecha de la "G"
    val midY = size.height * 0.52f
    drawLine(
      color = IvoryAccent,
      start = Offset(size.width * 0.52f, midY),
      end = Offset(size.width - inset, midY),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
    )
  }
}

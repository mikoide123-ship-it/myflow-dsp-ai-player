package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.sync.CloudSyncState
import com.example.data.sync.CloudSyncStatus
import com.example.model.UserProfile
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AccountInnerSurface = FrostedInnerFill
private val AccountInnerBorder = FrostedInnerBorder

/**
 * Tarjeta tipo cristal esmerilado con sutil iluminación inferior Gemini Blue (`#4F8EF7`)
 * para Google Sign-In opcional, respaldo Local-First en Cloud Firestore (`users/{uid}`)
 * y toggle "Personalización de IA".
 */
@Composable
fun CloudAccountSettingsCard(
  userProfile: UserProfile,
  cloudSync: CloudSyncState,
  onSignInWithGoogle: () -> Unit,
  onSyncNow: () -> Unit,
  onSetAiPersonalizationEnabled: (Boolean) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isSyncing = cloudSync.status == CloudSyncStatus.SYNCING

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "CUENTA Y RESPALDO EN LA NUBE",
      style = SectionOverlineStyle,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    FrostedGlassSettingsCard(
      cornerRadius = 20.dp,
      contentPaddingHorizontal = 16.dp,
      contentPaddingVertical = 14.dp,
      contentArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.testTag("settings_cloud_account_card"),
    ) {
      // Encabezado: Avatar / Iniciales + Nombre + Estado de sincronización
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(AccountInnerSurface)
              .border(0.75.dp, AccountInnerBorder, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          if (userProfile.isSignedIn && !userProfile.photoUrl.isNullOrBlank()) {
            AsyncImage(
              model = userProfile.photoUrl,
              contentDescription = "Foto de perfil",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(44.dp).clip(CircleShape),
            )
          } else if (userProfile.isSignedIn) {
            Text(
              text = userProfile.initial,
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.SemiBold,
              fontSize = 17.sp,
              color = IvoryAccent,
            )
          } else {
            Icon(
              imageVector = Icons.Outlined.PersonOutline,
              contentDescription = null,
              tint = TitaniumAccent,
              modifier = Modifier.size(21.dp),
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text =
              if (userProfile.isSignedIn) {
                userProfile.userName.ifBlank { "Cuenta de Google" }
              } else {
                "Modo invitado"
              },
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("settings_account_display_name"),
          )
          Text(
            text =
              if (userProfile.isSignedIn && userProfile.userEmail.isNotBlank()) {
                userProfile.userEmail
              } else {
                "Local-First · Todo funciona sin cuenta ni red"
              },
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.5.sp,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Línea de estado de sincronización
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AccountInnerSurface)
            .border(0.5.dp, MonolithHairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp)
            .testTag("settings_sync_status_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val statusIcon =
          when (cloudSync.status) {
            CloudSyncStatus.SYNCED -> Icons.Outlined.CloudDone
            CloudSyncStatus.SYNCING -> Icons.Outlined.CloudSync
            else -> Icons.Outlined.CloudOff
          }
        val statusTint =
          when (cloudSync.status) {
            CloudSyncStatus.SYNCED -> IvoryAccent
            CloudSyncStatus.SYNCING -> GeminiBlueLight
            else -> TitaniumAccent
          }
        Icon(
          imageVector = statusIcon,
          contentDescription = null,
          tint = statusTint,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text =
            buildString {
              append(cloudSync.statusLabel)
              val ts = cloudSync.lastSyncedAtMs
              if (userProfile.isSignedIn && ts != null && ts > 0L) {
                append(" · ")
                append(formatSyncTime(ts))
              }
            },
          fontFamily = FontFamily.SansSerif,
          fontSize = 11.5.sp,
          color = InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      // Acciones principales según estado de sesión
      if (!userProfile.isSignedIn) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val pillShape = RoundedCornerShape(50)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .height(46.dp)
                .clip(pillShape)
                .background(Color(0xFF131314))
                .border(1.dp, Color(0xFF8E918F), pillShape)
                .clickable(enabled = !isSyncing, role = Role.Button, onClick = onSignInWithGoogle)
                .padding(horizontal = 16.dp)
                .testTag("settings_google_sign_in_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = GeminiBlueLight,
              )
            } else {
              GoogleGLogoMark(modifier = Modifier.size(19.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = if (isSyncing) "Conectando con Google…" else "Continuar con Google",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 14.sp,
              letterSpacing = 0.15.sp,
              color = Color(0xFFE3E3E3),
              maxLines = 1,
            )
          }

          cloudSync.errorMessage?.takeIf { it.isNotBlank() }?.let { errMsg ->
            Text(
              text = errMsg,
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.sp,
              color = TitaniumAccent,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
          }
        }
      } else {
        // Toggle "Personalización de IA"
        val aiToggleShape = RoundedCornerShape(14.dp)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(aiToggleShape)
              .background(AccountInnerSurface)
              .border(0.5.dp, MonolithHairline, aiToggleShape)
              .toggleable(
                value = cloudSync.aiPersonalizationEnabled,
                role = Role.Switch,
                onValueChange = onSetAiPersonalizationEnabled,
              )
              .padding(horizontal = 12.dp, vertical = 9.dp)
              .testTag("settings_ai_personalization_toggle"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "Personalización de IA",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 13.sp,
              color = InkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (cloudSync.aiPersonalizationEnabled) {
                  "Viernes AI usa tu nombre, preset EQ y búsquedas recientes"
                } else {
                  "Viernes AI responde sin datos de tu perfil"
                },
              fontFamily = FontFamily.SansSerif,
              fontSize = 11.sp,
              color = InkMuted,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Switch(
            checked = cloudSync.aiPersonalizationEnabled,
            onCheckedChange = null,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = MonolithBlack,
                checkedTrackColor = GeminiBlueLight,
                checkedBorderColor = GeminiBlueLight,
                uncheckedThumbColor = TitaniumAccent,
                uncheckedTrackColor = MonolithSurfaceActive,
                uncheckedBorderColor = MonolithHairline,
              ),
          )
        }

        HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(IvoryAccent)
                .clickable(enabled = !isSyncing, role = Role.Button, onClick = onSyncNow)
                .padding(vertical = 10.dp, horizontal = 12.dp)
                .testTag("settings_sync_now_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (isSyncing) "Sincronizando…" else "Sincronizar ahora",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.5.sp,
              color = MonolithBlack,
              maxLines = 1,
            )
          }

          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(12.dp))
                .background(AccountInnerSurface)
                .border(0.75.dp, MonolithHairline, RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onSignOut)
                .padding(vertical = 10.dp, horizontal = 12.dp)
                .testTag("settings_google_sign_out_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.Logout,
              contentDescription = null,
              tint = TitaniumAccent,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "Cerrar sesión",
              fontFamily = FontFamily.SansSerif,
              fontWeight = FontWeight.Medium,
              fontSize = 12.5.sp,
              color = InkPrimary,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

private fun formatSyncTime(epochMs: Long): String {
  return runCatching {
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
  }.getOrDefault("")
}

/**
 * Emblema oficial "G" de 4 colores de Google dibujado en Canvas (sin assets externos).
 */
@Composable
private fun GoogleGLogoMark(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeW = w * 0.21f
    val inset = strokeW * 0.5f
    val arcSize = Size(w - strokeW, h - strokeW)
    val arcTopLeft = Offset(inset, inset)
    val stroke = Stroke(width = strokeW, cap = StrokeCap.Butt)

    // Rojo superior
    drawArc(
      color = Color(0xFFEA4335),
      startAngle = -148f,
      sweepAngle = 104f,
      useCenter = false,
      topLeft = arcTopLeft,
      size = arcSize,
      style = stroke,
    )
    // Amarillo izquierda
    drawArc(
      color = Color(0xFFFBBC05),
      startAngle = 132f,
      sweepAngle = 82f,
      useCenter = false,
      topLeft = arcTopLeft,
      size = arcSize,
      style = stroke,
    )
    // Verde inferior
    drawArc(
      color = Color(0xFF34A853),
      startAngle = 44f,
      sweepAngle = 92f,
      useCenter = false,
      topLeft = arcTopLeft,
      size = arcSize,
      style = stroke,
    )
    // Azul derecha
    drawArc(
      color = Color(0xFF4285F4),
      startAngle = -4f,
      sweepAngle = 52f,
      useCenter = false,
      topLeft = arcTopLeft,
      size = arcSize,
      style = stroke,
    )
    // Barra horizontal azul de la "G"
    drawLine(
      color = Color(0xFF4285F4),
      start = Offset(w * 0.50f, h * 0.50f),
      end = Offset(w - inset * 0.35f, h * 0.50f),
      strokeWidth = strokeW * 0.92f,
      cap = StrokeCap.Butt,
    )
  }
}

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(IvoryAccent)
              .clickable(enabled = !isSyncing, role = Role.Button, onClick = onSignInWithGoogle)
              .padding(vertical = 11.dp, horizontal = 14.dp)
              .testTag("settings_google_sign_in_button"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (isSyncing) "Conectando con Google…" else "Iniciar sesión con Google",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            color = MonolithBlack,
            maxLines = 1,
          )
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

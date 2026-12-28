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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Track
import com.example.model.ViernesMood
import com.example.ui.ProMusicUiState
import com.example.ui.components.GeminiLiveDot
import com.example.ui.components.HiFiAmbientRibbonBackdrop
import com.example.ui.components.TrackArtwork
import com.example.ui.components.obsidianContourShimmer
import com.example.ui.components.obsidianPress
import com.example.ui.theme.GeminiBlueBorder
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithHairlineStrong
import com.example.ui.theme.MonolithSelectedSurface
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.ObsidianGlassSurface
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent

/**
 * Pantalla "Viernes" bajo el sistema de diseño Obsidian Hi-Fi + Azul Gemini.
 * Minimalismo editorial puro, grid 2x2 uniforme, tarjeta "Sesión sugerida" sobria
 * y acceso directo a Viernes AI con acento Azul Gemini.
 */
@Composable
fun ViernesScreen(
  uiState: ProMusicUiState,
  onSelectMood: (ViernesMood) -> Unit,
  onStartViernesMix: (ViernesMood) -> Unit,
  onPlayTrackFromMix: (Track, List<Track>) -> Unit,
  onOpenViernesAi: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val selectedMood = uiState.selectedViernesMood
  val mix = uiState.viernesMix

  Box(modifier = modifier.fillMaxSize().background(MonolithBlack)) {
    HiFiAmbientRibbonBackdrop(alpha = 0.19f)

    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 18.dp, bottom = 184.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Column(
          modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
          // 1. Encabezado editorial limpio
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "Viernes",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              GeminiLiveDot(dotSize = 6.dp, haloSize = 16.dp)
            }
            Text(
              text = "Mezcla inteligente adaptada a tu momento",
              style = MaterialTheme.typography.bodyMedium,
              color = InkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          // 1.5 Acceso directo minimalista a Viernes AI (gemini-4-hydrogen)
          val aiCardShape = RoundedCornerShape(16.dp)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(aiCardShape)
                .background(ObsidianGlassSurface.copy(alpha = 0.92f))
                .border(0.75.dp, GeminiBlueBorder, aiCardShape)
                .obsidianContourShimmer(cornerRadius = 16.dp, intensity = 0.85f)
                .obsidianPress(targetScale = 0.98f, role = Role.Button, onClick = onOpenViernesAi)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("viernes_screen_open_ai_card"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(36.dp)
                  .clip(CircleShape)
                  .background(MonolithSurfaceActive)
                  .border(0.75.dp, GeminiBlueBorder, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = GeminiBlueLight,
                modifier = Modifier.size(18.dp),
              )
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "Viernes AI · Comando acústico",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (uiState.geminiKeyStatus.isConfigured) {
                    "Carril local 0 tokens + calibración 10 bandas"
                  } else {
                    "Carril local activo · Configura API Key para IA"
                  },
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(IvoryAccent)
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Abrir",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                color = MonolithBlack,
                maxLines = 1,
              )
            }
          }

          // 2. Selector de actividad (Grid 2x2 minimalista, monocromático y uniforme)
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "ACTIVIDAD",
              style = SectionOverlineStyle,
            )

            val rows = ViernesMood.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              rows.forEach { rowMoods ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  rowMoods.forEach { mood ->
                    MonolithMoodCard(
                      mood = mood,
                      selected = mood == selectedMood,
                      onClick = { onSelectMood(mood) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }

          // 3. Tarjeta "Sesión sugerida" sobria con botón CTA blanco puro
          if (mix != null) {
            val moodLabel = moodDisplayTitle(mix.mood)
            val sessionShape = RoundedCornerShape(16.dp)
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(sessionShape)
                  .background(MonolithSurface)
                  .border(0.75.dp, MonolithHairline, sessionShape)
                  .obsidianContourShimmer(cornerRadius = 16.dp, intensity = 1.0f),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "SESIÓN SUGERIDA · ${moodLabel.uppercase()}",
                    style = SectionOverlineStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${mix.tracks.size} pistas · Mezcla fluida",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = moodSessionDescription(mix.mood),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Button(
                  onClick = { onStartViernesMix(selectedMood) },
                  enabled = mix.tracks.isNotEmpty(),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = InkPrimary,
                      contentColor = MonolithBlack,
                      disabledContainerColor = MonolithSurfaceActive,
                      disabledContentColor = InkTertiary,
                    ),
                  shape = RoundedCornerShape(50),
                  modifier =
                    Modifier.fillMaxWidth().height(48.dp).testTag("viernes_start_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Iniciar sesión",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          // 4. Encabezado de cola sugerida
          Text(
            text = "COLA SUGERIDA",
            style = SectionOverlineStyle,
          )
        }
      }

      item { Spacer(modifier = Modifier.height(8.dp)) }

      val queueTracks = mix?.tracks.orEmpty()
      itemsIndexed(queueTracks, key = { index, track -> "v_${index}_${track.id}" }) { index, track ->
        val isCurrent = uiState.playback.currentTrack?.id == track.id
        Column(
          modifier =
            Modifier.widthIn(max = 600.dp)
              .fillMaxWidth()
              .clickable { onPlayTrackFromMix(track, queueTracks) }
              .background(
                if (isCurrent) MonolithSurfaceActive.copy(alpha = 0.72f) else Color.Transparent
              )
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = String.format("%02d", index + 1),
              style = MaterialTheme.typography.bodySmall,
              color = if (isCurrent) InkPrimary else InkTertiary,
              modifier = Modifier.width(26.dp),
            )
            TrackArtwork(
              track = track,
              size = 46.dp,
              cornerRadius = 8.dp,
              shadowElevation = 2.dp,
              showPlayingOverlay = isCurrent,
              isPlaying = uiState.playback.isPlaying,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          if (index < queueTracks.lastIndex) {
            HorizontalDivider(
              modifier = Modifier.padding(start = 106.dp, end = 20.dp),
              thickness = 0.5.dp,
              color = MonolithDivider,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MonolithMoodCard(
  mood: ViernesMood,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val icon =
    when (mood) {
      ViernesMood.WORKOUT -> Icons.Outlined.FitnessCenter
      ViernesMood.DRIVE -> Icons.Outlined.DirectionsCar
      ViernesMood.FOCUS -> Icons.Outlined.Psychology
      ViernesMood.PARTY -> Icons.Outlined.Celebration
    }

  val label = moodDisplayTitle(mood)
  val shortPhrase =
    when (mood) {
      ViernesMood.WORKOUT -> "Energía alta y constante"
      ViernesMood.DRIVE -> "Flujo continuo en ruta"
      ViernesMood.FOCUS -> "Calma para tu atención"
      ViernesMood.PARTY -> "Ritmo para compartir"
    }

  val bgColor by
    animateColorAsState(
      targetValue = if (selected) MonolithSelectedSurface else MonolithSurface,
      animationSpec = tween(200),
      label = "monolith_mood_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (selected) GeminiBlueBorder else MonolithHairline,
      animationSpec = tween(200),
      label = "monolith_mood_border",
    )
  val iconTint by
    animateColorAsState(
      targetValue = if (selected) GeminiBlueLight else InkSecondary,
      animationSpec = tween(200),
      label = "monolith_mood_icon",
    )

  Box(
    modifier =
      modifier
        .height(114.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(bgColor)
        .border(if (selected) 1.dp else 0.75.dp, borderColor, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("viernes_mood_${mood.name.lowercase()}")
        .padding(16.dp)
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )

      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = label,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = shortPhrase,
          style = MaterialTheme.typography.bodySmall,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          color = InkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

internal fun moodDisplayTitle(mood: ViernesMood): String =
  when (mood) {
    ViernesMood.WORKOUT -> "Entrenar"
    ViernesMood.DRIVE -> "Manejar"
    ViernesMood.FOCUS -> "Enfoque"
    ViernesMood.PARTY -> "Fiesta"
  }

private fun moodSessionDescription(mood: ViernesMood): String =
  when (mood) {
    ViernesMood.WORKOUT -> "Selección en ascenso progresivo pensada para mantener tu impulso."
    ViernesMood.DRIVE -> "Secuencia equilibrada con transiciones suaves para el camino."
    ViernesMood.FOCUS -> "Pistas serenas y constantes que acompañan sin distraer."
    ViernesMood.PARTY -> "Tus favoritas y los momentos más dinámicos enlazados sin pausas."
  }

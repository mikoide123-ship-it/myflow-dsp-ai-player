package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.DspTelemetryState
import com.example.model.LyricLine
import com.example.model.Track
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.TitaniumAccent

/**
 * Resuelve letras sincronizadas para las pistas demo integradas y parsea letras locales
 * guardadas por el usuario (compatible con formato LRC [mm:ss] o texto plano distribuido).
 */
object SyncedLyricsRepository {
  private val lrcRegex = Regex("""^\[(\d{1,2}):(\d{2})(?:\.(\d{1,2}))?\]\s*(.*)$""")

  private val builtInDemoLyrics: Map<String, List<LyricLine>> =
    mapOf(
      "demo_pulso_neon" to
        listOf(
          LyricLine(0L, "Obsidiana en calma sobre el estudio"),
          LyricLine(3200L, "Anillos de aire trazando la señal"),
          LyricLine(6500L, "Un pulso limpio cruza la penumbra"),
          LyricLine(9800L, "Cada matiz respira sin prisa"),
          LyricLine(13200L, "Sube el volumen, escucha el espacio"),
          LyricLine(16500L, "Obsidiana en perfecta precisión"),
        ),
      "demo_autopista_nocturna" to
        listOf(
          LyricLine(0L, "Deriva nocturna sobre el asfalto gris"),
          LyricLine(3600L, "Un haz sereno ilumina el horizonte"),
          LyricLine(7200L, "Sombras suaves acompañan el trayecto"),
          LyricLine(11000L, "Sin prisa alguna hacia la madrugada"),
          LyricLine(14800L, "Cada acorde dibuja el silencio"),
          LyricLine(18400L, "Deriva nocturna hasta el amanecer"),
        ),
      "demo_subgrave_estudio" to
        listOf(
          LyricLine(0L, "Forma y silencio en equilibrio puro"),
          LyricLine(3000L, "Un pulso firme sostiene la estructura"),
          LyricLine(6000L, "Respira hondo, siente la cadencia"),
          LyricLine(9200L, "Líneas precisas bajo luz tenue"),
          LyricLine(12400L, "El espacio envuelve cada compás"),
          LyricLine(15200L, "Forma y silencio de principio a fin"),
        ),
      "demo_brisa_binaural" to
        listOf(
          LyricLine(0L, "Gravedad serena en la quietud"),
          LyricLine(4200L, "Dos planos calmos dividen la noche"),
          LyricLine(8400L, "Enfoque claro sin distracciones"),
          LyricLine(12600L, "Armónicos lentos sosteniendo el aire"),
          LyricLine(16800L, "Respiración estable sobre el horizonte"),
          LyricLine(20500L, "Gravedad serena para contemplar"),
        ),
      "demo_sierra_dorada" to
        listOf(
          LyricLine(0L, "Luz de sierra al caer la tarde"),
          LyricLine(3400L, "Cuerdas templadas en acústica serena"),
          LyricLine(6800L, "Paso seguro por caminos abiertos"),
          LyricLine(10200L, "El bajo marca un compás pausado"),
          LyricLine(13600L, "Eco limpio en la madera viva"),
          LyricLine(16800L, "Luz de sierra resonando en calma"),
        ),
      "demo_clave_caribena" to
        listOf(
          LyricLine(0L, "Cadencia sur despierta la noche"),
          LyricLine(3300L, "Metales cálidos en sala abierta"),
          LyricLine(6600L, "Ritmo constante que invita a moverse"),
          LyricLine(10000L, "Percusión clara en cada dirección"),
          LyricLine(13400L, "Fluye la mezcla sin interrupción"),
          LyricLine(16600L, "Cadencia sur hasta el final"),
        ),
    )

  fun resolveLyrics(
    track: Track?,
    savedLocalText: String?,
    durationMs: Long,
  ): List<LyricLine> {
    if (track == null) return emptyList()

    val trimmedSaved = savedLocalText?.trim().orEmpty()
    if (trimmedSaved.isNotEmpty()) {
      return parseUserLyrics(trimmedSaved, durationMs.coerceAtLeast(track.durationMs))
    }

    return builtInDemoLyrics[track.id].orEmpty()
  }

  private fun parseUserLyrics(raw: String, durationMs: Long): List<LyricLine> {
    val rawLines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (rawLines.isEmpty()) return emptyList()

    val parsedTimed =
      rawLines.mapNotNull { line ->
        val match = lrcRegex.matchEntire(line) ?: return@mapNotNull null
        val min = match.groupValues[1].toLongOrNull() ?: 0L
        val sec = match.groupValues[2].toLongOrNull() ?: 0L
        val centi = match.groupValues[3].padEnd(2, '0').take(2).toLongOrNull() ?: 0L
        val text = match.groupValues[4].trim()
        if (text.isEmpty()) null else LyricLine(min * 60_000L + sec * 1000L + centi * 10L, text)
      }

    if (parsedTimed.isNotEmpty()) {
      return parsedTimed.sortedBy { it.timestampMs }
    }

    val safeDuration = durationMs.coerceAtLeast(rawLines.size * 3000L)
    val interval = safeDuration / rawLines.size.coerceAtLeast(1)
    return rawLines.mapIndexed { idx, text -> LyricLine(idx * interval, text) }
  }
}

/**
 * Vista editorial de Letras Sincronizadas bajo Obsidian Monolith.
 * Mini-encabezado limpio, LazyColumn con desvanecimiento superior/inferior y Tap-to-Seek.
 */
@Composable
fun SyncedLyricsView(
  track: Track?,
  savedLyrics: String?,
  positionMs: Long,
  durationMs: Long,
  isPlaying: Boolean,
  spatialSurroundEnabled: Boolean,
  bassBoostStrength: Int,
  bandLevelsMb: List<Int>,
  dspTelemetry: DspTelemetryState = DspTelemetryState(),
  staticVisualMode: Boolean = false,
  onSeekTo: (Long) -> Unit,
  onEditLocalLyrics: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val lines =
    remember(track?.id, savedLyrics, durationMs) {
      SyncedLyricsRepository.resolveLyrics(track, savedLyrics, durationMs)
    }

  val activeIndex =
    remember(lines, positionMs) {
      if (lines.isEmpty()) -1
      else lines.indexOfLast { it.timestampMs <= positionMs + 250L }.coerceAtLeast(0)
    }

  val listState = rememberLazyListState()
  var showExpandedWave by remember(track?.id) { mutableStateOf(false) }

  LaunchedEffect(activeIndex) {
    if (activeIndex >= 0 && lines.isNotEmpty()) {
      listState.animateScrollToItem(index = activeIndex, scrollOffset = -110)
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    if (track != null) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackArtwork(
          track = track,
          size = 44.dp,
          cornerRadius = 8.dp,
          shadowElevation = 0.dp,
          staticVisualMode = staticVisualMode,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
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
    }

    if (lines.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxWidth().weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          color = MonolithSurface,
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(0.75.dp, MonolithHairline, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (showExpandedWave) {
              ReactiveWaveVisualizer(
                isPlaying = isPlaying,
                bpm = track?.bpm ?: 116,
                spatialSurroundEnabled = spatialSurroundEnabled,
                bassBoostStrength = bassBoostStrength,
                bandLevelsMb = bandLevelsMb,
                rmsLeft = dspTelemetry.rmsLeft,
                rmsRight = dspTelemetry.rmsRight,
                peakEnergy = dspTelemetry.peakEnergy,
                height = 104.dp,
                staticVisualMode = staticVisualMode,
              )
              Text(
                text = "Onda de audio expandida",
                style = MaterialTheme.typography.bodySmall,
                color = TitaniumAccent,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = TitaniumAccent,
                modifier = Modifier.size(24.dp),
              )
              Text(
                text = "Sin letra disponible",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
              )
              Text(
                text =
                  "Esta pista aún no cuenta con letra sincronizada. Puedes expandir la onda de audio o añadir tu propia letra.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { showExpandedWave = !showExpandedWave },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, MonolithHairline),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = if (showExpandedWave) "Ocultar onda" else "Ver onda",
                  color = InkPrimary,
                  maxLines = 1,
                )
              }
              Button(
                onClick = onEditLocalLyrics,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = IvoryAccent,
                    contentColor = MonolithBlack,
                  ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Edit,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp).padding(end = 2.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Agregar letra", fontWeight = FontWeight.SemiBold, maxLines = 1)
              }
            }
          }
        }
      }
    } else {
      LazyColumn(
        state = listState,
        modifier =
          Modifier.fillMaxWidth()
            .weight(1f)
            .testTag("synced_lyrics_list")
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(
                brush =
                  Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.14f to Color.Black,
                    0.82f to Color.Black,
                    1.0f to Color.Transparent,
                  ),
                blendMode = BlendMode.DstIn,
              )
            },
        contentPadding = PaddingValues(top = 36.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        itemsIndexed(lines, key = { idx, line -> "ly_${idx}_${line.timestampMs}" }) { idx, line ->
          val isActive = idx == activeIndex
          val lineScale by
            animateFloatAsState(
              targetValue = if (isActive) 1.03f else 1.0f,
              animationSpec = tween(260),
              label = "lyric_scale_$idx",
            )
          val lineColor by
            animateColorAsState(
              targetValue = if (isActive) InkPrimary else Color.White.copy(alpha = 0.30f),
              animationSpec = tween(260),
              label = "lyric_color_$idx",
            )

          Text(
            text = line.text,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (isActive) 22.sp else 18.sp,
            lineHeight = if (isActive) 29.sp else 25.sp,
            letterSpacing = if (isActive) (-0.4).sp else (-0.2).sp,
            color = lineColor,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onSeekTo(line.timestampMs) }
                .graphicsLayer {
                  scaleX = lineScale
                  scaleY = lineScale
                  transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .padding(vertical = 2.dp)
                .testTag("lyric_line_$idx"),
          )
        }
      }
    }
  }
}

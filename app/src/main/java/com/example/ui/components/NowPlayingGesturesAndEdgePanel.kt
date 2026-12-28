package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithDivider
import com.example.ui.theme.MonolithHairline
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.SectionOverlineStyle
import com.example.ui.theme.TitaniumAccent
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Retardo estándar de pulsación prolongada (~220 ms) antes de enganchar control de volumen vertical. */
const val VOLUME_HOLD_DELAY_MS: Long = 220L

/** Umbral mínimo de desplazamiento en píxeles para disparar una acción gestual de navegación. */
const val DEFAULT_SWIPE_THRESHOLD_PX: Float = 72f

enum class HorizontalSwipeAction {
  NEXT_TRACK,
  PREVIOUS_TRACK,
}

enum class VerticalSwipeAction {
  OPEN_QUEUE,
  OPEN_LIBRARY_PLAYLISTS,
}

data class VolumeGestureHudState(
  val isActive: Boolean = false,
  val volumeFraction: Float = 0.5f,
  val volumePercent: Int = 50,
)

/**
 * Resuelve el gesto horizontal en `NowPlayingScreen`.
 * - Modo normal (`invertHorizontalSwipe == false`): deslizar izquierda -> siguiente; derecha -> anterior.
 * - Modo invertido (`invertHorizontalSwipe == true`): deslizar izquierda -> anterior; derecha -> siguiente.
 */
fun resolveHorizontalSwipeAction(
  deltaX: Float,
  invertHorizontalSwipe: Boolean,
  thresholdPx: Float = DEFAULT_SWIPE_THRESHOLD_PX,
): HorizontalSwipeAction? {
  if (abs(deltaX) < thresholdPx) return null
  val swipedLeft = deltaX < 0f
  return if (!invertHorizontalSwipe) {
    if (swipedLeft) HorizontalSwipeAction.NEXT_TRACK else HorizontalSwipeAction.PREVIOUS_TRACK
  } else {
    if (swipedLeft) HorizontalSwipeAction.PREVIOUS_TRACK else HorizontalSwipeAction.NEXT_TRACK
  }
}

/**
 * Resuelve el gesto vertical en `NowPlayingScreen`:
 * - Deslizar arriba (`deltaY < 0`) -> abrir Cola (`QueueBottomSheet`).
 * - Deslizar abajo (`deltaY > 0`) -> abrir Playlists / Biblioteca.
 */
fun resolveVerticalSwipeAction(
  deltaY: Float,
  thresholdPx: Float = DEFAULT_SWIPE_THRESHOLD_PX,
): VerticalSwipeAction? {
  if (abs(deltaY) < thresholdPx) return null
  return if (deltaY < 0f) {
    VerticalSwipeAction.OPEN_QUEUE
  } else {
    VerticalSwipeAction.OPEN_LIBRARY_PLAYLISTS
  }
}

/**
 * Calcula el nivel discreto de volumen [0..maxVolume] a partir del desplazamiento vertical acumulado
 * (arrastre hacia arriba sube el volumen, hacia abajo lo baja).
 */
fun computeTargetVolumeIndex(
  startVolume: Int,
  maxVolume: Int,
  cumulativeDragY: Float,
  fullRangePx: Float = 420f,
): Int {
  val safeMax = maxVolume.coerceAtLeast(1)
  val range = fullRangePx.coerceAtLeast(1f)
  val deltaFraction = -cumulativeDragY / range
  val deltaSteps = (deltaFraction * safeMax).roundToInt()
  return (startVolume + deltaSteps).coerceIn(0, safeMax)
}

/**
 * Gestos completos y aislados para el escenario central de `NowPlayingScreen`:
 * - Deslizar izquierda/derecha: pista siguiente/anterior (respetando [invertHorizontalSwipe]).
 * - Deslizar arriba: abrir Cola (`QueueBottomSheet`).
 * - Deslizar abajo: abrir Playlists / Biblioteca.
 * - Mantener presionado ~220 ms + arrastre vertical: control de volumen con micro-háptica,
 *   aislado para nunca disparar los gestos de navegación vertical/horizontal al soltar.
 */
fun Modifier.nowPlayingStageGestures(
  invertHorizontalSwipe: Boolean,
  enabled: Boolean = true,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSwipeUpOpenQueue: () -> Unit,
  onSwipeDownOpenPlaylists: () -> Unit,
  onVolumeHudChanged: (VolumeGestureHudState) -> Unit,
): Modifier = composed {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val audioManager =
    remember(context) {
      runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }

  pointerInput(invertHorizontalSwipe, enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    val swipeThresholdPx = (72.dp.toPx()).coerceAtLeast(DEFAULT_SWIPE_THRESHOLD_PX)
    val volumeFullRangePx = 220.dp.toPx().coerceAtLeast(240f)

    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val pointerId = down.id
      val startPos = down.position
      val downTimeMs = System.currentTimeMillis()

      var mode = 0 // 0 = undecided, 1 = nav swipe, 2 = volume hold-drag
      var totalDx = 0f
      var totalDy = 0f

      // Fase 1: distinguir entre pulsación larga (~220 ms) y desplazamiento inmediato
      var releasedEarly = false
      while (mode == 0) {
        val elapsed = System.currentTimeMillis() - downTimeMs
        val remaining = (VOLUME_HOLD_DELAY_MS - elapsed).coerceAtLeast(1L)
        val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
        if (event == null) {
          // 220 ms cumplidos sin abandonar touchSlop -> modo volumen aislado
          mode = 2
          break
        }
        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
          releasedEarly = true
          break
        }
        val delta = change.position - startPos
        val dist = hypot(delta.x, delta.y)
        if (dist >= touchSlop) {
          totalDx = delta.x
          totalDy = delta.y
          mode = 1
          change.consume()
          break
        }
      }

      if (releasedEarly) return@awaitEachGesture

      if (mode == 2) {
        // Modo volumen aislado: micro-háptica al enganchar y al cambiar cada paso discreto
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val maxVol =
          runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }
            .getOrDefault(15)
            .coerceAtLeast(1)
        val startVol =
          runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVol / 2) }
            .getOrDefault(maxVol / 2)
            .coerceIn(0, maxVol)
        var lastAppliedVol = startVol
        var volumeDragY = 0f

        onVolumeHudChanged(
          VolumeGestureHudState(
            isActive = true,
            volumeFraction = startVol.toFloat() / maxVol.toFloat(),
            volumePercent = ((startVol * 100f) / maxVol.toFloat()).roundToInt().coerceIn(0, 100),
          )
        )

        try {
          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
              change.consume()
              break
            }
            val stepDelta = change.positionChange()
            volumeDragY += stepDelta.y
            change.consume()

            val targetVol =
              computeTargetVolumeIndex(
                startVolume = startVol,
                maxVolume = maxVol,
                cumulativeDragY = volumeDragY,
                fullRangePx = volumeFullRangePx,
              )
            val continuousFraction =
              ((startVol.toFloat() / maxVol.toFloat()) + (-volumeDragY / volumeFullRangePx))
                .coerceIn(0f, 1f)

            if (targetVol != lastAppliedVol) {
              lastAppliedVol = targetVol
              runCatching {
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
              }
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }

            onVolumeHudChanged(
              VolumeGestureHudState(
                isActive = true,
                volumeFraction = continuousFraction,
                volumePercent = ((lastAppliedVol * 100f) / maxVol.toFloat()).roundToInt().coerceIn(0, 100),
              )
            )
          }
        } finally {
          onVolumeHudChanged(VolumeGestureHudState(isActive = false))
        }
        return@awaitEachGesture
      }

      if (mode == 1) {
        // Modo navegación gestual (horizontal o vertical)
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull { it.id == pointerId } ?: break
          val step = change.positionChange()
          totalDx += step.x
          totalDy += step.y
          change.consume()
          if (change.changedToUpIgnoreConsumed() || !change.pressed) {
            break
          }
        }

        val isHorizontalDominant = abs(totalDx) >= abs(totalDy)
        if (isHorizontalDominant) {
          when (
            resolveHorizontalSwipeAction(
              deltaX = totalDx,
              invertHorizontalSwipe = invertHorizontalSwipe,
              thresholdPx = swipeThresholdPx,
            )
          ) {
            HorizontalSwipeAction.NEXT_TRACK -> {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSkipNext()
            }
            HorizontalSwipeAction.PREVIOUS_TRACK -> {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSkipPrevious()
            }
            null -> Unit
          }
        } else {
          when (resolveVerticalSwipeAction(deltaY = totalDy, thresholdPx = swipeThresholdPx)) {
            VerticalSwipeAction.OPEN_QUEUE -> {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSwipeUpOpenQueue()
            }
            VerticalSwipeAction.OPEN_LIBRARY_PLAYLISTS -> {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSwipeDownOpenPlaylists()
            }
            null -> Unit
          }
        }
      }
    }
  }
}

/**
 * Indicador vertical minimalista Obsidian Monolith para el gesto de volumen (hold 220 ms + drag).
 */
@Composable
fun BoxScope.VolumeGestureHudOverlay(
  state: VolumeGestureHudState,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = state.isActive,
    enter = fadeIn(tween(120)),
    exit = fadeOut(tween(150)),
    modifier = modifier.align(Alignment.CenterStart).padding(start = 18.dp),
  ) {
    Column(
      modifier =
        Modifier.width(50.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(MonolithSurface.copy(alpha = 0.94f))
          .border(0.75.dp, MonolithHairline, RoundedCornerShape(18.dp))
          .padding(vertical = 12.dp, horizontal = 8.dp)
          .testTag("now_playing_volume_hud"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.VolumeUp,
        contentDescription = "Volumen",
        tint = IvoryAccent,
        modifier = Modifier.size(16.dp),
      )

      Box(
        modifier =
          Modifier.width(6.dp)
            .height(112.dp)
            .clip(RoundedCornerShape(50))
            .background(MonolithSurfaceActive),
        contentAlignment = Alignment.BottomCenter,
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .fillMaxHeight(state.volumeFraction.coerceIn(0.04f, 1f))
              .clip(RoundedCornerShape(50))
              .background(IvoryAccent)
        )
      }

      Text(
        text = "${state.volumePercent}%",
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        color = TitaniumAccent,
        maxLines = 1,
      )
    }
  }
}

/**
 * Panel lateral tipo Edge (in-app) acoplado al borde derecho de `NowPlayingScreen`:
 * - Mantiene un handle compacto con [Modifier.systemGestureExclusion] para evitar colisiones
 *   con el gesto "Atrás" del sistema Android (API 29+, sin efecto en versiones anteriores).
 * - No tapa el reproductor cuando está contraído y abre accesos rápidos Obsidian Monolith.
 */
@Composable
fun BoxScope.MyFlowEdgeSidePanel(
  onOpenPlaylists: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenStudio: () -> Unit,
  onOpenViernes: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isExpanded by remember { mutableStateOf(false) }
  var dragAccumX by remember { mutableFloatStateOf(0f) }

  // Fondo táctil semitransparente solo cuando el panel Edge está abierto
  AnimatedVisibility(
    visible = isExpanded,
    enter = fadeIn(tween(180)),
    exit = fadeOut(tween(150)),
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(MonolithBlack.copy(alpha = 0.45f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { isExpanded = false },
          )
    )
  }

  // Handle compacto en el borde derecho con systemGestureExclusion() contra gesto "Atrás"
  if (!isExpanded) {
    Box(
      modifier =
        modifier
          .align(Alignment.CenterEnd)
          .systemGestureExclusion()
          .width(26.dp)
          .height(92.dp)
          .semantics { contentDescription = "Abrir panel lateral rápido" }
          .pointerInput(Unit) {
            detectHorizontalDragGestures(
              onDragStart = { dragAccumX = 0f },
              onDragEnd = {
                if (dragAccumX < -28f) {
                  isExpanded = true
                }
                dragAccumX = 0f
              },
              onDragCancel = { dragAccumX = 0f },
            ) { change, dragAmount ->
              change.consume()
              dragAccumX += dragAmount
            }
          }
          .clickable(role = Role.Button, onClick = { isExpanded = true })
          .testTag("edge_side_panel_handle"),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Box(
        modifier =
          Modifier.width(12.dp)
            .height(68.dp)
            .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
            .background(MonolithSurface.copy(alpha = 0.88f))
            .border(
              width = 0.75.dp,
              color = MonolithHairline,
              shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
            ),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Box(
            modifier =
              Modifier.width(2.5.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(50))
                .background(TitaniumAccent.copy(alpha = 0.72f))
          )
          Box(
            modifier =
              Modifier.size(3.5.dp)
                .clip(CircleShape)
                .background(GeminiBlueLight.copy(alpha = 0.85f))
          )
        }
      }
    }
  }

  // Panel deslizable compacto Obsidian Monolith
  AnimatedVisibility(
    visible = isExpanded,
    enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(220)) + fadeIn(tween(180)),
    exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(180)) + fadeOut(tween(150)),
    modifier = Modifier.align(Alignment.CenterEnd),
  ) {
    val panelShape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
    Column(
      modifier =
        Modifier.width(214.dp)
          .clip(panelShape)
          .background(MonolithSurface.copy(alpha = 0.96f))
          .border(0.75.dp, MonolithHairline, panelShape)
          .padding(horizontal = 14.dp, vertical = 14.dp)
          .testTag("edge_side_panel_content"),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "ACCESO RÁPIDO",
          style = SectionOverlineStyle,
        )
        IconButton(
          onClick = { isExpanded = false },
          modifier = Modifier.size(28.dp).testTag("edge_side_panel_close"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "Cerrar panel rápido",
            tint = InkSecondary,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      HorizontalDivider(thickness = 0.5.dp, color = MonolithDivider)

      EdgeQuickActionRow(
        icon = Icons.Filled.LibraryMusic,
        label = "Listas y Biblioteca",
        subtitle = "Explorar playlists",
        tag = "edge_action_playlists",
        onClick = {
          isExpanded = false
          onOpenPlaylists()
        },
      )
      EdgeQuickActionRow(
        icon = Icons.AutoMirrored.Filled.QueueMusic,
        label = "Cola activa",
        subtitle = "Próximas pistas",
        tag = "edge_action_queue",
        onClick = {
          isExpanded = false
          onOpenQueue()
        },
      )
      EdgeQuickActionRow(
        icon = Icons.Filled.GraphicEq,
        label = "Control DSP",
        subtitle = "EQ 10 bandas · Espacial",
        tag = "edge_action_studio",
        onClick = {
          isExpanded = false
          onOpenStudio()
        },
      )
      EdgeQuickActionRow(
        icon = Icons.Filled.AutoAwesome,
        label = "Viernes AI",
        subtitle = "DJ local e inteligente",
        tag = "edge_action_viernes",
        onClick = {
          isExpanded = false
          onOpenViernes()
        },
      )
      EdgeQuickActionRow(
        icon = Icons.Filled.Settings,
        label = "Ajustes",
        subtitle = "Gestos, burbuja, HUD",
        tag = "edge_action_settings",
        onClick = {
          isExpanded = false
          onOpenSettings()
        },
      )
    }
  }
}

@Composable
private fun EdgeQuickActionRow(
  icon: ImageVector,
  label: String,
  subtitle: String,
  tag: String,
  onClick: () -> Unit,
) {
  val shape = RoundedCornerShape(12.dp)
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .background(MonolithSurfaceActive.copy(alpha = 0.72f))
        .border(0.5.dp, MonolithHairline, shape)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 9.dp)
        .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = IvoryAccent,
      modifier = Modifier.size(18.dp),
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = label,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        color = InkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.sp,
        color = InkMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

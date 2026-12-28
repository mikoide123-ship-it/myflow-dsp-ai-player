package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.VisualRenderMode
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithCanvas
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Preferencia global de modo visual estático para propagar ahorro de batería a todos los componentes visuales.
 */
val LocalStaticVisualMode = staticCompositionLocalOf { false }

/**
 * Slot limpio y 100% local para drawables reemplazables estilo Nano Banana (iluminación/humo 3D).
 * Cuando los slots son `null` (sin binarios locales presentes en `res/drawable`), la capa
 * renderiza iluminación/humo volumétrico procedural sobre `#000000` sin llamadas de red.
 */
@Immutable
data class NanoBananaAmbientAssets(
  @DrawableRes val smokeLayerResId: Int? = null,
  @DrawableRes val lightDepthLayerResId: Int? = null,
) {
  val hasLocalAssets: Boolean
    get() = smokeLayerResId != null || lightDepthLayerResId != null
}

/**
 * Registro local de slots reemplazables por estilo de portada.
 * Permite enchufar futuros drawables locales (p. ej. `R.drawable.bg_nano_banana_smoke_*`)
 * sin tocar la arquitectura de render ni depender de red o generación en tiempo de reproducción.
 */
object NanoBananaAssetSlotRegistry {
  fun resolve(style: MonolithCoverStyle): NanoBananaAmbientAssets =
    when (style) {
      MonolithCoverStyle.ACOUSTIC,
      MonolithCoverStyle.ARCHITECTURAL,
      MonolithCoverStyle.ECLIPSE,
      MonolithCoverStyle.HORIZON,
      MonolithCoverStyle.DEFAULT_FALLBACK -> NanoBananaAmbientAssets()
    }
}

enum class NanoBananaRenderBackend {
  AGSL_RUNTIME_SHADER,
  CANVAS_GRAPHICS_LAYER,
}

/**
 * Regla estricta de ciclo de vida y ahorro real de batería:
 * Las animaciones solo pueden ejecutarse si el modo estático está apagado,
 * hay reproducción activa y el host mantiene al menos [Lifecycle.State.STARTED].
 */
fun shouldAnimateVisuals(
  staticVisualMode: Boolean,
  isPlaying: Boolean,
  lifecycleState: Lifecycle.State,
): Boolean = !staticVisualMode && isPlaying && lifecycleState.isAtLeast(Lifecycle.State.STARTED)

fun resolveVisualRenderMode(staticVisualMode: Boolean): VisualRenderMode =
  if (staticVisualMode) VisualRenderMode.STATIC else VisualRenderMode.DYNAMIC

fun resolveNanoBananaRenderBackend(
  sdkInt: Int = Build.VERSION.SDK_INT,
  shaderAvailable: Boolean = true,
): NanoBananaRenderBackend =
  if (sdkInt >= Build.VERSION_CODES.TIRAMISU && shaderAvailable) {
    NanoBananaRenderBackend.AGSL_RUNTIME_SHADER
  } else {
    NanoBananaRenderBackend.CANVAS_GRAPHICS_LAYER
  }

/**
 * Observa sincrónicamente el [Lifecycle.State] actual del [LocalLifecycleOwner].
 * Reacciona de inmediato ante `ON_STOP` (background/pantalla apagada) y `ON_START` (foreground).
 */
@Composable
fun rememberLifecycleState(): State<Lifecycle.State> {
  val lifecycleOwner = LocalLifecycleOwner.current
  val state = remember(lifecycleOwner) { mutableStateOf(lifecycleOwner.lifecycle.currentState) }
  DisposableEffect(lifecycleOwner) {
    state.value = lifecycleOwner.lifecycle.currentState
    val observer = LifecycleEventObserver { source, _ ->
      state.value = source.lifecycle.currentState
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }
  return state
}

/**
 * Estado observable del motor visual Nano Banana.
 * Todas las lecturas por frame ocurren en fase de dibujo / `graphicsLayer` (cero recomposiciones).
 */
@Stable
class NanoBananaVisualState
internal constructor(
  val phaseSecState: State<Float>,
  val presenceState: State<Float>,
  val energyState: State<Float>,
  val isAnimationActiveState: State<Boolean>,
  val frameTickCountState: State<Int>,
  val renderBackend: NanoBananaRenderBackend,
  internal val agslShaderHolder: NanoBananaAgslHolder? = null,
)

@Composable
fun rememberNanoBananaVisualState(
  isPlaying: Boolean,
  staticVisualMode: Boolean,
  reactiveSignal: AudioReactiveSignal? = null,
  renderBackendOverride: NanoBananaRenderBackend? = null,
): NanoBananaVisualState {
  val lifecycleOwner = LocalLifecycleOwner.current
  val lifecycleState by rememberLifecycleState()
  val isAnimationAllowed =
    shouldAnimateVisuals(
      staticVisualMode = staticVisualMode,
      isPlaying = isPlaying,
      lifecycleState = lifecycleState,
    )

  val phaseSec = remember { mutableFloatStateOf(0f) }
  val presence = remember { mutableFloatStateOf(0f) }
  val energy = remember { mutableFloatStateOf(0f) }
  val isAnimationActive = remember { mutableStateOf(false) }
  val frameTickCount = remember { mutableIntStateOf(0) }

  val signalRef = rememberUpdatedState(reactiveSignal)

  val agslShaderHolder = remember { createNanoBananaShaderHolderOrNull() }
  val resolvedBackend =
    renderBackendOverride
      ?: resolveNanoBananaRenderBackend(
        sdkInt = Build.VERSION.SDK_INT,
        shaderAvailable = agslShaderHolder != null,
      )

  LaunchedEffect(isAnimationAllowed, lifecycleOwner) {
    if (!isAnimationAllowed) {
      // Cancelación y reposo inmediato: cero loops activos cuando está estático, en pausa o en background.
      isAnimationActive.value = false
      presence.floatValue = 0f
      energy.floatValue = 0f
      return@LaunchedEffect
    }

    try {
      lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        isAnimationActive.value = true
        var lastFrameNanos = 0L
        val resumeRiseTau = 0.24f // Reanudación orgánica suave al volver a foreground/play
        val energyAttackTau = 0.024f
        val energyReleaseTau = 0.110f

        try {
          while (true) {
            withInfiniteAnimationFrameNanos { frameNanos ->
              val dt =
                if (lastFrameNanos == 0L) 0.016f
                else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
              lastFrameNanos = frameNanos

              // Avance continuo sin saltos desde la última fase guardada
              phaseSec.floatValue += dt
              frameTickCount.intValue += 1

              val pCoeff = 1f - exp(-dt / resumeRiseTau)
              val nextPresence = presence.floatValue + (1f - presence.floatValue) * pCoeff
              presence.floatValue = nextPresence.coerceIn(0f, 1f)

              val signal = signalRef.value
              val targetEnergy =
                if (signal != null) {
                  signal.energyState.value.coerceIn(0f, 1f)
                } else {
                  val t = phaseSec.floatValue
                  (0.24f + 0.16f * sin(t * 1.15f) * sin(t * 1.15f)).coerceIn(0f, 1f)
                }
              val currentE = energy.floatValue
              val eTau = if (targetEnergy > currentE) energyAttackTau else energyReleaseTau
              val eCoeff = 1f - exp(-dt / eTau)
              val nextEnergy = currentE + (targetEnergy - currentE) * eCoeff
              energy.floatValue = nextEnergy.coerceIn(0f, 1f)
            }
          }
        } finally {
          isAnimationActive.value = false
          presence.floatValue = 0f
          energy.floatValue = 0f
        }
      }
    } finally {
      isAnimationActive.value = false
      presence.floatValue = 0f
      energy.floatValue = 0f
    }
  }

  return remember(resolvedBackend, agslShaderHolder) {
    NanoBananaVisualState(
      phaseSecState = phaseSec,
      presenceState = presence,
      energyState = energy,
      isAnimationActiveState = isAnimationActive,
      frameTickCountState = frameTickCount,
      renderBackend = resolvedBackend,
      agslShaderHolder = agslShaderHolder,
    )
  }
}

/**
 * Capa de visuales 3D locales estilo Nano Banana (iluminación/humo volumétrico muy sutil)
 * sobre negro absoluto Obsidian Monolith (#000000).
 *
 * - Si [assets] contiene drawables locales reemplazables, los compone con paralaje/respiración
 *   exclusivamente en `graphicsLayer`.
 * - Sin binarios locales, usa `RuntimeShader` AGSL en API >= 33 (Android 13 Tiramisu+) o un
 *   fallback fluido en `graphicsLayer`/Canvas pre-asignado para API 24..32 (cero GC por frame).
 * - Paleta estricta: MonolithBlack (#000000), MonolithSurface (#0B0D12), MonolithSurfaceActive
 *   (#15171D), TitaniumAccent (#C4CCD6), IvoryAccent (#F5F5F7) y micro-tinte <= 2% RoseQuartz (#ECA8BA).
 */
@Composable
fun NanoBananaAmbientLayer(
  coverStyle: MonolithCoverStyle,
  isPlaying: Boolean,
  staticVisualMode: Boolean,
  reactiveSignal: AudioReactiveSignal? = null,
  assets: NanoBananaAmbientAssets = NanoBananaAssetSlotRegistry.resolve(coverStyle),
  adaptivePalette: AdaptiveTrackPalette = DefaultNoirAdaptivePalette,
  visualState: NanoBananaVisualState =
    rememberNanoBananaVisualState(
      isPlaying = isPlaying,
      staticVisualMode = staticVisualMode,
      reactiveSignal = reactiveSignal,
    ),
  modifier: Modifier = Modifier,
) {
  val styleSeed =
    when (coverStyle) {
      MonolithCoverStyle.ACOUSTIC -> 0.4f
      MonolithCoverStyle.ARCHITECTURAL -> 1.7f
      MonolithCoverStyle.ECLIPSE -> 3.1f
      MonolithCoverStyle.HORIZON -> 4.6f
      MonolithCoverStyle.DEFAULT_FALLBACK -> 2.3f
    }

  val isAnimating = visualState.isAnimationActiveState.value
  val semanticsLabel = if (isAnimating) "dinamico_activo" else "estatico_detenido"

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MonolithBlack)
        .semantics { stateDescription = semanticsLabel }
        .testTag("nano_banana_ambient_layer")
  ) {
    if (assets.hasLocalAssets) {
      LocalDrawableNanoBananaSlot(
        assets = assets,
        visualState = visualState,
        styleSeed = styleSeed,
      )
    } else {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          visualState.renderBackend == NanoBananaRenderBackend.AGSL_RUNTIME_SHADER &&
          visualState.agslShaderHolder != null
      ) {
        AgslNanoBananaSmokeCanvas(
          shaderHolder = visualState.agslShaderHolder,
          visualState = visualState,
          styleSeed = styleSeed,
        )
      } else {
        FallbackGraphicsLayerNanoBananaBackdrop(
          visualState = visualState,
          styleSeed = styleSeed,
        )
      }

      // Malla 3D morfeable (4 formas pre-horneadas) y audiorítmica desacoplada del dial
      PrebakedRibbonWireframeOverlay(
        adaptivePalette = adaptivePalette,
        visualState = visualState,
        reactiveSignal = reactiveSignal,
        styleSeed = styleSeed,
      )
    }
  }
}

private const val RIBBON_BAKE_WIDTH = 360
private const val RIBBON_BAKE_HEIGHT = 640

/**
 * Formas 3D pre-horneadas para la malla de fondo audiorítmica (Zero-GC en tiempo de reproducción).
 */
enum class BackgroundMeshShape(val label: String) {
  OLA("Ola"),
  TUNEL("Túnel"),
  TELA("Tela"),
  ESPIRAL("Espiral"),
}

/**
 * Resultado legible del muestreo de transición entre dos formas 3D de la malla de fondo.
 */
@Immutable
data class MeshMorphSample(
  val currentShape: BackgroundMeshShape,
  val nextShape: BackgroundMeshShape,
  val blend: Float,
)

private const val DEFAULT_MORPH_HOLD_SEC = 8.5f
private const val DEFAULT_MORPH_TRANSITION_SEC = 1.8f

private fun meshShapeIndexForStep(step: Int, seedInt: Int, count: Int): Int {
  val safeCount = count.coerceAtLeast(1)
  return ((step * 73 + seedInt * 31 + 17) and 0x7fffffff) % safeCount
}

/**
 * Índice primitivo de la forma actual (cero asignaciones por frame dentro de `graphicsLayer`).
 */
internal fun resolveMeshMorphCurrentIndex(
  phaseSec: Float,
  styleSeed: Float,
  holdDurationSec: Float = DEFAULT_MORPH_HOLD_SEC,
  transitionDurationSec: Float = DEFAULT_MORPH_TRANSITION_SEC,
): Int {
  val count = BackgroundMeshShape.entries.size
  val period = (holdDurationSec + transitionDurationSec).coerceAtLeast(1f)
  val t = phaseSec.coerceAtLeast(0f)
  val step = (t / period).toInt()
  val seedInt = (styleSeed * 10f).toInt().coerceAtLeast(0)
  return meshShapeIndexForStep(step, seedInt, count)
}

/**
 * Índice primitivo de la siguiente forma, garantizando que siempre sea distinta de la actual.
 */
internal fun resolveMeshMorphNextIndex(
  phaseSec: Float,
  styleSeed: Float,
  holdDurationSec: Float = DEFAULT_MORPH_HOLD_SEC,
  transitionDurationSec: Float = DEFAULT_MORPH_TRANSITION_SEC,
): Int {
  val count = BackgroundMeshShape.entries.size
  val period = (holdDurationSec + transitionDurationSec).coerceAtLeast(1f)
  val t = phaseSec.coerceAtLeast(0f)
  val step = (t / period).toInt()
  val seedInt = (styleSeed * 10f).toInt().coerceAtLeast(0)
  val curIdx = meshShapeIndexForStep(step, seedInt, count)
  var nextIdx = meshShapeIndexForStep(step + 1, seedInt, count)
  if (nextIdx == curIdx && count > 1) {
    val offset = 1 + (((step * 17 + seedInt) and 0x7fffffff) % (count - 1))
    nextIdx = (curIdx + offset) % count
  }
  return nextIdx
}

/**
 * Factor de mezcla smoothstep `0f..1f` entre la forma actual y la siguiente.
 */
internal fun resolveMeshMorphBlend(
  phaseSec: Float,
  holdDurationSec: Float = DEFAULT_MORPH_HOLD_SEC,
  transitionDurationSec: Float = DEFAULT_MORPH_TRANSITION_SEC,
): Float {
  val safeTransition = transitionDurationSec.coerceAtLeast(0.1f)
  val period = (holdDurationSec + safeTransition).coerceAtLeast(1f)
  val t = phaseSec.coerceAtLeast(0f)
  val step = (t / period).toInt()
  val local = t - step * period
  return if (local <= holdDurationSec) {
    0f
  } else {
    val x = ((local - holdDurationSec) / safeTransition).coerceIn(0f, 1f)
    x * x * (3f - 2f * x)
  }
}

/**
 * Muestreo determinista/pseudoaleatorio del morph entre las 4 formas de malla usando únicamente
 * `phaseSec` (sin corrutinas adicionales: se congela automáticamente en pausa/estático/background).
 */
internal fun resolveMeshMorphSample(
  phaseSec: Float,
  styleSeed: Float,
  holdDurationSec: Float = DEFAULT_MORPH_HOLD_SEC,
  transitionDurationSec: Float = DEFAULT_MORPH_TRANSITION_SEC,
): MeshMorphSample {
  val shapes = BackgroundMeshShape.entries
  val curIdx = resolveMeshMorphCurrentIndex(phaseSec, styleSeed, holdDurationSec, transitionDurationSec)
  val nextIdx = resolveMeshMorphNextIndex(phaseSec, styleSeed, holdDurationSec, transitionDurationSec)
  val blend = resolveMeshMorphBlend(phaseSec, holdDurationSec, transitionDurationSec)
  return MeshMorphSample(
    currentShape = shapes[curIdx],
    nextShape = shapes[nextIdx],
    blend = blend,
  )
}

/**
 * Hornea UNA sola vez cualquiera de las 4 geometrías 3D wireframe sobre lienzo transparente.
 * En modo monocromo usa tonos Titanium/Ivory suaves; en modo adaptativo usa los tonos
 * de la portada para activarse únicamente durante la reproducción dinámica.
 */
internal fun bakeMeshShapeBitmap(
  shape: BackgroundMeshShape,
  stops: List<Color>,
  monochrome: Boolean,
  widthPx: Int = RIBBON_BAKE_WIDTH,
  heightPx: Int = RIBBON_BAKE_HEIGHT,
): ImageBitmap? =
  runCatching {
      val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
      val canvas = AndroidCanvas(bitmap)
      val w = widthPx.toFloat()
      val h = heightPx.toFloat()
      val cx = w * 0.50f
      val cy = h * 0.48f
      val pi = PI.toFloat()

      fun boostForHyper3D(color: Color): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] = (hsv[1] * 1.18f).coerceIn(0.68f, 0.96f)
        hsv[2] = (hsv[2] * 1.12f).coerceIn(0.82f, 1.0f)
        return android.graphics.Color.HSVToColor(hsv)
      }

      val gradColors =
        if (monochrome || stops.size < 2) {
          intArrayOf(
            TitaniumAccent.copy(alpha = 0.62f).toArgb(),
            IvoryAccent.copy(alpha = 0.48f).toArgb(),
            TitaniumAccent.copy(alpha = 0.54f).toArgb(),
          )
        } else {
          // Mezcla hiper-dinámica: acentos vibrantes + núcleo marfil cristalino en crestas
          val vivid = stops.map { boostForHyper3D(it) }
          intArrayOf(
            vivid[0],
            vivid.getOrElse(1) { vivid[0] },
            vivid.getOrElse(2) { vivid.last() },
            vivid.last(),
          )
        }

      // 1. Lavado volumétrico 3D de contraluz en el núcleo (profundidad tipo las 3 referencias)
      val coreX = if (shape == BackgroundMeshShape.TUNEL) w * 0.44f else cx
      val coreY = if (shape == BackgroundMeshShape.TUNEL) h * 0.47f else h * 0.46f
      val glowCoreColor =
        if (monochrome || stops.size < 2) {
          TitaniumAccent.copy(alpha = 0.16f).toArgb()
        } else {
          android.graphics.Color.argb(
            115,
            android.graphics.Color.red(gradColors[1]),
            android.graphics.Color.green(gradColors[1]),
            android.graphics.Color.blue(gradColors[1]),
          )
        }
      val glowOuterColor =
        if (monochrome || stops.size < 2) {
          MonolithSurface.copy(alpha = 0.04f).toArgb()
        } else {
          android.graphics.Color.argb(
            42,
            android.graphics.Color.red(gradColors[2]),
            android.graphics.Color.green(gradColors[2]),
            android.graphics.Color.blue(gradColors[2]),
          )
        }
      val underGlowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader =
            RadialGradient(
              coreX,
              coreY,
              maxOf(w, h) * 0.54f,
              intArrayOf(glowCoreColor, glowOuterColor, android.graphics.Color.TRANSPARENT),
              floatArrayOf(0f, 0.48f, 1f),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawRect(0f, 0f, w, h, underGlowPaint)

      // 2. Shader multi-parada para filamentos 3D y halo suave (doble pasada para brillo cáustico)
      val wireShader =
        LinearGradient(0f, 0f, w, h, gradColors, null, Shader.TileMode.CLAMP)

      val glowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
          this.shader = wireShader
        }

      val corePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
          this.shader = wireShader
        }

      val path = AndroidPath()

      fun drawDualPassPath(glowAlpha: Int, coreAlpha: Int, coreWidth: Float) {
        if (!monochrome && glowAlpha > 4) {
          glowPaint.alpha = glowAlpha.coerceIn(4, 150)
          glowPaint.strokeWidth = coreWidth * 3.1f
          canvas.drawPath(path, glowPaint)
        }
        corePaint.alpha = coreAlpha.coerceIn(10, 250)
        corePaint.strokeWidth = coreWidth
        canvas.drawPath(path, corePaint)
      }

      // Helper ligero de rotación 3D + proyección de perspectiva
      val fov = minOf(w, h) * 1.18f
      val camDist = 3.25f

      fun projectX(x: Float, y: Float, z: Float, cosX: Float, sinX: Float, cosY: Float, sinY: Float, ox: Float): Float {
        val x1 = x * cosY + z * sinY
        val z1 = -x * sinY + z * cosY
        val z2 = y * sinX + z1 * cosX
        val scale = fov / (z2 + camDist).coerceAtLeast(0.8f)
        return ox + x1 * scale
      }

      fun projectY(x: Float, y: Float, z: Float, cosX: Float, sinX: Float, cosY: Float, sinY: Float, oy: Float): Float {
        val z1 = -x * sinY + z * cosY
        val y2 = y * cosX - z1 * sinX
        val z2 = y * sinX + z1 * cosX
        val scale = fov / (z2 + camDist).coerceAtLeast(0.8f)
        return oy + y2 * scale
      }

      when (shape) {
        // Referencia 2 (170455): Cinta/ola 3D esculpida tipo Möbius con ~42 contornos paralelos muy cerrados
        BackgroundMeshShape.OLA -> {
          val lines = 42
          val steps = 76
          val cosX = cos(0.32f)
          val sinX = sin(0.32f)
          val cosY = cos(-0.24f)
          val sinY = sin(-0.24f)
          val baseGlow = if (monochrome) 0 else 58
          val baseCore = if (monochrome) 46 else 188

          for (i in 0 until lines) {
            val f = i.toFloat() / (lines - 1)
            val v = f * 2f - 1f
            val edgeFade = 0.25f + 0.75f * sin(f * pi)
            val accentBoost = if (i % 6 == 0) 1.18f else 0.94f
            path.reset()
            for (s in 0..steps) {
              val u = (s.toFloat() / steps) * 2f - 1f
              val twist = u * 2.35f + 0.45f * sin(u * pi * 1.4f)
              val ribbonW = 0.78f + 0.26f * cos(u * pi * 1.6f)
              val localX = v * ribbonW * cos(twist) + sin(u * pi * 1.35f) * 0.56f
              val localY = u * 1.72f + 0.22f * cos(u * pi * 2.0f + v * 1.1f)
              val localZ = v * ribbonW * sin(twist) + cos(u * pi * 1.25f) * 0.48f
              val px = projectX(localX, localY, localZ, cosX, sinX, cosY, sinY, cx)
              val py = projectY(localX, localY, localZ, cosX, sinX, cosY, sinY, cy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * edgeFade).toInt(),
              coreAlpha = (baseCore * edgeFade * accentBoost).toInt(),
              coreWidth = if (i % 6 == 0) 1.45f else 0.92f,
            )
          }
        }

        // Referencia 3 (170500): Embudo hiperbólico / vórtice polar 3D con pellizco descentrado y halo profundo
        BackgroundMeshShape.TUNEL -> {
          val ox = w * 0.44f
          val oy = h * 0.47f
          val rings = 26
          val ringSteps = 72
          val meridians = 28
          val mSteps = 40
          val cosX = cos(0.46f)
          val sinX = sin(0.46f)
          val cosY = cos(-0.28f)
          val sinY = sin(-0.28f)
          val baseGlow = if (monochrome) 0 else 54
          val baseCore = if (monochrome) 44 else 182

          for (r in 0 until rings) {
            val f = r.toFloat() / (rings - 1)
            val rad = 0.08f + f * 1.72f
            val funnelZ = -0.95f / (rad + 0.52f) + 0.35f + 0.18f * f * f
            val fade = 0.30f + 0.70f * sin((0.10f + f * 0.90f) * pi)
            val twist = f * 0.92f
            path.reset()
            for (s in 0..ringSteps) {
              val ang = (s.toFloat() / ringSteps) * pi * 2f + twist
              val warp = 1f + 0.22f * sin(ang * 3f - f * 3.8f) + 0.12f * cos(ang * 2f + f * 2.4f)
              val lx = cos(ang) * rad * warp
              val ly = sin(ang) * rad * (0.94f + 0.16f * cos(ang * 3f + f * 3.1f)) * 1.18f
              val lz = funnelZ + 0.18f * sin(ang * 2f + f * 4.0f)
              val px = projectX(lx, ly, lz, cosX, sinX, cosY, sinY, ox)
              val py = projectY(lx, ly, lz, cosX, sinX, cosY, sinY, oy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * fade).toInt(),
              coreAlpha = (baseCore * fade * if (r % 5 == 0) 1.15f else 0.92f).toInt(),
              coreWidth = if (r % 5 == 0) 1.40f else 0.88f,
            )
          }

          for (m in 0 until meridians) {
            val baseAng = (m.toFloat() / meridians) * pi * 2f
            path.reset()
            for (s in 0..mSteps) {
              val f = s.toFloat() / mSteps
              val rad = 0.08f + f * 1.72f
              val funnelZ = -0.95f / (rad + 0.52f) + 0.35f + 0.18f * f * f
              val ang = baseAng + f * 0.92f
              val warp = 1f + 0.22f * sin(ang * 3f - f * 3.8f) + 0.12f * cos(ang * 2f + f * 2.4f)
              val lx = cos(ang) * rad * warp
              val ly = sin(ang) * rad * (0.94f + 0.16f * cos(ang * 3f + f * 3.1f)) * 1.18f
              val lz = funnelZ + 0.18f * sin(ang * 2f + f * 4.0f)
              val px = projectX(lx, ly, lz, cosX, sinX, cosY, sinY, ox)
              val py = projectY(lx, ly, lz, cosX, sinX, cosY, sinY, oy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * 0.72f).toInt(),
              coreAlpha = (baseCore * 0.80f).toInt(),
              coreWidth = if (m % 4 == 0) 1.18f else 0.78f,
            )
          }
        }

        // Referencia 1 (170452): Red/tela 3D retorcida de celdas cuadradas con pliegues cáusticos superpuestos
        BackgroundMeshShape.TELA -> {
          val uLines = 26
          val vLines = 26
          val steps = 56
          val cosX = cos(0.42f)
          val sinX = sin(0.42f)
          val cosY = cos(-0.36f)
          val sinY = sin(-0.36f)
          val baseGlow = if (monochrome) 0 else 56
          val baseCore = if (monochrome) 42 else 178

          fun evalTelaX(u: Float, v: Float): Float {
            val twist = v * 1.35f + sin(u * 2.1f) * 0.35f
            val rx = u * cos(twist) - sin(v * 2.6f) * 0.32f
            return rx * 1.38f + 0.28f * sin(u * 2.5f - v * 2.2f)
          }

          fun evalTelaY(u: Float, v: Float): Float {
            return v * 1.62f + 0.34f * sin(u * 2.4f + v * 1.6f) * cos(v * 1.2f)
          }

          fun evalTelaZ(u: Float, v: Float): Float {
            val twist = v * 1.35f + sin(u * 2.1f) * 0.35f
            return u * sin(twist) * 0.92f + 0.44f * cos(u * 2.2f - v * 2.7f)
          }

          for (i in 0 until vLines) {
            val v = (i.toFloat() / (vLines - 1)) * 2f - 1f
            val edgeFade = 0.28f + 0.72f * sin((i.toFloat() / (vLines - 1)) * pi)
            path.reset()
            for (s in 0..steps) {
              val u = (s.toFloat() / steps) * 2f - 1f
              val lx = evalTelaX(u, v)
              val ly = evalTelaY(u, v)
              val lz = evalTelaZ(u, v)
              val px = projectX(lx, ly, lz, cosX, sinX, cosY, sinY, cx)
              val py = projectY(lx, ly, lz, cosX, sinX, cosY, sinY, cy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * edgeFade).toInt(),
              coreAlpha = (baseCore * edgeFade * if (i % 5 == 0) 1.18f else 0.92f).toInt(),
              coreWidth = if (i % 5 == 0) 1.32f else 0.85f,
            )
          }

          for (j in 0 until uLines) {
            val u = (j.toFloat() / (uLines - 1)) * 2f - 1f
            val edgeFade = 0.28f + 0.72f * sin((j.toFloat() / (uLines - 1)) * pi)
            path.reset()
            for (s in 0..steps) {
              val v = (s.toFloat() / steps) * 2f - 1f
              val lx = evalTelaX(u, v)
              val ly = evalTelaY(u, v)
              val lz = evalTelaZ(u, v)
              val px = projectX(lx, ly, lz, cosX, sinX, cosY, sinY, cx)
              val py = projectY(lx, ly, lz, cosX, sinX, cosY, sinY, cy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * 0.76f * edgeFade).toInt(),
              coreAlpha = (baseCore * 0.84f * edgeFade).toInt(),
              coreWidth = if (j % 5 == 0) 1.18f else 0.78f,
            )
          }
        }

        // Espiral toroidal 3D en perspectiva con red de anillos y meridianos retorcidos
        BackgroundMeshShape.ESPIRAL -> {
          val rings = 22
          val meridians = 24
          val steps = 64
          val majorR = 0.92f
          val minorR = 0.44f
          val cosX = cos(0.58f)
          val sinX = sin(0.58f)
          val cosY = cos(-0.42f)
          val sinY = sin(-0.42f)
          val baseGlow = if (monochrome) 0 else 56
          val baseCore = if (monochrome) 44 else 184

          for (i in 0 until rings) {
            val u = (i.toFloat() / rings) * pi * 2f
            path.reset()
            for (s in 0..steps) {
              val v = (s.toFloat() / steps) * pi * 2f
              val ripple = 1f + 0.16f * sin(u * 3f + v * 2f)
              val rr = majorR + minorR * ripple * cos(v)
              val lx = rr * cos(u + 0.25f * sin(v))
              val ly = rr * sin(u + 0.25f * sin(v)) * 1.16f
              val lz = minorR * ripple * sin(v) + 0.28f * cos(u * 2f)
              val px = projectX(lx, ly, lz, cosX, sinX, cosY, sinY, cx)
              val py = projectY(lx, ly, lz, cosX, sinX, cosY, sinY, cy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * 0.85f).toInt(),
              coreAlpha = (baseCore * if (i % 4 == 0) 1.12f else 0.88f).toInt(),
              coreWidth = if (i % 4 == 0) 1.32f else 0.84f,
            )
          }

          for (j in 0 until meridians) {
            val v = (j.toFloat() / meridians) * pi * 2f
            path.reset()
            for (s in 0..steps) {
              val u = (s.toFloat() / steps) * pi * 2f
              val ripple = 1f + 0.16f * sin(u * 3f + v * 2f)
              val rr = majorR + minorR * ripple * cos(v)
              val lx = rr * cos(u + 0.25f * sin(v))
              val ly = rr * sin(u + 0.25f * sin(v)) * 1.16f
              val lz = minorR * ripple * sin(v) + 0.28f * cos(u * 2f)
              val px = projectX(lx, ly, lz, cosX, sinX, cosY, sinY, cx)
              val py = projectY(lx, ly, lz, cosX, sinX, cosY, sinY, cy)
              if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawDualPassPath(
              glowAlpha = (baseGlow * 0.65f).toInt(),
              coreAlpha = (baseCore * 0.78f).toInt(),
              coreWidth = if (j % 4 == 0) 1.15f else 0.76f,
            )
          }
        }
      }

      bitmap.asImageBitmap()
    }
    .getOrNull()

/**
 * Hornea UNA sola vez la malla 3D "Ola" de contornos paralelos sobre lienzo transparente.
 */
internal fun bakeRibbonWireframeBitmap(
  stops: List<Color>,
  monochrome: Boolean,
  widthPx: Int = RIBBON_BAKE_WIDTH,
  heightPx: Int = RIBBON_BAKE_HEIGHT,
): ImageBitmap? =
  bakeMeshShapeBitmap(
    shape = BackgroundMeshShape.OLA,
    stops = stops,
    monochrome = monochrome,
    widthPx = widthPx,
    heightPx = heightPx,
  )

private const val HUE_FILTER_TABLE_SIZE = 36
private const val HUE_ROTATION_RANGE_DEG = 90f
private const val DEFAULT_BEATS_PER_COLOR_BAR = 4.0f
private const val BAR_HOLD_FRACTION = 0.75f

private fun harmonicHueOffsetForBar(barIndex: Int, seedInt: Int): Float {
  val idx = ((barIndex + seedInt) and 0x7fffffff) % 4
  return when (idx) {
    0 -> -48f
    1 -> 0f
    2 -> 46f
    else -> 88f
  }
}

/**
 * Calcula la rotación armónica de tono (en grados) sincronizada a compases de BPM.
 * Mantiene el color estable durante el 75% del compás y realiza un fundido smoothstep
 * durante el último beat para evitar efecto estrobo.
 */
internal fun resolveBpmColorRotationDegrees(
  beatCount: Float,
  styleSeed: Float,
  beatsPerColorBar: Float = DEFAULT_BEATS_PER_COLOR_BAR,
): Float {
  val safeBar = beatsPerColorBar.coerceAtLeast(1f)
  val b = beatCount.coerceAtLeast(0f)
  val barFloat = b / safeBar
  val barIndex = floor(barFloat).toInt()
  val localNorm = barFloat - barIndex
  val seedInt = (styleSeed * 10f).toInt().coerceAtLeast(0)

  val curDeg = harmonicHueOffsetForBar(barIndex, seedInt)
  if (localNorm <= BAR_HOLD_FRACTION) return curDeg

  val nextDeg = harmonicHueOffsetForBar(barIndex + 1, seedInt)
  val x = ((localNorm - BAR_HOLD_FRACTION) / (1f - BAR_HOLD_FRACTION)).coerceIn(0f, 1f)
  val smooth = x * x * (3f - 2f * x)
  return curDeg + (nextDeg - curDeg) * smooth
}

/**
 * Índice primitivo dentro de la tabla pre-asignada de `ColorFilter` para Zero-GC por frame.
 */
internal fun resolveBpmHueSlotIndex(
  beatCount: Float,
  styleSeed: Float,
  beatsPerColorBar: Float = DEFAULT_BEATS_PER_COLOR_BAR,
  tableSize: Int = HUE_FILTER_TABLE_SIZE,
): Int {
  val safeSize = tableSize.coerceAtLeast(1)
  val deg = resolveBpmColorRotationDegrees(beatCount, styleSeed, beatsPerColorBar)
  val norm = ((deg + HUE_ROTATION_RANGE_DEG) / (HUE_ROTATION_RANGE_DEG * 2f)).coerceIn(0f, 1f)
  return (norm * (safeSize - 1)).roundToInt().coerceIn(0, safeSize - 1)
}

internal fun resolveBpmHaloPaletteIndex(
  beatCount: Float,
  styleSeed: Float,
  beatsPerColorBar: Float = DEFAULT_BEATS_PER_COLOR_BAR,
): Int {
  val safeBar = beatsPerColorBar.coerceAtLeast(1f)
  val barIndex = floor(beatCount.coerceAtLeast(0f) / safeBar).toInt()
  val seedInt = (styleSeed * 10f).toInt().coerceAtLeast(0)
  return ((barIndex + seedInt) and 0x7fffffff) % 3
}

internal fun resolveBpmBarTransitionBlend(
  beatCount: Float,
  beatsPerColorBar: Float = DEFAULT_BEATS_PER_COLOR_BAR,
): Float {
  val safeBar = beatsPerColorBar.coerceAtLeast(1f)
  val barFloat = beatCount.coerceAtLeast(0f) / safeBar
  val localNorm = barFloat - floor(barFloat)
  if (localNorm <= BAR_HOLD_FRACTION) return 0f
  val x = ((localNorm - BAR_HOLD_FRACTION) / (1f - BAR_HOLD_FRACTION)).coerceIn(0f, 1f)
  return x * x * (3f - 2f * x)
}

/**
 * Pre-construye UNA sola vez una tabla de filtros `ColorMatrix` de rotación de tono
 * preservando luminancia (matriz W3C) para evitar cualquier asignación en tiempo de dibujo.
 */
private fun buildHueRotationColorFilterTable(steps: Int = HUE_FILTER_TABLE_SIZE): List<ColorFilter> {
  val safeSteps = steps.coerceAtLeast(2)
  val list = ArrayList<ColorFilter>(safeSteps)
  for (i in 0 until safeSteps) {
    val norm = i.toFloat() / (safeSteps - 1)
    val deg = -HUE_ROTATION_RANGE_DEG + norm * (HUE_ROTATION_RANGE_DEG * 2f)
    val rad = deg * (PI.toFloat() / 180f)
    val c = cos(rad)
    val s = sin(rad)
    val matrix =
      ColorMatrix(
        floatArrayOf(
          0.213f + c * 0.787f - s * 0.213f,
          0.715f - c * 0.715f - s * 0.715f,
          0.072f - c * 0.072f + s * 0.928f,
          0f,
          0f,
          0.213f - c * 0.213f + s * 0.143f,
          0.715f + c * 0.285f + s * 0.140f,
          0.072f - c * 0.072f - s * 0.283f,
          0f,
          0f,
          0.213f - c * 0.213f - s * 0.787f,
          0.715f - c * 0.715f + s * 0.715f,
          0.072f + c * 0.928f + s * 0.072f,
          0f,
          0f,
          0f,
          0f,
          0f,
          1f,
          0f,
        )
      )
    list.add(ColorFilter.colorMatrix(matrix))
  }
  return list
}

@Composable
private fun PrebakedRibbonWireframeOverlay(
  adaptivePalette: AdaptiveTrackPalette,
  visualState: NanoBananaVisualState,
  reactiveSignal: AudioReactiveSignal?,
  styleSeed: Float,
) {
  val monoBitmap = remember { bakeMeshShapeBitmap(BackgroundMeshShape.OLA, emptyList(), monochrome = true) }
  val colorBitmaps =
    remember(adaptivePalette.cacheKey) {
      BackgroundMeshShape.entries.map { shape ->
        bakeMeshShapeBitmap(shape, adaptivePalette.stops, monochrome = false)
      }
    }
  val hueFilters = remember { buildHueRotationColorFilterTable() }

  // 1 solo halo radial (reduce overdraw frente a 3 halos apilados a pantalla completa)
  val singleHaloBrush =
    remember(adaptivePalette.cacheKey) {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to adaptivePalette.secondary.copy(alpha = 0.28f),
            0.46f to adaptivePalette.primary.copy(alpha = 0.12f),
            0.82f to GeminiBlueLight.copy(alpha = 0.04f),
            1.0f to Color.Transparent,
          )
      )
    }

  val amoledVignetteBrush =
    remember {
      Brush.verticalGradient(
        colorStops =
          arrayOf(
            0.0f to MonolithBlack.copy(alpha = 0.72f),
            0.22f to Color.Transparent,
            0.66f to Color.Transparent,
            0.88f to MonolithBlack.copy(alpha = 0.80f),
            1.0f to MonolithBlack.copy(alpha = 0.94f),
          )
      )
    }

  Box(modifier = Modifier.fillMaxSize().testTag("hifi_ribbon_wireframe_layer")) {
    // 1 solo halo ambiental reactivo al beat detrás del dial
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            val beat = reactiveSignal?.beatPulseState?.value ?: (e * e)
            alpha = (p * (0.36f + 0.42f * e + 0.22f * beat)).coerceIn(0f, 1f)
            val s = 0.95f + (0.13f * e + 0.08f * beat) * p
            scaleX = s
            scaleY = s
          }
          .background(singleHaloBrush)
    )

    // Capa monocroma Titanium serena cuando está pausado o en modo ahorro estático
    if (monoBitmap != null) {
      Image(
        bitmap = monoBitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            val scale = 1.06f + 0.032f * p * e
            scaleX = scale
            scaleY = scale
            translationX = sin(t * 0.28f + styleSeed) * size.width * 0.020f * p
            translationY = cos(t * 0.21f + styleSeed) * size.height * 0.015f * p
            alpha = (0.78f * (1f - p * 0.82f)).coerceIn(0.0f, 0.78f)
          },
      )
    }

    // 1 único Canvas GPU (en vez de 4 capas con perspectiva offscreen): solo dibuja la forma activa y,
    // durante los 1.8 s de transición, la entrante. Fluido a 60/120 fps.
    Canvas(
      modifier =
        Modifier.fillMaxSize().graphicsLayer {
          val t = visualState.phaseSecState.value
          val p = visualState.presenceState.value
          val e = visualState.energyState.value
          val beat = reactiveSignal?.beatPulseState?.value ?: (e * e)
          val stereo = reactiveSignal?.stereoSpreadState?.value ?: 0f

          val dynamicAlpha = (p * (0.48f + 0.34f * e + 0.18f * beat)).coerceIn(0f, 1.0f)
          alpha = dynamicAlpha
          if (dynamicAlpha > 0.001f) {
            val scale = (1.06f + (0.072f * e + 0.046f * beat) * p).coerceAtLeast(1.02f)
            scaleX = scale
            scaleY = scale
            rotationZ = (sin(t * 0.24f + styleSeed) * 5.2f + stereo * 3.8f + beat * 1.1f) * p
            translationX = (sin(t * 0.31f + styleSeed) * size.width * 0.026f + stereo * size.width * 0.024f) * p
            translationY = (cos(t * 0.23f + styleSeed) * size.height * 0.018f - (e * 0.012f + beat * 0.010f) * size.height) * p
          }
        }
    ) {
      val p = visualState.presenceState.value
      if (p <= 0.001f) return@Canvas

      val canvasW = size.width
      val canvasH = size.height
      if (canvasW <= 0f || canvasH <= 0f) return@Canvas

      val t = visualState.phaseSecState.value
      val curIdx = resolveMeshMorphCurrentIndex(t, styleSeed)
      val nextIdx = resolveMeshMorphNextIndex(t, styleSeed)
      val blend = resolveMeshMorphBlend(t)
      val beatCount = reactiveSignal?.beatCountState?.value ?: (t * (118f / 60f))
      val activeFilter = hueFilters[resolveBpmHueSlotIndex(beatCount, styleSeed)]

      val curBmp = colorBitmaps.getOrNull(curIdx)
      if (curBmp != null) {
        val bmpW = curBmp.width.toFloat()
        val bmpH = curBmp.height.toFloat()
        val cropScale = maxOf(canvasW / bmpW, canvasH / bmpH)
        val dstW = (bmpW * cropScale).roundToInt()
        val dstH = (bmpH * cropScale).roundToInt()
        val dstX = ((canvasW - dstW) * 0.5f).roundToInt()
        val dstY = ((canvasH - dstH) * 0.5f).roundToInt()
        drawImage(
          image = curBmp,
          dstOffset = IntOffset(dstX, dstY),
          dstSize = IntSize(dstW, dstH),
          alpha = (1f - blend).coerceIn(0f, 1f),
          colorFilter = activeFilter,
        )
      }

      if (blend > 0.001f && nextIdx != curIdx) {
        val nextBmp = colorBitmaps.getOrNull(nextIdx)
        if (nextBmp != null) {
          val bmpW = nextBmp.width.toFloat()
          val bmpH = nextBmp.height.toFloat()
          val cropScale = maxOf(canvasW / bmpW, canvasH / bmpH)
          val dstW = (bmpW * cropScale).roundToInt()
          val dstH = (bmpH * cropScale).roundToInt()
          val dstX = ((canvasW - dstW) * 0.5f).roundToInt()
          val dstY = ((canvasH - dstH) * 0.5f).roundToInt()
          drawImage(
            image = nextBmp,
            dstOffset = IntOffset(dstX, dstY),
            dstSize = IntSize(dstW, dstH),
            alpha = blend.coerceIn(0f, 1f),
            colorFilter = activeFilter,
          )
        }
      }
    }

    // Viñeta AMOLED #000000 para máxima legibilidad en barra superior, centro y transporte
    Box(modifier = Modifier.fillMaxSize().background(amoledVignetteBrush))
  }
}

/**
 * Fondo decorativo estático (0 corrutinas, 0 frames de animación) que reutiliza la malla
 * 3D "Ola" pre-renderizada para unificar la identidad visual en Biblioteca, DSP y Viernes.
 */
@Composable
fun HiFiAmbientRibbonBackdrop(
  modifier: Modifier = Modifier,
  alpha: Float = 0.26f,
  accentColor: Color = GeminiBlue,
) {
  val ribbonBitmap =
    remember(accentColor) {
      bakeRibbonWireframeBitmap(
        stops =
          listOf(
            accentColor.copy(alpha = 0.65f),
            GeminiBlueLight.copy(alpha = 0.42f),
            TitaniumAccent.copy(alpha = 0.30f),
            accentColor.copy(alpha = 0.18f),
          ),
        monochrome = false,
      )
    }

  val fadeMask =
    remember {
      Brush.verticalGradient(
        colorStops =
          arrayOf(
            0.0f to MonolithBlack.copy(alpha = 0.25f),
            0.35f to Color.Transparent,
            0.72f to MonolithBlack.copy(alpha = 0.85f),
            1.0f to MonolithBlack,
          )
      )
    }

  Box(modifier = modifier.fillMaxSize()) {
    if (ribbonBitmap != null) {
      Image(
        bitmap = ribbonBitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            this.alpha = alpha.coerceIn(0f, 1f)
            scaleX = 1.08f
            scaleY = 1.08f
          },
      )
    }
    Box(modifier = Modifier.fillMaxSize().background(fadeMask))
  }
}

/**
 * Slot limpio para assets drawables locales reemplazables, animado exclusivamente vía `graphicsLayer`.
 */
@Composable
private fun LocalDrawableNanoBananaSlot(
  assets: NanoBananaAmbientAssets,
  visualState: NanoBananaVisualState,
  styleSeed: Float,
) {
  // Viñeta estática pre-asignada para fundir bordes e inferior a #000000
  val bottomVignetteBrush =
    remember {
      Brush.verticalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.52f to MonolithBlack.copy(alpha = 0.42f),
            0.84f to MonolithBlack,
            1.0f to MonolithBlack,
          )
      )
    }

  assets.smokeLayerResId?.let { resId ->
    Image(
      painter = painterResource(id = resId),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            val scale = 1.04f + 0.045f * p * (0.5f + 0.5f * sin(t * 0.35f + styleSeed)) + 0.025f * p * e
            scaleX = scale
            scaleY = scale
            translationX = sin(t * 0.24f + styleSeed) * size.width * 0.028f * p
            translationY = cos(t * 0.19f + styleSeed) * size.height * 0.018f * p
            alpha = (0.34f + 0.18f * p * (0.4f + 0.6f * e)).coerceIn(0.24f, 0.54f)
          }
          .testTag("nano_banana_local_smoke_drawable"),
    )
  }

  assets.lightDepthLayerResId?.let { resId ->
    Image(
      painter = painterResource(id = resId),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            val scale = 1.02f + 0.035f * p * cos(t * 0.29f + styleSeed)
            scaleX = scale
            scaleY = scale
            rotationZ = sin(t * 0.15f + styleSeed) * 2.5f * p
            alpha = (0.14f + 0.12f * p * (0.35f + 0.65f * e)).coerceIn(0.10f, 0.28f)
          }
          .testTag("nano_banana_local_light_drawable"),
    )
  }

  Box(modifier = Modifier.fillMaxSize().background(bottomVignetteBrush))
}

/**
 * Render GPU en API 33+ (Android 13 Tiramisu+) usando `RuntimeShader` AGSL con cero asignaciones
 * por frame (`RuntimeShader` y `android.graphics.Paint` pre-asignados en `remember`).
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslNanoBananaSmokeCanvas(
  shaderHolder: NanoBananaAgslHolder,
  visualState: NanoBananaVisualState,
  styleSeed: Float,
) {
  Canvas(modifier = Modifier.fillMaxSize().testTag("nano_banana_agsl_canvas")) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas

    // Lectura en fase de dibujo: cero recomposiciones y cero asignaciones de objetos
    val time = visualState.phaseSecState.value
    val energy = visualState.energyState.value
    val presence = visualState.presenceState.value

    shaderHolder.updateUniforms(
      width = w,
      height = h,
      timeSec = time,
      energy = energy,
      presence = presence,
      styleSeed = styleSeed,
    )
    drawIntoCanvas { canvas ->
      canvas.nativeCanvas.drawRect(0f, 0f, w, h, shaderHolder.paint)
    }
  }
}

/**
 * Fallback fluido para API 24..32 (y entornos sin aceleración AGSL):
 * Todas las brochas (`Brush`) se pre-asignan una sola vez en `remember` y la animación
 * corre exclusivamente mediante transformaciones hardware en `Modifier.graphicsLayer`.
 */
@Composable
private fun FallbackGraphicsLayerNanoBananaBackdrop(
  visualState: NanoBananaVisualState,
  styleSeed: Float,
) {
  val deepSmokeBrush =
    remember {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to MonolithSurfaceActive.copy(alpha = 0.85f),
            0.42f to MonolithSurface.copy(alpha = 0.56f),
            0.76f to MonolithCanvas.copy(alpha = 0.24f),
            1.0f to Color.Transparent,
          )
      )
    }

  val titaniumRimBrush =
    remember {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to TitaniumAccent.copy(alpha = 0.14f),
            0.38f to TitaniumAccent.copy(alpha = 0.06f),
            0.72f to MonolithSurface.copy(alpha = 0.03f),
            1.0f to Color.Transparent,
          )
      )
    }

  val ivorySpecularBrush =
    remember {
      Brush.linearGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.36f to IvoryAccent.copy(alpha = 0.055f),
            0.52f to TitaniumAccent.copy(alpha = 0.045f),
            0.74f to Color.Transparent,
            1.0f to Color.Transparent,
          )
      )
    }

  // Micro-tinte RoseQuartz estrictamente acotado <= 2% (alpha final <= 0.02f)
  val roseQuartzMicroVeilBrush =
    remember {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to RoseQuartz,
            0.52f to RoseQuartz.copy(alpha = 0.45f),
            1.0f to Color.Transparent,
          )
      )
    }

  val oledBlackVignetteBrush =
    remember {
      Brush.verticalGradient(
        colorStops =
          arrayOf(
            0.0f to Color.Transparent,
            0.48f to MonolithBlack.copy(alpha = 0.35f),
            0.78f to MonolithBlack,
            1.0f to MonolithBlack,
          )
      )
    }

  Box(modifier = Modifier.fillMaxSize().testTag("nano_banana_fallback_canvas")) {
    // Capa 1: Volumen base de humo grafito/obsidiana
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            val breathe = 0.5f + 0.5f * sin(t * 0.42f + styleSeed)
            scaleX = 1.24f + 0.10f * p * breathe + 0.05f * p * e
            scaleY = 0.86f + 0.08f * p * (0.5f + 0.5f * cos(t * 0.31f + styleSeed))
            translationX = sin(t * 0.27f + styleSeed) * size.width * 0.065f * p
            translationY = -size.height * 0.16f + cos(t * 0.21f + styleSeed) * size.height * 0.035f * p
            rotationZ = sin(t * 0.16f + styleSeed) * 6.5f * p
            alpha = (0.48f + 0.24f * p * (0.45f + 0.55f * e)).coerceIn(0.36f, 0.78f)
          }
          .background(deepSmokeBrush)
    )

    // Capa 2: Iluminación rasante en plata titanio (#C4CCD6)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            scaleX = 1.06f + 0.12f * p * (0.5f + 0.5f * cos(t * 0.37f + styleSeed)) + 0.06f * p * e
            scaleY = 0.78f + 0.09f * p * (0.5f + 0.5f * sin(t * 0.29f + styleSeed))
            translationX = -sin(t * 0.23f + styleSeed * 0.7f) * size.width * 0.075f * p
            translationY = -size.height * 0.22f + sin(t * 0.18f + styleSeed) * size.height * 0.028f * p
            rotationZ = -cos(t * 0.14f + styleSeed) * 8f * p
            alpha = (0.55f + 0.35f * p * (0.40f + 0.60f * e)).coerceIn(0.45f, 0.92f)
          }
          .background(titaniumRimBrush)
    )

    // Capa 3: Filo especular arquitectónico muy sutil en blanco marfil (#F5F5F7)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            scaleX = 1.32f
            scaleY = 0.92f
            translationX = cos(t * 0.20f + styleSeed) * size.width * 0.05f * p
            translationY = -size.height * 0.14f
            rotationZ = -18f + sin(t * 0.15f + styleSeed) * 5.5f * p
            alpha = (0.34f + 0.42f * p * (0.35f + 0.65f * e)).coerceIn(0.25f, 0.78f)
          }
          .background(ivorySpecularBrush)
    )

    // Capa 4: Micro-tinte RoseQuartz (#ECA8BA) estrictamente <= 2%
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            val t = visualState.phaseSecState.value
            val p = visualState.presenceState.value
            val e = visualState.energyState.value
            scaleX = 0.92f + 0.08f * p * (0.5f + 0.5f * sin(t * 0.33f + styleSeed))
            scaleY = 0.74f + 0.06f * p * (0.5f + 0.5f * cos(t * 0.28f + styleSeed))
            translationX = sin(t * 0.19f + styleSeed) * size.width * 0.045f * p
            translationY = -size.height * 0.18f
            alpha = (0.009f + 0.011f * p * (0.4f + 0.6f * e)).coerceIn(0f, 0.02f)
          }
          .background(roseQuartzMicroVeilBrush)
    )

    // Fundido estático a negro OLED absoluto (#000000) en la mitad inferior
    Box(modifier = Modifier.fillMaxSize().background(oledBlackVignetteBrush))
  }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class NanoBananaAgslHolder(
  private val shader: RuntimeShader,
  val paint: Paint,
) {
  fun updateUniforms(
    width: Float,
    height: Float,
    timeSec: Float,
    energy: Float,
    presence: Float,
    styleSeed: Float,
  ) {
    shader.setFloatUniform("uResolution", width, height)
    shader.setFloatUniform("uTime", timeSec)
    shader.setFloatUniform("uEnergy", energy)
    shader.setFloatUniform("uPresence", presence)
    shader.setFloatUniform("uStyleSeed", styleSeed)
    paint.shader = shader
  }
}

private fun createNanoBananaShaderHolderOrNull(): NanoBananaAgslHolder? {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
  return createAgslHolderApi33()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createAgslHolderApi33(): NanoBananaAgslHolder? =
  runCatching {
      val shader = RuntimeShader(NANO_BANANA_VOLUMETRIC_AGSL)
      // Verificación rápida de uniforms antes de declarar soporte activo (protege entornos Robolectric)
      shader.setFloatUniform("uResolution", 1f, 1f)
      shader.setFloatUniform("uTime", 0f)
      shader.setFloatUniform("uEnergy", 0f)
      shader.setFloatUniform("uPresence", 0f)
      shader.setFloatUniform("uStyleSeed", 0f)
      val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
      NanoBananaAgslHolder(shader = shader, paint = paint)
    }
    .getOrNull()

/**
 * Shader AGSL (Android 13+ / API 33) de iluminación y humo 3D volumétrico estilo Nano Banana:
 * Lienzo negro absoluto `#000000`, volúmenes sutiles en MonolithSurface/MonolithSurfaceActive,
 * aristas rasantes en TitaniumAccent/IvoryAccent y micro-tinte RoseQuartz estrictamente <= 2%.
 */
internal const val NANO_BANANA_VOLUMETRIC_AGSL: String =
  """
  uniform float2 uResolution;
  uniform float uTime;
  uniform float uEnergy;
  uniform float uPresence;
  uniform float uStyleSeed;

  float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
  }

  float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
  }

  float fbmSmoke(float2 p) {
    float v = 0.0;
    float amp = 0.52;
    for (int i = 0; i < 3; i++) {
      v += amp * valueNoise(p);
      p = float2(p.x * 1.62 - p.y * 1.18, p.x * 1.18 + p.y * 1.62) + float2(1.7, 3.1);
      amp *= 0.5;
    }
    return v;
  }

  half4 main(float2 fragCoord) {
    float2 res = max(uResolution, float2(1.0, 1.0));
    float2 uv = fragCoord / res;
    float aspect = res.x / res.y;
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.38);

    float t = uTime * 0.16;
    float2 drift = float2(sin(t * 0.7 + uStyleSeed) * 0.28, -t * 0.45);
    float2 q = p * 2.15 + drift;

    float warpX = fbmSmoke(q + float2(uStyleSeed, 1.3));
    float warpY = fbmSmoke(q + float2(4.2, -uStyleSeed) + float2(cos(t * 0.5) * 0.25, sin(t * 0.4) * 0.25));
    float2 warped = q + float2(warpX - 0.5, warpY - 0.5) * (0.65 + 0.35 * uPresence);

    float density = fbmSmoke(warped);
    float densityOffset = fbmSmoke(warped + float2(0.08, -0.09));
    float rimLight = clamp((density - densityOffset) * 3.4, 0.0, 1.0);

    float dist = length(float2(p.x * 0.92, p.y * 1.18));
    float radialMask = smoothstep(0.95, 0.08, dist);
    float bottomFade = smoothstep(0.86, 0.14, uv.y);
    float studioMask = radialMask * bottomFade;

    float activity = uPresence * (0.45 + 0.55 * uEnergy);
    float smokeField = smoothstep(0.26, 0.84, density) * studioMask;

    float3 surfaceDeep = float3(0.0431, 0.0510, 0.0706);      // MonolithSurface #0B0D12
    float3 surfaceElevated = float3(0.0824, 0.0902, 0.1137);  // MonolithSurfaceActive #15171D
    float3 titanium = float3(0.7686, 0.8000, 0.8392);         // TitaniumAccent #C4CCD6
    float3 ivory = float3(0.9608, 0.9608, 0.9686);            // IvoryAccent #F5F5F7
    float3 roseQuartz = float3(0.9255, 0.6588, 0.7294);       // RoseQuartz #ECA8BA (<= 2% max)

    float3 col = float3(0.0);
    col += mix(surfaceDeep, surfaceElevated, smokeField) * smokeField * (0.46 + 0.36 * activity);
    col += titanium * (rimLight * smokeField * (0.045 + 0.065 * activity));
    col += ivory * (pow(rimLight, 2.4) * smokeField * (0.015 + 0.025 * activity));

    float roseWeight = clamp(smokeField * rimLight * (0.010 + 0.010 * activity), 0.0, 0.02);
    col += roseQuartz * roseWeight;

    col = clamp(col, float3(0.0), float3(1.0));
    return half4(half3(col), 1.0);
  }
  """

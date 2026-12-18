package com.example.ui.components

import android.graphics.Paint
import android.graphics.RuntimeShader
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.VisualRenderMode
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.MonolithBlack
import com.example.ui.theme.MonolithCanvas
import com.example.ui.theme.MonolithSurface
import com.example.ui.theme.MonolithSurfaceActive
import com.example.ui.theme.RoseQuartz
import com.example.ui.theme.TitaniumAccent
import kotlin.math.cos
import kotlin.math.exp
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
        val resumeRiseTau = 0.32f // Reanudación orgánica suave al volver a foreground/play
        val energySmoothTau = 0.14f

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
              val eCoeff = 1f - exp(-dt / energySmoothTau)
              val nextEnergy = energy.floatValue + (targetEnergy - energy.floatValue) * eCoeff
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
    } else if (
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

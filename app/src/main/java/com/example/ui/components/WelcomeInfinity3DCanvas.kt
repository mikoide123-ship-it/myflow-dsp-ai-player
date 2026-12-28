package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.GeminiBlueLight
import com.example.ui.theme.IvoryAccent
import com.example.ui.theme.TitaniumAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

internal const val INFINITY_CURVE_SAMPLES = 240
private const val INFINITY_BAKE_WIDTH = 640
private const val INFINITY_BAKE_HEIGHT = 400
private const val PARTICLE_COUNT = 24

// Tonos sutiles de Google para los pulsos tipo circuito corriendo dentro del cristal
private val GoogleCircuitBlue = Color(0xFF4285F4)
private val GoogleCircuitRed = Color(0xFFEA4335)
private val GoogleCircuitYellow = Color(0xFFFBBC05)
private val GoogleCircuitGreen = Color(0xFF34A853)

/**
 * Tabla paramétrica precalculada (Zero-GC) de la lemniscata de Bernoulli inclinada (-12°)
 * con normales unitarias en cada muestra para evitar trigonometría por frame.
 */
internal class InfinityCurveLut(val sampleCount: Int = INFINITY_CURVE_SAMPLES) {
  val xNorm = FloatArray(sampleCount)
  val yNorm = FloatArray(sampleCount)
  val nx = FloatArray(sampleCount)
  val ny = FloatArray(sampleCount)

  init {
    val tiltRad = Math.toRadians(-12.0)
    val cosT = cos(tiltRad).toFloat()
    val sinT = sin(tiltRad).toFloat()
    val twoPi = (2.0 * PI).toFloat()

    // 1. Puntos normalizados en [-1, 1] x [-0.55, 0.55] aprox.
    for (i in 0 until sampleCount) {
      val t = (i.toFloat() / sampleCount) * twoPi
      val sinV = sin(t)
      val cosV = cos(t)
      val denom = 1f + sinV * sinV
      val rawX = (cosV / denom) * 0.92f
      val rawY = (sinV * cosV / denom) * 0.98f
      // Rotación elegante de -12° para sensación dinámica 3D
      xNorm[i] = rawX * cosT - rawY * sinT
      yNorm[i] = rawX * sinT + rawY * cosT
    }

    // 2. Normales unitarias suaves (diferencias centrales)
    for (i in 0 until sampleCount) {
      val prev = (i - 1 + sampleCount) % sampleCount
      val next = (i + 1) % sampleCount
      val tx = xNorm[next] - xNorm[prev]
      val ty = yNorm[next] - yNorm[prev]
      val len = hypot(tx, ty).coerceAtLeast(1e-5f)
      nx[i] = -ty / len
      ny[i] = tx / len
    }
  }
}

private val SharedInfinityLut by lazy { InfinityCurveLut(INFINITY_CURVE_SAMPLES) }

/**
 * Hornea UNA sola vez el infinito 3D de cristal Azul Gemini / Titanio con profundidad real
 * (dos pasadas over-under + sombra de oclusión en el cruce central + reflejo especular de pared
 * de vidrio y sutil refracción cian/índigo). Seguro en API 24..36 y Robolectric.
 */
internal fun bakeGlassInfinityBitmap(
  widthPx: Int = INFINITY_BAKE_WIDTH,
  heightPx: Int = INFINITY_BAKE_HEIGHT,
  lut: InfinityCurveLut = SharedInfinityLut,
): ImageBitmap? =
  runCatching {
      val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
      val canvas = AndroidCanvas(bitmap)
      val w = widthPx.toFloat()
      val h = heightPx.toFloat()
      val cx = w * 0.5f
      val cy = h * 0.5f
      val scaleX = w * 0.42f
      val scaleY = h * 0.52f
      val tubeW = w * 0.068f

      val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
        }

      fun buildSegmentPath(
        startIdx: Int,
        endIdx: Int,
        normalOffsetPx: Float,
        target: AndroidPath,
      ) {
        target.reset()
        val steps = (endIdx - startIdx)
        for (s in 0..steps) {
          val idx = ((startIdx + s) % lut.sampleCount + lut.sampleCount) % lut.sampleCount
          val px = cx + lut.xNorm[idx] * scaleX + lut.nx[idx] * normalOffsetPx
          val py = cy + lut.yNorm[idx] * scaleY + lut.ny[idx] * normalOffsetPx
          if (s == 0) target.moveTo(px, py) else target.lineTo(px, py)
        }
      }

      val glowShader =
        LinearGradient(
          cx - scaleX,
          cy - scaleY * 0.5f,
          cx + scaleX,
          cy + scaleY * 0.5f,
          intArrayOf(
            GeminiBlue.copy(alpha = 0.22f).toArgb(),
            Color(0xFF7DD3FC).copy(alpha = 0.16f).toArgb(),
            Color(0xFF6366F1).copy(alpha = 0.18f).toArgb(),
            GeminiBlueLight.copy(alpha = 0.22f).toArgb(),
          ),
          null,
          Shader.TileMode.CLAMP,
        )

      val coreDarkShader =
        LinearGradient(
          0f,
          cy - scaleY * 0.6f,
          w,
          cy + scaleY * 0.6f,
          intArrayOf(
            Color(0xFF0A1528).toArgb(),
            Color(0xFF172E54).toArgb(),
            Color(0xFF0B1830).toArgb(),
          ),
          null,
          Shader.TileMode.CLAMP,
        )

      val glassBodyShader =
        LinearGradient(
          cx - scaleX,
          cy - scaleY * 0.55f,
          cx + scaleX,
          cy + scaleY * 0.55f,
          intArrayOf(
            GeminiBlue.copy(alpha = 0.56f).toArgb(),
            TitaniumAccent.copy(alpha = 0.68f).toArgb(),
            Color(0xFF7DD3FC).copy(alpha = 0.62f).toArgb(),
            GeminiBlueLight.copy(alpha = 0.70f).toArgb(),
            Color(0xFF7C8CF8).copy(alpha = 0.48f).toArgb(),
          ),
          null,
          Shader.TileMode.CLAMP,
        )

      val upperRimShader =
        LinearGradient(
          cx - scaleX,
          cy - scaleY * 0.6f,
          cx + scaleX,
          cy + scaleY * 0.4f,
          intArrayOf(
            IvoryAccent.copy(alpha = 0.85f).toArgb(),
            GeminiBlueLight.copy(alpha = 0.72f).toArgb(),
            Color(0xFFBAE6FD).copy(alpha = 0.78f).toArgb(),
            TitaniumAccent.copy(alpha = 0.86f).toArgb(),
          ),
          null,
          Shader.TileMode.CLAMP,
        )

      val lowerRefractShader =
        LinearGradient(
          cx - scaleX,
          cy + scaleY * 0.4f,
          cx + scaleX,
          cy - scaleY * 0.4f,
          intArrayOf(
            GeminiBlue.copy(alpha = 0.62f).toArgb(),
            Color(0xFF818CF8).copy(alpha = 0.34f).toArgb(),
            Color(0xFF38BDF8).copy(alpha = 0.58f).toArgb(),
          ),
          null,
          Shader.TileMode.CLAMP,
        )

      val path = AndroidPath()

      fun drawGlassRibbonSpan(startIdx: Int, endIdx: Int, isFrontPass: Boolean) {
        // Capa 1: halo exterior en Azul Gemini
        buildSegmentPath(startIdx, endIdx, 0f, path)
        paint.shader = glowShader
        paint.strokeWidth = tubeW * 1.95f
        paint.alpha = if (isFrontPass) 150 else 105
        canvas.drawPath(path, paint)

        // Capa 2: cuerpo profundo de cristal zafiro oscuro
        paint.shader = coreDarkShader
        paint.strokeWidth = tubeW * 1.04f
        paint.alpha = if (isFrontPass) 242 else 210
        canvas.drawPath(path, paint)

        // Capa 3: cuerpo translúcido titanio / Azul Gemini / cian hielo
        paint.shader = glassBodyShader
        paint.strokeWidth = tubeW * 0.86f
        paint.alpha = if (isFrontPass) 168 else 118
        canvas.drawPath(path, paint)

        // Capa 4: canal oscuro interior para que los circuitos Google resalten dentro
        paint.shader = null
        paint.color = Color(0xFF060B14).copy(alpha = 0.64f).toArgb()
        paint.strokeWidth = tubeW * 0.46f
        canvas.drawPath(path, paint)

        // Capa 5: filo especular superior (grosor real de pared de vidrio)
        buildSegmentPath(startIdx, endIdx, -tubeW * 0.34f, path)
        paint.shader = upperRimShader
        paint.strokeWidth = tubeW * 0.14f
        paint.alpha = if (isFrontPass) 235 else 155
        canvas.drawPath(path, paint)

        // Capa 6: reflejo secundario más fino de lente
        buildSegmentPath(startIdx, endIdx, -tubeW * 0.22f, path)
        paint.shader = null
        paint.color = IvoryAccent.copy(alpha = if (isFrontPass) 0.50f else 0.28f).toArgb()
        paint.strokeWidth = tubeW * 0.055f
        canvas.drawPath(path, paint)

        // Capa 7: refracción inferior (Azul Gemini + leve guiño índigo)
        buildSegmentPath(startIdx, endIdx, tubeW * 0.34f, path)
        paint.shader = lowerRefractShader
        paint.strokeWidth = tubeW * 0.13f
        paint.alpha = if (isFrontPass) 210 else 135
        canvas.drawPath(path, paint)
      }

      // Cruce real en 3D:
      // La lemniscata cruza el centro en i = N/4 (brazo trasero) e i = 3N/4 (brazo delantero).
      val n = lut.sampleCount
      val backStart = n / 8
      val backEnd = (n * 3) / 8 + 8
      val frontStart = (n * 5) / 8
      val frontEnd = (n * 7) / 8 + 8

      // Primero el anillo completo suave como base trasera
      drawGlassRibbonSpan(0, n, isFrontPass = false)

      // Sombra de oclusión ambiental en el cruce central (separa ambos brazos en Z)
      val occlusionPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader =
            RadialGradient(
              cx,
              cy,
              tubeW * 1.45f,
              intArrayOf(Color(0xCC000000).toArgb(), Color.Transparent.toArgb()),
              floatArrayOf(0.0f, 1.0f),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawCircle(cx, cy, tubeW * 1.45f, occlusionPaint)

      // Luego redibujamos el tramo delantero y sus curvas vecinas en primer plano
      drawGlassRibbonSpan(backEnd, frontStart, isFrontPass = true)
      drawGlassRibbonSpan(frontStart, frontEnd, isFrontPass = true)
      drawGlassRibbonSpan(frontEnd, n + backStart, isFrontPass = true)

      // Micro-destellos internos atrapados en el cristal (estáticos y elegantes)
      val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
      for (k in 0 until 26) {
        val idx = (k * 9 + 7) % n
        val lane = ((k % 5) - 2) * (tubeW * 0.14f)
        val sx = cx + lut.xNorm[idx] * scaleX + lut.nx[idx] * lane
        val sy = cy + lut.yNorm[idx] * scaleY + lut.ny[idx] * lane
        sparklePaint.color =
          (if (k % 3 == 0) IvoryAccent else GeminiBlueLight)
            .copy(alpha = 0.25f + (k % 4) * 0.12f)
            .toArgb()
        canvas.drawCircle(sx, sy, 1.0f + (k % 3) * 0.6f, sparklePaint)
      }

      bitmap.asImageBitmap()
    }
    .getOrNull()

/**
 * Escucha de forma segura el sensor de rotación/gravedad del teléfono para aportar paralaje 3D
 * sutil al infinito de cristal. Libera recursos inmediatamente en `onDispose` y degrada a
 * `Offset.Zero` en modo estático, background o Robolectric.
 */
@Composable
fun rememberWelcome3DTilt(enabled: Boolean): State<Offset> {
  val context = LocalContext.current
  val tiltState = remember { mutableStateOf(Offset.Zero) }

  DisposableEffect(context, enabled) {
    if (!enabled) {
      tiltState.value = Offset.Zero
      return@DisposableEffect onDispose {}
    }

    val sensorManager =
      runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
        .getOrNull()
    val sensor =
      sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)

    if (sensorManager == null || sensor == null) {
      tiltState.value = Offset.Zero
      return@DisposableEffect onDispose {}
    }

    val rotationMatrix = FloatArray(9)
    val orientation = FloatArray(3)
    var smoothX = 0f
    var smoothY = 0f

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          val targetX: Float
          val targetY: Float
          if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientation)
            targetX = (orientation[2] / 0.65f).coerceIn(-1f, 1f)
            targetY = ((orientation[1] + 0.55f) / 0.65f).coerceIn(-1f, 1f)
          } else {
            val gx = event.values.getOrElse(0) { 0f }
            val gy = event.values.getOrElse(1) { 0f }
            targetX = (-gx / 6.5f).coerceIn(-1f, 1f)
            targetY = ((gy - 4.5f) / 6.5f).coerceIn(-1f, 1f)
          }
          // Filtro paso-bajo muy sedoso para evitar vibraciones
          smoothX += (targetX - smoothX) * 0.14f
          smoothY += (targetY - smoothY) * 0.14f
          tiltState.value = Offset(smoothX, smoothY)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
      }

    runCatching {
      sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    onDispose {
      runCatching { sensorManager.unregisterListener(listener) }
      tiltState.value = Offset.Zero
    }
  }

  return tiltState
}

/**
 * Escenario 3D del infinito de cristal para la portada de bienvenida de MyFlow:
 * - Partículas en paralaje suave de profundidad
 * - Infinito 3D pre-horneado con inclinación hardware (`cameraDistance`, `rotationX/Y`)
 * - 4 circuitos sutiles en colores Google corriendo por dentro del cristal (Zero-GC)
 * - Transición de zoom hiperdinámico exponencial atravesando el ojo del infinito
 */
@Composable
fun WelcomeInfinity3DStage(
  ambientPhase: Float,
  exitProgress: Float,
  staticVisualMode: Boolean,
  modifier: Modifier = Modifier,
) {
  val lut = remember { SharedInfinityLut }
  val glassBitmap = remember { bakeGlassInfinityBitmap(lut = lut) }
  val tiltState = rememberWelcome3DTilt(enabled = !staticVisualMode && exitProgress < 0.05f)

  // Partículas estelares preasignadas (Zero-GC)
  val starX = remember { FloatArray(PARTICLE_COUNT) { i -> ((i * 73 + 19) % 100) / 100f } }
  val starY = remember { FloatArray(PARTICLE_COUNT) { i -> ((i * 41 + 11) % 100) / 100f } }
  val starR = remember { FloatArray(PARTICLE_COUNT) { i -> 0.8f + (i % 3) * 0.65f } }
  val starDepth = remember { FloatArray(PARTICLE_COUNT) { i -> 0.35f + (i % 4) * 0.22f } }

  val circuitColors =
    remember {
      arrayOf(GoogleCircuitBlue, GoogleCircuitRed, GoogleCircuitYellow, GoogleCircuitGreen)
    }
  val circuitLaneSigns = remember { floatArrayOf(-0.20f, -0.07f, 0.07f, 0.20f) }
  val circuitOffsets = remember { floatArrayOf(0.00f, 0.25f, 0.50f, 0.75f) }

  val ambientGlowBrush =
    remember {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to GeminiBlue.copy(alpha = 0.24f),
            0.42f to GeminiBlueLight.copy(alpha = 0.08f),
            0.78f to Color.Transparent,
            1.0f to Color.Transparent,
          )
      )
    }

  val portalFlashBrush =
    remember {
      Brush.radialGradient(
        colorStops =
          arrayOf(
            0.0f to IvoryAccent.copy(alpha = 0.55f),
            0.35f to GeminiBlueLight.copy(alpha = 0.32f),
            0.75f to Color.Transparent,
            1.0f to Color.Transparent,
          )
      )
    }

  val twoPi = (2.0 * PI).toFloat()

  Box(
    modifier = modifier.fillMaxWidth().testTag("welcome_infinity_3d_stage"),
    contentAlignment = Alignment.Center,
  ) {
    // 1. Halo ambiental de profundidad + partículas en paralaje 3D
    Box(
      modifier =
        Modifier.fillMaxWidth(0.96f)
          .aspectRatio(1.25f)
          .graphicsLayer {
            val breathe = if (staticVisualMode) 0f else sin(ambientPhase * twoPi)
            val zoomScale = 1f + exitProgress.pow(2.0f) * 4.5f
            scaleX = (1.0f + breathe * 0.04f) * zoomScale
            scaleY = (1.0f + breathe * 0.04f) * zoomScale
            alpha = (1f - (exitProgress * 1.15f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
          }
          .background(ambientGlowBrush)
    )

    Canvas(
      modifier =
        Modifier.fillMaxSize().graphicsLayer {
          alpha = (1f - exitProgress * 1.25f).coerceIn(0f, 1f)
        }
    ) {
      val w = size.width
      val h = size.height
      if (w <= 0f || h <= 0f) return@Canvas
      val tilt = tiltState.value
      for (i in 0 until PARTICLE_COUNT) {
        val drift = if (staticVisualMode) 0f else sin(ambientPhase * twoPi + i) * 6f
        val px = (starX[i] * w - tilt.x * starDepth[i] * 26f + drift).coerceIn(0f, w)
        val py = (starY[i] * h - tilt.y * starDepth[i] * 18f).coerceIn(0f, h)
        val alpha =
          if (staticVisualMode) 0.16f + starDepth[i] * 0.18f
          else (0.14f + starDepth[i] * 0.24f + 0.10f * sin(ambientPhase * twoPi * 2f + i)).coerceIn(0.08f, 0.48f)
        drawCircle(
          color = (if (i % 4 == 0) GeminiBlueLight else IvoryAccent).copy(alpha = alpha),
          radius = starR[i],
          center = Offset(px, py),
        )
      }
    }

    // 2. Objeto central 3D: Infinito de cristal + 4 circuitos sutiles de Google
    Box(
      modifier =
        Modifier.fillMaxWidth(0.94f)
          .aspectRatio(1.55f)
          .graphicsLayer {
            cameraDistance = 14f * density
            val tilt = tiltState.value
            val idle = if (staticVisualMode) 0f else ambientPhase * twoPi
            val easedExit = exitProgress.pow(2.4f)
            val zoomScale = 1f + easedExit * 8.2f
            val floatY = if (staticVisualMode) 0f else sin(idle) * 10f
            val fadeOut =
              if (exitProgress > 0.58f) (1f - (exitProgress - 0.58f) / 0.42f).coerceIn(0f, 1f)
              else 1f

            scaleX = zoomScale * (1f + if (staticVisualMode) 0f else sin(idle * 0.5f) * 0.018f)
            scaleY = zoomScale * (1f + if (staticVisualMode) 0f else sin(idle * 0.5f) * 0.018f)
            translationX = tilt.x * 18f * (1f - exitProgress)
            translationY = floatY + tilt.y * 14f * (1f - exitProgress)
            rotationX = (if (staticVisualMode) 0f else sin(idle) * 5.5f) + tilt.y * 10f * (1f - exitProgress)
            rotationY = (if (staticVisualMode) 0f else cos(idle) * 7.5f) - tilt.x * 13f * (1f - exitProgress)
            rotationZ = exitProgress * 16f
            alpha = fadeOut
          },
      contentAlignment = Alignment.Center,
    ) {
      if (glassBitmap != null) {
        Image(
          bitmap = glassBitmap,
          contentDescription = "Símbolo infinito 3D de MyFlow",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Circuitos sutiles en los 4 colores Google corriendo dentro del cristal (Zero-GC)
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val cx = w * 0.5f
        val cy = h * 0.5f
        val scaleX = w * 0.42f
        val scaleY = h * 0.52f
        val tubeW = w * 0.068f
        val n = lut.sampleCount

        // Durante el zoom hiperdinámico, los circuitos se aceleran progresivamente
        val phase =
          if (staticVisualMode) 0.12f else (ambientPhase + exitProgress * 1.45f) % 1f
        val intensityBoost = (1f + exitProgress * 0.55f).coerceAtMost(1.55f)
        val trailSegments = 18

        // Guía ultra fina del circuito interior
        val thinGuideStroke = (tubeW * 0.032f).coerceAtLeast(0.8f)
        val activeTrailStroke = (tubeW * 0.088f).coerceAtLeast(1.8f)

        for (c in 0 until 4) {
          val laneOffset = circuitLaneSigns[c] * tubeW
          val baseColor = circuitColors[c]
          val headFloat = ((phase + circuitOffsets[c]) % 1f) * n
          val headIdx = headFloat.toInt() % n

          // Trazo tenue continuo de circuito (opacidad muy sobria)
          val guideStep = 4
          for (i in 0 until n step guideStep) {
            val next = (i + guideStep) % n
            val x1 = cx + lut.xNorm[i] * scaleX + lut.nx[i] * laneOffset
            val y1 = cy + lut.yNorm[i] * scaleY + lut.ny[i] * laneOffset
            val x2 = cx + lut.xNorm[next] * scaleX + lut.nx[next] * laneOffset
            val y2 = cy + lut.yNorm[next] * scaleY + lut.ny[next] * laneOffset
            drawLine(
              color = baseColor.copy(alpha = 0.08f),
              start = Offset(x1, y1),
              end = Offset(x2, y2),
              strokeWidth = thinGuideStroke,
              cap = StrokeCap.Round,
            )
          }

          // Estela luminosa de señal electrónica corriendo por dentro del vidrio
          for (s in 0 until trailSegments) {
            val t = s.toFloat() / trailSegments
            val fade = (1f - t).pow(1.6f)
            val idxA = (headIdx - s + n) % n
            val idxB = (headIdx - s - 1 + n) % n
            val x1 = cx + lut.xNorm[idxA] * scaleX + lut.nx[idxA] * laneOffset
            val y1 = cy + lut.yNorm[idxA] * scaleY + lut.ny[idxA] * laneOffset
            val x2 = cx + lut.xNorm[idxB] * scaleX + lut.nx[idxB] * laneOffset
            val y2 = cy + lut.yNorm[idxB] * scaleY + lut.ny[idxB] * laneOffset
            drawLine(
              color = baseColor.copy(alpha = (0.56f * fade * intensityBoost).coerceIn(0f, 0.85f)),
              start = Offset(x1, y1),
              end = Offset(x2, y2),
              strokeWidth = activeTrailStroke * (0.45f + 0.55f * (1f - t)),
              cap = StrokeCap.Round,
            )
          }

          // Nodo/chispa luminosa en la punta del circuito
          val hx = cx + lut.xNorm[headIdx] * scaleX + lut.nx[headIdx] * laneOffset
          val hy = cy + lut.yNorm[headIdx] * scaleY + lut.ny[headIdx] * laneOffset
          drawCircle(
            color = baseColor.copy(alpha = (0.42f * intensityBoost).coerceIn(0f, 0.72f)),
            radius = tubeW * 0.14f,
            center = Offset(hx, hy),
          )
          drawCircle(
            color = IvoryAccent.copy(alpha = (0.80f * intensityBoost).coerceIn(0f, 0.96f)),
            radius = tubeW * 0.055f,
            center = Offset(hx, hy),
          )
        }
      }
    }

    // 3. Destello sutil al atravesar el centro durante el zoom hiperdinámico
    if (exitProgress > 0.02f) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer {
              val peak = sin(exitProgress * PI.toFloat()).coerceIn(0f, 1f)
              alpha = (peak * 0.65f).coerceIn(0f, 0.65f)
              val s = 0.75f + exitProgress * 1.9f
              scaleX = s
              scaleY = s
            }
            .background(portalFlashBrush)
      )
    }
  }
}

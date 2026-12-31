package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

private data class WelcomeSlide(
  val title: String,
  val subtitle: String,
)

private val WELCOME_SLIDES =
  listOf(
    WelcomeSlide(
      title = "Fluye a tu propio ritmo",
      subtitle = "Conecta con tu sonido y bienestar",
    ),
    WelcomeSlide(
      title = "Escultura de luz 3D",
      subtitle = "Bajos, medios y agudos en movimiento",
    ),
    WelcomeSlide(
      title = "Motor DSP de 10 bandas",
      subtitle = "Audio Hi-Res y asistente Viernes AI",
    ),
  )

/**
 * Portada editorial de bienvenida de **MyFlow** sobre negro OLED (#000000) con figura central
 * vítrea de ondas armónicas animadas a 60–120 FPS, respuesta al tacto y botón **INICIAR**.
 */
@Composable
fun WelcomeScreen(
  onStart: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeSlide by remember { mutableIntStateOf(0) }
  val frameTick = remember { mutableLongStateOf(0L) }
  var timeSec by remember { mutableFloatStateOf(0f) }

  // Parallax táctil sutil cuando el usuario desliza sobre la figura central
  var targetTiltX by remember { mutableFloatStateOf(0f) }
  var targetTiltY by remember { mutableFloatStateOf(0f) }
  val tiltX by
    animateFloatAsState(
      targetValue = targetTiltX,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
      label = "welcome_tilt_x",
    )
  val tiltY by
    animateFloatAsState(
      targetValue = targetTiltY,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
      label = "welcome_tilt_y",
    )

  // Animación continua de alta fluidez para la figura central y órbitas
  LaunchedEffect(Unit) {
    var lastNanos = 0L
    while (true) {
      withFrameNanos { nanos ->
        val dt =
          if (lastNanos == 0L) 0.016f
          else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = nanos
        timeSec += dt
        frameTick.longValue++
      }
    }
  }

  val startInteraction = remember { MutableInteractionSource() }
  val isStartPressed by startInteraction.collectIsPressedAsState()
  val startScale by
    animateFloatAsState(
      targetValue = if (isStartPressed) 0.96f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
      label = "start_btn_scale",
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(0xFF000000))
        .testTag("welcome_screen")
  ) {
    // Aura ambiental sutil cian / violeta detrás de la portada
    Canvas(modifier = Modifier.fillMaxSize()) {
      frameTick.longValue
      val t = timeSec
      val w = size.width
      val h = size.height
      val cy = h * 0.48f
      val driftX = sin(t * 0.45f) * w * 0.04f
      val driftY = cos(t * 0.38f) * h * 0.02f

      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                Color(0xFF00D4FF).copy(alpha = 0.16f),
                Color(0xFF0066AA).copy(alpha = 0.05f),
                Color.Transparent,
              ),
            center = Offset(w * 0.28f + driftX, cy - h * 0.03f + driftY),
            radius = min(w, h) * 0.85f,
          ),
        radius = min(w, h) * 0.85f,
        center = Offset(w * 0.28f + driftX, cy - h * 0.03f + driftY),
      )

      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                Color(0xFFC084FC).copy(alpha = 0.16f),
                Color(0xFFD96570).copy(alpha = 0.05f),
                Color.Transparent,
              ),
            center = Offset(w * 0.76f - driftX, cy + h * 0.04f - driftY),
            radius = min(w, h) * 0.82f,
          ),
        radius = min(w, h) * 0.82f,
        center = Offset(w * 0.76f - driftX, cy + h * 0.04f - driftY),
      )
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.height(14.dp))

      // Píldora superior de bienvenida
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        Text(
          text = "TE DAMOS LA BIENVENIDA A",
          fontFamily = FontFamily.SansSerif,
          fontWeight = FontWeight.Medium,
          fontSize = 11.sp,
          letterSpacing = 1.6.sp,
          color = Color(0xFFDDE3EE),
          maxLines = 1,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Título principal degradado "MyFlow"
      Text(
        text = "MyFlow",
        style =
          TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 54.sp,
            letterSpacing = (-1.5).sp,
            brush =
              Brush.horizontalGradient(
                colors =
                  listOf(
                    Color(0xFF80E5FF),
                    Color(0xFFA8C7FA),
                    Color(0xFFC8A2F8),
                    Color(0xFFE9A8F2),
                  )
              ),
          ),
        maxLines = 1,
      )

      // Figura central dinámica 3D con respuesta táctil y ondas orbitales
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .pointerInput(Unit) {
              detectDragGestures(
                onDragEnd = {
                  targetTiltX = 0f
                  targetTiltY = 0f
                },
                onDragCancel = {
                  targetTiltX = 0f
                  targetTiltY = 0f
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  targetTiltY = (targetTiltY + dragAmount.x * 0.08f).coerceIn(-16f, 16f)
                  targetTiltX = (targetTiltX - dragAmount.y * 0.08f).coerceIn(-16f, 16f)
                },
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        DynamicMyFlowHeroFigure(
          timeSec = timeSec,
          frameTick = frameTick.longValue,
          slideIndex = activeSlide,
          modifier =
            Modifier.size(340.dp)
              .graphicsLayer {
                val floatY = sin(timeSec * 1.15f) * 9.dp.toPx()
                translationY = floatY
                rotationX = tiltX + sin(timeSec * 0.7f) * 3.5f
                rotationY = tiltY + cos(timeSec * 0.55f) * 4.5f
                cameraDistance = 12f * density
              },
        )
      }

      // Puntos indicadores interactivos (3 vistas informativas)
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        WELCOME_SLIDES.indices.forEach { idx ->
          val selected = idx == activeSlide
          val dotW by
            animateDpAsState(
              targetValue = if (selected) 20.dp else 6.dp,
              animationSpec = tween(220),
              label = "welcome_dot_w_$idx",
            )
          val dotColor by
            animateColorAsState(
              targetValue =
                if (selected) Color(0xFF4FD1FF) else Color.White.copy(alpha = 0.28f),
              animationSpec = tween(220),
              label = "welcome_dot_c_$idx",
            )
          Box(
            modifier =
              Modifier.height(6.dp)
                .width(dotW)
                .clip(CircleShape)
                .background(dotColor)
                .clickable { activeSlide = idx }
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Título y subtítulo animados por slide
      AnimatedContent(
        targetState = WELCOME_SLIDES[activeSlide],
        transitionSpec = {
          (fadeIn(tween(260)) + slideInHorizontally { it / 5 }) togetherWith
            (fadeOut(tween(180)) + slideOutHorizontally { -it / 5 })
        },
        label = "welcome_slide_copy",
      ) { slide ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = slide.title,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            letterSpacing = (-0.5).sp,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
          )
          Text(
            text = slide.subtitle,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            color = Color(0xFFB4BAC6),
            textAlign = TextAlign.Center,
            maxLines = 1,
          )
        }
      }

      Spacer(modifier = Modifier.height(26.dp))

      // Botón principal vítreo "INICIAR >"
      Box(
        modifier =
          Modifier.scale(startScale)
            .width(236.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(50))
            .background(
              Brush.horizontalGradient(
                colors =
                  listOf(
                    Color(0xFF00D4FF).copy(alpha = 0.28f),
                    Color(0xFF6B7CFF).copy(alpha = 0.22f),
                    Color(0xFFC084FC).copy(alpha = 0.30f),
                  )
              )
            )
            .border(
              width = 1.4.dp,
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color(0xFF7BE8FF),
                      Color(0xFFD5E6FF),
                      Color(0xFFC88BFF),
                    )
                ),
              shape = RoundedCornerShape(50),
            )
            .clickable(
              interactionSource = startInteraction,
              indication = null,
              onClick = onStart,
            )
            .testTag("welcome_start_button"),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "INICIAR",
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            letterSpacing = 1.4.sp,
            color = Color.White,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF90D8FF),
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Pie sutil interactivo para alternar los 3 slides
      Column(
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .clickable { activeSlide = (activeSlide + 1) % WELCOME_SLIDES.size }
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "Descubre la experiencia",
          fontFamily = FontFamily.SansSerif,
          fontSize = 12.5.sp,
          color = Color(0xFFA0A7B4),
        )
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowDown,
          contentDescription = null,
          tint = Color(0xFFA0A7B4),
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

/**
 * Figura central animada inspirada en el emblema oficial de MyFlow:
 * - Órbitas de luz cian/violeta girando detrás del cristal
 * - Contenedor squircle vítreo con borde especular
 * - Anillos armónicos concéntricos cian → violeta → coral que respiran dinámicamente
 * - Onda central luminosa y partículas bokeh flotantes
 */
@Composable
private fun DynamicMyFlowHeroFigure(
  timeSec: Float,
  frameTick: Long,
  slideIndex: Int,
  modifier: Modifier = Modifier,
) {
  // Paths reutilizables para minimizar asignaciones por cuadro
  val ringPath = remember { Path() }
  val wavePath = remember { Path() }
  val orbitPath = remember { Path() }

  Canvas(modifier = modifier) {
    frameTick
    val t = timeSec
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val minSide = min(w, h)
    val cardSize = minSide * 0.62f
    val cardLeft = cx - cardSize * 0.5f
    val cardTop = cy - cardSize * 0.5f
    val corner = CornerRadius(cardSize * 0.23f, cardSize * 0.23f)

    // Velocidad y modulación ligera según el slide activo
    val speedMult = 1.0f + slideIndex * 0.22f
    val lobeShift = if (slideIndex == 1) 1 else 0

    // 1. Órbitas exteriores luminosas (cian a la izquierda, violeta a la derecha)
    for (o in 0 until 8) {
      val frac = o / 7f
      val rx = cardSize * (0.64f + frac * 0.16f)
      val ry = cardSize * (0.44f + (1f - frac) * 0.14f)
      val rot = t * 0.42f * speedMult + o * 0.16f
      val cosR = cos(rot)
      val sinR = sin(rot)

      orbitPath.reset()
      val steps = 72
      for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * TWO_PI
        val wobble = 1f + 0.06f * sin(theta * 3f + t * 1.8f + o * 0.7f)
        val px = cos(theta) * rx * wobble
        val py = sin(theta) * ry * wobble
        val x = cx + px * cosR - py * sinR
        val y = cy + px * sinR + py * cosR
        if (i == 0) orbitPath.moveTo(x, y) else orbitPath.lineTo(x, y)
      }
      val orbitColor = lerpWelcomeColor(Color(0xFF00E5FF), Color(0xFFC084FC), frac)
      drawPath(
        path = orbitPath,
        color = orbitColor.copy(alpha = 0.12f + 0.18f * (1f - abs(frac - 0.5f) * 2f)),
        style = Stroke(width = (1.1f + (1f - frac) * 0.9f).dp.toPx()),
        blendMode = BlendMode.Plus,
      )
    }

    // 2. Aura trasera suave del bloque de cristal
    drawRoundRect(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF4285F4).copy(alpha = 0.22f),
              Color(0xFFC084FC).copy(alpha = 0.14f),
              Color.Transparent,
            ),
          center = Offset(cx, cy),
          radius = cardSize * 0.85f,
        ),
      topLeft = Offset(cx - cardSize * 0.72f, cy - cardSize * 0.72f),
      size = Size(cardSize * 1.44f, cardSize * 1.44f),
      cornerRadius = CornerRadius(cardSize * 0.34f, cardSize * 0.34f),
    )

    // 3. Contenedor de cristal oscuro translúcido (glassmorphism OLED)
    drawRoundRect(
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              Color(0xFF283448).copy(alpha = 0.42f),
              Color(0xFF0E1018).copy(alpha = 0.76f),
              Color(0xFF2A1D3D).copy(alpha = 0.44f),
            ),
          start = Offset(cardLeft, cardTop),
          end = Offset(cardLeft + cardSize, cardTop + cardSize),
        ),
      topLeft = Offset(cardLeft, cardTop),
      size = Size(cardSize, cardSize),
      cornerRadius = corner,
    )

    // 4. Anillos armónicos concéntricos (externos cian-azul → medios violeta-coral)
    val outerRings = 9
    for (rIdx in 0 until outerRings) {
      val frac = rIdx / (outerRings - 1f)
      val baseR = cardSize * (0.28f + frac * 0.145f)
      val amp = cardSize * (0.045f + 0.018f * sin(t * 1.9f + frac * 2.2f))
      val lobes = 8f + lobeShift
      val rot = t * (0.30f + frac * 0.12f) * (if (rIdx % 2 == 0) 1f else -1f) * speedMult

      ringPath.reset()
      val pts = 96
      for (i in 0..pts) {
        val th = (i.toFloat() / pts) * TWO_PI
        val rad = baseR + amp * cos(th * lobes + rot * 2.2f)
        val x = cx + cos(th) * rad
        val y = cy + sin(th) * rad
        if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
      }
      ringPath.close()

      val ringColor = lerpWelcomeColor(Color(0xFF6B8AFF), Color(0xFF00F0FF), frac)
      drawPath(
        path = ringPath,
        color = ringColor.copy(alpha = 0.24f + 0.34f * frac),
        style = Stroke(width = (0.85f + frac * 0.55f).dp.toPx()),
        blendMode = BlendMode.Plus,
      )
    }

    // 5. Anillos internos cálidos (violeta → coral / rosa pastel)
    val midRings = 6
    for (rIdx in 0 until midRings) {
      val frac = rIdx / (midRings - 1f)
      val baseR = cardSize * (0.175f + frac * 0.092f)
      val amp = cardSize * (0.036f + 0.015f * cos(t * 2.3f + frac * 2.6f))
      val lobes = 7f
      val phase = -t * (0.75f + frac * 0.25f) * speedMult + frac * 0.45f

      ringPath.reset()
      val pts = 84
      for (i in 0..pts) {
        val th = (i.toFloat() / pts) * TWO_PI
        val rad = baseR + amp * sin(th * lobes + phase * 1.9f)
        val x = cx + cos(th) * rad
        val y = cy + sin(th) * rad
        if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
      }
      ringPath.close()

      val midColor = lerpWelcomeColor(Color(0xFFFF8FA3), Color(0xFFA855F7), frac)
      drawPath(
        path = ringPath,
        color = midColor.copy(alpha = 0.34f + 0.38f * (1f - frac)),
        style = Stroke(width = (0.95f + (1f - frac) * 0.45f).dp.toPx()),
        blendMode = BlendMode.Plus,
      )
    }

    // 6. Ondas centrales entrelazadas de alta frecuencia (blanco glacial / cian)
    val waveSpan = cardSize * 0.72f
    val startX = cx - waveSpan * 0.5f
    for (strand in 0 until 5) {
      val sFrac = (strand - 2) / 2f
      wavePath.reset()
      val steps = 64
      for (i in 0..steps) {
        val u = i.toFloat() / steps
        val x = startX + u * waveSpan
        val env = sin(u * PI.toFloat())
        val envSq = env * env
        val amp = cardSize * (0.085f + 0.035f * sin(t * 2.8f + strand)) * envSq
        val y =
          cy +
            sin(u * TWO_PI * 3.5f + t * 4.2f * speedMult + strand * 0.7f) * amp *
              (if (strand % 2 == 0) 1f else -1f) +
            sFrac * cardSize * 0.015f * envSq
        if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
      }
      val wc = lerpWelcomeColor(Color(0xFF90E0FF), Color(0xFFFFFFFF), 1f - abs(sFrac) * 0.7f)
      drawPath(
        path = wavePath,
        color = wc.copy(alpha = 0.38f + 0.38f * (1f - abs(sFrac))),
        style =
          Stroke(
            width = (if (strand == 2) 1.6f else 1.0f).dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
        blendMode = BlendMode.Plus,
      )
    }

    // 7. Destello estelar central (núcleo de agudos)
    val pulse = 0.85f + 0.15f * sin(t * 3.6f)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color.White.copy(alpha = 0.88f),
              Color(0xFF8BE9FF).copy(alpha = 0.42f),
              Color(0xFF9B72CB).copy(alpha = 0.14f),
              Color.Transparent,
            ),
          center = Offset(cx, cy),
          radius = cardSize * 0.24f * pulse,
        ),
      radius = cardSize * 0.24f * pulse,
      center = Offset(cx, cy),
      blendMode = BlendMode.Plus,
    )

    // 8. Partículas bokeh flotantes alrededor de la figura y dentro del cristal
    for (p in 0 until 24) {
      val seed = p * 2.39996f
      val radiusFrac = if (p < 14) 0.18f + (p % 5) * 0.055f else 0.48f + (p % 4) * 0.09f
      val orbitAng = seed + t * (0.28f + (p % 3) * 0.14f) * (if (p % 2 == 0) 1f else -1f)
      val px = cx + cos(orbitAng) * cardSize * radiusFrac
      val py = cy + sin(orbitAng * 1.1f) * cardSize * radiusFrac * (if (p < 14) 0.72f else 0.92f)
      val twinkle = 0.45f + 0.55f * sin(t * (2.6f + (p % 4) * 0.8f) + seed)
      val dotColor =
        when (p % 3) {
          0 -> Color(0xFF80E5FF)
          1 -> Color(0xFFE0B3FF)
          else -> Color.White
        }
      drawCircle(
        color = dotColor.copy(alpha = (0.25f + 0.60f * twinkle * twinkle).coerceIn(0f, 0.9f)),
        radius = (1.1f + (p % 3) * 0.85f * twinkle).dp.toPx(),
        center = Offset(px, py),
        blendMode = BlendMode.Plus,
      )
    }

    // 9. Borde especular del cristal (rim light superior + degradado cian/violeta)
    drawRoundRect(
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              Color.White.copy(alpha = 0.62f),
              Color(0xFF80E5FF).copy(alpha = 0.28f),
              Color.White.copy(alpha = 0.10f),
              Color(0xFFC084FC).copy(alpha = 0.42f),
            ),
          start = Offset(cardLeft, cardTop),
          end = Offset(cardLeft + cardSize, cardTop + cardSize),
        ),
      topLeft = Offset(cardLeft, cardTop),
      size = Size(cardSize, cardSize),
      cornerRadius = corner,
      style = Stroke(width = 1.4.dp.toPx()),
    )
  }
}

private fun lerpWelcomeColor(a: Color, b: Color, t: Float): Color {
  val k = t.coerceIn(0f, 1f)
  return Color(
    red = a.red + (b.red - a.red) * k,
    green = a.green + (b.green - a.green) * k,
    blue = a.blue + (b.blue - a.blue) * k,
    alpha = 1f,
  )
}

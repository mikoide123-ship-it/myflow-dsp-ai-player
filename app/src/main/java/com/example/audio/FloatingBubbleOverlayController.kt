package com.example.audio

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * Controlador dedicado y desacoplado de Activity para la burbuja flotante opcional (`WindowManager`)
 * alojada sobre [ProMusicPlaybackService].
 *
 * Diseño de consumo mínimo de energía:
 * - Cero animaciones continuas ni bucles por frame.
 * - Un único `Runnable` one-shot pasa la burbuja a modo reposo automático (`alpha = 0.28f`, ~28%)
 *   tras [IDLE_TIMEOUT_MS] de inactividad.
 * - Verifica [Settings.canDrawOverlays] antes de adjuntar cualquier ventana y usa únicamente
 *   `applicationContext` para evitar fugas de memoria de Activity.
 */
class FloatingBubbleOverlayController(
  context: Context,
  private val onTogglePlayPause: () -> Unit,
  private val onSkipNext: () -> Unit,
  private val onOpenPlayer: () -> Unit,
) {
  companion object {
    const val IDLE_OPACITY: Float = 0.28f
    const val ACTIVE_OPACITY: Float = 0.96f
    const val IDLE_TIMEOUT_MS: Long = 4_500L

    private const val COLOR_SURFACE = 0xFF0B0D12.toInt()
    private const val COLOR_SURFACE_ACTIVE = 0xFF15171D.toInt()
    private const val COLOR_HAIRLINE = 0x24FFFFFF
    private const val COLOR_IVORY = 0xFFF5F5F7.toInt()
    private const val COLOR_TITANIUM = 0xFFC4CCD6.toInt()
    private const val COLOR_ROSE_QUARTZ = 0xFFECA8BA.toInt()

    fun hasOverlayPermission(context: Context): Boolean {
      return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
      } else {
        true
      }
    }

    fun canShowFloatingBubble(
      enabled: Boolean,
      hasOverlayPermission: Boolean,
      hasActiveMedia: Boolean,
    ): Boolean = enabled && hasOverlayPermission && hasActiveMedia

    fun createOverlayPermissionIntent(context: Context): Intent {
      return Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }

  private val appContext: Context = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val windowManager: WindowManager? =
    runCatching { appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager }.getOrNull()

  private var rootView: LinearLayout? = null
  private var liveDotView: View? = null
  private var titleView: TextView? = null
  private var playPauseView: TextView? = null
  private var layoutParams: WindowManager.LayoutParams? = null

  private var bubbleEnabled: Boolean = false
  private var hasActiveMedia: Boolean = false
  private var isPlaying: Boolean = false
  private var currentTitle: String = "MyFlow"
  private var isAttached: Boolean = false
  private var isIdleMode: Boolean = false

  private val enterIdleRunnable = Runnable {
    isIdleMode = true
    rootView?.alpha = IDLE_OPACITY
  }

  fun setEnabled(enabled: Boolean) {
    if (bubbleEnabled == enabled) return
    bubbleEnabled = enabled
    syncVisibilityOnMain()
  }

  fun updatePlaybackState(isPlaying: Boolean, hasActiveMedia: Boolean, title: String?) {
    this.isPlaying = isPlaying
    this.hasActiveMedia = hasActiveMedia
    this.currentTitle = title?.takeIf { it.isNotBlank() } ?: "MyFlow"
    syncVisibilityOnMain()
  }

  fun release() {
    bubbleEnabled = false
    hasActiveMedia = false
    isPlaying = false
    if (Looper.myLooper() == Looper.getMainLooper()) {
      detachInternal()
    } else {
      mainHandler.post { detachInternal() }
    }
  }

  private fun syncVisibilityOnMain() {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      applyStateInternal()
    } else {
      mainHandler.post { applyStateInternal() }
    }
  }

  private fun applyStateInternal() {
    val shouldShow =
      canShowFloatingBubble(
        enabled = bubbleEnabled,
        hasOverlayPermission = hasOverlayPermission(appContext),
        hasActiveMedia = hasActiveMedia,
      )
    if (!shouldShow) {
      detachInternal()
      return
    }
    if (!isAttached) {
      attachInternal()
    }
    updateContentInternal()
    if (!isPlaying) {
      // En pausa entra a reposo de mínimo consumo de forma inmediata
      mainHandler.removeCallbacks(enterIdleRunnable)
      isIdleMode = true
      rootView?.alpha = IDLE_OPACITY
    } else {
      wakeAndScheduleIdle()
    }
  }

  @Suppress("DEPRECATION")
  private fun attachInternal() {
    val wm = windowManager ?: return
    if (isAttached || !hasOverlayPermission(appContext)) return

    val overlayType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.END
        x = dp(12)
        y = dp(148)
      }

    val container = buildBubbleView(params)
    val added =
      runCatching {
          wm.addView(container, params)
          true
        }
        .getOrDefault(false)

    if (added) {
      rootView = container
      layoutParams = params
      isAttached = true
      wakeAndScheduleIdle()
    }
  }

  private fun detachInternal() {
    mainHandler.removeCallbacks(enterIdleRunnable)
    val view = rootView
    if (isAttached && view != null) {
      runCatching { windowManager?.removeViewImmediate(view) }
    }
    rootView = null
    liveDotView = null
    titleView = null
    playPauseView = null
    layoutParams = null
    isAttached = false
    isIdleMode = false
  }

  private fun updateContentInternal() {
    titleView?.text = currentTitle
    playPauseView?.text = if (isPlaying) "❚❚" else "▶"
    liveDotView?.background =
      GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (isPlaying) COLOR_ROSE_QUARTZ else COLOR_TITANIUM)
      }
  }

  private fun wakeAndScheduleIdle() {
    mainHandler.removeCallbacks(enterIdleRunnable)
    isIdleMode = false
    rootView?.alpha = ACTIVE_OPACITY
    mainHandler.postDelayed(enterIdleRunnable, IDLE_TIMEOUT_MS)
  }

  private fun buildBubbleView(params: WindowManager.LayoutParams): LinearLayout {
    val pillBg =
      GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(24).toFloat()
        setColor(COLOR_SURFACE)
        setStroke(dp(1), COLOR_HAIRLINE)
      }

    val container =
      LinearLayout(appContext).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = pillBg
        setPadding(dp(10), dp(7), dp(10), dp(7))
        alpha = ACTIVE_OPACITY
        elevation = dp(8).toFloat()
      }

    val dot =
      View(appContext).apply {
        layoutParams =
          LinearLayout.LayoutParams(dp(6), dp(6)).apply {
            marginEnd = dp(7)
          }
      }
    liveDotView = dot

    val title =
      TextView(appContext).apply {
        setTextColor(COLOR_TITANIUM)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        maxWidth = dp(104)
        layoutParams =
          LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
          ).apply {
            marginEnd = dp(8)
          }
      }
    titleView = title

    val playBtn =
      createActionChip("▶") {
        wakeAndScheduleIdle()
        onTogglePlayPause()
      }
    playPauseView = playBtn

    val nextBtn =
      createActionChip("⏭") {
        wakeAndScheduleIdle()
        onSkipNext()
      }

    container.addView(dot)
    container.addView(title)
    container.addView(playBtn)
    container.addView(nextBtn)

    // Arrastre suave sobre el contenedor + toque para volver a abrir MyFlow
    var initialX = 0
    var initialY = 0
    var downRawX = 0f
    var downRawY = 0f
    var dragged = false
    val slopPx = dp(6).toFloat()

    container.setOnTouchListener { _, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          wakeAndScheduleIdle()
          initialX = params.x
          initialY = params.y
          downRawX = event.rawX
          downRawY = event.rawY
          dragged = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = event.rawX - downRawX
          val dy = event.rawY - downRawY
          if (abs(dx) > slopPx || abs(dy) > slopPx) {
            dragged = true
          }
          if (dragged) {
            params.x = (initialX - dx.toInt()).coerceAtLeast(0)
            params.y = (initialY + dy.toInt()).coerceAtLeast(0)
            runCatching { windowManager?.updateViewLayout(container, params) }
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!dragged) {
            onOpenPlayer()
          }
          wakeAndScheduleIdle()
          true
        }
        else -> false
      }
    }

    return container
  }

  private fun createActionChip(symbol: String, onClick: () -> Unit): TextView {
    val bg =
      GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(COLOR_SURFACE_ACTIVE)
        setStroke(dp(1), COLOR_HAIRLINE)
      }
    return TextView(appContext).apply {
      text = symbol
      setTextColor(COLOR_IVORY)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
      gravity = Gravity.CENTER
      background = bg
      layoutParams =
        LinearLayout.LayoutParams(dp(28), dp(28)).apply {
          marginStart = dp(4)
        }
      setOnClickListener { onClick() }
    }
  }

  private fun dp(value: Int): Int {
    val density = appContext.resources.displayMetrics.density
    return (value * density + 0.5f).toInt()
  }
}

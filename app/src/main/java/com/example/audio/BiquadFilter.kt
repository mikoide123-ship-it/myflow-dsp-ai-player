package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Filtro Biquad IIR estéreo de precisión de estudio (Direct Form II Transposed)
 * calculado con las ecuaciones exactas del Audio EQ Cookbook de Robert Bristow-Johnson (RBJ).
 *
 * Optimizado para tiempo real en móviles (Zero-Allocation):
 * - El recálculo trigonométrico en [configure] solo se invoca fuera del bucle caliente cuando
 *   cambia un dirty-flag.
 * - [processLeft] y [processRight] ejecutan únicamente aritmética escalar Float con protección
 *   ligera contra denormales y valores no finitos.
 */
class BiquadFilter {

  enum class Type {
    LOW_SHELF,
    PEAKING,
    HIGH_SHELF,
    LOW_PASS,
    HIGH_PASS,
    BAND_PASS,
  }

  // Coeficientes normalizados (b0..b2, a1..a2)
  private var b0: Float = 1.0f
  private var b1: Float = 0.0f
  private var b2: Float = 0.0f
  private var a1: Float = 0.0f
  private var a2: Float = 0.0f

  // Estados internos independientes por canal (Direct Form II Transposed)
  private var z1L: Float = 0.0f
  private var z2L: Float = 0.0f
  private var z1R: Float = 0.0f
  private var z2R: Float = 0.0f

  private var isBypass: Boolean = true

  /**
   * Recalcula los coeficientes RBJ en doble precisión para máxima estabilidad numérica
   * en bajas frecuencias (31 Hz - 125 Hz) y almacena el resultado en Float para DSP de baja latencia.
   */
  fun configure(
    type: Type,
    sampleRate: Double,
    frequencyHz: Double,
    q: Double = 0.70710678,
    gainDb: Double = 0.0,
  ) {
    if (sampleRate <= 0.0) {
      setIdentity()
      return
    }

    if (
      (type == Type.PEAKING || type == Type.LOW_SHELF || type == Type.HIGH_SHELF) &&
        abs(gainDb) < 0.005
    ) {
      setIdentity()
      return
    }

    val safeFreq = frequencyHz.coerceIn(10.0, sampleRate * 0.475)
    val safeQ = q.coerceIn(0.1, 18.0)
    val clampedGainDb = gainDb.coerceIn(-24.0, 24.0)

    val w0 = 2.0 * PI * safeFreq / sampleRate
    val cosW0 = cos(w0)
    val sinW0 = sin(w0)
    val alpha = sinW0 / (2.0 * safeQ)

    val rawB0: Double
    val rawB1: Double
    val rawB2: Double
    val rawA0: Double
    val rawA1: Double
    val rawA2: Double

    when (type) {
      Type.PEAKING -> {
        val a = 10.0.pow(clampedGainDb / 40.0)
        val alphaMulA = alpha * a
        val alphaDivA = alpha / a
        rawB0 = 1.0 + alphaMulA
        rawB1 = -2.0 * cosW0
        rawB2 = 1.0 - alphaMulA
        rawA0 = 1.0 + alphaDivA
        rawA1 = -2.0 * cosW0
        rawA2 = 1.0 - alphaDivA
      }
      Type.LOW_SHELF -> {
        val a = 10.0.pow(clampedGainDb / 40.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val aPlus1 = a + 1.0
        val aMinus1 = a - 1.0
        rawB0 = a * (aPlus1 - aMinus1 * cosW0 + twoSqrtAAlpha)
        rawB1 = 2.0 * a * (aMinus1 - aPlus1 * cosW0)
        rawB2 = a * (aPlus1 - aMinus1 * cosW0 - twoSqrtAAlpha)
        rawA0 = aPlus1 + aMinus1 * cosW0 + twoSqrtAAlpha
        rawA1 = -2.0 * (aMinus1 + aPlus1 * cosW0)
        rawA2 = aPlus1 + aMinus1 * cosW0 - twoSqrtAAlpha
      }
      Type.HIGH_SHELF -> {
        val a = 10.0.pow(clampedGainDb / 40.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val aPlus1 = a + 1.0
        val aMinus1 = a - 1.0
        rawB0 = a * (aPlus1 + aMinus1 * cosW0 + twoSqrtAAlpha)
        rawB1 = -2.0 * a * (aMinus1 + aPlus1 * cosW0)
        rawB2 = a * (aPlus1 + aMinus1 * cosW0 - twoSqrtAAlpha)
        rawA0 = aPlus1 - aMinus1 * cosW0 + twoSqrtAAlpha
        rawA1 = 2.0 * (aMinus1 - aPlus1 * cosW0)
        rawA2 = aPlus1 - aMinus1 * cosW0 - twoSqrtAAlpha
      }
      Type.LOW_PASS -> {
        val oneMinusCos = 1.0 - cosW0
        rawB0 = oneMinusCos * 0.5
        rawB1 = oneMinusCos
        rawB2 = oneMinusCos * 0.5
        rawA0 = 1.0 + alpha
        rawA1 = -2.0 * cosW0
        rawA2 = 1.0 - alpha
      }
      Type.HIGH_PASS -> {
        val onePlusCos = 1.0 + cosW0
        rawB0 = onePlusCos * 0.5
        rawB1 = -onePlusCos
        rawB2 = onePlusCos * 0.5
        rawA0 = 1.0 + alpha
        rawA1 = -2.0 * cosW0
        rawA2 = 1.0 - alpha
      }
      Type.BAND_PASS -> {
        // Constant 0 dB peak gain band-pass
        rawB0 = alpha
        rawB1 = 0.0
        rawB2 = -alpha
        rawA0 = 1.0 + alpha
        rawA1 = -2.0 * cosW0
        rawA2 = 1.0 - alpha
      }
    }

    if (abs(rawA0) < 1e-12 || !rawA0.isFinite()) {
      setIdentity()
      return
    }

    val invA0 = 1.0 / rawA0
    val nb0 = (rawB0 * invA0).toFloat()
    val nb1 = (rawB1 * invA0).toFloat()
    val nb2 = (rawB2 * invA0).toFloat()
    val na1 = (rawA1 * invA0).toFloat()
    val na2 = (rawA2 * invA0).toFloat()

    if (nb0.isFinite() && nb1.isFinite() && nb2.isFinite() && na1.isFinite() && na2.isFinite()) {
      b0 = nb0
      b1 = nb1
      b2 = nb2
      a1 = na1
      a2 = na2
      isBypass = false
    } else {
      setIdentity()
    }
  }

  fun setIdentity() {
    b0 = 1.0f
    b1 = 0.0f
    b2 = 0.0f
    a1 = 0.0f
    a2 = 0.0f
    isBypass = true
  }

  fun resetState() {
    z1L = 0.0f
    z2L = 0.0f
    z1R = 0.0f
    z2R = 0.0f
  }

  fun processLeft(input: Float): Float {
    if (isBypass) return input
    val y = b0 * input + z1L
    if (!y.isFinite()) {
      z1L = 0.0f
      z2L = 0.0f
      return 0.0f
    }
    val nextZ1 = b1 * input - a1 * y + z2L
    val nextZ2 = b2 * input - a2 * y
    z1L = if (nextZ1 > -DENORMAL_THRESHOLD && nextZ1 < DENORMAL_THRESHOLD) 0.0f else nextZ1
    z2L = if (nextZ2 > -DENORMAL_THRESHOLD && nextZ2 < DENORMAL_THRESHOLD) 0.0f else nextZ2
    return y
  }

  fun processRight(input: Float): Float {
    if (isBypass) return input
    val y = b0 * input + z1R
    if (!y.isFinite()) {
      z1R = 0.0f
      z2R = 0.0f
      return 0.0f
    }
    val nextZ1 = b1 * input - a1 * y + z2R
    val nextZ2 = b2 * input - a2 * y
    z1R = if (nextZ1 > -DENORMAL_THRESHOLD && nextZ1 < DENORMAL_THRESHOLD) 0.0f else nextZ1
    z2R = if (nextZ2 > -DENORMAL_THRESHOLD && nextZ2 < DENORMAL_THRESHOLD) 0.0f else nextZ2
    return y
  }

  companion object {
    private const val DENORMAL_THRESHOLD = 1.0e-18f
  }
}

package io.github.shumxin.liuli.core.motion

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Closed-form damped harmonic oscillator spring parameters matching the Liquid Glass engine.
 *
 * @param omega Natural angular frequency in rad/s (higher = faster).
 * @param zeta Damping ratio (`< 1` underdamped bounce, `~1` critically damped).
 */
data class LiuliSpringParams(
  val omega: Float,
  val zeta: Float,
)

/**
 * Mutable 1D spring state stepped frame-by-frame with exact analytic integration.
 */
class LiuliDampedSpring(
  var value: Float = 0f,
  var velocity: Float = 0f,
) {
  fun snapTo(target: Float) {
    value = target
    velocity = 0f
  }

  /**
   * Advances this spring toward [target] over [dtSeconds] and returns `true` while still moving.
   */
  fun step(target: Float, params: LiuliSpringParams, dtSeconds: Float): Boolean {
    val dt = dtSeconds.coerceIn(0f, 0.05f)
    val d = value - target
    val omega = params.omega.toDouble()
    val zeta = params.zeta.toDouble()
    if (zeta > 0.9995) {
      val b = velocity + omega * d
      val e = exp(-omega * dt)
      value = (target + (d + b * dt) * e).toFloat()
      velocity = ((velocity - omega * b * dt) * e).toFloat()
    } else {
      val wd = omega * sqrt(1.0 - zeta * zeta)
      val b = (velocity + zeta * omega * d) / wd
      val e = exp(-zeta * omega * dt)
      val cosTerm = cos(wd * dt)
      val sinTerm = sin(wd * dt)
      val x = (d * cosTerm + b * sinTerm) * e
      value = (target + x).toFloat()
      velocity = (e * wd * (b * cosTerm - d * sinTerm) - zeta * omega * x).toFloat()
    }

    val scale = max(1f, abs(target))
    val settled = abs(value - target) < 5e-4f * scale && abs(velocity) < 0.005f * scale
    if (settled) {
      value = target
      velocity = 0f
    }
    return !settled
  }
}

/**
 * Canonical spring constants calibrated to the Liquid Glass optical engine (`SPRINGS`).
 */
object LiuliEngineSprings {
  val Press = LiuliSpringParams(omega = 16f, zeta = 0.6f)
  val Slide = LiuliSpringParams(omega = 14f, zeta = 0.75f)
  val Drag = LiuliSpringParams(omega = 40f, zeta = 0.999f)
  val DropletOut = LiuliSpringParams(omega = 5f, zeta = 0.72f)
  val DropletIn = LiuliSpringParams(omega = 13f, zeta = 0.7f)
}

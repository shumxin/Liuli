package io.github.shumxin.liuli.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.github.shumxin.liuli.core.optics.LiuliSearchDropletRender
import io.github.shumxin.liuli.core.optics.LiuliSearchGlassState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Exact single-droplet pinch spring & geometry constants ported from `glass-input.tsx`,
 * `glass-layer.tsx` (`DROPLET_GAP`, `bridge`, `dip`), and `engine.ts` (`SPRINGS.dropletOut/In`).
 */
internal object LiuliInputDropletTokens {
  val DropletOut = LiuliSearchSpringSpec(omega = 5f, zeta = 0.72f)
  val DropletIn = LiuliSearchSpringSpec(omega = 13f, zeta = 0.70f)

  const val DropletGapRatio: Float = 0.25f
  const val MaxOvershoot: Float = 1.06f
  const val BridgeRatio: Float = 0.34f
  const val CrossDelayOutMs: Int = 150
  const val CrossDurationOutMs: Int = 300
  const val CrossDurationInMs: Int = 150
  const val CrossMinScale: Float = 0.40f
  const val CrossMaxAlpha: Float = 0.70f
  const val CrossMaxBlurDp: Float = 6f
}

@Immutable
internal data class LiuliInputDropletFrame(
  val bodyPullPx: Float,
  val progress: Float,
  val bridgeSoftnessPx: Float,
  val glassState: LiuliSearchGlassState,
)

/**
 * Pure-Kotlin physics engine driving `GlassInput`'s single clear-button droplet pinch-off:
 * - Separating (`apart = true`): `dropletOut (ω=5, ζ=0.72)` slowly pulls the field's trailing edge
 *   leftward by `1.25 × H` while the circular droplet stays anchored at the host's right edge,
 *   forming a glowing `sminPoly` liquid bridge (`0.34 × H`) that snaps cleanly at `t ∈ [0.80, 1.0]`.
 * - Melting back (`apart = false`): `dropletIn (ω=13, ζ=0.70)` swiftly merges the body back over
 *   the droplet while `closing` clamps bridge softness to `4 × dip` (`hypot(H/2, pull/2) - H/2`)
 *   so the trailing end never bulges vertically above the field height.
 */
internal class LiuliInputDropletEngine {
  private val dropSpring = LiuliSearchSpring()
  private var closing: Float = 1f

  val progress: Float get() = dropSpring.value
  val closingFactor: Float get() = closing

  fun snap(apart: Boolean) {
    dropSpring.value = if (apart) 1f else 0f
    dropSpring.velocity = 0f
    closing = if (apart) 0f else 1f
  }

  /**
   * Advances the single-droplet spring and `closing` bridge damper by [dtSec] (`<= 1/30s`).
   * Returns `true` while still animating, `false` once settled.
   */
  fun step(
    dtSec: Float,
    apart: Boolean,
    reducedMotion: Boolean = false,
  ): Boolean {
    if (reducedMotion) {
      snap(apart)
      return false
    }
    val dt = dtSec.coerceIn(0.0005f, 1f / 30f)
    var moving = stepExactSpring(
      spring = dropSpring,
      target = if (apart) 1f else 0f,
      spec = if (apart) LiuliInputDropletTokens.DropletOut else LiuliInputDropletTokens.DropletIn,
      dt = dt,
    )
    val prevClosing = closing
    closing = (closing + (if (apart) -1f else 1f) * dt * 12f).coerceIn(0f, 1f)
    if (abs(closing - prevClosing) > 0.001f) {
      moving = true
    }
    return moving
  }

  fun snapshot(
    fullWidthPx: Float,
    heightPx: Float,
    tintAlpha: Float,
    tintColor: Color = Color.Unspecified,
  ): LiuliInputDropletFrame {
    val safeH = max(heightPx, 2f)
    val safeW = max(fullWidthPx, safeH)
    val halfH = safeH * 0.5f

    val t = dropSpring.value.coerceIn(0f, LiuliInputDropletTokens.MaxOvershoot)
    val pullPx = safeH * (1f + LiuliInputDropletTokens.DropletGapRatio) * t
    val bodyHalfW = max((safeW - pullPx) * 0.5f, halfH)
    val bodyRadius = min(halfH, bodyHalfW)

    // Exact glass-layer.tsx lines 923-927 & 962:
    // Bridge opens as droplet leaves and snaps clean once separated; on melt-in, clamped to 4*dip
    // so the overlapping droplet never swells the capsule end taller than the field itself.
    val bridge = safeH *
      LiuliInputDropletTokens.BridgeRatio *
      smoothstep(0f, 0.15f, t) *
      (1f - smoothstep(0.80f, 1f, t))
    val dip = hypot(halfH, pullPx * 0.5f) - halfH
    val softness = lerp(bridge, min(bridge, 4f * dip), closing)

    val droplets = if (t > 0.001f) {
      listOf(
        LiuliSearchDropletRender(
          cx = safeW - halfH,
          cy = halfH,
          radius = halfH,
          softness = softness,
        ),
      )
    } else {
      emptyList()
    }

    return LiuliInputDropletFrame(
      bodyPullPx = pullPx,
      progress = t.coerceIn(0f, 1f),
      bridgeSoftnessPx = softness,
      glassState = LiuliSearchGlassState(
        bodyCx = bodyHalfW,
        bodyCy = halfH,
        bodyHx = bodyHalfW,
        bodyHy = halfH,
        bodyRadius = bodyRadius,
        restHeightPx = safeH,
        droplets = droplets,
        tintAlpha = tintAlpha,
        tintColor = tintColor,
      ),
    )
  }

  private fun stepExactSpring(
    spring: LiuliSearchSpring,
    target: Float,
    spec: LiuliSearchSpringSpec,
    dt: Float,
  ): Boolean {
    val x0 = spring.value - target
    val v0 = spring.velocity
    val w = spec.omega
    val z = spec.zeta

    val newX: Float
    val newV: Float
    if (z < 0.9999f) {
      val wd = w * sqrt(1f - z * z)
      val decay = exp(-z * w * dt)
      val cosT = cos(wd * dt)
      val sinT = sin(wd * dt)
      val c2 = (v0 + z * w * x0) / wd
      newX = decay * (x0 * cosT + c2 * sinT)
      newV = decay * ((c2 * wd - z * w * x0) * cosT - (x0 * wd + z * w * c2) * sinT)
    } else if (z > 1.0001f) {
      val s = w * sqrt(z * z - 1f)
      val r1 = -z * w + s
      val r2 = -z * w - s
      val c1 = (v0 - r2 * x0) / (r1 - r2)
      val c2 = x0 - c1
      val e1 = exp(r1 * dt)
      val e2 = exp(r2 * dt)
      newX = c1 * e1 + c2 * e2
      newV = c1 * r1 * e1 + c2 * r2 * e2
    } else {
      val decay = exp(-w * dt)
      val c2 = v0 + w * x0
      newX = decay * (x0 + c2 * dt)
      newV = decay * (c2 - w * (x0 + c2 * dt))
    }

    if (abs(newX) < 0.0008f && abs(newV) < 0.004f) {
      spring.value = target
      spring.velocity = 0f
      return false
    }
    spring.value = target + newX
    spring.velocity = newV
    return true
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

  private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val denom = edge1 - edge0
    if (denom <= 1e-5f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / denom).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }
}

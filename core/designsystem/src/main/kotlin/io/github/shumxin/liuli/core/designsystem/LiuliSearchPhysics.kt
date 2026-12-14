package io.github.shumxin.liuli.core.designsystem

import androidx.compose.runtime.Immutable
import io.github.shumxin.liuli.core.optics.LiuliSearchDropletRender
import io.github.shumxin.liuli.core.optics.LiuliSearchGlassState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Exact `BUD` + `SEARCH` spring & geometry constants ported from `glass-search.tsx` / `engine.ts`.
 */
internal object LiuliSearchBudTokens {
  val BudBody = LiuliSearchSpringSpec(omega = 9f, zeta = 0.6f)
  val BudOut = LiuliSearchSpringSpec(omega = 10.8f, zeta = 0.75f)
  val BudIn = LiuliSearchSpringSpec(omega = 31.46f, zeta = 1.0f)

  const val WaitSeconds: Float = 0.117f
  const val LeadSeconds: Float = 0.05f
  const val StaggerSeconds: Float = 0.02f
  const val FromRatio: Float = 0.5f
  const val SeedScale: Float = 0.35f
  const val GrownEnd: Float = 0.55f
  const val GrownStep: Float = 0.05f
  const val Overshoot: Float = 0.06f
  const val SoftnessRatio: Float = 0.26f
  const val MeltMs: Long = 91L

  const val IconFrom: Float = 0.70f
  const val IconTo: Float = 0.99f
  const val IconMinScale: Float = 0.40f
  const val IconMaxBlurDp: Float = 7f
  const val MaxDroplets: Int = 4
}

internal data class LiuliSearchSpringSpec(
  val omega: Float,
  val zeta: Float,
)

internal class LiuliSearchSpring(
  var value: Float = 0f,
  var velocity: Float = 0f,
)

/**
 * Per-droplet UI overlay snapshot derived from [LiuliSearchBudEngine] on the same frame as the
 * AGSL shader geometry so each icon rides and focuses in exact lockstep with its glass droplet.
 */
@Immutable
internal data class LiuliSearchBudDropletFrame(
  val index: Int,
  val centerX: Float,
  val centerY: Float,
  val radius: Float,
  val softness: Float,
  val sizeScale: Float,
  val progress: Float,
  val iconAlpha: Float,
  val iconScale: Float,
  val iconBlurFraction: Float,
)

@Immutable
internal data class LiuliSearchBudFrame(
  val bodyPullPx: Float,
  val glassState: LiuliSearchGlassState,
  val droplets: List<LiuliSearchBudDropletFrame>,
)

/**
 * Pure-Kotlin physics engine driving `GlassSearch`'s unified multi-droplet budding motion:
 * - Search bar pulls back first (`BudBody`), then up to 4 layer droplets bud out in staggered
 *   succession (`WaitSeconds`, `LeadSeconds`, `StaggerSeconds`, `BudOut`) through a smooth-min
 *   liquid neck (`SoftnessRatio`) that snaps cleanly as each droplet lands.
 * - Each droplet's icon fades up, scales `0.40 -> 1.0`, and clears from `7dp` blur across
 *   `d = 0.70 .. 0.99`.
 * - On melt-in (`apart = false`), all springs switch to critically damped `BudIn` while `closing`
 *   damps bridge softness (`1 - 0.6 * closing`) so the field's trailing end never bulges.
 */
internal class LiuliSearchBudEngine {
  private val bodySpring = LiuliSearchSpring()
  private val budSprings = Array(LiuliSearchBudTokens.MaxDroplets) { LiuliSearchSpring() }
  private var budClock: Float = 0f
  private var closing: Float = 1f

  val bodyProgress: Float get() = bodySpring.value
  fun dropletProgress(index: Int): Float = budSprings.getOrNull(index)?.value ?: 0f

  fun snap(apart: Boolean, dropletCount: Int) {
    val count = dropletCount.coerceIn(0, LiuliSearchBudTokens.MaxDroplets)
    val goal = if (apart && count > 0) 1f else 0f
    bodySpring.value = goal
    bodySpring.velocity = 0f
    for (i in 0 until LiuliSearchBudTokens.MaxDroplets) {
      budSprings[i].value = if (i < count) goal else 0f
      budSprings[i].velocity = 0f
    }
    budClock = if (apart && count > 0) 1f else 0f
    closing = if (apart && count > 0) 0f else 1f
  }

  /**
   * Advances body & droplet springs by [dtSec] (clamped to `<= 1/30s`).
   * Returns `true` while any spring, stagger timer, or closing damper is still active.
   */
  fun step(
    dtSec: Float,
    apart: Boolean,
    dropletCount: Int,
    reducedMotion: Boolean = false,
  ): Boolean {
    val count = dropletCount.coerceIn(0, LiuliSearchBudTokens.MaxDroplets)
    if (reducedMotion) {
      snap(apart, count)
      return false
    }
    val dt = dtSec.coerceIn(0.0005f, 1f / 30f)
    val activeApart = apart && count > 0

    var moving = stepExactSpring(
      spring = bodySpring,
      target = if (activeApart) 1f else 0f,
      spec = if (activeApart) LiuliSearchBudTokens.BudBody else LiuliSearchBudTokens.BudIn,
      dt = dt,
    )

    budClock = if (activeApart) budClock + dt else 0f
    for (i in 0 until LiuliSearchBudTokens.MaxDroplets) {
      val launchAt = LiuliSearchBudTokens.WaitSeconds +
        if (i > 0) LiuliSearchBudTokens.LeadSeconds + (i - 1) * LiuliSearchBudTokens.StaggerSeconds else 0f
      val out = activeApart && i < count && budClock >= launchAt
      val springMoving = stepExactSpring(
        spring = budSprings[i],
        target = if (out) 1f else 0f,
        spec = if (out) LiuliSearchBudTokens.BudOut else LiuliSearchBudTokens.BudIn,
        dt = dt,
      )
      if (springMoving || (activeApart && i < count && !out)) {
        moving = true
      }
    }

    val prevClosing = closing
    closing = (closing + (if (activeApart) -1f else 1f) * dt * 12f).coerceIn(0f, 1f)
    if (abs(closing - prevClosing) > 0.001f) {
      moving = true
    }

    return moving
  }

  fun snapshot(
    fullWidthPx: Float,
    currentHeightPx: Float,
    restHeightPx: Float,
    gapPx: Float,
    cornerRadiusPx: Float,
    dropletCount: Int,
    tintAlpha: Float,
  ): LiuliSearchBudFrame {
    val count = dropletCount.coerceIn(0, LiuliSearchBudTokens.MaxDroplets)
    val safeW = max(fullWidthPx, restHeightPx)
    val safeH = max(currentHeightPx, restHeightPx)
    val budPullTotal = count * (restHeightPx + gapPx)
    val t = bodySpring.value.coerceIn(0f, 1.2f)
    val pullPx = budPullTotal * t

    val bodyHalfW = max((safeW - pullPx) * 0.5f, restHeightPx * 0.5f)
    val bodyHalfH = safeH * 0.5f
    val bodyRadius = min(cornerRadiusPx, min(bodyHalfW, bodyHalfH))

    val dropletFrames = ArrayList<LiuliSearchBudDropletFrame>(count)
    val shaderDroplets = ArrayList<LiuliSearchDropletRender>(count)

    if (count > 0) {
      val firstRestCx = safeW - (count - 1) * (restHeightPx + gapPx) - restHeightPx * 0.5f
      val cy = restHeightPx * 0.5f
      val iconSpan = max(0.01f, LiuliSearchBudTokens.IconTo - LiuliSearchBudTokens.IconFrom)

      for (i in 0 until count) {
        val restCx = safeW - (count - 1 - i) * (restHeightPx + gapPx) - restHeightPx * 0.5f
        val rawD = budSprings[i].value
        val d = min(rawD, 1f + LiuliSearchBudTokens.Overshoot)
        val grownLimit = min(1f, LiuliSearchBudTokens.GrownEnd + i * LiuliSearchBudTokens.GrownStep)
        val sizeScale = lerp(
          LiuliSearchBudTokens.SeedScale,
          1f,
          smoothstep(0f, grownLimit, d),
        )
        val startCx = lerp(firstRestCx, restCx, LiuliSearchBudTokens.FromRatio)
        val cx = lerp(startCx, restCx, d)
        val radius = (restHeightPx * 0.5f) * sizeScale
        val bridgeSoft = if (d > 0.001f) {
          restHeightPx *
            LiuliSearchBudTokens.SoftnessRatio *
            smoothstep(0f, 0.15f, d) *
            (1f - smoothstep(0.80f, 1f, d)) *
            (1f - 0.6f * closing)
        } else {
          0f
        }

        val dClamped = d.coerceIn(0f, 1f)
        val focus = ((dClamped - LiuliSearchBudTokens.IconFrom) / iconSpan).coerceIn(0f, 1f)
        val iconScale = LiuliSearchBudTokens.IconMinScale + (1f - LiuliSearchBudTokens.IconMinScale) * focus

        dropletFrames.add(
          LiuliSearchBudDropletFrame(
            index = i,
            centerX = cx,
            centerY = cy,
            radius = radius,
            softness = bridgeSoft,
            sizeScale = sizeScale,
            progress = dClamped,
            iconAlpha = focus,
            iconScale = iconScale,
            iconBlurFraction = 1f - focus,
          ),
        )

        if (d > 0.001f) {
          shaderDroplets.add(
            LiuliSearchDropletRender(
              cx = cx,
              cy = cy,
              radius = radius,
              softness = bridgeSoft,
            ),
          )
        }
      }
    }

    val glassState = LiuliSearchGlassState(
      bodyCx = bodyHalfW,
      bodyCy = bodyHalfH,
      bodyHx = bodyHalfW,
      bodyHy = bodyHalfH,
      bodyRadius = bodyRadius,
      restHeightPx = restHeightPx,
      droplets = shaderDroplets,
      tintAlpha = tintAlpha,
    )

    return LiuliSearchBudFrame(
      bodyPullPx = pullPx,
      glassState = glassState,
      droplets = dropletFrames,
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

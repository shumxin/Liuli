package io.github.shumxin.liuli.core.optics

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * Corner curvature style for [ContinuousRoundedCornerShape].
 */
enum class LiuliCornerStyle {
  /** G2 curvature-continuous (squircle / iOS-like) corner lead-ins. */
  Continuous,
  /** Pure circular quarter-arc corners matching `sdRoundedRect` directly. */
  Circular,
}

/**
 * Apple-style G2 curvature-continuous rounded rectangle / capsule shape.
 *
 * - For capsules (`r >= min(w, h) / 2`) or pure circles, produces an exact [Outline.Rounded]
 *   stadium so the AGSL/SkSL `sdRoundedRect` rim and bevel align pixel-for-pixel without clipping.
 * - For non-capsule continuous corners, uses exact circular corner arcs joined to straight edges
 *   by curvature-continuous (G2) cubic Bézier lead-ins (smoothing = 0.6).
 */
@Immutable
data class ContinuousRoundedCornerShape(
  val cornerRadius: Dp,
  val style: LiuliCornerStyle = LiuliCornerStyle.Continuous,
) : Shape {

  fun resolveRadiusPx(size: Size, density: Density): Float {
    val raw = with(density) { cornerRadius.toPx() }
    val maxR = min(size.width, size.height) * 0.5f
    return raw.coerceIn(0f, maxR)
  }

  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    if (size.width <= 0f || size.height <= 0f) {
      return Outline.Rectangle(size.toRect())
    }
    val maxR = min(size.width, size.height) * 0.5f
    val r = if (cornerRadius >= CAPSULE_THRESHOLD) {
      maxR
    } else {
      with(density) { cornerRadius.toPx() }.coerceIn(0f, maxR)
    }
    if (r <= 0.5f) {
      return Outline.Rectangle(size.toRect())
    }
    val isCapsule = r >= maxR - 0.5f
    if (style == LiuliCornerStyle.Circular || isCapsule) {
      return Outline.Rounded(
        RoundRect(
          left = 0f,
          top = 0f,
          right = size.width,
          bottom = size.height,
          cornerRadius = CornerRadius(r, r),
        ),
      )
    }
    return Outline.Generic(
      buildContinuousRoundedRectPath(
        width = size.width,
        height = size.height,
        tl = r,
        tr = r,
        br = r,
        bl = r,
      ),
    )
  }

  companion object {
    private val CAPSULE_THRESHOLD = 4096.dp

    val Capsule: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(
      cornerRadius = 9999.dp,
      style = LiuliCornerStyle.Continuous,
    )
  }
}

/**
 * G2 curvature-continuous rounded rectangle with independent per-corner radii.
 * Automatically mirrors start/end in RTL layouts.
 */
@Immutable
data class UnevenContinuousRoundedCornerShape(
  val topStart: Dp = 0.dp,
  val topEnd: Dp = 0.dp,
  val bottomEnd: Dp = 0.dp,
  val bottomStart: Dp = 0.dp,
  val style: LiuliCornerStyle = LiuliCornerStyle.Continuous,
) : Shape {

  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    if (size.width <= 0f || size.height <= 0f) {
      return Outline.Rectangle(size.toRect())
    }
    val maxR = min(size.width, size.height) * 0.5f
    val ts = with(density) { topStart.toPx() }.coerceIn(0f, maxR)
    val te = with(density) { topEnd.toPx() }.coerceIn(0f, maxR)
    val be = with(density) { bottomEnd.toPx() }.coerceIn(0f, maxR)
    val bs = with(density) { bottomStart.toPx() }.coerceIn(0f, maxR)

    val tl = if (layoutDirection == LayoutDirection.Ltr) ts else te
    val tr = if (layoutDirection == LayoutDirection.Ltr) te else ts
    val br = if (layoutDirection == LayoutDirection.Ltr) be else bs
    val bl = if (layoutDirection == LayoutDirection.Ltr) bs else be

    if (tl <= 0.5f && tr <= 0.5f && br <= 0.5f && bl <= 0.5f) {
      return Outline.Rectangle(size.toRect())
    }
    val isUniformCapsule = tl >= maxR - 0.5f && tr >= maxR - 0.5f && br >= maxR - 0.5f && bl >= maxR - 0.5f
    if (style == LiuliCornerStyle.Circular || isUniformCapsule) {
      return Outline.Rounded(
        RoundRect(
          left = 0f,
          top = 0f,
          right = size.width,
          bottom = size.height,
          topLeftCornerRadius = CornerRadius(tl, tl),
          topRightCornerRadius = CornerRadius(tr, tr),
          bottomRightCornerRadius = CornerRadius(br, br),
          bottomLeftCornerRadius = CornerRadius(bl, bl),
        ),
      )
    }
    return Outline.Generic(
      buildContinuousRoundedRectPath(
        width = size.width,
        height = size.height,
        tl = tl,
        tr = tr,
        br = br,
        bl = bl,
      ),
    )
  }
}

/**
 * Exact G2 continuous rounded rectangle path (Apple/Figma corner smoothing = 0.6).
 *
 * Each corner keeps a true circular central arc of radius `r` and connects smoothly to the
 * adjacent straight edges via two zero-entry-curvature cubic Bézier segments. Whenever a corner
 * approaches half an edge length (e.g. a capsule or tightly rounded pill), its smoothing smoothly
 * tapers to 0 so the arc never pinches inward or clips the optical rim.
 */
private fun buildContinuousRoundedRectPath(
  width: Float,
  height: Float,
  tl: Float,
  tr: Float,
  br: Float,
  bl: Float,
): Path {
  val halfW = width * 0.5f
  val halfH = height * 0.5f

  data class CornerMetrics(
    val r: Float,
    val effS: Float,
    val p: Float,
    val qx: Float,
    val p1: Float,
    val ax: Float,
    val ay: Float,
    val betaDeg: Float,
    val arcSweepDeg: Float,
  )

  fun metricsFor(rawR: Float): CornerMetrics {
    val r = rawR.coerceIn(0f, min(halfW, halfH))
    if (r <= 0.5f) {
      return CornerMetrics(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    }
    val maxS = min(halfW / r - 1f, halfH / r - 1f).coerceIn(0f, 1f)
    val effS = min(0.6f, maxS)
    if (effS <= 0.02f) {
      return CornerMetrics(r, 0f, r, r, r, r, 0f, 0f, 90f)
    }
    val p = r * (1f + effS)
    val beta = (PI.toFloat() * 0.25f) * effS
    val sinB = sin(beta)
    val cosB = cos(beta)
    val ax = r * (1f - sinB)
    val ay = r * (1f - cosB)
    val t = r * tan(beta * 0.5f)
    val qx = ax + t * cosB
    val p1 = p + (qx - p) * 0.55f
    val betaDeg = 45f * effS
    val arcSweepDeg = 90f - 2f * betaDeg
    return CornerMetrics(r, effS, p, qx, p1, ax, ay, betaDeg, arcSweepDeg)
  }

  val cTL = metricsFor(tl)
  val cTR = metricsFor(tr)
  val cBR = metricsFor(br)
  val cBL = metricsFor(bl)

  return Path().apply {
    moveTo(cTL.p, 0f)

    // Top edge -> Top-right corner
    lineTo(width - cTR.p, 0f)
    if (cTR.r > 0.5f) {
      if (cTR.effS > 0.02f) {
        cubicTo(
          width - cTR.p1, 0f,
          width - cTR.qx, 0f,
          width - cTR.ax, cTR.ay,
        )
        arcTo(
          rect = Rect(width - 2f * cTR.r, 0f, width, 2f * cTR.r),
          startAngleDegrees = -90f + cTR.betaDeg,
          sweepAngleDegrees = cTR.arcSweepDeg,
          forceMoveTo = false,
        )
        cubicTo(
          width, cTR.qx,
          width, cTR.p1,
          width, cTR.p,
        )
      } else {
        arcTo(
          rect = Rect(width - 2f * cTR.r, 0f, width, 2f * cTR.r),
          startAngleDegrees = -90f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
      }
    }

    // Right edge -> Bottom-right corner
    lineTo(width, height - cBR.p)
    if (cBR.r > 0.5f) {
      if (cBR.effS > 0.02f) {
        cubicTo(
          width, height - cBR.p1,
          width, height - cBR.qx,
          width - cBR.ay, height - cBR.ax,
        )
        arcTo(
          rect = Rect(width - 2f * cBR.r, height - 2f * cBR.r, width, height),
          startAngleDegrees = cBR.betaDeg,
          sweepAngleDegrees = cBR.arcSweepDeg,
          forceMoveTo = false,
        )
        cubicTo(
          width - cBR.qx, height,
          width - cBR.p1, height,
          width - cBR.p, height,
        )
      } else {
        arcTo(
          rect = Rect(width - 2f * cBR.r, height - 2f * cBR.r, width, height),
          startAngleDegrees = 0f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
      }
    }

    // Bottom edge -> Bottom-left corner
    lineTo(cBL.p, height)
    if (cBL.r > 0.5f) {
      if (cBL.effS > 0.02f) {
        cubicTo(
          cBL.p1, height,
          cBL.qx, height,
          cBL.ax, height - cBL.ay,
        )
        arcTo(
          rect = Rect(0f, height - 2f * cBL.r, 2f * cBL.r, height),
          startAngleDegrees = 90f + cBL.betaDeg,
          sweepAngleDegrees = cBL.arcSweepDeg,
          forceMoveTo = false,
        )
        cubicTo(
          0f, height - cBL.qx,
          0f, height - cBL.p1,
          0f, height - cBL.p,
        )
      } else {
        arcTo(
          rect = Rect(0f, height - 2f * cBL.r, 2f * cBL.r, height),
          startAngleDegrees = 90f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
      }
    }

    // Left edge -> Top-left corner
    lineTo(0f, cTL.p)
    if (cTL.r > 0.5f) {
      if (cTL.effS > 0.02f) {
        cubicTo(
          0f, cTL.p1,
          0f, cTL.qx,
          cTL.ay, cTL.ax,
        )
        arcTo(
          rect = Rect(0f, 0f, 2f * cTL.r, 2f * cTL.r),
          startAngleDegrees = 180f + cTL.betaDeg,
          sweepAngleDegrees = cTL.arcSweepDeg,
          forceMoveTo = false,
        )
        cubicTo(
          cTL.qx, 0f,
          cTL.p1, 0f,
          cTL.p, 0f,
        )
      } else {
        arcTo(
          rect = Rect(0f, 0f, 2f * cTL.r, 2f * cTL.r),
          startAngleDegrees = 180f,
          sweepAngleDegrees = 90f,
          forceMoveTo = false,
        )
      }
    }

    close()
  }
}

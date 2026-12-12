package io.github.shumxin.liquidglass.core.optics

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Superellipse ($L_p$) continuous-curvature rounded rectangle shape matching Apple's
 * continuous corners (`style: .continuous`) and the AGSL `sdSuperellipse` kernel.
 *
 * @param cornerRadius Desired corner radius (automatically clamped to `min(width, height) / 2`).
 * @param exponent Superellipse exponent (`2.0f` = circular, `2.6f` = Apple-like squircle, `4.0f` = tight squircle).
 */
@Immutable
data class ContinuousRoundedCornerShape(
  val cornerRadius: Dp,
  val exponent: Float = 2.6f,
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
    val r = resolveRadiusPx(size, density)
    if (r <= 0.5f) {
      return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
    }
    val p = exponent.coerceAtLeast(2f)
    if (p <= 2.05f) {
      return Outline.Rounded(
        RoundRect(
          left = 0f,
          top = 0f,
          right = size.width,
          bottom = size.height,
          cornerRadius = CornerRadius(r, r),
        )
      )
    }
    return Outline.Generic(buildSuperellipsePath(size.width, size.height, r, p))
  }

  companion object {
    val Capsule = ContinuousRoundedCornerShape(cornerRadius = 9999.dp, exponent = 2.6f)
  }
}

/**
 * Builds a smooth closed Path for a superellipse-cornered rectangle using dense polar corner arcs.
 */
internal fun buildSuperellipsePath(
  width: Float,
  height: Float,
  radius: Float,
  exponent: Float,
  segmentsPerCorner: Int = 18,
): Path {
  val path = Path()
  val r = radius.coerceIn(0f, min(width, height) * 0.5f)
  val invP = 2.0 / exponent.toDouble()

  fun cornerPoint(cx: Float, cy: Float, angleRad: Double): Pair<Float, Float> {
    val c = cos(angleRad)
    val s = sin(angleRad)
    val x = cx + r * (if (c >= 0) 1.0 else -1.0) * abs(c).pow(invP)
    val y = cy + r * (if (s >= 0) 1.0 else -1.0) * abs(s).pow(invP)
    return x.toFloat() to y.toFloat()
  }

  val halfPi = PI * 0.5
  // Top-right, bottom-right, bottom-left, top-left centers
  val corners = arrayOf(
    Triple(width - r, r, -halfPi),
    Triple(width - r, height - r, 0.0),
    Triple(r, height - r, halfPi),
    Triple(r, r, PI),
  )

  var started = false
  for ((cx, cy, startAngle) in corners) {
    for (i in 0..segmentsPerCorner) {
      val t = i.toDouble() / segmentsPerCorner.toDouble()
      val (px, py) = cornerPoint(cx, cy, startAngle + t * halfPi)
      if (!started) {
        path.moveTo(px, py)
        started = true
      } else {
        path.lineTo(px, py)
      }
    }
  }
  path.close()
  return path
}

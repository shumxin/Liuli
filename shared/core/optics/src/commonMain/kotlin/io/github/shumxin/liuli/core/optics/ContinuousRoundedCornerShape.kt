package io.github.shumxin.liuli.core.optics

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle
import kotlin.math.min

/** Alias preserving compatibility with existing `LiuliCornerStyle` references. */
typealias LiuliCornerStyle = RoundedCornerStyle

/**
 * Resolves the platform-safe corner style: on Android API 26-32 and HarmonyOS (`ohosArm64`
 * ovCompose Skia Ganesh without MSAA), `Outline.Generic(Path)` clips are rasterized as 1-bit
 * stencil masks without anti-aliasing, producing visible staircase jaggies. On those platforms
 * [RoundedCornerStyle.Continuous] degrades to [RoundedCornerStyle.Circular] (`Outline.Rounded`)
 * so the compositor uses hardware analytic RRect anti-aliasing (`clipRRect` / `drawRRect`).
 * Android API 33+ and JVM unit tests keep the requested G2 continuous curvature style.
 */
internal expect fun resolveEffectiveCornerStyle(style: RoundedCornerStyle): RoundedCornerStyle

/**
 * G2 continuous-curvature rounded rectangle shape backed by vendored Kyant0/Shapes
 * (`com.kyant.shapes.RoundedRectangle` / `Capsule`), producing exact 3-segment cubic Bézier
 * corners matching Apple's `.continuous` corner geometry on Android API 33+.
 *
 * @param cornerRadius Desired corner radius (automatically clamped to `min(width, height) / 2`).
 * @param style Corner curvature style ([RoundedCornerStyle.Continuous] by default for G2 curves,
 *   or [RoundedCornerStyle.Circular] for circular arcs). Automatically degrades to
 *   [RoundedCornerStyle.Circular] on Android API 26-32 and HarmonyOS (`ohosArm64`) for smooth
 *   hardware anti-aliased rounded outlines.
 */
@Immutable
data class ContinuousRoundedCornerShape(
  val cornerRadius: Dp,
  val style: RoundedCornerStyle = RoundedCornerStyle.Continuous,
) : Shape {

  internal val effectiveStyle: RoundedCornerStyle = resolveEffectiveCornerStyle(style)

  private val delegate: Shape = if (cornerRadius >= CAPSULE_THRESHOLD) {
    Capsule(style = effectiveStyle)
  } else {
    RoundedRectangle(cornerRadius = cornerRadius, style = effectiveStyle)
  }

  fun resolveRadiusPx(size: Size, density: Density): Float {
    val raw = with(density) { cornerRadius.toPx() }
    val maxR = min(size.width, size.height) * 0.5f
    return raw.coerceIn(0f, maxR)
  }

  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline = delegate.createOutline(size, layoutDirection, density)

  companion object {
    private val CAPSULE_THRESHOLD = 4096.dp

    val Capsule = ContinuousRoundedCornerShape(
      cornerRadius = 9999.dp,
      style = RoundedCornerStyle.Continuous,
    )
  }
}

/**
 * G2 continuous-curvature rounded rectangle with independent per-corner radii, backed by
 * `com.kyant.shapes.UnevenRoundedRectangle`. Automatically mirrors start/end in RTL layouts.
 * On Android API 26-32 [RoundedCornerStyle.Continuous] automatically degrades to
 * [RoundedCornerStyle.Circular] for hardware anti-aliased outlines.
 */
@Immutable
data class UnevenContinuousRoundedCornerShape(
  val topStart: Dp = 0.dp,
  val topEnd: Dp = 0.dp,
  val bottomEnd: Dp = 0.dp,
  val bottomStart: Dp = 0.dp,
  val style: RoundedCornerStyle = RoundedCornerStyle.Continuous,
) : Shape {

  private val delegate = UnevenRoundedRectangle(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
    style = resolveEffectiveCornerStyle(style),
  )

  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline = delegate.createOutline(size, layoutDirection, density)
}

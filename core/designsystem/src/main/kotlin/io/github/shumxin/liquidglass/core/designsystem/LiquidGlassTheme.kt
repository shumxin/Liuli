package io.github.shumxin.liquidglass.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.shumxin.liquidglass.core.model.GlassAccessibility
import io.github.shumxin.liquidglass.core.model.GlassPerformanceMode
import io.github.shumxin.liquidglass.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liquidglass.core.optics.LocalGlassAccessibility
import io.github.shumxin.liquidglass.core.optics.LocalGlassPerformanceMode

/**
 * Color tokens calibrated for dark-first & light-mode Liquid Glass legibility
 * (incorporating Liquid-Glass-Design-Spec luminous pastel accents and surface tiers).
 */
@Immutable
data class LiquidGlassColorScheme(
  val isDark: Boolean,
  val accentBlue: Color,
  val accentEmerald: Color,
  val accentAmber: Color,
  val accentViolet: Color,
  val accentCyan: Color,
  val accentCoral: Color,
  val inkPrimary: Color,
  val inkSecondary: Color,
  val inkTertiary: Color,
  val insetCard: Color,
  val insetCardReducedTransparency: Color,
  val hairline: Color,
  val trackInactive: Color,
  val surfaceBase: Color,
  val edgeFadeBase: Color,
) {
  companion object {
    val Dark = LiquidGlassColorScheme(
      isDark = true,
      accentBlue = Color(0xFF5C94FA),
      accentEmerald = Color(0xFF4CDB90),
      accentAmber = Color(0xFFFABE52),
      accentViolet = Color(0xFFAD8FFF),
      accentCyan = Color(0xFF52D1EB),
      accentCoral = Color(0xFFFF7A75),
      inkPrimary = Color(0xF5FFFFFF),
      inkSecondary = Color(0x9EFFFFFF),
      inkTertiary = Color(0x75FFFFFF),
      insetCard = Color(0x38000000),
      insetCardReducedTransparency = Color(0x66000000),
      hairline = Color(0x14FFFFFF),
      trackInactive = Color(0x4AFFFFFF),
      surfaceBase = Color(0xFF0D1017),
      edgeFadeBase = Color(0xFF0F1117),
    )

    val Light = LiquidGlassColorScheme(
      isDark = false,
      accentBlue = Color(0xFF007AFF),
      accentEmerald = Color(0xFF28B968),
      accentAmber = Color(0xFFE59500),
      accentViolet = Color(0xFF7B5CFA),
      accentCyan = Color(0xFF00A7CC),
      accentCoral = Color(0xFFFF3B30),
      inkPrimary = Color(0xE8111318),
      inkSecondary = Color(0x99111318),
      inkTertiary = Color(0x6E111318),
      insetCard = Color(0xADFFFFFF),
      insetCardReducedTransparency = Color(0xEBFFFFFF),
      hairline = Color(0x1A000000),
      trackInactive = Color(0x33000000),
      surfaceBase = Color(0xFFF2F4F8),
      edgeFadeBase = Color(0xFFF4F6FA),
    )
  }
}

/**
 * Converged continuous superellipse corner scale (`8 / 10 / 12 / 14 / 16 / 22 / 26 / capsule dp`).
 */
@Immutable
data class LiquidGlassShapes(
  val xs: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(8.dp),
  val sm: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(10.dp),
  val md: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(12.dp),
  val lg: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(14.dp),
  val xl: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(16.dp),
  val xxl: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(22.dp),
  val xxxl: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(26.dp),
  val capsule: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape.Capsule,
)

val LocalLiquidGlassColors = staticCompositionLocalOf { LiquidGlassColorScheme.Dark }
val LocalLiquidGlassShapes = staticCompositionLocalOf { LiquidGlassShapes() }

object LiquidGlassTheme {
  val colors: LiquidGlassColorScheme
    @Composable
    @ReadOnlyComposable
    get() = LocalLiquidGlassColors.current

  val shapes: LiquidGlassShapes
    @Composable
    @ReadOnlyComposable
    get() = LocalLiquidGlassShapes.current

  val performanceMode: GlassPerformanceMode
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassPerformanceMode.current

  val accessibility: GlassAccessibility
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassAccessibility.current
}

/**
 * Root theme provider propagating Liquid Glass tokens, performance policy, and accessibility flags.
 */
@Composable
fun LiquidGlassTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  colors: LiquidGlassColorScheme = if (darkTheme) LiquidGlassColorScheme.Dark else LiquidGlassColorScheme.Light,
  shapes: LiquidGlassShapes = LiquidGlassShapes(),
  performanceMode: GlassPerformanceMode = GlassPerformanceMode.Balanced,
  accessibility: GlassAccessibility = GlassAccessibility(),
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(
    LocalLiquidGlassColors provides colors,
    LocalLiquidGlassShapes provides shapes,
    LocalGlassPerformanceMode provides performanceMode,
    LocalGlassAccessibility provides accessibility,
    content = content,
  )
}

/**
 * Subtle legibility shadow for typography rendered directly on refractive glass.
 * Automatically disabled when `reduceTransparency` is active.
 */
@Composable
fun glassTextShadow(
  isDark: Boolean = LiquidGlassTheme.colors.isDark,
  accessibility: GlassAccessibility = LiquidGlassTheme.accessibility,
): Shadow? {
  if (accessibility.reduceTransparency) return null
  val density = LocalDensity.current
  return with(density) {
    Shadow(
      color = if (isDark) Color(0x52000000) else Color(0x73FFFFFF),
      offset = Offset(0f, 0.5.dp.toPx()),
      blurRadius = 2.dp.toPx(),
    )
  }
}

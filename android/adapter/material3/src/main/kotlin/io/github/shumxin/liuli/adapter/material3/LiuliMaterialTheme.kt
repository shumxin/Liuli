package io.github.shumxin.liuli.adapter.material3

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.shumxin.liuli.core.designsystem.LiuliColorScheme
import io.github.shumxin.liuli.core.designsystem.LiuliShapes
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode

/**
 * Maps a Material 3 [ColorScheme] (including Android 12+ dynamic wallpaper color schemes)
 * into a calibrated [LiuliColorScheme] preserving optical legibility across light and dark modes.
 *
 * Semantic emerald (success) and amber (warning) accents are preserved from Liuli's defaults
 * because Material 3 does not define dedicated success/warning color roles.
 */
fun ColorScheme.toLiuliColorScheme(
  darkTheme: Boolean = surface.luminance() < 0.5f,
): LiuliColorScheme {
  val defaults = if (darkTheme) LiuliColorScheme.Dark else LiuliColorScheme.Light
  return LiuliColorScheme(
    isDark = darkTheme,
    accentBlue = primary,
    accentEmerald = defaults.accentEmerald,
    accentAmber = defaults.accentAmber,
    accentViolet = tertiary,
    accentCyan = secondary,
    accentCoral = error,
    inkPrimary = onSurface.copy(alpha = if (darkTheme) 0.96f else 0.91f),
    inkSecondary = onSurfaceVariant.copy(alpha = if (darkTheme) 0.76f else 0.72f),
    inkTertiary = onSurfaceVariant.copy(alpha = 0.48f),
    insetCard = surfaceContainerHigh.copy(alpha = if (darkTheme) 0.48f else 0.76f),
    insetCardReducedTransparency = surfaceContainerHigh.copy(alpha = if (darkTheme) 0.86f else 0.94f),
    hairline = outlineVariant.copy(alpha = if (darkTheme) 0.34f else 0.40f),
    trackInactive = outline.copy(alpha = if (darkTheme) 0.36f else 0.30f),
    surfaceBase = background,
    edgeFadeBase = surface,
  )
}

/**
 * Bridges an enclosing Material 3 [MaterialTheme] into [LiuliTheme] and synchronizes Material 3's
 * [LocalContentColor] with [LiuliColorScheme.inkPrimary].
 *
 * Typical usage inside an existing Material 3 app:
 * ```kotlin
 * MaterialTheme(colorScheme = dynamicColorScheme) {
 *   LiuliMaterialTheme {
 *     // Mix Material 3 Text/Icon seamlessly with Liuli glass components
 *   }
 * }
 * ```
 */
@Composable
fun LiuliMaterialTheme(
  colorScheme: ColorScheme = MaterialTheme.colorScheme,
  darkTheme: Boolean = colorScheme.surface.luminance() < 0.5f,
  shapes: LiuliShapes = LiuliShapes(),
  performanceMode: LiuliPerformanceMode = LiuliPerformanceMode.Balanced,
  accessibility: LiuliAccessibility = LiuliAccessibility(),
  content: @Composable () -> Unit,
) {
  val liuliColors = remember(colorScheme, darkTheme) {
    colorScheme.toLiuliColorScheme(darkTheme = darkTheme)
  }

  LiuliTheme(
    darkTheme = darkTheme,
    colors = liuliColors,
    shapes = shapes,
    performanceMode = performanceMode,
    accessibility = accessibility,
  ) {
    ProvideLiuliMaterialContentColor(
      contentColor = liuliColors.inkPrimary,
      content = content,
    )
  }
}

/**
 * Provides Material 3's [LocalContentColor] so Material `Text` and `Icon` composables placed
 * inside Liuli glass shells automatically inherit readable contrast.
 */
@Composable
fun ProvideLiuliMaterialContentColor(
  contentColor: Color = LiuliTheme.colors.inkPrimary,
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(
    LocalContentColor provides contentColor,
    content = content,
  )
}

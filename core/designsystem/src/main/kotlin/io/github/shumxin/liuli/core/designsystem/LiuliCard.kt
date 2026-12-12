package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliOpticsSpec
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

const val LIULI_CARD_LIGHT_TINT: Float = 0.85f
const val LIULI_CARD_DARK_TINT: Float = 0.62f
const val LIULI_CARD_SATURATION: Float = 1.5f
val LIULI_CARD_DEFAULT_BLUR: Dp = 3.dp
val LIULI_CARD_DEFAULT_CORNER: Dp = 28.dp
val LIULI_CARD_DARK_BASE: Color = Color(0xFF282828)

/**
 * Pure style resolver for [LiuliCard] (unit-testable).
 *
 * Calibrated directly to Liquid Glass `CARD_OPTICS`:
 * - Clear mode: `3dp` frost, `1.5×` saturation, rim refraction pulling backdrop inward with zero
 *   chromatic dispersion and zero press swell; `85%` white tint in Light mode, `62%` `#282828`
 *   with a `0.95dp` 45% white hairline in Dark mode.
 * - Tinted mode: solid sculpted tinted glass using [containerColor].
 */
fun resolveLiuliCardStyle(
  material: LiuliButtonMaterial,
  isDark: Boolean,
  tint: Float? = null,
  blur: Dp = LIULI_CARD_DEFAULT_BLUR,
  containerColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  reduceTransparency: Boolean = false,
): LiuliStyle {
  if (material == LiuliButtonMaterial.Tinted) {
    val base = when {
      containerColor != Color.Unspecified -> containerColor
      isDark -> Color(0xFF1E293B)
      else -> Color(0xFF0EA5E9)
    }
    return LiuliStyle(
      variant = LiuliVariant.Regular,
      tintColor = base,
      separatesTint = false,
      rimStyle = LiuliRimStyle.Diagonal,
      optics = LiuliOpticsSpec.Regular.copy(
        blurRadius = 0.dp,
        dispersion = 0f,
        magnify = 0f,
        rimIntensity = 0.55f,
        fresnelIntensity = 0.45f,
        innerShade = 0.08f,
        causticStrength = 0.04f,
      ),
      shadowElevation = 14.dp,
      interactive = false,
      isTintedMaterial = true,
      borderColor = borderColor,
      borderWidth = 1.dp,
    )
  }

  val resolvedTintAlpha = when {
    reduceTransparency -> 0.96f
    tint != null -> tint.coerceIn(0f, 1f)
    isDark -> LIULI_CARD_DARK_TINT
    else -> LIULI_CARD_LIGHT_TINT
  }
  val baseTintRgb = if (isDark) LIULI_CARD_DARK_BASE else Color.White
  val resolvedBorder = when {
    borderColor != Color.Unspecified -> borderColor
    isDark -> Color.White.copy(alpha = 0.45f)
    else -> Color.Unspecified
  }

  return LiuliStyle(
    variant = LiuliVariant.Regular,
    tintColor = baseTintRgb.copy(alpha = resolvedTintAlpha),
    separatesTint = false,
    rimStyle = LiuliRimStyle.Field,
    optics = LiuliOpticsSpec(
      blurRadius = blur.coerceAtLeast(0.dp),
      refractionBand = 22.dp,
      refractionStrength = 0.85f,
      cornerExponent = 1.6f,
      dispersion = 0f,
      saturation = LIULI_CARD_SATURATION,
      rimIntensity = if (isDark) 0.35f else 0.14f,
      fresnelIntensity = if (isDark) 0.16f else 0.08f,
      mirrorStrength = 0f,
      causticStrength = 0f,
      innerShade = 0.025f,
      magnify = 0f,
      vastAreaThresholdPx = 1_200_000f,
    ),
    shadowElevation = 18.dp,
    interactive = false,
    isTintedMaterial = false,
    borderColor = resolvedBorder,
    borderWidth = 0.95.dp,
  )
}

/**
 * Frosted Liquid Glass Card (`https://liquidglass.onemorethink.dev/docs/card`).
 *
 * Holds widgets, summaries, or media panels over colour, imagery, or motion. Its rim bends what
 * slides behind it inward while its face frosts (`blur = 3dp`), saturates (`1.5×`), and tints
 * (`0.85` white in Light / `0.62` `#282828` in Dark) so foreground typography stays crisp.
 * Unlike [LiuliButton], a card never swells or pulls under pointer press.
 */
@Composable
fun LiuliCard(
  modifier: Modifier = Modifier,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  tint: Float? = null,
  blur: Dp = LIULI_CARD_DEFAULT_BLUR,
  containerColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  shape: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(LIULI_CARD_DEFAULT_CORNER),
  backdrop: LiuliBackdropState? = null,
  contentAlignment: Alignment = Alignment.TopStart,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility

  val style = resolveLiuliCardStyle(
    material = material,
    isDark = colors.isDark,
    tint = tint,
    blur = blur,
    containerColor = containerColor,
    borderColor = borderColor,
    reduceTransparency = a11y.reduceTransparency,
  )

  LiuliSurface(
    modifier = modifier,
    shape = shape,
    style = style,
    backdrop = backdrop,
    contentAlignment = contentAlignment,
    content = content,
  )
}

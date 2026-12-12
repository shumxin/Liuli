package io.github.shumxin.liquidglass.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.GlassBackdropState
import io.github.shumxin.liquidglass.core.model.GlassNeighbor
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.core.motion.GlassInteractiveState
import io.github.shumxin.liquidglass.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liquidglass.core.optics.LocalInsideGlass
import io.github.shumxin.liquidglass.core.optics.liquidGlass

/**
 * Layer 4 Liquid Glass container surface.
 *
 * Automatically marks [LocalInsideGlass] as `true` for its descendants so nested glass controls
 * degrade cleanly instead of performing costly double-blur stacking.
 */
@Composable
fun GlassSurface(
  modifier: Modifier = Modifier,
  shape: ContinuousRoundedCornerShape = LiquidGlassTheme.shapes.xxl,
  style: GlassStyle = GlassStyle.Regular,
  backdrop: GlassBackdropState? = null,
  interactiveState: GlassInteractiveState? = null,
  neighbors: List<GlassNeighbor> = emptyList(),
  cohesionRadiusPx: Float = 0f,
  contentAlignment: Alignment = Alignment.TopStart,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier.liquidGlass(
      shape = shape,
      style = style,
      backdrop = backdrop,
      interactiveState = interactiveState,
      neighbors = neighbors,
      cohesionRadiusPx = cohesionRadiusPx,
    ),
    contentAlignment = contentAlignment,
  ) {
    CompositionLocalProvider(LocalInsideGlass provides true) {
      content()
    }
  }
}

/**
 * Layer 3 non-glass matte reading container designed to hold long-form text or settings rows
 * inside or alongside glass shells without sacrificing legibility.
 */
@Composable
fun GlassInsetCard(
  modifier: Modifier = Modifier,
  shape: ContinuousRoundedCornerShape = LiquidGlassTheme.shapes.lg,
  contentPadding: PaddingValues = PaddingValues(14.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiquidGlassTheme.colors
  val a11y = LiquidGlassTheme.accessibility
  val fill = if (a11y.reduceTransparency) colors.insetCardReducedTransparency else colors.insetCard
  val borderColor = if (a11y.highContrast) {
    colors.inkPrimary.copy(alpha = 0.30f)
  } else {
    colors.hairline
  }

  Column(
    modifier = modifier
      .clip(shape)
      .background(fill)
      .border(width = 0.5.dp, color = borderColor, shape = shape)
      .padding(contentPadding),
    content = content,
  )
}

/**
 * Subtle 0.5dp inset hairline divider separating sibling rows inside a single-layer card.
 */
@Composable
fun GlassHairlineDivider(
  modifier: Modifier = Modifier,
  horizontalInset: Dp = 10.dp,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = horizontalInset)
      .height(0.5.dp)
      .background(LiquidGlassTheme.colors.hairline),
  )
}

/**
 * Compact 22dp luminous Clear-glass micro-badge for semantic status tags.
 */
@Composable
fun GlassBadge(
  text: String,
  modifier: Modifier = Modifier,
  accentColor: Color = LiquidGlassTheme.colors.accentEmerald,
  backdrop: GlassBackdropState? = null,
) {
  val a11y = LiquidGlassTheme.accessibility
  val style = GlassStyle.Clear.copy(
    tintColor = accentColor.copy(alpha = if (a11y.reduceTransparency) 0.92f else 0.38f),
    shadowElevation = 4.dp,
  )
  GlassSurface(
    modifier = modifier.heightIn(min = 22.dp),
    shape = LiquidGlassTheme.shapes.capsule,
    style = style,
    backdrop = backdrop,
    contentAlignment = Alignment.Center,
  ) {
    BasicText(
      text = text,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
      style = TextStyle(
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        shadow = glassTextShadow(isDark = true),
      ),
    )
  }
}

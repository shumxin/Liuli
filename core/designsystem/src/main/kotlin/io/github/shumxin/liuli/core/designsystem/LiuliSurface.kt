package io.github.shumxin.liuli.core.designsystem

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
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalInsideLiuli
import io.github.shumxin.liuli.core.optics.liuliSurface

/**
 * Layer 4 Liquid Glass container surface.
 *
 * Automatically marks [LocalInsideLiuli] as `true` for its descendants so nested glass controls
 * degrade cleanly instead of performing costly double-blur stacking.
 */
@Composable
fun LiuliSurface(
  modifier: Modifier = Modifier,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.xxl,
  style: LiuliStyle = LiuliStyle.Regular,
  backdrop: LiuliBackdropState? = null,
  interactiveState: LiuliInteractiveState? = null,
  neighbors: List<LiuliNeighbor> = emptyList(),
  cohesionRadiusPx: Float = 0f,
  droplet: LiuliDropletGeometry = LiuliDropletGeometry.None,
  contentAlignment: Alignment = Alignment.TopStart,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier.liuliSurface(
      shape = shape,
      style = style,
      backdrop = backdrop,
      interactiveState = interactiveState,
      neighbors = neighbors,
      cohesionRadiusPx = cohesionRadiusPx,
      droplet = droplet,
    ),
    contentAlignment = contentAlignment,
  ) {
    CompositionLocalProvider(LocalInsideLiuli provides true) {
      content()
    }
  }
}

/**
 * Layer 3 non-glass matte reading container designed to hold long-form text or settings rows
 * inside or alongside glass shells without sacrificing legibility.
 */
@Composable
fun LiuliInsetCard(
  modifier: Modifier = Modifier,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.lg,
  contentPadding: PaddingValues = PaddingValues(14.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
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
fun LiuliHairlineDivider(
  modifier: Modifier = Modifier,
  horizontalInset: Dp = 10.dp,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = horizontalInset)
      .height(0.5.dp)
      .background(LiuliTheme.colors.hairline),
  )
}

/**
 * Compact 22dp luminous Clear-glass micro-badge for semantic status tags.
 */
@Composable
fun LiuliBadge(
  text: String,
  modifier: Modifier = Modifier,
  accentColor: Color = LiuliTheme.colors.accentEmerald,
  backdrop: LiuliBackdropState? = null,
) {
  val a11y = LiuliTheme.accessibility
  val style = LiuliStyle.Clear.copy(
    tintColor = accentColor.copy(alpha = if (a11y.reduceTransparency) 0.92f else 0.38f),
    shadowElevation = 4.dp,
  )
  LiuliSurface(
    modifier = modifier.heightIn(min = 22.dp),
    shape = LiuliTheme.shapes.capsule,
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
        shadow = liuliTextShadow(isDark = true),
      ),
    )
  }
}

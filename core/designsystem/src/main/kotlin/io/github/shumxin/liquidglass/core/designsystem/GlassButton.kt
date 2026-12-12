package io.github.shumxin.liquidglass.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.GlassBackdropState
import io.github.shumxin.liquidglass.core.model.GlassNeighbor
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.core.motion.glassInteractiveFeedback
import io.github.shumxin.liquidglass.core.motion.rememberGlassInteractiveState
import io.github.shumxin.liquidglass.core.optics.ContinuousRoundedCornerShape

/**
 * Shared COHESION registry enabling adjacent buttons inside a [GlassButtonGroup] to compute
 * smooth-min neighbor merging in their own tight local AGSL shaders without a full-screen layer.
 */
internal class GlassCohesionGroupState(
  val cohesionRadiusPx: Float,
) {
  val memberBounds = mutableStateMapOf<Any, Pair<Rect, Float>>()

  fun neighborsFor(selfKey: Any): List<GlassNeighbor> {
    val selfEntry = memberBounds[selfKey] ?: return emptyList()
    val selfRect = selfEntry.first
    val selfCx = selfRect.center.x
    val selfCy = selfRect.center.y
    return memberBounds.entries
      .asSequence()
      .filter { it.key != selfKey }
      .map { (_, pair) ->
        val (r, cornerPx) = pair
        GlassNeighbor(
          centerX = r.center.x - selfCx,
          centerY = r.center.y - selfCy,
          halfWidth = r.width * 0.5f,
          halfHeight = r.height * 0.5f,
          cornerRadius = cornerPx,
        )
      }
      .take(4)
      .toList()
  }
}

internal val LocalGlassCohesionGroup = compositionLocalOf<GlassCohesionGroupState?> { null }

/**
 * Groups adjacent [GlassButton] / [GlassIconButton] controls with unified `COHESION` smooth-min
 * edge merging (default spacing `10.dp` per Liquid-Glass-Design-Spec).
 */
@Composable
fun GlassButtonGroup(
  modifier: Modifier = Modifier,
  spacing: Dp = 10.dp,
  cohesionRadius: Dp = 14.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val cohesionPx = with(LocalDensity.current) { cohesionRadius.toPx() }
  val groupState = remember(cohesionPx) { GlassCohesionGroupState(cohesionPx) }

  CompositionLocalProvider(LocalGlassCohesionGroup provides groupState) {
    Row(
      modifier = modifier,
      horizontalArrangement = Arrangement.spacedBy(spacing),
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )
  }
}

/**
 * Interactive Liquid Glass button with tactile press `GLOW`, radial touch `LIGHT`,
 * and area-preserving gel drag squish.
 */
@Composable
fun GlassButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: ContinuousRoundedCornerShape = LiquidGlassTheme.shapes.capsule,
  style: GlassStyle = GlassStyle.Control,
  backdrop: GlassBackdropState? = null,
  contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val a11y = LiquidGlassTheme.accessibility
  val interactiveState = rememberGlassInteractiveState()
  val interactionSource = remember { MutableInteractionSource() }
  val cohesionGroup = LocalGlassCohesionGroup.current
  val memberKey = remember { Any() }
  val density = LocalDensity.current

  val neighbors = cohesionGroup?.neighborsFor(memberKey).orEmpty()
  val cohesionPx = cohesionGroup?.cohesionRadiusPx ?: 0f

  GlassSurface(
    modifier = modifier
      .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
      .onGloballyPositioned { coords ->
        if (cohesionGroup != null) {
          // Use parent-relative bounds so scrolling a parent LazyColumn never mutates state!
          val rect = coords.boundsInParent()
          val rPx = shape.resolveRadiusPx(rect.size, density)
          val next = rect to rPx
          if (cohesionGroup.memberBounds[memberKey] != next) {
            cohesionGroup.memberBounds[memberKey] = next
          }
        }
      }
      .glassInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.035f,
        enableDragSquish = true,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      ),
    shape = shape,
    style = style.copy(interactive = enabled),
    backdrop = backdrop,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionPx,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(contentPadding),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )
  }
}

/**
 * Convenience overload for a text-labeled [GlassButton] with calibrated glass legibility shadow.
 */
@Composable
fun GlassButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  primary: Boolean = false,
  accentColor: Color = LiquidGlassTheme.colors.accentBlue,
  backdrop: GlassBackdropState? = null,
) {
  val colors = LiquidGlassTheme.colors
  val style = if (primary) {
    GlassStyle.Control.copy(
      tintColor = accentColor.copy(alpha = 0.58f),
    )
  } else {
    GlassStyle.Control
  }
  val textColor = if (primary) Color.White else colors.inkPrimary

  GlassButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    style = style,
    backdrop = backdrop,
  ) {
    BasicText(
      text = text,
      style = TextStyle(
        color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        shadow = glassTextShadow(isDark = primary || colors.isDark),
      ),
    )
  }
}

/**
 * Circular floating Liquid Glass icon button (44dp visual, 48dp hit target).
 */
@Composable
fun GlassIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  enabled: Boolean = true,
  style: GlassStyle = GlassStyle.Control,
  backdrop: GlassBackdropState? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val a11y = LiquidGlassTheme.accessibility
  val interactiveState = rememberGlassInteractiveState()
  val interactionSource = remember { MutableInteractionSource() }
  val cohesionGroup = LocalGlassCohesionGroup.current
  val memberKey = remember { Any() }
  val density = LocalDensity.current
  val shape = LiquidGlassTheme.shapes.capsule

  val neighbors = cohesionGroup?.neighborsFor(memberKey).orEmpty()
  val cohesionPx = cohesionGroup?.cohesionRadiusPx ?: 0f

  GlassSurface(
    modifier = modifier
      .size(size)
      .onGloballyPositioned { coords ->
        if (cohesionGroup != null) {
          // Use parent-relative bounds so scrolling a parent LazyColumn never mutates state!
          val rect = coords.boundsInParent()
          val rPx = shape.resolveRadiusPx(rect.size, density)
          val next = rect to rPx
          if (cohesionGroup.memberBounds[memberKey] != next) {
            cohesionGroup.memberBounds[memberKey] = next
          }
        }
      }
      .glassInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.06f,
        enableDragSquish = true,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      ),
    shape = shape,
    style = style.copy(interactive = enabled),
    backdrop = backdrop,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionPx,
    contentAlignment = Alignment.Center,
    content = content,
  )
}

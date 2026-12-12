package io.github.shumxin.liuli.core.designsystem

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Shared COHESION registry enabling adjacent buttons inside a [LiuliButtonGroup] to compute
 * smooth-min neighbor merging in their own tight local AGSL shaders without a full-screen layer.
 */
internal class LiuliCohesionGroupState(
  val cohesionRadiusPx: Float,
) {
  val memberBounds = mutableStateMapOf<Any, Pair<Rect, Float>>()

  fun neighborsFor(selfKey: Any): List<LiuliNeighbor> {
    val selfEntry = memberBounds[selfKey] ?: return emptyList()
    val selfRect = selfEntry.first
    val selfCx = selfRect.center.x
    val selfCy = selfRect.center.y
    return memberBounds.entries
      .asSequence()
      .filter { it.key != selfKey }
      .map { (_, pair) ->
        val (r, cornerPx) = pair
        LiuliNeighbor(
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

internal val LocalLiuliCohesionGroup = compositionLocalOf<LiuliCohesionGroupState?> { null }

/**
 * Groups adjacent [LiuliButton] / [LiuliIconButton] controls with unified `COHESION` smooth-min
 * edge merging (default spacing `10.dp` per Liquid-Glass-Design-Spec).
 */
@Composable
fun LiuliButtonGroup(
  modifier: Modifier = Modifier,
  spacing: Dp = 10.dp,
  cohesionRadius: Dp = 14.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val cohesionPx = with(LocalDensity.current) { cohesionRadius.toPx() }
  val groupState = remember(cohesionPx) { LiuliCohesionGroupState(cohesionPx) }

  CompositionLocalProvider(LocalLiuliCohesionGroup provides groupState) {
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
fun LiuliButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  pull: Boolean = true,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.capsule,
  style: LiuliStyle = LiuliStyle.Control,
  backdrop: LiuliBackdropState? = null,
  interactiveState: LiuliInteractiveState = rememberLiuliInteractiveState(),
  contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val interactionSource = remember { MutableInteractionSource() }
  val cohesionGroup = LocalLiuliCohesionGroup.current
  val memberKey = remember { Any() }
  val density = LocalDensity.current

  val neighbors = cohesionGroup?.neighborsFor(memberKey).orEmpty()
  val cohesionPx = cohesionGroup?.cohesionRadiusPx ?: 0f

  LiuliSurface(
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
      .liuliInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.045f,
        enableDragSquish = pull,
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
 * Convenience overload for a text-labeled [LiuliButton] with calibrated glass legibility shadow.
 */
@Composable
fun LiuliButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  primary: Boolean = false,
  pull: Boolean = true,
  animateTextSwap: Boolean = true,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val interactiveState = rememberLiuliInteractiveState()
  var previousText by remember { mutableStateOf(text) }
  LaunchedEffect(text) {
    if (text != previousText) {
      previousText = text
      if (animateTextSwap) {
        interactiveState.pulse()
      }
    }
  }

  val style = if (primary) {
    LiuliStyle.Control.copy(
      tintColor = accentColor.copy(alpha = 0.78f),
    )
  } else {
    LiuliStyle.Control
  }
  val textColor = if (primary) Color.White else colors.inkPrimary
  val labelStyle = TextStyle(
    color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
    fontSize = 14.sp,
    fontWeight = FontWeight.SemiBold,
    shadow = liuliTextShadow(isDark = primary || colors.isDark),
  )

  LiuliButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    pull = pull,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
  ) {
    if (animateTextSwap) {
      LiuliTextSwap(text = text, style = labelStyle)
    } else {
      BasicText(text = text, style = labelStyle)
    }
  }
}

/**
 * Circular floating Liquid Glass icon button (44dp visual, 48dp hit target).
 */
@Composable
fun LiuliIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  enabled: Boolean = true,
  style: LiuliStyle = LiuliStyle.Control,
  backdrop: LiuliBackdropState? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val interactiveState = rememberLiuliInteractiveState()
  val interactionSource = remember { MutableInteractionSource() }
  val cohesionGroup = LocalLiuliCohesionGroup.current
  val memberKey = remember { Any() }
  val density = LocalDensity.current
  val shape = LiuliTheme.shapes.capsule

  val neighbors = cohesionGroup?.neighborsFor(memberKey).orEmpty()
  val cohesionPx = cohesionGroup?.cohesionRadiusPx ?: 0f

  LiuliSurface(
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
      .liuliInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.07f,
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

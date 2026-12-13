package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Where [LiuliPopover] settles over its trigger button.
 */
enum class LiuliPopoverOver {
  /** Settles centered directly around the trigger (default). */
  Center,
  /** Grows away from the trigger's own edge. */
  Edge,
}

/**
 * Direction from which [LiuliPopover] arrives when unfolding.
 */
enum class LiuliPopoverFrom {
  /** Comes up into place from below (default). */
  Bottom,
  /** Comes down into place from above. */
  Top,
}

/**
 * Visual variant for [LiuliPopoverClose] action pills inside a popover.
 */
enum class LiuliPopoverCloseVariant {
  /** Soft tinted button in the popover's own tone (`bg = current/10%`). */
  Quiet,
  /** High-contrast solid primary action (`#171717` Light / `#FFFFFF` Dark). */
  Solid,
}

/**
 * Spec tokens for [LiuliPopover] aligned with Liquid Glass `Popover` (`UNFOLD`).
 */
object LiuliPopoverDefaults {
  val Width: Dp = 288.dp
  val CornerRadius: Dp = 26.dp
  val ContentPadding: Dp = 16.dp
  val ContentSpacing: Dp = 12.dp
  val CloseButtonHeight: Dp = 40.dp
  val SolidLightBg: Color = Color(0xFF171717)
  val SolidDarkBg: Color = Color(0xFFFFFFFF)
}

/**
 * Scope passed to [LiuliPopover] content so child actions (such as [LiuliPopoverClose]) can
 * dismiss the popover cleanly.
 */
@Stable
class LiuliPopoverScope internal constructor(
  val dismiss: () -> Unit,
)

/**
 * Resolves the anchored popup placement for [LiuliPopover]:
 * - [LiuliPopoverOver.Center]: centered directly over the trigger (`OverCenter`).
 * - [LiuliPopoverOver.Edge] + [LiuliPopoverFrom.Bottom]: bottom-aligned, unfolding UPWARD (`OverBottomEdge`).
 * - [LiuliPopoverOver.Edge] + [LiuliPopoverFrom.Top]: top-aligned, unfolding DOWNWARD (`OverTopEdge`).
 */
internal fun resolveLiuliPopoverPlacement(
  over: LiuliPopoverOver,
  from: LiuliPopoverFrom,
): LiuliPopupPlacement = when (over) {
  LiuliPopoverOver.Center -> LiuliPopupPlacement.OverCenter
  LiuliPopoverOver.Edge -> when (from) {
    LiuliPopoverFrom.Bottom -> LiuliPopupPlacement.OverBottomEdge
    LiuliPopoverFrom.Top -> LiuliPopupPlacement.OverTopEdge
  }
}

/**
 * Resolves the scale/unfold pivot for [LiuliPopover] so `From.Bottom` blooms up from below
 * and `From.Top` drops down from above in both `Center` and `Edge` modes.
 */
internal fun resolveLiuliPopoverTransformOrigin(
  over: LiuliPopoverOver,
  from: LiuliPopoverFrom,
): TransformOrigin = when (over) {
  LiuliPopoverOver.Center -> when (from) {
    LiuliPopoverFrom.Bottom -> TransformOrigin(0.5f, 0.72f)
    LiuliPopoverFrom.Top -> TransformOrigin(0.5f, 0.28f)
  }
  LiuliPopoverOver.Edge -> when (from) {
    LiuliPopoverFrom.Bottom -> TransformOrigin(0.5f, 1f)
    LiuliPopoverFrom.Top -> TransformOrigin(0.5f, 0f)
  }
}

/**
 * Liquid Glass Popover (`UNFOLD`) aligned with `GlassPopover`.
 *
 * The trigger kicks away with its own weight (`from = Bottom`: thrown UP and popover rises UP
 * from below; `from = Top`: thrown DOWN and popover drops DOWN from above), unfolds directly into
 * the frosted `26dp`-rounded panel around itself (`over = Center`) or from its own edge
 * (`over = Edge`), and folds back calmly on dismiss.
 */
@Composable
fun LiuliPopover(
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  over: LiuliPopoverOver = LiuliPopoverOver.Center,
  from: LiuliPopoverFrom = LiuliPopoverFrom.Bottom,
  width: Dp = LiuliPopoverDefaults.Width,
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  trigger: @Composable (open: Boolean, onToggle: () -> Unit) -> Unit,
  content: @Composable LiuliPopoverScope.() -> Unit,
) {
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current
  val scope = remember(onExpandedChange) { LiuliPopoverScope(dismiss = { onExpandedChange(false) }) }

  var popupProgress by remember { mutableFloatStateOf(0f) }
  var triggerThrow by remember { mutableFloatStateOf(0f) }

  val placement = resolveLiuliPopoverPlacement(over = over, from = from)
  val marginPx = with(density) { 8.dp.roundToPx() }
  val positionProvider = remember(placement, marginPx) {
    LiuliAnchoredPopupPositionProvider(
      placement = placement,
      horizontalAlignment = Alignment.CenterHorizontally,
      gapPx = 0,
      marginPx = marginPx,
    )
  }
  val transformOrigin = resolveLiuliPopoverTransformOrigin(over = over, from = from)
  val throwDistancePx = with(density) { 18.dp.toPx() }
  val way = if (from == LiuliPopoverFrom.Bottom) -1f else 1f

  Box(modifier = modifier) {
    Box(
      modifier = Modifier.graphicsLayer {
        // Trigger kicks away with inertial throw before melting into the morphing card,
        // and reappears smoothly with a subtle settle swell as the glass folds back in.
        alpha = (1f - popupProgress * 4.5f).coerceIn(0f, 1f)
        translationY = triggerThrow * throwDistancePx * way
        val settleSwell = if (!expanded && popupProgress > 0f) {
          (1f - popupProgress * 4f).coerceIn(0f, 1f) * 0.04f
        } else {
          0f
        }
        val scale = 1f + triggerThrow * 0.05f + settleSwell
        scaleX = scale
        scaleY = scale
      },
    ) {
      trigger(expanded) { onExpandedChange(!expanded) }
    }

    LiuliPopupHost(
      expanded = expanded,
      onDismissRequest = { onExpandedChange(false) },
      opening = LiuliPopupOpening.Morph,
      popupPositionProvider = positionProvider,
      transformOrigin = transformOrigin,
      cornerRadius = LiuliPopoverDefaults.CornerRadius,
      quick = quick,
      morphFromBottom = from == LiuliPopoverFrom.Bottom,
      backdrop = effectiveBackdrop,
      onProgressChange = { popupProgress = it },
      onMorphThrowChange = { triggerThrow = it },
    ) { openProgress ->
      val contentAlpha = (openProgress / 0.75f).coerceIn(0f, 1f)
      val contentScale = 0.90f + 0.10f * openProgress
      Column(
        modifier = Modifier
          .width(width)
          .padding(LiuliPopoverDefaults.ContentPadding)
          .graphicsLayer {
            alpha = contentAlpha
            scaleX = contentScale
            scaleY = contentScale
          },
        verticalArrangement = Arrangement.spacedBy(LiuliPopoverDefaults.ContentSpacing),
      ) {
        scope.content()
      }
    }
  }
}

/**
 * Default `48dp` Clear Liquid Glass trigger capsule for [LiuliPopover].
 */
@Composable
fun LiuliPopoverTrigger(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingGlyph: String? = null,
  leadingIcon: (@Composable (tint: Color) -> Unit)? = null,
  animateTextSwap: Boolean = false,
  enabled: Boolean = true,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  LiuliButton(
    text = label,
    onClick = onClick,
    modifier = modifier,
    material = LiuliButtonMaterial.Clear,
    size = LiuliButtonSize.Lg,
    tint = 0.6f,
    animateTextSwap = animateTextSwap,
    enabled = enabled,
    backdrop = backdrop,
    iconPosition = LiuliIconPosition.Start,
    icon = when {
      leadingIcon != null -> {
        { leadingIcon(tint) }
      }
      leadingGlyph != null -> {
        {
          BasicText(
            text = leadingGlyph,
            style = TextStyle(
              color = tint,
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
        }
      }
      else -> null
    },
  )
}

/**
 * Title text for [LiuliPopover].
 */
@Composable
fun LiuliPopoverTitle(
  text: String,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  BasicText(
    text = text,
    modifier = modifier.padding(horizontal = 4.dp),
    style = TextStyle(
      color = tint,
      fontSize = 16.sp,
      fontWeight = FontWeight.SemiBold,
      letterSpacing = (-0.2).sp,
    ),
  )
}

/**
 * Supporting description text for [LiuliPopover].
 */
@Composable
fun LiuliPopoverDescription(
  text: String,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val tint = (if (colors.isDark) Color.White else Color(0xFF171717)).copy(alpha = 0.70f)
  BasicText(
    text = text,
    modifier = modifier.padding(horizontal = 4.dp),
    style = TextStyle(
      color = tint,
      fontSize = 14.sp,
      lineHeight = 20.sp,
      fontWeight = FontWeight.Normal,
    ),
  )
}

/**
 * Action pill inside [LiuliPopoverScope] that runs [onClick] and folds the popover back into its trigger.
 */
@Composable
fun LiuliPopoverScope.LiuliPopoverClose(
  text: String,
  modifier: Modifier = Modifier,
  variant: LiuliPopoverCloseVariant = LiuliPopoverCloseVariant.Quiet,
  leadingGlyph: String? = null,
  leadingIcon: (@Composable (tint: Color) -> Unit)? = null,
  fillWidth: Boolean = false,
  alignStart: Boolean = false,
  onClick: () -> Unit = {},
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (pressed && !a11y.reduceMotion) 0.97f else 1f,
    animationSpec = tween(durationMillis = 120),
    label = "popoverCloseScale",
  )

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val bgColor = when (variant) {
    LiuliPopoverCloseVariant.Solid -> if (colors.isDark) {
      LiuliPopoverDefaults.SolidDarkBg
    } else {
      LiuliPopoverDefaults.SolidLightBg
    }
    LiuliPopoverCloseVariant.Quiet -> textPrimary.copy(
      alpha = if (pressed) 0.16f else 0.10f,
    )
  }
  val fgColor = when (variant) {
    LiuliPopoverCloseVariant.Solid -> if (colors.isDark) Color(0xFF171717) else Color.White
    LiuliPopoverCloseVariant.Quiet -> textPrimary
  }

  Row(
    modifier = modifier
      .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
      .height(LiuliPopoverDefaults.CloseButtonHeight)
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .clip(ContinuousRoundedCornerShape.Capsule)
      .background(bgColor)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = {
          onClick()
          dismiss()
        },
      )
      .padding(horizontal = if (alignStart) 16.dp else 20.dp),
    horizontalArrangement = if (alignStart) {
      Arrangement.spacedBy(10.dp, Alignment.Start)
    } else {
      Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (leadingIcon != null) {
      leadingIcon(fgColor)
    } else if (leadingGlyph != null) {
      BasicText(
        text = leadingGlyph,
        style = TextStyle(
          color = fgColor,
          fontSize = 15.sp,
          fontWeight = FontWeight.Medium,
        ),
      )
    }
    BasicText(
      text = text,
      style = TextStyle(
        color = fgColor,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

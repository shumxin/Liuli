package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Size tokens aligned with Liquid Glass ButtonGroup (`sm`: 32dp, `md`: 40dp, `lg`: 48dp total
 * horizontal height, with concentric outer vertical corners).
 */
enum class LiuliButtonGroupSize(
  val itemHeight: Dp,
  val bodyPadding: Dp,
  val itemHorizontalPadding: Dp,
  val iconSize: Dp,
  val iconGap: Dp,
  val fontSize: TextUnit,
  val separatorLength: Dp,
  val verticalOuterCorner: Dp,
) {
  Sm(
    itemHeight = 28.dp,
    bodyPadding = 2.dp,
    itemHorizontalPadding = 12.dp,
    iconSize = 14.dp,
    iconGap = 6.dp,
    fontSize = 13.sp,
    separatorLength = 14.dp,
    verticalOuterCorner = 16.dp,
  ),
  Md(
    itemHeight = 32.dp,
    bodyPadding = 4.dp,
    itemHorizontalPadding = 11.dp,
    iconSize = 15.dp,
    iconGap = 6.dp,
    fontSize = 13.5.sp,
    separatorLength = 16.dp,
    verticalOuterCorner = 20.dp,
  ),
  Lg(
    itemHeight = 40.dp,
    bodyPadding = 4.dp,
    itemHorizontalPadding = 18.dp,
    iconSize = 18.dp,
    iconGap = 8.dp,
    fontSize = 15.sp,
    separatorLength = 20.dp,
    verticalOuterCorner = 24.dp,
  ),
}

enum class LiuliButtonGroupOrientation {
  Horizontal,
  Vertical,
}

@Immutable
internal data class LiuliButtonGroupConfig(
  val size: LiuliButtonGroupSize = LiuliButtonGroupSize.Md,
  val vertical: Boolean = false,
  val contentColor: Color = Color(0xFF171717),
  val enabled: Boolean = true,
  val interactiveState: LiuliInteractiveState? = null,
)

private val LocalLiuliButtonGroupConfig = compositionLocalOf { LiuliButtonGroupConfig() }
private val RevealEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
internal const val GROUP_REVEAL_HOLD_MS = 1200L
internal const val GROUP_REVEAL_ANIM_MS = 320

/**
 * Related actions housed inside one unified body of Liquid Glass
 * (`https://liquidglass.onemorethink.dev/docs/button-group`).
 *
 * The group itself is the glass (default: tinted crisp white, or any custom [containerColor], or
 * [LiuliButtonMaterial.Clear] to refract the backdrop). Child [LiuliButtonGroupItem] buttons are
 * plain controls with no glass of their own; pressing any item swells and lights the whole body.
 */
@Composable
fun LiuliButtonGroup(
  modifier: Modifier = Modifier,
  orientation: LiuliButtonGroupOrientation = LiuliButtonGroupOrientation.Horizontal,
  size: LiuliButtonGroupSize = LiuliButtonGroupSize.Md,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Tinted,
  tint: Float = 0.6f,
  containerColor: Color = Color.Unspecified,
  contentColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  enabled: Boolean = true,
  backdrop: LiuliBackdropState? = null,
  content: @Composable () -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val isVertical = orientation == LiuliButtonGroupOrientation.Vertical
  val interactiveState = rememberLiuliInteractiveState()

  val resolvedContainer = when {
    material == LiuliButtonMaterial.Clear -> Color.Unspecified
    containerColor != Color.Unspecified -> containerColor
    else -> Color.White
  }
  val resolvedBorder = when {
    borderColor != Color.Unspecified -> borderColor
    material == LiuliButtonMaterial.Tinted && resolvedContainer == Color.White && !colors.isDark ->
      Color.Black.copy(alpha = 0.12f)
    else -> Color.Unspecified
  }
  val resolvedInk = when {
    contentColor != Color.Unspecified -> contentColor
    material == LiuliButtonMaterial.Tinted -> {
      if (resolvedContainer.luminance() > 0.62f) Color(0xFF171717) else Color.White
    }
    else -> colors.inkPrimary
  }

  val style = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = resolvedContainer,
    borderColor = resolvedBorder,
    enabled = enabled,
  ).let { base ->
    if (isVertical) base.copy(shadowElevation = 8.dp) else base
  }

  val shape = remember(isVertical, size) {
    if (isVertical) ContinuousRoundedCornerShape(size.verticalOuterCorner)
    else ContinuousRoundedCornerShape.Capsule
  }

  val config = remember(size, isVertical, resolvedInk, enabled, interactiveState) {
    LiuliButtonGroupConfig(
      size = size,
      vertical = isVertical,
      contentColor = resolvedInk,
      enabled = enabled,
      interactiveState = interactiveState,
    )
  }

  LiuliSurface(
    modifier = modifier
      .alpha(if (enabled) 1f else 0.40f)
      .liuliInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.05f,
        enableDragSquish = false,
      ),
    shape = shape,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
    contentAlignment = Alignment.Center,
  ) {
    CompositionLocalProvider(LocalLiuliButtonGroupConfig provides config) {
      if (isVertical) {
        Column(
          modifier = Modifier
            .width(IntrinsicSize.Max)
            .padding(size.bodyPadding),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          content()
        }
      } else {
        Row(
          modifier = Modifier.padding(size.bodyPadding),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          content()
        }
      }
    }
  }
}

/**
 * Plain action item inside a [LiuliButtonGroup]. Never carries its own glass layer.
 *
 * When [reveal] is set on an icon-only item, tapping smoothly expands the glass group (`320ms`)
 * to show [reveal] beside the icon and holds it for `1200ms` so the user can read the word.
 */
@Composable
fun LiuliButtonGroupItem(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  text: String? = null,
  icon: (@Composable (Color) -> Unit)? = null,
  reveal: String? = null,
  enabled: Boolean = true,
  contentDescription: String? = reveal ?: text,
) {
  val cfg = LocalLiuliButtonGroupConfig.current
  val a11y = LiuliTheme.accessibility
  val scope = rememberCoroutineScope()
  val effectiveEnabled = cfg.enabled && enabled
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  var revealed by remember { mutableStateOf(false) }
  var hideJob by remember { mutableStateOf<Job?>(null) }

  LaunchedEffect(isPressed) {
    if (isPressed && effectiveEnabled && reveal != null) {
      hideJob?.cancel()
      revealed = true
    } else if (!isPressed && reveal != null && revealed) {
      hideJob?.cancel()
      hideJob = scope.launch {
        delay(GROUP_REVEAL_HOLD_MS)
        revealed = false
      }
    }
  }

  val isIconOnly = text.isNullOrEmpty() && reveal == null
  val hPad by animateDpAsState(
    targetValue = when {
      isIconOnly -> 0.dp
      reveal != null && !revealed -> 0.dp
      else -> cfg.size.itemHorizontalPadding
    },
    animationSpec = tween(if (a11y.reduceMotion) 0 else GROUP_REVEAL_ANIM_MS, easing = RevealEase),
    label = "groupItemPad",
  )

  val widthMod = if (cfg.vertical) Modifier.fillMaxWidth() else Modifier
  Row(
    modifier = modifier
      .then(widthMod)
      .height(cfg.size.itemHeight)
      .defaultMinSize(minWidth = cfg.size.itemHeight)
      .alpha(if (effectiveEnabled) 1f else 0.40f)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = effectiveEnabled,
        role = Role.Button,
        onClick = {
          cfg.interactiveState?.pulse()
          if (reveal != null) {
            hideJob?.cancel()
            revealed = true
            hideJob = scope.launch {
              delay(GROUP_REVEAL_HOLD_MS)
              revealed = false
            }
          }
          onClick()
        },
      )
      .padding(horizontal = hPad)
      .semantics {
        role = Role.Button
        if (contentDescription != null) {
          this.contentDescription = contentDescription
        }
      },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (icon != null) {
      Box(
        modifier = Modifier.size(cfg.size.iconSize),
        contentAlignment = Alignment.Center,
      ) {
        icon(cfg.contentColor)
      }
    }

    if (reveal != null) {
      AnimatedVisibility(
        visible = revealed,
        enter = expandHorizontally(tween(if (a11y.reduceMotion) 0 else GROUP_REVEAL_ANIM_MS, easing = RevealEase)) +
          fadeIn(tween(if (a11y.reduceMotion) 0 else 200)),
        exit = shrinkHorizontally(tween(if (a11y.reduceMotion) 0 else GROUP_REVEAL_ANIM_MS, easing = RevealEase)) +
          fadeOut(tween(if (a11y.reduceMotion) 0 else 160)),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Spacer(Modifier.width(cfg.size.iconGap))
          BasicText(
            text = reveal,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
              color = cfg.contentColor,
              fontSize = cfg.size.fontSize,
              fontWeight = FontWeight.SemiBold,
            ),
          )
        }
      }
    } else if (!text.isNullOrEmpty()) {
      if (icon != null) Spacer(Modifier.width(cfg.size.iconGap))
      BasicText(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
          color = cfg.contentColor,
          fontSize = cfg.size.fontSize,
          fontWeight = FontWeight.SemiBold,
        ),
      )
    }
  }
}

/**
 * Hairline separator between items in a [LiuliButtonGroup] (`20%` of group content color).
 * Automatically renders vertically in horizontal groups and horizontally in vertical groups.
 */
@Composable
fun LiuliButtonGroupSeparator(modifier: Modifier = Modifier) {
  val cfg = LocalLiuliButtonGroupConfig.current
  val lineColor = cfg.contentColor.copy(alpha = 0.20f)
  if (cfg.vertical) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 2.dp)
        .height(1.dp)
        .background(lineColor),
    )
  } else {
    Box(
      modifier = modifier
        .padding(horizontal = 2.dp)
        .width(1.dp)
        .height(cfg.size.separatorLength)
        .background(lineColor),
    )
  }
}

/**
 * Static non-interactive label inside a [LiuliButtonGroup] (`70%` opacity), e.g. branch name or count.
 */
@Composable
fun LiuliButtonGroupText(
  text: String,
  modifier: Modifier = Modifier,
  icon: (@Composable (Color) -> Unit)? = null,
) {
  val cfg = LocalLiuliButtonGroupConfig.current
  val muted = cfg.contentColor.copy(alpha = 0.70f)
  Row(
    modifier = modifier
      .height(cfg.size.itemHeight)
      .padding(horizontal = cfg.size.itemHorizontalPadding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(cfg.size.iconGap),
  ) {
    if (icon != null) {
      Box(modifier = Modifier.size(cfg.size.iconSize), contentAlignment = Alignment.Center) {
        icon(muted)
      }
    }
    BasicText(
      text = text,
      maxLines = 1,
      style = TextStyle(
        color = muted,
        fontSize = cfg.size.fontSize,
        fontWeight = FontWeight.Medium,
      ),
    )
  }
}

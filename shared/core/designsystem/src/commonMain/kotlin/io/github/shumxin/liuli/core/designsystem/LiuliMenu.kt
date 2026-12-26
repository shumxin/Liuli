package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupPositionProvider
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.concentricRadius
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalLiuliSuppressSurfaceGlass
import kotlin.math.roundToInt

/**
 * Which side of its trigger [LiuliMenu] grows onto.
 */
enum class LiuliMenuSide {
  Bottom,
  Top,
  Start,
  End,
}

/**
 * Spec tokens for [LiuliMenu] aligned with Liquid Glass `Menu` (`GROW`).
 */
object LiuliMenuDefaults {
  val MinWidth: Dp = 184.dp
  val MaxWidth: Dp = 272.dp
  val CornerRadius: Dp = 24.dp
  val ContainerPadding: Dp = 6.dp
  val RowHeight: Dp = 40.dp
  val RowCornerRadius: Dp = concentricRadius(CornerRadius, ContainerPadding)
  val RowHorizontalPadding: Dp = 14.dp
  val SideOffset: Dp = 8.dp
  val SubSideOffset: Dp = 10.dp
  val MarginFromScreenEdge: Dp = 12.dp

  internal fun transformOriginFor(side: LiuliMenuSide): TransformOrigin = when (side) {
    LiuliMenuSide.Bottom -> TransformOrigin(0.5f, 0f)
    LiuliMenuSide.Top -> TransformOrigin(0.5f, 1f)
    LiuliMenuSide.Start -> TransformOrigin(1f, 0.5f)
    LiuliMenuSide.End -> TransformOrigin(0f, 0.5f)
  }

  internal fun calculatePosition(
    anchorBounds: IntRect,
    windowSize: IntSize,
    popupContentSize: IntSize,
    side: LiuliMenuSide,
    sideOffsetPx: Int,
    edgeMarginPx: Int,
  ): IntOffset {
    val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
    val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx)

    val centerX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
    val centerY = anchorBounds.top + (anchorBounds.height - popupContentSize.height) / 2

    val raw = when (side) {
      LiuliMenuSide.Bottom -> {
        val belowY = anchorBounds.bottom + sideOffsetPx
        val aboveY = anchorBounds.top - popupContentSize.height - sideOffsetPx
        val y = if (belowY + popupContentSize.height + edgeMarginPx <= windowSize.height) belowY else aboveY
        IntOffset(centerX, y)
      }
      LiuliMenuSide.Top -> {
        val aboveY = anchorBounds.top - popupContentSize.height - sideOffsetPx
        val belowY = anchorBounds.bottom + sideOffsetPx
        val y = if (aboveY >= edgeMarginPx) aboveY else belowY
        IntOffset(centerX, y)
      }
      LiuliMenuSide.Start -> {
        val leftX = anchorBounds.left - popupContentSize.width - sideOffsetPx
        val rightX = anchorBounds.right + sideOffsetPx
        val x = if (leftX >= edgeMarginPx) leftX else rightX
        IntOffset(x, centerY)
      }
      LiuliMenuSide.End -> {
        val rightX = anchorBounds.right + sideOffsetPx
        val leftX = anchorBounds.left - popupContentSize.width - sideOffsetPx
        val x = if (rightX + popupContentSize.width + edgeMarginPx <= windowSize.width) rightX else leftX
        IntOffset(x, centerY)
      }
    }

    return IntOffset(
      x = raw.x.coerceIn(edgeMarginPx, maxX),
      y = raw.y.coerceIn(edgeMarginPx, maxY),
    )
  }
}

/**
 * Scope passed to [LiuliMenu] content providing dismiss and structured menu row composables
 * (actions, checkboxes, radios, group labels, separators, shortcuts, and submenus).
 */
@Stable
class LiuliMenuScope internal constructor(
  val dismiss: () -> Unit,
  internal val backdrop: LiuliBackdropState?,
  internal val quick: Boolean,
)

/**
 * Structured Liquid Glass Menu (`GROW`) aligned with `GlassMenu`.
 *
 * The trigger button's glass becomes the menu on any [side] (`Bottom / Top / Start / End`),
 * hiding the trigger while open and shrinking back cleanly on dismiss. Supports actions with
 * keyboard shortcuts, checkboxes, radio groups, section labels, hairline separators, and submenus.
 */
@Composable
fun LiuliMenu(
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  side: LiuliMenuSide = LiuliMenuSide.Bottom,
  sideOffset: Dp = LiuliMenuDefaults.SideOffset,
  minWidth: Dp = LiuliMenuDefaults.MinWidth,
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  trigger: @Composable (open: Boolean, onToggle: () -> Unit) -> Unit,
  content: @Composable LiuliMenuScope.() -> Unit,
) {
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var popupVisible by remember { mutableStateOf(false) }
  var triggerWidthPx by remember { mutableIntStateOf(0) }
  var triggerHeightPx by remember { mutableIntStateOf(0) }
  val triggerWidthDp = if (triggerWidthPx > 0) with(density) { triggerWidthPx.toDp() } else 48.dp
  val triggerHeightDp = if (triggerHeightPx > 0) with(density) { triggerHeightPx.toDp() } else 48.dp

  val scope = remember(onExpandedChange, effectiveBackdrop, quick) {
    LiuliMenuScope(
      dismiss = { onExpandedChange(false) },
      backdrop = effectiveBackdrop,
      quick = quick,
    )
  }

  Box(modifier = modifier) {
    Box(
      modifier = Modifier
        .onSizeChanged {
          triggerWidthPx = it.width
          triggerHeightPx = it.height
        }
        .graphicsLayer {
          // While the single-spring growing outline is active, the unified popup owns the glass.
          alpha = if (popupVisible) 0f else 1f
        },
    ) {
      trigger(expanded) { onExpandedChange(!expanded) }
    }

    LiuliGrowPopup(
      expanded = expanded,
      onDismissRequest = { onExpandedChange(false) },
      onPopupVisibleChange = { popupVisible = it },
      triggerWidthDp = triggerWidthDp,
      triggerHeightDp = triggerHeightDp,
      side = side,
      sideOffset = sideOffset,
      panelCornerRadius = LiuliMenuDefaults.CornerRadius,
      quick = quick,
      backdrop = effectiveBackdrop,
      triggerOverlayContent = {
        CompositionLocalProvider(LocalLiuliSuppressSurfaceGlass provides true) {
          trigger(expanded) { onExpandedChange(false) }
        }
      },
      panelContent = {
        Column(
          modifier = Modifier
            .widthIn(min = minWidth, max = LiuliMenuDefaults.MaxWidth)
            .padding(LiuliMenuDefaults.ContainerPadding),
        ) {
          scope.content()
        }
      },
    )
  }
}

/**
 * Clear glass trigger for [LiuliMenu]: pass `label = null` for a `48dp` round icon trigger
 * (such as the three dots `•••` or directional arrows), or pass a label for a capsule trigger.
 */
@Composable
fun LiuliMenuTrigger(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  label: String? = null,
  glyph: String? = "•••",
  icon: (@Composable (tint: Color) -> Unit)? = null,
  enabled: Boolean = true,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)

  if (label == null) {
    LiuliButton(
      onClick = onClick,
      modifier = modifier.size(48.dp),
      size = LiuliButtonSize.Lg,
      contentPadding = PaddingValues(0.dp),
      enabled = enabled,
      backdrop = backdrop,
    ) {
      if (icon != null) {
        icon(tint)
      } else {
        BasicText(
          text = glyph ?: "•••",
          style = TextStyle(
            color = tint,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
      }
    }
  } else {
    val resolvedIcon: (@Composable () -> Unit)? = when {
      icon != null -> ({ icon(tint) })
      glyph != null -> ({
        BasicText(
          text = glyph,
          style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium),
        )
      })
      else -> null
    }
    LiuliButton(
      text = label,
      onClick = onClick,
      modifier = modifier,
      material = LiuliButtonMaterial.Clear,
      size = LiuliButtonSize.Lg,
      tint = 0.6f,
      enabled = enabled,
      backdrop = backdrop,
      iconPosition = LiuliIconPosition.Start,
      icon = resolvedIcon,
    )
  }
}

/**
 * Standard command row inside [LiuliMenuScope].
 */
@Composable
fun LiuliMenuScope.LiuliMenuAction(
  label: String,
  modifier: Modifier = Modifier,
  glyph: String? = null,
  icon: (@Composable (tint: Color) -> Unit)? = null,
  shortcut: String? = null,
  destructive: Boolean = false,
  enabled: Boolean = true,
  closeOnSelect: Boolean = true,
  onSelect: () -> Unit,
) {
  val colors = LiuliTheme.colors
  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val tint = if (destructive) {
    if (colors.isDark) LiuliDropdownMenuDefaults.DestructiveDark else LiuliDropdownMenuDefaults.DestructiveLight
  } else {
    textPrimary
  }
  val highlight = textPrimary.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = LiuliMenuDefaults.RowHeight)
      .clip(ContinuousRoundedCornerShape(LiuliMenuDefaults.RowCornerRadius))
      .background(if (pressed && enabled) highlight else Color.Transparent)
      .clickable(
        enabled = enabled,
        role = Role.Button,
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          if (closeOnSelect) dismiss()
          onSelect()
        },
      )
      .padding(horizontal = LiuliMenuDefaults.RowHorizontalPadding)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (icon != null) {
      icon(tint)
    } else if (glyph != null) {
      BasicText(
        text = glyph,
        style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium),
      )
    }
    BasicText(
      text = label,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
      style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium),
    )
    if (shortcut != null) {
      BasicText(
        text = shortcut,
        style = TextStyle(
          color = tint.copy(alpha = 0.50f),
          fontSize = 13.sp,
          fontWeight = FontWeight.Normal,
          letterSpacing = 0.4.sp,
        ),
      )
    }
  }
}

/**
 * Checkbox toggle row inside [LiuliMenuScope]. Keeps the menu open by default (`closeOnSelect = false`).
 */
@Composable
fun LiuliMenuScope.LiuliMenuCheckboxItem(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  glyph: String? = null,
  icon: (@Composable (tint: Color) -> Unit)? = null,
  enabled: Boolean = true,
  closeOnSelect: Boolean = false,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  val highlight = tint.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = LiuliMenuDefaults.RowHeight)
      .clip(ContinuousRoundedCornerShape(LiuliMenuDefaults.RowCornerRadius))
      .background(if (pressed && enabled) highlight else Color.Transparent)
      .clickable(
        enabled = enabled,
        role = Role.Checkbox,
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          onCheckedChange(!checked)
          if (closeOnSelect) dismiss()
        },
      )
      .padding(horizontal = LiuliMenuDefaults.RowHorizontalPadding)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (icon != null) {
      icon(tint)
    } else if (glyph != null) {
      BasicText(text = glyph, style = TextStyle(color = tint, fontSize = 15.sp))
    }
    BasicText(
      text = label,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
      style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium),
    )
    if (checked) {
      Canvas(modifier = Modifier.size(16.dp)) {
        val path = Path().apply {
          moveTo(size.width * 0.20f, size.height * 0.52f)
          lineTo(size.width * 0.42f, size.height * 0.74f)
          lineTo(size.width * 0.82f, size.height * 0.28f)
        }
        drawPath(
          path = path,
          color = tint,
          style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
    }
  }
}

/**
 * Radio choice row inside [LiuliMenuScope]. Keeps the menu open by default (`closeOnSelect = false`).
 */
@Composable
fun LiuliMenuScope.LiuliMenuRadioItem(
  label: String,
  selected: Boolean,
  onSelect: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  closeOnSelect: Boolean = false,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  val highlight = tint.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()

  Row(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = LiuliMenuDefaults.RowHeight)
      .clip(ContinuousRoundedCornerShape(LiuliMenuDefaults.RowCornerRadius))
      .background(if (pressed && enabled) highlight else Color.Transparent)
      .clickable(
        enabled = enabled,
        role = Role.RadioButton,
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          onSelect()
          if (closeOnSelect) dismiss()
        },
      )
      .padding(horizontal = LiuliMenuDefaults.RowHorizontalPadding)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    BasicText(
      text = label,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
      style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium),
    )
    if (selected) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(tint),
      )
    }
  }
}

/**
 * Quiet section heading inside [LiuliMenuScope].
 */
@Composable
fun LiuliMenuScope.LiuliMenuLabel(
  text: String,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val tint = (if (colors.isDark) Color.White else Color(0xFF171717)).copy(alpha = 0.55f)
  BasicText(
    text = text,
    modifier = modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
    style = TextStyle(
      color = tint,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
    ),
  )
}

/**
 * Hairline separator inside [LiuliMenuScope].
 */
@Composable
fun LiuliMenuScope.LiuliMenuSeparator(
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val line = (if (colors.isDark) Color.White else Color(0xFF171717)).copy(alpha = 0.15f)
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 4.dp)
      .height(1.dp)
      .background(line),
  )
}

/**
 * Submenu trigger row inside [LiuliMenuScope] that opens a secondary frosted glass card beside it.
 */
@Composable
fun LiuliMenuScope.LiuliMenuSub(
  label: String,
  modifier: Modifier = Modifier,
  glyph: String? = null,
  icon: (@Composable (tint: Color) -> Unit)? = null,
  enabled: Boolean = true,
  subContent: @Composable LiuliMenuScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val density = LocalDensity.current
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  val highlight = tint.copy(alpha = if (colors.isDark) 0.12f else 0.08f)

  var subOpen by remember { mutableStateOf(false) }
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()

  val sideOffsetPx = with(density) { LiuliMenuDefaults.SubSideOffset.toPx().roundToInt() }
  val edgeMarginPx = with(density) { LiuliMenuDefaults.MarginFromScreenEdge.toPx().roundToInt() }
  val subPositionProvider = remember(sideOffsetPx, edgeMarginPx) {
    object : PopupPositionProvider {
      override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
      ): IntOffset = LiuliMenuDefaults.calculatePosition(
        anchorBounds = anchorBounds,
        windowSize = windowSize,
        popupContentSize = popupContentSize,
        side = LiuliMenuSide.End,
        sideOffsetPx = sideOffsetPx,
        edgeMarginPx = edgeMarginPx,
      )
    }
  }

  val childScope = remember(dismiss, backdrop, quick) {
    LiuliMenuScope(
      dismiss = {
        subOpen = false
        dismiss()
      },
      backdrop = backdrop,
      quick = quick,
    )
  }

  Box(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = LiuliMenuDefaults.RowHeight)
        .clip(ContinuousRoundedCornerShape(LiuliMenuDefaults.RowCornerRadius))
        .background(if ((pressed || subOpen) && enabled) highlight else Color.Transparent)
        .clickable(
          enabled = enabled,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = null,
          onClick = { subOpen = !subOpen },
        )
        .padding(horizontal = LiuliMenuDefaults.RowHorizontalPadding)
        .graphicsLayer { alpha = if (enabled) 1f else 0.40f },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (icon != null) {
        icon(tint)
      } else if (glyph != null) {
        BasicText(text = glyph, style = TextStyle(color = tint, fontSize = 15.sp))
      }
      BasicText(
        text = label,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
        style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium),
      )
      BasicText(
        text = "›",
        style = TextStyle(
          color = tint.copy(alpha = 0.50f),
          fontSize = 18.sp,
          fontWeight = FontWeight.Medium,
        ),
      )
    }

    LiuliPopupHost(
      expanded = subOpen,
      onDismissRequest = { subOpen = false },
      opening = LiuliPopupOpening.Grow,
      popupPositionProvider = subPositionProvider,
      transformOrigin = TransformOrigin(0f, 0.25f),
      cornerRadius = LiuliMenuDefaults.CornerRadius,
      quick = true,
      backdrop = backdrop,
    ) { openProgress ->
      Column(
        modifier = Modifier
          .widthIn(min = 160.dp, max = 232.dp)
          .padding(LiuliMenuDefaults.ContainerPadding)
          .graphicsLayer { alpha = openProgress },
      ) {
        childScope.subContent()
      }
    }
  }
}

@Immutable
data class LiuliMenuItem(
  val label: String,
  val glyph: String? = null,
  val icon: (@Composable (tint: Color) -> Unit)? = null,
  val destructive: Boolean = false,
  val enabled: Boolean = true,
  val onClick: () -> Unit,
)

/**
 * Cross-window Liquid Glass dropdown menu anchored inside an existing trigger `Box`.
 *
 * Upgraded to use [LiuliPopupHost] for frosted glass, staggered item entry, and smooth
 * frame-for-frame reverse close. For full trigger + `over` / `from` support, see
 * [LiuliDropdownMenu] accepting [LiuliDropdownEntry]; for checkboxes, radios, groups, and
 * submenus on any side, see [LiuliMenu].
 */
@Composable
fun LiuliDropdownMenu(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  items: List<LiuliMenuItem>,
  modifier: Modifier = Modifier,
  alignment: Alignment = Alignment.TopEnd,
  offset: IntOffset = IntOffset(0, 12),
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
) {
  val colors = LiuliTheme.colors
  val origin = remember(alignment) {
    when (alignment) {
      Alignment.TopStart, Alignment.BottomStart -> TransformOrigin(0.15f, 0f)
      Alignment.TopCenter, Alignment.BottomCenter -> TransformOrigin(0.5f, 0f)
      else -> TransformOrigin(0.85f, 0f)
    }
  }

  LiuliPopupHost(
    expanded = expanded && items.isNotEmpty(),
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    opening = LiuliPopupOpening.Stretch,
    alignment = alignment,
    offset = offset,
    transformOrigin = origin,
    cornerRadius = LiuliDropdownMenuDefaults.CornerRadius,
    quick = quick,
    backdrop = backdrop,
  ) { openProgress ->
    val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
    val destructiveColor = if (colors.isDark) {
      LiuliDropdownMenuDefaults.DestructiveDark
    } else {
      LiuliDropdownMenuDefaults.DestructiveLight
    }
    val highlightColor = textPrimary.copy(alpha = if (colors.isDark) 0.12f else 0.08f)

    Column(
      modifier = Modifier
        .widthIn(min = LiuliDropdownMenuDefaults.MinWidth, max = LiuliDropdownMenuDefaults.MaxWidth)
        .padding(LiuliDropdownMenuDefaults.ContainerPadding),
    ) {
      items.forEachIndexed { index, item ->
        val itemT = popupStaggerProgress(openProgress, index)
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val labelColor = when {
          !item.enabled -> textPrimary.copy(alpha = 0.40f)
          item.destructive -> destructiveColor
          else -> textPrimary
        }

        Row(
          modifier = Modifier
            .graphicsLayer {
              alpha = itemT
              translationY = (1f - itemT) * -6f
            }
            .fillMaxWidth()
            .heightIn(min = LiuliDropdownMenuDefaults.ItemHeight)
            .clip(ContinuousRoundedCornerShape(LiuliDropdownMenuDefaults.ItemCornerRadius))
            .background(if (pressed && item.enabled) highlightColor else Color.Transparent)
            .clickable(
              enabled = item.enabled,
              role = Role.Button,
              interactionSource = interactionSource,
              indication = null,
              onClick = {
                onDismissRequest()
                item.onClick()
              },
            )
            .padding(horizontal = LiuliDropdownMenuDefaults.ItemHorizontalPadding),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = item.label,
            style = TextStyle(
              color = labelColor,
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
          if (item.icon != null) {
            item.icon.invoke(labelColor)
          } else if (item.glyph != null) {
            BasicText(
              text = item.glyph,
              style = TextStyle(
                color = labelColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              ),
            )
          }
        }
      }
    }
  }
}

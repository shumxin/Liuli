package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.concentricRadius
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlin.math.roundToInt

/**
 * How [LiuliDropdownMenu] opens over its trigger.
 *
 * When omitted (`null`), the menu stretches out of the trigger across a `12dp` gap
 * ([LiuliPopupOpening.Stretch]) and items arrive staggered one by one.
 */
enum class LiuliDropdownOver {
  /** Trigger unfolds into the menu centered directly over the trigger. */
  Center,
  /** Trigger unfolds into the menu starting from the trigger's own edge. */
  Edge,
}

/**
 * With [LiuliDropdownOver], which vertical direction the menu comes into place from.
 */
enum class LiuliDropdownFrom {
  Top,
  Bottom,
}

/**
 * An entry inside [LiuliDropdownMenu]: either an interactive [Action] or a [Separator] hairline.
 */
@Immutable
sealed interface LiuliDropdownEntry {
  @Immutable
  data class Action(
    val id: String,
    val label: String,
    val glyph: String? = null,
    val leadingIcon: (@Composable (tint: Color) -> Unit)? = null,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val closeOnSelect: Boolean = true,
    val onSelect: () -> Unit,
  ) : LiuliDropdownEntry

  @Immutable
  data object Separator : LiuliDropdownEntry
}

/**
 * Spec tokens for [LiuliDropdownMenu] aligned to Liquid Glass `DropdownMenu` (`OPEN`).
 */
object LiuliDropdownMenuDefaults {
  val MinWidth: Dp = 176.dp
  val MaxWidth: Dp = 264.dp
  val CornerRadius: Dp = 24.dp
  val ContainerPadding: Dp = 6.dp
  val ItemHeight: Dp = 40.dp
  val ItemCornerRadius: Dp = concentricRadius(CornerRadius, ContainerPadding)
  val ItemHorizontalPadding: Dp = 14.dp
  val ItemGap: Dp = 10.dp
  val StretchSideOffset: Dp = 12.dp
  val DestructiveLight: Color = Color(0xFFDC2626)
  val DestructiveDark: Color = Color(0xFFF87171)

  fun popupOpening(over: LiuliDropdownOver?): LiuliPopupOpening =
    if (over != null) LiuliPopupOpening.Morph else LiuliPopupOpening.Stretch

  fun defaultSideOffset(over: LiuliDropdownOver?): Dp =
    if (over != null) 0.dp else StretchSideOffset
}

/**
 * Liquid Glass Dropdown Menu (`OPEN`) aligned with `GlassDropdownMenu`.
 *
 * Supports both opening motions:
 * - Default (`over = null`): the frosted list stretches out from the trigger across a `12dp` gap
 *   with staggered item arrival and plays backwards on dismiss.
 * - Morph (`over = Center` or `Edge`): the trigger itself unfolds into the menu directly over or
 *   from the trigger's edge.
 *
 * Works with its built-in Clear glass trigger or inside a [LiuliButtonGroup] via [trigger].
 */
@Composable
fun LiuliDropdownMenu(
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  entries: List<LiuliDropdownEntry>,
  modifier: Modifier = Modifier,
  over: LiuliDropdownOver? = null,
  from: LiuliDropdownFrom = LiuliDropdownFrom.Top,
  alignment: Alignment = Alignment.TopCenter,
  sideOffset: Dp? = null,
  minWidth: Dp = LiuliDropdownMenuDefaults.MinWidth,
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  trigger: @Composable (open: Boolean, onToggle: () -> Unit) -> Unit,
) {
  val colors = LiuliTheme.colors
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var triggerHeightPx by remember { mutableIntStateOf(0) }
  val opening = LiuliDropdownMenuDefaults.popupOpening(over)
  val gapDp = sideOffset ?: LiuliDropdownMenuDefaults.defaultSideOffset(over)
  val gapPx = with(density) { gapDp.toPx().roundToInt() }

  val popupAlignment = when (over) {
    LiuliDropdownOver.Center -> Alignment.Center
    LiuliDropdownOver.Edge -> alignment
    null -> alignment
  }
  val popupOffset = when (over) {
    LiuliDropdownOver.Center -> IntOffset(0, gapPx)
    LiuliDropdownOver.Edge -> IntOffset(0, gapPx)
    null -> IntOffset(0, triggerHeightPx + gapPx)
  }
  val transformOrigin = when (over) {
    LiuliDropdownOver.Center -> TransformOrigin(0.5f, 0.5f)
    LiuliDropdownOver.Edge -> when (alignment) {
      Alignment.TopStart, Alignment.BottomStart -> TransformOrigin(0.15f, 0f)
      Alignment.TopEnd, Alignment.BottomEnd -> TransformOrigin(0.85f, 0f)
      else -> TransformOrigin(0.5f, 0f)
    }
    null -> when (alignment) {
      Alignment.TopStart, Alignment.BottomStart -> TransformOrigin(0.15f, 0f)
      Alignment.TopEnd, Alignment.BottomEnd -> TransformOrigin(0.85f, 0f)
      else -> TransformOrigin(0.5f, 0f)
    }
  }

  Box(modifier = modifier) {
    Box(
      modifier = Modifier
        .onSizeChanged { triggerHeightPx = it.height }
        .graphicsLayer {
          // When unfolding directly over the trigger (`over != null`), hide the trigger body
          // while the menu is out so it feels like one body of glass morphing.
          alpha = if (over != null && expanded) 0f else 1f
        },
    ) {
      trigger(expanded) { onExpandedChange(!expanded) }
    }

    LiuliPopupHost(
      expanded = expanded && entries.isNotEmpty(),
      onDismissRequest = { onExpandedChange(false) },
      opening = opening,
      alignment = popupAlignment,
      offset = popupOffset,
      transformOrigin = transformOrigin,
      cornerRadius = LiuliDropdownMenuDefaults.CornerRadius,
      quick = quick,
      morphFromBottom = from == LiuliDropdownFrom.Bottom,
      backdrop = effectiveBackdrop,
    ) { openProgress ->
      val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
      val destructiveColor = if (colors.isDark) {
        LiuliDropdownMenuDefaults.DestructiveDark
      } else {
        LiuliDropdownMenuDefaults.DestructiveLight
      }
      val highlightColor = textPrimary.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
      val separatorColor = textPrimary.copy(alpha = 0.15f)
      val staggerEnabled = over == null

      Column(
        modifier = Modifier
          .widthIn(min = minWidth, max = LiuliDropdownMenuDefaults.MaxWidth)
          .padding(LiuliDropdownMenuDefaults.ContainerPadding),
      ) {
        entries.forEachIndexed { index, entry ->
          val itemT = if (staggerEnabled) popupStaggerProgress(openProgress, index) else openProgress
          val itemModifier = Modifier.graphicsLayer {
            alpha = itemT
            translationY = if (staggerEnabled) (1f - itemT) * -6f else 0f
          }

          when (entry) {
            LiuliDropdownEntry.Separator -> {
              Box(
                modifier = itemModifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 4.dp)
                  .height(1.dp)
                  .background(separatorColor),
              )
            }
            is LiuliDropdownEntry.Action -> {
              val interactionSource = remember { MutableInteractionSource() }
              val pressed by interactionSource.collectIsPressedAsState()
              val tint = if (entry.destructive) destructiveColor else textPrimary
              val rowAlpha = if (entry.enabled) 1f else 0.40f

              Row(
                modifier = itemModifier
                  .fillMaxWidth()
                  .defaultMinSize(minHeight = LiuliDropdownMenuDefaults.ItemHeight)
                  .clip(ContinuousRoundedCornerShape(LiuliDropdownMenuDefaults.ItemCornerRadius))
                  .background(if (pressed && entry.enabled) highlightColor else Color.Transparent)
                  .clickable(
                    enabled = entry.enabled,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                      if (entry.closeOnSelect) onExpandedChange(false)
                      entry.onSelect()
                    },
                  )
                  .padding(horizontal = LiuliDropdownMenuDefaults.ItemHorizontalPadding)
                  .graphicsLayer { alpha = rowAlpha },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LiuliDropdownMenuDefaults.ItemGap),
              ) {
                if (entry.leadingIcon != null) {
                  entry.leadingIcon.invoke(tint)
                } else if (entry.glyph != null) {
                  BasicText(
                    text = entry.glyph,
                    style = TextStyle(
                      color = tint,
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Medium,
                    ),
                  )
                }
                BasicText(
                  text = entry.label,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  style = TextStyle(
                    color = tint,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Default Clear Liquid Glass trigger capsule for [LiuliDropdownMenu].
 */
@Composable
fun LiuliDropdownMenuTrigger(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: LiuliButtonSize = LiuliButtonSize.Md,
  trailingGlyph: String? = "⌄",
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
    size = size,
    tint = 0.6f,
    enabled = enabled,
    backdrop = backdrop,
    icon = trailingGlyph?.let { glyph ->
      {
        BasicText(
          text = glyph,
          style = TextStyle(
            color = tint.copy(alpha = 0.60f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
      }
    },
  )
}

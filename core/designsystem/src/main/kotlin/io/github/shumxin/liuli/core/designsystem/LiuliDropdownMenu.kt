package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var popupProgress by remember { mutableFloatStateOf(0f) }
  val opening = LiuliDropdownMenuDefaults.popupOpening(over)
  val gapDp = sideOffset ?: LiuliDropdownMenuDefaults.defaultSideOffset(over)
  val gapPx = with(density) { gapDp.toPx().roundToInt() }
  val marginPx = with(density) { 8.dp.roundToPx() }

  val placement = when (over) {
    LiuliDropdownOver.Center -> LiuliPopupPlacement.OverCenter
    LiuliDropdownOver.Edge -> if (from == LiuliDropdownFrom.Bottom) {
      LiuliPopupPlacement.OverBottomEdge
    } else {
      LiuliPopupPlacement.OverTopEdge
    }
    null -> LiuliPopupPlacement.Below
  }
  val horizAlign = when (alignment) {
    Alignment.TopStart, Alignment.CenterStart, Alignment.BottomStart -> Alignment.Start
    Alignment.TopEnd, Alignment.CenterEnd, Alignment.BottomEnd -> Alignment.End
    else -> Alignment.CenterHorizontally
  }
  val positionProvider = remember(placement, horizAlign, gapPx, marginPx) {
    LiuliAnchoredPopupPositionProvider(
      placement = placement,
      horizontalAlignment = horizAlign,
      gapPx = gapPx,
      marginPx = marginPx,
    )
  }

  val pivotX = when (horizAlign) {
    Alignment.Start -> 0.18f
    Alignment.End -> 0.82f
    else -> 0.5f
  }
  val transformOrigin = when (over) {
    LiuliDropdownOver.Center -> TransformOrigin(0.5f, 0.5f)
    LiuliDropdownOver.Edge -> TransformOrigin(pivotX, if (from == LiuliDropdownFrom.Bottom) 1f else 0f)
    null -> TransformOrigin(pivotX, 0f)
  }

  val neckTension = if (over == null && !a11y.reduceMotion) resolvePopupNeckTension(popupProgress) else 0f
  val recoilDipPx = with(density) { 4.dp.toPx() }
  val throwPx = with(density) { 10.dp.toPx() }

  Box(modifier = modifier) {
    Box(
      modifier = Modifier.graphicsLayer {
        if (over != null) {
          // Smoothly melt trigger into the morphing panel on open and reappear cleanly on close
          alpha = (1f - popupProgress * 3.2f).coerceIn(0f, 1f)
          val dir = if (from == LiuliDropdownFrom.Bottom) -1f else 1f
          translationY = popupProgress * throwPx * dir
          val s = 1f + popupProgress * 0.08f
          scaleX = s
          scaleY = s
        } else {
          translationY = neckTension * recoilDipPx
          scaleX = 1f - neckTension * 0.012f
          scaleY = 1f + neckTension * 0.022f
        }
      },
    ) {
      trigger(expanded) { onExpandedChange(!expanded) }
    }

    LiuliPopupHost(
      expanded = expanded && entries.isNotEmpty(),
      onDismissRequest = { onExpandedChange(false) },
      opening = opening,
      popupPositionProvider = positionProvider,
      transformOrigin = transformOrigin,
      cornerRadius = LiuliDropdownMenuDefaults.CornerRadius,
      quick = quick,
      morphFromBottom = from == LiuliDropdownFrom.Bottom,
      backdrop = effectiveBackdrop,
      onProgressChange = { popupProgress = it },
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
          val itemT = if (staggerEnabled) {
            popupStaggerProgress(openProgress, index)
          } else {
            ((openProgress - 0.14f) / 0.62f).coerceIn(0f, 1f)
          }
          val itemModifier = Modifier.graphicsLayer {
            alpha = itemT
            translationY = if (staggerEnabled) (1f - itemT) * -6f else 0f
            if (!staggerEnabled) {
              val s = 0.94f + 0.06f * itemT
              scaleX = s
              scaleY = s
            }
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
  val style = resolveLiuliButtonStyle(
    material = LiuliButtonMaterial.Clear,
    tint = 0.6f,
    borderColor = if (colors.isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f),
    enabled = enabled,
  )
  LiuliButton(
    onClick = onClick,
    modifier = modifier,
    size = size,
    style = style,
    enabled = enabled,
    backdrop = backdrop,
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BasicText(
        text = label,
        maxLines = 1,
        style = TextStyle(
          color = tint,
          fontSize = size.fontSize,
          fontWeight = FontWeight.SemiBold,
        ),
      )
      if (trailingGlyph != null) {
        Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val sw = this.size.minDimension * 0.15f
            val path = Path().apply {
              moveTo(w * 0.20f, h * 0.36f)
              lineTo(w * 0.50f, h * 0.66f)
              lineTo(w * 0.80f, h * 0.36f)
            }
            drawPath(path, tint.copy(alpha = 0.62f), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
          }
        }
      }
    }
  }
}

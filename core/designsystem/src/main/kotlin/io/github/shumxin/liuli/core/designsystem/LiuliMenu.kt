package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

@Immutable
data class LiuliMenuItem(
  val label: String,
  val glyph: String? = null,
  val destructive: Boolean = false,
  val enabled: Boolean = true,
  val onClick: () -> Unit,
)

/**
 * Cross-window Liquid Glass dropdown menu anchored inside an existing trigger `Box`.
 *
 * Upgraded to use [LiuliPopupHost] for frosted glass, staggered item entry, and smooth
 * frame-for-frame reverse close. For full trigger + `over` / `from` support, see the
 * [LiuliDropdownMenu] overload accepting [LiuliDropdownEntry].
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
          if (item.glyph != null) {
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

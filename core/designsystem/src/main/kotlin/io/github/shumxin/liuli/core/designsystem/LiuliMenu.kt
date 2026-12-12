package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliSprings
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode

@Immutable
data class LiuliMenuItem(
  val label: String,
  val glyph: String? = null,
  val destructive: Boolean = false,
  val enabled: Boolean = true,
  val onClick: () -> Unit,
)

/**
 * Cross-window Liquid Glass dropdown menu with fluid spring drop-morph entrance.
 *
 * Anchor inside a `Box` wrapping the trigger button; inherits the host window's
 * [LiuliBackdropState] via [LocalLiuliWindowBackdropState] so the menu refracts the live screen.
 */
@Composable
fun LiuliDropdownMenu(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  items: List<LiuliMenuItem>,
  modifier: Modifier = Modifier,
  alignment: Alignment = Alignment.TopEnd,
  offset: IntOffset = IntOffset(0, 12),
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
) {
  if (!expanded || items.isEmpty()) return

  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility

  val anim = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(expanded, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      anim.snapTo(1f)
    } else {
      anim.snapTo(0f)
      anim.animateTo(1f, LiuliSprings.LiquidAdhesion)
    }
  }

  val origin = remember(alignment) {
    when (alignment) {
      Alignment.TopStart, Alignment.BottomStart -> TransformOrigin(0.15f, 0f)
      Alignment.TopCenter, Alignment.BottomCenter -> TransformOrigin(0.5f, 0f)
      else -> TransformOrigin(0.85f, 0f)
    }
  }

  Popup(
    alignment = alignment,
    offset = offset,
    onDismissRequest = onDismissRequest,
    properties = PopupProperties(focusable = true),
  ) {
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides backdrop,
    ) {
      val t = anim.value
      val menuStyle = remember(colors.isDark) {
        LiuliStyle.Regular.copy(
          scrimOpacity = if (colors.isDark) 0.24f else 0.28f,
          rimStyle = LiuliRimStyle.Diagonal,
          shadowElevation = 14.dp,
        )
      }

      LiuliSurface(
        modifier = modifier
          .widthIn(min = 184.dp, max = 260.dp)
          .graphicsLayer {
            transformOrigin = origin
            // Asymmetric drop-morph feel: pinches narrower early, settles smoothly
            scaleX = 0.80f + 0.20f * t
            scaleY = 0.86f + 0.14f * t
            alpha = t.coerceIn(0f, 1f)
          },
        shape = shapes.xl,
        style = menuStyle,
        backdrop = backdrop,
      ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
          items.forEachIndexed { index, item ->
            val labelColor = when {
              !item.enabled -> colors.inkTertiary
              item.destructive -> colors.accentCoral
              else -> colors.inkPrimary
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clickable(
                  enabled = item.enabled,
                  role = Role.Button,
                  onClick = {
                    onDismissRequest()
                    item.onClick()
                  },
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BasicText(
                text = item.label,
                style = TextStyle(
                  color = labelColor,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  shadow = liuliTextShadow(),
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
            if (index < items.lastIndex) {
              LiuliHairlineDivider(horizontalInset = 12.dp)
            }
          }
        }
      }
    }
  }
}

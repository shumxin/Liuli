package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode

/**
 * Opening choreography modes matching Liquid Glass `GlassPopup`.
 */
enum class LiuliPopupOpening {
  /** Select / neck-style DropdownMenu: swells out of the trigger across a 12dp gap. */
  Stretch,
  /** Popover / center-over DropdownMenu: unfolds directly over/from its trigger. */
  Morph,
  /** Full Menu: grows out from an anchor side (`Top / Bottom / Start / End`). */
  Grow,
}

private val PopupOpenEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PopupCloseEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/**
 * Shared animated cross-window Liquid Glass popup surface powering [LiuliSelect],
 * [LiuliDropdownMenu], [LiuliPopover], and [LiuliMenu].
 *
 * Keeps the `Popup` mounted while closing so the reverse animation plays smoothly frame-for-frame,
 * and propagates Liuli theme & live backdrop locals across Android's popup window boundary.
 */
@Composable
fun LiuliPopupHost(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  opening: LiuliPopupOpening = LiuliPopupOpening.Stretch,
  alignment: Alignment = Alignment.TopStart,
  offset: IntOffset = IntOffset.Zero,
  popupPositionProvider: PopupPositionProvider? = null,
  transformOrigin: TransformOrigin = TransformOrigin(0.5f, 0f),
  cornerRadius: Dp = 24.dp,
  quick: Boolean = false,
  morphFromBottom: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  content: @Composable BoxScope.(openProgress: Float) -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var mounted by remember { mutableStateOf(expanded) }
  val progress = remember { Animatable(if (expanded) 1f else 0f) }

  LaunchedEffect(expanded, a11y.reduceMotion, quick, opening) {
    if (expanded) {
      mounted = true
      if (a11y.reduceMotion) {
        progress.snapTo(1f)
      } else if (quick) {
        progress.animateTo(1f, tween(durationMillis = 250, easing = PopupOpenEase))
      } else {
        val damping = when (opening) {
          LiuliPopupOpening.Stretch -> 0.78f
          LiuliPopupOpening.Morph -> 0.82f
          LiuliPopupOpening.Grow -> 0.80f
        }
        val stiffness = when (opening) {
          LiuliPopupOpening.Stretch -> 380f
          LiuliPopupOpening.Morph -> 420f
          LiuliPopupOpening.Grow -> 400f
        }
        progress.animateTo(1f, spring(dampingRatio = damping, stiffness = stiffness))
      }
    } else if (mounted) {
      if (a11y.reduceMotion) {
        progress.snapTo(0f)
      } else {
        val closeMs = if (quick) 190 else 230
        progress.animateTo(0f, tween(durationMillis = closeMs, easing = PopupCloseEase))
      }
      mounted = false
    }
  }

  if (!mounted) return

  val t = progress.value.coerceIn(0f, 1.08f)
  val alphaVal = progress.value.coerceIn(0f, 1f)
  val stretchShiftPx = with(density) { 12.dp.toPx() }

  val popupBody: @Composable () -> Unit = {
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides effectiveBackdrop,
    ) {
      LiuliCard(
        modifier = modifier.graphicsLayer {
          this.transformOrigin = transformOrigin
          when (opening) {
            LiuliPopupOpening.Stretch -> {
              scaleX = 0.90f + 0.10f * t
              scaleY = 0.62f + 0.38f * t
              translationY = (1f - alphaVal) * -stretchShiftPx
            }
            LiuliPopupOpening.Morph -> {
              scaleX = 0.76f + 0.24f * t
              scaleY = 0.74f + 0.26f * t
              val morphShift = if (morphFromBottom) stretchShiftPx * 0.75f else -stretchShiftPx * 0.75f
              translationY = (1f - alphaVal) * morphShift
            }
            LiuliPopupOpening.Grow -> {
              scaleX = 0.82f + 0.18f * t
              scaleY = 0.78f + 0.22f * t
            }
          }
          alpha = alphaVal
        },
        shape = ContinuousRoundedCornerShape(cornerRadius),
        tint = if (colors.isDark) 0.72f else 0.86f,
        blur = 6.dp,
        borderColor = if (colors.isDark) {
          androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f)
        } else {
          androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f)
        },
        backdrop = effectiveBackdrop,
      ) {
        Box(content = { content(alphaVal) })
      }
    }
  }

  if (popupPositionProvider != null) {
    Popup(
      popupPositionProvider = popupPositionProvider,
      onDismissRequest = onDismissRequest,
      properties = PopupProperties(focusable = true),
      content = popupBody,
    )
  } else {
    Popup(
      alignment = alignment,
      offset = offset,
      onDismissRequest = onDismissRequest,
      properties = PopupProperties(focusable = true),
      content = popupBody,
    )
  }
}

/**
 * Computes staggered arrival progress (`0..1`) for the [index]-th item inside an opening popup.
 */
internal fun popupStaggerProgress(openProgress: Float, index: Int): Float {
  val delay = (index * 0.07f).coerceAtMost(0.42f)
  val span = (1f - delay).coerceAtLeast(0.25f)
  return ((openProgress - delay) / span).coerceIn(0f, 1f)
}

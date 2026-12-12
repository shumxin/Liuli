package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class LiuliScrollEdge {
  Top,
  Bottom,
}

/**
 * Companion soft progressive scroll-edge fade placed behind floating glass bars
 * (modeled after iOS 26 `UILiuliScrollEdgeEffect` and `XHSFakeEdgeFadeView`).
 *
 * Uses a 4-stop non-linear ramp (`0.86 -> 0.58 -> 0.22 -> 0.0` at `0.0, 0.40, 0.74, 1.0`)
 * that smoothly fades in across the first `16.dp` of scroll travel, preserving legibility
 * under floating top/bottom glass chrome with zero shader cost.
 */
@Composable
fun LiuliScrollEdgeEffect(
  scrollProgress: () -> Float,
  modifier: Modifier = Modifier,
  edge: LiuliScrollEdge = LiuliScrollEdge.Top,
  height: Dp = 88.dp,
  baseColor: Color = LiuliTheme.colors.edgeFadeBase,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .drawBehind {
        val p = scrollProgress().coerceIn(0f, 1f)
        if (p <= 0.005f) return@drawBehind
        val stops = if (edge == LiuliScrollEdge.Top) {
          arrayOf(
            0.00f to baseColor.copy(alpha = 0.86f * p),
            0.40f to baseColor.copy(alpha = 0.58f * p),
            0.74f to baseColor.copy(alpha = 0.22f * p),
            1.00f to baseColor.copy(alpha = 0f),
          )
        } else {
          arrayOf(
            0.00f to baseColor.copy(alpha = 0f),
            0.26f to baseColor.copy(alpha = 0.22f * p),
            0.60f to baseColor.copy(alpha = 0.58f * p),
            1.00f to baseColor.copy(alpha = 0.86f * p),
          )
        }
        drawRect(brush = Brush.verticalGradient(colorStops = stops))
      },
  )
}

/**
 * Computes a smooth `0f..1f` edge visibility ramp over [rampDistance] from a [LazyListState].
 * Defers snapshot reading into the draw phase so scrolling never triggers parent recomposition.
 */
@Composable
fun rememberLiuliScrollEdgeProgress(
  listState: LazyListState,
  rampDistance: Dp = 16.dp,
): () -> Float {
  val rampPx = with(LocalDensity.current) { rampDistance.toPx().coerceAtLeast(1f) }
  val progressState = remember(listState, rampPx) {
    derivedStateOf {
      if (listState.firstVisibleItemIndex > 0) {
        1f
      } else {
        (listState.firstVisibleItemScrollOffset.toFloat() / rampPx).coerceIn(0f, 1f)
      }
    }
  }
  return remember(progressState) { { progressState.value } }
}

/**
 * Computes a smooth `0f..1f` edge visibility ramp over [rampDistance] from a [ScrollState].
 * Defers snapshot reading into the draw phase so scrolling never triggers parent recomposition.
 */
@Composable
fun rememberLiuliScrollEdgeProgress(
  scrollState: ScrollState,
  rampDistance: Dp = 16.dp,
): () -> Float {
  val rampPx = with(LocalDensity.current) { rampDistance.toPx().coerceAtLeast(1f) }
  val progressState = remember(scrollState, rampPx) {
    derivedStateOf {
      (scrollState.value.toFloat() / rampPx).coerceIn(0f, 1f)
    }
  }
  return remember(progressState) { { progressState.value } }
}

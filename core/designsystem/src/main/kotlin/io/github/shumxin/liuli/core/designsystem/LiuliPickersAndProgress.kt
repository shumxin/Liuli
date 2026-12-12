package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Snapping vertical wheel picker with a central Liquid Glass selection capsule and
 * smooth perspective alpha/scale falloff for off-center rows.
 */
@Composable
fun LiuliWheelPicker(
  items: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  visibleCount: Int = 5,
  itemHeight: Dp = 38.dp,
) {
  if (items.isEmpty()) return
  val colors = LiuliTheme.colors
  val clampedInitial = selectedIndex.coerceIn(0, items.lastIndex)
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = clampedInitial)
  val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
  val halfCount = visibleCount / 2

  val centeredIndex by remember(listState, items.size) {
    derivedStateOf {
      val layout = listState.layoutInfo
      val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
      layout.visibleItemsInfo
        .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
        ?.index
        ?.coerceIn(0, items.lastIndex)
        ?: clampedInitial
    }
  }

  LaunchedEffect(centeredIndex) {
    if (centeredIndex != selectedIndex) {
      onSelect(centeredIndex)
    }
  }

  val totalHeight = itemHeight * visibleCount
  val lensFill = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.07f)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(totalHeight),
    contentAlignment = Alignment.Center,
  ) {
    // Center selection lens indicator
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp)
        .height(itemHeight)
        .clip(LiuliTheme.shapes.capsule)
        .background(lensFill),
    )

    LazyColumn(
      state = listState,
      flingBehavior = flingBehavior,
      contentPadding = PaddingValues(vertical = itemHeight * halfCount),
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      itemsIndexed(items = items) { index, label ->
        val dist = abs(index - centeredIndex)
        val scale = (1f - dist * 0.09f).coerceAtLeast(0.76f)
        val alpha = (1f - dist * 0.30f).coerceAtLeast(0.28f)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(itemHeight)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              this.alpha = alpha
            },
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = label,
            style = TextStyle(
              color = if (dist == 0) colors.inkPrimary else colors.inkSecondary,
              fontSize = 15.sp,
              fontWeight = if (dist == 0) FontWeight.SemiBold else FontWeight.Normal,
              fontFeatureSettings = "tnum",
            ),
          )
        }
      }
    }
  }
}

/**
 * Determinate luminous capsule progress bar.
 */
@Composable
fun LiuliProgressBar(
  progress: Float,
  modifier: Modifier = Modifier,
  height: Dp = 8.dp,
  accentColor: Color = LiuliTheme.colors.accentBlue,
) {
  val colors = LiuliTheme.colors
  val clamped = progress.coerceIn(0f, 1f)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .clip(LiuliTheme.shapes.capsule)
      .background(colors.trackInactive),
  ) {
    if (clamped > 0.001f) {
      Box(
        modifier = Modifier
          .fillMaxWidth(clamped)
          .fillMaxHeight()
          .clip(LiuliTheme.shapes.capsule)
          .background(
            Brush.horizontalGradient(
              colors = listOf(
                accentColor.copy(alpha = 0.80f),
                accentColor,
                Color.White.copy(alpha = 0.85f),
              )
            )
          ),
      )
    }
  }
}

/**
 * Continuous luminous arc activity spinner honoring [LiuliTheme.accessibility].reduceMotion.
 */
@Composable
fun LiuliSpinner(
  modifier: Modifier = Modifier,
  size: Dp = 28.dp,
  strokeWidth: Dp = 3.dp,
  accentColor: Color = LiuliTheme.colors.accentCyan,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility

  val angle = if (a11y.reduceMotion) {
    45f
  } else {
    val transition = rememberInfiniteTransition(label = "liuliSpinner")
    val animAngle by transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 950, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "spinnerRotation",
    )
    animAngle
  }

  Canvas(modifier = modifier.size(size)) {
    val strokePx = strokeWidth.toPx()
    drawArc(
      color = colors.trackInactive.copy(alpha = 0.45f),
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      style = Stroke(width = strokePx),
    )
    drawArc(
      brush = Brush.sweepGradient(
        colors = listOf(
          accentColor.copy(alpha = 0.05f),
          accentColor,
          Color.White,
        )
      ),
      startAngle = angle,
      sweepAngle = 250f,
      useCenter = false,
      style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )
  }
}

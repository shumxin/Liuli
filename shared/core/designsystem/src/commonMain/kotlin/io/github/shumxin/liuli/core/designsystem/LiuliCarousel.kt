@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Scroll axis for [LiuliCarousel].
 */
enum class LiuliCarouselOrientation {
  Horizontal,
  Vertical,
}

/**
 * Spec tokens and pure interpolation helpers for [LiuliCarousel] (`BROWSE`).
 */
object LiuliCarouselDefaults {
  const val NeighborScale: Float = 0.90f
  const val NeighborAlpha: Float = 0.50f
  val DotSize: Dp = 8.dp
  val ActiveBarLength: Dp = 24.dp
  val ControlButtonSize: Dp = 40.dp
  val SlideCornerRadius: Dp = 20.dp
  /** Target visual gap between the centered active slide and its scaled neighbors. */
  val SlideGap: Dp = 12.dp
  /** Default fraction of viewport width occupied by the centered horizontal slide. */
  const val HorizontalSlideWidthFraction: Float = 0.68f
  const val DotMorphDurationMs: Int = 400
  /** Critically damped soft glide spring stiffness (`ω ≈ 6 rad/s`, zero bounce) for programmatic / autoplay transitions. */
  const val GlideSpringStiffness: Float = 36f
  const val GlideSpringDampingRatio: Float = Spring.DampingRatioNoBouncy

  /** Interpolates slide scale (`1.0` at center -> `0.90` at 1+ steps away). */
  fun slideScale(distance: Float): Float {
    val t = abs(distance).coerceIn(0f, 1f)
    return 1f - (1f - NeighborScale) * t
  }

  /** Interpolates slide alpha (`1.0` at center -> `0.50` at 1+ steps away). */
  fun slideAlpha(distance: Float): Float {
    val t = abs(distance).coerceIn(0f, 1f)
    return 1f - (1f - NeighborAlpha) * t
  }

  /** Computes the target logical index when stepping by [delta], respecting [loop]. */
  fun stepPage(current: Int, delta: Int, count: Int, loop: Boolean): Int {
    if (count <= 0) return 0
    val next = current + delta
    return if (loop) ((next % count) + count) % count else next.coerceIn(0, count - 1)
  }

  /** Computes the shortest signed delta on a circular ring from [current] to [target]. */
  fun shortestCircularDelta(current: Int, target: Int, count: Int): Int {
    if (count <= 1) return 0
    val cur = ((current % count) + count) % count
    val dst = ((target % count) + count) % count
    var delta = dst - cur
    if (delta > count / 2) delta -= count
    if (delta < -count / 2) delta += count
    return delta
  }

  /** Maps a virtual pager index back into `0 until count`. */
  fun logicalPage(virtualPage: Int, count: Int): Int {
    if (count <= 0) return 0
    return ((virtualPage % count) + count) % count
  }

  /**
   * Computes the raw pager `pageSpacing` needed so the rendered visual gap between the active
   * slide (`1.0×`) and an adjacent neighbor (`NeighborScale`) matches [visualGap].
   *
   * Because `graphicsLayer` scales slides around their center, an adjacent pair already pulls
   * apart visually by `(1 - NeighborScale) * 0.5 * slideLength`; subtracting that inset keeps
   * side gutters crisp and leaves generous room for peeking neighbor cards.
   */
  fun effectivePagerSpacing(slideLength: Dp, visualGap: Dp = SlideGap): Dp {
    val scaleInset = slideLength * ((1f - NeighborScale) * 0.5f)
    return (visualGap - scaleInset).coerceAtLeast(0.dp)
  }
}

private val CarouselDotEase = CubicBezierEasing(0.645f, 0.045f, 0.355f, 1f)

private enum class CarouselControlIcon {
  Play,
  Pause,
  PrevHorizontal,
  NextHorizontal,
  PrevVertical,
  NextVertical,
}

/**
 * Liquid Glass Carousel (`BROWSE`).
 *
 * - Displays the active slide centered (`SnapPosition.Center`) at full scale and brightness while
 *   neighboring slides peek in at `0.90×` scale and `50%` opacity; tapping a neighbor smoothly
 *   glides it to the center.
 * - Supports both [LiuliCarouselOrientation.Horizontal] and [LiuliCarouselOrientation.Vertical],
 *   seamless forward circular looping ([loop] = true), critically-damped soft glide transitions
 *   (`ω ≈ 6 rad/s`, zero bounce), optional auto-rotation ([intervalMs] > 0) with live progress-bar
 *   fill inside the active dot capsule, and glass Play/Pause + Previous/Next discs.
 */
@Composable
fun LiuliCarousel(
  pageCount: Int,
  modifier: Modifier = Modifier,
  initialPage: Int = 0,
  orientation: LiuliCarouselOrientation = LiuliCarouselOrientation.Horizontal,
  loop: Boolean = true,
  intervalMs: Long = 0L,
  initialPlaying: Boolean = intervalMs > 0L,
  slideHeight: Dp = 224.dp,
  verticalViewportHeight: Dp = 320.dp,
  slideWidthFraction: Float = LiuliCarouselDefaults.HorizontalSlideWidthFraction,
  slideGap: Dp = LiuliCarouselDefaults.SlideGap,
  showControls: Boolean = true,
  backdrop: LiuliBackdropState? = null,
  onPageChanged: ((Int) -> Unit)? = null,
  slideContent: @Composable (page: Int, isActive: Boolean) -> Unit,
) {
  if (pageCount <= 0) return

  val a11y = LiuliTheme.accessibility
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current
  val scope = rememberCoroutineScope()

  val safeInitial = initialPage.coerceIn(0, pageCount - 1)
  val circularLoop = loop && pageCount > 1
  val virtualCount = remember(pageCount, circularLoop) {
    if (circularLoop) pageCount * 400 else pageCount
  }
  val virtualInitial = remember(pageCount, circularLoop, safeInitial) {
    if (circularLoop) {
      val mid = (virtualCount / 2) - ((virtualCount / 2) % pageCount)
      mid + safeInitial
    } else {
      safeInitial
    }
  }

  val pagerState = rememberPagerState(
    initialPage = virtualInitial,
    pageCount = { virtualCount },
  )
  val activeLogicalPage = LiuliCarouselDefaults.logicalPage(pagerState.currentPage, pageCount)

  // Keep the same logical slide centered when toggling loop mode at runtime.
  LaunchedEffect(circularLoop, pageCount) {
    val logical = LiuliCarouselDefaults.logicalPage(pagerState.currentPage, pageCount)
    val anchor = if (circularLoop) {
      val mid = (virtualCount / 2) - ((virtualCount / 2) % pageCount)
      mid + logical
    } else {
      logical
    }
    if (pagerState.currentPage != anchor) {
      pagerState.scrollToPage(anchor)
    }
  }

  var isPlaying by remember(intervalMs) { mutableStateOf(initialPlaying && intervalMs > 0L) }
  val fillProgress = remember { Animatable(if (intervalMs > 0L && isPlaying) 0f else 1f) }
  var glideJob by remember { mutableStateOf<Job?>(null) }

  val glideSpec = remember {
    spring<Float>(
      dampingRatio = LiuliCarouselDefaults.GlideSpringDampingRatio,
      stiffness = LiuliCarouselDefaults.GlideSpringStiffness,
    )
  }

  fun animateToVirtualPage(targetVirtual: Int) {
    val clamped = targetVirtual.coerceIn(0, virtualCount - 1)
    glideJob?.cancel()
    glideJob = scope.launch {
      if (a11y.reduceMotion) {
        pagerState.scrollToPage(clamped)
      } else {
        pagerState.animateScrollToPage(page = clamped, animationSpec = glideSpec)
      }
    }
  }

  fun goToLogicalPage(logicalTarget: Int) {
    val target = logicalTarget.coerceIn(0, pageCount - 1)
    if (circularLoop) {
      val delta = LiuliCarouselDefaults.shortestCircularDelta(activeLogicalPage, target, pageCount)
      if (delta != 0) {
        animateToVirtualPage(pagerState.currentPage + delta)
      }
    } else {
      animateToVirtualPage(target)
    }
  }

  fun stepBy(delta: Int) {
    if (circularLoop) {
      animateToVirtualPage(pagerState.currentPage + delta)
    } else {
      val next = (pagerState.currentPage + delta).coerceIn(0, pageCount - 1)
      if (next != pagerState.currentPage) animateToVirtualPage(next)
    }
  }

  LaunchedEffect(activeLogicalPage) {
    onPageChanged?.invoke(activeLogicalPage)
  }

  // Auto-rotation progress bar fill: keyed on settledPage + isScrollInProgress so the slide glide
  // launched on `scope` is NEVER cancelled mid-transition when currentPage crosses the 50% midpoint.
  LaunchedEffect(
    pagerState.settledPage,
    pagerState.isScrollInProgress,
    isPlaying,
    intervalMs,
    circularLoop,
    pageCount,
    a11y.reduceMotion,
  ) {
    if (intervalMs <= 0L || !isPlaying || pageCount <= 1) {
      fillProgress.snapTo(1f)
      return@LaunchedEffect
    }
    if (pagerState.isScrollInProgress) {
      fillProgress.snapTo(0f)
      return@LaunchedEffect
    }
    fillProgress.snapTo(0f)
    fillProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(
        durationMillis = intervalMs.toInt().coerceAtLeast(500),
        easing = LinearEasing,
      ),
    )
    if (isPlaying && !pagerState.isScrollInProgress) {
      if (circularLoop) {
        animateToVirtualPage(pagerState.settledPage + 1)
      } else if (pagerState.settledPage < pageCount - 1) {
        animateToVirtualPage(pagerState.settledPage + 1)
      } else {
        isPlaying = false
      }
    }
  }

  if (orientation == LiuliCarouselOrientation.Horizontal) {
    Column(
      modifier = modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .height(slideHeight),
      ) {
        val cardWidth = (maxWidth * slideWidthFraction.coerceIn(0.45f, 0.90f)).coerceAtMost(308.dp)
        val sidePad = ((maxWidth - cardWidth) / 2f).coerceAtLeast(0.dp)
        val pagerSpacing = LiuliCarouselDefaults.effectivePagerSpacing(cardWidth, slideGap)

        HorizontalPager(
          state = pagerState,
          contentPadding = PaddingValues(horizontal = sidePad),
          pageSize = PageSize.Fixed(cardWidth),
          pageSpacing = pagerSpacing,
          beyondBoundsPageCount = 2,
          modifier = Modifier.fillMaxSize(),
        ) { virtualPage ->
          val distance = (pagerState.currentPage - virtualPage) + pagerState.currentPageOffsetFraction
          val s = LiuliCarouselDefaults.slideScale(distance)
          val a = LiuliCarouselDefaults.slideAlpha(distance)
          val isActive = virtualPage == pagerState.currentPage
          val logicalIdx = LiuliCarouselDefaults.logicalPage(virtualPage, pageCount)

          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                scaleX = s
                scaleY = s
                alpha = a
              }
              .clip(ContinuousRoundedCornerShape(LiuliCarouselDefaults.SlideCornerRadius))
              .then(
                if (!isActive) {
                  Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { animateToVirtualPage(virtualPage) },
                  )
                } else {
                  Modifier
                },
              ),
          ) {
            slideContent(logicalIdx, isActive)
          }
        }
      }

      if (showControls) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (intervalMs > 0L) {
            CarouselGlassDisc(
              icon = if (isPlaying) CarouselControlIcon.Pause else CarouselControlIcon.Play,
              contentDescription = if (isPlaying) "Pause" else "Play",
              enabled = true,
              backdrop = effectiveBackdrop,
              onClick = { isPlaying = !isPlaying },
            )
          }

          CarouselDotsPill(
            pageCount = pageCount,
            currentPage = activeLogicalPage,
            vertical = false,
            fillProgress = fillProgress.value,
            backdrop = effectiveBackdrop,
            onSelectPage = { goToLogicalPage(it) },
          )

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CarouselGlassDisc(
              icon = CarouselControlIcon.PrevHorizontal,
              contentDescription = "Previous slide",
              enabled = circularLoop || activeLogicalPage > 0,
              backdrop = effectiveBackdrop,
              onClick = { stepBy(-1) },
            )
            CarouselGlassDisc(
              icon = CarouselControlIcon.NextHorizontal,
              contentDescription = "Next slide",
              enabled = circularLoop || activeLogicalPage < pageCount - 1,
              backdrop = effectiveBackdrop,
              onClick = { stepBy(+1) },
            )
          }
        }
      }
    }
  } else {
    // Vertical orientation: controls flank the slides on left (play + dots) and right (up + down)
    Row(
      modifier = modifier
        .fillMaxWidth()
        .height(verticalViewportHeight),
      horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (showControls) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (intervalMs > 0L) {
            CarouselGlassDisc(
              icon = if (isPlaying) CarouselControlIcon.Pause else CarouselControlIcon.Play,
              contentDescription = if (isPlaying) "Pause" else "Play",
              size = 34.dp,
              enabled = true,
              backdrop = effectiveBackdrop,
              onClick = { isPlaying = !isPlaying },
            )
          }
          CarouselDotsPill(
            pageCount = pageCount,
            currentPage = activeLogicalPage,
            vertical = true,
            fillProgress = fillProgress.value,
            backdrop = effectiveBackdrop,
            onSelectPage = { goToLogicalPage(it) },
          )
        }
      }

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight(),
      ) {
        val cardHeight = (maxHeight * 0.62f).coerceAtMost(220.dp)
        val vertPad = ((maxHeight - cardHeight) / 2f).coerceAtLeast(0.dp)
        val pagerSpacing = LiuliCarouselDefaults.effectivePagerSpacing(cardHeight, slideGap)

        VerticalPager(
          state = pagerState,
          contentPadding = PaddingValues(vertical = vertPad),
          pageSize = PageSize.Fixed(cardHeight),
          pageSpacing = pagerSpacing,
          beyondBoundsPageCount = 2,
          modifier = Modifier.fillMaxSize(),
        ) { virtualPage ->
          val distance = (pagerState.currentPage - virtualPage) + pagerState.currentPageOffsetFraction
          val s = LiuliCarouselDefaults.slideScale(distance)
          val a = LiuliCarouselDefaults.slideAlpha(distance)
          val isActive = virtualPage == pagerState.currentPage
          val logicalIdx = LiuliCarouselDefaults.logicalPage(virtualPage, pageCount)

          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                scaleX = s
                scaleY = s
                alpha = a
              }
              .clip(ContinuousRoundedCornerShape(LiuliCarouselDefaults.SlideCornerRadius))
              .then(
                if (!isActive) {
                  Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { animateToVirtualPage(virtualPage) },
                  )
                } else {
                  Modifier
                },
              ),
          ) {
            slideContent(logicalIdx, isActive)
          }
        }
      }

      if (showControls) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CarouselGlassDisc(
            icon = CarouselControlIcon.PrevVertical,
            contentDescription = "Previous slide",
            size = 34.dp,
            enabled = circularLoop || activeLogicalPage > 0,
            backdrop = effectiveBackdrop,
            onClick = { stepBy(-1) },
          )
          CarouselGlassDisc(
            icon = CarouselControlIcon.NextVertical,
            contentDescription = "Next slide",
            size = 34.dp,
            enabled = circularLoop || activeLogicalPage < pageCount - 1,
            backdrop = effectiveBackdrop,
            onClick = { stepBy(+1) },
          )
        }
      }
    }
  }
}

@Composable
private fun CarouselDotsPill(
  pageCount: Int,
  currentPage: Int,
  vertical: Boolean,
  fillProgress: Float,
  backdrop: LiuliBackdropState?,
  onSelectPage: (Int) -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val ink = if (colors.isDark) Color.White else Color(0xFF171717)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.08f)

  LiuliCard(
    shape = ContinuousRoundedCornerShape.Capsule,
    tint = if (colors.isDark) 0.68f else 0.78f,
    blur = 6.dp,
    borderColor = borderColor,
    backdrop = backdrop,
  ) {
    val dotContent: @Composable (Int) -> Unit = { idx ->
      val selected = idx == currentPage
      val targetLength = if (selected) LiuliCarouselDefaults.ActiveBarLength else LiuliCarouselDefaults.DotSize
      val length by animateDpAsState(
        targetValue = targetLength,
        animationSpec = if (a11y.reduceMotion) {
          tween(1)
        } else {
          tween(LiuliCarouselDefaults.DotMorphDurationMs, easing = CarouselDotEase)
        },
        label = "carouselDot_$idx",
      )

      val dotModifier = if (vertical) {
        Modifier.width(LiuliCarouselDefaults.DotSize).height(length)
      } else {
        Modifier.width(length).height(LiuliCarouselDefaults.DotSize)
      }

      Box(
        modifier = dotModifier
          .clip(ContinuousRoundedCornerShape.Capsule)
          .background(ink.copy(alpha = if (selected) 0.24f else 0.28f))
          .clickable(
            role = Role.Button,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { onSelectPage(idx) },
          ),
      ) {
        if (selected) {
          Box(
            modifier = if (vertical) {
              Modifier
                .fillMaxWidth()
                .fillMaxHeight(fillProgress.coerceIn(0f, 1f))
                .background(ink)
            } else {
              Modifier
                .fillMaxHeight()
                .fillMaxWidth(fillProgress.coerceIn(0f, 1f))
                .background(ink)
            },
          )
        }
      }
    }

    if (vertical) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        repeat(pageCount) { dotContent(it) }
      }
    } else {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(pageCount) { dotContent(it) }
      }
    }
  }
}

@Composable
private fun CarouselGlassDisc(
  icon: CarouselControlIcon,
  contentDescription: String,
  enabled: Boolean,
  backdrop: LiuliBackdropState?,
  onClick: () -> Unit,
  size: Dp = LiuliCarouselDefaults.ControlButtonSize,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  LiuliButton(
    onClick = onClick,
    modifier = Modifier
      .size(size)
      .semantics { this.contentDescription = contentDescription },
    size = LiuliButtonSize.Md,
    contentPadding = PaddingValues(0.dp),
    enabled = enabled,
    backdrop = backdrop,
  ) {
    Canvas(modifier = Modifier.size(15.dp)) {
      val s = this.size.minDimension / 24f
      val stroke = Stroke(width = 2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
      when (icon) {
        CarouselControlIcon.Play -> {
          val p = Path().apply {
            moveTo(7.5f * s, 5.5f * s)
            lineTo(19f * s, 12f * s)
            lineTo(7.5f * s, 18.5f * s)
            close()
          }
          drawPath(p, color = tint)
        }

        CarouselControlIcon.Pause -> {
          drawRoundRect(
            color = tint,
            topLeft = Offset(6.5f * s, 5.5f * s),
            size = Size(3.6f * s, 13f * s),
            cornerRadius = CornerRadius(1.2f * s, 1.2f * s),
          )
          drawRoundRect(
            color = tint,
            topLeft = Offset(13.9f * s, 5.5f * s),
            size = Size(3.6f * s, 13f * s),
            cornerRadius = CornerRadius(1.2f * s, 1.2f * s),
          )
        }

        CarouselControlIcon.PrevHorizontal -> {
          val p = Path().apply {
            moveTo(15f * s, 6f * s)
            lineTo(9f * s, 12f * s)
            lineTo(15f * s, 18f * s)
          }
          drawPath(p, color = tint, style = stroke)
        }

        CarouselControlIcon.NextHorizontal -> {
          val p = Path().apply {
            moveTo(9f * s, 6f * s)
            lineTo(15f * s, 12f * s)
            lineTo(9f * s, 18f * s)
          }
          drawPath(p, color = tint, style = stroke)
        }

        CarouselControlIcon.PrevVertical -> {
          val p = Path().apply {
            moveTo(6f * s, 15f * s)
            lineTo(12f * s, 9f * s)
            lineTo(18f * s, 15f * s)
          }
          drawPath(p, color = tint, style = stroke)
        }

        CarouselControlIcon.NextVertical -> {
          val p = Path().apply {
            moveTo(6f * s, 9f * s)
            lineTo(12f * s, 15f * s)
            lineTo(18f * s, 9f * s)
          }
          drawPath(p, color = tint, style = stroke)
        }
      }
    }
  }
}

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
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
 * Spec tokens and pure interpolation helpers for [LiuliCarousel] aligned with `CAROUSEL`
 * in `glass-carousel.tsx`.
 */
object LiuliCarouselDefaults {
  const val NeighborScale: Float = 0.90f
  const val NeighborAlpha: Float = 0.50f
  val DotSize: Dp = 8.dp
  val ActiveBarLength: Dp = 24.dp
  val ControlButtonSize: Dp = 40.dp
  val SlideCornerRadius: Dp = 20.dp
  val SlideGap: Dp = 12.dp
  const val DotMorphDurationMs: Int = 400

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

  /** Computes the target index when stepping by [delta], respecting [loop]. */
  fun stepPage(current: Int, delta: Int, count: Int, loop: Boolean): Int {
    if (count <= 0) return 0
    val next = current + delta
    return if (loop) ((next % count) + count) % count else next.coerceIn(0, count - 1)
  }
}

private val CarouselDotEase = CubicBezierEasing(0.645f, 0.045f, 0.355f, 1f)

/**
 * Liquid Glass Carousel (`BROWSE`) aligned with `GlassCarousel`.
 *
 * - Displays the active slide centered at full scale and brightness while neighboring slides peek
 *   in at `0.90×` scale and `50%` opacity; tapping a neighbor smoothly centers it.
 * - Supports both [LiuliCarouselOrientation.Horizontal] and [LiuliCarouselOrientation.Vertical],
 *   optional auto-rotation ([intervalMs] > 0) with live progress-bar fill inside the active dot
 *   capsule, and glass Play/Pause + Previous/Next discs.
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
  val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { pageCount })
  var isPlaying by remember(intervalMs) { mutableStateOf(initialPlaying && intervalMs > 0L) }
  val fillProgress = remember { Animatable(if (intervalMs > 0L && isPlaying) 0f else 1f) }

  LaunchedEffect(pagerState.currentPage) {
    onPageChanged?.invoke(pagerState.currentPage)
  }

  // Auto-rotation progress bar fill along the active dot bar.
  LaunchedEffect(pagerState.currentPage, isPlaying, intervalMs, loop, pageCount, a11y.reduceMotion) {
    if (intervalMs <= 0L || !isPlaying || pageCount <= 1) {
      fillProgress.snapTo(1f)
      return@LaunchedEffect
    }
    fillProgress.snapTo(0f)
    fillProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = intervalMs.toInt().coerceAtLeast(500), easing = LinearEasing),
    )
    if (isPlaying && !pagerState.isScrollInProgress) {
      val next = LiuliCarouselDefaults.stepPage(pagerState.currentPage, +1, pageCount, loop)
      if (next != pagerState.currentPage) {
        pagerState.animateScrollToPage(next)
      } else {
        isPlaying = false
      }
    }
  }

  fun goTo(page: Int) {
    val target = page.coerceIn(0, pageCount - 1)
    scope.launch {
      if (a11y.reduceMotion) pagerState.scrollToPage(target)
      else pagerState.animateScrollToPage(target)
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
        val cardWidth = (maxWidth * 0.72f).coerceAtMost(308.dp)
        val sidePad = ((maxWidth - cardWidth) / 2f).coerceAtLeast(16.dp)

        HorizontalPager(
          state = pagerState,
          contentPadding = PaddingValues(horizontal = sidePad),
          pageSize = PageSize.Fixed(cardWidth),
          pageSpacing = LiuliCarouselDefaults.SlideGap,
          modifier = Modifier.fillMaxSize(),
        ) { page ->
          val distance = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
          val s = LiuliCarouselDefaults.slideScale(distance)
          val a = LiuliCarouselDefaults.slideAlpha(distance)
          val isActive = page == pagerState.currentPage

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
                    onClick = { goTo(page) },
                  )
                } else {
                  Modifier
                },
              ),
          ) {
            slideContent(page, isActive)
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
              glyph = if (isPlaying) "❚❚" else "▶",
              enabled = true,
              backdrop = effectiveBackdrop,
              onClick = { isPlaying = !isPlaying },
            )
          }

          CarouselDotsPill(
            pageCount = pageCount,
            currentPage = pagerState.currentPage,
            vertical = false,
            fillProgress = fillProgress.value,
            backdrop = effectiveBackdrop,
            onSelectPage = { goTo(it) },
          )

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CarouselGlassDisc(
              glyph = "‹",
              enabled = loop || pagerState.currentPage > 0,
              backdrop = effectiveBackdrop,
              onClick = {
                goTo(LiuliCarouselDefaults.stepPage(pagerState.currentPage, -1, pageCount, loop))
              },
            )
            CarouselGlassDisc(
              glyph = "›",
              enabled = loop || pagerState.currentPage < pageCount - 1,
              backdrop = effectiveBackdrop,
              onClick = {
                goTo(LiuliCarouselDefaults.stepPage(pagerState.currentPage, +1, pageCount, loop))
              },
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
              glyph = if (isPlaying) "❚❚" else "▶",
              size = 34.dp,
              enabled = true,
              backdrop = effectiveBackdrop,
              onClick = { isPlaying = !isPlaying },
            )
          }
          CarouselDotsPill(
            pageCount = pageCount,
            currentPage = pagerState.currentPage,
            vertical = true,
            fillProgress = fillProgress.value,
            backdrop = effectiveBackdrop,
            onSelectPage = { goTo(it) },
          )
        }
      }

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight(),
      ) {
        val cardHeight = (maxHeight * 0.62f).coerceAtMost(220.dp)
        val vertPad = ((maxHeight - cardHeight) / 2f).coerceAtLeast(16.dp)

        VerticalPager(
          state = pagerState,
          contentPadding = PaddingValues(vertical = vertPad),
          pageSize = PageSize.Fixed(cardHeight),
          pageSpacing = LiuliCarouselDefaults.SlideGap,
          modifier = Modifier.fillMaxSize(),
        ) { page ->
          val distance = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
          val s = LiuliCarouselDefaults.slideScale(distance)
          val a = LiuliCarouselDefaults.slideAlpha(distance)
          val isActive = page == pagerState.currentPage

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
                    onClick = { goTo(page) },
                  )
                } else {
                  Modifier
                },
              ),
          ) {
            slideContent(page, isActive)
          }
        }
      }

      if (showControls) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CarouselGlassDisc(
            glyph = "↑",
            size = 34.dp,
            enabled = loop || pagerState.currentPage > 0,
            backdrop = effectiveBackdrop,
            onClick = {
              goTo(LiuliCarouselDefaults.stepPage(pagerState.currentPage, -1, pageCount, loop))
            },
          )
          CarouselGlassDisc(
            glyph = "↓",
            size = 34.dp,
            enabled = loop || pagerState.currentPage < pageCount - 1,
            backdrop = effectiveBackdrop,
            onClick = {
              goTo(LiuliCarouselDefaults.stepPage(pagerState.currentPage, +1, pageCount, loop))
            },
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
  glyph: String,
  enabled: Boolean,
  backdrop: LiuliBackdropState?,
  onClick: () -> Unit,
  size: Dp = LiuliCarouselDefaults.ControlButtonSize,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  LiuliButton(
    onClick = onClick,
    modifier = Modifier.size(size),
    size = LiuliButtonSize.Md,
    contentPadding = PaddingValues(0.dp),
    enabled = enabled,
    backdrop = backdrop,
  ) {
    BasicText(
      text = glyph,
      style = TextStyle(
        color = tint,
        fontSize = if (glyph.length > 1) 11.sp else 16.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

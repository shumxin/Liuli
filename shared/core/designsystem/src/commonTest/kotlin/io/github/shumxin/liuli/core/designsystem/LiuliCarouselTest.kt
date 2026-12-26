package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliCarouselTest {

  @Test
  fun slideScaleAndAlpha_interpolateBetweenCenterAndNeighbor() {
    assertEquals(1.0f, LiuliCarouselDefaults.slideScale(0f), 1e-4f)
    assertEquals(0.95f, LiuliCarouselDefaults.slideScale(0.5f), 1e-4f)
    assertEquals(0.90f, LiuliCarouselDefaults.slideScale(1.0f), 1e-4f)
    assertEquals(0.90f, LiuliCarouselDefaults.slideScale(-2.0f), 1e-4f)

    assertEquals(1.0f, LiuliCarouselDefaults.slideAlpha(0f), 1e-4f)
    assertEquals(0.75f, LiuliCarouselDefaults.slideAlpha(0.5f), 1e-4f)
    assertEquals(0.50f, LiuliCarouselDefaults.slideAlpha(1.0f), 1e-4f)
  }

  @Test
  fun stepPage_wrapsWhenLoopingAndClampsOtherwise() {
    assertEquals(0, LiuliCarouselDefaults.stepPage(3, +1, count = 4, loop = true))
    assertEquals(3, LiuliCarouselDefaults.stepPage(0, -1, count = 4, loop = true))
    assertEquals(3, LiuliCarouselDefaults.stepPage(3, +1, count = 4, loop = false))
    assertEquals(0, LiuliCarouselDefaults.stepPage(0, -1, count = 4, loop = false))
  }

  @Test
  fun shortestCircularDelta_picksShortestArcAcrossSeam() {
    assertEquals(1, LiuliCarouselDefaults.shortestCircularDelta(4, 0, count = 5))
    assertEquals(-1, LiuliCarouselDefaults.shortestCircularDelta(0, 4, count = 5))
    assertEquals(2, LiuliCarouselDefaults.shortestCircularDelta(1, 3, count = 5))
    assertEquals(-2, LiuliCarouselDefaults.shortestCircularDelta(1, 4, count = 5))
    assertEquals(0, LiuliCarouselDefaults.shortestCircularDelta(2, 2, count = 5))
  }

  @Test
  fun logicalPage_wrapsNegativeAndLargeVirtualIndices() {
    assertEquals(0, LiuliCarouselDefaults.logicalPage(1000, count = 5))
    assertEquals(1, LiuliCarouselDefaults.logicalPage(1001, count = 5))
    assertEquals(4, LiuliCarouselDefaults.logicalPage(-1, count = 5))
  }

  @Test
  fun effectivePagerSpacing_compensatesForNeighborScaleInset() {
    // 200dp slide scaled to 0.90× pulls inward by 10dp -> 12dp visual gap needs 2dp raw spacing.
    assertEquals(2f, LiuliCarouselDefaults.effectivePagerSpacing(200.dp, visualGap = 12.dp).value, 1e-3f)
    // Large slides where scale inset exceeds desired visual gap clamp cleanly at 0dp.
    assertEquals(0f, LiuliCarouselDefaults.effectivePagerSpacing(300.dp, visualGap = 12.dp).value, 1e-3f)
  }
}

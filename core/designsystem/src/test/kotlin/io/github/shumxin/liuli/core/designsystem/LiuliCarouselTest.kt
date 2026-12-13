package io.github.shumxin.liuli.core.designsystem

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
}

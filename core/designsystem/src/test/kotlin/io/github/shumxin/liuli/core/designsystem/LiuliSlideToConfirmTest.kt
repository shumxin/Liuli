package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliSlideToConfirmTest {

  @Test
  fun slideSizeTokens_matchReferenceTrackAndThumbHeights() {
    assertEquals(40.dp, LiuliSlideSize.Sm.trackHeight)
    assertEquals(32.dp, LiuliSlideSize.Sm.thumbSize)
    assertEquals(48.dp, LiuliSlideSize.Md.trackHeight)
    assertEquals(40.dp, LiuliSlideSize.Md.thumbSize)
    assertEquals(56.dp, LiuliSlideSize.Lg.trackHeight)
    assertEquals(48.dp, LiuliSlideSize.Lg.thumbSize)
    assertEquals(96.dp, LiuliSlideSize.Xl.trackHeight)
    assertEquals(88.dp, LiuliSlideSize.Xl.thumbSize)
  }

  @Test
  fun confirmDecision_respectsThresholdAndFlickVelocity() {
    assertTrue(shouldConfirmSlideRelease(progress = 0.91f, velocityPxPerMs = 0f))
    assertFalse(shouldConfirmSlideRelease(progress = 0.85f, velocityPxPerMs = 0.2f))
    // Past 50% with fast forward flick confirms cleanly
    assertTrue(shouldConfirmSlideRelease(progress = 0.55f, velocityPxPerMs = 0.75f))
    // Below 50% never confirms even on fast flick
    assertFalse(shouldConfirmSlideRelease(progress = 0.40f, velocityPxPerMs = 1.5f))
  }

  @Test
  fun chevronToCheckInterpolation_matchesEndpoints() {
    val start = interpolateSlideMarkPoints(0f)
    val end = interpolateSlideMarkPoints(1f)
    for (i in 0 until 6) {
      assertEquals(SLIDE_CHEVRON_PTS[i], start[i], 1e-4f)
      assertEquals(SLIDE_CHECK_PTS[i], end[i], 1e-4f)
    }
  }
}

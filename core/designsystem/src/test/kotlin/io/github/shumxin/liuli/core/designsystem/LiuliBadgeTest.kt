package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliBadgeTest {

  @Test
  fun badgeDefaults_matchReferenceConstants() {
    assertEquals(0.4f, BADGE_DEFAULT_SPEED, 1e-5f)
    assertEquals(0.82f, BADGE_DEFAULT_TINT, 1e-5f)
    assertEquals(3.5f, BADGE_BOOST_MULTIPLIER, 1e-5f)
  }

  @Test
  fun flowRate_acceleratesWhenBoostedAndDeceleratesAtRest() {
    var rate = 1f
    repeat(120) {
      rate = stepBadgeFlowRate(rate, boosted = true, dtSeconds = 1f / 60f)
    }
    assertTrue("Boosted rate should approach 3.5x", rate > 3.2f)

    repeat(180) {
      rate = stepBadgeFlowRate(rate, boosted = false, dtSeconds = 1f / 60f)
    }
    assertTrue("Resting rate should decay back near 1.0x", rate < 1.1f)
  }
}

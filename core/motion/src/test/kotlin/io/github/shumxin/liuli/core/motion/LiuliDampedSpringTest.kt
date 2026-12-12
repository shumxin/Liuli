package io.github.shumxin.liuli.core.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliDampedSpringTest {

  @Test
  fun underdampedSlideSpring_convergesAndSettlesAtTarget() {
    val spring = LiuliDampedSpring(value = 0f)
    var moving = true
    var steps = 0
    while (moving && steps < 240) {
      moving = spring.step(target = 120f, params = LiuliEngineSprings.Slide, dtSeconds = 1f / 60f)
      steps++
    }
    assertFalse("Slide spring should settle well within 4 seconds", moving)
    assertEquals(120f, spring.value, 1e-3f)
    assertEquals(0f, spring.velocity, 1e-3f)
  }

  @Test
  fun criticallyDampedDragSpring_tracksRapidlyWithoutOvershoot() {
    val spring = LiuliDampedSpring(value = 0f)
    var maxValue = 0f
    for (i in 0 until 60) {
      spring.step(target = 100f, params = LiuliEngineSprings.Drag, dtSeconds = 1f / 60f)
      if (spring.value > maxValue) maxValue = spring.value
    }
    assertTrue("Drag spring should not noticeably overshoot target", maxValue <= 100.2f)
    assertEquals(100f, spring.value, 0.1f)
  }
}

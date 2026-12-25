package io.github.shumxin.liuli.core.motion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
    assertFalse(moving, "Slide spring should settle well within 4 seconds")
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
    assertTrue(maxValue <= 100.2f, "Drag spring should not noticeably overshoot target")
    assertEquals(100f, spring.value, 0.1f)
  }
}

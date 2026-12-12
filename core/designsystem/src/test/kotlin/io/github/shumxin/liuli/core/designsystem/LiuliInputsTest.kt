package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliInputsTest {

  @Test
  fun stepClamped_respectsRangeBoundsAndStepSize() {
    assertEquals(15, stepClamped(current = 10, delta = 5, range = 0..100))
    assertEquals(100, stepClamped(current = 98, delta = 5, range = 0..100))
    assertEquals(0, stepClamped(current = 2, delta = -5, range = 0..100))
    assertEquals(10, stepClamped(current = 10, delta = 0, range = 0..100))
  }
}

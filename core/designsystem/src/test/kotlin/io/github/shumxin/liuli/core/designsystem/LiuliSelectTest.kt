package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliSelectTest {

  @Test
  fun popupStagger_ordersItemsSequentiallyAndClampsEndpoints() {
    assertEquals(0f, popupStaggerProgress(0f, 0), 1e-4f)
    assertEquals(1f, popupStaggerProgress(1f, 0), 1e-4f)
    assertEquals(1f, popupStaggerProgress(1f, 5), 1e-4f)
    val first = popupStaggerProgress(0.35f, 0)
    val third = popupStaggerProgress(0.35f, 2)
    assertTrue("Earlier items should arrive before later items", first > third)
  }
}

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliMenuTest {

  private val window = IntSize(1080, 2340)
  private val anchor = IntRect(left = 480, top = 1000, right = 600, bottom = 1120)
  private val popup = IntSize(400, 360)

  @Test
  fun calculatePosition_placesMenuOnEachSide() {
    val below = LiuliMenuDefaults.calculatePosition(anchor, window, popup, LiuliMenuSide.Bottom, 16, 24)
    assertEquals(1136, below.y)

    val above = LiuliMenuDefaults.calculatePosition(anchor, window, popup, LiuliMenuSide.Top, 16, 24)
    assertEquals(1000 - 360 - 16, above.y)

    val start = LiuliMenuDefaults.calculatePosition(anchor, window, popup, LiuliMenuSide.Start, 16, 24)
    assertEquals(480 - 400 - 16, start.x)

    val end = LiuliMenuDefaults.calculatePosition(anchor, window, popup, LiuliMenuSide.End, 16, 24)
    assertEquals(600 + 16, end.x)
  }

  @Test
  fun calculatePosition_flipsWhenNearBottomEdge() {
    val nearBottom = IntRect(left = 480, top = 2150, right = 600, bottom = 2270)
    val pos = LiuliMenuDefaults.calculatePosition(nearBottom, window, popup, LiuliMenuSide.Bottom, 16, 24)
    assertTrue("Expected menu to flip above anchor, got y=${pos.y}", pos.y < nearBottom.top)
  }

  @Test
  fun rowCornerRadius_isConcentricWithContainerPadding() {
    assertEquals(
      LiuliMenuDefaults.CornerRadius - LiuliMenuDefaults.ContainerPadding,
      LiuliMenuDefaults.RowCornerRadius,
    )
    assertEquals(18.dp, LiuliMenuDefaults.RowCornerRadius)
  }
}

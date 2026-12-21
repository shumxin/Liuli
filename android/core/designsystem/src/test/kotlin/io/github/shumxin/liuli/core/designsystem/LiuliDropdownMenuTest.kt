package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliDropdownMenuTest {

  @Test
  fun popupOpening_matchesOverMode() {
    assertEquals(LiuliPopupOpening.Stretch, LiuliDropdownMenuDefaults.popupOpening(null))
    assertEquals(LiuliPopupOpening.Morph, LiuliDropdownMenuDefaults.popupOpening(LiuliDropdownOver.Center))
    assertEquals(LiuliPopupOpening.Morph, LiuliDropdownMenuDefaults.popupOpening(LiuliDropdownOver.Edge))
  }

  @Test
  fun defaultSideOffset_uses12dpForStretchAndZeroForMorph() {
    assertEquals(12.dp, LiuliDropdownMenuDefaults.defaultSideOffset(null))
    assertEquals(0.dp, LiuliDropdownMenuDefaults.defaultSideOffset(LiuliDropdownOver.Center))
    assertEquals(0.dp, LiuliDropdownMenuDefaults.defaultSideOffset(LiuliDropdownOver.Edge))
  }

  @Test
  fun dimensions_matchLiquidGlassReference() {
    assertEquals(176.dp, LiuliDropdownMenuDefaults.MinWidth)
    assertEquals(24.dp, LiuliDropdownMenuDefaults.CornerRadius)
    assertEquals(40.dp, LiuliDropdownMenuDefaults.ItemHeight)
    assertEquals(18.dp, LiuliDropdownMenuDefaults.ItemCornerRadius)
  }

  @Test
  fun anchoredPopupPosition_centersAndEdgesAccurately() {
    val anchor = IntRect(left = 400, top = 500, right = 600, bottom = 560)
    val window = IntSize(width = 1080, height = 2340)
    val popup = IntSize(width = 360, height = 300)

    val below = calculateAnchoredPopupPosition(
      anchorBounds = anchor,
      windowSize = window,
      popupSize = popup,
      placement = LiuliPopupPlacement.Below,
      gapPx = 24,
    )
    assertEquals(IntOffset(x = 320, y = 584), below)

    val centered = calculateAnchoredPopupPosition(
      anchorBounds = anchor,
      windowSize = window,
      popupSize = popup,
      placement = LiuliPopupPlacement.OverCenter,
    )
    assertEquals(IntOffset(x = 320, y = 380), centered)

    val topEdge = calculateAnchoredPopupPosition(
      anchorBounds = anchor,
      windowSize = window,
      popupSize = popup,
      placement = LiuliPopupPlacement.OverTopEdge,
    )
    assertEquals(IntOffset(x = 320, y = 500), topEdge)

    val bottomEdge = calculateAnchoredPopupPosition(
      anchorBounds = anchor,
      windowSize = window,
      popupSize = popup,
      placement = LiuliPopupPlacement.OverBottomEdge,
    )
    assertEquals(IntOffset(x = 320, y = 260), bottomEdge)
    assertTrue("OverBottomEdge unfolds upward above OverTopEdge", bottomEdge.y < topEdge.y)

    val endAligned = calculateAnchoredPopupPosition(
      anchorBounds = anchor,
      windowSize = window,
      popupSize = popup,
      placement = LiuliPopupPlacement.OverCenter,
      horizontalAlignment = Alignment.End,
    )
    assertEquals(600 - 360, endAligned.x)
  }
}

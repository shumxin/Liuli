package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
}

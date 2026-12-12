package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliButtonGroupTest {

  @Test
  fun buttonGroupSizeTokens_matchTotalRowHeightAndConcentricVerticalCorners() {
    // Sm: 28 + 2*2 = 32dp total; corner = 28/2 + 2 = 16dp
    assertEquals(32.dp, LiuliButtonGroupSize.Sm.itemHeight + LiuliButtonGroupSize.Sm.bodyPadding * 2)
    assertEquals(16.dp, LiuliButtonGroupSize.Sm.verticalOuterCorner)

    // Md: 32 + 4*2 = 40dp total; corner = 32/2 + 4 = 20dp
    assertEquals(40.dp, LiuliButtonGroupSize.Md.itemHeight + LiuliButtonGroupSize.Md.bodyPadding * 2)
    assertEquals(20.dp, LiuliButtonGroupSize.Md.verticalOuterCorner)

    // Lg: 40 + 4*2 = 48dp total; corner = 40/2 + 4 = 24dp
    assertEquals(48.dp, LiuliButtonGroupSize.Lg.itemHeight + LiuliButtonGroupSize.Lg.bodyPadding * 2)
    assertEquals(24.dp, LiuliButtonGroupSize.Lg.verticalOuterCorner)
  }
}

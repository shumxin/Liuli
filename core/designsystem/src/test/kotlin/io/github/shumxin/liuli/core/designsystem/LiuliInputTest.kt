package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliInputTest {

  @Test
  fun sizes_matchLiquidGlassInputHeights() {
    assertEquals(32.dp, LiuliInputSize.Sm.height)
    assertEquals(40.dp, LiuliInputSize.Md.height)
    assertEquals(48.dp, LiuliInputSize.Lg.height)
  }

  @Test
  fun dropletGap_isQuarterOfHeight() {
    assertEquals(8.dp, LiuliInputDefaults.dropletGap(LiuliInputSize.Sm))
    assertEquals(10.dp, LiuliInputDefaults.dropletGap(LiuliInputSize.Md))
    assertEquals(12.dp, LiuliInputDefaults.dropletGap(LiuliInputSize.Lg))
  }

  @Test
  fun validationTimings_matchReference() {
    assertEquals(200, LiuliInputDefaults.ShakeDurationMs)
    assertEquals(2000L, LiuliInputDefaults.ErrorHideAfterMs)
    assertEquals(300, LiuliInputDefaults.ErrorLeaveDurationMs)
  }
}

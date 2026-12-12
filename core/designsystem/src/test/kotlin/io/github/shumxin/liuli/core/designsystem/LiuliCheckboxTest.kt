package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliCheckboxTest {

  @Test
  fun checkboxSizeAndShapeTokens_matchReferenceSpec() {
    assertEquals(18.dp, LiuliCheckboxSize.Sm.boxSize)
    assertEquals(22.dp, LiuliCheckboxSize.Md.boxSize)
    assertEquals(28.dp, LiuliCheckboxSize.Lg.boxSize)
    assertEquals(6.6f, LiuliCheckboxShape.Rounded.cornerRadiusPx(22f), 1e-3f)
    assertEquals(11.0f, LiuliCheckboxShape.Circle.cornerRadiusPx(22f), 1e-3f)
    assertEquals(1.20f, CHECKBOX_CAP_OVERHANG, 1e-4f)
    assertEquals(1.18f, CHECKBOX_DEFAULT_SWELL, 1e-4f)
  }
}

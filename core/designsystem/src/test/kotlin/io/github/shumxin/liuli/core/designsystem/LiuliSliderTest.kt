package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliSliderTest {

  @Test
  fun sliderSizeTokens_matchReferenceTrackHeightsAndProportionalLensUnits() {
    assertEquals(8.dp, LiuliSliderSize.Sm.trackHeight)
    assertEquals(12.dp, LiuliSliderSize.Md.trackHeight)
    assertEquals(18.dp, LiuliSliderSize.Lg.trackHeight)
    assertEquals(26.dp, LiuliSliderSize.Xl.trackHeight)
    assertEquals(49.5f, LiuliSliderSize.Md.restThumbWidth.value, 0.1f)
    assertEquals(25.5f, LiuliSliderSize.Md.restThumbHeight.value, 0.1f)
    assertEquals(91.875f, LiuliSliderSize.Md.heldLensWidth.value, 0.1f)
    assertEquals(45.0f, LiuliSliderSize.Md.heldLensHeight.value, 0.1f)
  }

  @Test
  fun quantizeSliderValue_snapsToStepAndClampsWithinRange() {
    assertEquals(40f, quantizeSliderValue(0.39f, 0f..100f, step = 5f), 1e-4f)
    assertEquals(100f, quantizeSliderValue(1.5f, 0f..100f, step = 1f), 1e-4f)
    assertEquals(0f, quantizeSliderValue(-0.3f, 0f..100f, step = 1f), 1e-4f)
  }
}

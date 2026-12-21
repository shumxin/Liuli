package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliSliderTest {

  @Test
  fun sliderSizeTokens_matchReferenceTrackHeightsAndProportionalLensUnits() {
    assertEquals(6.dp, LiuliSliderSize.Sm.trackHeight)
    assertEquals(9.dp, LiuliSliderSize.Md.trackHeight)
    assertEquals(13.dp, LiuliSliderSize.Lg.trackHeight)
    assertEquals(18.dp, LiuliSliderSize.Xl.trackHeight)
    // Exact RangeSlider.tsx golden ratios: REST = 132x68, LENS = 245x120 relative to TRACK = 32
    assertEquals(132f / 32f, LiuliSliderSize.Md.restThumbWidth.value / LiuliSliderSize.Md.trackHeight.value, 1e-4f)
    assertEquals(68f / 32f, LiuliSliderSize.Md.restThumbHeight.value / LiuliSliderSize.Md.trackHeight.value, 1e-4f)
    assertEquals(245f / 32f, LiuliSliderSize.Md.heldLensWidth.value / LiuliSliderSize.Md.trackHeight.value, 1e-4f)
    assertEquals(120f / 32f, LiuliSliderSize.Md.heldLensHeight.value / LiuliSliderSize.Md.trackHeight.value, 1e-4f)
  }

  @Test
  fun sliderInset_keepsRestingFlushAndLimitsHeldOverhangBeforeIcons() {
    val restHalfW = LiuliSliderSize.Md.restThumbWidth.value * 0.5f
    val heldHalfW = LiuliSliderSize.Md.heldLensWidth.value * 0.5f
    // At rest (pc = 0): inset equals full half-width so thumb stops flush with track ends
    assertEquals(restHalfW, resolveSliderInsetPx(restHalfW, pressProgress = 0f), 1e-4f)
    // Held (pc = 1): overhang past track end is 44% of heldHalfW (~15.2dp < 16dp icon gap)
    val heldInset = resolveSliderInsetPx(heldHalfW, pressProgress = 1f)
    val overhangDp = heldHalfW - heldInset
    assertEquals(heldHalfW * 0.44f, overhangDp, 1e-3f)
    assertEquals(true, overhangDp < 16f)
  }

  @Test
  fun quantizeSliderValue_snapsToStepAndClampsWithinRange() {
    assertEquals(40f, quantizeSliderValue(0.39f, 0f..100f, step = 5f), 1e-4f)
    assertEquals(100f, quantizeSliderValue(1.5f, 0f..100f, step = 1f), 1e-4f)
    assertEquals(0f, quantizeSliderValue(-0.3f, 0f..100f, step = 1f), 1e-4f)
  }
}

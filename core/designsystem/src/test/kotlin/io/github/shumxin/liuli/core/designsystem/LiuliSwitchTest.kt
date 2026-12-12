package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliSwitchTest {

  @Test
  fun switchSizeTokens_matchReferenceTrackAndKnobProportions() {
    assertEquals(22.dp, LiuliSwitchSize.Sm.trackHeight)
    assertEquals(28.dp, LiuliSwitchSize.Md.trackHeight)
    assertEquals(36.dp, LiuliSwitchSize.Lg.trackHeight)
    assertEquals(63.93f, LiuliSwitchSize.Md.trackWidth.value, 0.1f)
    assertEquals(37.8f, LiuliSwitchSize.Md.knobWidth.value, 0.1f)
    assertEquals(23.8f, LiuliSwitchSize.Md.knobHeight.value, 0.1f)
  }

  @Test
  fun releaseDecision_handlesTapDragAndFlick() {
    // Simple tap toggles
    assertTrue(resolveSwitchReleaseState(currentChecked = false, moved = false, dragFraction = 0f, velocityPxPerMs = 0f))
    assertFalse(resolveSwitchReleaseState(currentChecked = true, moved = false, dragFraction = 1f, velocityPxPerMs = 0f))
    // Drag past midpoint
    assertTrue(resolveSwitchReleaseState(currentChecked = false, moved = true, dragFraction = 0.6f, velocityPxPerMs = 0f))
    assertFalse(resolveSwitchReleaseState(currentChecked = true, moved = true, dragFraction = 0.4f, velocityPxPerMs = 0f))
    // Quick flick wins even before midpoint
    assertTrue(resolveSwitchReleaseState(currentChecked = false, moved = true, dragFraction = 0.2f, velocityPxPerMs = 0.25f))
    assertFalse(resolveSwitchReleaseState(currentChecked = true, moved = true, dragFraction = 0.8f, velocityPxPerMs = -0.25f))
  }
}

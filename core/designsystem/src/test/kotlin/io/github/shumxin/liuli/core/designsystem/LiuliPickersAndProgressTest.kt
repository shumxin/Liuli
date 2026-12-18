package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliPickersAndProgressTest {

  @Test
  fun progressSize_matchesAppleLinearTrackScale() {
    assertEquals(4.dp, LiuliProgressSize.Sm.trackHeight)
    assertEquals(6.dp, LiuliProgressSize.Md.trackHeight)
    assertEquals(8.dp, LiuliProgressSize.Lg.trackHeight)
  }

  @Test
  fun indeterminateSpan_staysNormalizedWithMinimumCapsuleWidth() {
    for (i in 0..20) {
      val phase = i / 20f
      val (start, end) = LiuliProgressDefaults.indeterminateSpan(phase)
      assertTrue("start $start out of bounds at phase $phase", start in 0f..1f)
      assertTrue("end $end out of bounds at phase $phase", end in 0f..1f)
      assertTrue("end $end < start $start at phase $phase", end >= start)
    }
    val (midStart, midEnd) = LiuliProgressDefaults.indeterminateSpan(0.45f)
    assertTrue("Expected visible shuttle span at mid-cycle", midEnd - midStart >= 0.25f)
  }

  @Test
  fun activityPetalAlpha_peaksAtHeadAndDecaysSmoothlyAroundRing() {
    val head = LiuliProgressDefaults.activityPetalAlpha(petalIndex = 0, phase = 0f)
    val quarterBehind = LiuliProgressDefaults.activityPetalAlpha(petalIndex = 9, phase = 0f)
    val opposite = LiuliProgressDefaults.activityPetalAlpha(petalIndex = 6, phase = 0f)
    val justAhead = LiuliProgressDefaults.activityPetalAlpha(petalIndex = 1, phase = 0f)

    assertEquals(LiuliProgressDefaults.MaxPetalAlpha, head, 0.001f)
    assertTrue(head > quarterBehind)
    assertTrue(quarterBehind > opposite)
    assertTrue(opposite > justAhead)
    assertTrue(justAhead >= LiuliProgressDefaults.MinPetalAlpha)
  }

  @Test
  fun resolveTrackColor_usesSubtleVibrancyInLightAndDark() {
    val lightTrack = LiuliProgressDefaults.resolveTrackColor(isDark = false)
    val darkTrack = LiuliProgressDefaults.resolveTrackColor(isDark = true)
    assertTrue(lightTrack.alpha in 0.08f..0.14f)
    assertTrue(darkTrack.alpha in 0.12f..0.20f)
  }
}

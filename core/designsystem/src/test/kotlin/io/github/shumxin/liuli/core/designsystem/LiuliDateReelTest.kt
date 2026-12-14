package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LiuliDateReelTest {

  @Test
  fun daysInMonth_handlesLeapYearsCorrectly() {
    assertEquals(29, LiuliDateReelDefaults.daysInMonth(2024, 2))
    assertEquals(28, LiuliDateReelDefaults.daysInMonth(2026, 2))
    assertEquals(28, LiuliDateReelDefaults.daysInMonth(2100, 2))
    assertEquals(29, LiuliDateReelDefaults.daysInMonth(2000, 2))
    assertEquals(30, LiuliDateReelDefaults.daysInMonth(2026, 4))
    assertEquals(31, LiuliDateReelDefaults.daysInMonth(2026, 12))
  }

  @Test
  fun dateTime_normalizesAndFormatsIsoModes() {
    val feb31 = LiuliDateTime(2026, 2, 31, 9, 5).normalized()
    assertEquals(28, feb31.day)
    assertEquals("2026-02-28T09:05", feb31.toIsoString(LiuliDateReelMode.DateTime))
    assertEquals("2026-02-28", feb31.toIsoString(LiuliDateReelMode.Date))
    assertEquals("09:05", feb31.toIsoString(LiuliDateReelMode.Time))
  }

  @Test
  fun drumProjection_centersAtFullScaleAndHidesPast90Degrees() {
    val center = LiuliDateReelDefaults.drumProjection(0f, 36f)
    assertTrue(center.visible)
    assertEquals(0f, center.offsetYPx, 1e-4f)
    assertEquals(1f, center.scaleX, 1e-4f)
    assertEquals(1f, center.scaleY, 1e-4f)
    assertEquals(1f, center.alpha, 1e-4f)

    val tilted = LiuliDateReelDefaults.drumProjection(2f, 36f)
    assertTrue(tilted.visible)
    assertTrue(tilted.offsetYPx > 0f)
    assertTrue(tilted.scaleY < 1f && tilted.alpha < 1f)

    val behind = LiuliDateReelDefaults.drumProjection(5f, 36f)
    assertFalse(behind.visible)
  }

  @Test
  fun tapOffsetToRows_invertsDrumProjectionAccurately() {
    val rowPx = 36f
    for (rows in listOf(-3f, -2f, -1f, 0f, 1f, 2f, 3f)) {
      val proj = LiuliDateReelDefaults.drumProjection(rows, rowPx)
      val recovered = LiuliDateReelDefaults.tapOffsetToRows(proj.offsetYPx, rowPx)
      assertEquals(rows, recovered, 1e-3f)
    }
  }

  @Test
  fun introStartRow_offsetsCyclicAndFallsBackForBoundedReels() {
    // Cyclic reel rolls in from target - (6 + order)
    assertEquals(5f, LiuliDateReelDefaults.introStartRow(target = 11, count = 12, cyclic = true, order = 0), 1e-4f)
    assertEquals(-5f, LiuliDateReelDefaults.introStartRow(target = 2, count = 12, cyclic = true, order = 1), 1e-4f)

    // Bounded AM/PM reel (count = 2) falls back cleanly to opposite end
    assertEquals(1f, LiuliDateReelDefaults.introStartRow(target = 0, count = 2, cyclic = false, order = 5), 1e-4f)
    assertEquals(0f, LiuliDateReelDefaults.introStartRow(target = 1, count = 2, cyclic = false, order = 5), 1e-4f)
  }

  @Test
  fun stepSpring_overdampedConvergesWithoutOvershoot() {
    val state = LiuliReelSpringState(x = 0f, v = 0f)
    var steps = 0
    while (steps < 300 && LiuliDateReelDefaults.stepSpring(
        state = state,
        target = 5f,
        omega = LiuliDateReelDefaults.ReleaseOmega,
        zeta = LiuliDateReelDefaults.ReleaseZeta,
        dt = 1f / 60f,
      )
    ) {
      assertTrue("Overdamped spring must not overshoot target", state.x <= 5.001f)
      steps++
    }
    assertEquals(5f, state.x, 1e-3f)
    assertEquals(0f, state.v, 1e-3f)
    assertTrue(steps in 10..120)
  }

  @Test
  fun rubberBand_saturatesAsymptoticallyBelowLimit() {
    val small = LiuliDateReelDefaults.rubberBand(1f)
    val huge = LiuliDateReelDefaults.rubberBand(100f)
    val neg = LiuliDateReelDefaults.rubberBand(-4f)
    assertTrue(small > 0f && small < 1f)
    assertTrue(huge > small && huge < LiuliDateReelDefaults.StretchLimitRows)
    assertEquals(-LiuliDateReelDefaults.rubberBand(4f), neg, 1e-5f)
  }

  @Test
  fun isOutOfRange_detectsMinAndMaxViolations() {
    val min = LiuliDateTime(2026, 6, 1, 9, 0)
    val max = LiuliDateTime(2026, 6, 30, 18, 0)
    assertFalse(LiuliDateReelDefaults.isOutOfRange(LiuliDateTime(2026, 6, 15, 12, 0), min, max))
    assertTrue(LiuliDateReelDefaults.isOutOfRange(LiuliDateTime(2026, 5, 31, 23, 59), min, max))
    assertTrue(LiuliDateReelDefaults.isOutOfRange(LiuliDateTime(2026, 7, 1, 0, 0), min, max))
  }
}

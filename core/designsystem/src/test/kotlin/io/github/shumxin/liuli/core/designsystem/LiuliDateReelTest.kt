package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
  fun isOutOfRange_detectsMinAndMaxViolations() {
    val min = LiuliDateTime(2026, 6, 1, 9, 0)
    val max = LiuliDateTime(2026, 6, 30, 18, 0)
    assertFalse(LiuliDateReelDefaults.isOutOfRange(LiuliDateTime(2026, 6, 15, 12, 0), min, max))
    assertTrue(LiuliDateReelDefaults.isOutOfRange(LiuliDateTime(2026, 5, 31, 23, 59), min, max))
    assertTrue(LiuliDateReelDefaults.isOutOfRange(LiuliDateTime(2026, 7, 1, 0, 0), min, max))
  }
}

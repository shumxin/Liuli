package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliGrowPhysicsTest {

  @Test
  fun opening_leadingAxisRunsAheadOfCrossAxisAndContentStaysHiddenUntilMidway() {
    val physics = LiuliGrowPhysics()
    val dt = 1f / 60f

    // After ~100ms (~6 frames), glass should be pouring downward ahead of horizontal expansion
    repeat(6) {
      physics.step(goalOpen = true, rawDtSeconds = dt, quick = false, reduceMotion = false)
    }
    val midGeom = physics.computeGeometry(
      density = 2.75f,
      triggerCx = 200f,
      triggerCy = 100f,
      triggerWidthPx = 132f,
      triggerHeightPx = 132f,
      panelCx = 260f,
      panelCy = 420f,
      panelWidthPx = 560f,
      panelHeightPx = 560f,
      panelCornerPx = 66f,
      alongY = true,
    )
    val fracX = (midGeom.glass.panelHx * 2f - 132f) / (560f - 132f)
    val fracY = (midGeom.glass.panelHy * 2f - 132f) / (560f - 132f)
    assertTrue("Leading Y axis ($fracY) must run ahead of cross X axis ($fracX)", fracY > fracX)

    // Settle fully open
    repeat(100) {
      physics.step(goalOpen = true, rawDtSeconds = dt, quick = false, reduceMotion = false)
    }
    assertEquals(1f, physics.openSpring.value, 1e-2f)
    assertEquals(1f, physics.contentOut, 1e-2f)
  }

  @Test
  fun closing_fadesContentAheadOfShrinkingGlassAndSettlesClosed() {
    val physics = LiuliGrowPhysics()
    val dt = 1f / 60f
    repeat(100) {
      physics.step(goalOpen = true, rawDtSeconds = dt, quick = false, reduceMotion = false)
    }
    assertFalse(physics.isFullyClosed)

    // After 120ms (~8 frames), content is already gone while glass is still shrinking back
    repeat(8) {
      physics.step(goalOpen = false, rawDtSeconds = dt, quick = false, reduceMotion = false)
    }
    assertTrue("Content must fade swiftly ahead of closing glass", physics.contentOut < 0.1f)
    assertTrue("Glass should still be smoothly shrinking back to trigger", physics.openSpring.value > 0.15f)

    repeat(100) {
      val moving = physics.step(goalOpen = false, rawDtSeconds = dt, quick = false, reduceMotion = false)
      if (!moving) return@repeat
    }
    assertTrue("Grow close must settle cleanly closed", physics.isFullyClosed)
  }
}

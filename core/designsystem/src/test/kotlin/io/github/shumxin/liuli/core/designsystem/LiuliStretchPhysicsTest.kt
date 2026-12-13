package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliStretchPhysicsTest {

  @Test
  fun opening_formsLiquidNeckThenSnapsAndRevealsItems() {
    val physics = LiuliStretchPhysics()
    val dt = 1f / 60f
    var sawJoined = false
    var sawSnapped = false
    var maxNeckSoftness = 0f

    repeat(120) {
      val geom = physics.computeGeometry(
        density = 2.75f,
        triggerLeftPx = 66f,
        padTopPx = 55f,
        triggerWidthPx = 704f,
        triggerHeightPx = 132f,
        gapPx = 33f,
        panelLeftPx = 66f,
        panelWidthPx = 704f,
        panelHeightPx = 440f,
        panelCornerPx = 66f,
      )
      if (geom.joined) sawJoined = true
      if (sawJoined && !geom.joined) sawSnapped = true
      if (geom.glass.neckSoftness > maxNeckSoftness) maxNeckSoftness = geom.glass.neckSoftness
      physics.step(
        goalOpen = true,
        rawDtSeconds = dt,
        itemCount = 4,
        quick = false,
        reduceMotion = false,
        currentlyJoined = geom.joined,
      )
    }

    assertTrue("Opening must form a fused liquid neck before parting", sawJoined)
    assertTrue("Opening must snap the neck cleanly apart", sawSnapped)
    assertTrue("Neck softness must grow noticeably during stretch", maxNeckSoftness > 20f)
    assertTrue("Panel should reach open=1", physics.openSpring.value > 0.99f)
    assertEquals(1f, physics.itemRevealProgress(3), 1e-3f)
  }

  @Test
  fun closing_rewindsThroughLiquidNeckBackToFullyClosed() {
    val physics = LiuliStretchPhysics()
    val dt = 1f / 60f

    // Open fully first
    repeat(120) {
      val geom = physics.computeGeometry(2.75f, 66f, 55f, 704f, 132f, 33f, 66f, 704f, 440f, 66f)
      physics.step(true, dt, 4, quick = false, reduceMotion = false, currentlyJoined = geom.joined)
    }
    assertFalse(physics.isFullyClosed)

    // Close and verify reverse rewind re-forms the liquid neck before closing completely
    var rejoinedDuringClose = false
    repeat(100) {
      val geom = physics.computeGeometry(2.75f, 66f, 55f, 704f, 132f, 33f, 66f, 704f, 440f, 66f)
      if (geom.joined) rejoinedDuringClose = true
      val moving = physics.step(false, dt, 4, quick = false, reduceMotion = false, currentlyJoined = geom.joined)
      if (!moving) return@repeat
    }

    assertTrue("Reverse rewind close must re-form the liquid glass neck", rejoinedDuringClose)
    assertTrue("Closing must finish cleanly at rest", physics.isFullyClosed)
    assertEquals(0f, physics.openSpring.value, 1e-4f)
    assertEquals(0f, physics.listOut, 1e-4f)
  }
}

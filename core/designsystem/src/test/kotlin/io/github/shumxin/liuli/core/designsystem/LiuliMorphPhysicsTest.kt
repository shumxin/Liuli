package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliMorphPhysicsTest {

  @Test
  fun opening_throwsTriggerFirstThenMorphsWithCrossOvershoot() {
    val physics = LiuliMorphPhysics()
    val dt = 1f / 60f
    var maxThrowAbs = 0f
    var maxCross = 0f

    repeat(100) {
      physics.step(goalOpen = true, rawDtSeconds = dt, quick = false, reduceMotion = false)
      val geom = physics.computeGeometry(
        density = 2.75f,
        triggerCx = 300f,
        triggerCy = 260f,
        triggerWidthPx = 300f,
        triggerHeightPx = 120f,
        panelCx = 300f,
        panelCy = 260f,
        panelWidthPx = 620f,
        panelHeightPx = 560f,
        panelCornerPx = 66f,
        fromBottom = false,
      )
      maxThrowAbs = maxOf(maxThrowAbs, kotlin.math.abs(geom.triggerThrowY))
      maxCross = maxOf(maxCross, physics.crossSpring.value)
    }

    assertTrue("Morph press must visibly throw trigger before unfolding", maxThrowAbs > 8f)
    assertTrue("Cross spring (zeta=0.58) must exhibit slight organic overshoot", maxCross > 1.02f)
    assertEquals(1f, physics.openSpring.value, 1e-2f)
    assertEquals(1f, physics.contentOut, 1e-2f)
  }

  @Test
  fun closing_fadesContentFirstAndGlidesCalmlyBackToClosed() {
    val physics = LiuliMorphPhysics()
    val dt = 1f / 60f

    repeat(100) {
      physics.step(goalOpen = true, rawDtSeconds = dt, quick = false, reduceMotion = false)
    }
    assertFalse(physics.isFullyClosed)

    // After 120ms (~8 frames) content should already be faded out while glass is still gliding back
    repeat(8) {
      physics.step(goalOpen = false, rawDtSeconds = dt, quick = false, reduceMotion = false)
    }
    assertTrue("Content should fade quickly ahead of closing glass", physics.contentOut < 0.1f)
    assertTrue("Glass should still be smoothly gliding closed", physics.openSpring.value > 0.15f)

    repeat(100) {
      val moving = physics.step(goalOpen = false, rawDtSeconds = dt, quick = false, reduceMotion = false)
      if (!moving) return@repeat
    }
    assertTrue("Morph close must settle completely closed", physics.isFullyClosed)
  }
}

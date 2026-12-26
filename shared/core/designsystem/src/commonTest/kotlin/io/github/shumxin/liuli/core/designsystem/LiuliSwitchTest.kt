package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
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

  @Test
  fun flickVelocity_ignoresStaleTrailAfterHoldingAtEdge() {
    // Quick flick within 2 * FLICK.window (160ms) registers velocity
    val flick = resolveSwitchFlickVelocity(
      firstX = 10f,
      firstTimeMs = 1000L,
      releaseX = 50f,
      releaseTimeMs = 1050L,
    )
    assertEquals(0.8f, flick, 1e-4f)

    // Holding still at the edge past 160ms zeros out flick velocity (matching Switch.tsx)
    val stale = resolveSwitchFlickVelocity(
      firstX = 10f,
      firstTimeMs = 1000L,
      releaseX = 50f,
      releaseTimeMs = 1400L,
    )
    assertEquals(0f, stale, 1e-4f)
  }

  @Test
  fun dragToEdgeHoldThenRelease_neverPullsBackOrReswellsBeforeRecomposition() {
    val sim = LiuliSwitchSimState(initialChecked = false)
    val flipSpring = LiuliSpringParams(omega = 15f, zeta = 0.7f)
    val dt = 1f / 60f

    // 1. Press, drag all the way to the opposite edge (1.0f), and hold until settled
    sim.beginPress()
    sim.updateDrag(1f)
    repeat(60) {
      sim.step(committedChecked = false, flipSpring = flipSpring, dtSeconds = dt)
    }
    assertEquals(1f, sim.posSpring.value, 1e-3f)
    assertEquals(1f, sim.pressSpring.value, 1e-3f)

    // 2. Release while parent `checked` is still `false` for 2 frames before recomposition catches up
    sim.commitRelease(nextChecked = true, committedChecked = false)

    var prevPress = sim.pressSpring.value
    var crossedZero = false
    repeat(40) { frame ->
      val committed = frame >= 2 // simulate 1-2 frame recomposition delay
      if (committed) sim.syncExternalChecked(true)
      sim.step(committedChecked = committed, flipSpring = flipSpring, dtSeconds = dt)

      // Position must stay anchored at the edge (zero backward kick toward 0f)
      assertEquals(1f, sim.posSpring.value, 1e-3f)

      // Press must shrink monotonically down to 0 without reversing back toward 1f mid-shrink
      val curPress = sim.pressSpring.value
      if (!crossedZero) {
        assertTrue(
          "pressSpring reversed upward mid-shrink on frame $frame: $prevPress -> $curPress",
          curPress <= prevPress + 1e-4f,
        )
        if (curPress <= 0f) crossedZero = true
      }
      prevPress = curPress
    }
    assertTrue("pressSpring should have completed its shrink to 0", crossedZero)
  }

  @Test
  fun rejectedControlledToggle_returnsSmoothlyAfterOptimisticGraceWindow() {
    val sim = LiuliSwitchSimState(initialChecked = false)
    val flipSpring = LiuliSpringParams(omega = 15f, zeta = 0.7f)
    val dt = 1f / 60f

    sim.beginPress()
    sim.updateDrag(1f)
    repeat(40) { sim.step(committedChecked = false, flipSpring = flipSpring, dtSeconds = dt) }
    sim.commitRelease(nextChecked = true, committedChecked = false)

    // Parent ignores onCheckedChange (`committedChecked` stays false forever)
    repeat(90) {
      sim.step(committedChecked = false, flipSpring = flipSpring, dtSeconds = dt)
    }
    assertEquals(0f, sim.posSpring.value, 1e-2f)
    assertEquals(0f, sim.pressSpring.value, 1e-2f)
  }

  @Test
  fun loadingState_cancelsOptimisticJumpAndKeepsKnobPoisedAtCommittedSide() {
    val sim = LiuliSwitchSimState(initialChecked = false)
    val flipSpring = LiuliSpringParams(omega = 15f, zeta = 0.7f)
    val dt = 1f / 60f

    // Tap switch -> optimistic jump toward `true`, host responds by entering loading with checked=false
    sim.beginPress()
    sim.commitRelease(nextChecked = true, committedChecked = false)
    sim.syncExternalChecked(checked = false, loading = true)

    assertFalse(sim.effectiveChecked(committedChecked = false))
    assertFalse(sim.isPressed)
    repeat(30) {
      sim.step(committedChecked = false, flipSpring = flipSpring, dtSeconds = dt)
    }
    assertEquals(0f, sim.posSpring.value, 1e-3f)
    assertEquals(0f, sim.pressSpring.value, 1e-3f)

    // Host commits the async result (checked=true, loading=false) -> glides cleanly to 1.0f
    sim.syncExternalChecked(checked = true, loading = false)
    repeat(90) {
      sim.step(committedChecked = true, flipSpring = flipSpring, dtSeconds = dt)
    }
    assertEquals(1f, sim.posSpring.value, 1e-2f)
  }

  @Test
  fun loadingKnobWidth_tucksSmoothlyWithoutExceedingRestWidth() {
    val restW = 37.8f
    val h = 23.8f
    assertEquals(restW, resolveSwitchLoadingKnobWidth(restW, h, 0f), 1e-4f)
    val tucked = resolveSwitchLoadingKnobWidth(restW, h, 1f)
    assertTrue("Tucked width ($tucked) should be narrower than rest ($restW)", tucked < restW)
    assertTrue("Tucked width ($tucked) should stay >= knob height ($h)", tucked >= h)
  }
}

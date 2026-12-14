package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliInputTest {

  @Test
  fun sizes_matchLiquidGlassInputHeights() {
    assertEquals(32.dp, LiuliInputSize.Sm.height)
    assertEquals(40.dp, LiuliInputSize.Md.height)
    assertEquals(48.dp, LiuliInputSize.Lg.height)
  }

  @Test
  fun dropletGap_isQuarterOfHeight() {
    assertEquals(8.dp, LiuliInputDefaults.dropletGap(LiuliInputSize.Sm))
    assertEquals(10.dp, LiuliInputDefaults.dropletGap(LiuliInputSize.Md))
    assertEquals(12.dp, LiuliInputDefaults.dropletGap(LiuliInputSize.Lg))
  }

  @Test
  fun validationTimings_matchReference() {
    assertEquals(200, LiuliInputDefaults.ShakeDurationMs)
    assertEquals(2000L, LiuliInputDefaults.ErrorHideAfterMs)
    assertEquals(300, LiuliInputDefaults.ErrorLeaveDurationMs)
  }

  @Test
  fun dropletEngine_pinchesOffWithBridgeAndSettlesAtQuarterHeightGap() {
    val engine = LiuliInputDropletEngine()
    val dt = 1f / 60f
    val heightPx = 120f
    val widthPx = 720f

    // Mid-pinch (~0.30s): droplet forms a glowing sminPoly bridge while separating
    repeat(18) {
      assertTrue(engine.step(dtSec = dt, apart = true))
    }
    val mid = engine.snapshot(fullWidthPx = widthPx, heightPx = heightPx, tintAlpha = 0.74f)
    assertEquals(1, mid.glassState.droplets.size)
    assertTrue("Mid-separation should have active liquid bridge softness", mid.bridgeSoftnessPx > 5f)
    assertTrue("Body should be pulling back", mid.bodyPullPx > 20f)

    // Settle (~2.2s for gentle dropletOut ω=5, ζ=0.72)
    var moving = true
    repeat(150) {
      moving = engine.step(dtSec = dt, apart = true)
    }
    assertFalse("DropletOut spring should settle cleanly", moving)

    val rest = engine.snapshot(fullWidthPx = widthPx, heightPx = heightPx, tintAlpha = 0.74f)
    assertEquals("Body pull at rest should equal 1.25 * H", heightPx * 1.25f, rest.bodyPullPx, 0.5f)
    assertEquals("Settled bridge should snap cleanly to 0", 0f, rest.bridgeSoftnessPx, 0.05f)
    assertEquals(1, rest.glassState.droplets.size)
    assertEquals(widthPx - heightPx * 0.5f, rest.glassState.droplets[0].cx, 0.5f)
  }

  @Test
  fun dropletEngine_meltsBackSwiftlyAndClampsBridgeToPreventBulge() {
    val engine = LiuliInputDropletEngine()
    engine.snap(apart = true)
    val dt = 1f / 60f
    val heightPx = 120f
    val widthPx = 720f

    // Step partway into melt-in (`dropletIn` ω=13, ζ=0.70): closing ramps toward 1 so bridge stays <= 4*dip
    repeat(10) {
      engine.step(dtSec = dt, apart = false)
    }
    val closingSnap = engine.snapshot(fullWidthPx = widthPx, heightPx = heightPx, tintAlpha = 0.74f)
    assertTrue("Closing factor should ramp toward 1 during melt-in", engine.closingFactor > 0.85f)
    assertTrue("Body pull should retract rapidly on dropletIn", closingSnap.bodyPullPx < heightPx * 0.65f)

    // Settle completely
    var moving = true
    repeat(80) {
      moving = engine.step(dtSec = dt, apart = false)
    }
    assertFalse(moving)
    val merged = engine.snapshot(fullWidthPx = widthPx, heightPx = heightPx, tintAlpha = 0.74f)
    assertEquals(0f, merged.bodyPullPx, 0.1f)
    assertTrue("Merged state should have zero droplets", merged.glassState.droplets.isEmpty())
  }
}

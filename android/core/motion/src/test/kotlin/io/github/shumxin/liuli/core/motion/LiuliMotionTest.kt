package io.github.shumxin.liuli.core.motion

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliMotionTest {

  @Test
  fun rubberBand_isMonotonicSymmetricAndBounded() {
    val limit = 40f
    val small = rubberBand(10f, limit)
    val medium = rubberBand(50f, limit)
    val huge = rubberBand(5_000f, limit)

    assertTrue(small > 0f)
    assertTrue(medium > small)
    assertTrue(huge > medium)
    assertTrue(huge < limit)
    assertEquals(-medium, rubberBand(-50f, limit), 1e-4f)
    assertEquals(0f, rubberBand(0f, limit), 1e-6f)
  }

  @Test
  fun computeGelStretch_preservesAreaAndElongatesDominantAxis() {
    val base = 1.05f
    val horizontal = computeGelStretch(
      dragDelta = Offset(120f, 4f),
      widthPx = 240f,
      heightPx = 80f,
      baseScale = base,
    )
    assertTrue(horizontal.scaleX > horizontal.scaleY)
    assertEquals(base * base, horizontal.scaleX * horizontal.scaleY, 1e-4f)
    assertTrue(horizontal.translationX > 0f)

    val vertical = computeGelStretch(
      dragDelta = Offset(2f, -120f),
      widthPx = 240f,
      heightPx = 80f,
      baseScale = base,
    )
    assertTrue(vertical.scaleY > vertical.scaleX)
    assertEquals(base * base, vertical.scaleX * vertical.scaleY, 1e-4f)
    assertTrue(vertical.translationY < 0f)
    assertTrue(abs(vertical.translationX) < abs(vertical.translationY))
  }

  @Test
  fun computePullDelta_distinguishesCompactAndWideButtons() {
    val compact = computePullDelta(
      pointerPos = Offset(40f, 20f),
      startPos = Offset(20f, 20f),
      widthPx = 60f,
      heightPx = 60f,
      smallThresholdPx = 180f,
    )
    assertEquals(20f, compact.x, 1e-4f)

    val wideInside = computePullDelta(
      pointerPos = Offset(140f, 30f),
      startPos = Offset(100f, 30f),
      widthPx = 300f,
      heightPx = 60f,
      smallThresholdPx = 180f,
    )
    assertEquals(0f, wideInside.x, 1e-4f)

    val wideOutside = computePullDelta(
      pointerPos = Offset(340f, 30f),
      startPos = Offset(260f, 30f),
      widthPx = 300f,
      heightPx = 60f,
      smallThresholdPx = 180f,
    )
    assertEquals(40f, wideOutside.x, 1e-4f)
  }

  @Test
  fun computePressScale_capsWideButtonsAtMaxGrowPx() {
    val small = computePressScale(widthPx = 120f, pressScale = 1.08f, maxGrowPx = 18f)
    assertEquals(1.08f, small, 1e-4f)

    val wide = computePressScale(widthPx = 900f, pressScale = 1.08f, maxGrowPx = 18f)
    assertEquals(1.04f, wide, 1e-4f)
  }

  @Test
  fun computePullLimitPx_matchesLiquidGlassSmallAndWideRules() {
    val small = computePullLimitPx(widthPx = 96f, heightPx = 96f, density = 2f)
    assertEquals(4f * 2f + 0.15f * 96f, small, 1e-4f)

    val wide = computePullLimitPx(widthPx = 400f, heightPx = 96f, density = 2f)
    assertEquals(20f, wide, 1e-4f)
  }

  @Test
  fun interactiveState_pulseIncrementsNonce() {
    val state = LiuliInteractiveState()
    assertEquals(0, state.pulseNonce)
    state.pulse()
    assertEquals(1, state.pulseNonce)
  }
}

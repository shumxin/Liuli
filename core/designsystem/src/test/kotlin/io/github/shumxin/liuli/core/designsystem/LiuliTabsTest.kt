package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliTabsTest {

  @Test
  fun tabSizeTokens_matchReferenceHeightAndConcentricVerticalCorners() {
    assertEquals(28.dp, LiuliTabSize.Sm.itemHeight)
    assertEquals(18.dp, LiuliTabSize.Sm.verticalOuterCorner) // 28/2 + 4
    assertEquals(32.dp, LiuliTabSize.Md.itemHeight)
    assertEquals(20.dp, LiuliTabSize.Md.verticalOuterCorner) // 32/2 + 4
    assertEquals(40.dp, LiuliTabSize.Lg.itemHeight)
    assertEquals(24.dp, LiuliTabSize.Lg.verticalOuterCorner) // 40/2 + 4
  }

  @Test
  fun nearestTabIndex_selectsClosestHorizontalAndVerticalOption() {
    val horiz = mapOf(
      0 to TabOptionBox(cx = 40f, cy = 20f, width = 80f, height = 40f),
      1 to TabOptionBox(cx = 130f, cy = 20f, width = 80f, height = 40f),
      2 to TabOptionBox(cx = 220f, cy = 20f, width = 80f, height = 40f),
    )
    assertEquals(0, findNearestTabIndex(30f, 20f, horiz, vertical = false))
    assertEquals(1, findNearestTabIndex(125f, 20f, horiz, vertical = false))
    assertEquals(2, findNearestTabIndex(240f, 20f, horiz, vertical = false))

    val vert = mapOf(
      0 to TabOptionBox(cx = 60f, cy = 20f, width = 120f, height = 40f),
      1 to TabOptionBox(cx = 60f, cy = 64f, width = 120f, height = 40f),
      2 to TabOptionBox(cx = 60f, cy = 108f, width = 120f, height = 40f),
    )
    assertEquals(0, findNearestTabIndex(60f, 10f, vert, vertical = true))
    assertEquals(1, findNearestTabIndex(60f, 70f, vert, vertical = true))
    assertEquals(2, findNearestTabIndex(60f, 120f, vert, vertical = true))
  }

  @Test
  fun clampLensGoal_clampsWithinOuterOptionCenters() {
    val horiz = mapOf(
      0 to TabOptionBox(cx = 40f, cy = 20f, width = 80f, height = 40f),
      1 to TabOptionBox(cx = 220f, cy = 20f, width = 80f, height = 40f),
    )
    val clampedLeft = clampLensGoal(-50f, 20f, horiz, horiz[0]!!, vertical = false)
    val clampedRight = clampLensGoal(400f, 20f, horiz, horiz[1]!!, vertical = false)
    assertEquals(40f, clampedLeft.cx, 1e-3f)
    assertEquals(220f, clampedRight.cx, 1e-3f)
  }

  @Test
  fun tabsSmoothstep_clampsAndRampsMonotonically() {
    assertEquals(0f, tabsSmoothstep(0.04f, 0.40f, 0f), 1e-5f)
    assertEquals(0.5f, tabsSmoothstep(0.04f, 0.40f, 0.22f), 1e-4f)
    assertEquals(1f, tabsSmoothstep(0.04f, 0.40f, 0.40f), 1e-5f)
    assertEquals(1f, tabsSmoothstep(0.04f, 0.40f, 1.0f), 1e-5f)
  }

  @Test
  fun farTabJump_transitionsTravelingOnceWithoutOvershootReopenOrDoubleGlow() {
    // 4-tab layout (Day, Week, Month, Year): jumping 0 -> 3 spans >3x destination width.
    // Underdamped Slide spring overshoots past 6% of a single tab width, so arrival must be
    // span-scaled and latched so pressSpring & landingGlow never double-trigger.
    val startCx = 90f
    val targetCx = 751f
    val targetWidth = 180f
    val mx = LiuliDampedSpring(value = startCx)
    val press = LiuliDampedSpring(value = 0f)

    val travelSpan = abs(startCx - targetCx)
    val threshold = computeTabArrivalThreshold(axisSize = targetWidth, travelSpan = travelSpan)
    var arrived = false
    var wasTraveling = false
    var travelingFalseToTrue = 0
    var travelingTrueToFalse = 0
    var pressReopenedAfterClosing = false
    var sawClosing = false
    var prevPress = 0f

    val dt = 1f / 60f
    repeat(120) {
      mx.step(targetCx, LiuliEngineSprings.Slide, dt)
      val dist = abs(mx.value - targetCx)
      if (dist <= threshold) {
        arrived = true
      }
      val traveling = isTabLensTraveling(
        dragging = false,
        alreadyArrived = arrived,
        distToGoal = dist,
        arrivalThreshold = threshold,
      )
      if (!wasTraveling && traveling) travelingFalseToTrue++
      if (wasTraveling && !traveling) travelingTrueToFalse++
      wasTraveling = traveling

      press.step(if (traveling) 1f else 0f, LiuliEngineSprings.Press, dt)
      if (!traveling && press.value < prevPress) {
        sawClosing = true
      }
      if (sawClosing && traveling) {
        pressReopenedAfterClosing = true
      }
      prevPress = press.value
    }

    assertEquals("Traveling should start exactly once", 1, travelingFalseToTrue)
    assertEquals("Landing should trigger exactly once (no overshoot reopen)", 1, travelingTrueToFalse)
    assertTrue("Lens must not re-open after starting to close", !pressReopenedAfterClosing)
  }

  @Test
  fun baseLabelColor_staysUnselectedWhileTravelingLensHidesRestingPill() {
    val selected = Color.White
    val unselected = Color.Gray
    // At rest (resting pill visible): selected tab uses selected ink
    assertEquals(
      selected,
      resolveTabBaseLabelColor(
        isDisplaySelected = true,
        restingPillAlpha = 1f,
        selectedColor = selected,
        unselectedColor = unselected,
      ),
    )
    // During travel (resting pill hidden while lens is active): destination tab stays unselected
    // on the base track so it never flashes selected color before the lens arrives
    assertEquals(
      unselected,
      resolveTabBaseLabelColor(
        isDisplaySelected = true,
        restingPillAlpha = 0f,
        selectedColor = selected,
        unselectedColor = unselected,
      ),
    )
  }
}

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
}

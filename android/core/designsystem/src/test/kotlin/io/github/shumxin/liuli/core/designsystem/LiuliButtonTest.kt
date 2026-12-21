package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.motion.GelStretch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliButtonTest {

  @Test
  fun buttonSizeScale_matchesLiquidGlassRowHeights() {
    assertEquals(32.dp, LiuliButtonSize.Sm.height)
    assertEquals(40.dp, LiuliButtonSize.Md.height)
    assertEquals(48.dp, LiuliButtonSize.Lg.height)
    assertEquals(64.dp, LiuliButtonSize.Xl.height)
  }

  @Test
  fun cohesionGroup_staysSeparateAtRestAndMeltsWhenPulledWithinReach() {
    val group = LiuliCohesionGroupState(cohesionRadiusPx = 12f)
    var stretchA = GelStretch()
    val stretchB = GelStretch()
    // 20px gap at rest (> 12px reach) -> no cohesion
    group.members["a"] = LiuliCohesionMember(Rect(0f, 0f, 100f, 48f), 24f) { stretchA }
    group.members["b"] = LiuliCohesionMember(Rect(120f, 0f, 220f, 48f), 24f) { stretchB }

    val (restNeighbors, restK) = group.resolveNeighborsAndSoftness("a")
    assertTrue(restNeighbors.isEmpty())
    assertEquals(0f, restK, 1e-4f)

    // Pull button A right by 16px -> gap becomes 4px (< 12px reach) -> melts smoothly
    stretchA = GelStretch(translationX = 16f)
    val (pulledNeighbors, pulledK) = group.resolveNeighborsAndSoftness("a")
    assertEquals(1, pulledNeighbors.size)
    assertTrue(pulledK > 6f)
    assertEquals(104f, pulledNeighbors.first().centerX, 1e-4f)
  }
}

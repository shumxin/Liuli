package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliAccordionTest {

  private val sampleEntries = listOf(
    LiuliAccordionEntry("a", "First"),
    LiuliAccordionEntry("b", "Disabled", disabled = true),
    LiuliAccordionEntry("c", "Third"),
  )

  @Test
  fun toggle_handlesSingleMultipleAndNonCollapsible() {
    assertEquals(setOf("a"), LiuliAccordionDefaults.toggle(emptySet(), "a", multiple = false, collapsible = true))
    assertEquals(setOf("c"), LiuliAccordionDefaults.toggle(setOf("a"), "c", multiple = false, collapsible = true))
    assertEquals(emptySet<String>(), LiuliAccordionDefaults.toggle(setOf("a"), "a", multiple = false, collapsible = true))
    assertEquals(setOf("a"), LiuliAccordionDefaults.toggle(setOf("a"), "a", multiple = false, collapsible = false))
    assertEquals(setOf("a", "c"), LiuliAccordionDefaults.toggle(setOf("a"), "c", multiple = true, collapsible = true))
  }

  @Test
  fun step_skipsDisabledEntriesAndStopsAtBounds() {
    assertEquals("c", LiuliAccordionDefaults.step(sampleEntries, "a", +1))
    assertEquals("a", LiuliAccordionDefaults.step(sampleEntries, "c", -1))
    assertNull(LiuliAccordionDefaults.step(sampleEntries, "a", -1))
    assertNull(LiuliAccordionDefaults.step(sampleEntries, "c", +1))
  }

  @Test
  fun tileCorners_roundsOpenTileAndFacingNeighborEdges() {
    val openMiddle = setOf(1)
    val topTile = LiuliAccordionDefaults.tileCorners(0, 3, openMiddle)
    val midTile = LiuliAccordionDefaults.tileCorners(1, 3, openMiddle)
    val botTile = LiuliAccordionDefaults.tileCorners(2, 3, openMiddle)

    assertEquals(18.dp, topTile.top)
    assertEquals(18.dp, topTile.bottom)
    assertEquals(0.dp, topTile.bottomGap)

    assertEquals(18.dp, midTile.top)
    assertEquals(18.dp, midTile.bottom)
    assertEquals(10.dp, midTile.topGap)
    assertEquals(10.dp, midTile.bottomGap)

    assertEquals(18.dp, botTile.top)
    assertEquals(18.dp, botTile.bottom)
  }

  @Test
  fun pillTimingsAndTilesSpring_matchGlassAccordionSpec() {
    val normal = resolveLiuliAccordionPillTimings(quick = false)
    val fast = resolveLiuliAccordionPillTimings(quick = true)
    assertEquals(450, normal.openMs)
    assertEquals(450, normal.closeMs)
    assertEquals(300, fast.openMs)
    assertEquals(250, fast.closeMs)
    assertTrue(fast.contentInMs < normal.contentInMs)

    val bounceDefault = resolveLiuliAccordionTilesSpring(bounce = true, quick = false)
    val flatDefault = resolveLiuliAccordionTilesSpring(bounce = false, quick = false)
    val bounceQuick = resolveLiuliAccordionTilesSpring(bounce = true, quick = true)
    assertEquals(0.58f, bounceDefault.dampingRatio, 1e-4f)
    assertEquals(300f, bounceDefault.stiffness, 1e-4f)
    assertEquals(1.0f, flatDefault.dampingRatio, 1e-4f)
    assertEquals(0.75f, bounceQuick.dampingRatio, 1e-4f)
    assertEquals(545f, bounceQuick.stiffness, 1e-4f)

    val lightStyle = resolveLiuliAccordionSurfaceStyle(isDark = false)
    assertEquals(0.60f, lightStyle.tintColor.alpha, 1e-4f)
    assertEquals(10.25.dp, lightStyle.optics.blurRadius)
    assertTrue(lightStyle.optics.radialBend)
  }
}

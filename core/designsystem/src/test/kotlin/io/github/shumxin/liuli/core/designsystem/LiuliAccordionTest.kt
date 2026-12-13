package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}

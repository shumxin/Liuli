package io.github.shumxin.liuli.feature.components

import io.github.shumxin.liuli.feature.components.catalog.LiuliComponentRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliComponentRegistryTest {

  @Test
  fun registry_hasUniqueIdsAndAlignedLeadingEntries() {
    val all = LiuliComponentRegistry.all
    assertTrue(all.size >= 14)
    assertEquals(all.size, all.map { it.id }.toSet().size)
    assertEquals("button", all[0].id)
    assertTrue(all[0].aligned)
    assertEquals("action-button", all[1].id)
    assertTrue(all[1].aligned)
    assertEquals("tabs", all[2].id)
    assertTrue(all[2].aligned)
    assertEquals("badge", all[3].id)
    assertTrue(all[3].aligned)
    assertEquals("slide-to-confirm", all[4].id)
    assertTrue(all[4].aligned)
    assertEquals("card", all[5].id)
    assertTrue(all[5].aligned)
    assertEquals("button-group", all[6].id)
    assertTrue(all[6].aligned)
    assertEquals("slider", all[7].id)
    assertTrue(all[7].aligned)
    assertEquals("switch", all[8].id)
    assertTrue(all[8].aligned)
    assertEquals("checkbox", all[9].id)
    assertTrue(all[9].aligned)
    assertNotNull(findLiuliComponentHeader("button"))
    assertNotNull(findLiuliComponentHeader("action-button"))
    assertNotNull(findLiuliComponentHeader("tabs"))
    assertNotNull(findLiuliComponentHeader("badge"))
    assertNotNull(findLiuliComponentHeader("slide-to-confirm"))
    assertNotNull(findLiuliComponentHeader("card"))
    assertNotNull(findLiuliComponentHeader("button-group"))
    assertNotNull(findLiuliComponentHeader("slider"))
    assertNotNull(findLiuliComponentHeader("switch"))
    assertNotNull(findLiuliComponentHeader("checkbox"))
  }

  @Test
  fun specMatches_filtersByCategoryAndQuery() {
    val button = LiuliComponentRegistry.findById("button")!!
    val dialog = LiuliComponentRegistry.findById("dialog")!!

    assertTrue(button.matches(LiuliComponentCategory.All, ""))
    assertTrue(button.matches(LiuliComponentCategory.Actions, "press"))
    assertTrue(dialog.matches(LiuliComponentCategory.Overlays, "modal"))
    assertTrue(!dialog.matches(LiuliComponentCategory.Actions, ""))
  }
}

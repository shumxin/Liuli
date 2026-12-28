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
    val alignedIds = listOf(
      "button",
      "action-button",
      "tabs",
      "nav-bar",
      "badge",
      "slide-to-confirm",
      "card",
      "button-group",
      "slider",
      "switch",
      "checkbox",
      "select",
      "dropdown-menu",
      "popover",
      "menu",
      "search",
      "input",
      "dialog",
      "accordion",
      "toast",
      "date-reel",
      "carousel",
      "sweep",
      "bars",
      "pickers",
      "bottom-sheet",
    )
    alignedIds.forEachIndexed { idx, id ->
      assertEquals(id, all[idx].id)
      assertTrue("Expected $id to be aligned", all[idx].aligned)
      assertNotNull(findLiuliComponentHeader(id))
    }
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

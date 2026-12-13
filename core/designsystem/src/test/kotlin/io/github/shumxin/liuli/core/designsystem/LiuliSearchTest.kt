package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliSearchTest {

  @Test
  fun fold_stripsAccentsAndNormalizesCase() {
    assertEquals("sikayet", LiuliSearchDefaults.fold("Şikâyet"))
    assertEquals("cafe", LiuliSearchDefaults.fold("Café"))
  }

  @Test
  fun rank_ordersPrefixWordContainsAndKeywords() {
    val notes = LiuliSearchItem("notes", "Notes", keywords = listOf("memo"))
    val newNote = LiuliSearchItem("new-note", "New note", keywords = listOf("create"))
    val planner = LiuliSearchItem("planner", "Planner", keywords = listOf("notes"))
    val maps = LiuliSearchItem("maps", "Maps")

    assertEquals(5, LiuliSearchDefaults.rank(notes, "no"))
    assertEquals(4, LiuliSearchDefaults.rank(newNote, "no"))
    assertEquals(2, LiuliSearchDefaults.rank(planner, "no"))
    assertEquals(0, LiuliSearchDefaults.rank(maps, "no"))
    assertEquals(1, LiuliSearchDefaults.rank(maps, ""))
  }

  @Test
  fun completion_returnsRemainingSuffixOnPrefixMatch() {
    assertEquals("tes", LiuliSearchDefaults.completion("no", "Notes"))
    assertEquals("", LiuliSearchDefaults.completion("xyz", "Notes"))
    assertEquals("", LiuliSearchDefaults.completion("", "Notes"))
  }

  @Test
  fun maxVisibleDroplets_respectsMinFieldWidthAndCapOfFour() {
    // 360dp total -> 240dp remaining -> 240 / (48 + 8) = 4 droplets
    assertEquals(4, LiuliSearchDefaults.maxVisibleDroplets(360f, 6))
    // 250dp total -> 130dp remaining -> 2 droplets
    assertEquals(2, LiuliSearchDefaults.maxVisibleDroplets(250f, 4))
    // 150dp total -> 30dp remaining -> 0 droplets
    assertEquals(0, LiuliSearchDefaults.maxVisibleDroplets(150f, 4))
  }
}

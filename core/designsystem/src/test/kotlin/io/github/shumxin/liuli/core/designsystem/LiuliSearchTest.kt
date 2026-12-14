package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

  @Test
  fun budEngine_staggersDropletsAndFormsLiquidBridgeBeforeSnappingFree() {
    val engine = LiuliSearchBudEngine()
    val dt = 1f / 60f

    // First 0.10s: body pulls back while droplets haven't launched yet (WaitSeconds = 0.117s)
    repeat(6) {
      assertTrue(engine.step(dtSec = dt, apart = true, dropletCount = 3))
    }
    assertTrue("Body should start pulling back before droplets launch", engine.bodyProgress > 0.10f)
    assertEquals(0f, engine.dropletProgress(0), 0.001f)

    // Advance into mid-budding (~0.25s total): droplet 0 leads droplet 1 leads droplet 2, bridge softness > 0
    repeat(9) {
      engine.step(dtSec = dt, apart = true, dropletCount = 3)
    }
    assertTrue("Droplet 0 should lead droplet 1", engine.dropletProgress(0) > engine.dropletProgress(1))
    assertTrue("Droplet 1 should lead droplet 2", engine.dropletProgress(1) > engine.dropletProgress(2))

    val midFrame = engine.snapshot(
      fullWidthPx = 960f,
      currentHeightPx = 144f,
      restHeightPx = 144f,
      gapPx = 24f,
      cornerRadiusPx = 72f,
      dropletCount = 3,
      tintAlpha = 0.74f,
    )
    assertTrue(
      "At least one budding droplet should form a smooth-min bridge while separating",
      midFrame.glassState.droplets.any { it.softness > 1f },
    )

    // Advance until settled (~1.6s total)
    var stillMoving = true
    repeat(120) {
      stillMoving = engine.step(dtSec = dt, apart = true, dropletCount = 3)
    }
    assertFalse("BUD springs should settle cleanly", stillMoving)

    val restFrame = engine.snapshot(
      fullWidthPx = 960f,
      currentHeightPx = 144f,
      restHeightPx = 144f,
      gapPx = 24f,
      cornerRadiusPx = 72f,
      dropletCount = 3,
      tintAlpha = 0.74f,
    )
    assertEquals(3, restFrame.glassState.droplets.size)
    restFrame.droplets.forEach { d ->
      assertEquals("Settled droplet bridge should snap cleanly to 0", 0f, d.softness, 0.01f)
      assertEquals("Settled icon should be fully visible", 1f, d.iconAlpha, 0.01f)
      assertEquals("Settled icon should be at full scale", 1f, d.iconScale, 0.01f)
      assertEquals("Settled icon should have zero blur", 0f, d.iconBlurFraction, 0.01f)
    }
  }

  @Test
  fun budEngine_meltsBackSwiftlyAndReducesBridgeSoftnessOnClose() {
    val engine = LiuliSearchBudEngine()
    engine.snap(apart = true, dropletCount = 3)

    val dt = 1f / 60f
    // After ~120ms of critically damped BudIn (omega = 31.46), droplets should have melted most of the way back
    repeat(8) {
      engine.step(dtSec = dt, apart = false, dropletCount = 3)
    }
    assertTrue("Body pull should retract rapidly on melt-in", engine.bodyProgress < 0.25f)
    assertTrue("Droplet 0 should retract rapidly on melt-in", engine.dropletProgress(0) < 0.25f)

    // Finish settling
    var moving = true
    repeat(60) {
      moving = engine.step(dtSec = dt, apart = false, dropletCount = 3)
    }
    assertFalse(moving)
    assertEquals(0f, engine.bodyProgress, 0.001f)
    assertEquals(0f, engine.dropletProgress(0), 0.001f)
  }
}

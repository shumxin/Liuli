package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliActionButtonTest {

  @Test
  fun actionButtonSizeScale_matchesLiquidGlassGeometry() {
    assertEquals(32.dp, LiuliActionButtonSize.Sm.height)
    assertEquals(52.dp, LiuliActionButtonSize.Sm.apartEndSlot)
    assertEquals(30.dp, LiuliActionButtonSize.Sm.mergedEndSlot)

    assertEquals(40.dp, LiuliActionButtonSize.Md.height)
    assertEquals(65.dp, LiuliActionButtonSize.Md.apartEndSlot)
    assertEquals(36.dp, LiuliActionButtonSize.Md.mergedEndSlot)

    assertEquals(48.dp, LiuliActionButtonSize.Lg.height)
    assertEquals(78.dp, LiuliActionButtonSize.Lg.apartEndSlot)
    assertEquals(42.dp, LiuliActionButtonSize.Lg.mergedEndSlot)
  }

  @Test
  fun dropletGeometry_separatesWithExactQuarterHeightGapAndBridgesMidway() {
    val w = 720f
    val h = 144f

    // Merged (t = 0) -> inactive
    val merged = computeActionDropletGeometry(w, h, apartProgress = 0f, closing = false)
    assertEquals(LiuliDropletGeometry.None, merged)
    assertFalse(merged.isActive)

    // Midway (t = 0.5) -> active gooey smooth-min bridge
    val mid = computeActionDropletGeometry(w, h, apartProgress = 0.5f, closing = false)
    assertTrue(mid.isActive)
    assertTrue("Midway transition must form a smooth-min bridge", mid.bridgeK > h * 0.25f)

    // Fully apart (t = 1) -> zero bridge, exact 0.25*h gap between pill body right edge and droplet left edge
    val apart = computeActionDropletGeometry(w, h, apartProgress = 1f, closing = false)
    assertTrue(apart.isActive)
    assertEquals(0f, apart.bridgeK, 1e-4f)
    assertEquals(h * 0.5f, apart.dropletRadius, 1e-4f)

    val bodyLeft = apart.bodyOffsetX - apart.bodyHalfWidth
    val bodyRight = apart.bodyOffsetX + apart.bodyHalfWidth
    val dropletLeft = apart.dropletX - apart.dropletRadius
    val dropletRight = apart.dropletX + apart.dropletRadius
    assertEquals(-w * 0.5f, bodyLeft, 1e-3f)
    assertEquals(w * 0.5f, dropletRight, 1e-3f)
    assertEquals(h * 0.25f, dropletLeft - bodyRight, 1e-3f)
  }

  @Test
  fun dropletGeometry_staysPinnedToLiveWidthAcrossShrinkingMergeFrames() {
    val h = 132f
    val samples = listOf(
      880f to 0.90f,
      740f to 0.65f,
      600f to 0.40f,
      460f to 0.18f,
    )
    for ((w, t) in samples) {
      val g = computeActionDropletGeometry(w, h, apartProgress = t, closing = true)
      assertTrue(g.isActive)
      assertEquals(-w * 0.5f, g.bodyOffsetX - g.bodyHalfWidth, 1e-3f)
      assertEquals(w * 0.5f, g.dropletX + g.dropletRadius, 1e-3f)
    }
  }
}

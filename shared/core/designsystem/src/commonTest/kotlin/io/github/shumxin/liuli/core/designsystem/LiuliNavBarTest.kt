package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliNavBarTest {

  private enum class TestDest { Home, Explore, Inbox, Profile }

  private val sampleItems = listOf(
    LiuliNavItem(key = TestDest.Home, label = "Home"),
    LiuliNavItem(key = TestDest.Explore, label = "Explore"),
    LiuliNavItem(key = TestDest.Inbox, label = "Inbox"),
    LiuliNavItem(key = TestDest.Profile, label = "Profile"),
  )

  @Test
  fun formatBadgeText_handlesNonPositiveNormalAndOverflowCounts() {
    assertNull(LiuliNavBarDefaults.formatBadgeText(-3))
    assertNull(LiuliNavBarDefaults.formatBadgeText(0))
    assertEquals("1", LiuliNavBarDefaults.formatBadgeText(1))
    assertEquals("42", LiuliNavBarDefaults.formatBadgeText(42))
    assertEquals("99", LiuliNavBarDefaults.formatBadgeText(99))
    assertEquals("99+", LiuliNavBarDefaults.formatBadgeText(100))
    assertEquals("9+", LiuliNavBarDefaults.formatBadgeText(15, maxCount = 9))
  }

  @Test
  fun resolveSelectedIndex_matchesTypedKeyOrFallsBackGracefully() {
    assertEquals(0, LiuliNavBarDefaults.resolveSelectedIndex(sampleItems, TestDest.Home))
    assertEquals(2, LiuliNavBarDefaults.resolveSelectedIndex(sampleItems, TestDest.Inbox))
    assertEquals(3, LiuliNavBarDefaults.resolveSelectedIndex(sampleItems, TestDest.Profile))

    val subset = sampleItems.take(2)
    assertEquals(0, LiuliNavBarDefaults.resolveSelectedIndex(subset, TestDest.Profile))
    assertEquals(-1, LiuliNavBarDefaults.resolveSelectedIndex(emptyList<LiuliNavItem<TestDest>>(), TestDest.Home))
  }

  @Test
  fun resolveScrubIndex_mapsAndClampsPointerCoordinatesAcrossCapsule() {
    // 4 items across 400px -> each tab is 100px wide, centers at 50, 150, 250, 350
    assertEquals(0f, LiuliNavBarDefaults.resolveScrubIndex(50f, 400f, 4), 1e-4f)
    assertEquals(1f, LiuliNavBarDefaults.resolveScrubIndex(150f, 400f, 4), 1e-4f)
    assertEquals(1.5f, LiuliNavBarDefaults.resolveScrubIndex(200f, 400f, 4), 1e-4f)
    assertEquals(3f, LiuliNavBarDefaults.resolveScrubIndex(350f, 400f, 4), 1e-4f)

    // Clamps outside bounds and degenerate inputs
    assertEquals(0f, LiuliNavBarDefaults.resolveScrubIndex(-40f, 400f, 4), 1e-4f)
    assertEquals(3f, LiuliNavBarDefaults.resolveScrubIndex(500f, 400f, 4), 1e-4f)
    assertEquals(0f, LiuliNavBarDefaults.resolveScrubIndex(100f, 0f, 4), 1e-4f)
    assertEquals(0f, LiuliNavBarDefaults.resolveScrubIndex(100f, 400f, 1), 1e-4f)
  }

  @Test
  fun snapScrubIndex_roundsAndClampsToValidRange() {
    assertEquals(-1, LiuliNavBarDefaults.snapScrubIndex(0f, 0))
    assertEquals(0, LiuliNavBarDefaults.snapScrubIndex(-0.4f, 4))
    assertEquals(0, LiuliNavBarDefaults.snapScrubIndex(0.49f, 4))
    assertEquals(1, LiuliNavBarDefaults.snapScrubIndex(0.51f, 4))
    assertEquals(3, LiuliNavBarDefaults.snapScrubIndex(4.2f, 4))
  }

  @Test
  fun collapseState_tracksScrollDirectionWithDeadband() {
    val state = LiuliNavBarCollapseState(initialCollapsed = false)
    assertFalse(state.isCollapsed)

    // Small jitters inside deadband do not flip state
    state.nestedScrollConnection.onPreScroll(Offset(0f, -10f), NestedScrollSource.Drag)
    assertFalse(state.isCollapsed)

    // Downward content scroll (negative available.y) collapses bar
    state.nestedScrollConnection.onPreScroll(Offset(0f, -24f), NestedScrollSource.Drag)
    assertTrue(state.isCollapsed)

    // Small upward jitter stays collapsed
    state.nestedScrollConnection.onPreScroll(Offset(0f, 12f), NestedScrollSource.Drag)
    assertTrue(state.isCollapsed)

    // Strong upward scroll expands bar
    state.nestedScrollConnection.onPreScroll(Offset(0f, 24f), NestedScrollSource.Drag)
    assertFalse(state.isCollapsed)

    state.collapse()
    assertTrue(state.isCollapsed)
    state.expand()
    assertFalse(state.isCollapsed)
  }
}

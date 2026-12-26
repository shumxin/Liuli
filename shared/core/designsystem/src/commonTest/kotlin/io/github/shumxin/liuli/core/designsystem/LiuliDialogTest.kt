package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliDialogTest {

  @Test
  fun shouldStack_defaultsToStackedAboveTwoActions() {
    assertFalse(LiuliDialogDefaults.shouldStack(1))
    assertFalse(LiuliDialogDefaults.shouldStack(2))
    assertTrue(LiuliDialogDefaults.shouldStack(3))
    assertTrue(LiuliDialogDefaults.shouldStack(2, explicitStack = true))
    assertFalse(LiuliDialogDefaults.shouldStack(3, explicitStack = false))
  }

  @Test
  fun orderedActions_reversesWhenStackedSoMainActionIsOnTop() {
    val actions = listOf(
      LiuliDialogAction("Cancel", LiuliDialogActionVariant.Quiet),
      LiuliDialogAction("Don't Save", LiuliDialogActionVariant.Destructive),
      LiuliDialogAction("Save", LiuliDialogActionVariant.Solid),
    )

    val rowOrder = LiuliDialogDefaults.orderedActions(actions, stacked = false)
    assertEquals(listOf("Cancel", "Don't Save", "Save"), rowOrder.map { it.label })

    val stackOrder = LiuliDialogDefaults.orderedActions(actions, stacked = true)
    assertEquals(listOf("Save", "Don't Save", "Cancel"), stackOrder.map { it.label })
  }

  @Test
  fun geometry_matchesConcentricHigTokens() {
    assertEquals(38.dp, LiuliDialogDefaults.CornerRadius)
    assertEquals(448.dp, LiuliDialogDefaults.DialogMaxWidth)
    assertEquals(320.dp, LiuliDialogDefaults.AlertMaxWidth)
    assertEquals(48.dp, LiuliDialogDefaults.ActionHeight)
    assertEquals(32.dp, LiuliDialogDefaults.LoadingHudCornerRadius)
  }

  @Test
  fun loadingHelpers_clampNonFiniteAndFormatPercent() {
    assertEquals(null, LiuliDialogDefaults.resolveLoadingProgress(null))
    assertEquals(null, LiuliDialogDefaults.resolveLoadingProgress(Float.NaN))
    assertEquals(null, LiuliDialogDefaults.resolveLoadingProgress(Float.POSITIVE_INFINITY))
    assertEquals(0f, LiuliDialogDefaults.resolveLoadingProgress(-0.25f)!!, 1e-4f)
    assertEquals(0.42f, LiuliDialogDefaults.resolveLoadingProgress(0.42f)!!, 1e-4f)
    assertEquals(1f, LiuliDialogDefaults.resolveLoadingProgress(1.8f)!!, 1e-4f)

    assertEquals("0%", LiuliDialogDefaults.formatLoadingPercent(0f))
    assertEquals("64%", LiuliDialogDefaults.formatLoadingPercent(0.642f))
    assertEquals("100%", LiuliDialogDefaults.formatLoadingPercent(1.2f))
  }
}

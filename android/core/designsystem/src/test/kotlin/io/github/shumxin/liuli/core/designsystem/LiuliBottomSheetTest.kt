package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliBottomSheetTest {

  @Test
  fun shouldStack_defaultsToHorizontalForOneOrTwoAndVerticalForThreePlus() {
    assertFalse(LiuliBottomSheetDefaults.shouldStack(actionCount = 1))
    assertFalse(LiuliBottomSheetDefaults.shouldStack(actionCount = 2))
    assertTrue(LiuliBottomSheetDefaults.shouldStack(actionCount = 3))
    assertTrue(LiuliBottomSheetDefaults.shouldStack(actionCount = 2, explicitStack = true))
    assertFalse(LiuliBottomSheetDefaults.shouldStack(actionCount = 3, explicitStack = false))
  }

  @Test
  fun orderedActions_placesPrimaryTrailingInRowAndTopInStack() {
    val cancel = LiuliSheetAction("Cancel", LiuliSheetActionVariant.Quiet)
    val apply = LiuliSheetAction("Apply", LiuliSheetActionVariant.Solid)

    assertEquals(listOf(cancel, apply), LiuliBottomSheetDefaults.orderedActions(listOf(cancel, apply), stacked = false))
    assertEquals(listOf(apply, cancel), LiuliBottomSheetDefaults.orderedActions(listOf(cancel, apply), stacked = true))
  }
}

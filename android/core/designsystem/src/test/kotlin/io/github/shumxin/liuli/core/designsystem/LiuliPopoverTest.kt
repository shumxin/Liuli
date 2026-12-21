package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliPopoverTest {

  @Test
  fun defaults_matchLiquidGlassPopoverSpec() {
    assertEquals(288.dp, LiuliPopoverDefaults.Width)
    assertEquals(26.dp, LiuliPopoverDefaults.CornerRadius)
    assertEquals(16.dp, LiuliPopoverDefaults.ContentPadding)
    assertEquals(12.dp, LiuliPopoverDefaults.ContentSpacing)
    assertEquals(40.dp, LiuliPopoverDefaults.CloseButtonHeight)
  }

  @Test
  fun scopeDismiss_invokesCallback() {
    var dismissed = false
    val scope = LiuliPopoverScope(dismiss = { dismissed = true })
    scope.dismiss()
    assertTrue(dismissed)
  }

  @Test
  fun placementAndOrigin_distinguishFromBottomAndFromTop() {
    assertEquals(
      LiuliPopupPlacement.OverCenter,
      resolveLiuliPopoverPlacement(LiuliPopoverOver.Center, LiuliPopoverFrom.Bottom),
    )
    assertEquals(
      LiuliPopupPlacement.OverCenter,
      resolveLiuliPopoverPlacement(LiuliPopoverOver.Center, LiuliPopoverFrom.Top),
    )
    assertEquals(
      LiuliPopupPlacement.OverBottomEdge,
      resolveLiuliPopoverPlacement(LiuliPopoverOver.Edge, LiuliPopoverFrom.Bottom),
    )
    assertEquals(
      LiuliPopupPlacement.OverTopEdge,
      resolveLiuliPopoverPlacement(LiuliPopoverOver.Edge, LiuliPopoverFrom.Top),
    )

    val centerBottomPivot = resolveLiuliPopoverTransformOrigin(LiuliPopoverOver.Center, LiuliPopoverFrom.Bottom)
    val centerTopPivot = resolveLiuliPopoverTransformOrigin(LiuliPopoverOver.Center, LiuliPopoverFrom.Top)
    assertTrue("From.Bottom pivot should bias lower than From.Top", centerBottomPivot.pivotFractionY > centerTopPivot.pivotFractionY)

    val edgeBottomPivot = resolveLiuliPopoverTransformOrigin(LiuliPopoverOver.Edge, LiuliPopoverFrom.Bottom)
    val edgeTopPivot = resolveLiuliPopoverTransformOrigin(LiuliPopoverOver.Edge, LiuliPopoverFrom.Top)
    assertEquals(1f, edgeBottomPivot.pivotFractionY, 1e-4f)
    assertEquals(0f, edgeTopPivot.pivotFractionY, 1e-4f)
  }

  @Test
  fun morphCarryAndCorners_followLiquidGlassMorphSpec() {
    val fromBottomOffset = resolveMorphCarryOffsetPx(
      lead = 0.85f,
      drop = 0.15f,
      maxDropPx = 120f,
      morphFromBottom = true,
    )
    val fromTopOffset = resolveMorphCarryOffsetPx(
      lead = 0.85f,
      drop = 0.15f,
      maxDropPx = 120f,
      morphFromBottom = false,
    )
    assertTrue("From.Bottom starts below resting Y (+Y) to rise upward", fromBottomOffset > 50f)
    assertTrue("From.Top starts above resting Y (-Y) to drop downward", fromTopOffset < -50f)
    assertEquals(
      0f,
      resolveMorphCarryOffsetPx(lead = 0.85f, drop = 0.15f, maxDropPx = 120f, morphFromBottom = true, isClosing = true),
      1e-4f,
    )

    assertEquals(44.dp, resolveMorphCornerRadius(calmProgress = 0.2f, targetCornerRadius = 26.dp))
    assertEquals(26.dp, resolveMorphCornerRadius(calmProgress = 1.0f, targetCornerRadius = 26.dp))
  }
}

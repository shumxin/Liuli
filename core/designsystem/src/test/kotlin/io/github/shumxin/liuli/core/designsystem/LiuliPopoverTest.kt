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
}

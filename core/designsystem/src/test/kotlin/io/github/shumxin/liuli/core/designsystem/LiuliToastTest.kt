package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliToastTest {

  @Test
  fun hostState_stacksNewestFirstAndSupportsUpdateAndDismiss() {
    val state = LiuliToastHostState()
    val first = state.info("First")
    val second = state.success("Second", description = "Done")

    assertEquals(2, state.toasts.size)
    assertEquals(second, state.currentToast?.id)
    assertEquals("Second", state.toasts[0].message)
    assertEquals("First", state.toasts[1].message)

    assertTrue(state.update(first, "First updated", LiuliToastKind.Warning))
    assertEquals("First updated", state.toasts[1].message)
    assertEquals(LiuliToastKind.Warning, state.toasts[1].kind)

    state.dismiss(second)
    assertEquals(1, state.toasts.size)
    assertEquals(first, state.currentToast?.id)

    state.dismiss()
    assertTrue(state.toasts.isEmpty())
    assertNull(state.currentToast)
  }

  @Test
  fun pileMetrics_scaleDownBy5PercentAndPeek10dp() {
    assertEquals(1.0f, LiuliToastDefaults.pileScale(0, expanded = false), 1e-4f)
    assertEquals(0.95f, LiuliToastDefaults.pileScale(1, expanded = false), 1e-4f)
    assertEquals(0.90f, LiuliToastDefaults.pileScale(2, expanded = false), 1e-4f)
    assertEquals(1.0f, LiuliToastDefaults.pileScale(2, expanded = true), 1e-4f)

    assertEquals(0.dp, LiuliToastDefaults.pilePeekOffset(0))
    assertEquals(10.dp, LiuliToastDefaults.pilePeekOffset(1))
    assertEquals(20.dp, LiuliToastDefaults.pilePeekOffset(2))
  }
}

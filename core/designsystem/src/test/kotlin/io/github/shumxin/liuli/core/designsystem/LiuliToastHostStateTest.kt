package io.github.shumxin.liuli.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliToastHostStateTest {

  @Test
  fun showAndDismiss_updatesCurrentToastWithMonotonicIds() {
    val state = LiuliToastHostState()
    assertNull(state.currentToast)

    state.show(message = "Saved", kind = LiuliToastKind.Success)
    val first = state.currentToast
    assertNotNull(first)
    assertEquals("Saved", first?.message)
    assertEquals(LiuliToastKind.Success, first?.kind)

    state.show(message = "Warning", kind = LiuliToastKind.Warning)
    val second = state.currentToast
    assertNotNull(second)
    assertTrue((second?.id ?: 0L) > (first?.id ?: 0L))
    assertEquals("Warning", second?.message)

    state.dismiss()
    assertNull(state.currentToast)
  }
}

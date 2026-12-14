package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.graphics.Color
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
  fun show_defaultsToPlainDefaultKindAndPreservesCustomDataAndCancel() {
    val state = LiuliToastHostState()
    val id = state.show(
      message = "Event created",
      description = "Friday, June 12 at 10:00",
      actionLabel = "Undo",
      onAction = {},
      cancelLabel = "Dismiss",
      data = "custom-payload",
    )

    val item = state.currentToast!!
    assertEquals(id, item.id)
    assertEquals(LiuliToastKind.Default, item.kind)
    assertEquals("Dismiss", item.cancelLabel)
    assertEquals("custom-payload", item.data)

    // Updating without overriding data preserves the custom payload.
    assertTrue(state.update(id, "Event restored", LiuliToastKind.Success))
    assertEquals("custom-payload", state.currentToast?.data)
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
    assertEquals(54.dp, LiuliToastDefaults.HeaderTotalHeight)
  }

  @Test
  fun resolveStyle_calibratesLightDarkAndReduceTransparency() {
    val light = LiuliToastDefaults.resolveStyle(isDark = false)
    assertEquals(Color.White.copy(alpha = 0.60f), light.tintColor)
    assertEquals(Color.Black.copy(alpha = 0.08f), light.borderColor)
    assertEquals(10.25.dp, light.optics.blurRadius)
    assertEquals(1.5f, light.optics.saturation, 1e-4f)
    assertTrue(light.optics.radialBend)

    val dark = LiuliToastDefaults.resolveStyle(isDark = true)
    assertEquals(Color.Black.copy(alpha = 0.60f), dark.tintColor)
    assertEquals(Color.White.copy(alpha = 0.50f), dark.borderColor)

    val opaque = LiuliToastDefaults.resolveStyle(isDark = false, reduceTransparency = true)
    assertEquals(Color.White.copy(alpha = 0.94f), opaque.tintColor)
  }
}

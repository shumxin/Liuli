package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliSelectTest {

  @Test
  fun popupStagger_ordersItemsSequentiallyAndClampsEndpoints() {
    assertEquals(0f, popupStaggerProgress(0f, 0), 1e-4f)
    assertEquals(1f, popupStaggerProgress(1f, 0), 1e-4f)
    assertEquals(1f, popupStaggerProgress(1f, 5), 1e-4f)
    val first = popupStaggerProgress(0.45f, 0)
    val third = popupStaggerProgress(0.45f, 2)
    assertTrue("Earlier items should arrive before later items", first > third)
    // Items wait until the glass body stretches past the neck lead (0.22)
    assertEquals(0f, popupStaggerProgress(0.18f, 0), 1e-4f)
  }

  @Test
  fun popupNeckTension_peaksMidStretchAndBreaksBeforeSettling() {
    assertEquals(0f, resolvePopupNeckTension(0f), 1e-4f)
    assertTrue(resolvePopupNeckTension(0.38f) > 0.90f)
    assertEquals(0f, resolvePopupNeckTension(0.80f), 1e-4f)
    assertEquals(0f, resolvePopupNeckTension(1f), 1e-4f)
  }

  @Test
  fun stretchGeometry_startsEmbeddedInsideTriggerAndRelaxesCornersOnSnap() {
    val startY = resolveStretchPanelTranslationYPx(
      openProgress = 0f,
      bridge = 1f,
      embedStartPx = 90f,
      neckPullPx = 24f,
    )
    val bridgedY = resolveStretchPanelTranslationYPx(
      openProgress = 0.40f,
      bridge = 0.8f,
      embedStartPx = 90f,
      neckPullPx = 24f,
    )
    val settledY = resolveStretchPanelTranslationYPx(
      openProgress = 1f,
      bridge = 0f,
      embedStartPx = 90f,
      neckPullPx = 24f,
    )
    assertEquals(-90f, startY, 1e-3f)
    assertTrue("Panel leans upward toward trigger while bridge holds", bridgedY < -10f && bridgedY > startY)
    assertEquals(0f, settledY, 1e-3f)

    assertTrue("Corners stay rounder under surface tension", resolveStretchCornerRadius(1f, 24.dp) > 36.dp)
    assertEquals(24.dp, resolveStretchCornerRadius(0f, 24.dp))
  }

  @Test
  fun popupCardStyle_usesTranslucentFrostedGlassPalette() {
    val light = resolveLiuliPopupCardStyle(isDark = false)
    val dark = resolveLiuliPopupCardStyle(isDark = true)
    assertTrue(light.tintColor.alpha in 0.55f..0.68f)
    assertTrue(dark.tintColor.alpha in 0.58f..0.70f)
    assertTrue(light.optics.radialBend)
    assertEquals(0f, light.optics.topReflectionStrength, 1e-4f)
  }
}

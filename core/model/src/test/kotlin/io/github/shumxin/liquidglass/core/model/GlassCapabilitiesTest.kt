package io.github.shumxin.liquidglass.core.model

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassCapabilitiesTest {

  @Test
  fun resolveTier_selectsTierByAndroidApiLevel() {
    assertEquals(GlassRenderTier.ScrimFallback, GlassCapabilities.resolveTier(sdkInt = 26))
    assertEquals(GlassRenderTier.ScrimFallback, GlassCapabilities.resolveTier(sdkInt = 30))
    assertEquals(GlassRenderTier.BlurFallback, GlassCapabilities.resolveTier(sdkInt = 31))
    assertEquals(GlassRenderTier.BlurFallback, GlassCapabilities.resolveTier(sdkInt = 32))
    assertEquals(GlassRenderTier.FullAgsl, GlassCapabilities.resolveTier(sdkInt = 33))
    assertEquals(GlassRenderTier.FullAgsl, GlassCapabilities.resolveTier(sdkInt = 36))
  }

  @Test
  fun resolveTier_fallsBackOnReduceTransparencyOrMinimalOrSoftware() {
    assertEquals(
      GlassRenderTier.ScrimFallback,
      GlassCapabilities.resolveTier(
        sdkInt = 35,
        accessibility = GlassAccessibility(reduceTransparency = true),
      ),
    )
    assertEquals(
      GlassRenderTier.ScrimFallback,
      GlassCapabilities.resolveTier(
        sdkInt = 35,
        performanceMode = GlassPerformanceMode.Minimal,
      ),
    )
    assertEquals(
      GlassRenderTier.ScrimFallback,
      GlassCapabilities.resolveTier(sdkInt = 35, hardwareAccelerated = false),
    )
  }

  @Test
  fun resolveTier_downgradesAgslToBlurWhenShaderCompilationFails() {
    assertEquals(
      GlassRenderTier.BlurFallback,
      GlassCapabilities.resolveTier(sdkInt = 34, shaderCompileFailed = true),
    )
    assertEquals(
      GlassRenderTier.ScrimFallback,
      GlassCapabilities.resolveTier(sdkInt = 29, shaderCompileFailed = true),
    )
  }

  @Test
  fun concentricRadius_clampsAtZero() {
    assertEquals(14.dp, concentricRadius(outer = 24.dp, inset = 10.dp))
    assertEquals(0.dp, concentricRadius(outer = 8.dp, inset = 12.dp))
  }

  @Test
  fun resolveDarkTone_honorsExplicitOverrides() {
    assertTrue(GlassStyle.Regular.copy(tone = GlassTone.Dark).resolveDarkTone(systemDark = false))
    assertFalse(GlassStyle.Regular.copy(tone = GlassTone.Light).resolveDarkTone(systemDark = true))
    assertTrue(GlassStyle.Regular.copy(tone = GlassTone.Auto).resolveDarkTone(systemDark = true))
    assertFalse(GlassStyle.Regular.copy(tone = GlassTone.Auto).resolveDarkTone(systemDark = false))
  }
}

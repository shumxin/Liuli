package io.github.shumxin.liuli.core.model

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliCapabilitiesTest {

  @Test
  fun resolveTier_selectsTierByAndroidApiLevel() {
    assertEquals(LiuliRenderTier.ScrimFallback, LiuliCapabilities.resolveTier(sdkInt = 26))
    assertEquals(LiuliRenderTier.ScrimFallback, LiuliCapabilities.resolveTier(sdkInt = 30))
    assertEquals(LiuliRenderTier.BlurFallback, LiuliCapabilities.resolveTier(sdkInt = 31))
    assertEquals(LiuliRenderTier.BlurFallback, LiuliCapabilities.resolveTier(sdkInt = 32))
    assertEquals(LiuliRenderTier.FullAgsl, LiuliCapabilities.resolveTier(sdkInt = 33))
    assertEquals(LiuliRenderTier.FullAgsl, LiuliCapabilities.resolveTier(sdkInt = 36))
  }

  @Test
  fun resolveTier_fallsBackOnReduceTransparencyOrMinimalOrSoftware() {
    assertEquals(
      LiuliRenderTier.ScrimFallback,
      LiuliCapabilities.resolveTier(
        sdkInt = 35,
        accessibility = LiuliAccessibility(reduceTransparency = true),
      ),
    )
    assertEquals(
      LiuliRenderTier.ScrimFallback,
      LiuliCapabilities.resolveTier(
        sdkInt = 35,
        performanceMode = LiuliPerformanceMode.Minimal,
      ),
    )
    assertEquals(
      LiuliRenderTier.ScrimFallback,
      LiuliCapabilities.resolveTier(sdkInt = 35, hardwareAccelerated = false),
    )
  }

  @Test
  fun resolveTier_downgradesAgslToBlurWhenShaderCompilationFails() {
    assertEquals(
      LiuliRenderTier.BlurFallback,
      LiuliCapabilities.resolveTier(sdkInt = 34, shaderCompileFailed = true),
    )
    assertEquals(
      LiuliRenderTier.ScrimFallback,
      LiuliCapabilities.resolveTier(sdkInt = 29, shaderCompileFailed = true),
    )
  }

  @Test
  fun concentricRadius_clampsAtZero() {
    assertEquals(14.dp, concentricRadius(outer = 24.dp, inset = 10.dp))
    assertEquals(0.dp, concentricRadius(outer = 8.dp, inset = 12.dp))
  }

  @Test
  fun resolveDarkTone_honorsExplicitOverrides() {
    assertTrue(LiuliStyle.Regular.copy(tone = LiuliTone.Dark).resolveDarkTone(systemDark = false))
    assertFalse(LiuliStyle.Regular.copy(tone = LiuliTone.Light).resolveDarkTone(systemDark = true))
    assertTrue(LiuliStyle.Regular.copy(tone = LiuliTone.Auto).resolveDarkTone(systemDark = true))
    assertFalse(LiuliStyle.Regular.copy(tone = LiuliTone.Auto).resolveDarkTone(systemDark = false))
  }
}

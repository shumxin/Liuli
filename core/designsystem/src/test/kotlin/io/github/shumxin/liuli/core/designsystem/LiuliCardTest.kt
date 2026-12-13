package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliCardTest {

  @Test
  fun clearCard_resolvesLightAndDarkReferenceDefaults() {
    val light = resolveLiuliCardStyle(material = LiuliButtonMaterial.Clear, isDark = false)
    assertEquals(LIULI_CARD_LIGHT_TINT, light.tintColor.alpha, 0.005f)
    assertEquals(Color.White.red, light.tintColor.red, 0.005f)
    assertEquals(Color.Unspecified, light.borderColor)
    assertEquals(3.dp, light.optics.blurRadius)
    assertEquals(1.5f, light.optics.saturation, 1e-4f)
    assertEquals(0f, light.optics.dispersion, 1e-4f)
    assertEquals(0f, light.optics.topReflectionStrength, 1e-4f)
    assertEquals(0f, light.optics.innerShade, 1e-4f)
    assertEquals(0f, light.optics.rimIntensity, 1e-4f)
    assertTrue(light.optics.radialBend)
    assertFalse(light.interactive)

    val dark = resolveLiuliCardStyle(material = LiuliButtonMaterial.Clear, isDark = true)
    assertEquals(LIULI_CARD_DARK_TINT, dark.tintColor.alpha, 0.005f)
    assertEquals(0.45f, dark.borderColor.alpha, 0.005f)
    assertEquals(0.95.dp, dark.borderWidth)
  }

  @Test
  fun clearCard_customTintAndZeroBlurOverrideDefaults() {
    val custom = resolveLiuliCardStyle(
      material = LiuliButtonMaterial.Clear,
      isDark = false,
      tint = 0.30f,
      blur = 0.dp,
    )
    assertEquals(0.30f, custom.tintColor.alpha, 0.005f)
    assertEquals(0.dp, custom.optics.blurRadius)
  }

  @Test
  fun tintedCard_enablesTintedMaterialWithoutInteractivity() {
    val tinted = resolveLiuliCardStyle(
      material = LiuliButtonMaterial.Tinted,
      isDark = false,
      containerColor = Color(0xFF0EA5E9),
    )
    assertTrue(tinted.isTintedMaterial)
    assertFalse(tinted.interactive)
    assertEquals(Color(0xFF0EA5E9), tinted.tintColor)
  }
}

package io.github.shumxin.liuli.core.optics

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedCornerStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliShadersTest {

  @Test
  fun agslShaders_areStrictAgsl10WithoutEs3OnlyDirectivesOrExpensivePow() {
    val allShaders = listOf(
      LiuliShaders.LIULI_SURFACE_AGSL,
      LiuliShaders.LIULI_TINTED_GLASS_AGSL,
      LiuliShaders.LIULI_CONTROL_LENS_AGSL,
      LiuliShaders.LIULI_KAWASE_AGSL,
      LiuliShaders.LIULI_TABS_LENS_AGSL,
      LiuliShaders.LIULI_BADGE_GLASS_AGSL,
      LiuliShaders.LIULI_CHECKBOX_CAP_AGSL,
      LiuliShaders.LIULI_STRETCH_POPUP_AGSL,
      LiuliShaders.LIULI_SEARCH_GLASS_AGSL,
    )
    allShaders.forEach { src ->
      assertFalse("Must not require ES3 #version 300 (API 34+)", src.contains("#version 300"))
      assertFalse("AGSL does not support dFdx", src.contains("dFdx"))
      assertFalse("AGSL does not support dFdy", src.contains("dFdy"))
      assertFalse("AGSL does not support fwidth", src.contains("fwidth"))
      assertFalse("Avoid expensive pow() transcendentals on mobile TBDR GPUs", src.contains("pow("))
      assertTrue("Must define AGSL main entrypoint", src.contains("half4 main(float2 fragCoord)"))
    }
  }

  @Test
  fun liuliSurfaceShader_containsCoreOpticsAndTwoLevelEarlyOut() {
    val src = LiuliShaders.LIULI_SURFACE_AGSL
    assertTrue(src.contains("uniform shader content;"))
    assertTrue(src.contains("sdRoundedRect"))
    assertTrue(src.contains("gradSdRoundedRect"))
    assertTrue(src.contains("sminPoly"))
    assertTrue(src.contains("applyTopReflection"))
    assertTrue(src.contains("uniform float topReflectionStrength;"))
    assertTrue(src.contains("uniform float radialBend;"))
    assertTrue(src.contains("applyInnerBevelShading"))
    assertTrue(src.contains("uniform float4 borderColor;"))
    assertTrue(src.contains("if (dist > 1.25)"))
    assertTrue(src.contains("if (depthIn >= band)"))
    assertTrue(src.contains("dot(spread, spread) < 0.25"))
    assertTrue(src.contains("ignDither"))
  }

  @Test
  fun liuliTintedShader_containsEdgeClearAndBorderSupport() {
    val src = LiuliShaders.LIULI_TINTED_GLASS_AGSL
    assertTrue(src.contains("uniform float edgeClear;"))
    assertTrue(src.contains("uniform float4 borderColor;"))
    assertTrue(src.contains("uniform float3 droplet;"))
    assertTrue(src.contains("evalBodySdf"))
    assertTrue(src.contains("innerBand"))
    assertTrue(src.contains("deepBand"))
    assertTrue(src.contains("ignDither"))
  }

  @Test
  fun pressGlow_appliesShadowToeMaskToAvoidAmplifyingDarkBackdropTint() {
    listOf(
      LiuliShaders.LIULI_SURFACE_AGSL,
      LiuliShaders.LIULI_TINTED_GLASS_AGSL,
    ).forEach { src ->
      assertTrue(src.contains("float shadowMask = smoothstep("))
      assertTrue(src.contains("liftedL = mix(glassL, liftedL, shadowMask);"))
    }
  }

  @Test
  fun continuousShape_clampsRadiusToHalfMinDimension() {
    val shape = ContinuousRoundedCornerShape(cornerRadius = 100.dp)
    val density = Density(density = 2f)
    val radius = shape.resolveRadiusPx(Size(width = 200f, height = 80f), density)
    assertEquals(40f, radius, 1e-4f)
  }

  @Test
  fun continuousShape_circularSquareReturnsRoundedOutline() {
    val density = Density(density = 1f)
    val circle = ContinuousRoundedCornerShape.Capsule.createOutline(
      size = Size(64f, 64f),
      layoutDirection = LayoutDirection.Ltr,
      density = density,
    )
    assertTrue("Full-radius square must use hardware rounded outline", circle is Outline.Rounded)

    val circular = ContinuousRoundedCornerShape(16.dp, style = RoundedCornerStyle.Circular)
      .createOutline(Size(120f, 80f), LayoutDirection.Ltr, density)
    assertTrue("Circular style must produce Outline.Rounded", circular is Outline.Rounded)

    val zero = ContinuousRoundedCornerShape(0.dp)
      .createOutline(Size(120f, 80f), LayoutDirection.Ltr, density)
    assertTrue("Zero radius must produce Outline.Rectangle", zero is Outline.Rectangle)
  }

  @Test
  fun unevenContinuousShape_zeroCornersReturnsRectangleOutline() {
    val density = Density(density = 1f)
    val rect = UnevenContinuousRoundedCornerShape().createOutline(
      size = Size(120f, 80f),
      layoutDirection = LayoutDirection.Ltr,
      density = density,
    )
    assertTrue(rect is Outline.Rectangle)
  }
}

package io.github.shumxin.liuli.core.optics

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
      assertFalse(src.contains("#version 300"), "Must not require ES3 #version 300 (API 34+)")
      assertFalse(src.contains("dFdx"), "AGSL does not support dFdx")
      assertFalse(src.contains("dFdy"), "AGSL does not support dFdy")
      assertFalse(src.contains("fwidth"), "AGSL does not support fwidth")
      assertFalse(src.contains("pow("), "Avoid expensive pow() transcendentals on mobile TBDR GPUs")
      assertTrue(src.contains("half4 main(float2 fragCoord)"), "Must define AGSL main entrypoint")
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
    assertTrue(circle is Outline.Rounded, "Full-radius square must use hardware rounded outline")

    val circular = ContinuousRoundedCornerShape(16.dp, style = LiuliCornerStyle.Circular)
      .createOutline(Size(120f, 80f), LayoutDirection.Ltr, density)
    assertTrue(circular is Outline.Rounded, "Circular style must produce Outline.Rounded")

    val zero = ContinuousRoundedCornerShape(0.dp)
      .createOutline(Size(120f, 80f), LayoutDirection.Ltr, density)
    assertTrue(zero is Outline.Rectangle, "Zero radius must produce Outline.Rectangle")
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

  @Test
  fun adaptiveBackdropRasterScale_downsamplesHeavyBlurWhilePreservingCrispClearGlass() {
    // Heavy frosted glass (e.g. TopAppBar / NavBar at 20-28dp blur) downsamples cleanly for speed
    val frostedScale = resolveAdaptiveBackdropRasterScale(
      blurPx = 40f,
      paddedAreaPx = 400_000f,
      inputScale = 1.0f,
    )
    assertTrue(frostedScale in 0.22f..0.30f, "Expected strong blur downsample, got $frostedScale")

    // Light frosted glass (e.g. LiuliCard at 3dp blur ~ 9px) stays crisp while saving >80% pixels
    val lightBlurScale = resolveAdaptiveBackdropRasterScale(
      blurPx = 9f,
      paddedAreaPx = 220_000f,
      inputScale = 1.0f,
    )
    assertTrue(lightBlurScale in 0.35f..0.45f, "Expected light blur moderate scale, got $lightBlurScale")

    // Crisp unblurred clear glass (e.g. LiuliButton) stays near full resolution on normal sizes
    val clearSmallScale = resolveAdaptiveBackdropRasterScale(
      blurPx = 0f,
      paddedAreaPx = 120_000f,
      inputScale = 1.0f,
    )
    assertEquals(1.0f, clearSmallScale, 1e-4f)

    // Very large unblurred surfaces cap rasterization area smoothly
    val clearLargeScale = resolveAdaptiveBackdropRasterScale(
      blurPx = 0f,
      paddedAreaPx = 260_000f,
      inputScale = 1.0f,
    )
    assertEquals(0.65f, clearLargeScale, 1e-4f)

    // Respects Performance mode's lower inputScale ceiling
    val perfScale = resolveAdaptiveBackdropRasterScale(
      blurPx = 0f,
      paddedAreaPx = 120_000f,
      inputScale = 0.5f,
    )
    assertEquals(0.5f, perfScale, 1e-4f)
  }
}

package io.github.shumxin.liuli.core.optics

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
  fun continuousShape_clampsRadiusToHalfMinDimension() {
    val shape = ContinuousRoundedCornerShape(cornerRadius = 100.dp)
    val density = Density(density = 2f)
    val radius = shape.resolveRadiusPx(Size(width = 200f, height = 80f), density)
    assertEquals(40f, radius, 1e-4f)
  }
}

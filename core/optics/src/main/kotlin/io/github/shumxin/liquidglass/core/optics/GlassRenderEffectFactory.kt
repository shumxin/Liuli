package io.github.shumxin.liquidglass.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import io.github.shumxin.liquidglass.core.model.GlassAccessibility
import io.github.shumxin.liquidglass.core.model.GlassNeighbor
import io.github.shumxin.liquidglass.core.model.GlassPerformanceMode
import io.github.shumxin.liquidglass.core.model.GlassRimStyle
import io.github.shumxin.liquidglass.core.model.GlassStyle

/**
 * Version-gated RenderEffect and shared AGSL RuntimeShader factory.
 *
 * Shares a single compiled [RuntimeShader] template (synchronized around uniform mutation +
 * `createRuntimeShaderEffect` snapshot creation) to avoid compiling the same AGSL program
 * repeatedly for every glass component on screen.
 */
internal object GlassRenderEffectFactory {

  @Volatile
  var agslCompileFailed: Boolean = false
    private set

  private val lock = Any()

  @Volatile
  private var sharedLiquidShader: Any? = null

  @RequiresApi(Build.VERSION_CODES.S)
  fun createBlurRenderEffect(radiusPx: Float): RenderEffect? {
    if (radiusPx <= 0.5f) return null
    return runCatching {
      AndroidRenderEffect
        .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()
    }.getOrNull()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun obtainSharedLiquidGlassShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    (sharedLiquidShader as? RuntimeShader)?.let { return it }
    return synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedLiquidShader as? RuntimeShader)?.let { return@synchronized it }
      runCatching {
        RuntimeShader(GlassShaders.LIQUID_GLASS_AGSL).also { sharedLiquidShader = it }
      }.onFailure {
        agslCompileFailed = true
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createControlLensShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    return runCatching {
      RuntimeShader(GlassShaders.CONTROL_LENS_AGSL)
    }.onFailure {
      agslCompileFailed = true
    }.getOrNull()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildLiquidGlassEffect(
    contentWidthPx: Float,
    contentHeightPx: Float,
    resolutionWidthPx: Float,
    resolutionHeightPx: Float,
    layerOffsetPx: Float,
    cornerRadiusPx: Float,
    blurRadiusPx: Float,
    refractionBandPx: Float,
    refractionStrength: Float,
    style: GlassStyle,
    isDark: Boolean,
    performanceMode: GlassPerformanceMode,
    accessibility: GlassAccessibility,
    pressProgress: Float,
    touchOrigin: Offset,
    neighbors: List<GlassNeighbor>,
    cohesionKPx: Float,
    inputScale: Float,
  ): RenderEffect? {
    val shader = obtainSharedLiquidGlassShader() ?: return null
    return synchronized(lock) {
      runCatching {
        val optics = style.optics
        val dispersionMode = when {
          !performanceMode.allowRefraction || optics.dispersion <= 0.01f -> 0
          performanceMode.dispersionTaps >= 7 -> 2
          performanceMode.dispersionTaps >= 3 -> 1
          else -> 0
        }
        val rimMode = when (style.rimStyle) {
          GlassRimStyle.None -> 0
          GlassRimStyle.Diagonal -> 1
          GlassRimStyle.Field -> 2
        }
        val resolvedTint = if (style.tintColor == Color.Unspecified) {
          if (isDark) Color(0x28FFFFFF) else Color(0x40FFFFFF)
        } else {
          style.tintColor
        }

        shader.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
        shader.setFloatUniform("resolution", resolutionWidthPx, resolutionHeightPx)
        shader.setFloatUniform("layerOffset", layerOffsetPx, layerOffsetPx)
        shader.setFloatUniform("cornerRadius", cornerRadiusPx)
        shader.setFloatUniform("refractionBand", refractionBandPx)
        shader.setFloatUniform(
          "refractionStrength",
          if (performanceMode.allowRefraction) refractionStrength else 0f,
        )
        shader.setFloatUniform("dispersion", optics.dispersion)
        shader.setIntUniform("dispersionMode", dispersionMode)
        shader.setFloatUniform("saturation", optics.saturation)
        shader.setFloatUniform(
          "tintColor",
          resolvedTint.red,
          resolvedTint.green,
          resolvedTint.blue,
          resolvedTint.alpha,
        )
        shader.setFloatUniform("scrimOpacity", style.scrimOpacity)
        shader.setFloatUniform("separatesTint", if (style.separatesTint) 1f else 0f)
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setIntUniform("rimStyle", rimMode)
        shader.setFloatUniform("rimIntensity", optics.rimIntensity)
        shader.setFloatUniform("fresnelIntensity", optics.fresnelIntensity)
        shader.setFloatUniform(
          "mirrorStrength",
          if (performanceMode.allowMirror) optics.mirrorStrength else 0f,
        )
        shader.setFloatUniform("causticStrength", optics.causticStrength)
        shader.setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("touchOrigin", touchOrigin.x, touchOrigin.y)
        shader.setFloatUniform("highContrast", if (accessibility.highContrast) 1f else 0f)

        val count = neighbors.size.coerceAtMost(4)
        shader.setIntUniform("neighborCount", count)
        shader.setFloatUniform("cohesionK", cohesionKPx)
        val radii = FloatArray(4)
        for (i in 0 until 4) {
          val n = neighbors.getOrNull(i)
          val name = "neighbor$i"
          if (n != null) {
            shader.setFloatUniform(
              name,
              n.centerX * inputScale,
              n.centerY * inputScale,
              n.halfWidth * inputScale,
              n.halfHeight * inputScale,
            )
            radii[i] = n.cornerRadius * inputScale
          } else {
            shader.setFloatUniform(name, 99999f, 99999f, 1f, 1f)
            radii[i] = 0f
          }
        }
        shader.setFloatUniform("neighborRadii", radii[0], radii[1], radii[2], radii[3])

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val finalEffect = if (blurRadiusPx > 0.5f) {
          val blurEffect = AndroidRenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            Shader.TileMode.CLAMP,
          )
          AndroidRenderEffect.createChainEffect(agslEffect, blurEffect)
        } else {
          agslEffect
        }
        finalEffect.asComposeRenderEffect()
      }.getOrNull()
    }
  }
}

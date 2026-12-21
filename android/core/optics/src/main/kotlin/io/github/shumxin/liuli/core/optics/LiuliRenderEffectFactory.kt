package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant

/**
 * Version-gated RenderEffect and shared AGSL RuntimeShader factory.
 *
 * Shares a single compiled [RuntimeShader] template (synchronized around uniform mutation +
 * `createRuntimeShaderEffect` snapshot creation) to avoid compiling the same AGSL program
 * repeatedly for every glass component on screen.
 */
internal object LiuliRenderEffectFactory {

  @Volatile
  var agslCompileFailed: Boolean = false
    private set

  private val lock = Any()

  @Volatile
  private var sharedLiuliShader: Any? = null

  @Volatile
  private var sharedKawaseShader: Any? = null

  @Volatile
  private var sharedStretchShader: Any? = null

  @Volatile
  private var sharedSearchShader: Any? = null

  private const val KAWASE_THRESHOLD_PX = 42f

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
  fun obtainSharedLiuliShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    (sharedLiuliShader as? RuntimeShader)?.let { return it }
    return synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedLiuliShader as? RuntimeShader)?.let { return@synchronized it }
      runCatching {
        RuntimeShader(LiuliShaders.LIULI_SURFACE_AGSL).also { sharedLiuliShader = it }
      }.onFailure {
        agslCompileFailed = true
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun obtainSharedKawaseShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    (sharedKawaseShader as? RuntimeShader)?.let { return it }
    return synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedKawaseShader as? RuntimeShader)?.let { return@synchronized it }
      runCatching {
        RuntimeShader(LiuliShaders.LIULI_KAWASE_AGSL).also { sharedKawaseShader = it }
      }.onFailure {
        agslCompileFailed = true
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun buildBlurStage(
    blurRadiusPx: Float,
    contentWidthPx: Float,
    contentHeightPx: Float,
  ): AndroidRenderEffect? {
    if (blurRadiusPx <= 0.5f) return null
    if (blurRadiusPx <= KAWASE_THRESHOLD_PX) {
      return AndroidRenderEffect.createBlurEffect(
        blurRadiusPx,
        blurRadiusPx,
        Shader.TileMode.CLAMP,
      )
    }
    // Large-radius (>42px) hybrid: base hardware blur + 2 diagonal Kawase expansion passes
    val kawase = obtainSharedKawaseShader()
      ?: return AndroidRenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
    val baseR = (blurRadiusPx * 0.45f).coerceAtMost(28f)
    var chain: AndroidRenderEffect = AndroidRenderEffect.createBlurEffect(
      baseR,
      baseR,
      Shader.TileMode.CLAMP,
    )
    val offsets = floatArrayOf(blurRadiusPx * 0.14f, blurRadiusPx * 0.28f)
    for (off in offsets) {
      kawase.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
      kawase.setFloatUniform("offsetPx", off)
      val pass = AndroidRenderEffect.createRuntimeShaderEffect(kawase, "content")
      chain = AndroidRenderEffect.createChainEffect(pass, chain)
    }
    return chain
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createTintedGlassShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    return runCatching {
      RuntimeShader(LiuliShaders.LIULI_TINTED_GLASS_AGSL)
    }.onFailure {
      agslCompileFailed = true
    }.getOrNull()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createControlLensShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    return runCatching {
      RuntimeShader(LiuliShaders.LIULI_CONTROL_LENS_AGSL)
    }.onFailure {
      agslCompileFailed = true
    }.getOrNull()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildLiuliEffect(
    contentWidthPx: Float,
    contentHeightPx: Float,
    resolutionWidthPx: Float,
    resolutionHeightPx: Float,
    layerOffsetPx: Float,
    cornerRadiusPx: Float,
    blurRadiusPx: Float,
    refractionBandPx: Float,
    refractionStrength: Float,
    borderWidthPx: Float,
    style: LiuliStyle,
    isDark: Boolean,
    performanceMode: LiuliPerformanceMode,
    accessibility: LiuliAccessibility,
    pressProgress: Float,
    touchOrigin: Offset,
    glowProgress: Float,
    glowRadius: Float,
    glowOrigin: Offset,
    neighbors: List<LiuliNeighbor>,
    cohesionKPx: Float,
    droplet: LiuliDropletGeometry,
    inputScale: Float,
  ): RenderEffect? {
    val shader = obtainSharedLiuliShader() ?: return null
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
          LiuliRimStyle.None -> 0
          LiuliRimStyle.Diagonal -> 1
          LiuliRimStyle.Field -> 2
        }
        val resolvedTint = if (style.tintColor == Color.Unspecified) {
          when (style.variant) {
            LiuliVariant.Clear -> if (isDark) Color(0x0E000000) else Color(0x14FFFFFF)
            LiuliVariant.Control -> if (isDark) Color(0x52000000) else Color(0x70FFFFFF)
            LiuliVariant.Regular -> if (isDark) Color(0x28000000) else Color(0x40FFFFFF)
          }
        } else {
          style.tintColor
        }
        val resolvedBorder = style.borderColor

        shader.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
        shader.setFloatUniform("resolution", resolutionWidthPx, resolutionHeightPx)
        shader.setFloatUniform("layerOffset", layerOffsetPx, layerOffsetPx)
        shader.setFloatUniform("cornerRadius", cornerRadiusPx)
        shader.setFloatUniform("refractionBand", refractionBandPx)
        shader.setFloatUniform(
          "refractionStrength",
          if (performanceMode.allowRefraction) refractionStrength else 0f,
        )
        shader.setFloatUniform("magnify", optics.magnify.coerceIn(0f, 0.25f))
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
        if (resolvedBorder != Color.Unspecified && resolvedBorder.alpha > 0.005f) {
          shader.setFloatUniform(
            "borderColor",
            resolvedBorder.red,
            resolvedBorder.green,
            resolvedBorder.blue,
            resolvedBorder.alpha,
          )
          shader.setFloatUniform("borderWidth", borderWidthPx * inputScale)
        } else {
          shader.setFloatUniform("borderColor", 0f, 0f, 0f, 0f)
          shader.setFloatUniform("borderWidth", 0f)
        }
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
        shader.setFloatUniform("innerShade", optics.innerShade)
        shader.setFloatUniform("topReflectionStrength", optics.topReflectionStrength.coerceIn(0f, 1.5f))
        shader.setFloatUniform("radialBend", if (optics.radialBend) 1f else 0f)
        shader.setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("touchOrigin", touchOrigin.x, touchOrigin.y)
        shader.setFloatUniform("glowProgress", glowProgress.coerceIn(0f, 3f))
        shader.setFloatUniform("glowRadius", glowRadius.coerceIn(0.25f, 6f))
        shader.setFloatUniform("glowOrigin", glowOrigin.x, glowOrigin.y)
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
        if (droplet.isActive) {
          shader.setFloatUniform("bodyOffsetX", droplet.bodyOffsetX * inputScale)
          shader.setFloatUniform("bodyHalfWidth", droplet.bodyHalfWidth * inputScale)
          shader.setFloatUniform(
            "droplet",
            droplet.dropletX * inputScale,
            droplet.dropletRadius * inputScale,
            droplet.bridgeK * inputScale,
          )
        } else {
          shader.setFloatUniform("bodyOffsetX", 0f)
          shader.setFloatUniform("bodyHalfWidth", 0f)
          shader.setFloatUniform("droplet", 0f, 0f, 0f)
        }

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurEffect = buildBlurStage(blurRadiusPx, contentWidthPx, contentHeightPx)
        val finalEffect = if (blurEffect != null) {
          AndroidRenderEffect.createChainEffect(agslEffect, blurEffect)
        } else {
          agslEffect
        }
        finalEffect.asComposeRenderEffect()
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun obtainSharedStretchShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    (sharedStretchShader as? RuntimeShader)?.let { return it }
    return synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedStretchShader as? RuntimeShader)?.let { return@synchronized it }
      runCatching {
        RuntimeShader(LiuliShaders.LIULI_STRETCH_POPUP_AGSL).also { sharedStretchShader = it }
      }.onFailure {
        agslCompileFailed = true
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildStretchPopupEffect(
    contentWidthPx: Float,
    contentHeightPx: Float,
    resolutionWidthPx: Float,
    resolutionHeightPx: Float,
    layerOffsetPx: Float,
    blurRadiusPx: Float,
    triggerCx: Float,
    triggerCy: Float,
    triggerHx: Float,
    triggerHy: Float,
    triggerRadius: Float,
    panelCx: Float,
    panelCy: Float,
    panelHx: Float,
    panelHy: Float,
    panelRadius: Float,
    neckSoftness: Float,
    neckWidth: Float,
    panelActive: Float,
    cardMix: Float,
    isDark: Boolean,
    shadowStrength: Float,
    pressGlow: Float,
    inputScale: Float,
  ): RenderEffect? {
    val shader = obtainSharedStretchShader() ?: return null
    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
        shader.setFloatUniform("resolution", resolutionWidthPx, resolutionHeightPx)
        shader.setFloatUniform("layerOffset", layerOffsetPx, layerOffsetPx)
        shader.setFloatUniform(
          "triggerRect",
          triggerCx * inputScale,
          triggerCy * inputScale,
          triggerHx * inputScale,
          triggerHy * inputScale,
        )
        shader.setFloatUniform("triggerRadius", triggerRadius * inputScale)
        shader.setFloatUniform(
          "panelRect",
          panelCx * inputScale,
          panelCy * inputScale,
          panelHx * inputScale,
          panelHy * inputScale,
        )
        shader.setFloatUniform("panelRadius", panelRadius * inputScale)
        shader.setFloatUniform("neckSoftness", neckSoftness * inputScale)
        shader.setFloatUniform("neckWidth", neckWidth * inputScale)
        shader.setFloatUniform("panelActive", panelActive.coerceIn(0f, 2f))
        shader.setFloatUniform("cardMix", cardMix.coerceIn(0f, 1f))
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("shadowStrength", shadowStrength.coerceIn(0f, 1f))
        shader.setFloatUniform("pressGlow", pressGlow.coerceIn(0f, 1f))

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurEffect = buildBlurStage(blurRadiusPx, contentWidthPx, contentHeightPx)
        val finalEffect = if (blurEffect != null) {
          AndroidRenderEffect.createChainEffect(agslEffect, blurEffect)
        } else {
          agslEffect
        }
        finalEffect.asComposeRenderEffect()
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun obtainSharedSearchShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    (sharedSearchShader as? RuntimeShader)?.let { return it }
    return synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedSearchShader as? RuntimeShader)?.let { return@synchronized it }
      runCatching {
        RuntimeShader(LiuliShaders.LIULI_SEARCH_GLASS_AGSL).also { sharedSearchShader = it }
      }.onFailure {
        agslCompileFailed = true
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildSearchGlassEffect(
    contentWidthPx: Float,
    contentHeightPx: Float,
    layerOffsetX: Float,
    layerOffsetY: Float,
    blurRadiusPx: Float,
    bodyCx: Float,
    bodyCy: Float,
    bodyHx: Float,
    bodyHy: Float,
    bodyRadius: Float,
    restHeightPx: Float,
    droplets: List<LiuliSearchDropletRender>,
    tintAlpha: Float,
    tintColor: Color = Color.Unspecified,
    isDark: Boolean,
    inputScale: Float,
  ): RenderEffect? {
    val shader = obtainSharedSearchShader() ?: return null
    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
        shader.setFloatUniform("layerOffset", layerOffsetX * inputScale, layerOffsetY * inputScale)
        shader.setFloatUniform(
          "bodyRect",
          bodyCx * inputScale,
          bodyCy * inputScale,
          bodyHx * inputScale,
          bodyHy * inputScale,
        )
        shader.setFloatUniform("bodyRadius", bodyRadius * inputScale)
        shader.setFloatUniform("restHeight", restHeightPx * inputScale)

        val count = droplets.size.coerceAtMost(4)
        shader.setIntUniform("dropCount", count)
        for (i in 0 until 4) {
          val d = droplets.getOrNull(i)
          val name = "drop$i"
          if (d != null) {
            shader.setFloatUniform(
              name,
              d.cx * inputScale,
              d.cy * inputScale,
              d.radius * inputScale,
              d.softness * inputScale,
            )
          } else {
            shader.setFloatUniform(name, 99999f, 99999f, 0f, 0f)
          }
        }
        shader.setFloatUniform("tintAlpha", tintAlpha.coerceIn(0f, 1f))
        if (tintColor != Color.Unspecified) {
          shader.setFloatUniform("tintColor", tintColor.red, tintColor.green, tintColor.blue, 1f)
        } else {
          shader.setFloatUniform("tintColor", 0f, 0f, 0f, 0f)
        }
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurEffect = buildBlurStage(blurRadiusPx, contentWidthPx, contentHeightPx)
        val finalEffect = if (blurEffect != null) {
          AndroidRenderEffect.createChainEffect(agslEffect, blurEffect)
        } else {
          agslEffect
        }
        finalEffect.asComposeRenderEffect()
      }.getOrNull()
    }
  }
}

package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant

internal object AndroidLiuliRenderEffectFactory {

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

  @Volatile
  private var sharedSweepShader: Any? = null

  @Volatile
  private var sharedTabsLensShader: Any? = null

  @Volatile
  private var sharedBadgeGlassShader: Any? = null

  @Volatile
  private var sharedCheckboxCapShader: Any? = null

  private const val KAWASE_THRESHOLD_PX = 42f

  @RequiresApi(Build.VERSION_CODES.S)
  fun createBlurRenderEffect(radiusPx: Float): AndroidRenderEffect? {
    if (radiusPx <= 0.5f) return null
    return runCatching {
      AndroidRenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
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
      }.onFailure { agslCompileFailed = true }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun obtainSharedKawaseShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    (sharedKawaseShader as? RuntimeShader)?.let { return it }
    return synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedKawaseShader as? RuntimeShader)?.let { return@synchronized it }
      runCatching {
        RuntimeShader(LiuliShaders.LIULI_KAWASE_AGSL).also { sharedKawaseShader = it }
      }.onFailure { agslCompileFailed = true }.getOrNull()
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
      return AndroidRenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
    }
    val kawase = obtainSharedKawaseShader()
      ?: return AndroidRenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
    val baseR = (blurRadiusPx * 0.45f).coerceAtMost(28f)
    var chain: AndroidRenderEffect = AndroidRenderEffect.createBlurEffect(baseR, baseR, Shader.TileMode.CLAMP)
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
    return runCatching { RuntimeShader(LiuliShaders.LIULI_TINTED_GLASS_AGSL) }
      .onFailure { agslCompileFailed = true }
      .getOrNull()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createControlLensShader(): RuntimeShader? {
    if (agslCompileFailed) return null
    return runCatching { RuntimeShader(LiuliShaders.LIULI_CONTROL_LENS_AGSL) }
      .onFailure { agslCompileFailed = true }
      .getOrNull()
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
  ): AndroidRenderEffect? {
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
        shader.setFloatUniform("refractionStrength", if (performanceMode.allowRefraction) refractionStrength else 0f)
        shader.setFloatUniform("magnify", optics.magnify.coerceIn(0f, 0.25f))
        shader.setFloatUniform("dispersion", optics.dispersion)
        shader.setIntUniform("dispersionMode", dispersionMode)
        shader.setFloatUniform("saturation", optics.saturation)
        shader.setFloatUniform("tintColor", resolvedTint.red, resolvedTint.green, resolvedTint.blue, resolvedTint.alpha)
        if (resolvedBorder != Color.Unspecified && resolvedBorder.alpha > 0.005f) {
          shader.setFloatUniform("borderColor", resolvedBorder.red, resolvedBorder.green, resolvedBorder.blue, resolvedBorder.alpha)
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
        shader.setFloatUniform("mirrorStrength", if (performanceMode.allowMirror) optics.mirrorStrength else 0f)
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
          shader.setFloatUniform("droplet", droplet.dropletX * inputScale, droplet.dropletRadius * inputScale, droplet.bridgeK * inputScale)
        } else {
          shader.setFloatUniform("bodyOffsetX", 0f)
          shader.setFloatUniform("bodyHalfWidth", 0f)
          shader.setFloatUniform("droplet", 0f, 0f, 0f)
        }

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurEffect = buildBlurStage(blurRadiusPx, contentWidthPx, contentHeightPx)
        if (blurEffect != null) AndroidRenderEffect.createChainEffect(agslEffect, blurEffect) else agslEffect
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
    g: LiuliStretchGlassState,
    isDark: Boolean,
    inputScale: Float,
  ): AndroidRenderEffect? {
    val shader = (sharedStretchShader as? RuntimeShader) ?: synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedStretchShader as? RuntimeShader) ?: runCatching {
        RuntimeShader(LiuliShaders.LIULI_STRETCH_POPUP_AGSL).also { sharedStretchShader = it }
      }.onFailure { agslCompileFailed = true }.getOrNull()
    } ?: return null

    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
        shader.setFloatUniform("resolution", resolutionWidthPx, resolutionHeightPx)
        shader.setFloatUniform("layerOffset", layerOffsetPx, layerOffsetPx)
        shader.setFloatUniform("triggerRect", g.triggerCx * inputScale, g.triggerCy * inputScale, g.triggerHx * inputScale, g.triggerHy * inputScale)
        shader.setFloatUniform("triggerRadius", g.triggerRadius * inputScale)
        shader.setFloatUniform("panelRect", g.panelCx * inputScale, g.panelCy * inputScale, g.panelHx * inputScale, g.panelHy * inputScale)
        shader.setFloatUniform("panelRadius", g.panelRadius * inputScale)
        shader.setFloatUniform("neckSoftness", g.neckSoftness * inputScale)
        shader.setFloatUniform("neckWidth", g.neckWidth * inputScale)
        shader.setFloatUniform("panelActive", g.panelActive.coerceIn(0f, 2f))
        shader.setFloatUniform("cardMix", g.cardMix.coerceIn(0f, 1f))
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("shadowStrength", g.shadowStrength.coerceIn(0f, 1f))
        shader.setFloatUniform("pressGlow", g.pressGlow.coerceIn(0f, 1f))

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurEffect = buildBlurStage(blurRadiusPx, contentWidthPx, contentHeightPx)
        if (blurEffect != null) AndroidRenderEffect.createChainEffect(agslEffect, blurEffect) else agslEffect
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
    g: LiuliSearchGlassState,
    isDark: Boolean,
    inputScale: Float,
  ): AndroidRenderEffect? {
    val shader = (sharedSearchShader as? RuntimeShader) ?: synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedSearchShader as? RuntimeShader) ?: runCatching {
        RuntimeShader(LiuliShaders.LIULI_SEARCH_GLASS_AGSL).also { sharedSearchShader = it }
      }.onFailure { agslCompileFailed = true }.getOrNull()
    } ?: return null

    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("contentSize", contentWidthPx, contentHeightPx)
        shader.setFloatUniform("layerOffset", layerOffsetX * inputScale, layerOffsetY * inputScale)
        shader.setFloatUniform("bodyRect", g.bodyCx * inputScale, g.bodyCy * inputScale, g.bodyHx * inputScale, g.bodyHy * inputScale)
        shader.setFloatUniform("bodyRadius", g.bodyRadius * inputScale)
        shader.setFloatUniform("restHeight", g.restHeightPx * inputScale)
        val count = g.droplets.size.coerceAtMost(4)
        shader.setIntUniform("dropCount", count)
        for (i in 0 until 4) {
          val d = g.droplets.getOrNull(i)
          val name = "drop$i"
          if (d != null) {
            shader.setFloatUniform(name, d.cx * inputScale, d.cy * inputScale, d.radius * inputScale, d.softness * inputScale)
          } else {
            shader.setFloatUniform(name, 99999f, 99999f, 0f, 0f)
          }
        }
        shader.setFloatUniform("tintAlpha", g.tintAlpha.coerceIn(0f, 1f))
        if (g.tintColor != Color.Unspecified) {
          shader.setFloatUniform("tintColor", g.tintColor.red, g.tintColor.green, g.tintColor.blue, 1f)
        } else {
          shader.setFloatUniform("tintColor", 0f, 0f, 0f, 0f)
        }
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)

        val agslEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
        val blurEffect = buildBlurStage(blurRadiusPx, contentWidthPx, contentHeightPx)
        if (blurEffect != null) AndroidRenderEffect.createChainEffect(agslEffect, blurEffect) else agslEffect
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildSweepEffect(params: LiuliSweepShaderParams): AndroidRenderEffect? {
    if (params.widthPx < 4f || params.heightPx < 4f) return null
    if (params.paletteOklab.size < 21 || params.aheadOklab.size < 3 || params.behindOklab.size < 3 || params.rimLumps.size < 21) {
      return null
    }
    val shader = (sharedSweepShader as? RuntimeShader) ?: synchronized(lock) {
      (sharedSweepShader as? RuntimeShader) ?: runCatching {
        RuntimeShader(LiuliSweepWaveShaderSource.LIULI_SWEEP_WAVE_AGSL).also { sharedSweepShader = it }
      }.getOrNull()
    } ?: return null

    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("uSizePx", params.widthPx, params.heightPx)
        shader.setFloatUniform("uSizePt", params.widthPt.coerceAtLeast(1f), params.heightPt.coerceAtLeast(1f))
        shader.setFloatUniform("uFlip", if (params.flipX) 1f else 0f, if (params.flipY) 1f else 0f)
        shader.setFloatUniform("uFront0", params.ox, params.oy, params.spine, params.radius)
        shader.setFloatUniform("uFront1", params.squash, params.time, params.energy, params.swell)
        shader.setFloatUniform("uFront2", params.gravity, params.glow, params.clearRadius, params.rim)
        shader.setFloatUniform("uFront3", params.tilt, if (params.isRing) 1f else 0f, params.hold, params.hairClearRadius)
        shader.setFloatUniform("uLens", params.amplitude, params.lensWidth, params.aberration, params.blur)
        shader.setFloatUniform("uBlur", params.blurAhead, params.blurBehind, params.lead, params.tail)
        shader.setFloatUniform("uBand", params.strength, params.rimWidth, params.rimSoftness, params.cornerRadius)
        shader.setFloatUniform("uRim", params.rimUnevenness, params.rimPulse, params.hairlineWidth, params.hairlineOpacity)
        shader.setFloatUniform("uFlags", params.hairlineWhite, if (params.isLightSurface) 1f else 0f)
        val p = params.paletteOklab
        shader.setFloatUniform("uPal0", p[0], p[1], p[2])
        shader.setFloatUniform("uPal1", p[3], p[4], p[5])
        shader.setFloatUniform("uPal2", p[6], p[7], p[8])
        shader.setFloatUniform("uPal3", p[9], p[10], p[11])
        shader.setFloatUniform("uPal4", p[12], p[13], p[14])
        shader.setFloatUniform("uPal5", p[15], p[16], p[17])
        shader.setFloatUniform("uPal6", p[18], p[19], p[20])
        shader.setFloatUniform("uAhead", params.aheadOklab[0], params.aheadOklab[1], params.aheadOklab[2])
        shader.setFloatUniform("uBehind", params.behindOklab[0], params.behindOklab[1], params.behindOklab[2])
        val l = params.rimLumps
        shader.setFloatUniform("uLump0", l[0], l[1], l[2])
        shader.setFloatUniform("uLump1", l[3], l[4], l[5])
        shader.setFloatUniform("uLump2", l[6], l[7], l[8])
        shader.setFloatUniform("uLump3", l[9], l[10], l[11])
        shader.setFloatUniform("uLump4", l[12], l[13], l[14])
        shader.setFloatUniform("uLump5", l[15], l[16], l[17])
        shader.setFloatUniform("uLump6", l[18], l[19], l[20])
        AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildTabsLensEffect(
    widthPx: Float,
    heightPx: Float,
    lensCenterX: Float,
    lensCenterY: Float,
    lensHalfWidth: Float,
    lensHalfHeight: Float,
    lensRadius: Float,
    pressProgress: Float,
    strength: Float,
    highlightColor: Color,
    isDark: Boolean,
    landingGlow: Float,
    magnify: Float,
    transparentLens: Boolean,
    bendScale: Float,
    shadowScale: Float,
  ): AndroidRenderEffect? {
    val shader = (sharedTabsLensShader as? RuntimeShader) ?: synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedTabsLensShader as? RuntimeShader) ?: runCatching {
        RuntimeShader(LiuliShaders.LIULI_TABS_LENS_AGSL).also { sharedTabsLensShader = it }
      }.onFailure { agslCompileFailed = true }.getOrNull()
    } ?: return null

    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("resolution", widthPx, heightPx)
        shader.setFloatUniform("lensCenter", lensCenterX, lensCenterY)
        shader.setFloatUniform("lensHalfSize", lensHalfWidth, lensHalfHeight)
        shader.setFloatUniform("lensRadius", lensRadius)
        shader.setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("strength", strength.coerceIn(0f, 1f))
        shader.setFloatUniform(
          "highlightColor",
          highlightColor.red,
          highlightColor.green,
          highlightColor.blue,
          highlightColor.alpha,
        )
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("landingGlow", landingGlow.coerceIn(0f, 1f))
        shader.setFloatUniform("magnify", magnify.coerceIn(0f, 0.25f))
        shader.setFloatUniform("transparentLens", if (transparentLens) 1f else 0f)
        shader.setFloatUniform("bendScale", bendScale.coerceIn(0f, 1.5f))
        shader.setFloatUniform("shadowScale", shadowScale.coerceIn(0f, 1.5f))
        AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildBadgeGlassEffect(
    widthPx: Float,
    heightPx: Float,
    badgeCenterX: Float,
    badgeCenterY: Float,
    badgeHalfWidth: Float,
    badgeHalfHeight: Float,
    isDark: Boolean,
  ): AndroidRenderEffect? {
    val shader = (sharedBadgeGlassShader as? RuntimeShader) ?: synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedBadgeGlassShader as? RuntimeShader) ?: runCatching {
        RuntimeShader(LiuliShaders.LIULI_BADGE_GLASS_AGSL).also { sharedBadgeGlassShader = it }
      }.onFailure { agslCompileFailed = true }.getOrNull()
    } ?: return null

    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("resolution", widthPx, heightPx)
        shader.setFloatUniform("badgeCenter", badgeCenterX, badgeCenterY)
        shader.setFloatUniform("badgeHalfSize", badgeHalfWidth, badgeHalfHeight)
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
      }.getOrNull()
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun buildCheckboxCapEffect(
    widthPx: Float,
    heightPx: Float,
    capCenterX: Float,
    capCenterY: Float,
    capHalf: Float,
    capRadius: Float,
    pressProgress: Float,
    isDark: Boolean,
  ): AndroidRenderEffect? {
    val shader = (sharedCheckboxCapShader as? RuntimeShader) ?: synchronized(lock) {
      if (agslCompileFailed) return@synchronized null
      (sharedCheckboxCapShader as? RuntimeShader) ?: runCatching {
        RuntimeShader(LiuliShaders.LIULI_CHECKBOX_CAP_AGSL).also { sharedCheckboxCapShader = it }
      }.onFailure { agslCompileFailed = true }.getOrNull()
    } ?: return null

    return synchronized(lock) {
      runCatching {
        shader.setFloatUniform("resolution", widthPx, heightPx)
        shader.setFloatUniform("capCenter", capCenterX, capCenterY)
        shader.setFloatUniform("capHalf", capHalf)
        shader.setFloatUniform("capRadius", capRadius)
        shader.setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
        shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
        AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
      }.getOrNull()
    }
  }
}

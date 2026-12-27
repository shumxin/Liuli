package io.github.shumxin.liuli.core.optics

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropOffsetTracker
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.RetainLiuliBackdrop
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

actual val liuliShaderCompileFailed: Boolean
  get() = OhosSkslRegistry.compileFailed

actual fun liuliSupportsRealtimeShaders(): Boolean =
  OhosSkslRegistry.surfaceEffect != null && !OhosSkslRegistry.compileFailed

actual fun Modifier.liuliSurface(
  shape: ContinuousRoundedCornerShape,
  style: LiuliStyle,
  backdrop: LiuliBackdropState?,
  interactiveState: LiuliInteractiveState?,
  neighbors: List<LiuliNeighbor>,
  cohesionRadiusPx: Float,
  droplet: LiuliDropletGeometry,
  dropletProvider: ((Size) -> LiuliDropletGeometry)?,
  performanceMode: LiuliPerformanceMode?,
  accessibility: LiuliAccessibility?,
): Modifier = composed {
  if (LocalLiuliSuppressSurfaceGlass.current) {
    return@composed this
  }
  val resolvedBackdrop = backdrop ?: LocalLiuliBackdropState.current
  val resolvedPerf = performanceMode ?: LocalLiuliPerformanceMode.current
  val resolvedA11y = accessibility ?: LocalLiuliAccessibility.current
  val isDark = style.resolveDarkTone(LocalLiuliIsDark.current ?: isSystemInDarkTheme())
  val insideGlass = LocalInsideLiuli.current

  val effectiveTier = if (insideGlass) {
    LiuliRenderTier.ScrimFallback
  } else {
    LiuliCapabilities.resolveTier(
      sdkInt = 35,
      hardwareAccelerated = true,
      performanceMode = resolvedPerf,
      accessibility = resolvedA11y,
      shaderCompileFailed = OhosSkslRegistry.compileFailed,
    )
  }

  val needsBackdrop = resolvedBackdrop != null &&
    !style.isTintedMaterial &&
    effectiveTier != LiuliRenderTier.ScrimFallback
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then OhosLiuliSurfaceElement(
    shape = shape,
    style = style,
    backdrop = resolvedBackdrop,
    tier = effectiveTier,
    isDark = isDark,
    insideGlass = insideGlass,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionRadiusPx,
    droplet = droplet,
    dropletProvider = dropletProvider,
  )
}

private data class OhosLiuliSurfaceElement(
  val shape: ContinuousRoundedCornerShape,
  val style: LiuliStyle,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val insideGlass: Boolean,
  val performanceMode: LiuliPerformanceMode,
  val accessibility: LiuliAccessibility,
  val interactiveState: LiuliInteractiveState?,
  val neighbors: List<LiuliNeighbor>,
  val cohesionRadiusPx: Float,
  val droplet: LiuliDropletGeometry,
  val dropletProvider: ((Size) -> LiuliDropletGeometry)?,
) : ModifierNodeElement<OhosLiuliSurfaceNode>() {
  override fun create(): OhosLiuliSurfaceNode = OhosLiuliSurfaceNode(this)
  override fun update(node: OhosLiuliSurfaceNode) = node.updateParams(this)
  override fun InspectorInfo.inspectableProperties() {
    name = "liuliSurface"
    properties["tier"] = tier
    properties["variant"] = style.variant
  }
}

private data class OhosClearShaderKey(
  val widthPx: Int,
  val heightPx: Int,
  val padPx: Int,
  val radiusPx: Int,
  val blurBucket: Int,
  val bandPx: Int,
  val exceedsVast: Boolean,
  val style: LiuliStyle,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
  val accessibility: LiuliAccessibility,
  val pressBucket: Int,
  val touchXBucket: Int,
  val touchYBucket: Int,
  val glowBucket: Int,
  val glowRadiusBucket: Int,
  val glowXBucket: Int,
  val glowYBucket: Int,
  val neighbors: List<LiuliNeighbor>,
  val cohesionBucket: Int,
  val droplet: LiuliDropletGeometry,
  val clipToG2Shape: Boolean,
)

private data class OhosStandaloneShaderKey(
  val widthPx: Int,
  val heightPx: Int,
  val radiusPx: Int,
  val style: LiuliStyle,
  val isDark: Boolean,
  val accessibility: LiuliAccessibility,
  val pressBucket: Int,
  val touchXBucket: Int,
  val touchYBucket: Int,
  val glowBucket: Int,
  val glowRadiusBucket: Int,
  val glowXBucket: Int,
  val glowYBucket: Int,
  val droplet: LiuliDropletGeometry,
  val clipToG2Shape: Boolean,
)

private class OhosLiuliSurfaceNode(
  private var params: OhosLiuliSurfaceElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private val surfaceBox = OhosReusableSurface()
  private val offsetTracker = LiuliBackdropOffsetTracker { invalidateDraw() }
  private var subscribedBackdrop: LiuliBackdropState? = null
  private val contentRedrawnListener: () -> Unit = {
    if (isAttached) invalidateDraw()
  }

  private var cachedClearKey: OhosClearShaderKey? = null
  private var cachedClearContentShader: Shader? = null
  private var cachedClearShader: Shader? = null
  private var cachedClearPaint: Paint? = null

  private var cachedStandaloneKey: OhosStandaloneShaderKey? = null
  private var cachedStandaloneShader: Shader? = null
  private var cachedStandalonePaint: Paint? = null

  private var cachedShadowPaint: Paint? = null
  private var cachedShadowMaskFilter: MaskFilter? = null
  private var cachedShadowBlurBucket: Int = -1

  private var cachedPathSize: Size = Size.Unspecified
  private var cachedPathShape: ContinuousRoundedCornerShape? = null
  private var cachedPathLayoutDir: LayoutDirection? = null
  private var cachedOutline: Outline? = null
  private var cachedPath: Path? = null

  private fun activeBackdrop(): LiuliBackdropState? {
    val b = params.backdrop ?: return null
    if (params.style.isTintedMaterial) return null
    return if (params.tier == LiuliRenderTier.FullAgsl) b else null
  }

  private fun syncBackdropSubscription() {
    val next = activeBackdrop()
    offsetTracker.updateBackdrop(next)
    if (subscribedBackdrop !== next) {
      subscribedBackdrop?.removeContentRedrawnListener(contentRedrawnListener)
      subscribedBackdrop = next
      next?.addContentRedrawnListener(contentRedrawnListener)
    }
  }

  fun updateParams(newParams: OhosLiuliSurfaceElement) {
    params = newParams
    if (isAttached) syncBackdropSubscription()
  }

  override fun onAttach() {
    syncBackdropSubscription()
  }

  override fun onDetach() {
    subscribedBackdrop?.removeContentRedrawnListener(contentRedrawnListener)
    subscribedBackdrop = null
    offsetTracker.detach()
    cachedClearKey = null
    cachedClearContentShader = null
    cachedClearPaint?.takeUnless { it.isClosed }?.shader = null
    cachedClearShader.closeQuietly()
    cachedClearShader = null
    cachedClearPaint.closeQuietly()
    cachedClearPaint = null
    surfaceBox.clear()
    cachedStandaloneKey = null
    cachedStandalonePaint?.takeUnless { it.isClosed }?.shader = null
    cachedStandaloneShader.closeQuietly()
    cachedStandaloneShader = null
    cachedStandalonePaint.closeQuietly()
    cachedStandalonePaint = null
    cachedShadowPaint?.takeUnless { it.isClosed }?.maskFilter = null
    cachedShadowMaskFilter.closeQuietly()
    cachedShadowMaskFilter = null
    cachedShadowPaint.closeQuietly()
    cachedShadowPaint = null
    cachedShadowBlurBucket = -1
    cachedOutline = null
    cachedPath = null
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    offsetTracker.onConsumerPositioned(coordinates)
  }

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) {
      drawContent()
      return
    }
    val radiusPx = params.shape.resolveRadiusPx(size, this)
    val activeDroplet = params.dropletProvider?.invoke(size) ?: params.droplet

    if (!params.insideGlass && params.style.shadowElevation > 0.dp) {
      drawSoftShadowSkia(
        radiusPx = radiusPx,
        elevationPx = params.style.shadowElevation.toPx(),
        isDark = params.isDark,
        pressProgress = params.interactiveState?.pressProgress ?: 0f,
        droplet = activeDroplet,
      )
    }

    val sampleBackdrop = if (params.style.isTintedMaterial) {
      null
    } else {
      params.backdrop?.takeUnless { it.isRecording }
    }
    val sourcePic = sampleBackdrop?.platformBuffer?.picture
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) {
      sampleBackdrop.offsetToConsumer(coords)
    } else {
      null
    }
    if (activeBackdrop() != null) {
      offsetTracker.recordDrawnOffset(relativeOffset)
    }

    val rendered = when {
      params.tier == LiuliRenderTier.FullAgsl &&
        !params.style.isTintedMaterial &&
        sourcePic != null &&
        relativeOffset != null -> {
        drawSkslClearTier(
          sourcePic = sourcePic,
          relativeOffset = relativeOffset,
          radiusPx = radiusPx,
          activeDroplet = activeDroplet,
        )
      }

      params.tier == LiuliRenderTier.FullAgsl -> {
        drawSkslStandaloneTier(radiusPx = radiusPx, activeDroplet = activeDroplet)
      }

      else -> false
    }

    if (!rendered) {
      drawScrimFallback()
    }

    drawContent()
  }

  private fun ContentDrawScope.drawSkslClearTier(
    sourcePic: org.jetbrains.skia.Picture,
    relativeOffset: Offset,
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
  ): Boolean {
    val effect = OhosSkslRegistry.surfaceEffect ?: return false
    val optics = params.style.optics
    val rawBlurPx = optics.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val bandPx = optics.refractionBand.toPx()
    val padPx = ceil(max(blurPx * 0.75f, bandPx * 0.72f) + 4f).coerceIn(10f, 36f)
    val paddedW = size.width + padPx * 2f
    val paddedH = size.height + padPx * 2f
    val exceedsVast = (size.width * size.height) > optics.vastAreaThresholdPx
    val fallbackBg = if (params.isDark) Color(0xFF0A0D14) else Color(0xFFF2F3F7)

    val clipToG2Shape = shouldClipToG2Path(radiusPx, activeDroplet, params.neighbors.isNotEmpty())
    val explicitBorderCol = params.style.borderColor
    val explicitBorderWidthPx = if (explicitBorderCol != Color.Unspecified && explicitBorderCol.alpha > 0.005f) {
      params.style.borderWidth.toPx()
    } else {
      0f
    }

    val press = params.interactiveState?.pressProgress ?: 0f
    val touchOrigin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)
    val glow = params.interactiveState?.glowProgress ?: 0f
    val glowRadius = params.interactiveState?.glowRadius ?: 0.75f
    val glowOrigin = params.interactiveState?.glowOrigin ?: Offset(0.5f, 0.5f)
    val blurBucket = if (blurPx > 0.5f) (blurPx.coerceAtMost(36f) * 4f).roundToInt() else 0

    val clearKey = OhosClearShaderKey(
      widthPx = size.width.roundToInt(),
      heightPx = size.height.roundToInt(),
      padPx = padPx.roundToInt(),
      radiusPx = (radiusPx * 2f).roundToInt(),
      blurBucket = blurBucket,
      bandPx = (bandPx * 2f).roundToInt(),
      exceedsVast = exceedsVast,
      style = params.style,
      isDark = params.isDark,
      performanceMode = params.performanceMode,
      accessibility = params.accessibility,
      pressBucket = (press * 100f).roundToInt(),
      touchXBucket = (touchOrigin.x * 50f).roundToInt(),
      touchYBucket = (touchOrigin.y * 50f).roundToInt(),
      glowBucket = (glow * 100f).roundToInt(),
      glowRadiusBucket = (glowRadius * 40f).roundToInt(),
      glowXBucket = (glowOrigin.x * 50f).roundToInt(),
      glowYBucket = (glowOrigin.y * 50f).roundToInt(),
      neighbors = params.neighbors,
      cohesionBucket = (params.cohesionRadiusPx * 4f).roundToInt(),
      droplet = activeDroplet,
      clipToG2Shape = clipToG2Shape,
    )

    fun populateUniforms(builder: RuntimeShaderBuilder) {
      val dispersionMode = when {
        !params.performanceMode.allowRefraction || optics.dispersion <= 0.01f -> 0
        params.performanceMode.dispersionTaps >= 7 -> 2
        params.performanceMode.dispersionTaps >= 3 -> 1
        else -> 0
      }
      val rimMode = when (params.style.rimStyle) {
        LiuliRimStyle.None -> 0
        LiuliRimStyle.Diagonal -> 1
        LiuliRimStyle.Field -> 2
      }
      val resolvedTint = if (params.style.tintColor == Color.Unspecified) {
        when (params.style.variant) {
          LiuliVariant.Clear -> if (params.isDark) Color(0x0E000000) else Color(0x14FFFFFF)
          LiuliVariant.Control -> if (params.isDark) Color(0x52000000) else Color(0x70FFFFFF)
          LiuliVariant.Regular -> if (params.isDark) Color(0x28000000) else Color(0x40FFFFFF)
        }
      } else {
        params.style.tintColor
      }

      builder.uniform("contentSize", paddedW, paddedH)
      builder.uniform("resolution", size.width, size.height)
      builder.uniform("layerOffset", padPx, padPx)
      builder.uniform("cornerRadius", radiusPx)
      builder.uniform("refractionBand", bandPx)
      builder.uniform(
        "refractionStrength",
        if (params.performanceMode.allowRefraction && !exceedsVast) optics.refractionStrength else 0f,
      )
      builder.uniform("magnify", optics.magnify.coerceIn(0f, 0.25f))
      builder.uniform("dispersion", optics.dispersion)
      builder.uniform("dispersionMode", dispersionMode)
      builder.uniform("saturation", optics.saturation)
      builder.uniform("tintColor", resolvedTint.red, resolvedTint.green, resolvedTint.blue, resolvedTint.alpha)
      if (!clipToG2Shape && explicitBorderWidthPx > 0.05f) {
        builder.uniform("borderColor", explicitBorderCol.red, explicitBorderCol.green, explicitBorderCol.blue, explicitBorderCol.alpha)
        builder.uniform("borderWidth", explicitBorderWidthPx)
      } else {
        builder.uniform("borderColor", 0f, 0f, 0f, 0f)
        builder.uniform("borderWidth", 0f)
      }
      builder.uniform("scrimOpacity", params.style.scrimOpacity)
      builder.uniform("separatesTint", if (params.style.separatesTint) 1f else 0f)
      builder.uniform("isDark", if (params.isDark) 1f else 0f)
      builder.uniform("rimStyle", rimMode)
      builder.uniform("rimIntensity", optics.rimIntensity)
      builder.uniform("fresnelIntensity", optics.fresnelIntensity)
      builder.uniform("mirrorStrength", if (params.performanceMode.allowMirror) optics.mirrorStrength else 0f)
      builder.uniform("causticStrength", optics.causticStrength)
      builder.uniform("innerShade", optics.innerShade)
      builder.uniform("topReflectionStrength", optics.topReflectionStrength.coerceIn(0f, 1.5f))
      builder.uniform("radialBend", if (optics.radialBend) 1f else 0f)
      builder.uniform("pressProgress", press.coerceIn(0f, 1f))
      builder.uniform("touchOrigin", touchOrigin.x, touchOrigin.y)
      builder.uniform("glowProgress", glow.coerceIn(0f, 3f))
      builder.uniform("glowRadius", glowRadius.coerceIn(0.25f, 6f))
      builder.uniform("glowOrigin", glowOrigin.x, glowOrigin.y)
      builder.uniform("highContrast", if (params.accessibility.highContrast) 1f else 0f)

      val count = params.neighbors.size.coerceAtMost(4)
      builder.uniform("neighborCount", count)
      builder.uniform("cohesionK", params.cohesionRadiusPx)
      val radii = FloatArray(4)
      for (i in 0 until 4) {
        val n = params.neighbors.getOrNull(i)
        val name = "neighbor$i"
        if (n != null) {
          builder.uniform(name, n.centerX, n.centerY, n.halfWidth, n.halfHeight)
          radii[i] = n.cornerRadius
        } else {
          builder.uniform(name, 99999f, 99999f, 1f, 1f)
          radii[i] = 0f
        }
      }
      builder.uniform("neighborRadii", radii[0], radii[1], radii[2], radii[3])
      if (activeDroplet.isActive) {
        builder.uniform("bodyOffsetX", activeDroplet.bodyOffsetX)
        builder.uniform("bodyHalfWidth", activeDroplet.bodyHalfWidth)
        builder.uniform("droplet", activeDroplet.dropletX, activeDroplet.dropletRadius, activeDroplet.bridgeK)
      } else {
        builder.uniform("bodyOffsetX", 0f)
        builder.uniform("bodyHalfWidth", 0f)
        builder.uniform("droplet", 0f, 0f, 0f)
      }
    }

    val rasterScale = resolveAdaptiveBackdropRasterScale(
      blurPx = blurPx,
      paddedAreaPx = paddedW * paddedH,
      inputScale = params.performanceMode.inputScale,
    )
    val contentShader = surfaceBox.obtainBackdropCropShader(
      picture = sourcePic,
      relativeOffset = relativeOffset,
      padX = padPx,
      padY = padPx,
      paddedW = paddedW,
      paddedH = paddedH,
      blurRadiusPx = blurPx,
      rasterScale = rasterScale,
      fallbackColor = fallbackBg,
      beforeRerasterize = {
        cachedClearPaint.closeQuietly()
        cachedClearPaint = null
        cachedClearShader.closeQuietly()
        cachedClearShader = null
        cachedClearContentShader = null
      },
    )

    val paint = if (
      cachedClearPaint != null &&
      !cachedClearPaint!!.isClosed &&
      cachedClearShader != null &&
      !cachedClearShader!!.isClosed &&
      cachedClearContentShader === contentShader &&
      cachedClearKey == clearKey
    ) {
      cachedClearPaint!!
    } else {
      val builder = RuntimeShaderBuilder(effect)
      val builtShader = try {
        populateUniforms(builder)
        builder.child("content", contentShader)
        builder.makeShader()
      } finally {
        builder.closeQuietly()
      }
      val freshPaint = Paint().apply {
        isAntiAlias = true
        shader = builtShader
      }
      cachedClearPaint.closeQuietly()
      cachedClearShader.closeQuietly()
      cachedClearPaint = freshPaint
      cachedClearShader = builtShader
      cachedClearContentShader = contentShader
      cachedClearKey = clearKey
      freshPaint
    }

    val drawBlock: DrawScope.() -> Unit = {
      val nc = drawContext.canvas.nativeCanvas
      nc.save()
      nc.translate(-padPx, -padPx)
      nc.drawRect(Rect.makeWH(paddedW, paddedH), paint)
      nc.restore()
    }

    if (clipToG2Shape) {
      val clipPath = obtainClipPath()
      clipPath(clipPath) {
        drawBlock()
        if (explicitBorderWidthPx > 0.1f) {
          drawPath(path = clipPath, color = explicitBorderCol, style = Stroke(width = explicitBorderWidthPx * 2f))
        }
      }
    } else {
      val bleed = (if (activeDroplet.isActive) ceil(activeDroplet.bridgeK * 0.30f + 2f) else 2f).coerceAtMost(padPx)
      clipRect(-bleed, -bleed, size.width + bleed, size.height + bleed) {
        drawBlock()
      }
    }
    return true
  }

  private fun ContentDrawScope.drawSkslStandaloneTier(
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
  ): Boolean {
    val effect = OhosSkslRegistry.tintedEffect ?: return false
    val isDark = params.isDark
    val surfaceBg = if (params.style.surfaceColor != Color.Unspecified) {
      params.style.surfaceColor
    } else if (isDark) Color(0xFF0F1117) else Color(0xFFFFFFFF)

    val tint = params.style.tintColor
    val bodyCol = if (tint != Color.Unspecified && tint.alpha > 0.01f) {
      if (params.style.isTintedMaterial) tint.copy(alpha = tint.alpha.coerceIn(0.85f, 1f))
      else tint.copy(alpha = tint.alpha.coerceIn(0.74f, 0.96f))
    } else if (isDark) Color(0xFF232734).copy(alpha = 0.92f) else Color(0xFFFFFFFF).copy(alpha = 0.92f)

    val borderCol = params.style.borderColor
    val borderWidthPx = if (borderCol != Color.Unspecified && borderCol.alpha > 0.005f) params.style.borderWidth.toPx() else 0f
    val press = params.interactiveState?.pressProgress ?: 0f
    val touchOrigin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)
    val glow = params.interactiveState?.glowProgress ?: 0f
    val glowRadius = params.interactiveState?.glowRadius ?: 1.65f
    val glowOrigin = params.interactiveState?.glowOrigin ?: Offset(0.5f, 0.5f)
    val clipToG2Shape = shouldClipToG2Path(radiusPx, activeDroplet, false)

    val standaloneKey = OhosStandaloneShaderKey(
      widthPx = size.width.roundToInt(),
      heightPx = size.height.roundToInt(),
      radiusPx = (radiusPx * 2f).roundToInt(),
      style = params.style,
      isDark = isDark,
      accessibility = params.accessibility,
      pressBucket = (press * 100f).roundToInt(),
      touchXBucket = (touchOrigin.x * 50f).roundToInt(),
      touchYBucket = (touchOrigin.y * 50f).roundToInt(),
      glowBucket = (glow * 100f).roundToInt(),
      glowRadiusBucket = (glowRadius * 40f).roundToInt(),
      glowXBucket = (glowOrigin.x * 50f).roundToInt(),
      glowYBucket = (glowOrigin.y * 50f).roundToInt(),
      droplet = activeDroplet,
      clipToG2Shape = clipToG2Shape,
    )

    val paint = if (cachedStandalonePaint != null && cachedStandaloneKey == standaloneKey) {
      cachedStandalonePaint!!
    } else {
      val rimMode = when (params.style.rimStyle) {
        LiuliRimStyle.None -> 0
        LiuliRimStyle.Diagonal -> 1
        LiuliRimStyle.Field -> 2
      }
      val optics = params.style.optics
      val builder = RuntimeShaderBuilder(effect)
      val builtShader = try {
        builder.uniform("resolution", size.width, size.height)
        builder.uniform("cornerRadius", radiusPx)
        builder.uniform("bodyColor", bodyCol.red, bodyCol.green, bodyCol.blue, bodyCol.alpha)
        builder.uniform("surfaceColor", surfaceBg.red, surfaceBg.green, surfaceBg.blue, 1f)
        if (!clipToG2Shape && borderWidthPx > 0f) {
          builder.uniform("borderColor", borderCol.red, borderCol.green, borderCol.blue, borderCol.alpha)
          builder.uniform("borderWidth", borderWidthPx)
        } else {
          builder.uniform("borderColor", 0f, 0f, 0f, 0f)
          builder.uniform("borderWidth", 0f)
        }
        builder.uniform("edgeClear", params.style.edgeClear.coerceIn(0f, 1f))
        builder.uniform("isDark", if (isDark) 1f else 0f)
        builder.uniform("rimStyle", rimMode)
        builder.uniform("rimIntensity", optics.rimIntensity)
        builder.uniform("fresnelIntensity", optics.fresnelIntensity)
        builder.uniform("innerShade", optics.innerShade)
        builder.uniform("causticStrength", optics.causticStrength)
        builder.uniform("pressProgress", press.coerceIn(0f, 1f))
        builder.uniform("touchOrigin", touchOrigin.x, touchOrigin.y)
        builder.uniform("glowProgress", glow.coerceIn(0f, 3f))
        builder.uniform("glowRadius", glowRadius.coerceIn(0.25f, 6f))
        builder.uniform("glowOrigin", glowOrigin.x, glowOrigin.y)
        builder.uniform("highContrast", if (params.accessibility.highContrast) 1f else 0f)
        if (activeDroplet.isActive) {
          builder.uniform("bodyOffsetX", activeDroplet.bodyOffsetX)
          builder.uniform("bodyHalfWidth", activeDroplet.bodyHalfWidth)
          builder.uniform("droplet", activeDroplet.dropletX, activeDroplet.dropletRadius, activeDroplet.bridgeK)
        } else {
          builder.uniform("bodyOffsetX", 0f)
          builder.uniform("bodyHalfWidth", 0f)
          builder.uniform("droplet", 0f, 0f, 0f)
        }
        builder.makeShader()
      } finally {
        builder.closeQuietly()
      }

      val freshPaint = Paint().apply {
        isAntiAlias = true
        shader = builtShader
      }
      cachedStandalonePaint.closeQuietly()
      cachedStandaloneShader.closeQuietly()
      cachedStandalonePaint = freshPaint
      cachedStandaloneShader = builtShader
      cachedStandaloneKey = standaloneKey
      freshPaint
    }
    if (clipToG2Shape) {
      val clipPath = obtainClipPath()
      clipPath(clipPath) {
        drawContext.canvas.nativeCanvas.drawRect(Rect.makeWH(size.width, size.height), paint)
        if (borderWidthPx > 0.1f) {
          drawPath(path = clipPath, color = borderCol, style = Stroke(width = borderWidthPx * 2f))
        }
      }
    } else {
      val bleed = if (activeDroplet.isActive) ceil(activeDroplet.bridgeK * 0.30f + 2f) else 2f
      drawContext.canvas.nativeCanvas.drawRect(
        Rect.makeLTRB(-bleed, -bleed, size.width + bleed, size.height + bleed),
        paint,
      )
    }
    return true
  }

  private fun ContentDrawScope.drawSoftShadowSkia(
    radiusPx: Float,
    elevationPx: Float,
    isDark: Boolean,
    pressProgress: Float,
    droplet: LiuliDropletGeometry,
  ) {
    val p = pressProgress.coerceIn(0f, 1f)
    val blurPx = (elevationPx * 1.15f * (0.60f + 0.40f * p)).coerceIn(4f, 32f)
    val blurBucket = (blurPx * 2f).roundToInt()
    val baseAlpha = if (isDark) 0.34f else 0.19f
    val shadowColor = Color.Black.copy(alpha = (baseAlpha * (0.55f + 0.45f * p)).coerceIn(0f, 0.48f))
    val paint = cachedShadowPaint ?: Paint().apply { isAntiAlias = true }.also { cachedShadowPaint = it }
    paint.color = shadowColor.toArgb()
    if (cachedShadowBlurBucket != blurBucket) {
      cachedShadowBlurBucket = blurBucket
      val nextMask = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurPx * 0.55f)
      val oldMask = cachedShadowMaskFilter
      paint.maskFilter = nextMask
      oldMask.closeQuietly()
      cachedShadowMaskFilter = nextMask
    }

    val yOff = elevationPx * 0.48f * (0.50f + 0.50f * p)
    val insetX = (elevationPx * 0.12f).coerceAtMost(size.width * 0.10f)
    val insetTop = (elevationPx * 0.24f).coerceAtMost(size.height * 0.28f)
    val shadowRadius = (radiusPx - insetX * 0.5f).coerceAtLeast(0f)
    val nc = drawContext.canvas.nativeCanvas
    if (droplet.isActive) {
      val cx = size.width * 0.5f
      val bodyLeft = (cx + droplet.bodyOffsetX - droplet.bodyHalfWidth + insetX).coerceAtLeast(0f)
      val bodyRight = (cx + droplet.bodyOffsetX + droplet.bodyHalfWidth - insetX).coerceAtLeast(bodyLeft + 1f)
      nc.drawRRect(RRect.makeLTRB(bodyLeft, yOff + insetTop, bodyRight, size.height + yOff, shadowRadius), paint)
      val dropR = (droplet.dropletRadius - insetX * 0.5f).coerceAtLeast(1f)
      nc.drawCircle(cx + droplet.dropletX, size.height * 0.5f + yOff + insetTop * 0.35f, dropR, paint)
    } else {
      nc.drawRRect(RRect.makeLTRB(insetX, yOff + insetTop, size.width - insetX, size.height + yOff, shadowRadius), paint)
    }
  }

  private fun ContentDrawScope.shouldClipToG2Path(
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
    hasNeighbors: Boolean,
  ): Boolean {
    if (activeDroplet.isActive || hasNeighbors) return false
    if (params.shape.effectiveStyle != LiuliCornerStyle.Continuous) return false
    if (radiusPx <= 0.5f) return false
    val maxR = min(size.width, size.height) * 0.5f
    val isPureCircle = abs(size.width - size.height) <= 0.5f && radiusPx >= maxR - 0.5f
    return !isPureCircle
  }

  private fun DrawScope.obtainOutline(): Outline {
    val existing = cachedOutline
    if (existing != null && cachedPathSize == size && cachedPathShape == params.shape && cachedPathLayoutDir == layoutDirection) {
      return existing
    }
    val outline = params.shape.createOutline(size, layoutDirection, this)
    cachedOutline = outline
    cachedPath = null
    cachedPathSize = size
    cachedPathShape = params.shape
    cachedPathLayoutDir = layoutDirection
    return outline
  }

  private fun DrawScope.obtainClipPath(): Path {
    val existing = cachedPath
    if (existing != null && cachedPathSize == size && cachedPathShape == params.shape && cachedPathLayoutDir == layoutDirection) {
      return existing
    }
    val path = when (val o = obtainOutline()) {
      is Outline.Generic -> o.path
      is Outline.Rectangle -> Path().apply { addRect(o.rect) }
      is Outline.Rounded -> Path().apply { addRoundRect(o.roundRect) }
    }
    cachedPath = path
    return path
  }

  private fun DrawScope.drawScrimFallback() {
    val isDark = params.isDark
    val reduceTransparency = params.accessibility.reduceTransparency
    val baseFill = if (isDark) Color(0xFF1E1E24) else Color(0xFFF8F9FC)
    val fillAlpha = when {
      reduceTransparency -> 0.96f
      params.insideGlass -> if (isDark) 0.16f else 0.22f
      else -> max(0.76f, params.style.scrimOpacity)
    }
    val strokeAlpha = if (params.accessibility.highContrast) 0.48f else if (isDark) 0.26f else 0.65f
    val strokeW = max(1f, 1.dp.toPx())
    val tint = params.style.tintColor
    val sheenBrush = if (!reduceTransparency) {
      Brush.verticalGradient(
        if (isDark) listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.10f))
        else listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.04f)),
      )
    } else {
      null
    }

    val outline = obtainOutline()
    val uniformRr = (outline as? Outline.Rounded)?.roundRect?.takeIf { rr ->
      val tl = rr.topLeftCornerRadius
      tl == rr.topRightCornerRadius && tl == rr.bottomRightCornerRadius && tl == rr.bottomLeftCornerRadius
    }
    if (uniformRr != null) {
      val tl = Offset(uniformRr.left, uniformRr.top)
      val sz = Size(uniformRr.width, uniformRr.height)
      val cr = uniformRr.topLeftCornerRadius
      drawRoundRect(color = baseFill.copy(alpha = fillAlpha), topLeft = tl, size = sz, cornerRadius = cr)
      if (tint != Color.Unspecified && tint.alpha > 0.001f) {
        drawRoundRect(color = tint.copy(alpha = tint.alpha.coerceIn(0f, 0.9f)), topLeft = tl, size = sz, cornerRadius = cr)
      }
      if (sheenBrush != null) {
        drawRoundRect(brush = sheenBrush, topLeft = tl, size = sz, cornerRadius = cr)
      }
      val half = strokeW * 0.5f
      drawRoundRect(
        color = Color.White.copy(alpha = strokeAlpha),
        topLeft = Offset(uniformRr.left + half, uniformRr.top + half),
        size = Size((uniformRr.width - strokeW).coerceAtLeast(0f), (uniformRr.height - strokeW).coerceAtLeast(0f)),
        cornerRadius = CornerRadius((cr.x - half).coerceAtLeast(0f), (cr.y - half).coerceAtLeast(0f)),
        style = Stroke(width = strokeW),
      )
    } else {
      val path = obtainClipPath()
      drawPath(path = path, color = baseFill.copy(alpha = fillAlpha))
      if (tint != Color.Unspecified && tint.alpha > 0.001f) {
        drawPath(path = path, color = tint.copy(alpha = tint.alpha.coerceIn(0f, 0.9f)))
      }
      if (sheenBrush != null) {
        drawPath(path = path, brush = sheenBrush)
      }
      clipPath(path) {
        drawPath(
          path = path,
          color = Color.White.copy(alpha = strokeAlpha),
          style = Stroke(width = strokeW * 2f),
        )
      }
    }
  }
}

actual fun Modifier.liuliSyntheticLens(
  cornerRadiusPx: () -> Float,
  liftProgress: () -> Float,
  isDark: Boolean,
  trackRectPx: (Size) -> FloatArray,
  fillRectPx: (Size) -> FloatArray,
  trackColor: Color,
  fillColor: Color,
  baseSurfaceColor: Color,
  thumbFaceColor: Color,
): Modifier = composed {
  val effect = remember { OhosSkslRegistry.controlLensEffect }
  drawWithContent {
    val lift = liftProgress().coerceIn(0f, 1f)
    val r = cornerRadiusPx()
    if (lift >= 0.01f && effect != null) {
      val tr = trackRectPx(size)
      val fr = fillRectPx(size)
      val builder = RuntimeShaderBuilder(effect)
      val builtShader = try {
        builder.uniform("resolution", size.width, size.height)
        builder.uniform("cornerRadius", r)
        builder.uniform("lift", lift)
        builder.uniform("isDark", if (isDark) 1f else 0f)
        builder.uniform("trackRect", tr[0], tr[1], tr[2], tr[3])
        builder.uniform("fillRect", fr[0], fr[1], fr[2], fr[3])
        builder.uniform("trackColor", trackColor.red, trackColor.green, trackColor.blue, trackColor.alpha)
        builder.uniform("fillColor", fillColor.red, fillColor.green, fillColor.blue, fillColor.alpha)
        builder.uniform("baseSurfaceColor", baseSurfaceColor.red, baseSurfaceColor.green, baseSurfaceColor.blue, baseSurfaceColor.alpha)
        builder.uniform("thumbFaceColor", thumbFaceColor.red, thumbFaceColor.green, thumbFaceColor.blue, thumbFaceColor.alpha)
        builder.makeShader()
      } finally {
        builder.closeQuietly()
      }
      val drawPaint = Paint().apply {
        isAntiAlias = true
        shader = builtShader
      }
      try {
        drawContext.canvas.nativeCanvas.drawRect(Rect.makeWH(size.width, size.height), drawPaint)
      } finally {
        drawPaint.closeQuietly()
        builtShader.closeQuietly()
      }
    } else {
      val alpha = 1f - lift * 0.55f
      drawRoundRect(color = thumbFaceColor.copy(alpha = alpha), cornerRadius = CornerRadius(r, r))
      drawRoundRect(
        color = Color.White.copy(alpha = if (isDark) 0.45f else 0.85f),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = max(1f, 1.dp.toPx())),
      )
    }
    drawContent()
  }
}

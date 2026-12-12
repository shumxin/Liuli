package io.github.shumxin.liquidglass.core.optics

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.shumxin.liquidglass.core.backdrop.GlassBackdropState
import io.github.shumxin.liquidglass.core.backdrop.LocalGlassBackdropState
import io.github.shumxin.liquidglass.core.backdrop.RetainGlassBackdrop
import io.github.shumxin.liquidglass.core.model.GlassAccessibility
import io.github.shumxin.liquidglass.core.model.GlassCapabilities
import io.github.shumxin.liquidglass.core.model.GlassNeighbor
import io.github.shumxin.liquidglass.core.model.GlassPerformanceMode
import io.github.shumxin.liquidglass.core.model.GlassRenderTier
import io.github.shumxin.liquidglass.core.model.GlassRimStyle
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.core.motion.GlassInteractiveState
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Ambient performance policy controlling input scaling, dispersion taps, and refraction. */
val LocalGlassPerformanceMode = compositionLocalOf { GlassPerformanceMode.Balanced }

/** Ambient accessibility overrides propagated across windows and dialogs. */
val LocalGlassAccessibility = compositionLocalOf { GlassAccessibility() }

/**
 * Tracks whether the current composable sits inside an outer glass surface.
 * Prevents costly & visually muddy glass-on-glass nesting automatically.
 */
val LocalInsideGlass = compositionLocalOf { false }

/**
 * Applies the tiered Liquid Glass rendering pipeline to a composable:
 * - **API 33+ (`FullAgsl`)**: Scaled local backdrop capture + hardware blur + cached single-pass fused AGSL.
 * - **API 31-32 (`BlurFallback`)**: Cached hardware `RenderEffect` blur + adaptive specular rim & shadow.
 * - **API 26-30 / ReduceTransparency / Minimal (`ScrimFallback`)**: 4-layer lightweight glass fallback.
 */
fun Modifier.liquidGlass(
  shape: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(20.dp),
  style: GlassStyle = GlassStyle.Regular,
  backdrop: GlassBackdropState? = null,
  interactiveState: GlassInteractiveState? = null,
  neighbors: List<GlassNeighbor> = emptyList(),
  cohesionRadiusPx: Float = 0f,
  performanceMode: GlassPerformanceMode? = null,
  accessibility: GlassAccessibility? = null,
): Modifier = composed {
  val resolvedBackdrop = backdrop ?: LocalGlassBackdropState.current
  val resolvedPerf = performanceMode ?: LocalGlassPerformanceMode.current
  val resolvedA11y = accessibility ?: LocalGlassAccessibility.current
  val isDark = style.resolveDarkTone(isSystemInDarkTheme())
  val insideGlass = LocalInsideGlass.current

  val effectiveTier = if (insideGlass) {
    GlassRenderTier.ScrimFallback
  } else {
    GlassCapabilities.resolveTier(
      sdkInt = Build.VERSION.SDK_INT,
      hardwareAccelerated = true,
      performanceMode = resolvedPerf,
      accessibility = resolvedA11y,
      shaderCompileFailed = GlassRenderEffectFactory.agslCompileFailed,
    )
  }

  // Idle de-isolation: only retain the offscreen backdrop layer when actively sampling it.
  val needsBackdrop = resolvedBackdrop != null && effectiveTier != GlassRenderTier.ScrimFallback
  RetainGlassBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then LiquidGlassElement(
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
  )
}

private data class LiquidGlassElement(
  val shape: ContinuousRoundedCornerShape,
  val style: GlassStyle,
  val backdrop: GlassBackdropState?,
  val tier: GlassRenderTier,
  val isDark: Boolean,
  val insideGlass: Boolean,
  val performanceMode: GlassPerformanceMode,
  val accessibility: GlassAccessibility,
  val interactiveState: GlassInteractiveState?,
  val neighbors: List<GlassNeighbor>,
  val cohesionRadiusPx: Float,
) : ModifierNodeElement<LiquidGlassNode>() {

  override fun create(): LiquidGlassNode = LiquidGlassNode(this)

  override fun update(node: LiquidGlassNode) {
    node.updateParams(this)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liquidGlass"
    properties["tier"] = tier
    properties["variant"] = style.variant
    properties["performanceMode"] = performanceMode
  }
}

private data class AgslEffectCacheKey(
  val scaledW: Int,
  val scaledH: Int,
  val widthPx: Float,
  val heightPx: Float,
  val padPx: Float,
  val radiusPx: Float,
  val blurPx: Float,
  val bandPx: Float,
  val exceedsVast: Boolean,
  val style: GlassStyle,
  val isDark: Boolean,
  val performanceMode: GlassPerformanceMode,
  val accessibility: GlassAccessibility,
  val pressBucket: Int,
  val touchXBucket: Int,
  val touchYBucket: Int,
  val neighbors: List<GlassNeighbor>,
  val cohesionRadiusPx: Float,
)

private data class LayerRecordCacheKey(
  val sourceLayer: GraphicsLayer,
  val offsetX: Int,
  val offsetY: Int,
  val scaledW: Int,
  val scaledH: Int,
  val padPx: Float,
  val scale: Float,
)

private class LiquidGlassNode(
  private var params: LiquidGlassElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private var consumerCoords: LayoutCoordinates? = null
  private var glassLayer: GraphicsLayer? = null

  // Per-node caches: zero JNI uniform calls / RenderEffect rebuilds / Path allocations on scroll!
  private var cachedAgslKey: AgslEffectCacheKey? = null
  private var cachedAgslEffect: RenderEffect? = null
  private var cachedBlurRadiusPx: Float = -1f
  private var cachedBlurEffect: RenderEffect? = null
  private var cachedRecordKey: LayerRecordCacheKey? = null

  private var cachedPathSize: Size = Size.Unspecified
  private var cachedPathShape: ContinuousRoundedCornerShape? = null
  private var cachedPathLayoutDir: LayoutDirection? = null
  private var cachedPath: Path? = null

  private val shadowPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
    style = AndroidPaint.Style.FILL
  }
  private var cachedShadowBlurPx: Float = -1f

  fun updateParams(newParams: LiquidGlassElement) {
    params = newParams
  }

  override fun onAttach() {
    glassLayer = requireGraphicsContext().createGraphicsLayer()
  }

  override fun onDetach() {
    glassLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
    glassLayer = null
    consumerCoords = null
    cachedAgslKey = null
    cachedAgslEffect = null
    cachedBlurEffect = null
    cachedBlurRadiusPx = -1f
    cachedRecordKey = null
    cachedPath = null
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    if (coordinates.isAttached) {
      consumerCoords = coordinates
    }
  }

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) {
      drawContent()
      return
    }

    val radiusPx = params.shape.resolveRadiusPx(size, this)

    // 1. Lightweight single-pass soft outer shadow drawn outside the glass silhouette
    if (!params.insideGlass && params.style.shadowElevation > 0.dp) {
      drawSoftGlassShadow(
        radiusPx = radiusPx,
        elevationPx = params.style.shadowElevation.toPx(),
        isDark = params.isDark,
      )
    }

    // 2. Render glass backdrop according to resolved tier
    val sampleBackdrop = params.backdrop?.takeUnless { it.isRecording }
    val sourceLayer = sampleBackdrop?.graphicsLayer
    val coords = consumerCoords
    val relativeOffset = if (sampleBackdrop != null && coords != null) {
      sampleBackdrop.offsetToConsumer(coords)
    } else {
      null
    }

    val renderedGpuBackdrop = when {
      params.tier == GlassRenderTier.FullAgsl &&
        sourceLayer != null &&
        relativeOffset != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        drawAgslTier(
          sourceLayer = sourceLayer,
          relativeOffset = relativeOffset,
          radiusPx = radiusPx,
        )
      }

      params.tier == GlassRenderTier.BlurFallback &&
        sourceLayer != null &&
        relativeOffset != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        drawBlurFallbackTier(
          sourceLayer = sourceLayer,
          relativeOffset = relativeOffset,
          radiusPx = radiusPx,
        )
      }

      else -> false
    }

    if (!renderedGpuBackdrop) {
      if (cachedAgslEffect != null || cachedBlurEffect != null) {
        glassLayer?.renderEffect = null
        cachedAgslKey = null
        cachedAgslEffect = null
        cachedBlurRadiusPx = -1f
        cachedBlurEffect = null
        cachedRecordKey = null
      }
      drawScrimFallbackTier(radiusPx = radiusPx)
    }

    // 3. Draw foreground content on top of glass
    drawContent()
  }

  private fun ContentDrawScope.drawAgslTier(
    sourceLayer: GraphicsLayer,
    relativeOffset: Offset,
    radiusPx: Float,
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val layer = glassLayer ?: return false

    val scale = params.performanceMode.inputScale.coerceIn(0.4f, 1f)
    val rawBlurPx = params.style.optics.blurRadius.toPx()
    val blurPx = if (params.performanceMode == GlassPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val bandPx = params.style.optics.refractionBand.toPx()
    val padPx = ceil(max(blurPx * 0.75f, bandPx * 0.55f) + 2f).coerceIn(6f, 24f)

    val isIdentityScale = scale >= 0.99f
    val padInt = padPx.toInt()
    val scaledW = if (isIdentityScale) {
      max(2, ceil(size.width).toInt() + padInt * 2)
    } else {
      max(2, ceil((size.width + padPx * 2f) * scale).roundToInt())
    }
    val scaledH = if (isIdentityScale) {
      max(2, ceil(size.height).toInt() + padInt * 2)
    } else {
      max(2, ceil((size.height + padPx * 2f) * scale).roundToInt())
    }
    val exceedsVast = (size.width * size.height) > params.style.optics.vastAreaThresholdPx

    val press = params.interactiveState?.pressProgress ?: 0f
    val touchOrigin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)

    // Quantize dynamic press uniforms slightly so idle/settled frames hit cache 100%
    val effectKey = AgslEffectCacheKey(
      scaledW = scaledW,
      scaledH = scaledH,
      widthPx = size.width,
      heightPx = size.height,
      padPx = if (isIdentityScale) padInt.toFloat() else padPx,
      radiusPx = radiusPx,
      blurPx = blurPx,
      bandPx = bandPx,
      exceedsVast = exceedsVast,
      style = params.style,
      isDark = params.isDark,
      performanceMode = params.performanceMode,
      accessibility = params.accessibility,
      pressBucket = (press * 100f).roundToInt(),
      touchXBucket = (touchOrigin.x * 50f).roundToInt(),
      touchYBucket = (touchOrigin.y * 50f).roundToInt(),
      neighbors = params.neighbors,
      cohesionRadiusPx = params.cohesionRadiusPx,
    )

    if (cachedAgslKey != effectKey || cachedAgslEffect == null) {
      val effectivePad = if (isIdentityScale) padInt.toFloat() else padPx
      val built = GlassRenderEffectFactory.buildLiquidGlassEffect(
        contentWidthPx = scaledW.toFloat(),
        contentHeightPx = scaledH.toFloat(),
        resolutionWidthPx = size.width * scale,
        resolutionHeightPx = size.height * scale,
        layerOffsetPx = effectivePad * scale,
        cornerRadiusPx = radiusPx * scale,
        blurRadiusPx = blurPx * scale,
        refractionBandPx = bandPx * scale,
        refractionStrength = if (exceedsVast) 0f else params.style.optics.refractionStrength,
        style = params.style,
        isDark = params.isDark,
        performanceMode = params.performanceMode,
        accessibility = params.accessibility,
        pressProgress = press,
        touchOrigin = touchOrigin,
        neighbors = params.neighbors,
        cohesionKPx = params.cohesionRadiusPx * scale,
        inputScale = scale,
      ) ?: return false
      cachedAgslKey = effectKey
      cachedAgslEffect = built
      layer.renderEffect = built
    }

    // Re-record glassLayer only when relative offset, size, scale, or sourceLayer changes.
    // Same-window scrolling updates sourceLayer's native RenderNode automatically in HWUI.
    val effectivePad = if (isIdentityScale) padInt.toFloat() else padPx
    val recordKey = LayerRecordCacheKey(
      sourceLayer = sourceLayer,
      offsetX = relativeOffset.x.roundToInt(),
      offsetY = relativeOffset.y.roundToInt(),
      scaledW = scaledW,
      scaledH = scaledH,
      padPx = effectivePad,
      scale = scale,
    )
    if (cachedRecordKey != recordKey) {
      cachedRecordKey = recordKey
      layer.record(size = IntSize(scaledW, scaledH)) {
        if (isIdentityScale) {
          translate(left = -(relativeOffset.x - effectivePad), top = -(relativeOffset.y - effectivePad)) {
            drawLayer(sourceLayer)
          }
        } else {
          scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero) {
            translate(left = -(relativeOffset.x - effectivePad), top = -(relativeOffset.y - effectivePad)) {
              drawLayer(sourceLayer)
            }
          }
        }
      }
    }

    // Clip tightly to visible surface bounds so HWUI/Skia skips shading invisible padding pixels,
    // and use 1:1 topLeft identity positioning to stay on the zero-resample GPU fast path!
    clipRect(0f, 0f, size.width, size.height) {
      if (isIdentityScale) {
        layer.topLeft = IntOffset(-padInt, -padInt)
        drawLayer(layer)
      } else {
        layer.topLeft = IntOffset.Zero
        translate(left = -effectivePad, top = -effectivePad) {
          scale(scaleX = 1f / scale, scaleY = 1f / scale, pivot = Offset.Zero) {
            drawLayer(layer)
          }
        }
      }
    }

    // Zero-clipPath crisp native 1.0x directional specular rim
    if (params.style.rimStyle != GlassRimStyle.None && params.style.optics.rimIntensity > 0.01f) {
      drawNativeSpecularRim(
        radiusPx = radiusPx,
        rimStyle = params.style.rimStyle,
        intensity = params.style.optics.rimIntensity,
        isDark = params.isDark,
        highContrast = params.accessibility.highContrast,
      )
    }
    return true
  }

  private fun ContentDrawScope.drawBlurFallbackTier(
    sourceLayer: GraphicsLayer,
    relativeOffset: Offset,
    radiusPx: Float,
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val layer = glassLayer ?: return false

    val scale = params.performanceMode.inputScale.coerceIn(0.5f, 1f)
    val blurPx = params.style.optics.blurRadius.toPx()
    val scaledBlur = blurPx * scale
    val padPx = ceil(blurPx + 4f).coerceIn(4f, 40f)
    val scaledW = max(2, ceil((size.width + padPx * 2f) * scale).roundToInt())
    val scaledH = max(2, ceil((size.height + padPx * 2f) * scale).roundToInt())

    if (cachedBlurRadiusPx != scaledBlur) {
      cachedBlurRadiusPx = scaledBlur
      cachedBlurEffect = GlassRenderEffectFactory.createBlurRenderEffect(scaledBlur)
      layer.renderEffect = cachedBlurEffect
    }

    val recordKey = LayerRecordCacheKey(
      sourceLayer = sourceLayer,
      offsetX = relativeOffset.x.roundToInt(),
      offsetY = relativeOffset.y.roundToInt(),
      scaledW = scaledW,
      scaledH = scaledH,
      padPx = padPx,
      scale = scale,
    )
    if (cachedRecordKey != recordKey) {
      cachedRecordKey = recordKey
      layer.record(size = IntSize(scaledW, scaledH)) {
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero) {
          translate(left = -(relativeOffset.x - padPx), top = -(relativeOffset.y - padPx)) {
            drawLayer(sourceLayer)
          }
        }
      }
    }

    val clipPath = obtainClipPath()
    clipPath(clipPath) {
      translate(left = -padPx, top = -padPx) {
        scale(scaleX = 1f / scale, scaleY = 1f / scale, pivot = Offset.Zero) {
          drawLayer(layer)
        }
      }
      drawSurfaceOverlaysAndRim(clipPath = clipPath, isOpaqueFallback = false)
    }
    return true
  }

  /**
   * 4-layer lightweight glass fallback (API 26-30 / ReduceTransparency / Nested glass):
   * Neutral translucent fill + top-lit sheen + press feedback + 1px adaptive white hairline.
   */
  private fun ContentDrawScope.drawScrimFallbackTier(
    @Suppress("UNUSED_PARAMETER") radiusPx: Float,
  ) {
    val clipPath = obtainClipPath()
    clipPath(clipPath) {
      drawSurfaceOverlaysAndRim(clipPath = clipPath, isOpaqueFallback = true)
    }
  }

  private fun ContentDrawScope.obtainClipPath(): Path {
    val existing = cachedPath
    if (existing != null &&
      cachedPathSize == size &&
      cachedPathShape == params.shape &&
      cachedPathLayoutDir == layoutDirection
    ) {
      return existing
    }
    val path = buildOutlinePath(params.shape.createOutline(size, layoutDirection, this))
    cachedPath = path
    cachedPathSize = size
    cachedPathShape = params.shape
    cachedPathLayoutDir = layoutDirection
    return path
  }

  private fun DrawScope.drawSurfaceOverlaysAndRim(
    clipPath: Path,
    isOpaqueFallback: Boolean,
  ) {
    val isDark = params.isDark
    val reduceTransparency = params.accessibility.reduceTransparency
    val baseFill = if (isDark) Color(0xFF1E1E24) else Color(0xFFF8F9FC)

    val fillAlpha = when {
      reduceTransparency -> 0.96f
      params.insideGlass -> if (isDark) 0.16f else 0.22f
      isOpaqueFallback -> max(0.76f, params.style.scrimOpacity)
      else -> max(0.14f, params.style.scrimOpacity)
    }
    drawRect(baseFill.copy(alpha = fillAlpha))

    val tint = params.style.tintColor
    if (tint != Color.Unspecified && tint.alpha > 0.001f) {
      drawRect(tint.copy(alpha = (tint.alpha * if (reduceTransparency) 0.35f else 0.75f).coerceIn(0f, 0.9f)))
    }

    if (!reduceTransparency) {
      drawRect(
        brush = Brush.verticalGradient(
          colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.10f))
          } else {
            listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.04f))
          },
        )
      )
    }

    val press = params.interactiveState?.pressProgress ?: 0f
    if (press > 0.01f) {
      val origin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(
            Color.White.copy(alpha = press * (if (isDark) 0.22f else 0.36f)),
            Color.Transparent,
          ),
          center = Offset(origin.x * size.width, origin.y * size.height),
          radius = max(size.width, size.height) * 0.75f,
        )
      )
    }

    val strokeAlpha = when {
      params.accessibility.highContrast -> if (isDark) 0.48f else 0.36f
      reduceTransparency -> if (isDark) 0.18f else 0.14f
      else -> if (isDark) 0.26f else 0.65f
    }
    val strokeWidth = if (params.accessibility.highContrast) 1.5.dp.toPx() else max(1f, 0.75.dp.toPx())
    drawPath(
      path = clipPath,
      brush = Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = strokeAlpha),
          Color.White.copy(alpha = strokeAlpha * 0.30f),
          Color.White.copy(alpha = strokeAlpha * 0.55f),
        )
      ),
      style = Stroke(width = strokeWidth),
    )
  }

  private fun ContentDrawScope.drawSoftGlassShadow(
    radiusPx: Float,
    elevationPx: Float,
    isDark: Boolean,
  ) {
    // Use native RRect (not generic 72-vertex Path) so Skia hits its zero-allocation
    // analytic GrRRectBlurEffect GPU shader instead of allocating offscreen alpha masks!
    val blurPx = (elevationPx * 1.15f).coerceIn(4f, 36f)
    if (cachedShadowBlurPx != blurPx) {
      cachedShadowBlurPx = blurPx
      shadowPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.OUTER)
    }
    val alpha = if (isDark) 0.24f else 0.13f
    shadowPaint.color = Color.Black.copy(alpha = alpha).toArgb()

    val yOff = elevationPx * 0.30f
    drawIntoCanvas { canvas ->
      canvas.nativeCanvas.drawRoundRect(
        0f,
        yOff,
        size.width,
        size.height + yOff,
        radiusPx,
        radiusPx,
        shadowPaint,
      )
    }
  }

  private fun DrawScope.drawNativeSpecularRim(
    radiusPx: Float,
    rimStyle: GlassRimStyle,
    intensity: Float,
    isDark: Boolean,
    highContrast: Boolean,
  ) {
    val boost = if (highContrast) 1.35f else 1.0f
    val peak = ((if (isDark) 0.56f else 0.85f) * intensity * boost).coerceIn(0f, 0.96f)
    val fill = (peak * 0.62f).coerceIn(0f, 0.80f)
    val mid = (peak * 0.14f).coerceIn(0f, 0.35f)
    val strokeWidth = if (highContrast) 1.5.dp.toPx() else max(1.1f, 0.85.dp.toPx())
    val inset = strokeWidth * 0.5f

    val brush = if (rimStyle == GlassRimStyle.Diagonal) {
      Brush.linearGradient(
        colorStops = arrayOf(
          0.00f to Color.White.copy(alpha = peak),
          0.28f to Color.White.copy(alpha = mid),
          0.72f to Color.White.copy(alpha = mid * 0.8f),
          1.00f to Color.White.copy(alpha = fill),
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
      )
    } else {
      Brush.linearGradient(
        colorStops = arrayOf(
          0.00f to Color.White.copy(alpha = peak),
          0.35f to Color.White.copy(alpha = mid),
          0.70f to Color.White.copy(alpha = mid * 0.7f),
          1.00f to Color.White.copy(alpha = fill),
        ),
        start = Offset(size.width * 0.25f, 0f),
        end = Offset(size.width * 0.75f, size.height),
      )
    }

    // Zero clipPath, zero generic Path allocation — pure GPU RRect stroke!
    drawRoundRect(
      brush = brush,
      topLeft = Offset(inset, inset),
      size = Size((size.width - strokeWidth).coerceAtLeast(1f), (size.height - strokeWidth).coerceAtLeast(1f)),
      cornerRadius = CornerRadius((radiusPx - inset).coerceAtLeast(0f)),
      style = Stroke(width = strokeWidth),
      blendMode = if (isDark) BlendMode.Plus else BlendMode.SrcOver,
    )
  }
}

private fun buildOutlinePath(outline: Outline): Path = when (outline) {
  is Outline.Generic -> outline.path
  is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
  is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
}

/**
 * Convenience helper for drawing a zero-backdrop synthetic Control Lens (Switch / Slider thumb).
 * Uses `CONTROL_LENS_AGSL` on API 33+ and falls back to crisp shaded capsule on API 26-32.
 */
fun Modifier.syntheticControlGlassLens(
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
  val shader = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      GlassRenderEffectFactory.createControlLensShader()
    } else {
      null
    }
  }
  val brush = remember(shader) {
    if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ShaderBrush(shader)
    } else {
      null
    }
  }

  drawWithContent {
    val lift = liftProgress().coerceIn(0f, 1f)
    val r = cornerRadiusPx()
    // Fast resting path: avoid touching RuntimeShader/ShaderBrush when thumb is not lifted,
    // eliminating unnecessary native uniform mutations during scroll or sibling recompositions.
    if (lift >= 0.01f && shader != null && brush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val tr = trackRectPx(size)
      val fr = fillRectPx(size)
      shader.setFloatUniform("resolution", size.width, size.height)
      shader.setFloatUniform("cornerRadius", r)
      shader.setFloatUniform("lift", lift)
      shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
      shader.setFloatUniform("trackRect", tr[0], tr[1], tr[2], tr[3])
      shader.setFloatUniform("fillRect", fr[0], fr[1], fr[2], fr[3])
      shader.setFloatUniform("trackColor", trackColor.red, trackColor.green, trackColor.blue, trackColor.alpha)
      shader.setFloatUniform("fillColor", fillColor.red, fillColor.green, fillColor.blue, fillColor.alpha)
      shader.setFloatUniform(
        "baseSurfaceColor",
        baseSurfaceColor.red,
        baseSurfaceColor.green,
        baseSurfaceColor.blue,
        baseSurfaceColor.alpha,
      )
      shader.setFloatUniform(
        "thumbFaceColor",
        thumbFaceColor.red,
        thumbFaceColor.green,
        thumbFaceColor.blue,
        thumbFaceColor.alpha,
      )
      drawRect(brush = brush)
    } else {
      val alpha = 1f - lift * 0.55f
      drawRoundRect(
        color = thumbFaceColor.copy(alpha = alpha),
        cornerRadius = CornerRadius(r, r),
      )
      drawRoundRect(
        color = Color.White.copy(alpha = if (isDark) 0.45f else 0.85f),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = max(1f, 1.dp.toPx())),
      )
    }
    drawContent()
  }
}

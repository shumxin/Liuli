package io.github.shumxin.liuli.core.optics

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedCornerStyle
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
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Ambient performance policy controlling input scaling, dispersion taps, and refraction. */
val LocalLiuliPerformanceMode = compositionLocalOf { LiuliPerformanceMode.Balanced }

/** Ambient accessibility overrides propagated across windows and dialogs. */
val LocalLiuliAccessibility = compositionLocalOf { LiuliAccessibility() }

/**
 * Ambient theme polarity override provided by `LiuliTheme`.
 * When `null`, falls back to [isSystemInDarkTheme].
 */
val LocalLiuliIsDark = compositionLocalOf<Boolean?> { null }

/**
 * Tracks whether the current composable sits inside an outer glass surface.
 * Prevents costly & visually muddy glass-on-glass nesting automatically.
 */
val LocalInsideLiuli = compositionLocalOf { false }

/**
 * Suppresses [Modifier.liuliSurface] background/shadow rendering while keeping children intact.
 * Used by unified metaball popups ([LiuliStretchPopup], [LiuliMorphPopup], [LiuliGrowPopup]) so
 * custom trigger composables render only their foreground label/icon above the shared glass body.
 */
val LocalLiuliSuppressSurfaceGlass = compositionLocalOf { false }

/**
 * Applies the tiered Liquid Glass rendering pipeline to a composable:
 * - **API 33+ (`FullAgsl`)**: Scaled local backdrop capture + hardware blur + cached single-pass fused AGSL.
 * - **API 31-32 (`BlurFallback`)**: Cached hardware `RenderEffect` blur + adaptive specular rim & shadow.
 * - **API 26-30 / ReduceTransparency / Minimal (`ScrimFallback`)**: 4-layer lightweight glass fallback.
 */
fun Modifier.liuliSurface(
  shape: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(20.dp),
  style: LiuliStyle = LiuliStyle.Regular,
  backdrop: LiuliBackdropState? = null,
  interactiveState: LiuliInteractiveState? = null,
  neighbors: List<LiuliNeighbor> = emptyList(),
  cohesionRadiusPx: Float = 0f,
  droplet: LiuliDropletGeometry = LiuliDropletGeometry.None,
  dropletProvider: ((Size) -> LiuliDropletGeometry)? = null,
  performanceMode: LiuliPerformanceMode? = null,
  accessibility: LiuliAccessibility? = null,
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
      sdkInt = Build.VERSION.SDK_INT,
      hardwareAccelerated = true,
      performanceMode = resolvedPerf,
      accessibility = resolvedA11y,
      shaderCompileFailed = LiuliRenderEffectFactory.agslCompileFailed,
    )
  }

  // Idle de-isolation: only retain the offscreen backdrop layer when actively sampling it.
  // Tinted material paints its own sculpted color without reading the backdrop behind it.
  val needsBackdrop = resolvedBackdrop != null &&
    !style.isTintedMaterial &&
    effectiveTier != LiuliRenderTier.ScrimFallback
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then LiuliSurfaceElement(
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

private data class LiuliSurfaceElement(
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
) : ModifierNodeElement<LiuliSurfaceNode>() {

  override fun create(): LiuliSurfaceNode = LiuliSurfaceNode(this)

  override fun update(node: LiuliSurfaceNode) {
    node.updateParams(this)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liuliSurface"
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
  val cohesionRadiusPx: Float,
  val droplet: LiuliDropletGeometry,
  val clipToG2Shape: Boolean,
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

private class LiuliSurfaceNode(
  private var params: LiuliSurfaceElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private var glassLayer: GraphicsLayer? = null
  private val offsetTracker = LiuliBackdropOffsetTracker { invalidateDraw() }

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
  private var cachedOutline: Outline? = null
  private var cachedInsetPath: Path? = null
  private var cachedInsetPathWidth: Float = -1f

  private var standaloneShader: Any? = null
  private var standaloneBrush: ShaderBrush? = null

  private val shadowPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
    style = AndroidPaint.Style.FILL
  }
  private var cachedShadowBlurPx: Float = -1f

  private fun activeBackdrop(): LiuliBackdropState? {
    val backdrop = params.backdrop ?: return null
    if (params.style.isTintedMaterial) return null
    return when {
      params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> backdrop
      params.tier == LiuliRenderTier.BlurFallback && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> backdrop
      else -> null
    }
  }

  fun updateParams(newParams: LiuliSurfaceElement) {
    params = newParams
    if (isAttached) {
      offsetTracker.updateBackdrop(activeBackdrop())
    }
  }

  override fun onAttach() {
    glassLayer = requireGraphicsContext().createGraphicsLayer()
    offsetTracker.updateBackdrop(activeBackdrop())
  }

  override fun onDetach() {
    glassLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
    glassLayer = null
    offsetTracker.detach()
    cachedAgslKey = null
    cachedAgslEffect = null
    cachedBlurEffect = null
    cachedBlurRadiusPx = -1f
    cachedRecordKey = null
    cachedPath = null
    cachedOutline = null
    cachedInsetPath = null
    cachedInsetPathWidth = -1f
    standaloneShader = null
    standaloneBrush = null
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
    // Resolve droplet geometry in the draw phase from live `size` so width animations never lag by 1 frame.
    val activeDroplet = params.dropletProvider?.invoke(size) ?: params.droplet

    // 1. Lightweight single-pass soft outer shadow drawn outside the glass silhouette
    // Dynamically deepens & softens on press (matches liquid-glass glass-layer.tsx)
    if (!params.insideGlass && params.style.shadowElevation > 0.dp) {
      drawSoftLiuliShadow(
        radiusPx = radiusPx,
        elevationPx = params.style.shadowElevation.toPx(),
        isDark = params.isDark,
        pressProgress = params.interactiveState?.pressProgress ?: 0f,
        droplet = activeDroplet,
      )
    }

    // 2. Render glass backdrop according to resolved tier
    val sampleBackdrop = if (params.style.isTintedMaterial) {
      null
    } else {
      params.backdrop?.takeUnless { it.isRecording }
    }
    val sourceLayer = sampleBackdrop?.graphicsLayer
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) {
      sampleBackdrop.offsetToConsumer(coords)
    } else {
      null
    }
    if (activeBackdrop() != null) {
      offsetTracker.recordDrawnOffset(relativeOffset)
    }

    val renderedGpuBackdrop = when {
      params.tier == LiuliRenderTier.FullAgsl &&
        !params.style.isTintedMaterial &&
        sourceLayer != null &&
        relativeOffset != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        drawAgslTier(
          sourceLayer = sourceLayer,
          relativeOffset = relativeOffset,
          radiusPx = radiusPx,
          activeDroplet = activeDroplet,
        )
      }

      params.tier == LiuliRenderTier.FullAgsl &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        drawStandaloneAgslTier(
          radiusPx = radiusPx,
          activeDroplet = activeDroplet,
        )
      }

      params.tier == LiuliRenderTier.BlurFallback &&
        !params.style.isTintedMaterial &&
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
    activeDroplet: LiuliDropletGeometry,
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val layer = glassLayer ?: return false

    val scale = params.performanceMode.inputScale.coerceIn(0.4f, 1f)
    val rawBlurPx = params.style.optics.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val bandPx = params.style.optics.refractionBand.toPx()
    val padPx = ceil(max(blurPx * 0.75f, bandPx * 0.72f) + 2f).coerceIn(8f, 36f)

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
    val glow = params.interactiveState?.glowProgress ?: 0f
    val glowRadius = params.interactiveState?.glowRadius ?: 0.75f
    val glowOrigin = params.interactiveState?.glowOrigin ?: Offset(0.5f, 0.5f)

    val clipToG2Shape = shouldClipAgslToG2Path(
      radiusPx = radiusPx,
      activeDroplet = activeDroplet,
      hasNeighbors = params.neighbors.isNotEmpty(),
    )
    val explicitBorderCol = params.style.borderColor
    val explicitBorderWidthPx = if (explicitBorderCol != Color.Unspecified && explicitBorderCol.alpha > 0.005f) {
      params.style.borderWidth.toPx()
    } else {
      0f
    }

    // Quantize dynamic press & glow uniforms so idle/settled frames hit cache 100%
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
      glowBucket = (glow * 100f).roundToInt(),
      glowRadiusBucket = (glowRadius * 40f).roundToInt(),
      glowXBucket = (glowOrigin.x * 50f).roundToInt(),
      glowYBucket = (glowOrigin.y * 50f).roundToInt(),
      neighbors = params.neighbors,
      cohesionRadiusPx = params.cohesionRadiusPx,
      droplet = activeDroplet,
      clipToG2Shape = clipToG2Shape,
    )

    if (cachedAgslKey != effectKey || cachedAgslEffect == null) {
      val effectivePad = if (isIdentityScale) padInt.toFloat() else padPx
      val built = LiuliRenderEffectFactory.buildLiuliEffect(
        contentWidthPx = scaledW.toFloat(),
        contentHeightPx = scaledH.toFloat(),
        resolutionWidthPx = size.width * scale,
        resolutionHeightPx = size.height * scale,
        layerOffsetPx = effectivePad * scale,
        cornerRadiusPx = radiusPx * scale,
        blurRadiusPx = blurPx * scale,
        refractionBandPx = bandPx * scale,
        refractionStrength = if (exceedsVast) 0f else params.style.optics.refractionStrength,
        borderWidthPx = if (clipToG2Shape) 0f else explicitBorderWidthPx,
        style = params.style,
        isDark = params.isDark,
        performanceMode = params.performanceMode,
        accessibility = params.accessibility,
        pressProgress = press,
        touchOrigin = touchOrigin,
        glowProgress = glow,
        glowRadius = glowRadius,
        glowOrigin = glowOrigin,
        neighbors = params.neighbors,
        cohesionKPx = params.cohesionRadiusPx * scale,
        droplet = activeDroplet,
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

    if (layer.clip) {
      layer.clip = false
    }

    // For regular G2 continuous shapes, clip with the cached Kyant0 cubic Bézier path so the
    // outer glass silhouette matches Compose `.clip(shape)` pixel-for-pixel along the tangent lead-in.
    // For active droplets / gooey cohesion neighbors, keep the safe bleed clipRect so smin bridges never clip.
    if (clipToG2Shape) {
      val clipPath = obtainClipPath()
      clipPath(clipPath) {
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
        if (explicitBorderWidthPx > 0.1f) {
          drawPath(
            path = clipPath,
            color = explicitBorderCol,
            style = Stroke(width = explicitBorderWidthPx * 2f),
          )
        }
      }
    } else {
      val bleed = (if (activeDroplet.isActive) ceil(activeDroplet.bridgeK * 0.30f + 2f) else 2f)
        .coerceAtMost(padInt.toFloat())
      clipRect(-bleed, -bleed, size.width + bleed, size.height + bleed) {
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
    }

    // Inset studio optical rim line is shaded natively inside LIULI_SURFACE_AGSL (zero double stroke)
    return true
  }

  /**
   * Standalone 3D sculpted AGSL glass for API 33+ surfaces without a live backdrop capture
   * (e.g. inline buttons, chips, and FABs inside cards or lists).
   * Zero GraphicsLayer allocation, zero backdrop capture, full 3D bevel depth + inset studio rim.
   */
  private fun ContentDrawScope.drawStandaloneAgslTier(
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val shader = (standaloneShader as? RuntimeShader)
      ?: LiuliRenderEffectFactory.createTintedGlassShader()?.also {
        standaloneShader = it
        standaloneBrush = ShaderBrush(it)
      }
      ?: return false
    val brush = standaloneBrush ?: return false

    val isDark = params.isDark
    val surfaceBg = if (params.style.surfaceColor != Color.Unspecified) {
      params.style.surfaceColor
    } else if (isDark) {
      Color(0xFF0F1117)
    } else {
      Color(0xFFFFFFFF)
    }
    val tint = params.style.tintColor
    val bodyCol = if (tint != Color.Unspecified && tint.alpha > 0.01f) {
      if (params.style.isTintedMaterial) {
        tint.copy(alpha = tint.alpha.coerceIn(0.85f, 1f))
      } else {
        tint.copy(alpha = tint.alpha.coerceIn(0.74f, 0.96f))
      }
    } else if (isDark) {
      Color(0xFF232734).copy(alpha = 0.92f)
    } else {
      Color(0xFFFFFFFF).copy(alpha = 0.92f)
    }
    val borderCol = params.style.borderColor
    val borderWidthPx = if (borderCol != Color.Unspecified && borderCol.alpha > 0.005f) {
      params.style.borderWidth.toPx()
    } else {
      0f
    }

    val rimMode = when (params.style.rimStyle) {
      LiuliRimStyle.None -> 0
      LiuliRimStyle.Diagonal -> 1
      LiuliRimStyle.Field -> 2
    }
    val press = params.interactiveState?.pressProgress ?: 0f
    val touchOrigin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)
    val glow = params.interactiveState?.glowProgress ?: 0f
    val glowRadius = params.interactiveState?.glowRadius ?: 1.65f
    val glowOrigin = params.interactiveState?.glowOrigin ?: Offset(0.5f, 0.5f)
    val optics = params.style.optics

    val clipToG2Shape = shouldClipAgslToG2Path(
      radiusPx = radiusPx,
      activeDroplet = activeDroplet,
      hasNeighbors = false,
    )

    shader.setFloatUniform("resolution", size.width, size.height)
    shader.setFloatUniform("cornerRadius", radiusPx)
    shader.setFloatUniform("bodyColor", bodyCol.red, bodyCol.green, bodyCol.blue, bodyCol.alpha)
    shader.setFloatUniform("surfaceColor", surfaceBg.red, surfaceBg.green, surfaceBg.blue, 1f)
    if (!clipToG2Shape && borderWidthPx > 0f) {
      shader.setFloatUniform("borderColor", borderCol.red, borderCol.green, borderCol.blue, borderCol.alpha)
      shader.setFloatUniform("borderWidth", borderWidthPx)
    } else {
      shader.setFloatUniform("borderColor", 0f, 0f, 0f, 0f)
      shader.setFloatUniform("borderWidth", 0f)
    }
    shader.setFloatUniform("edgeClear", params.style.edgeClear.coerceIn(0f, 1f))
    shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
    shader.setIntUniform("rimStyle", rimMode)
    shader.setFloatUniform("rimIntensity", optics.rimIntensity)
    shader.setFloatUniform("fresnelIntensity", optics.fresnelIntensity)
    shader.setFloatUniform("innerShade", optics.innerShade)
    shader.setFloatUniform("causticStrength", optics.causticStrength)
    shader.setFloatUniform("pressProgress", press.coerceIn(0f, 1f))
    shader.setFloatUniform("touchOrigin", touchOrigin.x, touchOrigin.y)
    shader.setFloatUniform("glowProgress", glow.coerceIn(0f, 3f))
    shader.setFloatUniform("glowRadius", glowRadius.coerceIn(0.25f, 6f))
    shader.setFloatUniform("glowOrigin", glowOrigin.x, glowOrigin.y)
    shader.setFloatUniform("highContrast", if (params.accessibility.highContrast) 1f else 0f)
    val d = activeDroplet
    if (d.isActive) {
      shader.setFloatUniform("bodyOffsetX", d.bodyOffsetX)
      shader.setFloatUniform("bodyHalfWidth", d.bodyHalfWidth)
      shader.setFloatUniform("droplet", d.dropletX, d.dropletRadius, d.bridgeK)
    } else {
      shader.setFloatUniform("bodyOffsetX", 0f)
      shader.setFloatUniform("bodyHalfWidth", 0f)
      shader.setFloatUniform("droplet", 0f, 0f, 0f)
    }

    if (clipToG2Shape) {
      val clipPath = obtainClipPath()
      clipPath(clipPath) {
        drawRect(brush = brush)
        if (borderWidthPx > 0.1f) {
          drawPath(
            path = clipPath,
            color = borderCol,
            style = Stroke(width = borderWidthPx * 2f),
          )
        }
      }
    } else {
      // Add small bleed margin around [0..size] so AA edge fringe and gooey sminPoly bridges never clip flat.
      val bleed = if (d.isActive) ceil(d.bridgeK * 0.30f + 2f) else 2f
      drawRect(
        brush = brush,
        topLeft = Offset(-bleed, -bleed),
        size = Size(size.width + bleed * 2f, size.height + bleed * 2f),
      )
    }
    return true
  }

  private fun ContentDrawScope.shouldClipAgslToG2Path(
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
    hasNeighbors: Boolean,
  ): Boolean {
    if (activeDroplet.isActive || hasNeighbors) return false
    if (params.shape.style != RoundedCornerStyle.Continuous) return false
    if (radiusPx <= 0.5f) return false
    val maxR = min(size.width, size.height) * 0.5f
    val isPureCircle = abs(size.width - size.height) <= 0.5f && radiusPx >= maxR - 0.5f
    return !isPureCircle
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
      cachedBlurEffect = LiuliRenderEffectFactory.createBlurRenderEffect(scaledBlur)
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

    // Confine the blurred backdrop to the glass silhouette. Uniform round rects (the only
    // outline shape on API 31-32 after the low-API circular fallback) get the native
    // hardware-AA `clipToOutline` on the layer itself; anything else keeps the canvas clip.
    val outline = obtainOutline()
    val uniformRoundRect = (outline as? Outline.Rounded)?.roundRect?.takeIf { isUniformRoundRect(it) }
    if (uniformRoundRect != null) {
      layer.clip = true
      layer.setRoundRectOutline(
        topLeft = Offset(padPx * scale, padPx * scale),
        size = Size(size.width * scale, size.height * scale),
        cornerRadius = radiusPx * scale,
      )
      translate(left = -padPx, top = -padPx) {
        scale(scaleX = 1f / scale, scaleY = 1f / scale, pivot = Offset.Zero) {
          drawLayer(layer)
        }
      }
    } else {
      if (layer.clip) {
        layer.clip = false
      }
      val canvasClipPath = obtainClipPath()
      clipPath(canvasClipPath) {
        translate(left = -padPx, top = -padPx) {
          scale(scaleX = 1f / scale, scaleY = 1f / scale, pivot = Offset.Zero) {
            drawLayer(layer)
          }
        }
      }
    }
    drawSurfaceOverlaysAndRim(isOpaqueFallback = false)
    return true
  }

  /**
   * 4-layer lightweight glass fallback (API 26-30 / ReduceTransparency / Nested glass):
   * Neutral translucent fill + top-lit sheen + press feedback + 1px adaptive white hairline.
   * All layers draw through anti-aliased `drawRoundRect` / `drawPath` — no `clipPath` stencil.
   */
  private fun ContentDrawScope.drawScrimFallbackTier(
    @Suppress("UNUSED_PARAMETER") radiusPx: Float,
  ) {
    drawSurfaceOverlaysAndRim(isOpaqueFallback = true)
  }

  private fun DrawScope.obtainOutline(): Outline {
    val existing = cachedOutline
    if (existing != null &&
      cachedPathSize == size &&
      cachedPathShape == params.shape &&
      cachedPathLayoutDir == layoutDirection
    ) {
      return existing
    }
    val outline = params.shape.createOutline(size, layoutDirection, this)
    cachedOutline = outline
    cachedPath = null
    cachedInsetPath = null
    cachedInsetPathWidth = -1f
    cachedPathSize = size
    cachedPathShape = params.shape
    cachedPathLayoutDir = layoutDirection
    return outline
  }

  private fun DrawScope.obtainClipPath(): Path {
    val existing = cachedPath
    if (existing != null &&
      cachedPathSize == size &&
      cachedPathShape == params.shape &&
      cachedPathLayoutDir == layoutDirection
    ) {
      return existing
    }
    val path = buildOutlinePath(obtainOutline())
    cachedPath = path
    return path
  }

  /**
   * Inset round-rect path for per-corner outlines, cached alongside [obtainOutline].
   */
  private fun DrawScope.obtainInsetRoundRectPath(roundRect: RoundRect, halfStrokePx: Float): Path {
    val existing = cachedInsetPath
    if (existing != null &&
      cachedInsetPathWidth == halfStrokePx &&
      cachedPathSize == size &&
      cachedPathShape == params.shape &&
      cachedPathLayoutDir == layoutDirection
    ) {
      return existing
    }
    val inset = RoundRect(
      left = roundRect.left + halfStrokePx,
      top = roundRect.top + halfStrokePx,
      right = roundRect.right - halfStrokePx,
      bottom = roundRect.bottom - halfStrokePx,
      topLeftCornerRadius = CornerRadius(
        (roundRect.topLeftCornerRadius.x - halfStrokePx).coerceAtLeast(0f),
        (roundRect.topLeftCornerRadius.y - halfStrokePx).coerceAtLeast(0f),
      ),
      topRightCornerRadius = CornerRadius(
        (roundRect.topRightCornerRadius.x - halfStrokePx).coerceAtLeast(0f),
        (roundRect.topRightCornerRadius.y - halfStrokePx).coerceAtLeast(0f),
      ),
      bottomRightCornerRadius = CornerRadius(
        (roundRect.bottomRightCornerRadius.x - halfStrokePx).coerceAtLeast(0f),
        (roundRect.bottomRightCornerRadius.y - halfStrokePx).coerceAtLeast(0f),
      ),
      bottomLeftCornerRadius = CornerRadius(
        (roundRect.bottomLeftCornerRadius.x - halfStrokePx).coerceAtLeast(0f),
        (roundRect.bottomLeftCornerRadius.y - halfStrokePx).coerceAtLeast(0f),
      ),
    )
    val path = Path().apply { addRoundRect(inset) }
    cachedInsetPath = path
    cachedInsetPathWidth = halfStrokePx
    return path
  }

  /**
   * Anti-aliased shape fill: uniform round rects take the fast `drawRoundRect` path, per-corner
   * round rects & G2 generic paths go through Skia's `drawPath` (Paint ANTI_ALIAS_FLAG). Never
   * relies on `Canvas.clipPath`, whose 1-bit stencil mask aliases on API < 33.
   */
  private fun DrawScope.fillShapeOutline(color: Color? = null, brush: Brush? = null) {
    when (val outline = obtainOutline()) {
      is Outline.Rounded -> {
        val rr = outline.roundRect
        if (isUniformRoundRect(rr)) {
          val topLeft = Offset(rr.left, rr.top)
          val sizePx = Size(rr.width, rr.height)
          if (brush != null) {
            drawRoundRect(brush = brush, topLeft = topLeft, size = sizePx, cornerRadius = rr.topLeftCornerRadius)
          } else {
            drawRoundRect(color = color!!, topLeft = topLeft, size = sizePx, cornerRadius = rr.topLeftCornerRadius)
          }
        } else {
          if (brush != null) drawPath(path = obtainClipPath(), brush = brush) else drawPath(path = obtainClipPath(), color = color!!)
        }
      }
      is Outline.Rectangle -> {
        val rect = outline.rect
        val topLeft = Offset(rect.left, rect.top)
        val sizePx = Size(rect.width, rect.height)
        if (brush != null) {
          drawRect(brush = brush, topLeft = topLeft, size = sizePx)
        } else {
          drawRect(color = color!!, topLeft = topLeft, size = sizePx)
        }
      }
      is Outline.Generic -> {
        if (brush != null) drawPath(path = outline.path, brush = brush) else drawPath(path = outline.path, color = color!!)
      }
    }
  }

  /**
   * Anti-aliased inset stroke: strokes are inlined by half the stroke width so no outer
   * `clipPath` truncation is needed. G2 generic paths (API 33+ nested glass) cannot be inset
   * cheaply, so they keep the legacy clip + double-width stroke for an identical silhouette.
   */
  private fun DrawScope.strokeShapeOutline(color: Color? = null, brush: Brush? = null, width: Float) {
    val half = width * 0.5f
    when (val outline = obtainOutline()) {
      is Outline.Rounded -> {
        val rr = outline.roundRect
        if (isUniformRoundRect(rr)) {
          val topLeft = Offset(rr.left + half, rr.top + half)
          val sizePx = Size((rr.width - half * 2f).coerceAtLeast(0f), (rr.height - half * 2f).coerceAtLeast(0f))
          val radius = CornerRadius(
            (rr.topLeftCornerRadius.x - half).coerceAtLeast(0f),
            (rr.topLeftCornerRadius.y - half).coerceAtLeast(0f),
          )
          if (brush != null) {
            drawRoundRect(brush = brush, topLeft = topLeft, size = sizePx, cornerRadius = radius, style = Stroke(width))
          } else {
            drawRoundRect(color = color!!, topLeft = topLeft, size = sizePx, cornerRadius = radius, style = Stroke(width))
          }
        } else {
          val insetPath = obtainInsetRoundRectPath(rr, half)
          if (brush != null) {
            drawPath(path = insetPath, brush = brush, style = Stroke(width))
          } else {
            drawPath(path = insetPath, color = color!!, style = Stroke(width))
          }
        }
      }
      is Outline.Rectangle -> {
        val rect = outline.rect
        val topLeft = Offset(rect.left + half, rect.top + half)
        val sizePx = Size((rect.width - half * 2f).coerceAtLeast(0f), (rect.height - half * 2f).coerceAtLeast(0f))
        if (brush != null) {
          drawRect(brush = brush, topLeft = topLeft, size = sizePx, style = Stroke(width))
        } else {
          drawRect(color = color!!, topLeft = topLeft, size = sizePx, style = Stroke(width))
        }
      }
      is Outline.Generic -> {
        val path = outline.path
        clipPath(path) {
          if (brush != null) {
            drawPath(path = path, brush = brush, style = Stroke(width * 2f))
          } else {
            drawPath(path = path, color = color!!, style = Stroke(width * 2f))
          }
        }
      }
    }
  }

  private fun isUniformRoundRect(roundRect: RoundRect): Boolean {
    val tl = roundRect.topLeftCornerRadius
    return tl == roundRect.topRightCornerRadius &&
      tl == roundRect.bottomRightCornerRadius &&
      tl == roundRect.bottomLeftCornerRadius
  }

  private fun DrawScope.drawSurfaceOverlaysAndRim(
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
    fillShapeOutline(color = baseFill.copy(alpha = fillAlpha))

    val tint = params.style.tintColor
    if (tint != Color.Unspecified && tint.alpha > 0.001f) {
      val tintAlpha = if (params.style.isTintedMaterial) {
        tint.alpha.coerceIn(0.85f, 1f)
      } else {
        (tint.alpha * if (reduceTransparency) 0.35f else 0.75f).coerceIn(0f, 0.9f)
      }
      fillShapeOutline(color = tint.copy(alpha = tintAlpha))
    }

    if (!reduceTransparency) {
      fillShapeOutline(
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
      fillShapeOutline(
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

    val explicitBorder = params.style.borderColor
    if (explicitBorder != Color.Unspecified && explicitBorder.alpha > 0.005f) {
      strokeShapeOutline(
        color = explicitBorder,
        width = max(1f, params.style.borderWidth.toPx()),
      )
    } else {
      val strokeAlpha = when {
        params.accessibility.highContrast -> if (isDark) 0.48f else 0.36f
        reduceTransparency -> if (isDark) 0.18f else 0.14f
        else -> if (isDark) 0.26f else 0.65f
      }
      val strokeWidth = if (params.accessibility.highContrast) 1.5.dp.toPx() else max(1f, 0.75.dp.toPx())
      strokeShapeOutline(
        brush = Brush.verticalGradient(
          colors = listOf(
            Color.White.copy(alpha = strokeAlpha),
            Color.White.copy(alpha = strokeAlpha * 0.30f),
            Color.White.copy(alpha = strokeAlpha * 0.55f),
          )
        ),
        width = strokeWidth,
      )
    }
  }

  private fun ContentDrawScope.drawSoftLiuliShadow(
    radiusPx: Float,
    elevationPx: Float,
    isDark: Boolean,
    pressProgress: Float = 0f,
    droplet: LiuliDropletGeometry = LiuliDropletGeometry.None,
  ) {
    // Calibrated to liquid-glass glass-layer.tsx:
    // Resting shadow is tighter & subtler; pressing lifts the shadow (opacity 0.55->1.0, blur 0.6->1.0, offset 0.5->1.0).
    val p = pressProgress.coerceIn(0f, 1f)
    val blurFactor = 0.60f + 0.40f * p
    val alphaFactor = 0.55f + 0.45f * p
    val offsetFactor = 0.50f + 0.50f * p

    val blurPx = (elevationPx * 1.35f * blurFactor).coerceIn(5f, 38f)
    if (cachedShadowBlurPx != blurPx) {
      cachedShadowBlurPx = blurPx
      shadowPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
    }
    val baseAlpha = if (isDark) 0.34f else 0.19f
    shadowPaint.color = Color.Black.copy(alpha = (baseAlpha * alphaFactor).coerceIn(0f, 0.48f)).toArgb()

    val yOff = elevationPx * 0.48f * offsetFactor
    val insetX = (elevationPx * 0.12f).coerceAtMost(size.width * 0.10f)
    val insetTop = (elevationPx * 0.24f).coerceAtMost(size.height * 0.28f)
    val shadowRadius = (radiusPx - insetX * 0.5f).coerceAtLeast(0f)
    drawIntoCanvas { canvas ->
      if (droplet.isActive) {
        val cx = size.width * 0.5f
        val bodyLeft = (cx + droplet.bodyOffsetX - droplet.bodyHalfWidth + insetX).coerceAtLeast(0f)
        val bodyRight = (cx + droplet.bodyOffsetX + droplet.bodyHalfWidth - insetX).coerceAtLeast(bodyLeft + 1f)
        canvas.nativeCanvas.drawRoundRect(
          bodyLeft,
          yOff + insetTop,
          bodyRight,
          size.height + yOff,
          shadowRadius,
          shadowRadius,
          shadowPaint,
        )
        val dropR = (droplet.dropletRadius - insetX * 0.5f).coerceAtLeast(1f)
        val dropCx = cx + droplet.dropletX
        val dropCy = size.height * 0.5f + yOff + insetTop * 0.35f
        canvas.nativeCanvas.drawCircle(dropCx, dropCy, dropR, shadowPaint)
      } else {
        canvas.nativeCanvas.drawRoundRect(
          insetX,
          yOff + insetTop,
          size.width - insetX,
          size.height + yOff,
          shadowRadius,
          shadowRadius,
          shadowPaint,
        )
      }
    }
  }
}

private fun buildOutlinePath(outline: Outline): Path = when (outline) {
  is Outline.Generic -> outline.path
  is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
  is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
}

/**
 * Convenience helper for drawing a zero-backdrop synthetic Control Lens (Switch / Slider thumb).
 * Uses `LIULI_CONTROL_LENS_AGSL` on API 33+ and falls back to crisp shaded capsule on API 26-32.
 */
fun Modifier.liuliSyntheticLens(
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
      LiuliRenderEffectFactory.createControlLensShader()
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

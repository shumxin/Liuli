package io.github.shumxin.liuli.core.optics

import android.graphics.BlurMaskFilter
import android.graphics.Outline as AndroidOutline
import android.graphics.Paint as AndroidPaint
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.os.Build
import android.os.Trace
import androidx.annotation.RequiresApi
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
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropOffsetTracker
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.RetainLiuliBackdrop
import io.github.shumxin.liuli.core.backdrop.liuliWindowScreenOrigin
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

actual val liuliShaderCompileFailed: Boolean
  get() = AndroidLiuliRenderEffectFactory.agslCompileFailed

actual fun liuliSupportsRealtimeShaders(): Boolean =
  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !liuliShaderCompileFailed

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
      sdkInt = Build.VERSION.SDK_INT,
      hardwareAccelerated = true,
      performanceMode = resolvedPerf,
      accessibility = resolvedA11y,
      shaderCompileFailed = AndroidLiuliRenderEffectFactory.agslCompileFailed,
    )
  }

  val needsBackdrop = resolvedBackdrop != null &&
    !style.isTintedMaterial &&
    effectiveTier != LiuliRenderTier.ScrimFallback
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then AndroidLiuliSurfaceElement(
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

private data class AndroidLiuliSurfaceElement(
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
) : ModifierNodeElement<AndroidLiuliSurfaceNode>() {
  override fun create(): AndroidLiuliSurfaceNode = AndroidLiuliSurfaceNode(this)
  override fun update(node: AndroidLiuliSurfaceNode) = node.updateParams(this)
  override fun InspectorInfo.inspectableProperties() {
    name = "liuliSurface"
    properties["tier"] = tier
    properties["variant"] = style.variant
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
  val effectiveBlurPx: Float,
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

private data class RenderNodeRecordCacheKey(
  val sourceNode: RenderNode,
  val sourceScale: Float,
  val offsetX: Int,
  val offsetY: Int,
  val scaledW: Int,
  val scaledH: Int,
  val padPx: Float,
  val scale: Float,
)

private class AndroidLiuliSurfaceNode(
  private var params: AndroidLiuliSurfaceElement,
) : Modifier.Node(), CompositionLocalConsumerModifierNode, DrawModifierNode, GlobalPositionAwareModifierNode {

  private var glassNode: RenderNode? = null
  private var compositedGlassNode: RenderNode? = null
  private var compositedGlassW: Int = 0
  private var compositedGlassH: Int = 0
  private val tmpScreenLoc = IntArray(2)
  private val tmpWindowLoc = IntArray(2)
  private val consumerWindowOriginProvider: () -> Offset? = {
    if (isAttached) {
      runCatching { currentValueOf(LocalView).liuliWindowScreenOrigin(tmpScreenLoc, tmpWindowLoc) }.getOrNull()
    } else {
      null
    }
  }
  private val offsetTracker = LiuliBackdropOffsetTracker(consumerWindowOriginProvider) { invalidateDraw() }

  private var cachedAgslKey: AgslEffectCacheKey? = null
  private var cachedAgslEffect: AndroidRenderEffect? = null
  private var cachedBlurRadiusPx: Float = -1f
  private var cachedBlurEffect: AndroidRenderEffect? = null
  private var cachedRecordKey: RenderNodeRecordCacheKey? = null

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

  fun updateParams(newParams: AndroidLiuliSurfaceElement) {
    params = newParams
    if (isAttached) {
      offsetTracker.updateBackdrop(activeBackdrop())
    }
  }

  override fun onAttach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      glassNode = RenderNode("LiuliGlassSurface")
      compositedGlassNode = RenderNode("LiuliGlassLayer").apply {
        setUseCompositingLayer(true, null)
      }
      compositedGlassW = 0
      compositedGlassH = 0
    }
    offsetTracker.updateBackdrop(activeBackdrop())
  }

  override fun onDetach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      compositedGlassNode?.setUseCompositingLayer(false, null)
      compositedGlassNode?.discardDisplayList()
      glassNode?.discardDisplayList()
    }
    compositedGlassNode = null
    compositedGlassW = 0
    compositedGlassH = 0
    glassNode = null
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
    val activeDroplet = params.dropletProvider?.invoke(size) ?: params.droplet

    if (!params.insideGlass && params.style.shadowElevation > 0.dp) {
      val shadowTracing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled()
      if (shadowTracing) Trace.beginSection("Liuli.Surface.Shadow")
      try {
        drawSoftLiuliShadow(
          radiusPx = radiusPx,
          elevationPx = params.style.shadowElevation.toPx(),
          isDark = params.isDark,
          pressProgress = params.interactiveState?.pressProgress ?: 0f,
          droplet = activeDroplet,
        )
      } finally {
        if (shadowTracing) Trace.endSection()
      }
    }

    val sampleBackdrop = if (params.style.isTintedMaterial) {
      null
    } else {
      params.backdrop?.takeUnless { it.isRecording }
    }
    val sourceNode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      sampleBackdrop?.platformBuffer?.renderNode?.takeIf { sampleBackdrop.platformBuffer.hasContent }
    } else {
      null
    }
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) {
      sampleBackdrop.offsetToConsumer(coords, consumerWindowOriginProvider())
    } else {
      null
    }
    if (activeBackdrop() != null) {
      offsetTracker.recordDrawnOffset(relativeOffset)
    }

    val hwAccelerated = drawContext.canvas.nativeCanvas.isHardwareAccelerated
    val renderedGpuBackdrop = when {
      params.tier == LiuliRenderTier.FullAgsl &&
        hwAccelerated &&
        !params.style.isTintedMaterial &&
        sampleBackdrop != null &&
        sourceNode != null &&
        relativeOffset != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        drawAgslTierApi33(
          backdrop = sampleBackdrop,
          sourceNode = sourceNode,
          relativeOffset = relativeOffset,
          radiusPx = radiusPx,
          activeDroplet = activeDroplet,
        )
      }

      params.tier == LiuliRenderTier.FullAgsl &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        drawStandaloneAgslTierApi33(radiusPx = radiusPx, activeDroplet = activeDroplet)
      }

      params.tier == LiuliRenderTier.BlurFallback &&
        hwAccelerated &&
        !params.style.isTintedMaterial &&
        sourceNode != null &&
        relativeOffset != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        drawBlurFallbackTierApi31(
          sourceNode = sourceNode,
          relativeOffset = relativeOffset,
          radiusPx = radiusPx,
        )
      }

      else -> false
    }

    if (!renderedGpuBackdrop) {
      if (cachedAgslEffect != null || cachedBlurEffect != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          glassNode?.setRenderEffect(null)
        }
        cachedAgslKey = null
        cachedAgslEffect = null
        cachedBlurRadiusPx = -1f
        cachedBlurEffect = null
        cachedRecordKey = null
      }
      drawSurfaceOverlaysAndRim(isOpaqueFallback = true)
    }

    drawContent()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun ContentDrawScope.drawAgslTierApi33(
    backdrop: LiuliBackdropState,
    sourceNode: RenderNode,
    relativeOffset: Offset,
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
  ): Boolean {
    val node = glassNode ?: return false
    val tracing = Trace.isEnabled()
    if (tracing) Trace.beginSection("Liuli.Surface.AgslDraw")
    try {
      return drawAgslTierApi33Impl(node, backdrop, sourceNode, relativeOffset, radiusPx, activeDroplet, tracing)
    } finally {
      if (tracing) Trace.endSection()
    }
  }

  private fun resolveAndroidSurfaceScale(
    blurPx: Float,
    mode: LiuliPerformanceMode,
  ): Float {
    val base = mode.inputScale.coerceIn(0.4f, 1f)
    return when (mode) {
      LiuliPerformanceMode.Quality -> base
      LiuliPerformanceMode.Balanced -> when {
        blurPx >= 44f -> min(base, 0.50f)
        blurPx >= 14f -> min(base, 0.58f)
        blurPx > 2f -> min(base, 0.72f)
        else -> base
      }
      LiuliPerformanceMode.Performance -> when {
        blurPx >= 44f -> min(base, 0.42f)
        blurPx >= 14f -> min(base, 0.50f)
        blurPx > 2f -> min(base, 0.64f)
        else -> min(base, 0.85f)
      }
      LiuliPerformanceMode.Minimal -> base
    }
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun ContentDrawScope.drawAgslTierApi33Impl(
    node: RenderNode,
    backdrop: LiuliBackdropState,
    sourceNode: RenderNode,
    relativeOffset: Offset,
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
    tracing: Boolean,
  ): Boolean {
    val rawBlurPx = params.style.optics.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    // Use full-screen shared blurred backdrop only when amortized across multiple consumers,
    // a static backdrop (zero per-scroll blur cost), or a large frosted surface.
    val areaPx = size.width * size.height
    val useSharedBlur = blurPx > 2f && (
      backdrop.platformBuffer.isStaticBackdrop ||
        backdrop.activeConsumers >= 4 ||
        areaPx >= 200_000f
      )
    val sharedBlur = if (useSharedBlur) backdrop.platformBuffer.obtainBlurredLayer(blurPx) else null
    val effectiveSourceNode = sharedBlur?.renderNode ?: sourceNode
    val sourceScale = sharedBlur?.scale ?: 1f
    val perCardBlurPx = if (sharedBlur != null) 0f else blurPx

    val scale = resolveAndroidSurfaceScale(blurPx, params.performanceMode)
    val bandPx = params.style.optics.refractionBand.toPx()
    val padPx = if (perCardBlurPx > 0.5f) {
      ceil(max(perCardBlurPx * 0.75f, bandPx * 0.42f) + 2f).coerceIn(8f, 36f)
    } else {
      ceil(bandPx * 0.42f + 2f).coerceIn(8f, 18f)
    }

    val isIdentity = scale >= 0.99f
    val padInt = padPx.toInt()
    val effectivePad = if (isIdentity) padInt.toFloat() else padPx
    val scaledW = if (isIdentity) max(2, ceil(size.width).toInt() + padInt * 2) else max(2, ceil((size.width + padPx * 2f) * scale).roundToInt())
    val scaledH = if (isIdentity) max(2, ceil(size.height).toInt() + padInt * 2) else max(2, ceil((size.height + padPx * 2f) * scale).roundToInt())
    val exceedsVast = (size.width * size.height) > params.style.optics.vastAreaThresholdPx

    val press = params.interactiveState?.pressProgress ?: 0f
    val touchOrigin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)
    val glow = params.interactiveState?.glowProgress ?: 0f
    val glowRadius = params.interactiveState?.glowRadius ?: 0.75f
    val glowOrigin = params.interactiveState?.glowOrigin ?: Offset(0.5f, 0.5f)

    val clipToG2Shape = shouldClipAgslToG2Path(radiusPx, activeDroplet, params.neighbors.isNotEmpty())
    val explicitBorderCol = params.style.borderColor
    val explicitBorderWidthPx = if (explicitBorderCol != Color.Unspecified && explicitBorderCol.alpha > 0.005f) {
      params.style.borderWidth.toPx()
    } else {
      0f
    }

    val effectKey = AgslEffectCacheKey(
      scaledW = scaledW,
      scaledH = scaledH,
      widthPx = size.width,
      heightPx = size.height,
      padPx = effectivePad,
      radiusPx = radiusPx,
      blurPx = perCardBlurPx,
      effectiveBlurPx = blurPx,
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
      if (tracing) Trace.beginSection("Liuli.Surface.AgslBuildEffect")
      val built = try {
        AndroidLiuliRenderEffectFactory.buildLiuliEffect(
          contentWidthPx = scaledW.toFloat(),
          contentHeightPx = scaledH.toFloat(),
          resolutionWidthPx = size.width * scale,
          resolutionHeightPx = size.height * scale,
          layerOffsetPx = effectivePad * scale,
          cornerRadiusPx = radiusPx * scale,
          blurRadiusPx = perCardBlurPx * scale,
          effectiveBlurPx = blurPx,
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
        )
      } finally {
        if (tracing) Trace.endSection()
      } ?: return false
      cachedAgslKey = effectKey
      cachedAgslEffect = built
      node.setRenderEffect(built)
    }

    val recordKey = RenderNodeRecordCacheKey(
      sourceNode = effectiveSourceNode,
      sourceScale = sourceScale,
      offsetX = relativeOffset.x.roundToInt(),
      offsetY = relativeOffset.y.roundToInt(),
      scaledW = scaledW,
      scaledH = scaledH,
      padPx = effectivePad,
      scale = scale,
    )
    if (cachedRecordKey != recordKey || !node.hasDisplayList()) {
      if (tracing) Trace.beginSection("Liuli.Surface.AgslRecordNode")
      try {
        cachedRecordKey = recordKey
        node.setPosition(0, 0, scaledW, scaledH)
        node.clipToBounds = false
        val rc = node.beginRecording(scaledW, scaledH)
        try {
          val drawScale = scale / sourceScale
          if (abs(drawScale - 1f) > 0.005f) rc.scale(drawScale, drawScale)
          rc.translate(
            -(relativeOffset.x - effectivePad) * sourceScale,
            -(relativeOffset.y - effectivePad) * sourceScale,
          )
          rc.drawRenderNode(effectiveSourceNode)
        } finally {
          node.endRecording()
        }
      } finally {
        if (tracing) Trace.endSection()
      }
    }

    // Wrap glassNode inside a compositing-layer RenderNode so HWUI executes all AGSL RenderEffects
    // up-front in `flush layers` before opening the main framebuffer, preventing N full-screen
    // GMEM store/load render-pass splits on TBDR mobile GPUs (Adreno/Mali).
    val layerNode = compositedGlassNode
    val drawTargetNode = if (layerNode != null && scaledW <= 4096 && scaledH <= 4096) {
      if (compositedGlassW != scaledW || compositedGlassH != scaledH || !layerNode.hasDisplayList()) {
        compositedGlassW = scaledW
        compositedGlassH = scaledH
        layerNode.setPosition(0, 0, scaledW, scaledH)
        layerNode.clipToBounds = true
        val lrc = layerNode.beginRecording(scaledW, scaledH)
        try {
          lrc.drawRenderNode(node)
        } finally {
          layerNode.endRecording()
        }
      }
      layerNode
    } else {
      node
    }

    val drawNodeBlock: DrawScope.() -> Unit = {
      drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.translate(-effectivePad, -effectivePad)
        if (!isIdentity) nc.scale(1f / scale, 1f / scale)
        nc.drawRenderNode(drawTargetNode)
        nc.restore()
      }
    }

    if (clipToG2Shape) {
      if (tracing) Trace.beginSection("Liuli.Surface.AgslClipPath")
      try {
        val clipPath = obtainClipPath()
        clipPath(clipPath) {
          drawNodeBlock()
          if (explicitBorderWidthPx > 0.1f) {
            drawPath(path = clipPath, color = explicitBorderCol, style = Stroke(width = explicitBorderWidthPx * 2f))
          }
        }
      } finally {
        if (tracing) Trace.endSection()
      }
    } else {
      val bleed = (if (activeDroplet.isActive) ceil(activeDroplet.bridgeK * 0.30f + 2f) else 2f).coerceAtMost(padInt.toFloat())
      clipRect(-bleed, -bleed, size.width + bleed, size.height + bleed) {
        drawNodeBlock()
      }
    }
    return true
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun ContentDrawScope.drawStandaloneAgslTierApi33(
    radiusPx: Float,
    activeDroplet: LiuliDropletGeometry,
  ): Boolean {
    val shader = (standaloneShader as? RuntimeShader)
      ?: AndroidLiuliRenderEffectFactory.createTintedGlassShader()?.also {
        standaloneShader = it
        standaloneBrush = ShaderBrush(it)
      }
      ?: return false
    val brush = standaloneBrush ?: return false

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
    val clipToG2Shape = shouldClipAgslToG2Path(radiusPx, activeDroplet, false)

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
    if (activeDroplet.isActive) {
      shader.setFloatUniform("bodyOffsetX", activeDroplet.bodyOffsetX)
      shader.setFloatUniform("bodyHalfWidth", activeDroplet.bodyHalfWidth)
      shader.setFloatUniform("droplet", activeDroplet.dropletX, activeDroplet.dropletRadius, activeDroplet.bridgeK)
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
          drawPath(path = clipPath, color = borderCol, style = Stroke(width = borderWidthPx * 2f))
        }
      }
    } else {
      val bleed = if (activeDroplet.isActive) ceil(activeDroplet.bridgeK * 0.30f + 2f) else 2f
      drawRect(brush = brush, topLeft = Offset(-bleed, -bleed), size = Size(size.width + bleed * 2f, size.height + bleed * 2f))
    }
    return true
  }

  @RequiresApi(Build.VERSION_CODES.S)
  private fun ContentDrawScope.drawBlurFallbackTierApi31(
    sourceNode: RenderNode,
    relativeOffset: Offset,
    radiusPx: Float,
  ): Boolean {
    val node = glassNode ?: return false
    val scale = params.performanceMode.inputScale.coerceIn(0.5f, 1f)
    val blurPx = params.style.optics.blurRadius.toPx()
    val scaledBlur = blurPx * scale
    val padPx = ceil(blurPx + 4f).coerceIn(4f, 40f)
    val scaledW = max(2, ceil((size.width + padPx * 2f) * scale).roundToInt())
    val scaledH = max(2, ceil((size.height + padPx * 2f) * scale).roundToInt())

    if (cachedBlurRadiusPx != scaledBlur) {
      cachedBlurRadiusPx = scaledBlur
      cachedBlurEffect = AndroidLiuliRenderEffectFactory.createBlurRenderEffect(scaledBlur)
      node.setRenderEffect(cachedBlurEffect)
    }

    val recordKey = RenderNodeRecordCacheKey(
      sourceNode = sourceNode,
      sourceScale = 1f,
      offsetX = relativeOffset.x.roundToInt(),
      offsetY = relativeOffset.y.roundToInt(),
      scaledW = scaledW,
      scaledH = scaledH,
      padPx = padPx,
      scale = scale,
    )
    if (cachedRecordKey != recordKey || !node.hasDisplayList()) {
      cachedRecordKey = recordKey
      node.setPosition(0, 0, scaledW, scaledH)
      val rc = node.beginRecording(scaledW, scaledH)
      try {
        rc.scale(scale, scale)
        rc.translate(-(relativeOffset.x - padPx), -(relativeOffset.y - padPx))
        rc.drawRenderNode(sourceNode)
      } finally {
        node.endRecording()
      }
    }

    val outline = obtainOutline()
    val uniformRoundRect = (outline as? Outline.Rounded)?.roundRect?.takeIf { isUniformRoundRect(it) }
    if (uniformRoundRect != null) {
      val androidOutline = AndroidOutline().apply {
        setRoundRect(
          (padPx * scale).roundToInt(),
          (padPx * scale).roundToInt(),
          ((padPx + size.width) * scale).roundToInt(),
          ((padPx + size.height) * scale).roundToInt(),
          radiusPx * scale,
        )
      }
      node.setOutline(androidOutline)
      node.clipToOutline = true
      drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.translate(-padPx, -padPx)
        nc.scale(1f / scale, 1f / scale)
        nc.drawRenderNode(node)
        nc.restore()
      }
    } else {
      node.clipToOutline = false
      clipPath(obtainClipPath()) {
        drawIntoCanvas { canvas ->
          val nc = canvas.nativeCanvas
          nc.save()
          nc.translate(-padPx, -padPx)
          nc.scale(1f / scale, 1f / scale)
          nc.drawRenderNode(node)
          nc.restore()
        }
      }
    }
    drawSurfaceOverlaysAndRim(isOpaqueFallback = false)
    return true
  }

  private fun ContentDrawScope.shouldClipAgslToG2Path(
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
    cachedInsetPath = null
    cachedInsetPathWidth = -1f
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

  private fun DrawScope.obtainInsetRoundRectPath(roundRect: RoundRect, halfStrokePx: Float): Path {
    val existing = cachedInsetPath
    if (existing != null && cachedInsetPathWidth == halfStrokePx && cachedPathSize == size && cachedPathShape == params.shape && cachedPathLayoutDir == layoutDirection) {
      return existing
    }
    val inset = RoundRect(
      left = roundRect.left + halfStrokePx,
      top = roundRect.top + halfStrokePx,
      right = roundRect.right - halfStrokePx,
      bottom = roundRect.bottom - halfStrokePx,
      topLeftCornerRadius = CornerRadius((roundRect.topLeftCornerRadius.x - halfStrokePx).coerceAtLeast(0f), (roundRect.topLeftCornerRadius.y - halfStrokePx).coerceAtLeast(0f)),
      topRightCornerRadius = CornerRadius((roundRect.topRightCornerRadius.x - halfStrokePx).coerceAtLeast(0f), (roundRect.topRightCornerRadius.y - halfStrokePx).coerceAtLeast(0f)),
      bottomRightCornerRadius = CornerRadius((roundRect.bottomRightCornerRadius.x - halfStrokePx).coerceAtLeast(0f), (roundRect.bottomRightCornerRadius.y - halfStrokePx).coerceAtLeast(0f)),
      bottomLeftCornerRadius = CornerRadius((roundRect.bottomLeftCornerRadius.x - halfStrokePx).coerceAtLeast(0f), (roundRect.bottomLeftCornerRadius.y - halfStrokePx).coerceAtLeast(0f)),
    )
    val path = Path().apply { addRoundRect(inset) }
    cachedInsetPath = path
    cachedInsetPathWidth = halfStrokePx
    return path
  }

  private fun DrawScope.fillShapeOutline(color: Color? = null, brush: Brush? = null) {
    when (val outline = obtainOutline()) {
      is Outline.Rounded -> {
        val rr = outline.roundRect
        if (isUniformRoundRect(rr)) {
          val tl = Offset(rr.left, rr.top)
          val sz = Size(rr.width, rr.height)
          if (brush != null) drawRoundRect(brush = brush, topLeft = tl, size = sz, cornerRadius = rr.topLeftCornerRadius)
          else drawRoundRect(color = color!!, topLeft = tl, size = sz, cornerRadius = rr.topLeftCornerRadius)
        } else {
          if (brush != null) drawPath(path = obtainClipPath(), brush = brush) else drawPath(path = obtainClipPath(), color = color!!)
        }
      }
      is Outline.Rectangle -> {
        val r = outline.rect
        val tl = Offset(r.left, r.top)
        val sz = Size(r.width, r.height)
        if (brush != null) drawRect(brush = brush, topLeft = tl, size = sz) else drawRect(color = color!!, topLeft = tl, size = sz)
      }
      is Outline.Generic -> {
        if (brush != null) drawPath(path = outline.path, brush = brush) else drawPath(path = outline.path, color = color!!)
      }
    }
  }

  private fun DrawScope.strokeShapeOutline(color: Color? = null, brush: Brush? = null, width: Float) {
    val half = width * 0.5f
    when (val outline = obtainOutline()) {
      is Outline.Rounded -> {
        val rr = outline.roundRect
        if (isUniformRoundRect(rr)) {
          val tl = Offset(rr.left + half, rr.top + half)
          val sz = Size((rr.width - half * 2f).coerceAtLeast(0f), (rr.height - half * 2f).coerceAtLeast(0f))
          val rad = CornerRadius((rr.topLeftCornerRadius.x - half).coerceAtLeast(0f), (rr.topLeftCornerRadius.y - half).coerceAtLeast(0f))
          if (brush != null) drawRoundRect(brush = brush, topLeft = tl, size = sz, cornerRadius = rad, style = Stroke(width))
          else drawRoundRect(color = color!!, topLeft = tl, size = sz, cornerRadius = rad, style = Stroke(width))
        } else {
          val p = obtainInsetRoundRectPath(rr, half)
          if (brush != null) drawPath(path = p, brush = brush, style = Stroke(width))
          else drawPath(path = p, color = color!!, style = Stroke(width))
        }
      }
      is Outline.Rectangle -> {
        val r = outline.rect
        val tl = Offset(r.left + half, r.top + half)
        val sz = Size((r.width - half * 2f).coerceAtLeast(0f), (r.height - half * 2f).coerceAtLeast(0f))
        if (brush != null) drawRect(brush = brush, topLeft = tl, size = sz, style = Stroke(width))
        else drawRect(color = color!!, topLeft = tl, size = sz, style = Stroke(width))
      }
      is Outline.Generic -> {
        clipPath(outline.path) {
          if (brush != null) drawPath(path = outline.path, brush = brush, style = Stroke(width * 2f))
          else drawPath(path = outline.path, color = color!!, style = Stroke(width * 2f))
        }
      }
    }
  }

  private fun isUniformRoundRect(roundRect: RoundRect): Boolean {
    val tl = roundRect.topLeftCornerRadius
    return tl == roundRect.topRightCornerRadius && tl == roundRect.bottomRightCornerRadius && tl == roundRect.bottomLeftCornerRadius
  }

  private fun DrawScope.drawSurfaceOverlaysAndRim(isOpaqueFallback: Boolean) {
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
      val tintAlpha = if (params.style.isTintedMaterial) tint.alpha.coerceIn(0.85f, 1f)
      else (tint.alpha * if (reduceTransparency) 0.35f else 0.75f).coerceIn(0f, 0.9f)
      fillShapeOutline(color = tint.copy(alpha = tintAlpha))
    }

    if (!reduceTransparency) {
      fillShapeOutline(
        brush = Brush.verticalGradient(
          colors = if (isDark) listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.10f))
          else listOf(Color.White.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.04f)),
        ),
      )
    }

    val press = params.interactiveState?.pressProgress ?: 0f
    if (press > 0.01f) {
      val origin = params.interactiveState?.touchOrigin ?: Offset(0.5f, 0.5f)
      fillShapeOutline(
        brush = Brush.radialGradient(
          colors = listOf(Color.White.copy(alpha = press * (if (isDark) 0.22f else 0.36f)), Color.Transparent),
          center = Offset(origin.x * size.width, origin.y * size.height),
          radius = max(size.width, size.height) * 0.75f,
        ),
      )
    }

    val explicitBorder = params.style.borderColor
    if (explicitBorder != Color.Unspecified && explicitBorder.alpha > 0.005f) {
      strokeShapeOutline(color = explicitBorder, width = max(1f, params.style.borderWidth.toPx()))
    } else {
      val strokeAlpha = when {
        params.accessibility.highContrast -> if (isDark) 0.48f else 0.36f
        reduceTransparency -> if (isDark) 0.18f else 0.14f
        else -> if (isDark) 0.26f else 0.65f
      }
      val strokeWidth = if (params.accessibility.highContrast) 1.5.dp.toPx() else max(1f, 0.75.dp.toPx())
      strokeShapeOutline(
        brush = Brush.verticalGradient(
          listOf(Color.White.copy(alpha = strokeAlpha), Color.White.copy(alpha = strokeAlpha * 0.30f), Color.White.copy(alpha = strokeAlpha * 0.55f)),
        ),
        width = strokeWidth,
      )
    }
  }

  private fun ContentDrawScope.drawSoftLiuliShadow(
    radiusPx: Float,
    elevationPx: Float,
    isDark: Boolean,
    pressProgress: Float,
    droplet: LiuliDropletGeometry,
  ) {
    val p = pressProgress.coerceIn(0f, 1f)
    val blurPx = (elevationPx * 1.35f * (0.60f + 0.40f * p)).coerceIn(5f, 38f)
    if (cachedShadowBlurPx != blurPx) {
      cachedShadowBlurPx = blurPx
      shadowPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
    }
    val baseAlpha = if (isDark) 0.34f else 0.19f
    shadowPaint.color = Color.Black.copy(alpha = (baseAlpha * (0.55f + 0.45f * p)).coerceIn(0f, 0.48f)).toArgb()

    val yOff = elevationPx * 0.48f * (0.50f + 0.50f * p)
    val insetX = (elevationPx * 0.12f).coerceAtMost(size.width * 0.10f)
    val insetTop = (elevationPx * 0.24f).coerceAtMost(size.height * 0.28f)
    val shadowRadius = (radiusPx - insetX * 0.5f).coerceAtLeast(0f)
    drawIntoCanvas { canvas ->
      if (droplet.isActive) {
        val cx = size.width * 0.5f
        val bodyLeft = (cx + droplet.bodyOffsetX - droplet.bodyHalfWidth + insetX).coerceAtLeast(0f)
        val bodyRight = (cx + droplet.bodyOffsetX + droplet.bodyHalfWidth - insetX).coerceAtLeast(bodyLeft + 1f)
        canvas.nativeCanvas.drawRoundRect(bodyLeft, yOff + insetTop, bodyRight, size.height + yOff, shadowRadius, shadowRadius, shadowPaint)
        val dropR = (droplet.dropletRadius - insetX * 0.5f).coerceAtLeast(1f)
        canvas.nativeCanvas.drawCircle(cx + droplet.dropletX, size.height * 0.5f + yOff + insetTop * 0.35f, dropR, shadowPaint)
      } else {
        canvas.nativeCanvas.drawRoundRect(insetX, yOff + insetTop, size.width - insetX, size.height + yOff, shadowRadius, shadowRadius, shadowPaint)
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
  val shader = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      AndroidLiuliRenderEffectFactory.createControlLensShader()
    } else null
  }
  val brush = remember(shader) {
    if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ShaderBrush(shader) else null
  }

  drawWithContent {
    val lift = liftProgress().coerceIn(0f, 1f)
    val r = cornerRadiusPx()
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
      shader.setFloatUniform("baseSurfaceColor", baseSurfaceColor.red, baseSurfaceColor.green, baseSurfaceColor.blue, baseSurfaceColor.alpha)
      shader.setFloatUniform("thumbFaceColor", thumbFaceColor.red, thumbFaceColor.green, thumbFaceColor.blue, thumbFaceColor.alpha)
      drawRect(brush = brush)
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

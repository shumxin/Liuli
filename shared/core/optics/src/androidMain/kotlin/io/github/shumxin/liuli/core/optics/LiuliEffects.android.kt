package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.os.Trace
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropOffsetTracker
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.RetainLiuliBackdrop
import io.github.shumxin.liuli.core.backdrop.liuliWindowScreenOrigin
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

actual fun Modifier.liuliSearchGlass(
  stateProvider: () -> LiuliSearchGlassState,
  blurRadius: Dp,
  backdrop: LiuliBackdropState?,
): Modifier = composed {
  val resolvedBackdrop = backdrop ?: LocalLiuliBackdropState.current
  val resolvedPerf = LocalLiuliPerformanceMode.current
  val resolvedA11y = LocalLiuliAccessibility.current
  val isDark = LocalLiuliIsDark.current ?: isSystemInDarkTheme()

  val tier = LiuliCapabilities.resolveTier(
    sdkInt = Build.VERSION.SDK_INT,
    hardwareAccelerated = true,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
    shaderCompileFailed = AndroidLiuliRenderEffectFactory.agslCompileFailed,
  )

  val needsBackdrop = resolvedBackdrop != null && tier == LiuliRenderTier.FullAgsl
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then AndroidSearchGlassElement(stateProvider, blurRadius, resolvedBackdrop, tier, isDark, resolvedPerf)
}

private data class AndroidSearchGlassElement(
  val stateProvider: () -> LiuliSearchGlassState,
  val blurRadius: Dp,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
) : ModifierNodeElement<AndroidSearchGlassNode>() {
  override fun create(): AndroidSearchGlassNode = AndroidSearchGlassNode(this)
  override fun update(node: AndroidSearchGlassNode) = node.updateParams(this)
  override fun InspectorInfo.inspectableProperties() { name = "liuliSearchGlass" }
}

private data class AndroidBackdropRecordKey(
  val sourceNode: RenderNode?,
  val hasOffset: Boolean,
  val offsetX: Int,
  val offsetY: Int,
  val scaledW: Int,
  val scaledH: Int,
  val padX: Float,
  val padY: Float,
  val scale: Float,
  val fallbackArgb: Int,
)

private data class AndroidSearchEffectKey(
  val scaledW: Int,
  val scaledH: Int,
  val padXPx: Int,
  val padTopPx: Int,
  val blurBucket: Int,
  val state: LiuliSearchGlassState,
  val isDark: Boolean,
  val scale: Float,
)

private data class AndroidStretchEffectKey(
  val scaledW: Int,
  val scaledH: Int,
  val widthPx: Int,
  val heightPx: Int,
  val effectivePad: Float,
  val blurBucket: Int,
  val state: LiuliStretchGlassState,
  val isDark: Boolean,
  val scale: Float,
)

private class AndroidSearchGlassNode(
  private var params: AndroidSearchGlassElement,
) : Modifier.Node(), CompositionLocalConsumerModifierNode, DrawModifierNode, GlobalPositionAwareModifierNode {

  private var glassNode: RenderNode? = null
  private var cachedEffectKey: AndroidSearchEffectKey? = null
  private var cachedEffect: AndroidRenderEffect? = null
  private var cachedRecordKey: AndroidBackdropRecordKey? = null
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

  private fun activeBackdrop(): LiuliBackdropState? =
    if (params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) params.backdrop else null

  fun updateParams(newParams: AndroidSearchGlassElement) {
    params = newParams
    if (isAttached) offsetTracker.updateBackdrop(activeBackdrop())
  }

  override fun onAttach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) glassNode = RenderNode("LiuliSearchGlass")
    offsetTracker.updateBackdrop(activeBackdrop())
  }

  override fun onDetach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) glassNode?.discardDisplayList()
    glassNode = null
    cachedEffectKey = null
    cachedEffect = null
    cachedRecordKey = null
    offsetTracker.detach()
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    offsetTracker.onConsumerPositioned(coordinates)
  }

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) { drawContent(); return }
    val g = params.stateProvider()
    val rendered = if (params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
      drawAgslSearchApi33(g)
    } else false
    if (!rendered) drawFallbackSearch(g)
    drawContent()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun ContentDrawScope.drawAgslSearchApi33(g: LiuliSearchGlassState): Boolean {
    val node = glassNode ?: return false
    val scale = params.performanceMode.inputScale.coerceIn(0.5f, 1f)
    val rawBlurPx = params.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val padXPx = ceil(38.dp.toPx()).toInt()
    val padTopPx = ceil(16.dp.toPx()).toInt()
    val padBottomPx = ceil(54.dp.toPx()).toInt()
    val totalW = size.width + padXPx * 2f
    val totalH = size.height + padTopPx + padBottomPx
    val isIdentity = scale >= 0.99f
    val scaledW = if (isIdentity) max(2, ceil(totalW).toInt()) else max(2, ceil(totalW * scale).roundToInt())
    val scaledH = if (isIdentity) max(2, ceil(totalH).toInt()) else max(2, ceil(totalH * scale).roundToInt())

    val effectKey = AndroidSearchEffectKey(
      scaledW = scaledW,
      scaledH = scaledH,
      padXPx = padXPx,
      padTopPx = padTopPx,
      blurBucket = (blurPx * scale * 4f).roundToInt(),
      state = g,
      isDark = params.isDark,
      scale = scale,
    )
    if (cachedEffectKey != effectKey || cachedEffect == null) {
      val built = AndroidLiuliRenderEffectFactory.buildSearchGlassEffect(
        contentWidthPx = scaledW.toFloat(),
        contentHeightPx = scaledH.toFloat(),
        layerOffsetX = padXPx.toFloat(),
        layerOffsetY = padTopPx.toFloat(),
        blurRadiusPx = blurPx * scale,
        g = g,
        isDark = params.isDark,
        inputScale = scale,
      ) ?: return false
      cachedEffectKey = effectKey
      cachedEffect = built
      node.setRenderEffect(built)
    }

    val sampleBackdrop = params.backdrop?.takeUnless { it.isRecording }
    val sourceNode = sampleBackdrop?.platformBuffer?.renderNode?.takeIf { sampleBackdrop.platformBuffer.hasContent }
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) {
      sampleBackdrop.offsetToConsumer(coords, consumerWindowOriginProvider())
    } else {
      null
    }
    if (activeBackdrop() != null) offsetTracker.recordDrawnOffset(relativeOffset)
    val fallbackBg = if (params.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)
    val fallbackArgb = fallbackBg.toArgb()

    val recordKey = AndroidBackdropRecordKey(
      sourceNode = sourceNode,
      hasOffset = relativeOffset != null,
      offsetX = relativeOffset?.x?.roundToInt() ?: 0,
      offsetY = relativeOffset?.y?.roundToInt() ?: 0,
      scaledW = scaledW,
      scaledH = scaledH,
      padX = padXPx.toFloat(),
      padY = padTopPx.toFloat(),
      scale = scale,
      fallbackArgb = fallbackArgb,
    )
    if (cachedRecordKey != recordKey || !node.hasDisplayList()) {
      cachedRecordKey = recordKey
      node.setPosition(0, 0, scaledW, scaledH)
      val rc = node.beginRecording(scaledW, scaledH)
      try {
        rc.drawColor(fallbackArgb)
        if (sourceNode != null && relativeOffset != null) {
          if (!isIdentity) rc.scale(scale, scale)
          rc.translate(-(relativeOffset.x - padXPx.toFloat()), -(relativeOffset.y - padTopPx.toFloat()))
          rc.drawRenderNode(sourceNode)
        }
      } finally {
        node.endRecording()
      }
    }

    drawIntoCanvas { canvas ->
      val nc = canvas.nativeCanvas
      nc.save()
      nc.translate(-padXPx.toFloat(), -padTopPx.toFloat())
      if (!isIdentity) nc.scale(1f / scale, 1f / scale)
      nc.drawRenderNode(node)
      nc.restore()
    }
    return true
  }

  private fun ContentDrawScope.drawFallbackSearch(g: LiuliSearchGlassState) {
    val fill = if (g.tintColor != Color.Unspecified) g.tintColor.copy(alpha = g.tintAlpha.coerceIn(0.65f, 0.96f))
    else if (params.isDark) Color(0xFF1A1C24).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f)
    val border = if (params.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.11f)
    val strokeW = max(1f, 0.85.dp.toPx())
    val bLeft = g.bodyCx - g.bodyHx
    val bTop = g.bodyCy - g.bodyHy
    val bSize = Size(g.bodyHx * 2f, g.bodyHy * 2f)
    val bR = min(g.bodyRadius, min(g.bodyHx, g.bodyHy))
    drawRoundRect(color = fill, topLeft = Offset(bLeft, bTop), size = bSize, cornerRadius = CornerRadius(bR, bR))
    drawRoundRect(color = border, topLeft = Offset(bLeft, bTop), size = bSize, cornerRadius = CornerRadius(bR, bR), style = Stroke(width = strokeW))
    g.droplets.forEach { d ->
      if (d.radius > 1f) {
        drawCircle(color = fill, radius = d.radius, center = Offset(d.cx, d.cy))
        drawCircle(color = border, radius = d.radius, center = Offset(d.cx, d.cy), style = Stroke(width = strokeW))
      }
    }
  }
}

actual fun Modifier.liuliStretchGlass(
  stateProvider: () -> LiuliStretchGlassState,
  blurRadius: Dp,
  backdrop: LiuliBackdropState?,
): Modifier = composed {
  val resolvedBackdrop = backdrop ?: LocalLiuliBackdropState.current
  val resolvedPerf = LocalLiuliPerformanceMode.current
  val resolvedA11y = LocalLiuliAccessibility.current
  val isDark = LocalLiuliIsDark.current ?: isSystemInDarkTheme()

  val tier = LiuliCapabilities.resolveTier(
    sdkInt = Build.VERSION.SDK_INT,
    hardwareAccelerated = true,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
    shaderCompileFailed = AndroidLiuliRenderEffectFactory.agslCompileFailed,
  )

  val needsBackdrop = resolvedBackdrop != null && tier == LiuliRenderTier.FullAgsl
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then AndroidStretchGlassElement(stateProvider, blurRadius, resolvedBackdrop, tier, isDark, resolvedPerf)
}

private data class AndroidStretchGlassElement(
  val stateProvider: () -> LiuliStretchGlassState,
  val blurRadius: Dp,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
) : ModifierNodeElement<AndroidStretchGlassNode>() {
  override fun create(): AndroidStretchGlassNode = AndroidStretchGlassNode(this)
  override fun update(node: AndroidStretchGlassNode) = node.updateParams(this)
  override fun InspectorInfo.inspectableProperties() { name = "liuliStretchGlass" }
}

private class AndroidStretchGlassNode(
  private var params: AndroidStretchGlassElement,
) : Modifier.Node(), CompositionLocalConsumerModifierNode, DrawModifierNode, GlobalPositionAwareModifierNode {

  private var glassNode: RenderNode? = null
  private var cachedEffectKey: AndroidStretchEffectKey? = null
  private var cachedEffect: AndroidRenderEffect? = null
  private var cachedRecordKey: AndroidBackdropRecordKey? = null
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

  private fun activeBackdrop(): LiuliBackdropState? =
    if (params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) params.backdrop else null

  fun updateParams(newParams: AndroidStretchGlassElement) {
    params = newParams
    if (isAttached) offsetTracker.updateBackdrop(activeBackdrop())
  }

  override fun onAttach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) glassNode = RenderNode("LiuliStretchGlass")
    offsetTracker.updateBackdrop(activeBackdrop())
  }

  override fun onDetach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) glassNode?.discardDisplayList()
    glassNode = null
    cachedEffectKey = null
    cachedEffect = null
    cachedRecordKey = null
    offsetTracker.detach()
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    offsetTracker.onConsumerPositioned(coordinates)
  }

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) { drawContent(); return }
    val g = params.stateProvider()
    val rendered = if (params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
      drawAgslStretchApi33(g)
    } else false
    if (!rendered) drawFallbackStretch(g)
    drawContent()
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun ContentDrawScope.drawAgslStretchApi33(g: LiuliStretchGlassState): Boolean {
    val node = glassNode ?: return false
    val scale = params.performanceMode.inputScale.coerceIn(0.5f, 1f)
    val rawBlurPx = params.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val padPx = ceil(blurPx * 0.75f + 4f).coerceIn(8f, 28f)
    val isIdentity = scale >= 0.99f
    val padInt = padPx.toInt()
    val effectivePad = if (isIdentity) padInt.toFloat() else padPx
    val scaledW = if (isIdentity) max(2, ceil(size.width).toInt() + padInt * 2) else max(2, ceil((size.width + effectivePad * 2f) * scale).roundToInt())
    val scaledH = if (isIdentity) max(2, ceil(size.height).toInt() + padInt * 2) else max(2, ceil((size.height + effectivePad * 2f) * scale).roundToInt())

    val effectKey = AndroidStretchEffectKey(
      scaledW = scaledW,
      scaledH = scaledH,
      widthPx = size.width.roundToInt(),
      heightPx = size.height.roundToInt(),
      effectivePad = effectivePad,
      blurBucket = (blurPx * scale * 4f).roundToInt(),
      state = g,
      isDark = params.isDark,
      scale = scale,
    )
    if (cachedEffectKey != effectKey || cachedEffect == null) {
      val built = AndroidLiuliRenderEffectFactory.buildStretchPopupEffect(
        contentWidthPx = scaledW.toFloat(),
        contentHeightPx = scaledH.toFloat(),
        resolutionWidthPx = size.width * scale,
        resolutionHeightPx = size.height * scale,
        layerOffsetPx = effectivePad * scale,
        blurRadiusPx = blurPx * scale,
        g = g,
        isDark = params.isDark,
        inputScale = scale,
      ) ?: return false
      cachedEffectKey = effectKey
      cachedEffect = built
      node.setRenderEffect(built)
    }

    val sampleBackdrop = params.backdrop?.takeUnless { it.isRecording }
    val sourceNode = sampleBackdrop?.platformBuffer?.renderNode?.takeIf { sampleBackdrop.platformBuffer.hasContent }
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) {
      sampleBackdrop.offsetToConsumer(coords, consumerWindowOriginProvider())
    } else {
      null
    }
    if (activeBackdrop() != null) offsetTracker.recordDrawnOffset(relativeOffset)
    val fallbackBg = if (params.isDark) Color(0xFF10131C) else Color(0xFFF2F2F5)
    val fallbackArgb = fallbackBg.toArgb()

    val recordKey = AndroidBackdropRecordKey(
      sourceNode = sourceNode,
      hasOffset = relativeOffset != null,
      offsetX = relativeOffset?.x?.roundToInt() ?: 0,
      offsetY = relativeOffset?.y?.roundToInt() ?: 0,
      scaledW = scaledW,
      scaledH = scaledH,
      padX = effectivePad,
      padY = effectivePad,
      scale = scale,
      fallbackArgb = fallbackArgb,
    )
    if (cachedRecordKey != recordKey || !node.hasDisplayList()) {
      cachedRecordKey = recordKey
      node.setPosition(0, 0, scaledW, scaledH)
      val rc = node.beginRecording(scaledW, scaledH)
      try {
        rc.drawColor(fallbackArgb)
        if (sourceNode != null && relativeOffset != null) {
          if (!isIdentity) rc.scale(scale, scale)
          rc.translate(-(relativeOffset.x - effectivePad), -(relativeOffset.y - effectivePad))
          rc.drawRenderNode(sourceNode)
        }
      } finally {
        node.endRecording()
      }
    }

    drawIntoCanvas { canvas ->
      val nc = canvas.nativeCanvas
      nc.save()
      nc.translate(-effectivePad, -effectivePad)
      if (!isIdentity) nc.scale(1f / scale, 1f / scale)
      nc.drawRenderNode(node)
      nc.restore()
    }
    return true
  }

  private fun ContentDrawScope.drawFallbackStretch(g: LiuliStretchGlassState) {
    val fill = if (params.isDark) Color(0xFF1E222E).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f)
    val border = if (params.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.10f)
    val strokeW = max(1f, 0.75.dp.toPx())
    if (g.panelActive > 1.5f) {
      if (g.panelHx > 1f && g.panelHy > 1f) {
        val pR = min(g.panelRadius, min(g.panelHx, g.panelHy))
        drawRoundRect(color = fill, topLeft = Offset(g.panelCx - g.panelHx, g.panelCy - g.panelHy), size = Size(g.panelHx * 2f, g.panelHy * 2f), cornerRadius = CornerRadius(pR, pR))
        drawRoundRect(color = border, topLeft = Offset(g.panelCx - g.panelHx, g.panelCy - g.panelHy), size = Size(g.panelHx * 2f, g.panelHy * 2f), cornerRadius = CornerRadius(pR, pR), style = Stroke(width = strokeW))
      }
      return
    }
    val tR = min(g.triggerRadius, min(g.triggerHx, g.triggerHy))
    drawRoundRect(color = fill, topLeft = Offset(g.triggerCx - g.triggerHx, g.triggerCy - g.triggerHy), size = Size(g.triggerHx * 2f, g.triggerHy * 2f), cornerRadius = CornerRadius(tR, tR))
    drawRoundRect(color = border, topLeft = Offset(g.triggerCx - g.triggerHx, g.triggerCy - g.triggerHy), size = Size(g.triggerHx * 2f, g.triggerHy * 2f), cornerRadius = CornerRadius(tR, tR), style = Stroke(width = strokeW))
    if (g.panelActive > 0.01f && g.panelHx > 1f && g.panelHy > 1f) {
      val pR = min(g.panelRadius, min(g.panelHx, g.panelHy))
      drawRoundRect(color = fill, topLeft = Offset(g.panelCx - g.panelHx, g.panelCy - g.panelHy), size = Size(g.panelHx * 2f, g.panelHy * 2f), cornerRadius = CornerRadius(pR, pR))
      drawRoundRect(color = border, topLeft = Offset(g.panelCx - g.panelHx, g.panelCy - g.panelHy), size = Size(g.panelHx * 2f, g.panelHy * 2f), cornerRadius = CornerRadius(pR, pR), style = Stroke(width = strokeW))
    }
  }
}

actual fun Modifier.liuliTabsLensEffect(
  enabled: Boolean,
  lensCenterX: () -> Float,
  lensCenterY: () -> Float,
  lensHalfWidth: () -> Float,
  lensHalfHeight: () -> Float,
  lensRadius: () -> Float,
  pressProgress: () -> Float,
  strength: () -> Float,
  highlightColor: Color,
  isDark: Boolean,
  landingGlow: () -> Float,
  magnify: Float,
  transparentLens: Boolean,
  bendScale: Float,
  shadowScale: Float,
): Modifier = composed {
  val cache = remember {
    object {
      var w: Int = -1
      var h: Int = -1
      var cx: Int = Int.MIN_VALUE
      var cy: Int = Int.MIN_VALUE
      var hw: Int = -1
      var hh: Int = -1
      var r: Int = -1
      var press: Int = -1
      var str: Int = -1
      var glow: Int = -1
      var colorArgb: Int = 0
      var dark: Boolean = false
      var effect: androidx.compose.ui.graphics.RenderEffect? = null
    }
  }
  this.graphicsLayer {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || liuliShaderCompileFailed) {
      renderEffect = null
      return@graphicsLayer
    }
    val str = strength()
    if (size.width < 2f || size.height < 2f || str <= 0.005f) {
      renderEffect = null
      return@graphicsLayer
    }
    val lcx = lensCenterX()
    val lcy = lensCenterY()
    val lhw = lensHalfWidth()
    val lhh = lensHalfHeight()
    val lr = lensRadius()
    val lp = pressProgress()
    val lg = landingGlow()
    val wi = size.width.roundToInt()
    val hi = size.height.roundToInt()
    val cxi = (lcx * 2f).roundToInt()
    val cyi = (lcy * 2f).roundToInt()
    val hwi = (lhw * 2f).roundToInt()
    val hhi = (lhh * 2f).roundToInt()
    val ri = (lr * 2f).roundToInt()
    val pi = (lp * 100f).roundToInt()
    val si = (str * 100f).roundToInt()
    val gi = (lg * 100f).roundToInt()
    val argb = highlightColor.toArgb()

    if (
      cache.effect == null ||
      cache.w != wi || cache.h != hi ||
      cache.cx != cxi || cache.cy != cyi ||
      cache.hw != hwi || cache.hh != hhi || cache.r != ri ||
      cache.press != pi || cache.str != si || cache.glow != gi ||
      cache.colorArgb != argb || cache.dark != isDark
    ) {
      val tracing = Trace.isEnabled()
      if (tracing) Trace.beginSection("Liuli.TabsLens.Build")
      val built = try {
        AndroidLiuliRenderEffectFactory.buildTabsLensEffect(
          widthPx = size.width,
          heightPx = size.height,
          lensCenterX = lcx,
          lensCenterY = lcy,
          lensHalfWidth = lhw,
          lensHalfHeight = lhh,
          lensRadius = lr,
          pressProgress = lp,
          strength = str,
          highlightColor = highlightColor,
          isDark = isDark,
          landingGlow = lg,
          magnify = magnify,
          transparentLens = transparentLens,
          bendScale = bendScale,
          shadowScale = shadowScale,
        )?.asComposeRenderEffect()
      } finally {
        if (tracing) Trace.endSection()
      }
      cache.w = wi; cache.h = hi
      cache.cx = cxi; cache.cy = cyi
      cache.hw = hwi; cache.hh = hhi; cache.r = ri
      cache.press = pi; cache.str = si; cache.glow = gi
      cache.colorArgb = argb; cache.dark = isDark
      cache.effect = built
    }
    renderEffect = cache.effect
  }
}

actual fun Modifier.liuliBadgeGlassEffect(
  enabled: Boolean,
  badgeCenterX: () -> Float,
  badgeCenterY: () -> Float,
  badgeHalfWidth: () -> Float,
  badgeHalfHeight: () -> Float,
  isDark: Boolean,
): Modifier = composed {
  val cache = remember {
    object {
      var w: Int = -1
      var h: Int = -1
      var cx: Int = Int.MIN_VALUE
      var cy: Int = Int.MIN_VALUE
      var hw: Int = -1
      var hh: Int = -1
      var dark: Boolean = false
      var effect: androidx.compose.ui.graphics.RenderEffect? = null
    }
  }
  this.graphicsLayer {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || liuliShaderCompileFailed) {
      renderEffect = null
      return@graphicsLayer
    }
    val hw = badgeHalfWidth()
    val hh = badgeHalfHeight()
    if (size.width < 2f || size.height < 2f || hw < 2f || hh < 2f) {
      renderEffect = null
      return@graphicsLayer
    }
    val cx = badgeCenterX()
    val cy = badgeCenterY()
    val wi = size.width.roundToInt()
    val hi = size.height.roundToInt()
    val cxi = (cx * 2f).roundToInt()
    val cyi = (cy * 2f).roundToInt()
    val hwi = (hw * 2f).roundToInt()
    val hhi = (hh * 2f).roundToInt()

    if (
      cache.effect == null ||
      cache.w != wi || cache.h != hi ||
      cache.cx != cxi || cache.cy != cyi ||
      cache.hw != hwi || cache.hh != hhi ||
      cache.dark != isDark
    ) {
      val tracing = Trace.isEnabled()
      if (tracing) Trace.beginSection("Liuli.BadgeGlass.Build")
      val built = try {
        AndroidLiuliRenderEffectFactory.buildBadgeGlassEffect(
          widthPx = size.width,
          heightPx = size.height,
          badgeCenterX = cx,
          badgeCenterY = cy,
          badgeHalfWidth = hw,
          badgeHalfHeight = hh,
          isDark = isDark,
        )?.asComposeRenderEffect()
      } finally {
        if (tracing) Trace.endSection()
      }
      cache.w = wi; cache.h = hi
      cache.cx = cxi; cache.cy = cyi
      cache.hw = hwi; cache.hh = hhi
      cache.dark = isDark
      cache.effect = built
    }
    renderEffect = cache.effect
  }
}

actual fun Modifier.liuliCheckboxCapEffect(
  enabled: Boolean,
  capCenterX: () -> Float,
  capCenterY: () -> Float,
  capHalf: () -> Float,
  capRadius: () -> Float,
  pressProgress: () -> Float,
  isDark: Boolean,
): Modifier = composed {
  val cache = remember {
    object {
      var w: Int = -1
      var h: Int = -1
      var cx: Int = Int.MIN_VALUE
      var cy: Int = Int.MIN_VALUE
      var ch: Int = -1
      var cr: Int = -1
      var press: Int = -1
      var dark: Boolean = false
      var effect: androidx.compose.ui.graphics.RenderEffect? = null
    }
  }
  this.graphicsLayer {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || liuliShaderCompileFailed) {
      renderEffect = null
      return@graphicsLayer
    }
    val ch = capHalf()
    if (size.width < 2f || size.height < 2f || ch < 2f) {
      renderEffect = null
      return@graphicsLayer
    }
    val cx = capCenterX()
    val cy = capCenterY()
    val cr = capRadius()
    val lp = pressProgress()
    val wi = size.width.roundToInt()
    val hi = size.height.roundToInt()
    val cxi = (cx * 2f).roundToInt()
    val cyi = (cy * 2f).roundToInt()
    val chi = (ch * 2f).roundToInt()
    val cri = (cr * 2f).roundToInt()
    val pi = (lp * 100f).roundToInt()

    if (
      cache.effect == null ||
      cache.w != wi || cache.h != hi ||
      cache.cx != cxi || cache.cy != cyi ||
      cache.ch != chi || cache.cr != cri ||
      cache.press != pi || cache.dark != isDark
    ) {
      val built = AndroidLiuliRenderEffectFactory.buildCheckboxCapEffect(
        widthPx = size.width,
        heightPx = size.height,
        capCenterX = cx,
        capCenterY = cy,
        capHalf = ch,
        capRadius = cr,
        pressProgress = lp,
        isDark = isDark,
      )?.asComposeRenderEffect()
      cache.w = wi; cache.h = hi
      cache.cx = cxi; cache.cy = cyi
      cache.ch = chi; cache.cr = cri
      cache.press = pi; cache.dark = isDark
      cache.effect = built
    }
    renderEffect = cache.effect
  }
}

actual fun Modifier.liuliSweepEffect(
  paramsProvider: (widthPx: Float, heightPx: Float) -> LiuliSweepShaderParams?,
): Modifier = this.graphicsLayer {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || size.width < 4f || size.height < 4f) {
    renderEffect = null
    return@graphicsLayer
  }
  val p = paramsProvider(size.width, size.height)
  renderEffect = p?.let { AndroidLiuliRenderEffectFactory.buildSweepEffect(it)?.asComposeRenderEffect() }
}

actual fun Modifier.liuliLayerBlur(radiusPx: () -> Float): Modifier = composed {
  val cache = remember {
    object {
      var lastBucket: Int = -1
      var lastEffect: androidx.compose.ui.graphics.RenderEffect? = null
    }
  }
  this.graphicsLayer {
    val r = radiusPx()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && r > 0.5f) {
      val bucket = (r * 4f).roundToInt()
      if (cache.lastBucket != bucket || cache.lastEffect == null) {
        cache.lastBucket = bucket
        cache.lastEffect = AndroidRenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP).asComposeRenderEffect()
      }
      renderEffect = cache.lastEffect
    } else {
      cache.lastBucket = -1
      cache.lastEffect = null
      renderEffect = null
    }
  }
}

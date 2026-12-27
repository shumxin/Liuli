package io.github.shumxin.liuli.core.optics

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropOffsetTracker
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.RetainLiuliBackdrop
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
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
    sdkInt = 35,
    hardwareAccelerated = true,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
    shaderCompileFailed = OhosSkslRegistry.compileFailed,
  )

  val needsBackdrop = resolvedBackdrop != null && tier == LiuliRenderTier.FullAgsl
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then OhosSearchGlassElement(stateProvider, blurRadius, resolvedBackdrop, tier, isDark, resolvedPerf)
}

private data class OhosSearchGlassElement(
  val stateProvider: () -> LiuliSearchGlassState,
  val blurRadius: Dp,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
) : ModifierNodeElement<OhosSearchGlassNode>() {
  override fun create(): OhosSearchGlassNode = OhosSearchGlassNode(this)
  override fun update(node: OhosSearchGlassNode) = node.updateParams(this)
  override fun InspectorInfo.inspectableProperties() { name = "liuliSearchGlass" }
}

private class OhosSearchGlassNode(
  private var params: OhosSearchGlassElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private val surfaceBox = OhosReusableSurface()
  private val offsetTracker = LiuliBackdropOffsetTracker { invalidateDraw() }
  private var subscribedBackdrop: LiuliBackdropState? = null
  private val contentRedrawnListener: () -> Unit = { if (isAttached) invalidateDraw() }

  private fun activeBackdrop(): LiuliBackdropState? =
    if (params.tier == LiuliRenderTier.FullAgsl) params.backdrop else null

  private fun syncBackdrop() {
    val next = activeBackdrop()
    offsetTracker.updateBackdrop(next)
    if (subscribedBackdrop !== next) {
      subscribedBackdrop?.removeContentRedrawnListener(contentRedrawnListener)
      subscribedBackdrop = next
      next?.addContentRedrawnListener(contentRedrawnListener)
    }
  }

  fun updateParams(newParams: OhosSearchGlassElement) {
    params = newParams
    if (isAttached) syncBackdrop()
  }

  override fun onAttach() = syncBackdrop()

  override fun onDetach() {
    subscribedBackdrop?.removeContentRedrawnListener(contentRedrawnListener)
    subscribedBackdrop = null
    offsetTracker.detach()
    surfaceBox.clear()
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) =
    offsetTracker.onConsumerPositioned(coordinates)

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) { drawContent(); return }
    val g = params.stateProvider()
    val rendered = if (params.tier == LiuliRenderTier.FullAgsl) drawSkslSearch(g) else false
    if (!rendered) drawFallbackSearch(g)
    drawContent()
  }

  private fun ContentDrawScope.drawSkslSearch(g: LiuliSearchGlassState): Boolean {
    val effect = OhosSkslRegistry.searchGlassEffect ?: return false
    val rawBlurPx = params.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val padXPx = ceil(38.dp.toPx())
    val padTopPx = ceil(16.dp.toPx())
    val padBottomPx = ceil(54.dp.toPx())
    val totalW = size.width + padXPx * 2f
    val totalH = size.height + padTopPx + padBottomPx

    val sampleBackdrop = params.backdrop?.takeUnless { it.isRecording }
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) sampleBackdrop.offsetToConsumer(coords) else null
    if (activeBackdrop() != null) offsetTracker.recordDrawnOffset(relativeOffset)

    val fallbackBg = if (params.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)
    val contentShader = surfaceBox.obtainBackdropCropShader(
      picture = sampleBackdrop?.platformBuffer?.picture,
      relativeOffset = relativeOffset,
      padX = padXPx,
      padY = padTopPx,
      paddedW = totalW,
      paddedH = totalH,
      blurRadiusPx = blurPx,
      rasterScale = resolveAdaptiveBackdropRasterScale(blurPx, totalW * totalH, params.performanceMode.inputScale),
      fallbackColor = fallbackBg,
    )

    val builder = RuntimeShaderBuilder(effect)
    val builtShader = try {
      builder.uniform("contentSize", totalW, totalH)
      builder.uniform("layerOffset", padXPx, padTopPx)
      builder.uniform("bodyRect", g.bodyCx, g.bodyCy, g.bodyHx, g.bodyHy)
      builder.uniform("bodyRadius", g.bodyRadius)
      builder.uniform("restHeight", g.restHeightPx)
      val count = g.droplets.size.coerceAtMost(4)
      builder.uniform("dropCount", count)
      for (i in 0 until 4) {
        val d = g.droplets.getOrNull(i)
        val name = "drop$i"
        if (d != null) builder.uniform(name, d.cx, d.cy, d.radius, d.softness)
        else builder.uniform(name, 99999f, 99999f, 0f, 0f)
      }
      builder.uniform("tintAlpha", g.tintAlpha.coerceIn(0f, 1f))
      if (g.tintColor != Color.Unspecified) {
        builder.uniform("tintColor", g.tintColor.red, g.tintColor.green, g.tintColor.blue, 1f)
      } else {
        builder.uniform("tintColor", 0f, 0f, 0f, 0f)
      }
      builder.uniform("isDark", if (params.isDark) 1f else 0f)
      builder.child("content", contentShader)
      builder.makeShader()
    } finally {
      builder.closeQuietly()
    }

    val drawPaint = Paint().apply { shader = builtShader }
    val nc = drawContext.canvas.nativeCanvas
    try {
      nc.save()
      nc.translate(-padXPx, -padTopPx)
      nc.drawRect(Rect.makeWH(totalW, totalH), drawPaint)
      nc.restore()
    } finally {
      drawPaint.closeQuietly()
      builtShader.closeQuietly()
    }
    return true
  }

  private fun ContentDrawScope.drawFallbackSearch(g: LiuliSearchGlassState) {
    val fill = if (g.tintColor != Color.Unspecified) g.tintColor.copy(alpha = g.tintAlpha.coerceIn(0.65f, 0.96f))
    else if (params.isDark) Color(0xFF1A1C24).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f)
    val border = if (params.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.11f)
    val strokeW = max(1f, 0.85.dp.toPx())
    val bR = min(g.bodyRadius, min(g.bodyHx, g.bodyHy))
    drawRoundRect(color = fill, topLeft = Offset(g.bodyCx - g.bodyHx, g.bodyCy - g.bodyHy), size = Size(g.bodyHx * 2f, g.bodyHy * 2f), cornerRadius = CornerRadius(bR, bR))
    drawRoundRect(color = border, topLeft = Offset(g.bodyCx - g.bodyHx, g.bodyCy - g.bodyHy), size = Size(g.bodyHx * 2f, g.bodyHy * 2f), cornerRadius = CornerRadius(bR, bR), style = Stroke(width = strokeW))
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
    sdkInt = 35,
    hardwareAccelerated = true,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
    shaderCompileFailed = OhosSkslRegistry.compileFailed,
  )

  val needsBackdrop = resolvedBackdrop != null && tier == LiuliRenderTier.FullAgsl
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then OhosStretchGlassElement(stateProvider, blurRadius, resolvedBackdrop, tier, isDark, resolvedPerf)
}

private data class OhosStretchGlassElement(
  val stateProvider: () -> LiuliStretchGlassState,
  val blurRadius: Dp,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
) : ModifierNodeElement<OhosStretchGlassNode>() {
  override fun create(): OhosStretchGlassNode = OhosStretchGlassNode(this)
  override fun update(node: OhosStretchGlassNode) = node.updateParams(this)
  override fun InspectorInfo.inspectableProperties() { name = "liuliStretchGlass" }
}

private class OhosStretchGlassNode(
  private var params: OhosStretchGlassElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private val surfaceBox = OhosReusableSurface()
  private val offsetTracker = LiuliBackdropOffsetTracker { invalidateDraw() }
  private var subscribedBackdrop: LiuliBackdropState? = null
  private val contentRedrawnListener: () -> Unit = { if (isAttached) invalidateDraw() }

  private fun activeBackdrop(): LiuliBackdropState? =
    if (params.tier == LiuliRenderTier.FullAgsl) params.backdrop else null

  private fun syncBackdrop() {
    val next = activeBackdrop()
    offsetTracker.updateBackdrop(next)
    if (subscribedBackdrop !== next) {
      subscribedBackdrop?.removeContentRedrawnListener(contentRedrawnListener)
      subscribedBackdrop = next
      next?.addContentRedrawnListener(contentRedrawnListener)
    }
  }

  fun updateParams(newParams: OhosStretchGlassElement) {
    params = newParams
    if (isAttached) syncBackdrop()
  }

  override fun onAttach() = syncBackdrop()

  override fun onDetach() {
    subscribedBackdrop?.removeContentRedrawnListener(contentRedrawnListener)
    subscribedBackdrop = null
    offsetTracker.detach()
    surfaceBox.clear()
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) =
    offsetTracker.onConsumerPositioned(coordinates)

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) { drawContent(); return }
    val g = params.stateProvider()
    val rendered = if (params.tier == LiuliRenderTier.FullAgsl) drawSkslStretch(g) else false
    if (!rendered) drawFallbackStretch(g)
    drawContent()
  }

  private fun ContentDrawScope.drawSkslStretch(g: LiuliStretchGlassState): Boolean {
    val effect = OhosSkslRegistry.stretchPopupEffect ?: return false
    val rawBlurPx = params.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val padPx = ceil(blurPx * 0.75f + 6f).coerceIn(10f, 28f)
    val paddedW = size.width + padPx * 2f
    val paddedH = size.height + padPx * 2f

    val sampleBackdrop = params.backdrop?.takeUnless { it.isRecording }
    val coords = offsetTracker.consumerCoordinates
    val relativeOffset = if (sampleBackdrop != null && coords != null) sampleBackdrop.offsetToConsumer(coords) else null
    if (activeBackdrop() != null) offsetTracker.recordDrawnOffset(relativeOffset)

    val fallbackBg = if (params.isDark) Color(0xFF10131C) else Color(0xFFF2F2F5)
    val contentShader = surfaceBox.obtainBackdropCropShader(
      picture = sampleBackdrop?.platformBuffer?.picture,
      relativeOffset = relativeOffset,
      padX = padPx,
      padY = padPx,
      paddedW = paddedW,
      paddedH = paddedH,
      blurRadiusPx = blurPx,
      rasterScale = resolveAdaptiveBackdropRasterScale(blurPx, paddedW * paddedH, params.performanceMode.inputScale),
      fallbackColor = fallbackBg,
    )

    val builder = RuntimeShaderBuilder(effect)
    val builtShader = try {
      builder.uniform("contentSize", paddedW, paddedH)
      builder.uniform("resolution", size.width, size.height)
      builder.uniform("layerOffset", padPx, padPx)
      builder.uniform("triggerRect", g.triggerCx, g.triggerCy, g.triggerHx, g.triggerHy)
      builder.uniform("triggerRadius", g.triggerRadius)
      builder.uniform("panelRect", g.panelCx, g.panelCy, g.panelHx, g.panelHy)
      builder.uniform("panelRadius", g.panelRadius)
      builder.uniform("neckSoftness", g.neckSoftness)
      builder.uniform("neckWidth", g.neckWidth)
      builder.uniform("panelActive", g.panelActive.coerceIn(0f, 2f))
      builder.uniform("cardMix", g.cardMix.coerceIn(0f, 1f))
      builder.uniform("isDark", if (params.isDark) 1f else 0f)
      builder.uniform("shadowStrength", g.shadowStrength.coerceIn(0f, 1f))
      builder.uniform("pressGlow", g.pressGlow.coerceIn(0f, 1f))
      builder.child("content", contentShader)
      builder.makeShader()
    } finally {
      builder.closeQuietly()
    }

    val drawPaint = Paint().apply { shader = builtShader }
    val nc = drawContext.canvas.nativeCanvas
    try {
      nc.save()
      nc.translate(-padPx, -padPx)
      nc.drawRect(Rect.makeWH(paddedW, paddedH), drawPaint)
      nc.restore()
    } finally {
      drawPaint.closeQuietly()
      builtShader.closeQuietly()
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

private inline fun ContentDrawScope.drawReusableContentEffect(
  effect: org.jetbrains.skia.RuntimeEffect,
  w: Float,
  h: Float,
  surfBox: OhosReusableSurface,
  populate: (RuntimeShaderBuilder) -> Unit,
) {
  val surf = surfBox.obtain(w.toInt(), h.toInt())
  val sc = surf.canvas
  sc.clear(0x00000000)
  val prev = drawContext.canvas
  drawContext.canvas = sc.asComposeCanvas()
  try {
    drawContent()
  } finally {
    drawContext.canvas = prev
  }
  val snap = surf.makeImageSnapshot()
  val contentShader = try {
    snap.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR, null)
  } finally {
    snap.closeQuietly()
  }
  val builder = RuntimeShaderBuilder(effect)
  val builtShader = try {
    populate(builder)
    builder.child("content", contentShader)
    builder.makeShader()
  } finally {
    builder.closeQuietly()
    contentShader.closeQuietly()
  }
  val drawPaint = Paint().apply { shader = builtShader }
  try {
    drawContext.canvas.nativeCanvas.drawRect(Rect.makeWH(w, h), drawPaint)
  } finally {
    drawPaint.closeQuietly()
    builtShader.closeQuietly()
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
  val surfBox = remember { OhosReusableSurface() }
  DisposableEffect(surfBox) {
    onDispose { surfBox.clear() }
  }
  drawWithContent {
    val eff = OhosSkslRegistry.tabsLensEffect
    val str = strength()
    val w = size.width
    val h = size.height
    if (!enabled || eff == null || w < 4f || h < 4f || str <= 0.005f) {
      drawContent()
      return@drawWithContent
    }
    drawReusableContentEffect(eff, w, h, surfBox) { builder ->
      builder.uniform("resolution", w, h)
      builder.uniform("lensCenter", lensCenterX(), lensCenterY())
      builder.uniform("lensHalfSize", lensHalfWidth(), lensHalfHeight())
      builder.uniform("lensRadius", lensRadius())
      builder.uniform("pressProgress", pressProgress().coerceIn(0f, 1f))
      builder.uniform("strength", str.coerceIn(0f, 1f))
      builder.uniform("highlightColor", highlightColor.red, highlightColor.green, highlightColor.blue, highlightColor.alpha)
      builder.uniform("isDark", if (isDark) 1f else 0f)
      builder.uniform("landingGlow", landingGlow().coerceIn(0f, 1f))
      builder.uniform("magnify", magnify.coerceIn(0f, 0.25f))
      builder.uniform("transparentLens", if (transparentLens) 1f else 0f)
      builder.uniform("bendScale", bendScale.coerceIn(0f, 1.5f))
      builder.uniform("shadowScale", shadowScale.coerceIn(0f, 1.5f))
    }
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
  val surfBox = remember { OhosReusableSurface() }
  DisposableEffect(surfBox) {
    onDispose { surfBox.clear() }
  }
  drawWithContent {
    val eff = OhosSkslRegistry.badgeGlassEffect
    val w = size.width
    val h = size.height
    val hw = badgeHalfWidth()
    val hh = badgeHalfHeight()
    if (!enabled || eff == null || w < 4f || h < 4f || hw < 2f || hh < 2f) {
      drawContent()
      return@drawWithContent
    }
    drawReusableContentEffect(eff, w, h, surfBox) { builder ->
      builder.uniform("resolution", w, h)
      builder.uniform("badgeCenter", badgeCenterX(), badgeCenterY())
      builder.uniform("badgeHalfSize", hw, hh)
      builder.uniform("isDark", if (isDark) 1f else 0f)
    }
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
  val surfBox = remember { OhosReusableSurface() }
  DisposableEffect(surfBox) {
    onDispose { surfBox.clear() }
  }
  drawWithContent {
    val eff = OhosSkslRegistry.checkboxCapEffect
    val w = size.width
    val h = size.height
    val ch = capHalf()
    if (!enabled || eff == null || w < 4f || h < 4f || ch < 2f) {
      drawContent()
      return@drawWithContent
    }
    drawReusableContentEffect(eff, w, h, surfBox) { builder ->
      builder.uniform("resolution", w, h)
      builder.uniform("capCenter", capCenterX(), capCenterY())
      builder.uniform("capHalf", ch)
      builder.uniform("capRadius", capRadius())
      builder.uniform("pressProgress", pressProgress().coerceIn(0f, 1f))
      builder.uniform("isDark", if (isDark) 1f else 0f)
    }
  }
}

actual fun Modifier.liuliSweepEffect(
  paramsProvider: (widthPx: Float, heightPx: Float) -> LiuliSweepShaderParams?,
): Modifier = composed {
  val surfBox = remember { OhosReusableSurface() }
  DisposableEffect(surfBox) {
    onDispose { surfBox.clear() }
  }
  drawWithContent {
    val eff = OhosSkslRegistry.sweepWaveEffect
    val w = size.width
    val h = size.height
    val p = if (eff != null && w >= 4f && h >= 4f) paramsProvider(w, h) else null
    if (eff == null || p == null || p.paletteOklab.size < 21 || p.aheadOklab.size < 3 || p.behindOklab.size < 3 || p.rimLumps.size < 21) {
      drawContent()
      return@drawWithContent
    }
    drawReusableContentEffect(eff, w, h, surfBox) { builder ->
      builder.uniform("uSizePx", p.widthPx, p.heightPx)
      builder.uniform("uSizePt", p.widthPt.coerceAtLeast(1f), p.heightPt.coerceAtLeast(1f))
      builder.uniform("uFlip", if (p.flipX) 1f else 0f, if (p.flipY) 1f else 0f)
      builder.uniform("uFront0", p.ox, p.oy, p.spine, p.radius)
      builder.uniform("uFront1", p.squash, p.time, p.energy, p.swell)
      builder.uniform("uFront2", p.gravity, p.glow, p.clearRadius, p.rim)
      builder.uniform("uFront3", p.tilt, if (p.isRing) 1f else 0f, p.hold, p.hairClearRadius)
      builder.uniform("uLens", p.amplitude, p.lensWidth, p.aberration, p.blur)
      builder.uniform("uBlur", p.blurAhead, p.blurBehind, p.lead, p.tail)
      builder.uniform("uBand", p.strength, p.rimWidth, p.rimSoftness, p.cornerRadius)
      builder.uniform("uRim", p.rimUnevenness, p.rimPulse, p.hairlineWidth, p.hairlineOpacity)
      builder.uniform("uFlags", p.hairlineWhite, if (p.isLightSurface) 1f else 0f)
      val pal = p.paletteOklab
      builder.uniform("uPal0", pal[0], pal[1], pal[2])
      builder.uniform("uPal1", pal[3], pal[4], pal[5])
      builder.uniform("uPal2", pal[6], pal[7], pal[8])
      builder.uniform("uPal3", pal[9], pal[10], pal[11])
      builder.uniform("uPal4", pal[12], pal[13], pal[14])
      builder.uniform("uPal5", pal[15], pal[16], pal[17])
      builder.uniform("uPal6", pal[18], pal[19], pal[20])
      builder.uniform("uAhead", p.aheadOklab[0], p.aheadOklab[1], p.aheadOklab[2])
      builder.uniform("uBehind", p.behindOklab[0], p.behindOklab[1], p.behindOklab[2])
      val l = p.rimLumps
      builder.uniform("uLump0", l[0], l[1], l[2])
      builder.uniform("uLump1", l[3], l[4], l[5])
      builder.uniform("uLump2", l[6], l[7], l[8])
      builder.uniform("uLump3", l[9], l[10], l[11])
      builder.uniform("uLump4", l[12], l[13], l[14])
      builder.uniform("uLump5", l[15], l[16], l[17])
      builder.uniform("uLump6", l[18], l[19], l[20])
    }
  }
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
    if (r > 0.5f) {
      val bucket = (r * 4f).roundToInt()
      if (cache.lastBucket != bucket || cache.lastEffect == null) {
        cache.lastBucket = bucket
        cache.lastEffect = ImageFilter.makeBlur(r, r, FilterTileMode.CLAMP).asComposeRenderEffect()
      }
      renderEffect = cache.lastEffect
    } else {
      cache.lastBucket = -1
      cache.lastEffect = null
      renderEffect = null
    }
  }
}

package io.github.shumxin.liuli.core.optics

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropOffsetTracker
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.RetainLiuliBackdrop
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Single budding circular droplet in local coordinates of [Modifier.liuliSearchGlass].
 */
@Immutable
data class LiuliSearchDropletRender(
  val cx: Float,
  val cy: Float,
  val radius: Float,
  val softness: Float,
)

/**
 * Live geometric snapshot (in local px) for [Modifier.liuliSearchGlass], evaluated in the draw
 * phase so the search bar and up to 4 budding layer droplets render as one unified metaball body.
 */
@Immutable
data class LiuliSearchGlassState(
  val bodyCx: Float,
  val bodyCy: Float,
  val bodyHx: Float,
  val bodyHy: Float,
  val bodyRadius: Float,
  val restHeightPx: Float,
  val droplets: List<LiuliSearchDropletRender>,
  val tintAlpha: Float,
  val tintColor: Color = Color.Unspecified,
)

/**
 * Draws the unified `GlassSearch` metaball body (`[searchField ∪ 0..4 budding droplets]`) with
 * Card-style flush diffuse ambient shadow, `3.5dp` frost, vivid `2×` saturation, quarter-strength
 * inner bevel & top reflection, and crisp `0.85dp` outer hairline.
 */
fun Modifier.liuliSearchGlass(
  stateProvider: () -> LiuliSearchGlassState,
  blurRadius: Dp = 3.5.dp,
  backdrop: LiuliBackdropState? = null,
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
    shaderCompileFailed = LiuliRenderEffectFactory.agslCompileFailed,
  )

  val needsBackdrop = resolvedBackdrop != null && tier == LiuliRenderTier.FullAgsl
  RetainLiuliBackdrop(if (needsBackdrop) resolvedBackdrop else null)

  this then LiuliSearchGlassElement(
    stateProvider = stateProvider,
    blurRadius = blurRadius,
    backdrop = resolvedBackdrop,
    tier = tier,
    isDark = isDark,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
  )
}

private data class LiuliSearchGlassElement(
  val stateProvider: () -> LiuliSearchGlassState,
  val blurRadius: Dp,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
  val accessibility: LiuliAccessibility,
) : ModifierNodeElement<LiuliSearchGlassNode>() {

  override fun create(): LiuliSearchGlassNode = LiuliSearchGlassNode(this)

  override fun update(node: LiuliSearchGlassNode) {
    node.updateParams(this)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liuliSearchGlass"
    properties["tier"] = tier
    properties["isDark"] = isDark
  }
}

private class LiuliSearchGlassNode(
  private var params: LiuliSearchGlassElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private var glassLayer: GraphicsLayer? = null
  private val offsetTracker = LiuliBackdropOffsetTracker { invalidateDraw() }

  private fun activeBackdrop(): LiuliBackdropState? =
    if (params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      params.backdrop
    } else {
      null
    }

  fun updateParams(newParams: LiuliSearchGlassElement) {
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
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    offsetTracker.onConsumerPositioned(coordinates)
  }

  override fun ContentDrawScope.draw() {
    if (size.width <= 1f || size.height <= 1f) {
      drawContent()
      return
    }
    val g = params.stateProvider()
    val rendered = if (
      params.tier == LiuliRenderTier.FullAgsl &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
      drawAgslSearch(g)
    } else {
      false
    }
    if (!rendered) {
      drawFallbackSearch(g)
    }
    drawContent()
  }

  private fun ContentDrawScope.drawAgslSearch(g: LiuliSearchGlassState): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val layer = glassLayer ?: return false

    val scale = params.performanceMode.inputScale.coerceIn(0.5f, 1f)
    val rawBlurPx = params.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx

    // Generous bleed margin matching GlassSearch's Card-style flush shadow (34dp near / 51dp far)
    val padXPx = ceil(38.dp.toPx()).toInt()
    val padTopPx = ceil(16.dp.toPx()).toInt()
    val padBottomPx = ceil(54.dp.toPx()).toInt()
    val totalW = size.width + padXPx * 2f
    val totalH = size.height + padTopPx + padBottomPx
    val isIdentity = scale >= 0.99f
    val scaledW = if (isIdentity) max(2, ceil(totalW).toInt()) else max(2, ceil(totalW * scale).roundToInt())
    val scaledH = if (isIdentity) max(2, ceil(totalH).toInt()) else max(2, ceil(totalH * scale).roundToInt())

    val effect = LiuliRenderEffectFactory.buildSearchGlassEffect(
      contentWidthPx = scaledW.toFloat(),
      contentHeightPx = scaledH.toFloat(),
      layerOffsetX = padXPx.toFloat(),
      layerOffsetY = padTopPx.toFloat(),
      blurRadiusPx = blurPx * scale,
      bodyCx = g.bodyCx,
      bodyCy = g.bodyCy,
      bodyHx = g.bodyHx,
      bodyHy = g.bodyHy,
      bodyRadius = g.bodyRadius,
      restHeightPx = g.restHeightPx,
      droplets = g.droplets,
      tintAlpha = g.tintAlpha,
      tintColor = g.tintColor,
      isDark = params.isDark,
      inputScale = scale,
    ) ?: return false

    layer.renderEffect = effect

    val sampleBackdrop = params.backdrop?.takeUnless { it.isRecording }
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
    val fallbackBg = if (params.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)

    layer.record(size = IntSize(scaledW, scaledH)) {
      if (sourceLayer != null && relativeOffset != null) {
        if (isIdentity) {
          translate(
            left = -(relativeOffset.x - padXPx.toFloat()),
            top = -(relativeOffset.y - padTopPx.toFloat()),
          ) {
            drawLayer(sourceLayer)
          }
        } else {
          scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero) {
            translate(
              left = -(relativeOffset.x - padXPx.toFloat()),
              top = -(relativeOffset.y - padTopPx.toFloat()),
            ) {
              drawLayer(sourceLayer)
            }
          }
        }
      } else {
        drawRect(fallbackBg)
      }
    }

    if (isIdentity) {
      layer.topLeft = IntOffset(-padXPx, -padTopPx)
      drawLayer(layer)
    } else {
      layer.topLeft = IntOffset.Zero
      translate(left = -padXPx.toFloat(), top = -padTopPx.toFloat()) {
        scale(scaleX = 1f / scale, scaleY = 1f / scale, pivot = Offset.Zero) {
          drawLayer(layer)
        }
      }
    }
    return true
  }

  private fun ContentDrawScope.drawFallbackSearch(g: LiuliSearchGlassState) {
    val fill = if (g.tintColor != Color.Unspecified) {
      g.tintColor.copy(alpha = g.tintAlpha.coerceIn(0.65f, 0.96f))
    } else if (params.isDark) {
      Color(0xFF1A1C24).copy(alpha = 0.88f)
    } else {
      Color.White.copy(alpha = 0.90f)
    }
    val border = if (params.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.11f)
    val strokeW = max(1f, 0.85.dp.toPx())

    val bLeft = g.bodyCx - g.bodyHx
    val bTop = g.bodyCy - g.bodyHy
    val bSize = Size(g.bodyHx * 2f, g.bodyHy * 2f)
    val bR = min(g.bodyRadius, min(g.bodyHx, g.bodyHy))
    drawRoundRect(color = fill, topLeft = Offset(bLeft, bTop), size = bSize, cornerRadius = CornerRadius(bR, bR))
    drawRoundRect(
      color = border,
      topLeft = Offset(bLeft, bTop),
      size = bSize,
      cornerRadius = CornerRadius(bR, bR),
      style = Stroke(width = strokeW),
    )

    g.droplets.forEach { d ->
      if (d.radius > 1f) {
        drawCircle(color = fill, radius = d.radius, center = Offset(d.cx, d.cy))
        drawCircle(color = border, radius = d.radius, center = Offset(d.cx, d.cy), style = Stroke(width = strokeW))
      }
    }
  }
}

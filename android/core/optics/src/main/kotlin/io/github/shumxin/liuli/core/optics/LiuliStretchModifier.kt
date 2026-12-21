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
 * Live geometric & optical snapshot (in local px) for [Modifier.liuliStretchGlass], evaluated
 * in the draw phase so the trigger, thinning liquid neck, and emerging dropdown panel render
 * as one seamless metaball body at 60/120fps.
 */
@Immutable
data class LiuliStretchGlassState(
  val triggerCx: Float,
  val triggerCy: Float,
  val triggerHx: Float,
  val triggerHy: Float,
  val triggerRadius: Float,
  val panelCx: Float,
  val panelCy: Float,
  val panelHx: Float,
  val panelHy: Float,
  val panelRadius: Float,
  val neckSoftness: Float,
  val neckWidth: Float,
  val panelActive: Float,
  val cardMix: Float,
  val shadowStrength: Float,
  val pressGlow: Float = 0f,
)

/**
 * Draws a unified Liquid Glass metaball field spanning `[trigger ∪ liquid neck ∪ dropdown panel]`
 * powered by [LiuliShaders.LIULI_STRETCH_POPUP_AGSL] on API 33+ and a crisp layered fallback on
 * API 26–32 / ReduceTransparency.
 */
fun Modifier.liuliStretchGlass(
  stateProvider: () -> LiuliStretchGlassState,
  blurRadius: Dp = 8.dp,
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

  this then LiuliStretchGlassElement(
    stateProvider = stateProvider,
    blurRadius = blurRadius,
    backdrop = resolvedBackdrop,
    tier = tier,
    isDark = isDark,
    performanceMode = resolvedPerf,
    accessibility = resolvedA11y,
  )
}

private data class LiuliStretchGlassElement(
  val stateProvider: () -> LiuliStretchGlassState,
  val blurRadius: Dp,
  val backdrop: LiuliBackdropState?,
  val tier: LiuliRenderTier,
  val isDark: Boolean,
  val performanceMode: LiuliPerformanceMode,
  val accessibility: LiuliAccessibility,
) : ModifierNodeElement<LiuliStretchGlassNode>() {

  override fun create(): LiuliStretchGlassNode = LiuliStretchGlassNode(this)

  override fun update(node: LiuliStretchGlassNode) {
    node.updateParams(this)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liuliStretchGlass"
    properties["tier"] = tier
    properties["isDark"] = isDark
  }
}

private class LiuliStretchGlassNode(
  private var params: LiuliStretchGlassElement,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private var glassLayer: GraphicsLayer? = null
  private val offsetTracker = LiuliBackdropOffsetTracker { invalidateDraw() }

  private fun activeBackdrop(): LiuliBackdropState? =
    if (params.tier == LiuliRenderTier.FullAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      params.backdrop
    } else {
      null
    }

  fun updateParams(newParams: LiuliStretchGlassElement) {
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
      drawAgslStretch(g)
    } else {
      false
    }
    if (!rendered) {
      drawFallbackStretch(g)
    }
    drawContent()
  }

  private fun ContentDrawScope.drawAgslStretch(g: LiuliStretchGlassState): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val layer = glassLayer ?: return false

    val scale = params.performanceMode.inputScale.coerceIn(0.5f, 1f)
    val rawBlurPx = params.blurRadius.toPx()
    val blurPx = if (params.performanceMode == LiuliPerformanceMode.Performance) rawBlurPx * 0.72f else rawBlurPx
    val padPx = ceil(blurPx * 0.75f + 4f).coerceIn(8f, 28f)
    val isIdentity = scale >= 0.99f
    val padInt = padPx.toInt()
    val effectivePad = if (isIdentity) padInt.toFloat() else padPx
    val scaledW = if (isIdentity) {
      max(2, ceil(size.width).toInt() + padInt * 2)
    } else {
      max(2, ceil((size.width + effectivePad * 2f) * scale).roundToInt())
    }
    val scaledH = if (isIdentity) {
      max(2, ceil(size.height).toInt() + padInt * 2)
    } else {
      max(2, ceil((size.height + effectivePad * 2f) * scale).roundToInt())
    }

    val effect = LiuliRenderEffectFactory.buildStretchPopupEffect(
      contentWidthPx = scaledW.toFloat(),
      contentHeightPx = scaledH.toFloat(),
      resolutionWidthPx = size.width * scale,
      resolutionHeightPx = size.height * scale,
      layerOffsetPx = effectivePad * scale,
      blurRadiusPx = blurPx * scale,
      triggerCx = g.triggerCx,
      triggerCy = g.triggerCy,
      triggerHx = g.triggerHx,
      triggerHy = g.triggerHy,
      triggerRadius = g.triggerRadius,
      panelCx = g.panelCx,
      panelCy = g.panelCy,
      panelHx = g.panelHx,
      panelHy = g.panelHy,
      panelRadius = g.panelRadius,
      neckSoftness = g.neckSoftness,
      neckWidth = g.neckWidth,
      panelActive = g.panelActive,
      cardMix = g.cardMix,
      isDark = params.isDark,
      shadowStrength = g.shadowStrength,
      pressGlow = g.pressGlow,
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
    val fallbackBg = if (params.isDark) Color(0xFF10131C) else Color(0xFFF2F2F5)

    layer.record(size = IntSize(scaledW, scaledH)) {
      if (sourceLayer != null && relativeOffset != null) {
        if (isIdentity) {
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
      } else {
        drawRect(fallbackBg)
      }
    }

    if (isIdentity) {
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
    return true
  }

  private fun ContentDrawScope.drawFallbackStretch(g: LiuliStretchGlassState) {
    val fill = if (params.isDark) Color(0xFF1E222E).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f)
    val border = if (params.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.10f)
    val strokeW = max(1f, 0.75.dp.toPx())

    // Single-shape Morph / Grow mode (`panelActive > 1.5f`)
    if (g.panelActive > 1.5f) {
      if (g.panelHx > 1f && g.panelHy > 1f) {
        val pLeft = g.panelCx - g.panelHx
        val pTop = g.panelCy - g.panelHy
        val pSize = Size(g.panelHx * 2f, g.panelHy * 2f)
        val pR = min(g.panelRadius, min(g.panelHx, g.panelHy))
        drawRoundRect(color = fill, topLeft = Offset(pLeft, pTop), size = pSize, cornerRadius = CornerRadius(pR, pR))
        drawRoundRect(
          color = border,
          topLeft = Offset(pLeft, pTop),
          size = pSize,
          cornerRadius = CornerRadius(pR, pR),
          style = Stroke(width = strokeW),
        )
      }
      return
    }

    // Trigger capsule
    val tLeft = g.triggerCx - g.triggerHx
    val tTop = g.triggerCy - g.triggerHy
    val tSize = Size(g.triggerHx * 2f, g.triggerHy * 2f)
    val tR = min(g.triggerRadius, min(g.triggerHx, g.triggerHy))
    drawRoundRect(color = fill, topLeft = Offset(tLeft, tTop), size = tSize, cornerRadius = CornerRadius(tR, tR))
    drawRoundRect(
      color = border,
      topLeft = Offset(tLeft, tTop),
      size = tSize,
      cornerRadius = CornerRadius(tR, tR),
      style = Stroke(width = strokeW),
    )

    // Emerging panel + subtle bridge while attached
    if (g.panelActive > 0.01f && g.panelHx > 1f && g.panelHy > 1f) {
      if (g.neckSoftness > 4f) {
        val bridgeHalfW = max(g.neckWidth * 0.55f, 8f)
        val bridgeTop = g.triggerCy + g.triggerHy * 0.4f
        val bridgeBottom = g.panelCy - g.panelHy * 0.4f
        if (bridgeBottom > bridgeTop) {
          drawRect(
            color = fill,
            topLeft = Offset(g.triggerCx - bridgeHalfW, bridgeTop),
            size = Size(bridgeHalfW * 2f, bridgeBottom - bridgeTop),
          )
        }
      }
      val pLeft = g.panelCx - g.panelHx
      val pTop = g.panelCy - g.panelHy
      val pSize = Size(g.panelHx * 2f, g.panelHy * 2f)
      val pR = min(g.panelRadius, min(g.panelHx, g.panelHy))
      drawRoundRect(color = fill, topLeft = Offset(pLeft, pTop), size = pSize, cornerRadius = CornerRadius(pR, pR))
      drawRoundRect(
        color = border,
        topLeft = Offset(pLeft, pTop),
        size = pSize,
        cornerRadius = CornerRadius(pR, pR),
        style = Stroke(width = strokeW),
      )
    }
  }
}

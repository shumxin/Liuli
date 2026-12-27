package io.github.shumxin.liuli.core.backdrop

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.os.Trace
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import kotlin.math.ceil
import kotlin.math.roundToInt

data class LiuliSharedBlurredBackdrop(
  val renderNode: RenderNode,
  val scale: Float,
  val blurBucketPx: Int,
)

private class CachedBlurLayerEntry(
  val blurBucketPx: Int,
  val scale: Float,
  val blurInnerNode: RenderNode,
  val blurLayerNode: RenderNode,
  var recordedGeneration: Long = -1L,
  var sourceWidth: Int = 0,
  var sourceHeight: Int = 0,
  var lastUsedTick: Long = 0L,
)

actual class LiuliPlatformBackdropBuffer actual constructor() {
  var renderNode: RenderNode? = null
    internal set
  var width: Int = 0
    internal set
  var height: Int = 0
    internal set
  var generation: Long = 0L
    internal set
  var isStaticBackdrop: Boolean = false
    internal set

  private var useTick: Long = 0L
  private val blurLayers = ArrayList<CachedBlurLayerEntry>(3)

  actual val hasContent: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
      renderNode?.hasDisplayList() == true &&
      width > 0 &&
      height > 0

  @RequiresApi(Build.VERSION_CODES.S)
  fun obtainBlurredLayer(blurPx: Float): LiuliSharedBlurredBackdrop? {
    val src = renderNode ?: return null
    if (!hasContent || blurPx <= 2f || width > 4096 || height > 4096) return null

    val bucketPx = ((blurPx / 6f).roundToInt() * 6).coerceIn(6, 120)
    val blurScale = when {
      bucketPx >= 42 -> 0.30f
      bucketPx >= 16 -> 0.44f
      else -> 0.56f
    }

    var entry: CachedBlurLayerEntry? = null
    for (i in 0 until blurLayers.size) {
      val e = blurLayers[i]
      if (e.blurBucketPx == bucketPx) {
        entry = e
        break
      }
    }

    if (entry == null) {
      if (blurLayers.size >= 3) {
        var evictIdx = 0
        var oldest = blurLayers[0].lastUsedTick
        for (i in 1 until blurLayers.size) {
          if (blurLayers[i].lastUsedTick < oldest) {
            oldest = blurLayers[i].lastUsedTick
            evictIdx = i
          }
        }
        releaseBlurEntry(blurLayers.removeAt(evictIdx))
      }
      val scaledRadius = (bucketPx * blurScale).coerceIn(1f, 80f)
      val blurEffect = runCatching {
        AndroidRenderEffect.createBlurEffect(scaledRadius, scaledRadius, Shader.TileMode.CLAMP)
      }.getOrNull() ?: return null

      val inner = RenderNode("LiuliBackdropBlurInner").apply {
        clipToBounds = true
        setRenderEffect(blurEffect)
      }
      val layer = RenderNode("LiuliBackdropBlurLayer").apply {
        clipToBounds = true
        setUseCompositingLayer(true, null)
      }
      entry = CachedBlurLayerEntry(
        blurBucketPx = bucketPx,
        scale = blurScale,
        blurInnerNode = inner,
        blurLayerNode = layer,
      )
      blurLayers.add(entry)
    }

    entry.lastUsedTick = ++useTick

    if (
      entry.recordedGeneration != generation ||
      entry.sourceWidth != width ||
      entry.sourceHeight != height ||
      !entry.blurLayerNode.hasDisplayList()
    ) {
      val tracing = Trace.isEnabled()
      if (tracing) Trace.beginSection("Liuli.Backdrop.SharedBlurRecord")
      try {
        val bw = ceil(width * blurScale).toInt().coerceAtLeast(2)
        val bh = ceil(height * blurScale).toInt().coerceAtLeast(2)

        entry.blurInnerNode.setPosition(0, 0, bw, bh)
        val innerCanvas = entry.blurInnerNode.beginRecording(bw, bh)
        try {
          innerCanvas.scale(blurScale, blurScale)
          innerCanvas.drawRenderNode(src)
        } finally {
          entry.blurInnerNode.endRecording()
        }

        entry.blurLayerNode.setPosition(0, 0, bw, bh)
        val layerCanvas = entry.blurLayerNode.beginRecording(bw, bh)
        try {
          layerCanvas.drawRenderNode(entry.blurInnerNode)
        } finally {
          entry.blurLayerNode.endRecording()
        }

        entry.recordedGeneration = generation
        entry.sourceWidth = width
        entry.sourceHeight = height
      } finally {
        if (tracing) Trace.endSection()
      }
    }

    return LiuliSharedBlurredBackdrop(
      renderNode = entry.blurLayerNode,
      scale = entry.scale,
      blurBucketPx = entry.blurBucketPx,
    )
  }

  fun clearBlurLayers() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      for (i in 0 until blurLayers.size) {
        releaseBlurEntry(blurLayers[i])
      }
    }
    blurLayers.clear()
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun releaseBlurEntry(entry: CachedBlurLayerEntry) {
    entry.blurLayerNode.setUseCompositingLayer(false, null)
    entry.blurLayerNode.discardDisplayList()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      entry.blurInnerNode.setRenderEffect(null)
    }
    entry.blurInnerNode.discardDisplayList()
  }

  actual fun clear() {
    clearBlurLayers()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      renderNode?.discardDisplayList()
    }
    renderNode = null
    width = 0
    height = 0
    generation = 0L
    isStaticBackdrop = false
  }
}

/**
 * Returns the screen-space origin of this [View]'s hosting window (`screenPos - posInWindow`),
 * enabling exact cross-window coordinate translation between Activity and Popup/Dialog windows.
 */
fun View.liuliWindowScreenOrigin(
  screenLoc: IntArray = IntArray(2),
  windowLoc: IntArray = IntArray(2),
): Offset {
  getLocationOnScreen(screenLoc)
  getLocationInWindow(windowLoc)
  return Offset(
    x = (screenLoc[0] - windowLoc[0]).toFloat(),
    y = (screenLoc[1] - windowLoc[1]).toFloat(),
  )
}

internal actual fun LayoutCoordinates.liuliLocalToScreenOrNull(): Offset? =
  runCatching { positionInWindow() }.getOrNull()?.takeIf { it.isFinite }

actual fun DrawScope.drawLiuliBackdropBuffer(buffer: LiuliPlatformBackdropBuffer) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && buffer.hasContent) {
    val nc = drawContext.canvas.nativeCanvas
    if (nc.isHardwareAccelerated) {
      buffer.renderNode?.let { nc.drawRenderNode(it) }
    }
  }
}

actual fun Modifier.liuliBackdropSource(
  state: LiuliBackdropState,
  staticContentKey: Any?,
): Modifier = this then AndroidLiuliBackdropSourceElement(state, staticContentKey)

private data class AndroidLiuliBackdropSourceElement(
  val state: LiuliBackdropState,
  val staticContentKey: Any?,
) : ModifierNodeElement<AndroidLiuliBackdropSourceNode>() {
  override fun create(): AndroidLiuliBackdropSourceNode = AndroidLiuliBackdropSourceNode(state, staticContentKey)

  override fun update(node: AndroidLiuliBackdropSourceNode) {
    node.updateState(state, staticContentKey)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liuliBackdropSource"
    properties["activeConsumers"] = state.activeConsumers
    properties["static"] = staticContentKey != null
  }
}

private class AndroidLiuliBackdropSourceNode(
  private var state: LiuliBackdropState,
  private var staticContentKey: Any?,
) : Modifier.Node(),
  CompositionLocalConsumerModifierNode,
  DrawModifierNode,
  GlobalPositionAwareModifierNode,
  ViewTreeObserver.OnPreDrawListener {

  private var ownedRenderNode: RenderNode? = null
  private var compositingLayerEnabled: Boolean = false
  private var observer: ViewTreeObserver? = null
  private var lastSourceRootPosition: Offset? = null
  private var lastSourceScreenPosition: Offset? = null
  private var cachedStaticKey: Any? = null
  private var cachedStaticW: Int = 0
  private var cachedStaticH: Int = 0
  private var cachedStaticBg: Color = Color.Unspecified
  private val tmpScreenLoc = IntArray(2)
  private val tmpWindowLoc = IntArray(2)
  private val windowOriginProvider: () -> Offset? = {
    if (isAttached) {
      runCatching { currentValueOf(LocalView).liuliWindowScreenOrigin(tmpScreenLoc, tmpWindowLoc) }.getOrNull()
    } else {
      null
    }
  }

  private fun clearStaticCache() {
    cachedStaticKey = null
    cachedStaticW = 0
    cachedStaticH = 0
    cachedStaticBg = Color.Unspecified
  }

  fun updateState(newState: LiuliBackdropState, newStaticKey: Any?) {
    if (state !== newState) {
      if (state.platformBuffer.renderNode === ownedRenderNode) {
        state.platformBuffer.clear()
        state.sourceCoordinates = null
        state.isRecorded = false
      }
      if (state.sourceWindowOriginProvider === windowOriginProvider) {
        state.sourceWindowOriginProvider = null
      }
      state = newState
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        state.platformBuffer.renderNode = ownedRenderNode
      }
      state.sourceWindowOriginProvider = windowOriginProvider
      state.isRecorded = false
      lastSourceRootPosition = null
      lastSourceScreenPosition = null
      clearStaticCache()
    }
    if (staticContentKey != newStaticKey) {
      staticContentKey = newStaticKey
      clearStaticCache()
    }
  }

  override fun onAttach() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val rn = RenderNode("LiuliBackdrop").apply {
        clipToBounds = true
      }
      ownedRenderNode = rn
      state.platformBuffer.renderNode = rn
    }
    state.sourceWindowOriginProvider = windowOriginProvider
    state.isRecorded = false
    lastSourceRootPosition = null
    lastSourceScreenPosition = null
    observer = currentValueOf(LocalView).viewTreeObserver.also { it.addOnPreDrawListener(this) }
  }

  override fun onDetach() {
    val current = observer?.takeIf { it.isAlive }
    current?.removeOnPreDrawListener(this)
    observer = null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val rn = ownedRenderNode
      if (rn != null) {
        if (compositingLayerEnabled) {
          rn.setUseCompositingLayer(false, null)
          compositingLayerEnabled = false
        }
        if (state.platformBuffer.renderNode === rn) {
          state.platformBuffer.clear()
        } else {
          rn.discardDisplayList()
        }
        ownedRenderNode = null
      }
    }
    if (state.sourceWindowOriginProvider === windowOriginProvider) {
      state.sourceWindowOriginProvider = null
    }
    state.sourceCoordinates = null
    state.isRecorded = false
    lastSourceRootPosition = null
    lastSourceScreenPosition = null
    clearStaticCache()
  }

  override fun onPreDraw(): Boolean {
    if (state.hasActiveConsumers && state.hasCrossWindowConsumers) {
      state.notifyCrossWindowConsumers()
    }
    return true
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    if (!coordinates.isAttached) return
    val hadSource = lastSourceRootPosition != null
    state.sourceCoordinates = coordinates
    val rootPos = runCatching { coordinates.positionInRoot() }.getOrNull()?.takeIf { it.isFinite }
    val screenPos = if (state.hasCrossWindowConsumers) {
      val winOrigin = windowOriginProvider()
      val posInWin = coordinates.liuliLocalToScreenOrNull()
      if (winOrigin != null && posInWin != null) winOrigin + posInWin else posInWin
    } else {
      null
    }
    val rootMoved = hadSource && rootPos != null && rootPos != lastSourceRootPosition
    val screenMoved = screenPos != null && lastSourceScreenPosition != null && screenPos != lastSourceScreenPosition
    if (rootPos != null) {
      lastSourceRootPosition = rootPos
    }
    if (screenPos != null) {
      lastSourceScreenPosition = screenPos
    }
    if (rootMoved || screenMoved) {
      state.notifySourcePositionChanged()
    }
  }

  override fun ContentDrawScope.draw() {
    val rn = ownedRenderNode
    val nativeOut = drawContext.canvas.nativeCanvas
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
      rn == null ||
      !state.hasActiveConsumers ||
      !nativeOut.isHardwareAccelerated
    ) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && rn != null && compositingLayerEnabled) {
        rn.setUseCompositingLayer(false, null)
        rn.discardDisplayList()
        state.platformBuffer.clearBlurLayers()
        compositingLayerEnabled = false
        clearStaticCache()
      }
      drawContent()
      return
    }
    drawWithRenderNodeApi29(rn, nativeOut)
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun ContentDrawScope.drawWithRenderNodeApi29(
    rn: RenderNode,
    nativeOut: android.graphics.Canvas,
  ) {
    val w = ceil(size.width.toDouble()).toInt().coerceAtLeast(1)
    val h = ceil(size.height.toDouble()).toInt().coerceAtLeast(1)
    // Cache backdrop RenderNode into a single GPU hardware texture so N glass consumers sample
    // one texture quad instead of replaying the entire backdrop DisplayList N+1 times per frame.
    val wantLayer = w <= 4096 && h <= 4096
    if (wantLayer != compositingLayerEnabled) {
      rn.setUseCompositingLayer(wantLayer, null)
      compositingLayerEnabled = wantLayer
    }
    val bg = state.backgroundColor
    val sKey = staticContentKey
    if (
      sKey != null &&
      cachedStaticKey == sKey &&
      cachedStaticW == w &&
      cachedStaticH == h &&
      cachedStaticBg == bg &&
      rn.hasDisplayList()
    ) {
      if (!state.isRecorded) {
        state.isRecorded = true
      }
      val tracing = Trace.isEnabled()
      if (tracing) Trace.beginSection("Liuli.Backdrop.StaticHit")
      try {
        nativeOut.drawRenderNode(rn)
      } finally {
        if (tracing) Trace.endSection()
      }
      return
    }

    val tracing = Trace.isEnabled()
    if (tracing) Trace.beginSection("Liuli.Backdrop.Record")
    try {
      rn.setPosition(0, 0, w, h)
      state.platformBuffer.width = w
      state.platformBuffer.height = h
      state.platformBuffer.renderNode = rn
      state.platformBuffer.generation += 1L

      val recordingCanvas = rn.beginRecording(w, h)
      state.isRecording = true
      try {
        draw(
          density = this,
          layoutDirection = layoutDirection,
          canvas = Canvas(recordingCanvas),
          size = size,
        ) {
          if (bg != Color.Unspecified) {
            drawRect(bg)
          }
          this@drawWithRenderNodeApi29.drawContent()
        }
      } finally {
        state.isRecording = false
        rn.endRecording()
      }

      if (sKey != null) {
        cachedStaticKey = sKey
        cachedStaticW = w
        cachedStaticH = h
        cachedStaticBg = bg
        state.platformBuffer.isStaticBackdrop = true
      } else {
        clearStaticCache()
        state.platformBuffer.isStaticBackdrop = false
      }

      if (!state.isRecorded) {
        state.isRecorded = true
      }
      nativeOut.drawRenderNode(rn)
    } finally {
      if (tracing) Trace.endSection()
    }
  }
}

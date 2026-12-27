package io.github.shumxin.liuli.core.backdrop

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import kotlinx.coroutines.launch
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import kotlin.math.ceil

actual class LiuliPlatformBackdropBuffer actual constructor() {
  var picture: Picture? = null
    internal set
  var width: Int = 0
    internal set
  var height: Int = 0
    internal set

  // Keep previous frame alive for 1 frame before closing so active Skia command lists finish
  // cleanly while bounding native C++ SkPicture memory deterministically (never waiting for GC).
  private var retiringPicture: Picture? = null

  actual val hasContent: Boolean
    get() = picture != null && width > 0 && height > 0

  internal fun publish(next: Picture, w: Int, h: Int) {
    val expired = retiringPicture
    retiringPicture = picture
    picture = next
    width = w
    height = h
    if (expired != null && expired !== picture && expired !== retiringPicture && !expired.isClosed) {
      runCatching { expired.close() }
    }
  }

  actual fun clear() {
    val oldRetiring = retiringPicture
    val oldPic = picture
    retiringPicture = null
    picture = null
    width = 0
    height = 0
    if (oldRetiring != null && !oldRetiring.isClosed) {
      runCatching { oldRetiring.close() }
    }
    if (oldPic != null && oldPic !== oldRetiring && !oldPic.isClosed) {
      runCatching { oldPic.close() }
    }
  }
}

internal actual fun LayoutCoordinates.liuliLocalToScreenOrNull(): Offset? =
  runCatching { positionInWindow() }.getOrNull()?.takeIf { it.isFinite }

actual fun DrawScope.drawLiuliBackdropBuffer(buffer: LiuliPlatformBackdropBuffer) {
  buffer.picture?.let { drawContext.canvas.nativeCanvas.drawPicture(it) }
}

actual fun Modifier.liuliBackdropSource(
  state: LiuliBackdropState,
  staticContentKey: Any?,
): Modifier = this then OhosLiuliBackdropSourceElement(state, staticContentKey)

private data class OhosLiuliBackdropSourceElement(
  val state: LiuliBackdropState,
  val staticContentKey: Any?,
) : ModifierNodeElement<OhosLiuliBackdropSourceNode>() {
  override fun create(): OhosLiuliBackdropSourceNode = OhosLiuliBackdropSourceNode(state, staticContentKey)

  override fun update(node: OhosLiuliBackdropSourceNode) {
    node.updateState(state, staticContentKey)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liuliBackdropSource"
    properties["activeConsumers"] = state.activeConsumers
    properties["static"] = staticContentKey != null
  }
}

private class OhosLiuliBackdropSourceNode(
  private var state: LiuliBackdropState,
  private var staticContentKey: Any?,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private var lastSourceRootPosition: Offset? = null
  private var pendingPostDrawNotify: Boolean = false
  private var cachedStaticKey: Any? = null
  private var cachedStaticWidth: Int = 0
  private var cachedStaticHeight: Int = 0
  private var cachedStaticBg: Color = Color.Unspecified
  private var cachedStaticPicture: Picture? = null

  fun updateState(newState: LiuliBackdropState, newStaticKey: Any?) {
    if (state !== newState) {
      state.platformBuffer.clear()
      state.sourceCoordinates = null
      state.isRecorded = false
      state = newState
      state.isRecorded = false
      lastSourceRootPosition = null
      clearStaticCache()
    }
    if (staticContentKey != newStaticKey) {
      staticContentKey = newStaticKey
      clearStaticCache()
    }
  }

  private fun clearStaticCache() {
    cachedStaticKey = null
    cachedStaticWidth = 0
    cachedStaticHeight = 0
    cachedStaticBg = Color.Unspecified
    cachedStaticPicture = null
  }

  override fun onDetach() {
    state.platformBuffer.clear()
    state.sourceCoordinates = null
    state.isRecorded = false
    lastSourceRootPosition = null
    clearStaticCache()
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    if (!coordinates.isAttached) return
    val hadSource = lastSourceRootPosition != null
    state.sourceCoordinates = coordinates
    val rootPos = runCatching { coordinates.positionInRoot() }.getOrNull()?.takeIf { it.isFinite }
    val rootMoved = hadSource && rootPos != null && rootPos != lastSourceRootPosition
    if (rootPos != null) {
      lastSourceRootPosition = rootPos
    }
    if (rootMoved) {
      state.notifySourcePositionChanged()
    }
  }

  override fun ContentDrawScope.draw() {
    if (!state.hasActiveConsumers || size.width < 2f || size.height < 2f) {
      clearStaticCache()
      drawContent()
      return
    }

    val w = ceil(size.width.toDouble()).toInt().coerceAtLeast(2)
    val h = ceil(size.height.toDouble()).toInt().coerceAtLeast(2)
    val bg = state.backgroundColor

    // Fast path for static backdrop sources (e.g. Specimen stages): replay the cached Picture
    // without re-recording or invalidating downstream blur-crop caches.
    val sKey = staticContentKey
    val existingStatic = cachedStaticPicture
    if (
      sKey != null &&
      existingStatic != null &&
      cachedStaticKey == sKey &&
      cachedStaticWidth == w &&
      cachedStaticHeight == h &&
      cachedStaticBg == bg &&
      state.platformBuffer.picture === existingStatic
    ) {
      drawContext.canvas.nativeCanvas.drawPicture(existingStatic)
      return
    }

    val recorder = PictureRecorder()
    val pic = try {
      val recCanvas = recorder.beginRecording(Rect.makeWH(size.width, size.height))
      val prevCanvas = drawContext.canvas

      state.isRecording = true
      drawContext.canvas = recCanvas.asComposeCanvas()
      try {
        if (bg != Color.Unspecified) {
          drawRect(bg)
        }
        drawContent()
      } finally {
        drawContext.canvas = prevCanvas
        state.isRecording = false
      }
      recorder.finishRecordingAsPicture()
    } finally {
      if (!recorder.isClosed) {
        runCatching { recorder.close() }
      }
    }
    if (sKey != null) {
      cachedStaticKey = sKey
      cachedStaticWidth = w
      cachedStaticHeight = h
      cachedStaticBg = bg
      cachedStaticPicture = pic
    } else if (cachedStaticPicture != null) {
      clearStaticCache()
    }
    val firstRecord = !state.hasRecordedImmediate
    state.platformBuffer.publish(pic, w, h)
    state.markRecordedImmediate()
    drawContext.canvas.nativeCanvas.drawPicture(pic)

    // Notify sibling glass consumers (e.g. TopAppBar / NavBar) synchronously before they draw
    // in this pass; defer the one-time `isRecorded` snapshot write strictly outside `draw()`.
    state.notifyContentRedrawn()
    if (state.hasCrossWindowConsumers) {
      state.notifyCrossWindowConsumers()
    }
    if (firstRecord && !pendingPostDrawNotify && isAttached) {
      pendingPostDrawNotify = true
      val targetState = state
      coroutineScope.launch {
        pendingPostDrawNotify = false
        if (!isAttached || state !== targetState) return@launch
        if (!targetState.isRecorded) {
          targetState.isRecorded = true
        }
      }
    }
  }
}

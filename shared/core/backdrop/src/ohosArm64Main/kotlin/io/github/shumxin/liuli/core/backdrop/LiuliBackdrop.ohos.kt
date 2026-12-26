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

  // Keep previous frame alive until next publish to avoid Skiko Managed GC races; never call .close() manually.
  private var retiringPicture: Picture? = null

  actual val hasContent: Boolean
    get() = picture != null && width > 0 && height > 0

  internal fun publish(next: Picture, w: Int, h: Int) {
    retiringPicture = picture
    picture = next
    width = w
    height = h
  }

  actual fun clear() {
    retiringPicture = null
    picture = null
    width = 0
    height = 0
  }
}

internal actual fun LayoutCoordinates.liuliLocalToScreenOrNull(): Offset? =
  runCatching { positionInWindow() }.getOrNull()?.takeIf { it.isFinite }

actual fun DrawScope.drawLiuliBackdropBuffer(buffer: LiuliPlatformBackdropBuffer) {
  buffer.picture?.let { drawContext.canvas.nativeCanvas.drawPicture(it) }
}

actual fun Modifier.liuliBackdropSource(state: LiuliBackdropState): Modifier =
  this then OhosLiuliBackdropSourceElement(state)

private data class OhosLiuliBackdropSourceElement(
  val state: LiuliBackdropState,
) : ModifierNodeElement<OhosLiuliBackdropSourceNode>() {
  override fun create(): OhosLiuliBackdropSourceNode = OhosLiuliBackdropSourceNode(state)

  override fun update(node: OhosLiuliBackdropSourceNode) {
    node.updateState(state)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "liuliBackdropSource"
    properties["activeConsumers"] = state.activeConsumers
  }
}

private class OhosLiuliBackdropSourceNode(
  private var state: LiuliBackdropState,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

  private var lastSourceRootPosition: Offset? = null
  private var pendingPostDrawNotify: Boolean = false

  fun updateState(newState: LiuliBackdropState) {
    if (state !== newState) {
      state.platformBuffer.clear()
      state.sourceCoordinates = null
      state.isRecorded = false
      state = newState
      state.isRecorded = false
      lastSourceRootPosition = null
    }
  }

  override fun onDetach() {
    state.platformBuffer.clear()
    state.sourceCoordinates = null
    state.isRecorded = false
    lastSourceRootPosition = null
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
      drawContent()
      return
    }

    val w = ceil(size.width.toDouble()).toInt().coerceAtLeast(2)
    val h = ceil(size.height.toDouble()).toInt().coerceAtLeast(2)
    val recorder = PictureRecorder()
    val recCanvas = recorder.beginRecording(Rect.makeWH(size.width, size.height))
    val prevCanvas = drawContext.canvas
    val bg = state.backgroundColor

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

    val pic = recorder.finishRecordingAsPicture()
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

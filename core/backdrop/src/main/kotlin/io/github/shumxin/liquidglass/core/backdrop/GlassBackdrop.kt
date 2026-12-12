package io.github.shumxin.liquidglass.core.backdrop

import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.InspectorInfo

/**
 * Holds a live GPU-recorded [GraphicsLayer] representing the content behind glass overlays.
 *
 * Key performance properties:
 * - **Zero snapshot loop**: Same-window glass surfaces rely on Android HWUI's native `RenderNode`
 *   child-damage propagation. `draw()` never mutates per-frame snapshot counters, so scrolling
 *   does not trigger UI-thread redraw storms or recompositions.
 * - **Idle de-isolation**: When [activeConsumers] drops to 0, the source skips recording into an
 *   offscreen FBO and draws directly to the canvas with zero extra GPU memory.
 * - **Cross-window support**: Only consumers in a different Android `Window` (e.g., Dialog/Popup)
 *   subscribe to [crossWindowRedrawSignal].
 */
@Stable
class GlassBackdropState(
  val parent: GlassBackdropState? = null,
  val backgroundColor: Color = Color.Unspecified,
) {
  /** Recorded GPU layer of the backdrop source. Null when detached. */
  var graphicsLayer: GraphicsLayer? by mutableStateOf(null)
    internal set

  /** Last known layout coordinates of the backdrop source node. */
  var sourceCoordinates: LayoutCoordinates? by mutableStateOf(null)
    internal set

  /**
   * Flips once from `false -> true` after the very first source recording so consumers that
   * laid out before the source drew wake up exactly once (never toggled again during scroll).
   */
  var isRecorded: Boolean by mutableStateOf(false)
    internal set

  /** Observed ONLY by cross-window consumers (Dialog/Popup); never read on same-window draws. */
  internal val crossWindowRedrawSignal = mutableStateOf(Unit, neverEqualPolicy())

  @Volatile
  internal var hasCrossWindowConsumers: Boolean = false

  /** True while [glassBackdropSource] is actively recording, preventing cyclic self-sampling. */
  var isRecording: Boolean = false
    internal set

  /** Reference count of active composed glass surfaces sampling this backdrop. */
  var activeConsumers: Int by mutableIntStateOf(0)
    private set

  val hasActiveConsumers: Boolean
    get() = activeConsumers > 0

  internal fun acquireConsumer() {
    activeConsumers += 1
    parent?.acquireConsumer()
  }

  internal fun releaseConsumer() {
    activeConsumers = (activeConsumers - 1).coerceAtLeast(0)
    parent?.releaseConsumer()
  }

  internal fun notifyCrossWindowConsumers() {
    crossWindowRedrawSignal.value = Unit
  }

  /**
   * Computes the translation offset from [sourceCoordinates] to [consumerCoordinates] in pixels.
   *
   * **Structural RenderNode cycle prevention**: Returns `null` whenever [consumerCoordinates]
   * is the same node as or a descendant of [sourceCoordinates], making recursive HWUI
   * `RenderNode` loops (which cause `SIGSEGV SEGV_ACCERR` in `RenderThread`) impossible.
   */
  fun offsetToConsumer(consumerCoordinates: LayoutCoordinates): Offset? {
    val src = sourceCoordinates ?: return null
    if (!isRecorded || !src.isAttached || !consumerCoordinates.isAttached) return null
    if (isSameOrDescendant(child = consumerCoordinates, ancestor = src)) return null
    return runCatching {
      val sameRoot = src.findRootCoordinates() === consumerCoordinates.findRootCoordinates()
      if (sameRoot) {
        src.localPositionOf(consumerCoordinates, Offset.Zero)
      } else {
        // Subscribe to PreDraw signal only across windows
        hasCrossWindowConsumers = true
        crossWindowRedrawSignal.value
        consumerCoordinates.positionInWindow() - src.positionInWindow()
      }
    }.getOrNull()
  }
}

/**
 * Walks up [child]'s parent chain to determine whether [ancestor] wraps [child].
 */
internal fun isSameOrDescendant(
  child: LayoutCoordinates,
  ancestor: LayoutCoordinates,
): Boolean {
  var cursor: LayoutCoordinates? = child
  while (cursor != null) {
    if (cursor === ancestor) return true
    cursor = cursor.parentLayoutCoordinates
  }
  return false
}

/**
 * Remembers a [GlassBackdropState] scoped to the current composition.
 */
@Composable
fun rememberGlassBackdropState(
  parent: GlassBackdropState? = null,
  backgroundColor: Color = Color.Unspecified,
): GlassBackdropState = remember(parent, backgroundColor) {
  GlassBackdropState(parent = parent, backgroundColor = backgroundColor)
}

/**
 * Ambient [GlassBackdropState] propagated from a screen/scaffold container to child glass controls.
 */
val LocalGlassBackdropState = compositionLocalOf<GlassBackdropState?> { null }

/**
 * Acquires a consumer lease on [state] while this composable remains in the composition,
 * enabling automatic idle de-isolation when all glass overlays leave the screen.
 */
@Composable
fun RetainGlassBackdrop(state: GlassBackdropState?) {
  if (state == null) return
  DisposableEffect(state) {
    state.acquireConsumer()
    onDispose {
      state.releaseConsumer()
    }
  }
}

/**
 * Marks a composable subtree as the live GPU backdrop source for sibling Liquid Glass surfaces.
 *
 * Must be placed on a sibling behind glass elements (never an ancestor wrapping the glass itself)
 * to preserve acyclicity.
 */
fun Modifier.glassBackdropSource(state: GlassBackdropState): Modifier =
  this then GlassBackdropSourceElement(state)

private data class GlassBackdropSourceElement(
  val state: GlassBackdropState,
) : ModifierNodeElement<GlassBackdropSourceNode>() {
  override fun create(): GlassBackdropSourceNode = GlassBackdropSourceNode(state)

  override fun update(node: GlassBackdropSourceNode) {
    node.updateState(state)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "glassBackdropSource"
    properties["activeConsumers"] = state.activeConsumers
  }
}

private class GlassBackdropSourceNode(
  private var state: GlassBackdropState,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode, ViewTreeObserver.OnPreDrawListener {

  private var ownedLayer: GraphicsLayer? = null
  private var observer: ViewTreeObserver? = null

  fun updateState(newState: GlassBackdropState) {
    if (state !== newState) {
      if (state.graphicsLayer === ownedLayer) {
        state.graphicsLayer = null
        state.isRecorded = false
      }
      state = newState
      state.graphicsLayer = ownedLayer
      state.isRecorded = false
    }
  }

  override fun onAttach() {
    val layer = requireGraphicsContext().createGraphicsLayer().apply {
      clip = true
    }
    ownedLayer = layer
    state.graphicsLayer = layer
    state.isRecorded = false
    observer = requireView().viewTreeObserver.also { it.addOnPreDrawListener(this) }
  }

  override fun onDetach() {
    val current = observer?.takeIf { it.isAlive }
    current?.removeOnPreDrawListener(this)
    observer = null

    val layer = ownedLayer
    if (layer != null) {
      if (state.graphicsLayer === layer) {
        state.graphicsLayer = null
      }
      requireGraphicsContext().releaseGraphicsLayer(layer)
      ownedLayer = null
    }
    state.sourceCoordinates = null
    state.isRecorded = false
  }

  override fun onPreDraw(): Boolean {
    // Zero snapshot writes on same-window screens; only notify when a cross-window overlay exists.
    if (state.hasActiveConsumers && state.hasCrossWindowConsumers) {
      state.notifyCrossWindowConsumers()
    }
    return true
  }

  override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
    if (coordinates.isAttached) {
      state.sourceCoordinates = coordinates
    }
  }

  override fun ContentDrawScope.draw() {
    val layer = ownedLayer
    // Idle de-isolation: bypass offscreen recording when no glass overlay is active.
    if (layer == null || !state.hasActiveConsumers) {
      layer?.compositingStrategy = CompositingStrategy.Auto
      drawContent()
      return
    }

    val bg = state.backgroundColor
    // Keep CompositingStrategy.Auto (lightweight RenderNode display list, matching Kyant0)
    // so scrolling avoids an extra full-screen 1080x2340 offscreen FBO raster + blit pass.
    layer.compositingStrategy = CompositingStrategy.Auto
    state.isRecording = true
    try {
      layer.record {
        if (bg != Color.Unspecified) {
          drawRect(bg)
        }
        this@draw.drawContent()
      }
    } finally {
      state.isRecording = false
    }
    if (!state.isRecorded) {
      state.isRecorded = true
    }
    drawLayer(layer)
  }
}

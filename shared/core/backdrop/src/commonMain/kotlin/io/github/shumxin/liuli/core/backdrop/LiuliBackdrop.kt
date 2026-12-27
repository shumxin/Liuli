package io.github.shumxin.liuli.core.backdrop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import kotlin.concurrent.Volatile
import kotlin.math.roundToInt

/**
 * Platform-specific recorded backdrop buffer:
 * - Android: zero-copy HWUI `android.graphics.RenderNode` display list (API 29+)
 * - HarmonyOS (`ovCompose`): Skia `org.jetbrains.skia.Picture` display list
 */
expect class LiuliPlatformBackdropBuffer() {
  val hasContent: Boolean
  fun clear()
}

/**
 * Platform-specific screen coordinate lookup for cross-window overlays (`Dialog`/`Popup`).
 */
internal expect fun LayoutCoordinates.liuliLocalToScreenOrNull(): Offset?

/**
 * Holds a live recorded backdrop buffer representing the content behind glass overlays.
 *
 * Key performance properties:
 * - **Zero snapshot loop**: Same-window glass surfaces avoid mutating per-frame Compose snapshot
 *   states during draw, preventing UI-thread recomposition storms while scrolling.
 * - **Idle de-isolation**: When [activeConsumers] drops to 0, the source skips offscreen
 *   recording and draws directly to the canvas with zero extra memory.
 * - **Cross-window support**: Only consumers in a different window subscribe to
 *   [crossWindowRedrawSignal].
 */
@Stable
class LiuliBackdropState(
  val parent: LiuliBackdropState? = null,
  val backgroundColor: Color = Color.Unspecified,
) {
  /** Platform display-list buffer populated by [liuliBackdropSource]. */
  val platformBuffer: LiuliPlatformBackdropBuffer = LiuliPlatformBackdropBuffer()

  /**
   * Optional screen-space origin of the source node's hosting window (used on Android Compose 1.6
   * for exact cross-window `Popup`/`Dialog` coordinate mapping).
   */
  var sourceWindowOriginProvider: (() -> Offset?)? = null

  private val hasSourceCoordinatesState = mutableStateOf(false)
  private var latestSourceCoordinates: LayoutCoordinates? = null

  /**
   * Last known layout coordinates of the backdrop source node.
   *
   * Snapshot observation tracks only availability (`null <-> non-null`), while actual coordinate
   * movements are routed exclusively through [sourcePositionListeners] so replacing a coordinator
   * instance without moving never triggers a coarse full-screen consumer redraw.
   */
  var sourceCoordinates: LayoutCoordinates?
    get() = if (hasSourceCoordinatesState.value) latestSourceCoordinates else null
    internal set(value) {
      val hadCoords = latestSourceCoordinates != null
      latestSourceCoordinates = value
      val hasCoords = value != null
      if (hadCoords != hasCoords) {
        hasSourceCoordinatesState.value = hasCoords
      }
    }

  private val isRecordedState = mutableStateOf(false)
  private var latestIsRecorded: Boolean = false

  /**
   * Flips once from `false -> true` after the very first source recording so consumers that
   * laid out before the source drew wake up exactly once (never toggled again during scroll).
   */
  var isRecorded: Boolean
    get() = isRecordedState.value
    internal set(value) {
      latestIsRecorded = value
      isRecordedState.value = value
    }

  /** Non-snapshot read of recorded status safe inside draw passes without registering a write. */
  internal val hasRecordedImmediate: Boolean
    get() = latestIsRecorded

  internal fun markRecordedImmediate() {
    latestIsRecorded = true
  }

  /** Observed ONLY by cross-window consumers (Dialog/Popup); never read on same-window draws. */
  internal val crossWindowRedrawSignal = mutableStateOf(Unit, neverEqualPolicy())

  @Volatile
  internal var hasCrossWindowConsumers: Boolean = false

  /** True while [liuliBackdropSource] is actively recording, preventing cyclic self-sampling. */
  var isRecording: Boolean = false
    internal set

  /** Reference count of active composed glass surfaces sampling this backdrop. */
  var activeConsumers: Int by mutableIntStateOf(0)
    private set

  private val sourcePositionListeners = mutableListOf<() -> Unit>()
  private val contentRedrawnListeners = mutableListOf<() -> Unit>()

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

  fun addSourcePositionListener(listener: () -> Unit) {
    if (listener !in sourcePositionListeners) {
      sourcePositionListeners.add(listener)
    }
  }

  fun removeSourcePositionListener(listener: () -> Unit) {
    sourcePositionListeners.remove(listener)
  }

  internal fun notifySourcePositionChanged() {
    for (i in sourcePositionListeners.lastIndex downTo 0) {
      if (i < sourcePositionListeners.size) {
        sourcePositionListeners[i].invoke()
      }
    }
  }

  /**
   * Registers a callback invoked when the platform backdrop display list is re-recorded
   * (used on Skia/HarmonyOS where sibling consumers repaint from the latest recorded `Picture`).
   */
  fun addContentRedrawnListener(listener: () -> Unit) {
    if (listener !in contentRedrawnListeners) {
      contentRedrawnListeners.add(listener)
    }
  }

  fun removeContentRedrawnListener(listener: () -> Unit) {
    contentRedrawnListeners.remove(listener)
  }

  internal fun notifyContentRedrawn() {
    for (i in contentRedrawnListeners.lastIndex downTo 0) {
      if (i < contentRedrawnListeners.size) {
        contentRedrawnListeners[i].invoke()
      }
    }
  }

  /**
   * Computes the translation offset from [sourceCoordinates] to [consumerCoordinates] in pixels.
   *
   * **Structural cycle prevention**: Returns `null` whenever [consumerCoordinates]
   * is the same node as or a descendant of [sourceCoordinates].
   */
  fun offsetToConsumer(
    consumerCoordinates: LayoutCoordinates,
    consumerWindowOrigin: Offset? = null,
  ): Offset? {
    val src = sourceCoordinates ?: return null
    val recorded = isRecorded || hasRecordedImmediate
    if (!recorded || !src.isAttached || !consumerCoordinates.isAttached) return null
    if (isSameOrDescendant(child = consumerCoordinates, ancestor = src)) return null
    return computeRelativeOffset(
      src = src,
      consumerCoordinates = consumerCoordinates,
      consumerWindowOrigin = consumerWindowOrigin,
      subscribeCrossWindow = true,
    )
  }

  /**
   * Pure, non-subscribing variant of [offsetToConsumer] safe to invoke during layout/positioning
   * callbacks without reading snapshot states or mutating [hasCrossWindowConsumers].
   */
  fun peekOffsetToConsumer(
    consumerCoordinates: LayoutCoordinates,
    consumerWindowOrigin: Offset? = null,
  ): Offset? {
    val src = latestSourceCoordinates ?: return null
    if (!latestIsRecorded || !src.isAttached || !consumerCoordinates.isAttached) return null
    if (isSameOrDescendant(child = consumerCoordinates, ancestor = src)) return null
    return computeRelativeOffset(
      src = src,
      consumerCoordinates = consumerCoordinates,
      consumerWindowOrigin = consumerWindowOrigin,
      subscribeCrossWindow = false,
    )
  }

  private fun computeRelativeOffset(
    src: LayoutCoordinates,
    consumerCoordinates: LayoutCoordinates,
    consumerWindowOrigin: Offset?,
    subscribeCrossWindow: Boolean,
  ): Offset? = runCatching {
    val sameRoot = src.findRootCoordinates() === consumerCoordinates.findRootCoordinates()
    val offset = if (sameRoot) {
      src.localPositionOf(consumerCoordinates, Offset.Zero)
    } else {
      if (subscribeCrossWindow) {
        hasCrossWindowConsumers = true
        crossWindowRedrawSignal.value
      }
      val srcWinOrigin = sourceWindowOriginProvider?.invoke()
      if (srcWinOrigin != null && consumerWindowOrigin != null && srcWinOrigin.isFinite && consumerWindowOrigin.isFinite) {
        (consumerWindowOrigin + consumerCoordinates.positionInWindow()) - (srcWinOrigin + src.positionInWindow())
      } else {
        val consumerScreen = consumerCoordinates.liuliLocalToScreenOrNull()
        val sourceScreen = src.liuliLocalToScreenOrNull()
        if (consumerScreen != null && sourceScreen != null && consumerScreen.isFinite && sourceScreen.isFinite) {
          consumerScreen - sourceScreen
        } else {
          consumerCoordinates.positionInWindow() - src.positionInWindow()
        }
      }
    }
    offset.takeIf { it.isFinite }
  }.getOrNull()
}

/**
 * Tracks a backdrop consumer's quantized relative offset ([IntOffset]) against its active
 * [LiuliBackdropState] and invokes [onOffsetChanged] only when the rounded relative offset
 * actually changes.
 */
class LiuliBackdropOffsetTracker(
  private val consumerWindowOriginProvider: (() -> Offset?)? = null,
  private val onOffsetChanged: () -> Unit,
) {
  var consumerCoordinates: LayoutCoordinates? = null
    private set

  private var activeBackdrop: LiuliBackdropState? = null
  private var lastDrawnOffset: IntOffset? = null
  private var drewWithoutAnchoredOffset: Boolean = false

  private val sourceListener: () -> Unit = {
    checkOffsetChange()
  }

  fun updateBackdrop(backdrop: LiuliBackdropState?) {
    if (activeBackdrop === backdrop) return
    activeBackdrop?.removeSourcePositionListener(sourceListener)
    activeBackdrop = backdrop
    lastDrawnOffset = null
    drewWithoutAnchoredOffset = false
    backdrop?.addSourcePositionListener(sourceListener)
  }

  fun recordDrawnOffset(relativeOffset: Offset?) {
    if (relativeOffset != null && relativeOffset.isFinite) {
      lastDrawnOffset = relativeOffset.toQuantizedIntOffset()
      drewWithoutAnchoredOffset = false
    } else {
      lastDrawnOffset = null
      drewWithoutAnchoredOffset = true
    }
  }

  fun onConsumerPositioned(coordinates: LayoutCoordinates) {
    if (!coordinates.isAttached) return
    consumerCoordinates = coordinates
    checkOffsetChange()
  }

  fun detach() {
    activeBackdrop?.removeSourcePositionListener(sourceListener)
    activeBackdrop = null
    consumerCoordinates = null
    lastDrawnOffset = null
    drewWithoutAnchoredOffset = false
  }

  private fun checkOffsetChange() {
    val backdrop = activeBackdrop ?: return
    val coords = consumerCoordinates ?: return
    if (!coords.isAttached) return

    val current = backdrop.peekOffsetToConsumer(
      consumerCoordinates = coords,
      consumerWindowOrigin = consumerWindowOriginProvider?.invoke(),
    )?.toQuantizedIntOffset() ?: return
    val previous = lastDrawnOffset
    if ((previous != null && current != previous) || drewWithoutAnchoredOffset) {
      lastDrawnOffset = current
      drewWithoutAnchoredOffset = false
      onOffsetChanged()
    }
  }
}

internal fun Offset.toQuantizedIntOffset(): IntOffset =
  IntOffset(x.roundToInt(), y.roundToInt())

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

@Composable
fun rememberLiuliBackdropState(
  parent: LiuliBackdropState? = null,
  backgroundColor: Color = Color.Unspecified,
): LiuliBackdropState = remember(parent, backgroundColor) {
  LiuliBackdropState(parent = parent, backgroundColor = backgroundColor)
}

val LocalLiuliBackdropState = compositionLocalOf<LiuliBackdropState?> { null }

val LocalLiuliWindowBackdropState = compositionLocalOf<LiuliBackdropState?> { null }

@Composable
fun RetainLiuliBackdrop(state: LiuliBackdropState?) {
  if (state == null) return
  DisposableEffect(state) {
    state.acquireConsumer()
    onDispose {
      state.releaseConsumer()
    }
  }
}

@Composable
fun LiuliBackdropHost(
  backdrop: LiuliBackdropState = rememberLiuliBackdropState(),
  modifier: Modifier = Modifier,
  staticContentKey: Any? = null,
  content: @Composable BoxScope.() -> Unit,
  overlay: @Composable BoxScope.() -> Unit,
) {
  CompositionLocalProvider(LocalLiuliWindowBackdropState provides backdrop) {
    Box(modifier = modifier) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .liuliBackdropSource(backdrop, staticContentKey = staticContentKey),
      ) {
        CompositionLocalProvider(LocalLiuliBackdropState provides null) {
          content()
        }
      }
      CompositionLocalProvider(LocalLiuliBackdropState provides backdrop) {
        overlay()
      }
    }
  }
}

/**
 * Draws the recorded [LiuliPlatformBackdropBuffer] directly onto this [DrawScope] canvas.
 */
expect fun DrawScope.drawLiuliBackdropBuffer(buffer: LiuliPlatformBackdropBuffer)

/**
 * Marks a composable subtree as the live backdrop source for sibling Liquid Glass surfaces.
 *
 * When [staticContentKey] is non-null, platforms may reuse the recorded display list across
 * redraws as long as `(staticContentKey, width, height, backgroundColor)` stay unchanged,
 * avoiding redundant display-list recording and preserving downstream blur-crop caches.
 */
expect fun Modifier.liuliBackdropSource(
  state: LiuliBackdropState,
  staticContentKey: Any? = null,
): Modifier

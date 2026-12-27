package io.github.shumxin.liuli.core.designsystem

import io.github.shumxin.liuli.core.model.liuliPlatformSdkInt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.LiuliOpticsSpec
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Semantic toast kinds aligned with `LiuliToaster`:
 * - [Default]: plain toast with no type icon (matches `toast("Event created")`).
 * - [Info], [Success], [Warning], [Error], [Loading]: monochrome vector status icons.
 */
enum class LiuliToastKind {
  Default,
  Info,
  Success,
  Warning,
  Error,
  Loading,
}

/**
 * Which vertical edge the toast stack anchors to.
 */
enum class LiuliToastSide {
  Top,
  Bottom,
}

/**
 * Immutable data payload for a single toast in [LiuliToastHostState].
 */
@Immutable
data class LiuliToastData(
  val id: Long,
  val message: String,
  val kind: LiuliToastKind = LiuliToastKind.Default,
  val description: String? = null,
  val actionLabel: String? = null,
  val onAction: (() -> Unit)? = null,
  val durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  val dismissible: Boolean = true,
  val cancelLabel: String? = null,
  val onCancel: (() -> Unit)? = null,
  val data: Any? = null,
)

/**
 * Spec tokens, optics resolver, and pure stack geometry helpers for [LiuliToaster] (`ARRIVE`).
 */
object LiuliToastDefaults {
  val CornerRadius: Dp = 22.dp
  val MaxWidth: Dp = 360.dp
  val ListGap: Dp = 10.dp
  val PilePeekStep: Dp = 10.dp
  val HeaderRowHeight: Dp = 44.dp
  val HeaderTotalHeight: Dp = HeaderRowHeight + ListGap
  val Blur: Dp = 10.25.dp
  val LeaveBlur: Dp = 10.dp

  const val PileScaleStep: Float = 0.05f
  const val DefaultTint: Float = 0.60f
  const val ArriveFromScale: Float = 0.80f
  const val ArriveStiffness: Float = 256f
  const val ArriveDampingRatio: Float = 0.60f
  const val LeaveDurationMs: Int = 150
  const val SwipeLeaveDurationMs: Int = 260
  const val LeaveScale: Float = 1.03f
  const val StackTransitionMs: Int = 450
  const val HeaderRevealMs: Int = 320
  const val DefaultDurationMs: Long = 5_000L
  const val DefaultMaxVisible: Int = 3

  /** Returns the visual scale for the [index]-th toast in a collapsed pile (`0` = front). */
  fun pileScale(index: Int, expanded: Boolean): Float =
    if (expanded) 1f else (1f - index * PileScaleStep).coerceAtLeast(0.80f)

  /** Returns the vertical peek offset for the [index]-th toast in a collapsed pile. */
  fun pilePeekOffset(index: Int): Dp = PilePeekStep * index

  /**
   * Pure glass surface style resolver for a toast pane.
   *
   * Matches the floating surface recipe: `60%` tint (white on light, `#000000` on dark),
   * `10.25dp` frost, `1.5×` saturation, tight radial rim bend (`bendCurve = 12`), zero active
   * light, and a fine rim hairline (`8%` black on light / `50%` white on dark).
   */
  fun resolveStyle(
    isDark: Boolean,
    tint: Float = DefaultTint,
    blur: Dp = Blur,
    reduceTransparency: Boolean = false,
  ): LiuliStyle {
    val resolvedTint = if (reduceTransparency) 0.94f else tint.coerceIn(0f, 1f)
    val baseColor = if (isDark) Color.Black else Color.White
    val border = if (isDark) Color.White.copy(alpha = 0.50f) else Color.Black.copy(alpha = 0.08f)
    return LiuliStyle(
      variant = LiuliVariant.Regular,
      tintColor = baseColor.copy(alpha = resolvedTint),
      separatesTint = false,
      rimStyle = LiuliRimStyle.None,
      optics = LiuliOpticsSpec(
        blurRadius = blur.coerceAtLeast(0.dp),
        refractionBand = 12.dp,
        refractionStrength = 1.0f,
        cornerExponent = 12f,
        dispersion = 0f,
        saturation = 1.5f,
        rimIntensity = 0f,
        fresnelIntensity = 0f,
        mirrorStrength = 0f,
        causticStrength = 0f,
        innerShade = 0f,
        topReflectionStrength = 0f,
        radialBend = true,
        magnify = 0f,
        vastAreaThresholdPx = 1_200_000f,
      ),
      shadowElevation = 10.dp,
      interactive = false,
      isTintedMaterial = false,
      borderColor = border,
      borderWidth = 0.5.dp,
    )
  }
}

private val ToastStackEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ToastRevealEase = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)
private val ToastSwipeOutEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

private enum class ToastSwipeDirection {
  None,
  Left,
  Right,
  Up,
  Down,
}

private data class LeavingToastEntry(
  val toast: LiuliToastData,
  val frozenIndex: Int,
  val swipeDirection: ToastSwipeDirection,
)

/**
 * Multi-toast stack controller powering [LiuliToaster] and [LiuliToastHost].
 *
 * Newest toast always stands at index `0`. Supports plain [show], typed helpers ([success],
 * [info], [warning], [error], [loading]), optional cancel & custom [LiuliToastData.data],
 * in-place [update], async [promise], and per-id or full [dismiss].
 */
@Stable
class LiuliToastHostState {
  private var nextId: Long = 1L

  private val _toasts = mutableStateListOf<LiuliToastData>()

  /** Live ordered toast stack (newest first). */
  val toasts: List<LiuliToastData> get() = _toasts

  /** Frontmost toast (preserved for single-toast callers). */
  val currentToast: LiuliToastData? get() = _toasts.firstOrNull()

  fun show(
    message: String,
    kind: LiuliToastKind = LiuliToastKind.Default,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = if (kind == LiuliToastKind.Loading) 0L else LiuliToastDefaults.DefaultDurationMs,
    description: String? = null,
    dismissible: Boolean = true,
    cancelLabel: String? = null,
    onCancel: (() -> Unit)? = null,
    data: Any? = null,
  ): Long {
    val id = nextId++
    _toasts.add(
      0,
      LiuliToastData(
        id = id,
        message = message,
        kind = kind,
        description = description,
        actionLabel = actionLabel,
        onAction = onAction,
        durationMillis = durationMillis,
        dismissible = dismissible,
        cancelLabel = cancelLabel,
        onCancel = onCancel,
        data = data,
      ),
    )
    return id
  }

  fun info(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Info, actionLabel, onAction, durationMillis, description)

  fun success(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Success, actionLabel, onAction, durationMillis, description)

  fun warning(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Warning, actionLabel, onAction, durationMillis, description)

  fun error(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Error, actionLabel, onAction, durationMillis, description)

  fun loading(
    message: String,
    description: String? = null,
  ): Long = show(
    message = message,
    kind = LiuliToastKind.Loading,
    durationMillis = 0L,
    description = description,
    dismissible = false,
  )

  /** Updates an existing toast in-place (preserving its stack position and id). */
  fun update(
    id: Long,
    message: String,
    kind: LiuliToastKind,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = if (kind == LiuliToastKind.Loading) 0L else LiuliToastDefaults.DefaultDurationMs,
    dismissible: Boolean = kind != LiuliToastKind.Loading,
    cancelLabel: String? = null,
    onCancel: (() -> Unit)? = null,
    data: Any? = null,
  ): Boolean {
    val idx = _toasts.indexOfFirst { it.id == id }
    if (idx < 0) return false
    val existing = _toasts[idx]
    _toasts[idx] = existing.copy(
      message = message,
      kind = kind,
      description = description,
      actionLabel = actionLabel,
      onAction = onAction,
      durationMillis = durationMillis,
      dismissible = dismissible,
      cancelLabel = cancelLabel,
      onCancel = onCancel,
      data = data ?: existing.data,
    )
    return true
  }

  /**
   * Shows a [LiuliToastKind.Loading] toast while [block] runs, then morphs the same toast in-place
   * into [LiuliToastKind.Success] or [LiuliToastKind.Error].
   */
  suspend fun <T> promise(
    loadingMessage: String,
    onSuccess: (T) -> Pair<String, String?>,
    onError: (Throwable) -> Triple<String, String?, Pair<String, () -> Unit>?>,
    block: suspend () -> T,
  ): Result<T> {
    val id = loading(loadingMessage)
    return runCatching { block() }
      .onSuccess { value ->
        val (title, desc) = onSuccess(value)
        update(id = id, message = title, kind = LiuliToastKind.Success, description = desc)
      }
      .onFailure { err ->
        val (title, desc, action) = onError(err)
        update(
          id = id,
          message = title,
          kind = LiuliToastKind.Error,
          description = desc,
          actionLabel = action?.first,
          onAction = action?.second,
        )
      }
  }

  fun dismiss(id: Long) {
    _toasts.removeAll { it.id == id }
  }

  fun dismiss() {
    _toasts.clear()
  }
}

@Composable
fun rememberLiuliToastHostState(): LiuliToastHostState = remember { LiuliToastHostState() }

/**
 * Stacked, expandable Liquid Glass notification toaster (`ARRIVE`).
 *
 * - Single or multiple toasts pile behind the newest (`10dp` peek, `-5%` scale step per card,
 *   behind cards match the front card's height and hide their inner text until expanded).
 * - Tapping a multi-toast pile glides every card smoothly in one unified transition (`450ms`) into
 *   a spaced list (`10dp` gaps) under a notification-center header with morphing `Show less` ↔ `^`
 *   and `×` ↔ `Clear` glass pill buttons.
 * - Each toast enters on an underdamped spring (`from = 0.80x`, `stiffness = 256`, `ζ = 0.60`),
 *   carries a floating corner `×` close button, supports swipe-to-dismiss, and blurs + fades in
 *   place (`150ms`, `1.03x` scale, `10dp` blur) as it leaves.
 * - Optional [icon] slot replaces the monochrome vector [LiuliToastKind] icon for custom toasts
 *   (e.g. sender avatar discs).
 */
@Composable
fun LiuliToaster(
  hostState: LiuliToastHostState,
  modifier: Modifier = Modifier,
  title: String? = null,
  showLessLabel: String = "Show less",
  clearLabel: String = "Clear",
  maxVisible: Int = LiuliToastDefaults.DefaultMaxVisible,
  side: LiuliToastSide = LiuliToastSide.Top,
  alwaysExpanded: Boolean = false,
  tint: Float = LiuliToastDefaults.DefaultTint,
  blur: Dp = LiuliToastDefaults.Blur,
  backdrop: LiuliBackdropState? = null,
  icon: (@Composable (LiuliToastData) -> Unit)? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  val allToasts = hostState.toasts.toList()

  // Track leaving toasts so every dismissed toast plays its smooth blur/scale/swipe exit in place.
  val leavingMap = remember { mutableStateMapOf<Long, LeavingToastEntry>() }
  val swipeDirections = remember { mutableMapOf<Long, ToastSwipeDirection>() }
  var prevActiveVisible by remember { mutableStateOf<List<LiuliToastData>>(emptyList()) }

  var listed by remember { mutableStateOf(false) }
  var clearing by remember { mutableStateOf(false) }

  val totalLiveOrLeaving = allToasts.size + leavingMap.size
  val open = alwaysExpanded || (listed && totalLiveOrLeaving > 1)
  val activeVisible = remember(allToasts, maxVisible, open) {
    if (open) allToasts else allToasts.take(maxVisible.coerceAtLeast(1))
  }

  // Detect toasts that just left the active visible set and freeze their stack index during exit.
  LaunchedEffect(activeVisible, a11y.reduceMotion) {
    val currentIds = activeVisible.mapTo(HashSet()) { it.id }
    val justRemoved = prevActiveVisible.mapIndexedNotNull { idx, item ->
      if (item.id !in currentIds && item.id !in leavingMap) {
        val dir = swipeDirections.remove(item.id) ?: ToastSwipeDirection.None
        LeavingToastEntry(toast = item, frozenIndex = idx, swipeDirection = dir)
      } else {
        null
      }
    }
    prevActiveVisible = activeVisible
    if (!a11y.reduceMotion && justRemoved.isNotEmpty()) {
      justRemoved.forEach { entry ->
        leavingMap[entry.toast.id] = entry
      }
    }
  }

  // Schedule cleanup for each leaving entry once its exit animation finishes.
  leavingMap.values.toList().forEach { entry ->
    LaunchedEffect(entry.toast.id) {
      val duration = if (entry.swipeDirection == ToastSwipeDirection.None) {
        LiuliToastDefaults.LeaveDurationMs
      } else {
        LiuliToastDefaults.SwipeLeaveDurationMs
      }
      delay(duration.toLong() + 40L)
      leavingMap.remove(entry.toast.id)
    }
  }

  // Collapse list only after leaving cards finish exiting (prevents throwing fading cards to edge).
  LaunchedEffect(allToasts.size, leavingMap.size) {
    if (allToasts.size + leavingMap.size < 2) {
      listed = false
      clearing = false
    }
  }

  if (allToasts.isEmpty() && leavingMap.isEmpty()) return

  val expanded = alwaysExpanded || (listed && (allToasts.size + leavingMap.size) > 1)
  val headerShown = expanded && allToasts.size > 1
  LaunchedEffect(headerShown) {
    if (!headerShown) clearing = false
  }

  // Per-toast auto-dismiss timers (paused while user has expanded the stack to inspect it).
  activeVisible.forEach { item ->
    LaunchedEffect(item.id, item.kind, item.durationMillis, expanded) {
      if (!expanded && item.durationMillis > 0L && item.kind != LiuliToastKind.Loading) {
        delay(item.durationMillis)
        hostState.dismiss(item.id)
      }
    }
  }

  val openProgress by animateFloatAsState(
    targetValue = if (expanded) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) tween(1) else tween(LiuliToastDefaults.StackTransitionMs, easing = ToastStackEase),
    label = "toastStackOpen",
  )
  val headerProgress by animateFloatAsState(
    targetValue = if (headerShown) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) tween(1) else tween(300, easing = FastOutSlowInEasing),
    label = "toastHeaderProgress",
  )

  val surfaceStyle = remember(colors.isDark, tint, blur, a11y.reduceTransparency) {
    LiuliToastDefaults.resolveStyle(
      isDark = colors.isDark,
      tint = tint,
      blur = blur,
      reduceTransparency = a11y.reduceTransparency,
    )
  }

  // Build unified render list: active visible items + leaving snapshots (so cards never remount).
  val renderItems = remember(activeVisible, leavingMap.values.toList()) {
    val list = ArrayList<Triple<LiuliToastData, Int, LeavingToastEntry?>>(activeVisible.size + leavingMap.size)
    activeVisible.forEachIndexed { idx, item ->
      list.add(Triple(item, idx, null))
    }
    leavingMap.values.forEach { leaving ->
      if (activeVisible.none { it.id == leaving.toast.id }) {
        list.add(Triple(leaving.toast, leaving.frozenIndex, leaving))
      }
    }
    list
  }

  val gapPx = with(density) { LiuliToastDefaults.ListGap.roundToPx() }
  val peekStepPx = with(density) { LiuliToastDefaults.PilePeekStep.roundToPx() }
  val headerRowPx = with(density) { LiuliToastDefaults.HeaderRowHeight.roundToPx() }
  val headerTotalPx = with(density) { LiuliToastDefaults.HeaderTotalHeight.roundToPx() }

  val showHeaderNode = headerShown || headerProgress > 0.01f

  Box(
    modifier = modifier
      .widthIn(max = LiuliToastDefaults.MaxWidth)
      .fillMaxWidth(),
  ) {
    Layout(
      modifier = Modifier.fillMaxWidth(),
      content = {
        // Slot 0 (always present so indices stay deterministic): Header bar
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .zIndex(200f),
        ) {
          if (showHeaderNode) {
            LiuliToastHeader(
              title = title,
              side = side,
              showLessLabel = if (alwaysExpanded) null else showLessLabel,
              clearLabel = clearLabel,
              progress = headerProgress,
              clearing = clearing,
              onToggleClearing = { clearing = it },
              onShowLess = {
                clearing = false
                listed = false
              },
              onClearAll = {
                clearing = false
                hostState.dismiss()
              },
              backdrop = effectiveBackdrop,
            )
          }
        }

        // Slots 1..N: Unified toast cards (active + leaving)
        renderItems.forEach { (item, stackIndex, leaving) ->
          key(item.id) {
            val isLeaving = leaving != null
            val isFront = !isLeaving && stackIndex == 0
            val allowSwipe = item.dismissible && !isLeaving && (expanded || isFront)
            LiuliToastCard(
              toast = item,
              stackIndex = stackIndex,
              expanded = expanded,
              openProgress = openProgress,
              isFront = isFront,
              isLeaving = isLeaving,
              leavingSwipeDirection = leaving?.swipeDirection ?: ToastSwipeDirection.None,
              allowSwipe = allowSwipe,
              side = side,
              surfaceStyle = surfaceStyle,
              backdrop = effectiveBackdrop,
              customIcon = icon,
              onExpandPile = if (!expanded && !isLeaving && allToasts.size > 1) {
                { listed = true }
              } else if (clearing && !isLeaving) {
                { clearing = false }
              } else {
                null
              },
              onDismiss = { dir ->
                if (dir != ToastSwipeDirection.None) {
                  swipeDirections[item.id] = dir
                }
                hostState.dismiss(item.id)
              },
              modifier = Modifier
                .fillMaxWidth()
                .zIndex((100 - stackIndex).toFloat() + if (isLeaving) -0.5f else 0f),
            )
          }
        }
      },
    ) { measurables, constraints ->
      val width = constraints.maxWidth
      val childConstraints = constraints.copy(minWidth = width, maxWidth = width, minHeight = 0, maxHeight = Constraints.Infinity)

      val headerPlaceable = measurables[0].measure(
        Constraints.fixed(width, headerRowPx),
      )

      val cardMeasurables = measurables.drop(1)
      val activeCount = activeVisible.size
      val cardPlaceables = arrayOfNulls<androidx.compose.ui.layout.Placeable>(cardMeasurables.size)
      val naturalHeights = IntArray(cardMeasurables.size)

      // Measure front card (index 0) first to determine pile height, plus any expanded/front cards.
      val frontHeight: Int = if (cardMeasurables.isNotEmpty()) {
        val front = cardMeasurables[0].measure(childConstraints)
        cardPlaceables[0] = front
        naturalHeights[0] = front.height
        front.height
      } else {
        0
      }

      for (i in 1 until cardMeasurables.size) {
        val measurable = cardMeasurables[i]
        val (_, stackIndex, _) = renderItems[i]
        if (stackIndex == 0 || openProgress >= 0.999f || frontHeight == 0) {
          val p = measurable.measure(childConstraints)
          cardPlaceables[i] = p
          naturalHeights[i] = p.height
        } else {
          val ownH = measurable.maxIntrinsicHeight(width).coerceAtLeast(1)
          naturalHeights[i] = ownH
          val targetH = (frontHeight + (ownH - frontHeight) * openProgress).roundToInt().coerceAtLeast(1)
          cardPlaceables[i] = measurable.measure(Constraints.fixed(width, targetH))
        }
      }

      // Prefix offsets for expanded list layout (using each card's natural height).
      val listOffsets = IntArray(cardPlaceables.size)
      var runningY = 0
      for (i in 0 until activeCount) {
        listOffsets[i] = runningY
        runningY += naturalHeights[i] + gapPx
      }
      val activeStackHeight = if (activeCount > 0) (runningY - gapPx).coerceAtLeast(0) else 0

      // For leaving cards, approximate their expanded y from frozenIndex & frontHeight.
      for (i in activeCount until cardPlaceables.size) {
        val frozenIdx = renderItems[i].second
        listOffsets[i] = if (frozenIdx < activeCount) {
          listOffsets[frozenIdx]
        } else {
          frozenIdx * (frontHeight + gapPx)
        }
      }

      val effectiveHeadReserve = if (activeCount > 1 || headerProgress > 0.01f) (headerTotalPx * headerProgress).roundToInt() else 0

      val pileHeight = if (activeCount > 0) {
        frontHeight + (activeCount - 1).coerceAtLeast(0) * peekStepPx
      } else {
        // Keep space while the last card finishes leaving
        cardPlaceables.maxOfOrNull { it?.height ?: 0 } ?: 0
      }
      val listHeight = effectiveHeadReserve + activeStackHeight
      val totalHeight = (pileHeight + (listHeight - pileHeight) * openProgress)
        .roundToInt()
        .coerceAtLeast(frontHeight)

      layout(width, totalHeight) {
        if (showHeaderNode) {
          val slideY = ((1f - headerProgress) * 8.dp.toPx()).roundToInt()
          headerPlaceable.placeRelative(0, slideY, zIndex = 200f)
        }

        // Place oldest first and newest last so paint order matches z-index cleanly.
        for (i in cardPlaceables.indices.reversed()) {
          val placeable = cardPlaceables[i] ?: continue
          val (_, stackIndex, leaving) = renderItems[i]
          val isLeaving = leaving != null
          val pileY = stackIndex * peekStepPx
          val listY = effectiveHeadReserve + listOffsets[i]
          val y = (pileY + (listY - pileY) * openProgress).roundToInt()
          val z = (100 - stackIndex).toFloat() + if (isLeaving) -0.5f else 0f
          placeable.placeRelative(0, y, zIndex = z)
        }
      }
    }
  }
}

/**
 * Drop-in floating toast host delegating to [LiuliToaster].
 */
@Composable
fun LiuliToastHost(
  hostState: LiuliToastHostState,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = null,
) {
  LiuliToaster(
    hostState = hostState,
    modifier = modifier,
    backdrop = backdrop,
  )
}

@Composable
private fun LiuliToastHeader(
  title: String?,
  side: LiuliToastSide,
  showLessLabel: String?,
  clearLabel: String,
  progress: Float,
  clearing: Boolean,
  onToggleClearing: (Boolean) -> Unit,
  onShowLess: () -> Unit,
  onClearAll: () -> Unit,
  backdrop: LiuliBackdropState?,
) {
  val colors = LiuliTheme.colors
  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val hazeColor = if (colors.isDark) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.55f)

  val buttonStyle = resolveLiuliButtonStyle(
    material = LiuliButtonMaterial.Clear,
    tint = 1f,
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(LiuliToastDefaults.HeaderRowHeight)
      .graphicsLayer { alpha = progress.coerceIn(0f, 1f) },
  ) {
    // Soft edgeless backdrop haze behind the title row (no card box, no hard border).
    if (!title.isNullOrBlank()) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .background(
            Brush.verticalGradient(
              0f to Color.Transparent,
              0.35f to hazeColor,
              0.75f to hazeColor,
              1f to Color.Transparent,
            ),
          ),
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(LiuliToastDefaults.HeaderRowHeight)
        .padding(start = 16.dp, end = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (!title.isNullOrBlank()) {
        BasicText(
          text = title,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
          style = TextStyle(
            color = textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
      } else {
        Spacer(modifier = Modifier.weight(1f))
      }

      if (showLessLabel != null) {
        LiuliToastRevealPill(
          word = showLessLabel,
          showWord = !clearing,
          style = buttonStyle,
          backdrop = backdrop,
          contentDescription = showLessLabel,
          onClick = onShowLess,
          icon = {
            Canvas(modifier = Modifier.size(12.dp)) {
              val strokePx = 2.dp.toPx()
              val s = size.minDimension / 24f
              val path = Path().apply {
                if (side == LiuliToastSide.Top) {
                  moveTo(6f * s, 15f * s)
                  lineTo(12f * s, 9f * s)
                  lineTo(18f * s, 15f * s)
                } else {
                  moveTo(6f * s, 9f * s)
                  lineTo(12f * s, 15f * s)
                  lineTo(18f * s, 9f * s)
                }
              }
              drawPath(
                path = path,
                color = textPrimary,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }
          },
        )
      }

      LiuliToastRevealPill(
        word = clearLabel,
        showWord = clearing,
        style = buttonStyle,
        backdrop = backdrop,
        contentDescription = clearLabel,
        onClick = {
          if (clearing) {
            onClearAll()
          } else {
            onToggleClearing(true)
          }
        },
        icon = {
          Canvas(modifier = Modifier.size(12.dp)) {
            val strokePx = 2.dp.toPx()
            val s = size.minDimension / 24f
            drawLine(
              color = textPrimary,
              start = Offset(6f * s, 6f * s),
              end = Offset(18f * s, 18f * s),
              strokeWidth = strokePx,
              cap = StrokeCap.Round,
            )
            drawLine(
              color = textPrimary,
              start = Offset(18f * s, 6f * s),
              end = Offset(6f * s, 18f * s),
              strokeWidth = strokePx,
              cap = StrokeCap.Round,
            )
          }
        },
      )
    }
  }
}

/**
 * Notification-center morphing glass pill (`Show less` ↔ chevron, `×` ↔ `Clear`).
 *
 * Smoothly cross-fades and interpolates content width + horizontal padding over `320ms`
 * (`cubic-bezier(0.4, 0, 0.6, 1)`), keeping the leading edge anchored with zero jump.
 */
@Composable
private fun LiuliToastRevealPill(
  word: String,
  showWord: Boolean,
  style: LiuliStyle,
  backdrop: LiuliBackdropState?,
  contentDescription: String,
  onClick: () -> Unit,
  icon: @Composable () -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)

  val specFloat = remember(a11y.reduceMotion) {
    if (a11y.reduceMotion) tween<Float>(1) else tween(LiuliToastDefaults.HeaderRevealMs, easing = ToastRevealEase)
  }
  val specDp = remember(a11y.reduceMotion) {
    if (a11y.reduceMotion) tween<Dp>(1) else tween(LiuliToastDefaults.HeaderRevealMs, easing = ToastRevealEase)
  }

  val reveal by animateFloatAsState(
    targetValue = if (showWord) 1f else 0f,
    animationSpec = specFloat,
    label = "toastPillReveal",
  )
  val hPad by animateDpAsState(
    targetValue = if (showWord) 14.dp else 10.dp,
    animationSpec = specDp,
    label = "toastPillPad",
  )

  LiuliButton(
    onClick = onClick,
    pull = false,
    size = LiuliButtonSize.Sm,
    style = style,
    backdrop = backdrop,
    contentPadding = PaddingValues(horizontal = hPad, vertical = 0.dp),
    modifier = Modifier.semantics { this.contentDescription = contentDescription },
  ) {
    Layout(
      modifier = Modifier.clipToBounds(),
      content = {
        BasicText(
          text = word,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.graphicsLayer { alpha = reveal },
          style = TextStyle(
            color = textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Box(
          modifier = Modifier.graphicsLayer { alpha = 1f - reveal },
          contentAlignment = Alignment.Center,
        ) {
          icon()
        }
      },
    ) { measurables, constraints ->
      val relaxed = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
      val wordPlaceable = measurables[0].measure(relaxed)
      val iconPlaceable = measurables[1].measure(relaxed)

      val w = (iconPlaceable.width + (wordPlaceable.width - iconPlaceable.width) * reveal)
        .roundToInt()
        .coerceAtLeast(1)
      val h = maxOf(wordPlaceable.height, iconPlaceable.height)

      layout(w, h) {
        wordPlaceable.placeRelative(0, (h - wordPlaceable.height) / 2)
        iconPlaceable.placeRelative(0, (h - iconPlaceable.height) / 2)
      }
    }
  }
}

@Composable
private fun LiuliToastCard(
  toast: LiuliToastData,
  stackIndex: Int,
  expanded: Boolean,
  openProgress: Float,
  isFront: Boolean,
  isLeaving: Boolean,
  leavingSwipeDirection: ToastSwipeDirection,
  allowSwipe: Boolean,
  side: LiuliToastSide,
  surfaceStyle: LiuliStyle,
  backdrop: LiuliBackdropState?,
  customIcon: (@Composable (LiuliToastData) -> Unit)?,
  onExpandPile: (() -> Unit)?,
  onDismiss: (ToastSwipeDirection) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val scope = rememberCoroutineScope()

  // ARRIVE spring: from 0.80x on stiffness 256, dampingRatio 0.60 while fading in over 200ms.
  val enterScale = remember(toast.id) { Animatable(if (a11y.reduceMotion) 1f else LiuliToastDefaults.ArriveFromScale) }
  val enterAlpha = remember(toast.id) { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(toast.id, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      enterScale.snapTo(1f)
      enterAlpha.snapTo(1f)
    } else {
      launch { enterAlpha.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
      launch {
        enterScale.animateTo(
          targetValue = 1f,
          animationSpec = spring(
            dampingRatio = LiuliToastDefaults.ArriveDampingRatio,
            stiffness = LiuliToastDefaults.ArriveStiffness,
          ),
        )
      }
    }
  }

  // LEAVE animation: blur text -> 10dp, scale -> 1.03x, opacity -> 0 (or slide off along swipe axis).
  val leaveProgress = remember(toast.id) { Animatable(0f) }
  LaunchedEffect(isLeaving, a11y.reduceMotion) {
    if (isLeaving) {
      if (a11y.reduceMotion) {
        leaveProgress.snapTo(1f)
      } else {
        val dur = if (leavingSwipeDirection == ToastSwipeDirection.None) {
          LiuliToastDefaults.LeaveDurationMs
        } else {
          LiuliToastDefaults.SwipeLeaveDurationMs
        }
        val easing = if (leavingSwipeDirection == ToastSwipeDirection.None) FastOutSlowInEasing else ToastSwipeOutEase
        leaveProgress.animateTo(1f, tween(dur, easing = easing))
      }
    }
  }

  val targetPileScale = LiuliToastDefaults.pileScale(stackIndex, expanded)
  val pileScale by animateFloatAsState(
    targetValue = targetPileScale,
    animationSpec = if (a11y.reduceMotion) tween(1) else tween(LiuliToastDefaults.StackTransitionMs, easing = ToastStackEase),
    label = "toastPileScale",
  )

  // Behind-front cards hide their inner content in collapsed pile (delayed when folding back so front covers them).
  val contentAlpha by animateFloatAsState(
    targetValue = if (isFront || expanded) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) {
      tween(1)
    } else {
      tween(durationMillis = 200, delayMillis = if (isFront || expanded) 0 else 220)
    },
    label = "toastContentAlpha",
  )

  val swipeX = remember(toast.id) { Animatable(0f) }
  val swipeY = remember(toast.id) { Animatable(0f) }

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)

  val lv = leaveProgress.value
  val leaveScale = 1f + (LiuliToastDefaults.LeaveScale - 1f) * lv
  val leaveAlpha = (1f - lv).coerceIn(0f, 1f)
  val leaveBlurDp = if (isLeaving && !a11y.reduceMotion) {
    // Starts at 20% of target blur on frame 1 so the first frame is crisp and never sub-pixel.
    LiuliToastDefaults.LeaveBlur * (0.20f + 0.80f * lv)
  } else {
    0.dp
  }

  val dragFade = (1f - abs(swipeX.value) / 280f).coerceIn(0.25f, 1f)
  val showCornerClose = toast.dismissible && !isLeaving && (isFront || (expanded && openProgress > 0.35f))

  Layout(
    modifier = modifier
      .offset {
        IntOffset(swipeX.value.roundToInt(), swipeY.value.roundToInt())
      }
      .graphicsLayer {
        val s = enterScale.value * pileScale * leaveScale
        scaleX = s
        scaleY = s
        transformOrigin = TransformOrigin(0.5f, 1f)
        alpha = enterAlpha.value * dragFade * leaveAlpha
        when (leavingSwipeDirection) {
          ToastSwipeDirection.Left -> translationX = -size.width * 1.10f * lv
          ToastSwipeDirection.Right -> translationX = size.width * 1.10f * lv
          ToastSwipeDirection.Up -> translationY = -size.height * 1.05f * lv
          ToastSwipeDirection.Down -> translationY = size.height * 1.05f * lv
          ToastSwipeDirection.None -> Unit
        }
      }
      .then(
        if (allowSwipe) {
          Modifier
            .pointerInput(toast.id, side) {
              detectHorizontalDragGestures(
                onDragEnd = {
                  val x = swipeX.value
                  if (abs(x) > 110f) {
                    onDismiss(if (x < 0f) ToastSwipeDirection.Left else ToastSwipeDirection.Right)
                  } else {
                    scope.launch { swipeX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f)) }
                  }
                },
                onDragCancel = {
                  scope.launch { swipeX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f)) }
                },
                onHorizontalDrag = { _, dragAmount ->
                  scope.launch { swipeX.snapTo(swipeX.value + dragAmount) }
                },
              )
            }
            .pointerInput(toast.id, side) {
              detectVerticalDragGestures(
                onDragEnd = {
                  val y = swipeY.value
                  val dismissedUp = side == LiuliToastSide.Top && y < -60f
                  val dismissedDown = side == LiuliToastSide.Bottom && y > 60f
                  when {
                    dismissedUp -> onDismiss(ToastSwipeDirection.Up)
                    dismissedDown -> onDismiss(ToastSwipeDirection.Down)
                    else -> scope.launch { swipeY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f)) }
                  }
                },
                onDragCancel = {
                  scope.launch { swipeY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f)) }
                },
                onVerticalDrag = { _, dragAmount ->
                  val resistance = if (
                    (side == LiuliToastSide.Top && swipeY.value + dragAmount > 0f) ||
                    (side == LiuliToastSide.Bottom && swipeY.value + dragAmount < 0f)
                  ) {
                    0.25f
                  } else {
                    1f
                  }
                  scope.launch {
                    swipeY.snapTo((swipeY.value + dragAmount * resistance).coerceIn(-120f, 120f))
                  }
                },
              )
            }
        } else {
          Modifier
        },
      ),
    content = {
      LiuliSurface(
        modifier = Modifier
          .fillMaxWidth()
          .then(
            if (onExpandPile != null) {
              Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpandPile,
              )
            } else {
              Modifier
            },
          ),
        shape = ContinuousRoundedCornerShape(LiuliToastDefaults.CornerRadius),
        style = surfaceStyle,
        backdrop = backdrop,
      ) {
        val contentBlurMod = if (liuliPlatformSdkInt() >= 31 && leaveBlurDp > 0.1.dp) {
          Modifier.blur(leaveBlurDp)
        } else {
          Modifier
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = contentAlpha }
            .then(contentBlurMod)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (customIcon != null) {
            customIcon(toast)
          } else if (toast.kind != LiuliToastKind.Default) {
            LiuliToastTypeIcon(
              kind = toast.kind,
              tint = textPrimary,
            )
          }

          Column(
            modifier = Modifier
              .weight(1f)
              .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            BasicText(
              text = toast.message,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(
                color = textPrimary,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
              ),
            )
            if (!toast.description.isNullOrBlank()) {
              BasicText(
                text = toast.description,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                  color = textPrimary.copy(alpha = 0.70f),
                  fontSize = 14.sp,
                  lineHeight = 19.sp,
                  fontWeight = FontWeight.Normal,
                ),
              )
            }
          }

          if (!toast.cancelLabel.isNullOrBlank()) {
            LiuliToastInlineButton(
              label = toast.cancelLabel,
              textColor = textPrimary.copy(alpha = 0.70f),
              backgroundColor = Color.Transparent,
              horizontalPadding = 10.dp,
              onClick = {
                toast.onCancel?.invoke()
                onDismiss(ToastSwipeDirection.None)
              },
            )
          }

          if (!toast.actionLabel.isNullOrBlank() && toast.onAction != null) {
            LiuliToastInlineButton(
              label = toast.actionLabel,
              textColor = textPrimary,
              backgroundColor = textPrimary.copy(alpha = 0.10f),
              horizontalPadding = 14.dp,
              onClick = {
                toast.onAction.invoke()
                onDismiss(ToastSwipeDirection.None)
              },
            )
          }
        }
      }

      // Floating corner close disc (`-6dp, -6dp`, 22dp circle) — matches notification close affordance.
      if (showCornerClose) {
        LiuliToastCornerCloseButton(
          isDark = colors.isDark,
          onClick = { onDismiss(ToastSwipeDirection.None) },
        )
      }
    },
    measurePolicy = object : androidx.compose.ui.layout.MeasurePolicy {
      override fun androidx.compose.ui.layout.MeasureScope.measure(
        measurables: List<androidx.compose.ui.layout.Measurable>,
        constraints: Constraints,
      ): androidx.compose.ui.layout.MeasureResult {
        val surfacePlaceable = measurables[0].measure(constraints)
        val closePlaceable = measurables.getOrNull(1)?.measure(Constraints())
        val cornerOffset = (-6).dp.roundToPx()
        return layout(surfacePlaceable.width, surfacePlaceable.height) {
          surfacePlaceable.placeRelative(0, 0)
          closePlaceable?.placeRelative(cornerOffset, cornerOffset, zIndex = 2f)
        }
      }

      override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicHeight(
        measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>,
        width: Int,
      ): Int = measurables.firstOrNull()?.maxIntrinsicHeight(width) ?: 0
    },
  )
}

@Composable
private fun LiuliToastInlineButton(
  label: String,
  textColor: Color,
  backgroundColor: Color,
  horizontalPadding: Dp,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.97f else 1f,
    animationSpec = tween(120),
    label = "toastActionPress",
  )

  Box(
    modifier = Modifier
      .height(32.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(ContinuousRoundedCornerShape.Capsule)
      .background(backgroundColor)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = horizontalPadding),
    contentAlignment = Alignment.Center,
  ) {
    BasicText(
      text = label,
      maxLines = 1,
      style = TextStyle(
        color = textColor,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

@Composable
private fun LiuliToastCornerCloseButton(
  isDark: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.92f else 1f,
    animationSpec = tween(120),
    label = "toastCornerCloseScale",
  )

  val fill = if (isDark) Color(0xFF262626) else Color.White
  val ring = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.12f)
  val glyph = if (isDark) Color(0xFFD4D4D4) else Color(0xFF525252)

  Box(
    modifier = modifier
      .size(22.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .shadow(elevation = 3.dp, shape = CircleShape, ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.16f))
      .clip(CircleShape)
      .background(fill)
      .border(width = 0.5.dp, color = ring, shape = CircleShape)
      .semantics { contentDescription = "Close" }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(10.dp)) {
      val strokePx = 1.6.dp.toPx()
      val s = size.minDimension / 24f
      drawLine(
        color = glyph,
        start = Offset(6f * s, 6f * s),
        end = Offset(18f * s, 18f * s),
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = glyph,
        start = Offset(18f * s, 6f * s),
        end = Offset(6f * s, 18f * s),
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
      )
    }
  }
}

/**
 * Monochrome `20dp` stroke vector status icons matching `LiuliToaster` semantic kinds:
 * - [LiuliToastKind.Success]: subtle ring (`0.35` alpha) + animated draw-in checkmark.
 * - [LiuliToastKind.Info]: subtle ring (`0.35` alpha) + `i` mark.
 * - [LiuliToastKind.Warning]: subtle triangle (`0.35` alpha) + `!` mark.
 * - [LiuliToastKind.Error]: subtle ring (`0.35` alpha) + `×` mark.
 * - [LiuliToastKind.Loading]: subtle track (`0.20` alpha) + smoothly rotating 90° arc.
 */
@Composable
private fun LiuliToastTypeIcon(
  kind: LiuliToastKind,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  val a11y = LiuliTheme.accessibility

  when (kind) {
    LiuliToastKind.Default -> Unit

    LiuliToastKind.Success -> {
      val drawProgress = remember(kind) { Animatable(if (a11y.reduceMotion) 1f else 0f) }
      LaunchedEffect(kind, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
          drawProgress.snapTo(1f)
        } else {
          drawProgress.snapTo(0f)
          drawProgress.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
      }
      val fullPath = remember { Path() }
      val partialPath = remember { Path() }
      val measure = remember { PathMeasure() }

      Canvas(modifier = modifier.size(20.dp)) {
        val s = size.minDimension / 24f
        val strokePx = 2f * s
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
          color = tint.copy(alpha = 0.35f),
          radius = 9f * s,
          center = Offset(12f * s, 12f * s),
          style = stroke,
        )
        fullPath.reset()
        fullPath.moveTo(8f * s, 12.5f * s)
        fullPath.lineTo(10.75f * s, 15.25f * s)
        fullPath.lineTo(16f * s, 9.5f * s)
        measure.setPath(fullPath, false)
        partialPath.reset()
        measure.getSegment(0f, measure.length * drawProgress.value, partialPath, true)
        drawPath(path = partialPath, color = tint, style = stroke)
      }
    }

    LiuliToastKind.Info -> {
      Canvas(modifier = modifier.size(20.dp)) {
        val s = size.minDimension / 24f
        val strokePx = 2f * s
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
          color = tint.copy(alpha = 0.35f),
          radius = 9f * s,
          center = Offset(12f * s, 12f * s),
          style = stroke,
        )
        drawLine(
          color = tint,
          start = Offset(12f * s, 11f * s),
          end = Offset(12f * s, 16.5f * s),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = tint,
          radius = 1.05f * s,
          center = Offset(12f * s, 7.75f * s),
        )
      }
    }

    LiuliToastKind.Warning -> {
      Canvas(modifier = modifier.size(20.dp)) {
        val s = size.minDimension / 24f
        val strokePx = 2f * s
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val triangle = Path().apply {
          moveTo(12f * s, 4.5f * s)
          lineTo(20.5f * s, 19f * s)
          lineTo(3.5f * s, 19f * s)
          close()
        }
        drawPath(path = triangle, color = tint.copy(alpha = 0.35f), style = stroke)
        drawLine(
          color = tint,
          start = Offset(12f * s, 10.5f * s),
          end = Offset(12f * s, 14.25f * s),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = tint,
          radius = 1.05f * s,
          center = Offset(12f * s, 16.9f * s),
        )
      }
    }

    LiuliToastKind.Error -> {
      Canvas(modifier = modifier.size(20.dp)) {
        val s = size.minDimension / 24f
        val strokePx = 2f * s
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
          color = tint.copy(alpha = 0.35f),
          radius = 9f * s,
          center = Offset(12f * s, 12f * s),
          style = stroke,
        )
        drawLine(
          color = tint,
          start = Offset(9f * s, 9f * s),
          end = Offset(15f * s, 15f * s),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = tint,
          start = Offset(15f * s, 9f * s),
          end = Offset(9f * s, 15f * s),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
      }
    }

    LiuliToastKind.Loading -> {
      val angleState = if (a11y.reduceMotion) {
        null
      } else {
        val infinite = rememberInfiniteTransition(label = "toastLoadingSpin")
        infinite.animateFloat(
          initialValue = 0f,
          targetValue = 360f,
          animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
          label = "toastSpinAngle",
        )
      }

      Canvas(modifier = modifier.size(20.dp)) {
        val s = size.minDimension / 24f
        val strokePx = 2f * s
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val radius = 9f * s
        drawCircle(
          color = tint.copy(alpha = 0.20f),
          radius = radius,
          center = Offset(12f * s, 12f * s),
          style = stroke,
        )
        rotate(degrees = angleState?.value ?: 0f, pivot = Offset(12f * s, 12f * s)) {
          drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(3f * s, 3f * s),
            size = Size(18f * s, 18f * s),
            style = stroke,
          )
        }
      }
    }
  }
}

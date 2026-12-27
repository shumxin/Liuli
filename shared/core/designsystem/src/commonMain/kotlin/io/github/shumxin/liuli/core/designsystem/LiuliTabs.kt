package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.liuliSupportsRealtimeShaders
import io.github.shumxin.liuli.core.optics.liuliTabsLensEffect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Option descriptor for [LiuliTabs].
 */
@Immutable
data class LiuliTabOption<T>(
  val value: T,
  val label: String? = null,
  val icon: (@Composable (Color) -> Unit)? = null,
  val contentDescription: String? = null,
)

/**
 * Segment size scale aligned with Liquid Glass Tabs (`sm`: 28dp, `md`: 32dp, `lg`: 40dp segment
 * height inside a 4dp-padded track -> 36 / 40 / 48 dp total row height).
 */
enum class LiuliTabSize(
  val itemHeight: Dp,
  val horizontalPadding: Dp,
  val fontSize: TextUnit,
  val iconSize: Dp,
  val iconGap: Dp,
  /** Concentric outer corner radius when stacked vertically (`itemHeight / 2 + 4dp`). */
  val verticalOuterCorner: Dp,
) {
  Sm(
    itemHeight = 28.dp,
    horizontalPadding = 12.dp,
    fontSize = 12.sp,
    iconSize = 14.dp,
    iconGap = 6.dp,
    verticalOuterCorner = 18.dp,
  ),
  Md(
    itemHeight = 32.dp,
    horizontalPadding = 14.dp,
    fontSize = 13.sp,
    iconSize = 16.dp,
    iconGap = 6.dp,
    verticalOuterCorner = 20.dp,
  ),
  Lg(
    itemHeight = 40.dp,
    horizontalPadding = 16.dp,
    fontSize = 14.sp,
    iconSize = 16.dp,
    iconGap = 8.dp,
    verticalOuterCorner = 24.dp,
  ),
}

enum class LiuliTabsOrientation {
  Horizontal,
  Vertical,
}

internal const val TABS_TRAVEL_SWELL_W = 0.12f
internal const val TABS_TRAVEL_SWELL_H = 0.35f
internal const val TABS_HOLD_MILLIS = 100L

internal data class TabOptionBox(
  val cx: Float,
  val cy: Float,
  val width: Float,
  val height: Float,
)

internal fun findNearestTabIndex(
  x: Float,
  y: Float,
  boxes: Map<Int, TabOptionBox>,
  vertical: Boolean,
): Int? {
  var bestIndex: Int? = null
  var bestDist = Float.POSITIVE_INFINITY
  for ((idx, box) in boxes) {
    val d = if (vertical) {
      abs(box.cy - y) + max(0f, abs(box.cx - x) - box.width * 0.5f) * 4f
    } else {
      abs(box.cx - x) + abs(box.cy - y) * 4f
    }
    if (d < bestDist) {
      bestDist = d
      bestIndex = idx
    }
  }
  return bestIndex
}

internal fun clampLensGoal(
  x: Float,
  y: Float,
  boxes: Map<Int, TabOptionBox>,
  near: TabOptionBox,
  vertical: Boolean,
): TabOptionBox {
  if (boxes.isEmpty()) return near
  return if (vertical) {
    val minY = boxes.values.minOf { it.cy }
    val maxY = boxes.values.maxOf { it.cy }
    TabOptionBox(cx = near.cx, cy = y.coerceIn(minY, maxY), width = near.width, height = near.height)
  } else {
    val minX = boxes.values.minOf { it.cx }
    val maxX = boxes.values.maxOf { it.cx }
    TabOptionBox(cx = x.coerceIn(minX, maxX), cy = near.cy, width = near.width, height = near.height)
  }
}

internal fun tabsSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
  val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

internal fun computeTabArrivalThreshold(axisSize: Float, travelSpan: Float): Float =
  max(axisSize, travelSpan) * 0.06f

internal fun isTabLensTraveling(
  dragging: Boolean,
  alreadyArrived: Boolean,
  distToGoal: Float,
  arrivalThreshold: Float,
): Boolean = !dragging && !alreadyArrived && distToGoal > arrivalThreshold

internal fun resolveTabBaseLabelColor(
  isDisplaySelected: Boolean,
  restingPillAlpha: Float,
  selectedColor: Color,
  unselectedColor: Color,
): Color = if (isDisplaySelected && restingPillAlpha > 0.35f) {
  selectedColor
} else {
  unselectedColor
}

/**
 * Liquid Glass Tabs / Segmented Control whose selection travels as a magnifying, refracting
 * Liquid Glass lens (`https://liquidglass.onemorethink.dev/docs/tabs`).
 *
 * - **Tap**: selection leaves its flat resting pill, swells (+12% W, +35% H) into a clear
 *   magnifying glass lens that bends labels as it travels across, then settles with a brief rim light.
 * - **Press & Hold**: on the selected option opens the lens in place; on another option buds clear
 *   glass under the finger after 100ms while the resting pill fades out.
 * - **Drag**: slide continuously across horizontal or vertical segments and release to choose.
 */
@Composable
fun <T> LiuliTabs(
  options: List<LiuliTabOption<T>>,
  selectedValue: T?,
  onValueChange: (T) -> Unit,
  modifier: Modifier = Modifier,
  orientation: LiuliTabsOrientation = LiuliTabsOrientation.Horizontal,
  size: LiuliTabSize = LiuliTabSize.Md,
  highlightColor: Color = Color.Unspecified,
  trackColor: Color = Color.Unspecified,
  selectedContentColor: Color = Color.Unspecified,
  unselectedContentColor: Color = Color.Unspecified,
  equalWidth: Boolean = false,
  enabled: Boolean = true,
) {
  if (options.isEmpty()) return

  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val isVertical = orientation == LiuliTabsOrientation.Vertical
  val resolvedTrackColor = when {
    trackColor != Color.Unspecified -> trackColor
    colors.isDark -> Color.White.copy(alpha = 0.08f)
    else -> Color.Black.copy(alpha = 0.055f)
  }
  val resolvedHighlightColor = when {
    highlightColor != Color.Unspecified -> highlightColor
    colors.isDark -> Color(0xFF404040)
    else -> Color.White
  }
  val resolvedSelectedColor = when {
    selectedContentColor != Color.Unspecified -> selectedContentColor
    else -> colors.inkPrimary
  }
  val resolvedUnselectedColor = when {
    unselectedContentColor != Color.Unspecified -> unselectedContentColor
    colors.isDark -> Color(0xFFA3A3A3)
    else -> Color(0xFF737373)
  }

  val selectedIndex = remember(options, selectedValue) {
    options.indexOfFirst { it.value == selectedValue }
  }
  val currentOptions by rememberUpdatedState(options)
  val currentSelectedIndex by rememberUpdatedState(selectedIndex)
  val currentOnValueChange by rememberUpdatedState(onValueChange)
  val currentReduceMotion by rememberUpdatedState(a11y.reduceMotion)

  val optionBoxes = remember { mutableStateMapOf<Int, TabOptionBox>() }

  // Analytic damped springs for the traveling glass lens
  val mx = remember { LiuliDampedSpring() }
  val my = remember { LiuliDampedSpring() }
  val mw = remember { LiuliDampedSpring() }
  val mh = remember { LiuliDampedSpring() }
  val pressSpring = remember { LiuliDampedSpring() }
  val budSpring = remember { LiuliDampedSpring(value = 1f) }

  var lensActive by remember { mutableStateOf(false) }
  var isPressed by remember { mutableStateOf(false) }
  var isApart by remember { mutableStateOf(false) }
  var isLeaving by remember { mutableStateOf(false) }
  var dragPos by remember { mutableStateOf<Offset?>(null) }
  var wasTraveling by remember { mutableStateOf(false) }
  var landingGlow by remember { mutableFloatStateOf(0f) }
  var frameTick by remember { mutableIntStateOf(0) }
  var lastSyncedIndex by remember { mutableIntStateOf(selectedIndex) }
  // Tracks the newly chosen tab synchronously on pointer release so the VSync physics loop
  // never pulls back toward the previous tab during the 1 frame before `selectedIndex` recomposes.
  var optimisticIndex by remember { mutableStateOf<Int?>(null) }
  var trackPaddingPx by remember { mutableFloatStateOf(with(density) { 4.dp.toPx() }) }
  trackPaddingPx = with(density) { 4.dp.toPx() }

  fun snapLensTo(box: TabOptionBox) {
    mx.snapTo(box.cx)
    my.snapTo(box.cy)
    mw.snapTo(box.width)
    mh.snapTo(box.height)
  }

  // Trigger lens travel whenever `selectedIndex` changes programmatically or via tap
  LaunchedEffect(selectedIndex, optionBoxes.size, a11y.reduceMotion) {
    optimisticIndex = null
    val targetBox = optionBoxes[selectedIndex]
    if (targetBox == null) {
      lastSyncedIndex = selectedIndex
      return@LaunchedEffect
    }
    if (lastSyncedIndex != selectedIndex) {
      val prevBox = optionBoxes[lastSyncedIndex]
      lastSyncedIndex = selectedIndex
      if (isApart) {
        isApart = false
        isLeaving = false
      }
      if (!a11y.reduceMotion && prevBox != null) {
        if (!lensActive) {
          snapLensTo(prevBox)
          pressSpring.snapTo(0f)
          budSpring.snapTo(1f)
          lensActive = true
        }
      } else {
        snapLensTo(targetBox)
        lensActive = false
        pressSpring.snapTo(0f)
      }
    } else if (!lensActive) {
      snapLensTo(targetBox)
    }
  }

  // 60/120fps physics loop — runs continuously while `lensActive` is true (never restarted on drag moves!)
  LaunchedEffect(lensActive, a11y.reduceMotion) {
    if (!lensActive) return@LaunchedEffect
    if (a11y.reduceMotion) {
      lensActive = false
      isApart = false
      isLeaving = false
      optimisticIndex = null
      pressSpring.snapTo(0f)
      budSpring.snapTo(1f)
      landingGlow = 0f
      return@LaunchedEffect
    }

    var lastNanos = 0L
    var lastGoalIndex = -1
    var travelSpan = 0f
    var travelArrived = false
    while (lensActive) {
      val stillRunning = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now

        val effectiveIndex = optimisticIndex ?: currentSelectedIndex
        val targetBox = optionBoxes[effectiveIndex]
        if (targetBox == null) {
          lensActive = false
          optimisticIndex = null
          wasTraveling = false
          return@withFrameNanos false
        }

        val curDrag = dragPos
        val dragging = curDrag != null
        if (dragging || isApart) {
          lastGoalIndex = -1
          travelSpan = 0f
          travelArrived = false
        } else if (lastGoalIndex != effectiveIndex) {
          lastGoalIndex = effectiveIndex
          travelSpan = hypot(mx.value - targetBox.cx, my.value - targetBox.cy)
          travelArrived = false
        }

        val goal = when {
          dragging -> {
            val nearIdx = findNearestTabIndex(curDrag.x, curDrag.y, optionBoxes, isVertical)
            val nearBox = nearIdx?.let { optionBoxes[it] } ?: targetBox
            clampLensGoal(curDrag.x, curDrag.y, optionBoxes, nearBox, isVertical)
          }
          isApart -> TabOptionBox(mx.value, my.value, mw.value, mh.value)
          else -> targetBox
        }

        val sp = if (dragging) LiuliEngineSprings.Drag else LiuliEngineSprings.Slide
        val m1 = mx.step(goal.cx, sp, dt)
        val m2 = my.step(goal.cy, sp, dt)
        val m3 = mw.step(goal.width, sp, dt)
        val m4 = mh.step(goal.height, sp, dt)

        val axisSize = if (isVertical) targetBox.height else targetBox.width
        val distToGoal = hypot(mx.value - goal.cx, my.value - goal.cy)
        val arrivalThreshold = computeTabArrivalThreshold(axisSize, travelSpan)
        if (!dragging && !isApart && distToGoal <= arrivalThreshold) {
          travelArrived = true
        }
        val traveling = isTabLensTraveling(
          dragging = dragging || isApart,
          alreadyArrived = travelArrived,
          distToGoal = distToGoal,
          arrivalThreshold = arrivalThreshold,
        )

        if (wasTraveling && !traveling && !isPressed && !isApart && !isLeaving) {
          landingGlow = 1f
        }
        wasTraveling = traveling

        val open = isPressed || traveling || isApart
        val m5 = pressSpring.step(if (open) 1f else 0f, LiuliEngineSprings.Press, dt)
        val m6 = budSpring.step(if (isLeaving) 0f else 1f, LiuliEngineSprings.Press, dt)

        if (landingGlow > 0.004f) {
          landingGlow = (landingGlow - dt * 3.4f).coerceAtLeast(0f)
        } else {
          landingGlow = 0f
        }

        if (isLeaving && budSpring.value < 0.02f) {
          lensActive = false
          isApart = false
          isLeaving = false
          optimisticIndex = null
          wasTraveling = false
          pressSpring.snapTo(0f)
          budSpring.snapTo(1f)
          landingGlow = 0f
          return@withFrameNanos false
        }

        val moving = m1 || m2 || m3 || m4 || m5 || m6 || landingGlow > 0.004f
        if (!moving && !isPressed && !isApart) {
          snapLensTo(targetBox)
          optimisticIndex = null
          wasTraveling = false
          lensActive = false
          return@withFrameNanos false
        }

        frameTick++
        true
      }
      if (!stillRunning) break
    }
  }

  // Visual bleed around track so +35% swollen lens & drop shadow never clip without affecting layout
  val padXDp = 18.dp
  val padTopDp = 18.dp
  val padBottomDp = 26.dp
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  val trackShape = remember(isVertical, size) {
    if (isVertical) ContinuousRoundedCornerShape(size.verticalOuterCorner)
    else ContinuousRoundedCornerShape.Capsule
  }
  val itemShape = ContinuousRoundedCornerShape.Capsule
  val touchSlopPx = with(density) { 4.dp.toPx() }

  val pendingTravel = !a11y.reduceMotion &&
    !lensActive &&
    selectedIndex != lastSyncedIndex &&
    optionBoxes[lastSyncedIndex] != null &&
    optionBoxes[selectedIndex] != null
  val displaySelectedIndex = if (pendingTravel) lastSyncedIndex else selectedIndex

  // Resting highlight fades smoothly only when glass buds apart on another option;
  // during normal travel/landing handoff it switches synchronously on the exact same frame as
  // `lensActive` (avoiding `animateFloatAsState`'s 1-frame coroutine lag & 140ms fade-in flicker).
  val apartPillAlpha by animateFloatAsState(
    targetValue = if (isApart && !isLeaving) 0f else 1f,
    animationSpec = if (a11y.reduceMotion) snap() else tween(140),
    label = "tabsApartPillAlpha",
  )
  val restingPillAlpha = when {
    isApart -> apartPillAlpha
    lensActive -> 0f
    else -> 1f
  }

  var hostLayerSize by remember { mutableStateOf(IntSize.Zero) }
  val frontClipPath = remember { Path() }

  val supportsAgslLens = liuliSupportsRealtimeShaders()
  val agslLensEnabled = lensActive &&
    !a11y.reduceMotion &&
    supportsAgslLens &&
    hostLayerSize.width > 0 &&
    hostLayerSize.height > 0

  fun readBudScale(): Float {
    frameTick
    return budSpring.value.coerceIn(0f, 1.15f)
  }

  fun readPressVal(): Float {
    frameTick
    return pressSpring.value.coerceIn(-0.12f, 1.15f)
  }

  fun readPressClamped(): Float {
    frameTick
    return pressSpring.value.coerceIn(0f, 1f)
  }

  fun readLensValid(): Boolean {
    frameTick
    return lensActive && budSpring.value.coerceIn(0f, 1.15f) >= 0.02f && mw.value > 2f && mh.value > 2f
  }

  fun readSwollenHalfW(): Float = (mw.value * 0.5f) * (1f + TABS_TRAVEL_SWELL_W * readPressVal()) * readBudScale()
  fun readSwollenHalfH(): Float = (mh.value * 0.5f) * (1f + TABS_TRAVEL_SWELL_H * readPressVal()) * readBudScale()
  fun readLensCenterX(): Float {
    frameTick
    return padXPx + trackPaddingPx + mx.value
  }
  fun readLensCenterY(): Float {
    frameTick
    return padTopPx + trackPaddingPx + my.value
  }
  fun readFrontLabelAlpha(): Float {
    if (!readLensValid()) return 0f
    val bud = readBudScale().coerceIn(0f, 1f)
    return if (!supportsAgslLens) {
      bud
    } else {
      val frost = (1f - readPressClamped()).coerceIn(0f, 1f)
      tabsSmoothstep(0.04f, 0.40f, frost) * bud
    }
  }

  // Outer Layout reports exact track bounds while allowing visual overflow for the swollen lens
  Layout(
    modifier = modifier.selectableGroup(),
    content = {
      Box {
        Box(
          modifier = Modifier
            .onSizeChanged { hostLayerSize = it }
            .liuliTabsLensEffect(
              enabled = agslLensEnabled,
              lensCenterX = { readLensCenterX() },
              lensCenterY = { readLensCenterY() },
              lensHalfWidth = { readSwollenHalfW() },
              lensHalfHeight = { readSwollenHalfH() },
              lensRadius = { min(readSwollenHalfW(), readSwollenHalfH()) },
              pressProgress = { readPressClamped() },
              strength = { if (readLensValid()) readBudScale().coerceIn(0f, 1f) else 0f },
              highlightColor = resolvedHighlightColor,
              isDark = colors.isDark,
              landingGlow = {
                frameTick
                landingGlow
              },
            )
            .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
        ) {
        // Track container
        Box(
          modifier = Modifier
            .clip(trackShape)
            .background(resolvedTrackColor)
            .pointerInput(enabled, isVertical, options.size) {
              if (!enabled) return@pointerInput
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val downLocal = Offset(down.position.x - trackPaddingPx, down.position.y - trackPaddingPx)
                val hitIdx = findNearestTabIndex(downLocal.x, downLocal.y, optionBoxes, isVertical)
                  ?: return@awaitEachGesture

                val isSelectedOption = hitIdx == currentSelectedIndex
                var moved = false
                var holdJob: Job? = null

                fun appearAt(pos: Offset) {
                  if (!isPressed || lensActive || currentReduceMotion) return
                  val nearIdx = findNearestTabIndex(pos.x, pos.y, optionBoxes, isVertical) ?: return
                  val nearBox = optionBoxes[nearIdx] ?: return
                  val clamped = clampLensGoal(pos.x, pos.y, optionBoxes, nearBox, isVertical)
                  snapLensTo(clamped)
                  budSpring.snapTo(0f)
                  pressSpring.snapTo(1f)
                  isApart = true
                  isLeaving = false
                  lensActive = true
                  dragPos = pos
                }

                optimisticIndex = null
                if (isLeaving) {
                  lensActive = false
                  isApart = false
                  isLeaving = false
                  budSpring.snapTo(1f)
                }

                isPressed = true
                if (!currentReduceMotion) {
                  if (isSelectedOption) {
                    optionBoxes[currentSelectedIndex]?.let { box ->
                      if (!lensActive) {
                        snapLensTo(box)
                        budSpring.snapTo(1f)
                        lensActive = true
                      }
                    }
                  } else {
                    holdJob = scope.launch {
                      delay(TABS_HOLD_MILLIS)
                      appearAt(downLocal)
                    }
                  }
                }

                var pointerUp = false
                var lastLocal = downLocal
                while (true) {
                  val event = awaitPointerEvent(PointerEventPass.Main)
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  if (!change.pressed) {
                    pointerUp = true
                    lastLocal = Offset(change.position.x - trackPaddingPx, change.position.y - trackPaddingPx)
                    break
                  }
                  if (change.isConsumed) {
                    break
                  }
                  val pos = Offset(change.position.x - trackPaddingPx, change.position.y - trackPaddingPx)
                  lastLocal = pos
                  val axisDelta = if (isVertical) abs(pos.y - downLocal.y) else abs(pos.x - downLocal.x)
                  if (!moved && axisDelta >= touchSlopPx) {
                    moved = true
                    holdJob?.cancel()
                    holdJob = null
                    if (!currentReduceMotion && !lensActive && !isSelectedOption) {
                      appearAt(pos)
                    }
                    dragPos = pos
                    change.consume()
                  } else if (moved) {
                    dragPos = pos
                    change.consume()
                  }
                }

                holdJob?.cancel()
                isPressed = false
                val finalDrag = dragPos
                dragPos = null

                // Damp high-frequency drag velocity before handing off to the gentler Slide spring
                // so dragging into the leftmost/rightmost edge never bounces violently off the wall.
                if (moved && finalDrag != null) {
                  mx.velocity *= 0.2f
                  my.velocity *= 0.2f
                }

                if (pointerUp) {
                  val targetIdx = if (moved && finalDrag != null) {
                    findNearestTabIndex(finalDrag.x, finalDrag.y, optionBoxes, isVertical)
                  } else {
                    findNearestTabIndex(lastLocal.x, lastLocal.y, optionBoxes, isVertical) ?: hitIdx
                  }
                  if (targetIdx != null && targetIdx != currentSelectedIndex && targetIdx in currentOptions.indices) {
                    // Lock the optimistic target AND activate the traveling lens synchronously BEFORE
                    // `onValueChange` so: (1) the destination tab never flashes its resting pill, and
                    // (2) the physics loop never pulls backward toward the old tab for 1 frame on release!
                    if (!currentReduceMotion && !lensActive) {
                      optionBoxes[currentSelectedIndex]?.let { prevBox ->
                        snapLensTo(prevBox)
                        pressSpring.snapTo(0f)
                        budSpring.snapTo(1f)
                        lensActive = true
                      }
                    }
                    optimisticIndex = targetIdx
                    isApart = false
                    currentOnValueChange(currentOptions[targetIdx].value)
                  } else if (moved && finalDrag != null) {
                    isApart = false
                  } else if (isApart) {
                    isLeaving = true
                  }
                } else {
                  if (isApart) {
                    isLeaving = true
                  }
                }
              }
            }
            .padding(4.dp),
        ) {
          val itemContent: @Composable (Int, LiuliTabOption<T>, Modifier) -> Unit = { index, option, itemMod ->
            val isSelected = index == selectedIndex
            val showsRestingPill = index == displaySelectedIndex
            val labelColor = resolveTabBaseLabelColor(
              isDisplaySelected = showsRestingPill,
              restingPillAlpha = restingPillAlpha,
              selectedColor = resolvedSelectedColor,
              unselectedColor = resolvedUnselectedColor,
            )
            Box(
              modifier = itemMod
                .height(size.itemHeight)
                .onGloballyPositioned { coords ->
                  val rect: Rect = coords.boundsInParent()
                  if (rect.width >= 2f && rect.height >= 2f) {
                    optionBoxes[index] = TabOptionBox(
                      cx = rect.center.x,
                      cy = rect.center.y,
                      width = rect.width,
                      height = rect.height,
                    )
                  }
                }
                .semantics {
                  role = Role.RadioButton
                  selected = isSelected
                  val desc = option.contentDescription ?: option.label
                  if (desc != null) contentDescription = desc
                },
              contentAlignment = Alignment.Center,
            ) {
              // Resting flat highlight pill (hides seamlessly while traveling glass lens is active)
              if (showsRestingPill && restingPillAlpha > 0.01f) {
                Box(
                  modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = restingPillAlpha }
                    .clip(itemShape)
                    .background(resolvedHighlightColor),
                )
              }

              Row(
                modifier = Modifier.padding(horizontal = size.horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(size.iconGap),
              ) {
                if (option.icon != null) {
                  Box(
                    modifier = Modifier.size(size.iconSize),
                    contentAlignment = Alignment.Center,
                  ) {
                    option.icon.invoke(labelColor)
                  }
                }
                if (!option.label.isNullOrEmpty()) {
                  BasicText(
                    text = option.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                      color = labelColor,
                      fontSize = size.fontSize,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  )
                }
              }
            }
          }

          if (isVertical) {
            Column(
              modifier = Modifier.width(IntrinsicSize.Max),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              options.forEachIndexed { index, option ->
                itemContent(index, option, Modifier.fillMaxWidth())
              }
            }
          } else {
            Row(
              modifier = if (equalWidth) Modifier.fillMaxWidth() else Modifier,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              options.forEachIndexed { index, option ->
                val mod = if (equalWidth) Modifier.weight(1f) else Modifier
                itemContent(index, option, mod)
              }
            }
          }
        }

        // Pre-API 33 fallback canvas glass lens (API 26–32)
        if (lensActive && !a11y.reduceMotion && !supportsAgslLens) {
          Canvas(modifier = Modifier.matchParentSize()) {
            if (!readLensValid()) return@Canvas
            val budScale = readBudScale()
            val pressClamped = readPressClamped()
            val frost = (1f - pressClamped).coerceIn(0f, 1f)
            val sHalfW = readSwollenHalfW()
            val sHalfH = readSwollenHalfH()
            val lr = min(sHalfW, sHalfH)
            val left = readLensCenterX() - padXPx - sHalfW
            val top = readLensCenterY() - padTopPx - sHalfH
            val lensSize = Size(sHalfW * 2f, sHalfH * 2f)
            val corner = CornerRadius(lr, lr)
            val fillAlpha = (tabsSmoothstep(0.06f, 0.92f, frost) * 0.84f + 0.16f) * budScale.coerceIn(0f, 1f)
            drawRoundRect(
              color = resolvedHighlightColor.copy(alpha = fillAlpha),
              topLeft = Offset(left, top),
              size = lensSize,
              cornerRadius = corner,
            )
            val rimAlpha = pressClamped * budScale.coerceIn(0f, 1f)
            if (rimAlpha > 0.01f) {
              drawRoundRect(
                brush = Brush.linearGradient(
                  colors = listOf(
                    Color.White.copy(alpha = 0.78f * rimAlpha),
                    Color.White.copy(alpha = 0.18f * rimAlpha),
                    Color.White.copy(alpha = 0.50f * rimAlpha),
                  ),
                  start = Offset(left, top),
                  end = Offset(left + lensSize.width, top + lensSize.height),
                ),
                topLeft = Offset(left, top),
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = 1.5f),
              )
            }
          }
        }
        }

        // Crisp foreground label overlay clipped strictly to the settling lens pill in draw phase
        // so text never washes out behind the solidifying highlight pill (zero recompositions/allocs).
        if (lensActive && !a11y.reduceMotion && hostLayerSize.width > 0 && hostLayerSize.height > 0) {
          Box(
            modifier = Modifier
              .matchParentSize()
              .graphicsLayer {
                alpha = readFrontLabelAlpha()
              }
              .drawWithContent {
                val fa = readFrontLabelAlpha()
                if (fa <= 0.01f) return@drawWithContent
                val sHalfW = readSwollenHalfW()
                val sHalfH = readSwollenHalfH()
                val lcx = readLensCenterX()
                val lcy = readLensCenterY()
                val lr = min(sHalfW, sHalfH)
                frontClipPath.reset()
                frontClipPath.addRoundRect(
                  RoundRect(
                    left = lcx - sHalfW,
                    top = lcy - sHalfH,
                    right = lcx + sHalfW,
                    bottom = lcy + sHalfH,
                    cornerRadius = CornerRadius(lr, lr),
                  ),
                )
                clipPath(frontClipPath) {
                  this@drawWithContent.drawContent()
                }
              },
          ) {
            Box(
              modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                  val magScale = if (supportsAgslLens) 1f + 0.12f * readPressClamped() else 1f
                  val lcx = readLensCenterX()
                  val lcy = readLensCenterY()
                  scaleX = magScale
                  scaleY = magScale
                  transformOrigin = TransformOrigin(
                    pivotFractionX = (lcx / hostLayerSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                    pivotFractionY = (lcy / hostLayerSize.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                  )
                }
                .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp)
                .padding(4.dp),
            ) {
              val frontItem: @Composable (LiuliTabOption<T>, Modifier) -> Unit = { option, itemMod ->
                Box(
                  modifier = itemMod.height(size.itemHeight),
                  contentAlignment = Alignment.Center,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = size.horizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(size.iconGap),
                  ) {
                    if (option.icon != null) {
                      Box(
                        modifier = Modifier.size(size.iconSize),
                        contentAlignment = Alignment.Center,
                      ) {
                        option.icon.invoke(resolvedSelectedColor)
                      }
                    }
                    if (!option.label.isNullOrEmpty()) {
                      BasicText(
                        text = option.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                          color = resolvedSelectedColor,
                          fontSize = size.fontSize,
                          fontWeight = FontWeight.SemiBold,
                        ),
                      )
                    }
                  }
                }
              }

              if (isVertical) {
                Column(
                  modifier = Modifier.width(IntrinsicSize.Max),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  options.forEach { option ->
                    frontItem(option, Modifier.fillMaxWidth())
                  }
                }
              } else {
                Row(
                  modifier = if (equalWidth) Modifier.fillMaxWidth() else Modifier,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  options.forEach { option ->
                    val mod = if (equalWidth) Modifier.weight(1f) else Modifier
                    frontItem(option, mod)
                  }
                }
              }
            }
          }
        }
      }
    },
  ) { measurables, constraints ->
    val extraW = padXPx * 2
    val extraH = padTopPx + padBottomPx
    val expanded = Constraints(
      minWidth = (constraints.minWidth + extraW).coerceAtMost(Constraints.Infinity),
      maxWidth = if (constraints.hasBoundedWidth) {
        (constraints.maxWidth + extraW).coerceAtLeast(constraints.minWidth + extraW)
      } else {
        Constraints.Infinity
      },
      minHeight = (constraints.minHeight + extraH).coerceAtMost(Constraints.Infinity),
      maxHeight = if (constraints.hasBoundedHeight) {
        (constraints.maxHeight + extraH).coerceAtLeast(constraints.minHeight + extraH)
      } else {
        Constraints.Infinity
      },
    )
    val placeable = measurables[0].measure(expanded)
    val trackW = (placeable.width - extraW).coerceAtLeast(0)
    val trackH = (placeable.height - extraH).coerceAtLeast(0)
    layout(trackW, trackH) {
      placeable.place(-padXPx, -padTopPx)
    }
  }
}

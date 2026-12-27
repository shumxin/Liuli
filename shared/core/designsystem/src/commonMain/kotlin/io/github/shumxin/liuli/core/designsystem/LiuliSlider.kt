package io.github.shumxin.liuli.core.designsystem

import io.github.shumxin.liuli.core.model.liuliPlatformSdkInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.liuliShaderCompileFailed
import io.github.shumxin.liuli.core.optics.liuliTabsLensEffect
import kotlinx.coroutines.channels.Channel
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Track & glass lens size scale calibrated to Liquid Glass `RangeSlider` golden ratios
 * (`TRACK = 32`, `REST = 132×68`, `LENS = 245×120`) scaled for mobile `dp` viewports so
 * `Md` (`9dp` track) matches the reference's `3.75%` track / `15.5%` rest / `28.7%` held lens
 * proportions on phone screens.
 */
enum class LiuliSliderSize(
  val trackHeight: Dp,
) {
  Sm(trackHeight = 6.dp),
  Md(trackHeight = 9.dp),
  Lg(trackHeight = 13.dp),
  Xl(trackHeight = 18.dp);

  val unitRatio: Float get() = trackHeight.value / 32f
  val restThumbWidth: Dp get() = (132f * unitRatio).dp
  val restThumbHeight: Dp get() = (68f * unitRatio).dp
  val heldLensWidth: Dp get() = (245f * unitRatio).dp
  val heldLensHeight: Dp get() = (120f * unitRatio).dp
  val iconSize: Dp get() = max(15f, trackHeight.value + 7f).dp
}

internal const val SLIDER_MIN_LENS_SCALE = 68f / 120f
private val SliderFollowSpring = LiuliSpringParams(omega = 30f, zeta = 1.0f)

/**
 * Computes the thumb center inset from each track end matching `RangeSlider.tsx`
 * (`inset = lens.hx * (1 - 0.44 * pc)`): flush with the track ends at rest and extending only
 * `44%` of the swollen half-width when held so flanking start/end icons remain clear.
 */
internal fun resolveSliderInsetPx(lensHalfWidthPx: Float, pressProgress: Float): Float {
  val pc = pressProgress.coerceIn(0f, 1f)
  return lensHalfWidthPx * (1f - 0.44f * pc)
}

internal fun resolveSliderIntervals(
  range: ClosedFloatingPointRange<Float>,
  step: Float,
  steps: Int,
  showTickMarks: Boolean,
): Int {
  if (steps > 0) return steps + 1
  val span = (range.endInclusive - range.start).coerceAtLeast(0f)
  if (showTickMarks && step > 0f && span > 0f) {
    val count = (span / step).roundToInt()
    if (count in 1..20) return count
  }
  return if (showTickMarks) 1 else 0
}

/**
 * Computes the visual target fraction while dragging a segmented slider: keeps the thumb anchored
 * to [snappedFraction] with a subtle magnetic tug toward [fingerFraction] so each detent dot
 * gives crisp tactile resistance before snapping cleanly to the next stop.
 */
internal fun resolveSegmentedVisualFraction(
  fingerFraction: Float,
  snappedFraction: Float,
  intervals: Int,
): Float {
  if (intervals <= 0) return fingerFraction.coerceIn(0f, 1f)
  val segment = 1f / intervals.toFloat()
  val delta = (fingerFraction - snappedFraction).coerceIn(-segment * 0.5f, segment * 0.5f)
  return (snappedFraction + delta * 0.38f).coerceIn(0f, 1f)
}

internal fun quantizeSliderValue(
  fraction: Float,
  range: ClosedFloatingPointRange<Float>,
  step: Float,
  steps: Int = 0,
  showTickMarks: Boolean = false,
): Float {
  val f = fraction.coerceIn(0f, 1f)
  val span = range.endInclusive - range.start
  val intervals = resolveSliderIntervals(range, step, steps, showTickMarks)
  if (intervals > 0) {
    val idx = (f * intervals).roundToInt().coerceIn(0, intervals)
    return (range.start + (idx.toFloat() / intervals.toFloat()) * span)
      .coerceIn(range.start, range.endInclusive)
  }
  val raw = range.start + f * span
  if (step <= 0f) return raw.coerceIn(range.start, range.endInclusive)
  val snapped = range.start + ((raw - range.start) / step).roundToInt() * step
  return snapped.coerceIn(range.start, range.endInclusive)
}

/**
 * Liquid Glass Range Slider (`https://liquidglass.onemorethink.dev/docs/slider`).
 *
 * At rest, the thumb is a crisp frosted white pill (or clear glass when [restFrost] = 0).
 * While pressed or dragged, it swells smoothly into a wide magnifying Liquid Glass lens
 * (`245×120` design units) that refracts the track & fill beneath it with velocity squash-and-stretch.
 *
 * Supports discrete segmented stops via [steps] (number of intermediate stop points between range
 * endpoints, matching Compose / COUI-Kit semantics) and independent tick-mark dots with tactile
 * magnetic detent snapping via [showTickMarks], plus an end-of-gesture [onValueChangeFinished] hook.
 */
@Composable
fun LiuliSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  step: Float = 0f,
  enabled: Boolean = true,
  activeColor: Color = Color(0xFF3291FF),
  size: LiuliSliderSize = LiuliSliderSize.Md,
  label: String? = null,
  showValue: Boolean = false,
  startIcon: (@Composable (Color) -> Unit)? = null,
  endIcon: (@Composable (Color) -> Unit)? = null,
  restFrost: Float = 1f,
  lensScale: Float = 1f,
  steps: Int = 0,
  showTickMarks: Boolean = false,
  onValueChangeFinished: (() -> Unit)? = null,
) {
  require(steps >= 0) { "LiuliSlider steps must be >= 0 (was $steps)" }
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current

  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
  val targetFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
  val clampedRestFrost = restFrost.coerceIn(0f, 1f)
  val clampedLensScale = lensScale.coerceIn(SLIDER_MIN_LENS_SCALE, 1f)
  val resolvedIntervals = resolveSliderIntervals(valueRange, step, steps, showTickMarks)
  val tickIntervals = if (showTickMarks) resolvedIntervals else 0

  val currentOnValueChange by rememberUpdatedState(onValueChange)
  val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
  val currentRange by rememberUpdatedState(valueRange)
  val currentStep by rememberUpdatedState(step)
  val currentSteps by rememberUpdatedState(steps)
  val currentShowTickMarks by rememberUpdatedState(showTickMarks)
  val currentTickIntervals by rememberUpdatedState(tickIntervals)
  val currentFraction by rememberUpdatedState(targetFraction)

  val valueSpring = remember { LiuliDampedSpring(value = targetFraction) }
  val pressSpring = remember { LiuliDampedSpring(value = 0f) }
  var isPressed by remember { mutableStateOf(false) }
  // Raw finger fraction while actively dragging a segmented slider (null at rest / continuous).
  var detentDragFraction by remember { mutableStateOf<Float?>(null) }
  var velocityStretch by remember { mutableFloatStateOf(0f) }
  val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }
  var frameTick by remember { mutableIntStateOf(0) }
  var trackWidthPx by remember { mutableFloatStateOf(0f) }
  // True only while every spring sits at rest. The AGSL lens keeps rendering the thumb
  // through the whole press settle and hands back to the crisp composed thumb once nothing
  // is moving — swapping renderers mid-shrink reads as a size jitter (RangeSlider.tsx renders
  // one continuous canvas pipeline instead).
  var simIdle by remember { mutableStateOf(true) }

  fun wakeSim() {
    wakeChannel.trySend(Unit)
  }

  // Wake spring whenever value changes externally
  LaunchedEffect(targetFraction, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      valueSpring.snapTo(targetFraction)
      velocityStretch = 0f
      simIdle = true
      frameTick++
    } else if (abs(valueSpring.value - targetFraction) > 1e-4f) {
      wakeSim()
    }
  }

  // Single persistent 60/120fps physics loop (stops completely at rest; never cancels/restarts
  // mid-drag or on release so real frame dt is preserved and mount never flashes the lens).
  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      while (true) {
        wakeChannel.receive()
        valueSpring.snapTo(currentFraction)
        pressSpring.snapTo(if (isPressed) 1f else 0f)
        velocityStretch = 0f
        simIdle = true
        frameTick++
      }
    }

    while (true) {
      wakeChannel.receive()
      simIdle = false
      var lastNanos = 0L
      while (true) {
        wakeChannel.tryReceive()
        val keepGoing = withFrameNanos { now ->
          val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
          lastNanos = now

          val activeDrag = detentDragFraction
          val visualTarget = if (activeDrag != null && currentTickIntervals > 0) {
            resolveSegmentedVisualFraction(
              fingerFraction = activeDrag,
              snappedFraction = currentFraction,
              intervals = currentTickIntervals,
            )
          } else {
            currentFraction
          }

          val mVal = valueSpring.step(visualTarget, SliderFollowSpring, dt)
          val mPress = pressSpring.step(if (isPressed) 1f else 0f, LiuliEngineSprings.Press, dt)

          val speedPx = valueSpring.velocity * max(trackWidthPx, 1f)
          val desiredStretch = (speedPx * 3e-5f).coerceIn(-0.04f, 0.04f)
          velocityStretch += (desiredStretch - velocityStretch) * min(1f, dt * 18f)

          frameTick++
          isPressed || mVal || mPress || abs(velocityStretch) > 5e-4f
        }
        if (!keepGoing) break
      }
      simIdle = true
      frameTick++
    }
  }

  // The held-lens swell & end overhang are rendered by the AGSL lens, which only runs on the
  // FullAgsl tier; every other tier (pre-API 33, ReduceTransparency, Minimal) keeps the resting
  // thumb geometry so a solid fallback pill never engulfs the track or pokes past its ends.
  val lensCapable = LiuliCapabilities.resolveTier(
    sdkInt = liuliPlatformSdkInt(),
    performanceMode = LiuliTheme.performanceMode,
    accessibility = LiuliTheme.accessibility,
    shaderCompileFailed = liuliShaderCompileFailed,
  ) == LiuliRenderTier.FullAgsl

  val restWPx = with(density) { size.restThumbWidth.toPx() }
  val restHPx = with(density) { size.restThumbHeight.toPx() }
  val rawHeldWPx = with(density) { size.heldLensWidth.toPx() } * clampedLensScale
  val rawHeldHPx = with(density) { size.heldLensHeight.toPx() } * clampedLensScale

  val areaHeightDp = (size.restThumbHeight + 10.dp).coerceAtLeast(30.dp)
  val areaHPx = with(density) { areaHeightDp.toPx() }

  // Dynamic render-effect bleed room scaled to the active lens size so shadow & swollen rim never clip
  val padXDp = (size.heldLensWidth * 0.58f).coerceAtLeast(24.dp)
  val padTopDp = (size.heldLensHeight * 0.65f).coerceAtLeast(18.dp)
  val padBottomDp = (size.heldLensHeight * 0.95f).coerceAtLeast(24.dp)
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  var paddedSize by remember { mutableStateOf(IntSize.Zero) }
  // At rest (`simIdle == true`), `pressSpring` is settled at 0 so `(clampedRestFrost < 0.98f || !simIdle)`
  // is equivalent to `(max(pc, 1 - clampedRestFrost) > 0.02f || !simIdle)` without reading `frameTick`
  // during composition.
  val useAgslLens = (clampedRestFrost < 0.98f || !simIdle) && lensCapable
  val lensEnabled = useAgslLens && paddedSize.width > 0 && paddedSize.height > 0

  fun fitScale(): Float {
    val tw = trackWidthPx
    return if (tw > 1f && rawHeldWPx > tw * 0.44f) {
      (tw * 0.44f / rawHeldWPx).coerceIn(0.60f, 1f)
    } else {
      1f
    }
  }

  fun computeHalfW(pRaw: Float, stretch: Float): Float {
    val heldW = rawHeldWPx * fitScale()
    val lensW = if (lensCapable) restWPx + (heldW - restWPx) * pRaw else restWPx
    return max(lensW * (1f + abs(stretch)) * 0.5f, 4f)
  }

  fun computeHalfH(pRaw: Float, stretch: Float): Float {
    val heldH = rawHeldHPx * fitScale()
    val lensH = if (lensCapable) restHPx + (heldH - restHPx) * pRaw else restHPx
    return max(lensH * (1f - abs(stretch) * 0.45f) * 0.5f, 4f)
  }

  fun computeClampedCenterX(frac: Float, halfW: Float, pc: Float): Float {
    val tw = trackWidthPx
    val insetPx = if (lensCapable) {
      resolveSliderInsetPx(lensHalfWidthPx = halfW, pressProgress = pc)
    } else {
      halfW
    }
    return if (tw > insetPx * 2f) {
      (frac * tw).coerceIn(insetPx, tw - insetPx)
    } else {
      tw * 0.5f
    }
  }

  fun readPc(): Float {
    frameTick
    return pressSpring.value.coerceIn(0f, 1f)
  }

  fun readPRaw(): Float {
    frameTick
    return pressSpring.value.coerceIn(-0.10f, 1.08f)
  }

  fun readDisplayFraction(): Float {
    frameTick
    return valueSpring.value.coerceIn(0f, 1f)
  }

  fun readHalfW(): Float = computeHalfW(readPRaw(), velocityStretch)
  fun readHalfH(): Float = computeHalfH(readPRaw(), velocityStretch)
  fun readClampedCenterX(): Float = computeClampedCenterX(readDisplayFraction(), readHalfW(), readPc())

  val iconInk = colors.inkSecondary

  Column(
    modifier = modifier
      .fillMaxWidth()
      .alpha(if (enabled) 1f else 0.45f),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!label.isNullOrEmpty() || showValue) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BasicText(
          text = label ?: "",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
          ),
        )
        if (showValue) {
          val maxFrac = when {
            steps > 0 -> {
              val inc = span / (steps + 1)
              if (abs(inc - inc.roundToInt()) < 1e-3f) 0 else 1
            }
            step > 0f && step < 1f -> 1
            span <= 2f -> 2
            else -> 0
          }
          LiuliCounter(
            value = value.toDouble(),
            maximumFractionDigits = maxFrac,
            style = TextStyle(
              color = colors.inkSecondary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (startIcon != null) {
        Box(
          modifier = Modifier
            .zIndex(1f)
            .size(size.iconSize),
          contentAlignment = Alignment.Center,
        ) {
          startIcon(iconInk)
        }
      }

      Layout(
        modifier = Modifier
          .weight(1f)
          .height(areaHeightDp)
          .semantics {
            if (!label.isNullOrEmpty()) contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(
              current = value,
              range = valueRange,
              steps = if (resolvedIntervals > 1) resolvedIntervals - 1 else 0,
            )
            if (!enabled) disabled()
          },
        content = {
          Box(
            modifier = Modifier
              .onSizeChanged { paddedSize = it }
              .liuliTabsLensEffect(
                enabled = lensEnabled,
                lensCenterX = { padXPx + readClampedCenterX() },
                lensCenterY = { padTopPx + areaHPx * 0.5f },
                lensHalfWidth = { readHalfW() },
                lensHalfHeight = { readHalfH() },
                lensRadius = { min(readHalfW(), readHalfH()) },
                pressProgress = { max(readPc(), 1f - clampedRestFrost) },
                strength = { 1f },
                highlightColor = Color.White,
                isDark = colors.isDark,
                landingGlow = { 0f },
                magnify = 0f,
                transparentLens = true,
              )
              .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(areaHeightDp)
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(enabled) {
                  if (!enabled) return@pointerInput
                  awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                    val w = this.size.width.toFloat().coerceAtLeast(1f)
                    val beforeValue = currentRange.start + currentFraction * (currentRange.endInclusive - currentRange.start)
                    isPressed = true
                    wakeSim()

                    val livePRaw = pressSpring.value.coerceIn(-0.10f, 1.08f)
                    val livePc = pressSpring.value.coerceIn(0f, 1f)
                    val liveHalfW = computeHalfW(livePRaw, velocityStretch)
                    val liveCenterX = computeClampedCenterX(valueSpring.value.coerceIn(0f, 1f), liveHalfW, livePc)
                    val grabDist = abs(down.position.x - liveCenterX)
                    var startFrac = currentFraction
                    if (grabDist > liveHalfW + 12f) {
                      startFrac = (down.position.x / w).coerceIn(0f, 1f)
                      val snapped = quantizeSliderValue(
                        fraction = startFrac,
                        range = currentRange,
                        step = currentStep,
                        steps = currentSteps,
                        showTickMarks = currentShowTickMarks,
                      )
                      currentOnValueChange(snapped)
                    }

                    var moved = false
                    var canceled = false
                    val touchSlop = with(density) { 4.dp.toPx() }
                    while (true) {
                      val event = awaitPointerEvent(PointerEventPass.Main)
                      val change = event.changes.firstOrNull { it.id == down.id } ?: break
                      if (!change.pressed) break
                      if (change.isConsumed) {
                        canceled = true
                        break
                      }
                      val dx = change.position.x - down.position.x
                      val dy = change.position.y - down.position.y
                      if (!moved && abs(dx) < touchSlop && abs(dy) < touchSlop) continue
                      if (!moved && abs(dy) > abs(dx) * 1.35f) {
                        canceled = true
                        break
                      }
                      moved = true
                      change.consume()
                      val nextFrac = (startFrac + dx / w).coerceIn(0f, 1f)
                      if (currentTickIntervals > 0) {
                        detentDragFraction = nextFrac
                        wakeSim()
                      }
                      val snapped = quantizeSliderValue(
                        fraction = nextFrac,
                        range = currentRange,
                        step = currentStep,
                        steps = currentSteps,
                        showTickMarks = currentShowTickMarks,
                      )
                      currentOnValueChange(snapped)
                    }

                    detentDragFraction = null
                    if (canceled && !moved) {
                      currentOnValueChange(beforeValue)
                    } else if (!canceled) {
                      currentOnValueChangeFinished?.invoke()
                    }
                    isPressed = false
                    wakeSim()
                  }
                },
              contentAlignment = Alignment.CenterStart,
            ) {
              // Track + colored active fill + optional segmented tick dots drawn in a single Canvas
              // so spring-driven drags trigger zero child layout re-measures or recompositions.
              val activeTickColor = Color.White.copy(alpha = 0.88f)
              val inactiveTickColor = if (colors.isDark) {
                Color.White.copy(alpha = 0.34f)
              } else {
                Color.Black.copy(alpha = 0.24f)
              }
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(size.trackHeight)
                  .clip(ContinuousRoundedCornerShape.Capsule)
                  .background(colors.trackInactive),
              ) {
                val frac = readDisplayFraction()
                val h = this.size.height
                val w = this.size.width
                val fillW = (w * frac).coerceIn(0f, w)
                if (fillW > 0.25f) {
                  drawRect(
                    color = activeColor,
                    size = Size(fillW, h),
                  )
                }

                if (tickIntervals > 0 && w > h) {
                  val pc = readPc()
                  val liveHalfW = readHalfW()
                  val liveCenterX = computeClampedCenterX(frac, liveHalfW, pc)
                  val liveClarity = max(pc, 1f - clampedRestFrost)
                  val tickRadius = (h * 0.24f).coerceIn(1.6.dp.toPx(), 3.5.dp.toPx())
                  val edgePad = max(h * 0.5f, tickRadius * 2.2f)
                  val usableW = (w - edgePad * 2f).coerceAtLeast(1f)
                  val cy = h * 0.5f
                  val fillEdgeX = frac * w
                  // At rest (opaque pill), hide dots sitting under the thumb so they never
                  // peek awkwardly; while held (clear glass lens), keep dots visible so the
                  // magnifying lens smoothly refracts them as it glides past!
                  val lensClarity = if (lensEnabled) liveClarity else 0f
                  for (i in 0..tickIntervals) {
                    val tFrac = i.toFloat() / tickIntervals.toFloat()
                    val cx = edgePad + usableW * tFrac
                    val underThumb = abs(cx - liveCenterX) < liveHalfW + tickRadius * 0.5f
                    val visibility = if (underThumb) lensClarity else 1f
                    if (visibility > 0.02f) {
                      val isFilled = cx <= fillEdgeX + 0.5f
                      val baseColor = if (isFilled) activeTickColor else inactiveTickColor
                      drawCircle(
                        color = baseColor.copy(alpha = baseColor.alpha * visibility),
                        radius = tickRadius,
                        center = Offset(cx, cy),
                      )
                    }
                  }
                }
              }

              // Resting crisp white thumb pill (with subtle elevation shadow + hairline so it reads
              // cleanly on pure white cards; yields seamlessly to AGSL lens when open)
              if (!lensEnabled) {
                val pillShape = ContinuousRoundedCornerShape.Capsule
                Box(
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                      val liveCenterX = readClampedCenterX()
                      IntOffset(
                        x = (liveCenterX - restWPx * 0.5f).roundToInt(),
                        y = (areaHPx * 0.5f - restHPx * 0.5f).roundToInt(),
                      )
                    }
                    .size(width = size.restThumbWidth, height = size.restThumbHeight)
                    .graphicsLayer {
                      frameTick
                      val s = abs(velocityStretch)
                      scaleX = 1f + s
                      scaleY = 1f - s * 0.45f
                    }
                    .shadow(
                      elevation = 4.dp,
                      shape = pillShape,
                      ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.18f),
                      spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.22f),
                    )
                    .background(Color.White, pillShape)
                    .border(
                      width = 0.75.dp,
                      color = if (colors.isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f),
                      shape = pillShape,
                    ),
                )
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
        val logicalW = (placeable.width - extraW).coerceAtLeast(0)
        val logicalH = (placeable.height - extraH).coerceAtLeast(0)
        layout(logicalW, logicalH) {
          placeable.place(-padXPx, -padTopPx)
        }
      }

      if (endIcon != null) {
        Box(
          modifier = Modifier
            .zIndex(1f)
            .size(size.iconSize),
          contentAlignment = Alignment.Center,
        ) {
          endIcon(iconInk)
        }
      }
    }
  }
}

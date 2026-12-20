package io.github.shumxin.liuli.core.designsystem

import android.os.Build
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
import io.github.shumxin.liuli.core.optics.LiuliTabsLensEffect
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

internal fun quantizeSliderValue(
  fraction: Float,
  range: ClosedFloatingPointRange<Float>,
  step: Float,
): Float {
  val f = fraction.coerceIn(0f, 1f)
  val raw = range.start + f * (range.endInclusive - range.start)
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
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current

  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
  val targetFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
  val clampedRestFrost = restFrost.coerceIn(0f, 1f)
  val clampedLensScale = lensScale.coerceIn(SLIDER_MIN_LENS_SCALE, 1f)

  val currentOnValueChange by rememberUpdatedState(onValueChange)
  val currentRange by rememberUpdatedState(valueRange)
  val currentStep by rememberUpdatedState(step)
  val currentFraction by rememberUpdatedState(targetFraction)

  val valueSpring = remember { LiuliDampedSpring(value = targetFraction) }
  val pressSpring = remember { LiuliDampedSpring(value = 0f) }
  var isPressed by remember { mutableStateOf(false) }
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

          val mVal = valueSpring.step(currentFraction, SliderFollowSpring, dt)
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

  val tick = frameTick
  val pc = pressSpring.value.coerceIn(0f, 1f)
  val pRaw = pressSpring.value.coerceIn(-0.10f, 1.08f)
  val displayFraction = valueSpring.value.coerceIn(0f, 1f)

  // The held-lens swell & end overhang are rendered by the AGSL lens, which only runs on the
  // FullAgsl tier; every other tier (pre-API 33, ReduceTransparency, Minimal) keeps the resting
  // thumb geometry so a solid fallback pill never engulfs the track or pokes past its ends.
  val lensCapable = LiuliCapabilities.resolveTier(
    sdkInt = Build.VERSION.SDK_INT,
    performanceMode = LiuliTheme.performanceMode,
    accessibility = LiuliTheme.accessibility,
    shaderCompileFailed = LiuliTabsLensEffect.isAgslCompileFailed,
  ) == LiuliRenderTier.FullAgsl

  val restWPx = with(density) { size.restThumbWidth.toPx() }
  val restHPx = with(density) { size.restThumbHeight.toPx() }
  val rawHeldWPx = with(density) { size.heldLensWidth.toPx() } * clampedLensScale
  val rawHeldHPx = with(density) { size.heldLensHeight.toPx() } * clampedLensScale
  // Prevent ultra-large sizes on narrow mobile containers from engulfing over half the track
  val fitCap = if (trackWidthPx > 1f && rawHeldWPx > trackWidthPx * 0.44f) {
    (trackWidthPx * 0.44f / rawHeldWPx).coerceIn(0.60f, 1f)
  } else {
    1f
  }
  val heldWPx = rawHeldWPx * fitCap
  val heldHPx = rawHeldHPx * fitCap

  val lensWPx = if (lensCapable) restWPx + (heldWPx - restWPx) * pRaw else restWPx
  val lensHPx = if (lensCapable) restHPx + (heldHPx - restHPx) * pRaw else restHPx
  val curW = lensWPx * (1f + abs(velocityStretch))
  val curH = lensHPx * (1f - abs(velocityStretch) * 0.45f)
  val halfW = max(curW * 0.5f, 4f)
  val halfH = max(curH * 0.5f, 4f)

  val areaHeightDp = (size.restThumbHeight + 10.dp).coerceAtLeast(30.dp)
  val areaHPx = with(density) { areaHeightDp.toPx() }

  // Exact RangeSlider.tsx inset: uses live swollen halfW so left/right overhang is symmetric
  // and gentle; non-lens tiers stay flush with the track ends for the whole drag.
  val insetPx = if (lensCapable) {
    resolveSliderInsetPx(lensHalfWidthPx = halfW, pressProgress = pc)
  } else {
    halfW
  }
  val clampedCenterX = if (trackWidthPx > insetPx * 2f) {
    (displayFraction * trackWidthPx).coerceIn(insetPx, trackWidthPx - insetPx)
  } else {
    trackWidthPx * 0.5f
  }

  // Dynamic render-effect bleed room scaled to the active lens size so shadow & swollen rim never clip
  val padXDp = (size.heldLensWidth * 0.58f).coerceAtLeast(24.dp)
  val padTopDp = (size.heldLensHeight * 0.65f).coerceAtLeast(18.dp)
  val padBottomDp = (size.heldLensHeight * 0.95f).coerceAtLeast(24.dp)
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  var paddedSize by remember { mutableStateOf(IntSize.Zero) }
  val effectiveClarity = max(pc, 1f - clampedRestFrost)
  val useAgslLens = (effectiveClarity > 0.02f || !simIdle) && lensCapable

  val agslLens = if (
    useAgslLens &&
    paddedSize.width > 0 &&
    paddedSize.height > 0 &&
    tick >= 0
  ) {
    LiuliTabsLensEffect.create(
      widthPx = paddedSize.width.toFloat(),
      heightPx = paddedSize.height.toFloat(),
      lensCenterX = padXPx + clampedCenterX,
      lensCenterY = padTopPx + areaHPx * 0.5f,
      lensHalfWidth = halfW,
      lensHalfHeight = halfH,
      lensRadius = min(halfW, halfH),
      pressProgress = effectiveClarity,
      strength = 1f,
      highlightColor = Color.White,
      isDark = colors.isDark,
      landingGlow = 0f,
      magnify = 0f,
      transparentLens = true,
    )
  } else {
    null
  }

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
          val maxFrac = if (step > 0f && step < 1f) 1 else if (span <= 2f) 2 else 0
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
            progressBarRangeInfo = ProgressBarRangeInfo(current = value, range = valueRange)
            if (!enabled) disabled()
          },
        content = {
          Box(
            modifier = Modifier
              .onSizeChanged { paddedSize = it }
              .graphicsLayer {
                clip = false
                // Assign unconditionally: GraphicsLayerScope properties are differential, so a
                // guarded assignment would leave the retired lens RenderEffect stuck on the layer.
                renderEffect = agslLens
              }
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

                    val grabDist = abs(down.position.x - clampedCenterX)
                    var startFrac = currentFraction
                    if (grabDist > halfW + 12f) {
                      startFrac = (down.position.x / w).coerceIn(0f, 1f)
                      currentOnValueChange(quantizeSliderValue(startFrac, currentRange, currentStep))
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
                      currentOnValueChange(quantizeSliderValue(nextFrac, currentRange, currentStep))
                    }

                    if (canceled && !moved) {
                      currentOnValueChange(beforeValue)
                    }
                    isPressed = false
                    wakeSim()
                  }
                },
              contentAlignment = Alignment.CenterStart,
            ) {
              // Track + colored active fill
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(size.trackHeight)
                  .background(colors.trackInactive, ContinuousRoundedCornerShape.Capsule)
                  .clip(ContinuousRoundedCornerShape.Capsule),
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(displayFraction.coerceIn(0.0001f, 1f))
                    .fillMaxHeight()
                    .background(activeColor),
                )
              }

              // Resting crisp white thumb pill (with subtle elevation shadow + hairline so it reads
              // cleanly on pure white cards; yields seamlessly to AGSL lens when open)
              if (agslLens == null) {
                val pillShape = ContinuousRoundedCornerShape.Capsule
                val pillTopLeftX = (clampedCenterX - halfW).roundToInt()
                val pillTopLeftY = (areaHPx * 0.5f - halfH).roundToInt()
                Box(
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(x = pillTopLeftX, y = pillTopLeftY) }
                    .size(
                      width = with(density) { (halfW * 2f).toDp() },
                      height = with(density) { (halfH * 2f).toDp() },
                    )
                    .shadow(
                      elevation = if (pc > 0.1f) 8.dp else 4.dp,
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

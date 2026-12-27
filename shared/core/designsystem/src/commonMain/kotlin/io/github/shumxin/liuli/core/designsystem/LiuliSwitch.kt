package io.github.shumxin.liuli.core.designsystem

import io.github.shumxin.liuli.core.model.liuliPlatformSdkInt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.liuliShaderCompileFailed
import io.github.shumxin.liuli.core.optics.liuliTabsLensEffect
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Switch track & knob proportions calibrated to iOS Liquid Glass (`TRACK = 137×60`, `KNOB = 81×51`).
 */
enum class LiuliSwitchSize(
  val trackHeight: Dp,
) {
  Sm(trackHeight = 22.dp),
  Md(trackHeight = 28.dp),
  Lg(trackHeight = 36.dp);

  val unitRatio: Float get() = trackHeight.value / 60f
  val trackWidth: Dp get() = (137f * unitRatio).dp
  val knobWidth: Dp get() = (81f * unitRatio).dp
  val knobHeight: Dp get() = (51f * unitRatio).dp
  val pad: Dp get() = (4.5f * unitRatio).dp
}

enum class LiuliSwitchLabelSide {
  Left,
  Right,
}

internal const val SWITCH_DEFAULT_LENS_SCALE = 1.55f
internal const val SWITCH_FLICK_SPEED_PX_PER_MS = 0.11f
internal const val SWITCH_FLICK_WINDOW_MS = 80L
internal const val SWITCH_OPTIMISTIC_GRACE_FRAMES = 6
internal const val SWITCH_LOADING_KNOB_ASPECT = 1.18f
internal const val SWITCH_LOADING_REV_DEG_PER_SEC = 450f // 800ms per full turn

private val SwitchLoadingEase = CubicBezierEasing(0.30f, 0f, 0.10f, 1f)

/**
 * Computes the gently tucked capsule width of the switch knob while [loadingMorph] transitions
 * from `0f` (resting `81:51` capsule) to `1f` (compact jewel-like loading capsule).
 */
internal fun resolveSwitchLoadingKnobWidth(
  knobWidthPx: Float,
  knobHeightPx: Float,
  loadingMorph: Float,
): Float {
  val t = loadingMorph.coerceIn(0f, 1f)
  val compactWidth = min(knobWidthPx, knobHeightPx * SWITCH_LOADING_KNOB_ASPECT)
  return knobWidthPx + (compactWidth - knobWidthPx) * t
}

internal fun resolveSwitchFlickVelocity(
  firstX: Float,
  firstTimeMs: Long,
  releaseX: Float,
  releaseTimeMs: Long,
): Float {
  val span = releaseTimeMs - firstTimeMs
  return if (span > 0L && span <= SWITCH_FLICK_WINDOW_MS * 2L) {
    (releaseX - firstX) / span.toFloat()
  } else {
    0f
  }
}

internal fun resolveSwitchReleaseState(
  currentChecked: Boolean,
  moved: Boolean,
  dragFraction: Float,
  velocityPxPerMs: Float,
): Boolean {
  if (!moved) return !currentChecked
  if (abs(velocityPxPerMs) >= SWITCH_FLICK_SPEED_PX_PER_MS) return velocityPxPerMs > 0f
  return dragFraction > 0.5f
}

/**
 * Mutable spring & gesture simulation state matching `Switch.tsx`'s `sim` ref.
 *
 * Locking [optimisticChecked] synchronously on release (before [dragPos] clears and before the
 * parent recomposes `checked`) prevents the 1-frame pull-back where `posSpring` gets kicked
 * back toward the old side, crosses the `0.08` travelling threshold mid-shrink, and causes
 * `pressSpring` to reverse from shrinking back to swelling.
 */
internal class LiuliSwitchSimState(initialChecked: Boolean) {
  val posSpring = LiuliDampedSpring(value = if (initialChecked) 1f else 0f)
  val pressSpring = LiuliDampedSpring(value = 0f)
  var isPressed: Boolean = false
  var dragPos: Float? = null
  var optimisticChecked: Boolean? = null
  var optimisticFramesRemaining: Int = 0
  var lastObservedChecked: Boolean = initialChecked

  fun syncExternalChecked(checked: Boolean, loading: Boolean = false) {
    if (loading) {
      // Async toggle intercepted by host: drop any pending optimistic jump and active drag
      // so the knob remains poised on its committed side while the loading arc blooms.
      optimisticChecked = null
      optimisticFramesRemaining = 0
      dragPos = null
      isPressed = false
    }
    if (lastObservedChecked != checked) {
      lastObservedChecked = checked
      optimisticChecked = null
      optimisticFramesRemaining = 0
    } else if (optimisticChecked == checked) {
      optimisticChecked = null
      optimisticFramesRemaining = 0
    }
  }

  fun effectiveChecked(committedChecked: Boolean): Boolean =
    optimisticChecked ?: committedChecked

  fun beginPress() {
    isPressed = true
  }

  fun updateDrag(fraction: Float) {
    dragPos = fraction.coerceIn(0f, 1f)
  }

  fun commitRelease(nextChecked: Boolean, committedChecked: Boolean) {
    if (nextChecked != committedChecked) {
      optimisticChecked = nextChecked
      optimisticFramesRemaining = SWITCH_OPTIMISTIC_GRACE_FRAMES
    } else {
      optimisticChecked = null
      optimisticFramesRemaining = 0
    }
    dragPos = null
    isPressed = false
  }

  fun cancelGesture() {
    dragPos = null
    isPressed = false
  }

  fun snapReducedMotion(committedChecked: Boolean) {
    val target = dragPos ?: if (effectiveChecked(committedChecked)) 1f else 0f
    posSpring.snapTo(target)
    pressSpring.snapTo(if (isPressed) 1f else 0f)
  }

  /** Advances springs by [dtSeconds] and returns `true` while animation should keep ticking. */
  fun step(
    committedChecked: Boolean,
    flipSpring: LiuliSpringParams,
    dtSeconds: Float,
  ): Boolean {
    val opt = optimisticChecked
    if (opt != null) {
      if (opt == committedChecked) {
        optimisticChecked = null
        optimisticFramesRemaining = 0
      } else {
        optimisticFramesRemaining -= 1
        if (optimisticFramesRemaining <= 0) {
          optimisticChecked = null
          optimisticFramesRemaining = 0
        }
      }
    }

    val curDrag = dragPos
    val target = curDrag ?: if (effectiveChecked(committedChecked)) 1f else 0f
    val travelling = curDrag == null && abs(posSpring.value - target) > 0.08f
    val mPos = posSpring.step(
      target = target,
      params = if (curDrag != null) LiuliEngineSprings.Drag else flipSpring,
      dtSeconds = dtSeconds,
    )
    val mPress = pressSpring.step(
      target = if (isPressed || travelling) 1f else 0f,
      params = LiuliEngineSprings.Press,
      dtSeconds = dtSeconds,
    )
    return isPressed || mPos || mPress || optimisticChecked != null
  }
}

/**
 * Liquid Glass Toggle Switch (`https://liquidglass.onemorethink.dev/docs/switch`).
 *
 * Tap to flip, or hold and drag/flick the knob across the track. While pressed or crossing the
 * track, the crisp white knob swells (`1.55×`) into a clear magnifying Liquid Glass lens that
 * bends the track beneath it before settling smoothly into place.
 *
 * When [loading] is `true`, user input is paused (without dimming like a disabled control), the
 * white glass knob smoothly tucks into a compact jewel-like capsule with a soft tinted specular
 * rim, and a continuous tapered comet arc spins inside its center until the host commits the new
 * [checked] state or clears [loading].
 */
@Composable
fun LiuliSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  activeColor: Color = Color(0xFF3291FF),
  size: LiuliSwitchSize = LiuliSwitchSize.Md,
  label: String? = null,
  description: String? = null,
  labelSide: LiuliSwitchLabelSide = LiuliSwitchLabelSide.Right,
  lensScale: Float = SWITCH_DEFAULT_LENS_SCALE,
  knobBounce: Float = 0.3f,
  loading: Boolean = false,
  loadingDescription: String? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val interactive = enabled && !loading

  val clampedLensScale = lensScale.coerceIn(1.05f, 1.85f)
  val clampedZeta = (1f - knobBounce).coerceIn(0.35f, 1f)
  val flipSpring = remember(clampedZeta) { LiuliSpringParams(omega = 15f, zeta = clampedZeta) }

  val currentChecked by rememberUpdatedState(checked)
  val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
  val currentFlipSpring by rememberUpdatedState(flipSpring)

  val sim = remember { LiuliSwitchSimState(initialChecked = checked) }
  sim.syncExternalChecked(checked = checked, loading = loading)

  val loadingMorph = remember { Animatable(if (loading) 1f else 0f) }
  val spinnerAlpha = remember { Animatable(if (loading) 1f else 0f) }
  val spinnerScale = remember { Animatable(if (loading) 1f else 0.55f) }
  var spinnerRotation by remember { mutableFloatStateOf(0f) }
  var reducedMotionPulse by remember { mutableFloatStateOf(1f) }

  LaunchedEffect(loading, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      loadingMorph.snapTo(if (loading) 1f else 0f)
      spinnerAlpha.snapTo(if (loading) 1f else 0f)
      spinnerScale.snapTo(1f)
      return@LaunchedEffect
    }
    if (loading) {
      launch {
        loadingMorph.animateTo(1f, tween(durationMillis = 360, easing = SwitchLoadingEase))
      }
      launch {
        spinnerAlpha.animateTo(1f, tween(durationMillis = 340, easing = SwitchLoadingEase))
      }
      launch {
        if (spinnerScale.value < 0.55f) spinnerScale.snapTo(0.55f)
        spinnerScale.animateTo(1f, tween(durationMillis = 420, easing = SwitchLoadingEase))
      }
    } else {
      launch {
        spinnerAlpha.animateTo(0f, tween(durationMillis = 120, easing = SwitchLoadingEase))
      }
      launch {
        spinnerScale.animateTo(0.68f, tween(durationMillis = 120, easing = SwitchLoadingEase))
        spinnerScale.snapTo(0.55f)
      }
      launch {
        loadingMorph.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f))
      }
    }
  }

  val spinnerVisible = loading || spinnerAlpha.value > 0.01f
  LaunchedEffect(spinnerVisible, a11y.reduceMotion) {
    if (!spinnerVisible) {
      reducedMotionPulse = 1f
      return@LaunchedEffect
    }
    var lastNanos = 0L
    var elapsedSec = 0f
    while (true) {
      withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now
        if (a11y.reduceMotion) {
          elapsedSec += dt
          reducedMotionPulse = 0.60f + 0.40f * ((sin(elapsedSec * PI.toFloat() * 1.4f) + 1f) * 0.5f)
        } else {
          spinnerRotation = (spinnerRotation + dt * SWITCH_LOADING_REV_DEG_PER_SEC) % 360f
        }
      }
    }
  }

  val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }
  var frameTick by remember { mutableIntStateOf(0) }
  // True only while every spring sits at rest. The AGSL lens keeps rendering the knob through
  // the whole press settle (including the spring's elastic undershoot) and hands back to the
  // crisp composed knob once nothing is moving (Switch.tsx renders one continuous pipeline).
  var simIdle by remember { mutableStateOf(true) }

  fun wakeSim() {
    wakeChannel.trySend(Unit)
  }

  LaunchedEffect(checked, loading, a11y.reduceMotion) {
    val target = if (checked) 1f else 0f
    if (a11y.reduceMotion) {
      sim.snapReducedMotion(checked)
      simIdle = true
      frameTick++
    } else if (abs(sim.posSpring.value - target) > 1e-3f || !simIdle) {
      wakeSim()
    }
  }

  // Single persistent physics loop (never cancels/restarts mid-drag or on release, preserving
  // real frame dt on 60/90/120Hz displays and avoiding initial-mount lens flashes).
  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      while (true) {
        wakeChannel.receive()
        sim.snapReducedMotion(currentChecked)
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
          val active = sim.step(
            committedChecked = currentChecked,
            flipSpring = currentFlipSpring,
            dtSeconds = dt,
          )
          frameTick++
          active
        }
        if (!keepGoing) break
      }
      simIdle = true
      frameTick++
    }
  }

  val trackWPx = with(density) { size.trackWidth.toPx() }
  val trackHPx = with(density) { size.trackHeight.toPx() }
  val knobWPx = with(density) { size.knobWidth.toPx() }
  val knobHPx = with(density) { size.knobHeight.toPx() }
  val padPx = with(density) { size.pad.toPx() }
  val loadT = loadingMorph.value.coerceIn(0f, 1f)
  val activeKnobWPx = resolveSwitchLoadingKnobWidth(knobWPx, knobHPx, loadT)
  val travelPx = (trackWPx - activeKnobWPx - padPx * 2f).coerceAtLeast(1f)
  val restTravelPx = (trackWPx - knobWPx - padPx * 2f).coerceAtLeast(1f)
  val knobCenterY = trackHPx * 0.5f

  // The press swell hands the knob off to the AGSL magnifying lens; the lens only runs on the
  // FullAgsl tier, so every other tier (pre-API 33, ReduceTransparency, Minimal) keeps the
  // resting crisp knob geometry while dragged.
  val lensCapable = LiuliCapabilities.resolveTier(
    sdkInt = liuliPlatformSdkInt(),
    performanceMode = LiuliTheme.performanceMode,
    accessibility = LiuliTheme.accessibility,
    shaderCompileFailed = liuliShaderCompileFailed,
  ) == LiuliRenderTier.FullAgsl

  // Dynamic render-effect bleed room matching Switch.tsx MARGIN (60 / 50 / 130 units) so the
  // swollen 1.55x-1.75x lens, crescent overhang, and drop shadow never clip at any size.
  val padXDp = (60f * size.unitRatio).dp.coerceAtLeast(22.dp)
  val padTopDp = (50f * size.unitRatio).dp.coerceAtLeast(18.dp)
  val padBottomDp = (88f * size.unitRatio).dp.coerceAtLeast(26.dp)
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  var paddedSize by remember { mutableStateOf(IntSize.Zero) }
  // At rest (`simIdle == true`), `pressSpring` is settled at 0 so `!simIdle` is equivalent to
  // `(pc > 0.02f || !simIdle)` without reading `frameTick` in composition.
  val lensActive = !simIdle &&
    lensCapable &&
    paddedSize.width > 0 &&
    paddedSize.height > 0

  fun readPos(): Float {
    frameTick
    return sim.posSpring.value.coerceIn(-0.08f, 1.08f)
  }

  fun readPc(): Float {
    frameTick
    return sim.pressSpring.value.coerceIn(0f, 1f)
  }

  fun readScale(): Float {
    frameTick
    val pRaw = sim.pressSpring.value.coerceIn(-0.10f, 1.12f)
    return if (lensCapable) 1f + (clampedLensScale - 1f) * pRaw else 1f
  }

  fun readCurHalfW(): Float = max(activeKnobWPx * 0.5f * readScale(), 4f)
  fun readCurHalfH(): Float = max(knobHPx * 0.5f * readScale(), 4f)
  fun readKnobCenterX(): Float = padPx + activeKnobWPx * 0.5f + readPos() * travelPx

  val pillShape = ContinuousRoundedCornerShape.Capsule
  val loadingAccent = remember(activeColor, colors.isDark, checked) {
    if (checked) {
      activeColor
    } else {
      val neutralInk = if (colors.isDark) Color(0xFF475569) else Color(0xFF64748B)
      lerp(neutralInk, activeColor, 0.72f)
    }
  }
  val knobLoadingTint = lerp(Color.White, activeColor, loadT * 0.05f)
  val knobBorderColor = lerp(
    Color.Black.copy(alpha = 0.08f),
    loadingAccent.copy(alpha = 0.24f),
    loadT,
  )
  val sweepBrushCache = remember {
    object {
      var lastSize = Size.Unspecified
      var lastAccent = Color.Unspecified
      var lastAlphaBucket = -1
      var brush: Brush? = null
      fun obtain(sz: Size, accent: Color, alpha: Float): Brush {
        val bucket = (alpha * 100f).roundToInt()
        val existing = brush
        if (existing != null && lastSize == sz && lastAccent == accent && lastAlphaBucket == bucket) {
          return existing
        }
        val center = Offset(sz.width * 0.5f, sz.height * 0.5f)
        return Brush.sweepGradient(
          colorStops = arrayOf(
            0.00f to accent.copy(alpha = 0f),
            0.16f to accent.copy(alpha = 0f),
            0.56f to accent.copy(alpha = 0.38f * alpha),
            0.86f to accent.copy(alpha = alpha),
            1.00f to accent.copy(alpha = alpha),
          ),
          center = center,
        ).also {
          lastSize = sz
          lastAccent = accent
          lastAlphaBucket = bucket
          brush = it
        }
      }
    }
  }

  val switchControl: @Composable () -> Unit = {
    Layout(
      modifier = Modifier
        .size(width = size.trackWidth, height = size.trackHeight)
        .semantics {
          role = Role.Switch
          toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
          if (!label.isNullOrEmpty()) contentDescription = label
          if (loading && !loadingDescription.isNullOrEmpty()) {
            stateDescription = loadingDescription
            liveRegion = LiveRegionMode.Polite
          }
          if (!interactive) disabled()
        },
      content = {
        Box(
          modifier = Modifier
            .onSizeChanged { paddedSize = it }
            .liuliTabsLensEffect(
              enabled = lensActive,
              lensCenterX = { padXPx + readKnobCenterX() },
              lensCenterY = { padTopPx + knobCenterY },
              lensHalfWidth = { readCurHalfW() },
              lensHalfHeight = { readCurHalfH() },
              lensRadius = { min(readCurHalfW(), readCurHalfH()) },
              pressProgress = { readPc() },
              strength = { 1f },
              highlightColor = knobLoadingTint,
              isDark = colors.isDark,
              landingGlow = { 0f },
              magnify = 0f,
              transparentLens = true,
            )
            .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
        ) {
          Box(
            modifier = Modifier
              .size(width = size.trackWidth, height = size.trackHeight)
              .pointerInput(interactive) {
                if (!interactive) return@pointerInput
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                  val startChecked = sim.effectiveChecked(currentChecked)
                  val startFrac = if (startChecked) 1f else 0f
                  val trail = ArrayDeque<Pair<Float, Long>>()
                  trail.addLast(down.position.x to down.uptimeMillis)
                  val touchSlop = with(density) { 3.dp.toPx() }
                  var moved = false
                  var released = false
                  var releaseX = down.position.x
                  var releaseTimeMs = down.uptimeMillis

                  sim.beginPress()
                  wakeSim()

                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                      released = true
                      releaseX = change.position.x
                      releaseTimeMs = change.uptimeMillis
                      break
                    }
                    if (change.isConsumed) break
                    val dx = change.position.x - down.position.x
                    val dy = change.position.y - down.position.y
                    if (!moved && abs(dx) < touchSlop && abs(dy) < touchSlop) continue
                    if (!moved && abs(dy) > abs(dx) * 1.4f) break
                    moved = true
                    change.consume()
                    val nowMs = change.uptimeMillis
                    trail.addLast(change.position.x to nowMs)
                    while (trail.size > 2 && nowMs - trail.first().second > SWITCH_FLICK_WINDOW_MS) {
                      trail.removeFirst()
                    }
                    sim.updateDrag(startFrac + dx / restTravelPx)
                    wakeSim()
                  }

                  val finalDrag = sim.dragPos ?: startFrac
                  if (released) {
                    val vel = if (trail.isNotEmpty()) {
                      val first = trail.first()
                      resolveSwitchFlickVelocity(
                        firstX = first.first,
                        firstTimeMs = first.second,
                        releaseX = releaseX,
                        releaseTimeMs = releaseTimeMs,
                      )
                    } else {
                      0f
                    }
                    val next = resolveSwitchReleaseState(
                      currentChecked = startChecked,
                      moved = moved,
                      dragFraction = finalDrag,
                      velocityPxPerMs = vel,
                    )
                    // Lock optimistic target synchronously BEFORE clearing dragPos so the live
                    // physics loop never pulls posSpring backward for 1 frame before recomposition.
                    sim.commitRelease(nextChecked = next, committedChecked = currentChecked)
                    if (next != currentChecked) {
                      currentOnCheckedChange(next)
                    }
                  } else {
                    sim.cancelGesture()
                  }
                  wakeSim()
                }
              },
          ) {
            // Capsule track colored in draw phase so flipping/dragging causes zero recompositions
            Box(
              modifier = Modifier
                .fillMaxSize()
                .clip(pillShape)
                .drawBehind {
                  val p = readPos().coerceIn(0f, 1f)
                  drawRect(lerp(colors.trackInactive, activeColor, p))
                },
            )

            // Resting crisp white knob pill (yields to AGSL magnifying lens while open)
            if (!lensActive) {
              Box(
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .offset {
                    val cx = readKnobCenterX()
                    IntOffset(
                      x = (cx - activeKnobWPx * 0.5f).roundToInt(),
                      y = (knobCenterY - knobHPx * 0.5f).roundToInt(),
                    )
                  }
                  .size(
                    width = with(density) { activeKnobWPx.toDp() },
                    height = size.knobHeight,
                  )
                  .shadow(
                    elevation = 3.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.28f),
                  )
                  .background(knobLoadingTint, pillShape)
                  .border(
                    width = if (loadT > 0.05f) 0.85.dp else 0.6.dp,
                    color = knobBorderColor,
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
  }

  val switchControlWithSpinner: @Composable () -> Unit = {
    Box(
      modifier = Modifier
        .size(width = size.trackWidth, height = size.trackHeight)
        .alpha(if (enabled) 1f else 0.40f),
    ) {
      switchControl()

      // Drawn above the lens layer so the tapered comet arc blooms smoothly even while the tap
      // lens is settling into the tucked loading capsule (zero pop-in or shader overdraw).
      val spinA = (spinnerAlpha.value * reducedMotionPulse).coerceIn(0f, 1f)
      if (spinA > 0.01f) {
        val spinnerDiameterPx = knobHPx * 0.56f * spinnerScale.value.coerceIn(0.35f, 1.15f)
        val strokePx = (knobHPx * 0.095f).coerceAtLeast(with(density) { 1.6.dp.toPx() })
        val boxPx = spinnerDiameterPx + strokePx * 2f
        val boxDp = with(density) { boxPx.toDp() }
        val spinnerTop = (knobCenterY - boxPx * 0.5f).roundToInt()
        Canvas(
          modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
              IntOffset(
                x = (readKnobCenterX() - boxPx * 0.5f).roundToInt(),
                y = spinnerTop,
              )
            }
            .size(boxDp),
        ) {
          val inset = strokePx * 0.5f
          val arcSize = Size(
            (this.size.width - strokePx).coerceAtLeast(1f),
            (this.size.height - strokePx).coerceAtLeast(1f),
          )
          val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
          val grooveRadius = arcSize.minDimension * 0.5f

          drawCircle(
            color = loadingAccent.copy(alpha = 0.15f * spinA),
            radius = grooveRadius,
            center = center,
            style = Stroke(width = strokePx),
          )

          val sweepBrush = sweepBrushCache.obtain(this.size, loadingAccent, spinA)
          rotate(degrees = spinnerRotation, pivot = center) {
            drawArc(
              brush = sweepBrush,
              startAngle = 58f,
              sweepAngle = 252f,
              useCenter = false,
              topLeft = Offset(inset, inset),
              size = arcSize,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
          }
        }
      }
    }
  }

  if (label.isNullOrEmpty() && description.isNullOrEmpty()) {
    Box(modifier = modifier) {
      switchControlWithSpinner()
    }
    return
  }

  val labelBlock: @Composable () -> Unit = {
    Column(
      modifier = Modifier
        .alpha(if (enabled) 1f else 0.45f)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          enabled = interactive,
          onClick = { onCheckedChange(!checked) },
        ),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      if (!label.isNullOrEmpty()) {
        BasicText(
          text = label,
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
          ),
        )
      }
      if (!description.isNullOrEmpty()) {
        BasicText(
          text = description,
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 12.sp,
          ),
        )
      }
    }
  }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (labelSide == LiuliSwitchLabelSide.Left) {
      labelBlock()
      switchControlWithSpinner()
    } else {
      switchControlWithSpinner()
      labelBlock()
    }
  }
}

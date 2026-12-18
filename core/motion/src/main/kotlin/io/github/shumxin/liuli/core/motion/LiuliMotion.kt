package io.github.shumxin.liuli.core.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Calibrated spring and easing tokens derived from Apple Liquid Glass, glisse, and liquid-glass.
 *
 * Conversion from `(stiffness, damping)` to Compose `dampingRatio`:
 * `dampingRatio = damping / (2 * sqrt(stiffness))`.
 */
object LiuliSprings {
  /** Snappy tactile touch press (`stiffness=515, damping=27.3`). */
  val Press: SpringSpec<Float> = spring(dampingRatio = 0.60f, stiffness = 515f)

  /** Underdamped liquid gel bounce on touch release (`stiffness=250, damping=11.8`). */
  val Release: SpringSpec<Float> = spring(dampingRatio = 0.42f, stiffness = 250f)

  /** Quick icon button press/release. */
  val IconPress: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 680f)

  /** Switch / Slider thumb lift (`stiffness=1200, damping=62`). */
  val Lift: SpringSpec<Float> = spring(dampingRatio = 0.89f, stiffness = 1200f)

  /** Tab bar / segmented control resting lens travel. */
  val TabLensRest: SpringSpec<Float> = spring(dampingRatio = 0.86f, stiffness = 680f)

  /** Tab bar lens during active horizontal finger scrubbing. */
  val TabLensDrag: SpringSpec<Float> = spring(dampingRatio = 0.92f, stiffness = 1800f)

  /** Floating tab bar scroll-down collapse/expand (`dampingRatio=0.86`). */
  val TabCollapse: SpringSpec<Float> = spring(dampingRatio = 0.86f, stiffness = 420f)

  /** Liquid adhesion morphing (`dampingRatio=0.80`). */
  val LiquidAdhesion: SpringSpec<Float> = spring(dampingRatio = 0.80f, stiffness = 260f)

  /** Disclosure / accordion easing curve from Liquid-Glass-Design-Spec. */
  val DisclosureEasing: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

/**
 * Asymptotic rubber-band curve (`f(d) = (1 - 1 / (|d| * c / limit + 1)) * limit * sign(d)`).
 * Produces natural resistance when dragging a liquid glass control past its rest bounds.
 */
fun rubberBand(distance: Float, limit: Float, coefficient: Float = 0.55f): Float {
  if (limit <= 0f || distance == 0f) return 0f
  val absD = abs(distance)
  val factor = 1f - 1f / (absD * coefficient / limit + 1f)
  return factor * limit * sign(distance)
}

/**
 * Computes effective Hold & Pull drag displacement aligned with `liquid-glass` `PULL`:
 * - Small controls (`max(widthPx, heightPx) <= smallThresholdPx`, i.e. 72dp): pull immediately from press point.
 * - Wide pills (`max(widthPx, heightPx) > smallThresholdPx`): stay put while pointer is inside bounds,
 *   and pull by the exact distance past the button's edge once the pointer crosses outside.
 */
fun computePullDelta(
  pointerPos: Offset,
  startPos: Offset,
  widthPx: Float,
  heightPx: Float,
  smallThresholdPx: Float,
): Offset {
  val longer = maxOf(widthPx, heightPx)
  if (longer <= smallThresholdPx) {
    return pointerPos - startPos
  }
  val overX = when {
    pointerPos.x < 0f -> pointerPos.x
    pointerPos.x > widthPx -> pointerPos.x - widthPx
    else -> 0f
  }
  val overY = when {
    pointerPos.y < 0f -> pointerPos.y
    pointerPos.y > heightPx -> pointerPos.y - heightPx
    else -> 0f
  }
  return Offset(x = overX, y = overY)
}

/**
 * Computes `liquid-glass` `PRESS_SCALE` capped so wide buttons never bloat past `MAX_GROW_PX` (6dp each side).
 */
fun computePressScale(
  widthPx: Float,
  pressScale: Float = 1.08f,
  maxGrowPx: Float = 18f,
): Float {
  val safeW = widthPx.coerceAtLeast(1f)
  val maxScale = 1f + (2f * maxGrowPx) / safeW
  return minOf(pressScale, maxScale)
}

/**
 * Computes `liquid-glass` `PULL` rubber-band travel limit in pixels:
 * - Small (`size <= 72dp`): `4dp + 0.15 * size`
 * - Large (`size > 72dp`): `min(10dp, 3dp + 0.04 * size)`
 */
fun computePullLimitPx(
  widthPx: Float,
  heightPx: Float,
  density: Float,
  smallThresholdPx: Float = 72f * density,
): Float {
  val longer = maxOf(widthPx, heightPx)
  return if (longer <= smallThresholdPx) {
    4f * density + 0.15f * longer
  } else {
    minOf(10f * density, 3f * density + 0.04f * longer)
  }
}

/**
 * Volume/area-preserving anisotropic gel stretch (`scaleX * scaleY ≈ baseScale^2`).
 */
@Immutable
data class GelStretch(
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val translationX: Float = 0f,
  val translationY: Float = 0f,
)

/**
 * Computes area-preserving stretch & drag follow translation from a drag delta vector,
 * calibrated to `liquid-glass`'s `PULL` rubber-band (`resistance = 0.55`, `stretch = 0.50`,
 * `smallStretchMax = 0.20`, `stretchMax = 0.12`).
 */
fun computeGelStretch(
  dragDelta: Offset,
  widthPx: Float,
  heightPx: Float,
  baseScale: Float = 1f,
  maxFollowPx: Float = 26f,
  stretchPx: Float = 16f,
  maxStretchRatio: Float = 0.16f,
): GelStretch {
  val safeW = widthPx.coerceAtLeast(1f)
  val safeH = heightPx.coerceAtLeast(1f)
  val dist = hypot(dragDelta.x, dragDelta.y)
  if (dist < 0.5f) {
    return GelStretch(scaleX = baseScale, scaleY = baseScale)
  }

  val tx = rubberBand(dragDelta.x, maxFollowPx, coefficient = 0.55f)
  val ty = rubberBand(dragDelta.y, maxFollowPx, coefficient = 0.55f)

  val nx = dragDelta.x / dist
  val ny = dragDelta.y / dist
  val axisBias = abs(abs(nx) - abs(ny))
  val followDist = hypot(tx, ty)
  val effectiveMax = minOf(maxStretchRatio, (stretchPx / safeH).coerceAtLeast(maxStretchRatio * 0.65f))
  val pullRatio = (0.50f * followDist / safeH).coerceAtMost(effectiveMax)
  val stretch = 1f + pullRatio * (0.45f + 0.55f * axisBias)

  val horizontalDominant = abs(nx) >= abs(ny)
  val sx = if (horizontalDominant) baseScale * stretch else baseScale / stretch
  val sy = if (horizontalDominant) baseScale / stretch else baseScale * stretch

  return GelStretch(
    scaleX = sx,
    scaleY = sy,
    translationX = tx,
    translationY = ty,
  )
}

/**
 * Mutable interactive optical feedback state driven by pointer events and programmatic pulses.
 * Read inside the draw/graphicsLayer phase to avoid unnecessary recomposition.
 */
@Stable
class LiuliInteractiveState {
  /** Held pointer white highlight `LIGHT` (`0f..1f`), active while the finger presses down. */
  var pressProgress by mutableFloatStateOf(0f)
    internal set

  /** Normalized live touch origin `(0f..1f, 0f..1f)` inside the surface bounds. */
  var touchOrigin by mutableStateOf(Offset(0.5f, 0.5f))
    internal set

  /**
   * Injected internal `GLOW` intensity (`0f..1f`): ignites on press or [pulse], holds briefly,
   * then fades smoothly while [glowRadius] expands outward through the glass body.
   */
  var glowProgress by mutableFloatStateOf(0f)
    internal set

  /** Normalized `GLOW` bloom radius in multiples of `min(width, height)` (`0.65f..1.85f`). */
  var glowRadius by mutableFloatStateOf(0.75f)
    internal set

  /** Normalized origin `(0f..1f, 0f..1f)` from which the expanding `GLOW` blooms. */
  var glowOrigin by mutableStateOf(Offset(0.5f, 0.5f))
    internal set

  /** Current gel deformation & follow transform. */
  var stretch by mutableStateOf(GelStretch())
    internal set

  var isPressed by mutableStateOf(false)
    internal set

  internal var pulseNonce by mutableIntStateOf(0)

  /**
   * Triggers a brief self-contained glass swell + expanding central `GLOW` flash
   * (e.g. when a button label morphs from `Save` to `Saved ✓`).
   */
  fun pulse() {
    pulseNonce += 1
  }

  /**
   * Drives the internal luminous flash (`GLOW` + `LIGHT`) directly from an external spring
   * (e.g. `LiuliSlideToConfirm`'s confirmation pop light) without pointer press events.
   */
  fun setExternalLight(
    glow: Float,
    press: Float = 0f,
    glowRadius: Float = 1.65f,
    origin: Offset = Offset(0.5f, 0.5f),
  ) {
    glowProgress = glow.coerceIn(0f, 1f)
    pressProgress = press.coerceIn(0f, 1f)
    this.glowRadius = glowRadius.coerceIn(0.25f, 6f)
    glowOrigin = origin
    touchOrigin = origin
  }
}

@Composable
fun rememberLiuliInteractiveState(): LiuliInteractiveState = remember { LiuliInteractiveState() }

/**
 * Attaches tactile Hold & Pull gel follow, area-preserving stretch with underdamped rebound,
 * held pointer `LIGHT`, and expanding release `GLOW` to a Liquid Glass control while honoring
 * [LiuliAccessibility.reduceMotion].
 */
fun Modifier.liuliInteractiveFeedback(
  state: LiuliInteractiveState,
  enabled: Boolean = true,
  accessibility: LiuliAccessibility = LiuliAccessibility(),
  pressScale: Float = 1.08f,
  enableDragSquish: Boolean = true,
): Modifier = composed {
  if (!enabled) return@composed this

  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val densityScale = density.density
  val maxGrowPx = with(density) { 6.dp.toPx() }
  val smallButtonThresholdPx = with(density) { 72.dp.toPx() }

  val pressAnim = remember { Animatable(0f) }
  val lightAnim = remember { Animatable(0f) }
  val glowAnim = remember { Animatable(0f) }
  val glowRadiusAnim = remember { Animatable(1.65f) }
  var activeSwellJob by remember { mutableStateOf<Job?>(null) }
  var activeLightJob by remember { mutableStateOf<Job?>(null) }
  var activeGlowJob by remember { mutableStateOf<Job?>(null) }
  var activeGlowSpreadJob by remember { mutableStateOf<Job?>(null) }

  // Programmatic pulse (e.g. LiuliTextSwap label completion -> swells & flashes center GLOW)
  LaunchedEffect(state.pulseNonce) {
    if (state.pulseNonce == 0 || accessibility.reduceMotion) return@LaunchedEffect
    activeGlowJob?.cancel()
    activeGlowSpreadJob?.cancel()
    state.glowOrigin = Offset(0.5f, 0.5f)
    glowAnim.snapTo(1f)
    glowRadiusAnim.snapTo(1.65f)
    state.glowProgress = 1f
    state.glowRadius = 1.65f

    launch {
      pressAnim.animateTo(0.85f, LiuliSprings.Press) {
        val s = 1f + (minOf(pressScale, 1.06f) - 1f) * value
        state.stretch = GelStretch(s, s)
      }
      delay(160L)
      pressAnim.animateTo(0f, LiuliSprings.Release) {
        val s = 1f + (minOf(pressScale, 1.06f) - 1f) * value
        state.stretch = GelStretch(s, s)
      }
      state.stretch = GelStretch()
    }
    activeGlowSpreadJob = launch {
      glowRadiusAnim.animateTo(4.65f, spring(dampingRatio = 1f, stiffness = 25f)) {
        state.glowRadius = value
      }
    }
    activeGlowJob = launch {
      delay(200L)
      glowAnim.animateTo(0f, spring(dampingRatio = 1f, stiffness = 30.25f)) {
        state.glowProgress = value
      }
      state.glowProgress = 0f
    }
  }

  this
    .pointerInput(enabled, accessibility.reduceMotion, pressScale, enableDragSquish, densityScale) {
      awaitEachGesture {
        // Observe on Initial pass so outer single-body glass containers (LiuliFloatingToolbar,
        // LiuliButtonGroup) capture exact click coordinates & full press/release lifecycle even
        // when child items consume clicks on Main pass.
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val downTimeMs = down.uptimeMillis
        val w = size.width.toFloat().coerceAtLeast(1f)
        val h = size.height.toFloat().coerceAtLeast(1f)
        val isSmall = maxOf(w, h) <= smallButtonThresholdPx
        val isCompactAspect = (w / h) <= 2.2f
        val effectivePressScale = computePressScale(w, pressScale = pressScale, maxGrowPx = maxGrowPx)
        val pullLimitPx = computePullLimitPx(w, h, density = densityScale, smallThresholdPx = smallButtonThresholdPx)
        val maxStretchRatio = if (isSmall) 0.20f else 0.12f
        // Calibrated to liquid-glass engine.ts GLOW / GLOW_SMALL
        val initialGlowReach = if (isCompactAspect) 0.70f else 1.65f
        val expandedGlowReach = if (isCompactAspect) 1.40f else 4.65f
        val glowRiseStiffness = if (isCompactAspect) 576f else 3600f

        val origin = Offset(
          x = (down.position.x / w).coerceIn(0f, 1f),
          y = (down.position.y / h).coerceIn(0f, 1f),
        )
        state.isPressed = true
        // Anchored LIGHT & GLOW at press landing point (never follows pointer; stays where click landed)
        state.touchOrigin = origin
        state.glowOrigin = origin
        activeSwellJob?.cancel()
        activeLightJob?.cancel()
        activeGlowJob?.cancel()
        activeGlowSpreadJob?.cancel()

        var currentPull = Offset.Zero

        if (accessibility.reduceMotion) {
          activeSwellJob = scope.launch {
            pressAnim.snapTo(1f)
            lightAnim.snapTo(1f)
            state.pressProgress = 1f
            state.glowProgress = 0.75f
            state.glowRadius = initialGlowReach
          }
        } else {
          // 1. Whole-body swell (SPRINGS.press)
          activeSwellJob = scope.launch {
            pressAnim.animateTo(1f, LiuliSprings.Press) {
              val baseS = 1f + (effectivePressScale - 1f) * value
              state.stretch = if (enableDragSquish && currentPull != Offset.Zero) {
                computeGelStretch(
                  dragDelta = currentPull,
                  widthPx = w,
                  heightPx = h,
                  baseScale = baseS,
                  maxFollowPx = pullLimitPx,
                  stretchPx = h * maxStretchRatio,
                  maxStretchRatio = maxStretchRatio,
                )
              } else {
                GelStretch(scaleX = baseS, scaleY = baseS)
              }
            }
          }

          // 2. Anchored white LIGHT (engine.ts LIGHT: rise 0.24s bounce 0.2 -> stiffness 685, zeta 0.8)
          activeLightJob = scope.launch {
            lightAnim.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 685f)) {
              state.pressProgress = value.coerceIn(0f, 1f)
            }
          }

          // 3. Spreading GLOW wave (engine.ts GLOW: starts small at click point, stacks up to 3x,
          //    and IMMEDIATELY begins spreading outward across the bar while held!)
          val freshGlow = state.glowProgress < 0.08f
          val stackedTarget = (state.glowProgress.coerceAtLeast(0f) + 1f).coerceAtMost(3f)
          activeGlowJob = scope.launch {
            glowAnim.animateTo(stackedTarget, spring(dampingRatio = 1f, stiffness = glowRiseStiffness)) {
              state.glowProgress = value
            }
          }
          activeGlowSpreadJob = scope.launch {
            if (freshGlow) {
              glowRadiusAnim.snapTo(initialGlowReach)
              state.glowRadius = initialGlowReach
            }
            // engine.ts GLOW.spreadSpeed = 5, zeta = 1 -> stiffness = 25f
            glowRadiusAnim.animateTo(expandedGlowReach, spring(dampingRatio = 1f, stiffness = 25f)) {
              state.glowRadius = value
            }
          }
        }

        val startPos = down.position
        var upTimeMs = downTimeMs
        while (true) {
          val event = awaitPointerEvent(pass = PointerEventPass.Initial)
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change == null || !change.pressed) {
            if (change != null) upTimeMs = change.uptimeMillis
            break
          }
          upTimeMs = change.uptimeMillis

          if (!accessibility.reduceMotion && enableDragSquish) {
            currentPull = computePullDelta(
              pointerPos = change.position,
              startPos = startPos,
              widthPx = w,
              heightPx = h,
              smallThresholdPx = smallButtonThresholdPx,
            )
            val baseS = 1f + (effectivePressScale - 1f) * pressAnim.value
            state.stretch = computeGelStretch(
              dragDelta = currentPull,
              widthPx = w,
              heightPx = h,
              baseScale = baseS,
              maxFollowPx = pullLimitPx,
              stretchPx = h * maxStretchRatio,
              maxStretchRatio = maxStretchRatio,
            )
          }
        }

        state.isPressed = false
        val heldMs = (upTimeMs - downTimeMs).coerceAtLeast(0L)

        if (accessibility.reduceMotion) {
          activeSwellJob?.cancel()
          activeLightJob?.cancel()
          activeGlowJob?.cancel()
          activeGlowSpreadJob?.cancel()
          scope.launch {
            pressAnim.snapTo(0f)
            lightAnim.snapTo(0f)
            glowAnim.snapTo(0f)
            state.pressProgress = 0f
            state.glowProgress = 0f
            state.stretch = GelStretch()
          }
        } else {
          // 1. Body swell release: keep a tiny tap floor (~75ms) so quick taps complete a crisp swell,
          //    then rebound with underdamped gel bounce (LiuliSprings.Release).
          val minSwellRemainMs = (75L - heldMs).coerceAtLeast(0L)
          activeSwellJob?.cancel()
          activeSwellJob = scope.launch {
            if (minSwellRemainMs > 0L) {
              pressAnim.animateTo(1f, LiuliSprings.Press) {
                val baseS = 1f + (effectivePressScale - 1f) * value
                state.stretch = GelStretch(scaleX = baseS, scaleY = baseS)
              }
            }
            val releaseStart = state.stretch
            pressAnim.animateTo(0f, LiuliSprings.Release) {
              val t = value.coerceIn(-0.45f, 1.35f)
              state.stretch = GelStretch(
                scaleX = (1f + (releaseStart.scaleX - 1f) * t).coerceIn(0.84f, 1.24f),
                scaleY = (1f + (releaseStart.scaleY - 1f) * t).coerceIn(0.84f, 1.24f),
                translationX = releaseStart.translationX * t,
                translationY = releaseStart.translationY * t,
              )
            }
            state.stretch = GelStretch()
          }

          // 2. Anchored white LIGHT release: let quick taps peak briefly (~90ms), then sink smoothly
          //    over LIGHT.fade = 0.42s (stiffness = 224, zeta = 1).
          val minLightRemainMs = (90L - heldMs).coerceAtLeast(0L)
          activeLightJob?.cancel()
          activeLightJob = scope.launch {
            if (minLightRemainMs > 0L) {
              lightAnim.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 685f)) {
                state.pressProgress = value.coerceIn(0f, 1f)
              }
            }
            lightAnim.animateTo(0f, spring(dampingRatio = 1f, stiffness = 224f)) {
              state.pressProgress = value.coerceIn(0f, 1f)
            }
            state.pressProgress = 0f
          }

          // 3. Spreading GLOW release: respect GLOW.hold = 200ms from press-down so the luminous wave
          //    sweeps visibly across the entire bar before fading out at fadeSpeed = 5.5 (stiffness 30.25).
          val glowHoldRemainMs = (200L - heldMs).coerceAtLeast(0L)
          activeGlowJob?.cancel()
          activeGlowJob = scope.launch {
            if (glowHoldRemainMs > 0L) {
              // Finish rising to peak if not yet there, then hold through the 200ms window
              val target = state.glowProgress.coerceAtLeast(1f)
              if (glowAnim.value < target - 0.02f) {
                glowAnim.animateTo(target, spring(dampingRatio = 1f, stiffness = glowRiseStiffness)) {
                  state.glowProgress = value
                }
              }
              delay(glowHoldRemainMs)
            }
            glowAnim.animateTo(0f, spring(dampingRatio = 1f, stiffness = 30.25f)) {
              state.glowProgress = value
            }
            state.glowProgress = 0f
          }
        }
      }
    }
    .graphicsLayer {
      if (!accessibility.reduceMotion) {
        scaleX = state.stretch.scaleX
        scaleY = state.stretch.scaleY
        translationX = state.stretch.translationX
        translationY = state.stretch.translationY
      }
    }
}

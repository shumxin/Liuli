package io.github.shumxin.liuli.core.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
 * Computes effective Hold & Pull drag displacement:
 * - Compact/circular buttons (`widthPx <= smallThresholdPx`): pull immediately from press point.
 * - Wide pills (`widthPx > smallThresholdPx`): gentle inner tug (22%) while inside bounds plus
 *   full rubber-band pull once the pointer crosses the button's edge.
 */
fun computePullDelta(
  pointerPos: Offset,
  startPos: Offset,
  widthPx: Float,
  heightPx: Float,
  smallThresholdPx: Float,
): Offset {
  val raw = pointerPos - startPos
  if (widthPx <= smallThresholdPx) {
    return raw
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
  return Offset(
    x = overX + raw.x * 0.22f,
    y = overY + raw.y * 0.22f,
  )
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
 * Computes area-preserving stretch & drag follow translation from a drag delta vector.
 */
fun computeGelStretch(
  dragDelta: Offset,
  widthPx: Float,
  heightPx: Float,
  baseScale: Float = 1f,
  maxFollowPx: Float = 26f,
  stretchPx: Float = 16f,
): GelStretch {
  val safeW = widthPx.coerceAtLeast(1f)
  val safeH = heightPx.coerceAtLeast(1f)
  val dist = hypot(dragDelta.x, dragDelta.y)
  if (dist < 0.5f) {
    return GelStretch(scaleX = baseScale, scaleY = baseScale)
  }

  val nx = dragDelta.x / dist
  val ny = dragDelta.y / dist
  val aspect = (safeW / safeH).coerceAtLeast(1f)
  val rubber = 1f - 1f / (1f + dist / safeH / (2.6f * aspect.coerceAtMost(2.2f)))
  val axisBias = abs(abs(nx) - abs(ny))
  val stretch = 1f + (stretchPx / safeH).coerceAtMost(0.16f) * rubber * (0.35f + 0.65f * axisBias)

  val horizontalDominant = abs(nx) >= abs(ny)
  val sx = if (horizontalDominant) baseScale * stretch else baseScale / stretch
  val sy = if (horizontalDominant) baseScale / stretch else baseScale * stretch

  return GelStretch(
    scaleX = sx,
    scaleY = sy,
    translationX = rubberBand(dragDelta.x, maxFollowPx, coefficient = 0.65f),
    translationY = rubberBand(dragDelta.y, maxFollowPx, coefficient = 0.65f),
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
  pressScale: Float = 1.045f,
  enableDragSquish: Boolean = true,
): Modifier = composed {
  if (!enabled) return@composed this

  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val maxFollowPx = with(density) { 12.dp.toPx() }
  val stretchPx = with(density) { 9.dp.toPx() }
  val smallButtonThresholdPx = with(density) { 72.dp.toPx() }

  val pressAnim = remember { Animatable(0f) }
  val glowAnim = remember { Animatable(0f) }
  val glowRadiusAnim = remember { Animatable(0.75f) }
  var activeGlowJob by remember { mutableStateOf<Job?>(null) }
  var activeReleaseJob by remember { mutableStateOf<Job?>(null) }

  // Programmatic pulse (e.g. LiuliTextSwap label completion)
  LaunchedEffect(state.pulseNonce) {
    if (state.pulseNonce == 0 || accessibility.reduceMotion) return@LaunchedEffect
    activeGlowJob?.cancel()
    state.glowOrigin = Offset(0.5f, 0.5f)
    glowAnim.snapTo(0.85f)
    glowRadiusAnim.snapTo(0.72f)
    state.glowProgress = 0.85f
    state.glowRadius = 0.72f

    launch {
      pressAnim.animateTo(0.75f, LiuliSprings.Press) {
        val s = 1f + (pressScale - 1f) * value
        state.stretch = GelStretch(s, s)
      }
      delay(80L)
      pressAnim.animateTo(0f, LiuliSprings.Release) {
        val s = 1f + (pressScale - 1f) * value
        state.stretch = GelStretch(s, s)
      }
      state.stretch = GelStretch()
    }
    launch {
      glowRadiusAnim.animateTo(1.85f, tween(durationMillis = 380, easing = FastOutSlowInEasing)) {
        state.glowRadius = value
      }
    }
    launch {
      delay(60L)
      glowAnim.animateTo(0f, tween(durationMillis = 340, easing = FastOutSlowInEasing)) {
        state.glowProgress = value
      }
    }
  }

  this
    .pointerInput(enabled, accessibility.reduceMotion, pressScale, enableDragSquish, maxFollowPx) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val w = size.width.toFloat().coerceAtLeast(1f)
        val h = size.height.toFloat().coerceAtLeast(1f)
        val origin = Offset(
          x = (down.position.x / w).coerceIn(0f, 1f),
          y = (down.position.y / h).coerceIn(0f, 1f),
        )
        state.isPressed = true
        state.touchOrigin = origin
        state.glowOrigin = origin
        activeReleaseJob?.cancel()
        activeGlowJob?.cancel()

        var currentPull = Offset.Zero

        val pressJob = scope.launch {
          if (accessibility.reduceMotion) {
            pressAnim.snapTo(1f)
            state.pressProgress = 1f
            state.glowProgress = 0.65f
            state.glowRadius = 0.95f
          } else {
            launch {
              glowRadiusAnim.snapTo(0.68f)
              state.glowRadius = 0.68f
              glowAnim.animateTo(1f, tween(durationMillis = 100, easing = FastOutSlowInEasing)) {
                state.glowProgress = value
              }
            }
            pressAnim.animateTo(1f, LiuliSprings.Press) {
              state.pressProgress = value.coerceIn(0f, 1f)
              val baseS = 1f + (pressScale - 1f) * value
              state.stretch = if (enableDragSquish && currentPull != Offset.Zero) {
                computeGelStretch(
                  dragDelta = currentPull,
                  widthPx = w,
                  heightPx = h,
                  baseScale = baseS,
                  maxFollowPx = maxFollowPx,
                  stretchPx = stretchPx,
                )
              } else {
                GelStretch(scaleX = baseS, scaleY = baseS)
              }
            }
          }
        }

        val startPos = down.position
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change == null || !change.pressed) break

          val liveOrigin = Offset(
            x = (change.position.x / w).coerceIn(0f, 1f),
            y = (change.position.y / h).coerceIn(0f, 1f),
          )
          state.touchOrigin = liveOrigin
          state.glowOrigin = liveOrigin

          if (!accessibility.reduceMotion && enableDragSquish) {
            currentPull = computePullDelta(
              pointerPos = change.position,
              startPos = startPos,
              widthPx = w,
              heightPx = h,
              smallThresholdPx = smallButtonThresholdPx,
            )
            val baseS = 1f + (pressScale - 1f) * pressAnim.value
            state.stretch = computeGelStretch(
              dragDelta = currentPull,
              widthPx = w,
              heightPx = h,
              baseScale = baseS,
              maxFollowPx = maxFollowPx,
              stretchPx = stretchPx,
            )
          }
        }

        pressJob.cancel()
        state.isPressed = false

        if (accessibility.reduceMotion) {
          scope.launch {
            pressAnim.snapTo(0f)
            glowAnim.snapTo(0f)
            state.pressProgress = 0f
            state.glowProgress = 0f
            state.stretch = GelStretch()
          }
        } else {
          // Underdamped liquid swing-back: allow negative overshoot on stretch & translation!
          val releaseStart = state.stretch
          activeReleaseJob = scope.launch {
            pressAnim.animateTo(0f, LiuliSprings.Release) {
              val t = value.coerceIn(-0.45f, 1.35f)
              state.pressProgress = t.coerceIn(0f, 1f)
              state.stretch = GelStretch(
                scaleX = (1f + (releaseStart.scaleX - 1f) * t).coerceIn(0.86f, 1.20f),
                scaleY = (1f + (releaseStart.scaleY - 1f) * t).coerceIn(0.86f, 1.20f),
                translationX = releaseStart.translationX * t,
                translationY = releaseStart.translationY * t,
              )
            }
            state.stretch = GelStretch()
            state.pressProgress = 0f
          }

          // Expanding release GLOW bloom: holds briefly then spreads outward while fading
          activeGlowJob = scope.launch {
            launch {
              glowRadiusAnim.animateTo(1.85f, tween(durationMillis = 360, easing = FastOutSlowInEasing)) {
                state.glowRadius = value
              }
            }
            delay(55L)
            glowAnim.animateTo(0f, tween(durationMillis = 320, easing = FastOutSlowInEasing)) {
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

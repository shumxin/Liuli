package io.github.shumxin.liquidglass.core.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import io.github.shumxin.liquidglass.core.model.GlassAccessibility
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import kotlinx.coroutines.launch

/**
 * Calibrated spring and easing tokens derived from Apple Liquid Glass, glisse, and liquid-glass.
 *
 * Conversion from `(stiffness, damping)` to Compose `dampingRatio`:
 * `dampingRatio = damping / (2 * sqrt(stiffness))`.
 */
object GlassSprings {
  /** Snappy tactile touch press (`stiffness=515, damping=27.3`). */
  val Press: SpringSpec<Float> = spring(dampingRatio = 0.60f, stiffness = 515f)

  /** Slight underdamped liquid bounce on touch release (`stiffness=250, damping=11.8`). */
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
  maxFollowPx: Float = 8f,
  stretchPx: Float = 6f,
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
  val rubber = 1f - 1f / (1f + dist / safeH / (5f * aspect))
  val axisBias = abs(abs(nx) - abs(ny))
  val stretch = 1f + (stretchPx / safeH) * rubber * axisBias

  val horizontalDominant = abs(nx) >= abs(ny)
  val sx = if (horizontalDominant) baseScale * stretch else baseScale / stretch
  val sy = if (horizontalDominant) baseScale / stretch else baseScale * stretch

  return GelStretch(
    scaleX = sx,
    scaleY = sy,
    translationX = nx * maxFollowPx * rubber,
    translationY = ny * maxFollowPx * rubber,
  )
}

/**
 * Mutable interactive optical feedback state driven by pointer events.
 * Read inside the draw/graphicsLayer phase to avoid unnecessary recomposition.
 */
@Stable
class GlassInteractiveState {
  /** Animated press intensity `0f..1f` feeding AGSL press `GLOW` and `LIGHT`. */
  var pressProgress by mutableFloatStateOf(0f)
    internal set

  /** Normalized touch origin `(0f..1f, 0f..1f)` inside the surface bounds. */
  var touchOrigin by mutableStateOf(Offset(0.5f, 0.5f))
    internal set

  /** Current gel deformation transform. */
  var stretch by mutableStateOf(GelStretch())
    internal set

  var isPressed by mutableStateOf(false)
    internal set
}

@Composable
fun rememberGlassInteractiveState(): GlassInteractiveState = remember { GlassInteractiveState() }

/**
 * Attaches tactile press glow, touch-origin tracking, and area-preserving drag squish
 * to a Liquid Glass control while respecting [GlassAccessibility.reduceMotion].
 */
fun Modifier.glassInteractiveFeedback(
  state: GlassInteractiveState,
  enabled: Boolean = true,
  accessibility: GlassAccessibility = GlassAccessibility(),
  pressScale: Float = 1.035f,
  enableDragSquish: Boolean = true,
): Modifier = composed {
  if (!enabled) return@composed this

  val scope = rememberCoroutineScope()
  val pressAnim = remember { Animatable(0f) }

  this
    .pointerInput(enabled, accessibility.reduceMotion, pressScale, enableDragSquish) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val w = size.width.toFloat().coerceAtLeast(1f)
        val h = size.height.toFloat().coerceAtLeast(1f)
        state.isPressed = true
        state.touchOrigin = Offset(
          x = (down.position.x / w).coerceIn(0f, 1f),
          y = (down.position.y / h).coerceIn(0f, 1f),
        )

        val pressJob = scope.launch {
          if (accessibility.reduceMotion) {
            pressAnim.snapTo(1f)
            state.pressProgress = 1f
          } else {
            pressAnim.animateTo(1f, GlassSprings.Press) {
              state.pressProgress = value
              if (!enableDragSquish) {
                val s = 1f + (pressScale - 1f) * value
                state.stretch = GelStretch(s, s)
              }
            }
          }
        }

        val startPos = down.position
        while (true) {
          val event = awaitPointerEvent()
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change == null || !change.pressed) break

          state.touchOrigin = Offset(
            x = (change.position.x / w).coerceIn(0f, 1f),
            y = (change.position.y / h).coerceIn(0f, 1f),
          )
          if (!accessibility.reduceMotion && enableDragSquish) {
            val baseS = 1f + (pressScale - 1f) * pressAnim.value
            state.stretch = computeGelStretch(
              dragDelta = change.position - startPos,
              widthPx = w,
              heightPx = h,
              baseScale = baseS,
            )
          }
        }

        pressJob.cancel()
        state.isPressed = false
        scope.launch {
          if (accessibility.reduceMotion) {
            pressAnim.snapTo(0f)
            state.pressProgress = 0f
            state.stretch = GelStretch()
          } else {
            val releaseStart = state.stretch
            pressAnim.animateTo(0f, GlassSprings.Release) {
              val t = value.coerceIn(0f, 1.35f)
              state.pressProgress = t.coerceIn(0f, 1f)
              state.stretch = GelStretch(
                scaleX = 1f + (releaseStart.scaleX - 1f) * t,
                scaleY = 1f + (releaseStart.scaleY - 1f) * t,
                translationX = releaseStart.translationX * t,
                translationY = releaseStart.translationY * t,
              )
            }
            state.stretch = GelStretch()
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

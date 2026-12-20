package io.github.shumxin.liuli.core.designsystem

import android.os.Build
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import io.github.shumxin.liuli.core.optics.LiuliTabsLensEffect
import kotlinx.coroutines.channels.Channel
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

  fun syncExternalChecked(checked: Boolean) {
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
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current

  val clampedLensScale = lensScale.coerceIn(1.05f, 1.85f)
  val clampedZeta = (1f - knobBounce).coerceIn(0.35f, 1f)
  val flipSpring = remember(clampedZeta) { LiuliSpringParams(omega = 15f, zeta = clampedZeta) }

  val currentChecked by rememberUpdatedState(checked)
  val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
  val currentFlipSpring by rememberUpdatedState(flipSpring)

  val sim = remember { LiuliSwitchSimState(initialChecked = checked) }
  sim.syncExternalChecked(checked)

  val wakeChannel = remember { Channel<Unit>(Channel.CONFLATED) }
  var frameTick by remember { mutableIntStateOf(0) }
  // True only while every spring sits at rest. The AGSL lens keeps rendering the knob through
  // the whole press settle (including the spring's elastic undershoot) and hands back to the
  // crisp composed knob once nothing is moving (Switch.tsx renders one continuous pipeline).
  var simIdle by remember { mutableStateOf(true) }

  fun wakeSim() {
    wakeChannel.trySend(Unit)
  }

  LaunchedEffect(checked, a11y.reduceMotion) {
    val target = if (checked) 1f else 0f
    if (a11y.reduceMotion) {
      sim.snapReducedMotion(checked)
      simIdle = true
      frameTick++
    } else if (abs(sim.posSpring.value - target) > 1e-3f) {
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

  val tick = frameTick
  val trackWPx = with(density) { size.trackWidth.toPx() }
  val trackHPx = with(density) { size.trackHeight.toPx() }
  val knobWPx = with(density) { size.knobWidth.toPx() }
  val knobHPx = with(density) { size.knobHeight.toPx() }
  val padPx = with(density) { size.pad.toPx() }
  val travelPx = (trackWPx - knobWPx - padPx * 2f).coerceAtLeast(1f)

  val pos = sim.posSpring.value.coerceIn(-0.08f, 1.08f)
  val pc = sim.pressSpring.value.coerceIn(0f, 1f)
  val pRaw = sim.pressSpring.value.coerceIn(-0.10f, 1.12f)
  // The press swell hands the knob off to the AGSL magnifying lens; the lens only runs on the
  // FullAgsl tier, so every other tier (pre-API 33, ReduceTransparency, Minimal) keeps the
  // resting crisp knob geometry while dragged.
  val lensCapable = LiuliCapabilities.resolveTier(
    sdkInt = Build.VERSION.SDK_INT,
    performanceMode = LiuliTheme.performanceMode,
    accessibility = LiuliTheme.accessibility,
    shaderCompileFailed = LiuliTabsLensEffect.isAgslCompileFailed,
  ) == LiuliRenderTier.FullAgsl
  val scale = if (lensCapable) 1f + (clampedLensScale - 1f) * pRaw else 1f

  val curHalfW = max(knobWPx * 0.5f * scale, 4f)
  val curHalfH = max(knobHPx * 0.5f * scale, 4f)
  val knobCenterX = padPx + knobWPx * 0.5f + pos * travelPx
  val knobCenterY = trackHPx * 0.5f

  // Dynamic render-effect bleed room matching Switch.tsx MARGIN (60 / 50 / 130 units) so the
  // swollen 1.55x-1.75x lens, crescent overhang, and drop shadow never clip at any size.
  val padXDp = (60f * size.unitRatio).dp.coerceAtLeast(22.dp)
  val padTopDp = (50f * size.unitRatio).dp.coerceAtLeast(18.dp)
  val padBottomDp = (88f * size.unitRatio).dp.coerceAtLeast(26.dp)
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  var paddedSize by remember { mutableStateOf(IntSize.Zero) }
  val agslLens = if (
    (pc > 0.02f || !simIdle) &&
    lensCapable &&
    paddedSize.width > 0 &&
    paddedSize.height > 0 &&
    tick >= 0
  ) {
    LiuliTabsLensEffect.create(
      widthPx = paddedSize.width.toFloat(),
      heightPx = paddedSize.height.toFloat(),
      lensCenterX = padXPx + knobCenterX,
      lensCenterY = padTopPx + knobCenterY,
      lensHalfWidth = curHalfW,
      lensHalfHeight = curHalfH,
      lensRadius = min(curHalfW, curHalfH),
      pressProgress = pc,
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

  val trackColor = lerp(colors.trackInactive, activeColor, pos.coerceIn(0f, 1f))
  val pillShape = ContinuousRoundedCornerShape.Capsule

  val switchControl: @Composable () -> Unit = {
    Layout(
      modifier = Modifier
        .size(width = size.trackWidth, height = size.trackHeight)
        .alpha(if (enabled) 1f else 0.40f)
        .semantics {
          role = Role.Switch
          toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
          if (!label.isNullOrEmpty()) contentDescription = label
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
              .size(width = size.trackWidth, height = size.trackHeight)
              .pointerInput(enabled) {
                if (!enabled) return@pointerInput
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
                    sim.updateDrag(startFrac + dx / travelPx)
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
            // Capsule track
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(trackColor, pillShape),
            )

            // Resting crisp white knob pill (yields to AGSL magnifying lens while open)
            if (agslLens == null) {
              val knobLeft = (knobCenterX - curHalfW).roundToInt()
              val knobTop = (knobCenterY - curHalfH).roundToInt()
              Box(
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .offset { IntOffset(x = knobLeft, y = knobTop) }
                  .size(
                    width = with(density) { (curHalfW * 2f).toDp() },
                    height = with(density) { (curHalfH * 2f).toDp() },
                  )
                  .shadow(
                    elevation = if (pc > 0.1f) 6.dp else 3.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.28f),
                  )
                  .background(Color.White, pillShape)
                  .border(
                    width = 0.6.dp,
                    color = Color.Black.copy(alpha = 0.08f),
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

  if (label.isNullOrEmpty() && description.isNullOrEmpty()) {
    Box(modifier = modifier) {
      switchControl()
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
          enabled = enabled,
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
      switchControl()
    } else {
      switchControl()
      labelBlock()
    }
  }
}

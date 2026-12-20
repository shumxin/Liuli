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
import androidx.compose.ui.draw.clip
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

  val posSpring = remember { LiuliDampedSpring(value = if (checked) 1f else 0f) }
  val pressSpring = remember { LiuliDampedSpring(value = 0f) }
  var isPressed by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableStateOf<Float?>(null) }
  var simTrigger by remember { mutableIntStateOf(0) }
  var frameTick by remember { mutableIntStateOf(0) }

  fun wakeSim() {
    simTrigger++
  }

  LaunchedEffect(checked, a11y.reduceMotion) {
    val target = if (checked) 1f else 0f
    if (a11y.reduceMotion) {
      posSpring.snapTo(target)
      pressSpring.snapTo(0f)
      frameTick++
    } else if (abs(posSpring.value - target) > 1e-3f) {
      wakeSim()
    }
  }

  LaunchedEffect(simTrigger, isPressed, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      posSpring.snapTo(dragFraction ?: if (currentChecked) 1f else 0f)
      pressSpring.snapTo(if (isPressed) 1f else 0f)
      frameTick++
      return@LaunchedEffect
    }

    var lastNanos = 0L
    while (true) {
      val keepGoing = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now

        val curDrag = dragFraction
        val target = curDrag ?: if (currentChecked) 1f else 0f
        val travelling = curDrag == null && abs(posSpring.value - target) > 0.08f
        val mPos = posSpring.step(
          target = target,
          params = if (curDrag != null) LiuliEngineSprings.Drag else flipSpring,
          dtSeconds = dt,
        )
        val mPress = pressSpring.step(
          target = if (isPressed || travelling) 1f else 0f,
          params = LiuliEngineSprings.Press,
          dtSeconds = dt,
        )

        frameTick++
        isPressed || mPos || mPress
      }
      if (!keepGoing) break
    }
  }

  val tick = frameTick
  val trackWPx = with(density) { size.trackWidth.toPx() }
  val trackHPx = with(density) { size.trackHeight.toPx() }
  val knobWPx = with(density) { size.knobWidth.toPx() }
  val knobHPx = with(density) { size.knobHeight.toPx() }
  val padPx = with(density) { size.pad.toPx() }
  val travelPx = (trackWPx - knobWPx - padPx * 2f).coerceAtLeast(1f)

  val pos = posSpring.value.coerceIn(-0.08f, 1.08f)
  val pc = pressSpring.value.coerceIn(0f, 1f)
  val pRaw = pressSpring.value.coerceIn(-0.10f, 1.12f)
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
    pc > 0.02f &&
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
              if (agslLens != null) {
                renderEffect = agslLens
              }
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
                  val startFrac = if (currentChecked) 1f else 0f
                  val trail = ArrayDeque<Pair<Float, Long>>()
                  trail.addLast(down.position.x to down.uptimeMillis)
                  val touchSlop = with(density) { 3.dp.toPx() }
                  var moved = false
                  var released = false

                  isPressed = true
                  wakeSim()

                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                      released = true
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
                    while (trail.size > 2 && nowMs - trail.first().second > 80L) {
                      trail.removeFirst()
                    }
                    dragFraction = (startFrac + dx / travelPx).coerceIn(0f, 1f)
                    wakeSim()
                  }

                  val finalDrag = dragFraction ?: startFrac
                  dragFraction = null
                  isPressed = false

                  if (released) {
                    val vel = if (trail.size >= 2) {
                      val dtMs = (trail.last().second - trail.first().second).coerceAtLeast(1L)
                      (trail.last().first - trail.first().first) / dtMs.toFloat()
                    } else {
                      0f
                    }
                    val next = resolveSwitchReleaseState(
                      currentChecked = currentChecked,
                      moved = moved,
                      dragFraction = finalDrag,
                      velocityPxPerMs = vel,
                    )
                    if (next != currentChecked) {
                      currentOnCheckedChange(next)
                    }
                  }
                  wakeSim()
                }
              },
          ) {
            // Capsule track
            Box(
              modifier = Modifier
                .fillMaxSize()
                .clip(pillShape)
                .background(trackColor),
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
                  .clip(pillShape)
                  .background(Color.White)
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

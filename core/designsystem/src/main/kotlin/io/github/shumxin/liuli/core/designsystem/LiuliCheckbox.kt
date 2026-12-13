package io.github.shumxin.liuli.core.designsystem

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
import io.github.shumxin.liuli.core.optics.LiuliTabsLensEffect
import kotlin.math.abs

/**
 * Checkbox box sizes aligned with Liquid Glass Checkbox (`sm`: 18dp, `md`: 22dp, `lg`: 28dp).
 */
enum class LiuliCheckboxSize(val boxSize: Dp) {
  Sm(18.dp),
  Md(22.dp),
  Lg(28.dp),
}

enum class LiuliCheckboxShape {
  Rounded,
  Circle;

  fun cornerRadiusPx(boxPx: Float): Float = when (this) {
    Rounded -> boxPx * 0.30f
    Circle -> boxPx * 0.50f
  }
}

internal const val CHECKBOX_CAP_OVERHANG = 1.20f
internal const val CHECKBOX_REST_BEND = 0.55f
internal const val CHECKBOX_DEFAULT_SWELL = 1.18f
private val CheckboxFillSpring = LiuliSpringParams(omega = 18f, zeta = 1.0f)

/**
 * Liquid Glass Checkbox (`https://liquidglass.onemorethink.dev/docs/checkbox`).
 *
 * A recessed box and animated checkmark stroke sit beneath an always-on overhanging clear Liquid
 * Glass cap (`1.2×` overhang, `0.55` resting bend) that swells (`1.18×`) under the finger while
 * pressed. Supports `Rounded` (`0.30×` corner) and `Circle` shapes plus optional label & description.
 */
@Composable
fun LiuliCheckbox(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  accentColor: Color = Color(0xFF3291FF),
  shape: LiuliCheckboxShape = LiuliCheckboxShape.Rounded,
  size: LiuliCheckboxSize = LiuliCheckboxSize.Md,
  label: String? = null,
  description: String? = null,
  swell: Float = CHECKBOX_DEFAULT_SWELL,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val clampedSwell = swell.coerceIn(1.0f, 1.40f)

  val currentChecked by rememberUpdatedState(checked)
  val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)

  val fillSpring = remember { LiuliDampedSpring(value = if (checked) 1f else 0f) }
  val pressSpring = remember { LiuliDampedSpring(value = 0f) }
  var isPressed by remember { mutableStateOf(false) }
  var simTrigger by remember { mutableIntStateOf(0) }
  var frameTick by remember { mutableIntStateOf(0) }

  fun wakeSim() {
    simTrigger++
  }

  LaunchedEffect(checked, a11y.reduceMotion) {
    val target = if (checked) 1f else 0f
    if (a11y.reduceMotion) {
      fillSpring.snapTo(target)
      pressSpring.snapTo(0f)
      frameTick++
    } else if (abs(fillSpring.value - target) > 1e-3f) {
      wakeSim()
    }
  }

  LaunchedEffect(simTrigger, isPressed, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      fillSpring.snapTo(if (currentChecked) 1f else 0f)
      pressSpring.snapTo(if (isPressed) 1f else 0f)
      frameTick++
      return@LaunchedEffect
    }

    var lastNanos = 0L
    while (true) {
      val keepGoing = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now

        val mFill = fillSpring.step(if (currentChecked) 1f else 0f, CheckboxFillSpring, dt)
        val mPress = pressSpring.step(if (isPressed) 1f else 0f, LiuliEngineSprings.Press, dt)
        frameTick++
        isPressed || mFill || mPress
      }
      if (!keepGoing) break
    }
  }

  val tick = frameTick
  val boxPx = with(density) { size.boxSize.toPx() }
  val fillProgress = fillSpring.value.coerceIn(0f, 1f)
  val pc = pressSpring.value.coerceIn(0f, 1f)
  val pRaw = pressSpring.value.coerceIn(-0.08f, 1.12f)

  val capScale = CHECKBOX_CAP_OVERHANG * (1f + (clampedSwell - 1f) * pRaw)
  val capHalf = (boxPx * 0.5f) * capScale
  val capRadius = shape.cornerRadiusPx(boxPx) * capScale
  // Checkbox cap is ALWAYS 100% clear crystal glass (`frost = 0` in Checkbox.tsx) with a sculpted
  // resting rim bend that refracts the box & checkmark tip along the curved glass lip (`0.72 -> 1.0`).
  val bendScale = 0.72f + 0.28f * pc

  val padXDp = (size.boxSize * 0.55f).coerceAtLeast(12.dp)
  val padTopDp = (size.boxSize * 0.55f).coerceAtLeast(12.dp)
  val padBottomDp = (size.boxSize * 0.78f).coerceAtLeast(16.dp)
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  var paddedSize by remember { mutableStateOf(IntSize.Zero) }
  val agslCap = if (
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    paddedSize.width > 0 &&
    paddedSize.height > 0 &&
    tick >= 0
  ) {
    LiuliTabsLensEffect.create(
      widthPx = paddedSize.width.toFloat(),
      heightPx = paddedSize.height.toFloat(),
      lensCenterX = padXPx + boxPx * 0.5f,
      lensCenterY = padTopPx + boxPx * 0.5f,
      lensHalfWidth = capHalf,
      lensHalfHeight = capHalf,
      lensRadius = capRadius,
      pressProgress = 1f,
      strength = 1f,
      highlightColor = Color.White,
      isDark = colors.isDark,
      landingGlow = 0f,
      magnify = 0f,
      transparentLens = true,
      bendScale = bendScale,
    )
  } else {
    null
  }

  val wellColor = if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)
  val checkPath = remember { Path() }
  val drawnPath = remember { Path() }
  val pathMeasure = remember { PathMeasure() }

  val checkboxControl: @Composable () -> Unit = {
    Layout(
      modifier = Modifier
        .size(size.boxSize)
        .semantics {
          role = Role.Checkbox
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
              alpha = if (enabled) 1f else 0.40f
              if (agslCap != null) {
                renderEffect = agslCap
              }
            }
            .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
        ) {
          Canvas(
            modifier = Modifier
              .size(size.boxSize)
              .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                  isPressed = true
                  wakeSim()
                  var releasedInside = false
                  while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                      releasedInside = !change.isConsumed
                      break
                    }
                    if (change.isConsumed) break
                  }
                  isPressed = false
                  if (releasedInside) {
                    currentOnCheckedChange(!currentChecked)
                  }
                  wakeSim()
                }
              },
          ) {
            val b = this.size.minDimension
            val r = shape.cornerRadiusPx(b)
            val corner = CornerRadius(r, r)

            // 1. Recessed well underneath the glass cap
            drawRoundRect(
              color = wellColor,
              topLeft = Offset.Zero,
              size = Size(b, b),
              cornerRadius = corner,
            )

            // 2. Accent fill + animated self-drawing checkmark stroke
            if (fillProgress > 0.01f) {
              drawRoundRect(
                color = accentColor.copy(alpha = fillProgress),
                topLeft = Offset.Zero,
                size = Size(b, b),
                cornerRadius = corner,
              )

              if (fillProgress > 0.02f) {
                val cx = b * 0.5f
                val cy = b * 0.5f
                checkPath.reset()
                checkPath.moveTo(cx - 0.27f * b, cy + 0.02f * b)
                checkPath.lineTo(cx - 0.08f * b, cy + 0.20f * b)
                checkPath.lineTo(cx + 0.29f * b, cy - 0.20f * b)

                drawnPath.reset()
                pathMeasure.setPath(checkPath, forceClosed = false)
                pathMeasure.getSegment(0f, pathMeasure.length * fillProgress, drawnPath, startWithMoveTo = true)
                drawPath(
                  path = drawnPath,
                  color = Color.White.copy(alpha = fillProgress),
                  style = Stroke(
                    width = b * 0.135f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                  ),
                )
              }
            }

            // Pre-API 33 glass cap rim fallback
            if (agslCap == null) {
              drawRoundRect(
                brush = Brush.linearGradient(
                  colors = listOf(
                    Color.White.copy(alpha = 0.72f),
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.48f),
                  ),
                ),
                topLeft = Offset.Zero,
                size = Size(b, b),
                cornerRadius = corner,
                style = Stroke(width = 1.4f),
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
      checkboxControl()
    }
    return
  }

  Row(
    modifier = modifier.clickable(
      interactionSource = remember { MutableInteractionSource() },
      indication = null,
      enabled = enabled,
      onClick = { onCheckedChange(!checked) },
    ),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    checkboxControl()
    Column(
      modifier = Modifier
        .defaultMinSize(minHeight = size.boxSize)
        .alpha(if (enabled) 1f else 0.45f),
      verticalArrangement = Arrangement.Center,
    ) {
      if (!label.isNullOrEmpty()) {
        BasicText(
          text = label,
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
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
}

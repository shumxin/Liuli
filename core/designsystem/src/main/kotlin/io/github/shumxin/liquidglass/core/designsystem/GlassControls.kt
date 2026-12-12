package io.github.shumxin.liquidglass.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.GlassBackdropState
import io.github.shumxin.liquidglass.core.model.GlassRimStyle
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.core.motion.GlassSprings
import io.github.shumxin.liquidglass.core.optics.syntheticControlGlassLens
import kotlin.math.roundToInt

/**
 * Liquid Glass Toggle Switch with a **zero-backdrop synthetic pre-refraction lens thumb**.
 *
 * When pressed or dragged, the thumb lifts (`scale 1.0 -> 1.18`), fades its opaque cap, and
 * analytically refracts + disperses its underlying track & active emerald fill in 1 AGSL pass
 * with zero offscreen `GraphicsLayer` cost.
 */
@Composable
fun GlassSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  activeColor: Color = LiquidGlassTheme.colors.accentEmerald,
) {
  val colors = LiquidGlassTheme.colors
  val a11y = LiquidGlassTheme.accessibility
  val trackW = 58.dp
  val trackH = 32.dp
  val thumbW = 34.dp
  val thumbH = 26.dp
  val thumbPad = 3.dp

  var dragging by remember { mutableStateOf(false) }
  var dragPos by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

  val progress by animateFloatAsState(
    targetValue = if (dragging) dragPos else if (checked) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) snap() else GlassSprings.TabLensRest,
    label = "switchPos",
  )
  val lift by animateFloatAsState(
    targetValue = if (dragging) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) snap() else GlassSprings.Lift,
    label = "switchLift",
  )

  val density = LocalDensity.current
  val trackWPx = with(density) { trackW.toPx() }
  val trackHPx = with(density) { trackH.toPx() }
  val thumbWPx = with(density) { thumbW.toPx() }
  val thumbHPx = with(density) { thumbH.toPx() }
  val padPx = with(density) { thumbPad.toPx() }
  val travelPx = (trackWPx - thumbWPx - padPx * 2f).coerceAtLeast(1f)

  val currentTrackColor = lerp(colors.trackInactive, activeColor, progress.coerceIn(0f, 1f))
  val thumbLeftPx = padPx + travelPx * progress

  Box(
    modifier = modifier
      .size(width = trackW, height = trackH)
      .pointerInput(enabled, checked) {
        if (!enabled) return@pointerInput
        detectTapGestures(
          onPress = {
            dragging = true
            dragPos = if (checked) 1f else 0f
            val released = tryAwaitRelease()
            dragging = false
            if (released) onCheckedChange(!checked)
          },
        )
      }
      .pointerInput(enabled, checked) {
        if (!enabled) return@pointerInput
        detectHorizontalDragGestures(
          onDragStart = {
            dragging = true
            dragPos = if (checked) 1f else 0f
          },
          onDragEnd = {
            val next = dragPos >= 0.5f
            dragging = false
            if (next != checked) onCheckedChange(next)
          },
          onDragCancel = {
            dragging = false
          },
          onHorizontalDrag = { _, dragAmount ->
            dragPos = (dragPos + dragAmount / travelPx).coerceIn(0f, 1f)
          },
        )
      },
    contentAlignment = Alignment.CenterStart,
  ) {
    // Track pill
    Box(
      modifier = Modifier
        .fillMaxSize()
        .clip(LiquidGlassTheme.shapes.capsule)
        .background(currentTrackColor),
    )

    // Lifted refractive glass thumb (zero backdrop recording!)
    val liftScale = if (a11y.reduceMotion) 1f else 1f + lift * 0.18f
    Box(
      modifier = Modifier
        .offset { IntOffset(x = thumbLeftPx.roundToInt(), y = 0) }
        .size(width = thumbW, height = thumbH)
        .graphicsLayer {
          scaleX = liftScale
          scaleY = liftScale
        }
        .syntheticControlGlassLens(
          cornerRadiusPx = { thumbHPx * 0.5f },
          liftProgress = { lift },
          isDark = colors.isDark,
          trackRectPx = { thumbSize ->
            val trackCxInThumb = (trackWPx * 0.5f) - thumbLeftPx
            floatArrayOf(trackCxInThumb, thumbSize.height * 0.5f, trackWPx * 0.5f, trackHPx * 0.5f)
          },
          fillRectPx = { thumbSize ->
            val activeW = trackWPx * progress.coerceIn(0f, 1f)
            val fillCxInThumb = (activeW * 0.5f) - thumbLeftPx
            floatArrayOf(fillCxInThumb, thumbSize.height * 0.5f, activeW * 0.5f, trackHPx * 0.5f)
          },
          trackColor = colors.trackInactive,
          fillColor = activeColor,
          baseSurfaceColor = colors.surfaceBase,
          thumbFaceColor = Color.White,
        ),
    )
  }
}

/**
 * Liquid Glass Slider with lifted zero-backdrop synthetic refractive thumb.
 */
@Composable
fun GlassSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  enabled: Boolean = true,
  activeColor: Color = LiquidGlassTheme.colors.accentBlue,
) {
  val colors = LiquidGlassTheme.colors
  val a11y = LiquidGlassTheme.accessibility
  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
  val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

  var dragging by remember { mutableStateOf(false) }
  val lift by animateFloatAsState(
    targetValue = if (dragging) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) snap() else GlassSprings.Lift,
    label = "sliderLift",
  )

  val thumbW = 36.dp
  val thumbH = 24.dp
  val trackH = 7.dp

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(40.dp)
      .pointerInput(enabled, valueRange) {
        if (!enabled) return@pointerInput
        detectTapGestures { offset ->
          val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          onValueChange(valueRange.start + frac * span)
        }
      }
      .pointerInput(enabled, valueRange) {
        if (!enabled) return@pointerInput
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            dragging = true
            val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            onValueChange(valueRange.start + frac * span)
          },
          onDragEnd = { dragging = false },
          onDragCancel = { dragging = false },
          onHorizontalDrag = { change, _ ->
            val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            onValueChange(valueRange.start + frac * span)
          },
        )
      },
    contentAlignment = Alignment.CenterStart,
  ) {
    val density = LocalDensity.current
    val totalWPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
    val thumbWPx = with(density) { thumbW.toPx() }
    val thumbHPx = with(density) { thumbH.toPx() }
    val trackHPx = with(density) { trackH.toPx() }
    val travelPx = (totalWPx - thumbWPx).coerceAtLeast(1f)
    val thumbLeftPx = travelPx * fraction
    val activeWPx = thumbLeftPx + thumbWPx * 0.5f

    // Background track
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(trackH)
        .clip(LiquidGlassTheme.shapes.capsule)
        .background(colors.trackInactive),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(fraction.coerceIn(0.001f, 1f))
          .fillMaxHeight()
          .background(activeColor),
      )
    }

    // Lifted refractive glass slider thumb
    val liftScale = if (a11y.reduceMotion) 1f else 1f + lift * 0.22f
    Box(
      modifier = Modifier
        .offset { IntOffset(x = thumbLeftPx.roundToInt(), y = 0) }
        .size(width = thumbW, height = thumbH)
        .graphicsLayer {
          scaleX = liftScale
          scaleY = liftScale
        }
        .syntheticControlGlassLens(
          cornerRadiusPx = { thumbHPx * 0.5f },
          liftProgress = { lift },
          isDark = colors.isDark,
          trackRectPx = { thumbSize ->
            floatArrayOf(
              (totalWPx * 0.5f) - thumbLeftPx,
              thumbSize.height * 0.5f,
              totalWPx * 0.5f,
              trackHPx * 0.5f,
            )
          },
          fillRectPx = { thumbSize ->
            floatArrayOf(
              (activeWPx * 0.5f) - thumbLeftPx,
              thumbSize.height * 0.5f,
              activeWPx * 0.5f,
              trackHPx * 0.5f,
            )
          },
          trackColor = colors.trackInactive,
          fillColor = activeColor,
          baseSurfaceColor = colors.surfaceBase,
          thumbFaceColor = Color.White,
        ),
    )
  }
}

/**
 * Liquid Glass Segmented Control with sliding spring selection pill.
 */
@Composable
fun GlassSegmentedControl(
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  backdrop: GlassBackdropState? = null,
) {
  if (options.isEmpty()) return
  val colors = LiquidGlassTheme.colors
  val a11y = LiquidGlassTheme.accessibility

  val animatedIndex by animateFloatAsState(
    targetValue = selectedIndex.coerceIn(0, options.lastIndex).toFloat(),
    animationSpec = if (a11y.reduceMotion) snap() else GlassSprings.TabLensRest,
    label = "segmentIndex",
  )

  GlassSurface(
    modifier = modifier
      .fillMaxWidth()
      .height(40.dp),
    shape = LiquidGlassTheme.shapes.capsule,
    style = GlassStyle.Control.copy(
      rimStyle = GlassRimStyle.Field,
      shadowElevation = 6.dp,
    ),
    backdrop = backdrop,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(3.dp),
    ) {
      val density = LocalDensity.current
      val segW = maxWidth / options.size
      val segWPx = with(density) { segW.toPx() }
      val thumbBg = if (colors.isDark) {
        Color.White.copy(alpha = 0.20f)
      } else {
        Color.White.copy(alpha = 0.82f)
      }

      Box(
        modifier = Modifier
          .offset { IntOffset(x = (animatedIndex * segWPx).roundToInt(), y = 0) }
          .size(width = segW, height = maxHeight)
          .clip(LiquidGlassTheme.shapes.capsule)
          .background(thumbBg),
      )

      Row(modifier = Modifier.fillMaxSize()) {
        options.forEachIndexed { index, title ->
          val active = index == selectedIndex
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = { onSelect(index) },
              ),
            contentAlignment = Alignment.Center,
          ) {
            BasicText(
              text = title,
              style = TextStyle(
                color = if (active) colors.inkPrimary else colors.inkSecondary,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                shadow = glassTextShadow(),
              ),
            )
          }
        }
      }
    }
  }
}

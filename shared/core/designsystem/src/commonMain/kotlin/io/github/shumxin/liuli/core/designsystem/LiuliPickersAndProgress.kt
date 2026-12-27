@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Standard linear track thickness tokens matching iOS 26 Liquid Glass `ProgressView`.
 */
enum class LiuliProgressSize(val trackHeight: Dp) {
  /** Native Apple 4dp linear progress track (default). */
  Sm(4.dp),
  /** Medium 6dp track for prominent cards and media scrubbers. */
  Md(6.dp),
  /** Large 8dp track for hero gauges. */
  Lg(8.dp),
}

/**
 * Visual style for [LiuliSpinner].
 */
enum class LiuliSpinnerStyle {
  /** Classic Apple 12-petal radial activity indicator with smooth per-petal alpha decay. */
  Activity,
  /** Minimal monochrome 270° round-cap arc matching [LiuliActionButton] and [LiuliToaster]. */
  Arc,
}

/**
 * Pure optical & math helpers for [LiuliProgressBar] and [LiuliSpinner] (unit-testable).
 */
object LiuliProgressDefaults {
  const val ActivityPetalCount: Int = 12
  const val MinPetalAlpha: Float = 0.16f
  const val MaxPetalAlpha: Float = 0.96f

  /** Vibrancy-calibrated recessed progress track color. */
  fun resolveTrackColor(isDark: Boolean): Color =
    if (isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f)

  /**
   * Computes the normalized `(start, end)` interval within `0f..1f` for the smooth indeterminate
   * shuttle capsule at cycle phase [phase] (`0f..1f`).
   */
  fun indeterminateSpan(phase: Float): Pair<Float, Float> {
    val p = ((phase % 1f) + 1f) % 1f
    val head = easeInOutCubic((p * 1.25f).coerceIn(0f, 1f))
    val tail = easeInOutCubic(((p - 0.25f) / 0.75f).coerceIn(0f, 1f))
    val start = tail.coerceIn(0f, 1f)
    val end = maxOf(head, start + 0.08f).coerceIn(0f, 1f)
    return start to end
  }

  /**
   * Computes smooth per-petal opacity (`0.16f..0.96f`) for petal [petalIndex] in a radial
   * [petalCount]-petal activity indicator at normalized rotation [phase] (`0f..1f`).
   */
  fun activityPetalAlpha(
    petalIndex: Int,
    phase: Float,
    petalCount: Int = ActivityPetalCount,
  ): Float {
    if (petalCount <= 0) return MaxPetalAlpha
    val normPhase = ((phase % 1f) + 1f) % 1f
    val headPos = normPhase * petalCount
    var lag = (headPos - petalIndex) % petalCount
    if (lag < 0f) lag += petalCount
    val decay = (1f - lag / petalCount).coerceIn(0f, 1f)
    val curved = decay * decay
    return MinPetalAlpha + (MaxPetalAlpha - MinPetalAlpha) * curved
  }

  private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f
}

/**
 * Snapping vertical wheel picker framed by a real refractive Liquid Glass selection lens and
 * smooth 3D cylindrical drum falloff for off-center rows.
 */
@Composable
fun LiuliWheelPicker(
  items: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  visibleCount: Int = 5,
  itemHeight: Dp = 38.dp,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  backdrop: LiuliBackdropState? = null,
) {
  if (items.isEmpty()) return
  val colors = LiuliTheme.colors
  val clampedInitial = selectedIndex.coerceIn(0, items.lastIndex)
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = clampedInitial)
  val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
  val halfCount = visibleCount / 2

  val centeredIndex by remember(listState, items.size) {
    derivedStateOf {
      val layout = listState.layoutInfo
      val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
      layout.visibleItemsInfo
        .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
        ?.index
        ?.coerceIn(0, items.lastIndex)
        ?: clampedInitial
    }
  }

  LaunchedEffect(centeredIndex) {
    if (centeredIndex != selectedIndex) {
      onSelect(centeredIndex)
    }
  }

  val totalHeight = itemHeight * visibleCount
  val lensStyle = resolveLiuliButtonStyle(
    material = material,
    tint = if (colors.isDark) 0.34f else 0.48f,
    containerColor = if (material == LiuliButtonMaterial.Tinted) {
      if (colors.isDark) Color(0xFF1F2229) else Color.White
    } else {
      Color.Unspecified
    },
    borderColor = if (material == LiuliButtonMaterial.Tinted && !colors.isDark) {
      Color.Black.copy(alpha = 0.08f)
    } else {
      Color.Unspecified
    },
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(totalHeight),
    contentAlignment = Alignment.Center,
  ) {
    // Central Liquid Glass selection lens
    LiuliSurface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp)
        .height(itemHeight),
      shape = LiuliTheme.shapes.capsule,
      style = lensStyle,
      backdrop = backdrop,
      contentAlignment = Alignment.Center,
    ) {}

    LazyColumn(
      state = listState,
      flingBehavior = flingBehavior,
      contentPadding = PaddingValues(vertical = itemHeight * halfCount),
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      itemsIndexed(items = items) { index, label ->
        val signedDist = index - centeredIndex
        val dist = abs(signedDist)
        val scale = (1f - dist * 0.085f).coerceAtLeast(0.78f)
        val alpha = when (dist) {
          0 -> 1f
          1 -> 0.56f
          2 -> 0.30f
          else -> 0.16f
        }
        val tiltX = (-signedDist * 18f).coerceIn(-46f, 46f)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(itemHeight)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              rotationX = tiltX
              cameraDistance = 14f * density
              this.alpha = alpha
            },
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = label,
            style = TextStyle(
              color = if (dist == 0) colors.inkPrimary else colors.inkSecondary,
              fontSize = 15.sp,
              fontWeight = if (dist == 0) FontWeight.SemiBold else FontWeight.Medium,
              fontFeatureSettings = "tnum",
            ),
          )
        }
      }
    }
  }
}

/**
 * Restrained Apple iOS 26 Liquid Glass linear progress indicator.
 *
 * Pass a determinate value (`0f..1f`) for smoothly spring-animated linear progress, or `null` for
 * a fluid indeterminate shuttle pill. Uses a vibrancy-calibrated recessed track with pure solid
 * semantic fill and a subtle vertical specular sheen — never a washed-out white gradient tail.
 */
@Composable
fun LiuliProgressBar(
  progress: Float?,
  modifier: Modifier = Modifier,
  height: Dp = LiuliProgressSize.Sm.trackHeight,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  trackColor: Color = Color.Unspecified,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val resolvedTrack = if (trackColor != Color.Unspecified) {
    trackColor
  } else {
    LiuliProgressDefaults.resolveTrackColor(colors.isDark)
  }

  val animatedProgressState = animateFloatAsState(
    targetValue = (progress ?: 0f).coerceIn(0f, 1f),
    animationSpec = if (a11y.reduceMotion) snap() else spring(dampingRatio = 1f, stiffness = 340f),
    label = "liuliProgressFill",
  )

  val indeterminatePhaseState = if (progress == null && !a11y.reduceMotion) {
    val transition = rememberInfiniteTransition(label = "liuliProgressIndeterminate")
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1350, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "indeterminatePhase",
    )
  } else {
    null
  }

  val sheenTop = Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.18f)
  val rimDark = Color.Black.copy(alpha = if (colors.isDark) 0.24f else 0.08f)
  val rimLight = Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.45f)
  val rimBrush = remember(rimDark, rimLight) {
    Brush.verticalGradient(colors = listOf(rimDark, rimLight))
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(height),
  ) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas
    val radius = h * 0.5f
    val corner = CornerRadius(radius, radius)

    // 1. Recessed vibrancy capsule track
    drawRoundRect(
      color = resolvedTrack,
      size = size,
      cornerRadius = corner,
    )
    // Subtle 0.5dp vertical inner depth stroke (darker top groove, lighter bottom lip)
    drawRoundRect(
      brush = rimBrush,
      size = size,
      cornerRadius = corner,
      style = Stroke(width = 0.5.dp.toPx()),
    )

    // 2. Pure solid fill + delicate vertical top specular sheen (crisp endpoint, zero white wash)
    val (startFrac, endFrac) = if (progress == null) {
      LiuliProgressDefaults.indeterminateSpan(indeterminatePhaseState?.value ?: 0.35f)
    } else {
      0f to animatedProgressState.value
    }
    val spanFrac = (endFrac - startFrac).coerceIn(0f, 1f)
    if (spanFrac > 0.002f) {
      val leftPx = w * startFrac
      val fillW = maxOf(w * spanFrac, h).coerceAtMost(w - leftPx)
      drawRoundRect(
        color = accentColor,
        topLeft = Offset(leftPx, 0f),
        size = Size(fillW, h),
        cornerRadius = corner,
      )
      clipRect(left = leftPx, top = 0f, right = leftPx + fillW, bottom = h * 0.52f) {
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(sheenTop, Color.Transparent),
            startY = 0f,
            endY = h * 0.55f,
          ),
          topLeft = Offset(leftPx, 0f),
          size = Size(fillW, h),
          cornerRadius = corner,
        )
      }
    }
  }
}

/**
 * Determinate circular progress ring (`0f..1f`) calibrated for toolbars, download beads, and
 * [LiuliProgressPill] leading slots.
 */
@Composable
fun LiuliCircularProgress(
  progress: Float,
  modifier: Modifier = Modifier,
  size: Dp = 22.dp,
  strokeWidth: Dp = 2.4.dp,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  trackColor: Color = Color.Unspecified,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val resolvedTrack = if (trackColor != Color.Unspecified) {
    trackColor
  } else {
    LiuliProgressDefaults.resolveTrackColor(colors.isDark)
  }
  val animated by animateFloatAsState(
    targetValue = progress.coerceIn(0f, 1f),
    animationSpec = if (a11y.reduceMotion) snap() else spring(dampingRatio = 1f, stiffness = 340f),
    label = "liuliCircularProgress",
  )

  Canvas(modifier = modifier.size(size)) {
    val strokePx = strokeWidth.toPx()
    val inset = strokePx * 0.5f
    val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
    val topLeft = Offset(inset, inset)

    drawArc(
      color = resolvedTrack,
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokePx),
    )
    if (animated > 0.002f) {
      drawArc(
        color = accentColor,
        startAngle = -90f,
        sweepAngle = 360f * animated,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )
    }
  }
}

/**
 * Monochrome Apple-calibrated activity indicator with optional floating Liquid Glass disc carrier.
 *
 * - [LiuliSpinnerStyle.Activity] (default): classic 12-petal radial capsule indicator with smooth
 *   alpha decay, crisp across both light/dark and colorful backdrops.
 * - [LiuliSpinnerStyle.Arc]: minimal monochrome `270°` round-cap arc rotating cleanly in local
 *   coordinates (aligned with [LiuliActionButton] and [LiuliToaster]).
 * - Set [inGlassDisc] `= true` to float the indicator inside a real refractive Liquid Glass bead
 *   over imagery, grids, or motion (iOS 26 floating refresh/loading bead pattern).
 */
@Composable
fun LiuliSpinner(
  modifier: Modifier = Modifier,
  size: Dp = 22.dp,
  strokeWidth: Dp = 2.2.dp,
  accentColor: Color = Color.Unspecified,
  style: LiuliSpinnerStyle = LiuliSpinnerStyle.Activity,
  inGlassDisc: Boolean = false,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  tint: Float = LiuliToolbarDefaults.DefaultClearTint,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val resolvedContainer = when {
    material == LiuliButtonMaterial.Clear -> Color.Unspecified
    colors.isDark -> Color(0xFF1F2229)
    else -> Color.White
  }
  val resolvedInk = if (accentColor != Color.Unspecified) {
    accentColor
  } else if (inGlassDisc) {
    LiuliToolbarDefaults.resolveInkColor(
      material = material,
      containerColor = resolvedContainer,
      isDark = colors.isDark,
    )
  } else {
    colors.inkPrimary
  }

  if (inGlassDisc) {
    val discSize = (size + 20.dp).coerceAtLeast(40.dp)
    val glassStyle = resolveLiuliButtonStyle(
      material = material,
      tint = tint,
      containerColor = resolvedContainer,
      borderColor = if (material == LiuliButtonMaterial.Tinted && resolvedContainer == Color.White && !colors.isDark) {
        Color.Black.copy(alpha = 0.10f)
      } else {
        Color.Unspecified
      },
    )
    LiuliSurface(
      modifier = modifier.size(discSize),
      shape = LiuliTheme.shapes.capsule,
      style = glassStyle,
      backdrop = backdrop,
      contentAlignment = Alignment.Center,
    ) {
      LiuliSpinnerGlyph(
        size = size,
        strokeWidth = strokeWidth,
        color = resolvedInk,
        style = style,
      )
    }
  } else {
    LiuliSpinnerGlyph(
      modifier = modifier,
      size = size,
      strokeWidth = strokeWidth,
      color = resolvedInk,
      style = style,
    )
  }
}

@Composable
private fun LiuliSpinnerGlyph(
  size: Dp,
  strokeWidth: Dp,
  color: Color,
  style: LiuliSpinnerStyle,
  modifier: Modifier = Modifier,
) {
  val a11y = LiuliTheme.accessibility
  val phaseState = if (a11y.reduceMotion) {
    null
  } else {
    val transition = rememberInfiniteTransition(label = "liuliSpinner")
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(
          durationMillis = if (style == LiuliSpinnerStyle.Activity) 960 else 820,
          easing = LinearEasing,
        ),
        repeatMode = RepeatMode.Restart,
      ),
      label = "spinnerPhase",
    )
  }
  val arcSweepBrush = remember(color) {
    Brush.sweepGradient(
      0.00f to Color.Transparent,
      0.05f to color.copy(alpha = 0.05f),
      0.55f to color.copy(alpha = 0.62f),
      0.80f to color,
      0.88f to color,
      0.96f to Color.Transparent,
      1.00f to Color.Transparent,
    )
  }

  Canvas(modifier = modifier.size(size)) {
    val phase = phaseState?.value ?: 0.15f
    val cx = this.size.width * 0.5f
    val cy = this.size.height * 0.5f
    val r = minOf(cx, cy)

    when (style) {
      LiuliSpinnerStyle.Activity -> {
        val count = LiuliProgressDefaults.ActivityPetalCount
        val petalStroke = maxOf(r * 0.19f, 1.65.dp.toPx())
        val innerR = r * 0.50f
        val outerR = r - petalStroke * 0.5f
        for (i in 0 until count) {
          val rad = (i * (360f / count) - 90f) * (PI / 180.0)
          val cosA = cos(rad).toFloat()
          val sinA = sin(rad).toFloat()
          val alpha = LiuliProgressDefaults.activityPetalAlpha(
            petalIndex = i,
            phase = phase,
            petalCount = count,
          )
          drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(cx + cosA * innerR, cy + sinA * innerR),
            end = Offset(cx + cosA * outerR, cy + sinA * outerR),
            strokeWidth = petalStroke,
            cap = StrokeCap.Round,
          )
        }
      }

      LiuliSpinnerStyle.Arc -> {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx * 0.5f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        val topLeft = Offset(inset, inset)
        // Ultra-faint monochrome ring track
        drawArc(
          color = color.copy(alpha = 0.12f),
          startAngle = 0f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokePx),
        )
        // Rotate the canvas itself so the monochrome alpha gradient smoothly follows the arc head;
        // keep 0°/360° strictly transparent so StrokeCap.Round never samples across the wrap seam.
        rotate(degrees = phase * 360f) {
          drawArc(
            brush = arcSweepBrush,
            startAngle = 18f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }
      }
    }
  }
}

/**
 * Floating Liquid Glass progress & status capsule (iOS 26 download / sync / render pill).
 *
 * Wraps a leading [LiuliCircularProgress] (determinate) or [LiuliSpinner] (indeterminate), a
 * leading title with trailing rolling percentage ([LiuliCounter]) or [statusText], and a crisp
 * `4dp` [LiuliProgressBar] inside one real refractive `Clear` or sculpted 3D `Tinted` glass body.
 */
@Composable
fun LiuliProgressPill(
  title: String,
  progress: Float?,
  modifier: Modifier = Modifier,
  statusText: String? = null,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  tint: Float = LiuliToolbarDefaults.DefaultClearTint,
  spinnerStyle: LiuliSpinnerStyle = LiuliSpinnerStyle.Activity,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val resolvedContainer = when {
    material == LiuliButtonMaterial.Clear -> Color.Unspecified
    colors.isDark -> Color(0xFF1F2229)
    else -> Color.White
  }
  val resolvedInk = LiuliToolbarDefaults.resolveInkColor(
    material = material,
    containerColor = resolvedContainer,
    isDark = colors.isDark,
  )
  val glassStyle = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = resolvedContainer,
    borderColor = if (material == LiuliButtonMaterial.Tinted && resolvedContainer == Color.White && !colors.isDark) {
      Color.Black.copy(alpha = 0.10f)
    } else {
      Color.Unspecified
    },
  )

  LiuliSurface(
    modifier = modifier.fillMaxWidth(),
    shape = ContinuousRoundedCornerShape(22.dp),
    style = glassStyle,
    backdrop = backdrop,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (progress != null) {
        LiuliCircularProgress(
          progress = progress,
          size = 22.dp,
          strokeWidth = 2.4.dp,
          accentColor = accentColor,
          trackColor = resolvedInk.copy(alpha = 0.14f),
        )
      } else {
        LiuliSpinner(
          size = 20.dp,
          accentColor = resolvedInk,
          style = spinnerStyle,
        )
      }

      Spacer(Modifier.width(12.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            style = TextStyle(
              color = resolvedInk,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          Spacer(Modifier.width(8.dp))
          if (statusText != null) {
            BasicText(
              text = statusText,
              maxLines = 1,
              style = TextStyle(
                color = resolvedInk.copy(alpha = 0.65f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
              ),
            )
          } else if (progress != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              LiuliCounter(
                value = (progress.coerceIn(0f, 1f) * 100f).toInt().toDouble(),
                maximumFractionDigits = 0,
                style = TextStyle(
                  color = resolvedInk.copy(alpha = 0.72f),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
              BasicText(
                text = "%",
                style = TextStyle(
                  color = resolvedInk.copy(alpha = 0.72f),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
          }
        }

        LiuliProgressBar(
          progress = progress,
          height = LiuliProgressSize.Sm.trackHeight,
          accentColor = accentColor,
          trackColor = resolvedInk.copy(alpha = 0.14f),
        )
      }
    }
  }
}

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropOffsetTracker
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.RetainLiuliBackdrop
import io.github.shumxin.liuli.core.backdrop.drawLiuliBackdropBuffer
import io.github.shumxin.liuli.core.optics.liuliBadgeGlassEffect
import io.github.shumxin.liuli.core.optics.liuliSupportsRealtimeShaders
import kotlin.math.min

internal const val BADGE_DEFAULT_SPEED = 0.4f
internal const val BADGE_DEFAULT_TINT = 0.82f
internal const val BADGE_BOOST_MULTIPLIER = 3.5f
internal const val BADGE_BOOST_ACCEL = 1.6f

internal fun stepBadgeFlowRate(
  currentRate: Float,
  boosted: Boolean,
  dtSeconds: Float,
): Float {
  val target = if (boosted) BADGE_BOOST_MULTIPLIER else 1f
  val factor = min(1f, dtSeconds.coerceIn(0f, 0.05f) * BADGE_BOOST_ACCEL)
  return currentRate + (target - currentRate) * factor
}

/**
 * Compact flowing Liquid Glass badge (`https://liquidglass.onemorethink.dev/docs/badge`).
 *
 * The label flows continuously horizontally beneath a curved glass capsule (`"New ▪ New ▪ …"`),
 * so the bezel physically refracts, magnifies (+10%), and chromatically disperses passing letters.
 * When a sibling [LiuliBackdropState] is present and [tint] < 1, underlying imagery/colors show
 * softly through the capsule.
 *
 * Defaults to `64.dp × 22.dp`; pass `Modifier.width(...)` for longer words (e.g. `96.dp`).
 * Respects `reduceMotion` by centering static text, and `reduceTransparency` by raising tint.
 */
@Composable
fun LiuliBadge(
  text: String,
  modifier: Modifier = Modifier,
  accentColor: Color = Color(0xFF3291FF),
  contentColor: Color = Color.Unspecified,
  dotColor: Color = Color.Unspecified,
  speed: Float = BADGE_DEFAULT_SPEED,
  tint: Float = BADGE_DEFAULT_TINT,
  boosted: Boolean = false,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()

  val resolvedBackdrop = backdrop ?: LocalLiuliBackdropState.current
  RetainLiuliBackdrop(resolvedBackdrop)

  val resolvedInk = when {
    contentColor != Color.Unspecified -> contentColor
    accentColor.luminance() > 0.62f -> Color(0xFF171717)
    else -> Color.White
  }
  val resolvedDot = if (dotColor != Color.Unspecified) dotColor else resolvedInk
  val resolvedTint = if (a11y.reduceTransparency) 0.96f else tint.coerceIn(0f, 1f)
  val isFlowing = !a11y.reduceMotion && speed > 0.001f

  val textStyle = remember(resolvedInk) {
    TextStyle(
      color = resolvedInk,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      letterSpacing = (-0.12).sp,
    )
  }
  val measuredText = remember(text, textStyle) {
    textMeasurer.measure(text = text, style = textStyle, maxLines = 1)
  }

  // Smooth continuous marquee phase (0..1 per repeat) + smooth 3.5x boost acceleration
  var phase by remember { mutableFloatStateOf(0f) }
  var rate by remember { mutableFloatStateOf(1f) }
  val isBoostedRef = remember { mutableStateOf(boosted) }
  isBoostedRef.value = boosted

  LaunchedEffect(isFlowing, speed) {
    if (!isFlowing) {
      phase = 0f
      rate = 1f
      return@LaunchedEffect
    }
    var lastNanos = 0L
    while (true) {
      withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now
        rate = stepBadgeFlowRate(rate, isBoostedRef.value, dt)
        phase = (phase + dt * speed * rate) % 1f
      }
    }
  }

  val padXDp = 14.dp
  val padTopDp = 10.dp
  val padBottomDp = 22.dp
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }
  val gapPx = with(density) { 12.dp.toPx() }
  val halfGapPx = gapPx * 0.5f
  val dotSizePx = with(density) { 4.dp.toPx() }

  var paddedSize by remember { mutableStateOf(IntSize.Zero) }
  var backdropOffsetRevision by remember { mutableIntStateOf(0) }
  val offsetTracker = remember {
    LiuliBackdropOffsetTracker { backdropOffsetRevision += 1 }
  }
  val activeBackdrop = if (resolvedTint < 0.99f) resolvedBackdrop else null
  SideEffect {
    offsetTracker.updateBackdrop(activeBackdrop)
  }
  DisposableEffect(offsetTracker) {
    onDispose {
      offsetTracker.detach()
    }
  }

  val badgeW = (paddedSize.width - padXPx * 2).coerceAtLeast(0).toFloat()
  val badgeH = (paddedSize.height - padTopPx - padBottomPx).coerceAtLeast(0).toFloat()
  val capsulePathCache = remember {
    object {
      val path = Path()
      var lastW = -1f
      var lastH = -1f
      fun obtain(w: Float, h: Float, r: Float): Path {
        if (lastW != w || lastH != h) {
          lastW = w
          lastH = h
          path.reset()
          path.addRoundRect(
            RoundRect(
              left = 0f,
              top = 0f,
              right = w,
              bottom = h,
              cornerRadius = CornerRadius(r, r),
            ),
          )
        }
        return path
      }
    }
  }

  // Outer Layout reports exact badge dimensions (default 64.dp x 22.dp, caller width overrides)
  // while providing visual bleed room for the floating drop shadow
  Layout(
    modifier = modifier
      .size(width = 64.dp, height = 22.dp)
      .semantics { contentDescription = text },
    content = {
      Box(
        modifier = Modifier
          .onSizeChanged { paddedSize = it }
          .liuliBadgeGlassEffect(
            enabled = liuliSupportsRealtimeShaders() && badgeW >= 2f && badgeH >= 2f,
            badgeCenterX = { padXPx + badgeW * 0.5f },
            badgeCenterY = { padTopPx + badgeH * 0.5f },
            badgeHalfWidth = { badgeW * 0.5f },
            badgeHalfHeight = { badgeH * 0.5f },
            isDark = colors.isDark,
          )
          .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
      ) {
        Canvas(
          modifier = Modifier
            .matchParentSize()
            .onGloballyPositioned { coords ->
              offsetTracker.onConsumerPositioned(coords)
            },
        ) {
          val w = size.width
          val h = size.height
          if (w < 2f || h < 2f) return@Canvas
          val r = min(w, h) * 0.5f
          val capsulePath = capsulePathCache.obtain(w, h, r)

          // 1. Underlying backdrop (when sibling LiuliBackdropState is available & tint < 1).
          // Read revision inside the Canvas draw scope so pure re-placements invalidate draw only.
          // Clipped to the capsule — arbitrary recorded content cannot be shape-drawn.
          backdropOffsetRevision
          val bd = activeBackdrop
          val coords = offsetTracker.consumerCoordinates
          val relativeOffset = if (
            bd != null &&
            !bd.isRecording &&
            bd.platformBuffer.hasContent &&
            coords != null
          ) {
            bd.offsetToConsumer(coords)
          } else {
            null
          }
          if (bd != null) {
            offsetTracker.recordDrawnOffset(relativeOffset)
          }
          val drawnBackdrop = bd != null && relativeOffset != null
          if (drawnBackdrop) {
            clipPath(capsulePath) {
              translate(left = -relativeOffset.x, top = -relativeOffset.y) {
                drawLiuliBackdropBuffer(bd.platformBuffer)
              }
            }
          }

          // 2. Flat base + badge tint wash — anti-aliased drawRoundRect, no stencil clip
          if (!drawnBackdrop && resolvedTint < 0.99f) {
            drawRoundRect(color = colors.surfaceBase, cornerRadius = CornerRadius(r, r))
          }
          drawRoundRect(
            color = accentColor.copy(alpha = resolvedTint),
            cornerRadius = CornerRadius(r, r),
          )

          // 3. Flowing marquee text + 4dp square dot separators (or centered static text).
          // Only the scrolling marquee needs the capsule clip; the static text fits centered.
          val textW = measuredText.size.width.toFloat()
          val textH = measuredText.size.height.toFloat()
          val textTop = (h - textH) * 0.5f
          if (!isFlowing) {
            drawText(
              textLayoutResult = measuredText,
              topLeft = Offset((w - textW) * 0.5f, textTop),
            )
          } else {
            clipPath(capsulePath) {
              val repeatW = (textW + gapPx).coerceAtLeast(16f)
              var x = -(phase * repeatW) - repeatW
              while (x < w + repeatW) {
                drawText(
                  textLayoutResult = measuredText,
                  topLeft = Offset(x + halfGapPx, textTop),
                )
                drawRect(
                  color = resolvedDot,
                  topLeft = Offset(x - dotSizePx * 0.5f, (h - dotSizePx) * 0.5f),
                  size = Size(dotSizePx, dotSizePx),
                )
                x += repeatW
              }
            }
          }

          // Pre-API 33 glass rim highlight fallback (inset by half stroke so it stays strictly inside the capsule)
          if (!liuliSupportsRealtimeShaders()) {
            val strokeWidth = 1.25f
            val halfStroke = strokeWidth * 0.5f
            val insetR = (r - halfStroke).coerceAtLeast(0f)
            drawRoundRect(
              brush = Brush.linearGradient(
                colors = listOf(
                  Color.White.copy(alpha = 0.65f),
                  Color.White.copy(alpha = 0.14f),
                  Color.White.copy(alpha = 0.42f),
                ),
                start = Offset.Zero,
                end = Offset(w, h),
              ),
              topLeft = Offset(halfStroke, halfStroke),
              size = Size((w - strokeWidth).coerceAtLeast(0f), (h - strokeWidth).coerceAtLeast(0f)),
              cornerRadius = CornerRadius(insetR, insetR),
              style = Stroke(width = strokeWidth),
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

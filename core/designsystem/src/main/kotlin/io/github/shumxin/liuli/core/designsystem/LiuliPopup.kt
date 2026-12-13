package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.LiuliOpticsSpec
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliIsDark
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode
import kotlin.math.sin

/**
 * Opening choreography modes matching Liquid Glass `GlassPopup`.
 */
enum class LiuliPopupOpening {
  /** Select / neck-style DropdownMenu: swells out of the trigger across a 12dp gap with a liquid neck. */
  Stretch,
  /** Popover / over-trigger DropdownMenu: unfolds directly over/from its trigger. */
  Morph,
  /** Full Menu: grows out from an anchor side (`Top / Bottom / Start / End`). */
  Grow,
}

private val PopupOpenEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PopupCloseEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/**
 * Pure style resolver for popup panels aligned with `glass-popup.tsx` `SURFACE_CARD`:
 * `62%` crisp frosted white on Light / `64%` obsidian `#0B0D12` on Dark, `10dp` blur,
 * `1.5×` saturation, radial edge bend, and hairline rim.
 */
internal fun resolveLiuliPopupCardStyle(
  isDark: Boolean,
  reduceTransparency: Boolean = false,
): LiuliStyle {
  val tintAlpha = when {
    reduceTransparency -> 0.96f
    isDark -> 0.64f
    else -> 0.62f
  }
  val baseRgb = if (isDark) Color(0xFF0B0D12) else Color.White
  val borderCol = if (isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)
  return LiuliStyle(
    variant = LiuliVariant.Regular,
    tintColor = baseRgb.copy(alpha = tintAlpha),
    separatesTint = false,
    rimStyle = LiuliRimStyle.None,
    optics = LiuliOpticsSpec(
      blurRadius = 10.dp,
      refractionBand = 16.dp,
      refractionStrength = 1.0f,
      cornerExponent = 12f,
      dispersion = 0f,
      saturation = 1.5f,
      rimIntensity = 0f,
      fresnelIntensity = 0f,
      mirrorStrength = 0f,
      causticStrength = 0f,
      innerShade = 0f,
      topReflectionStrength = 0f,
      radialBend = true,
      magnify = 0f,
      vastAreaThresholdPx = 1_200_000f,
    ),
    shadowElevation = 20.dp,
    interactive = false,
    isTintedMaterial = false,
    borderColor = borderCol,
    borderWidth = 0.6.dp,
  )
}

/**
 * Computes the liquid neck tension (`0..1`) peaking mid-stretch while the popup pulls away from
 * its trigger and snapping back to `0` once the bridge breaks around `progress ≈ 0.72`.
 */
internal fun resolvePopupNeckTension(openProgress: Float): Float {
  val p = openProgress.coerceIn(0f, 1f)
  if (p <= 0.04f || p >= 0.74f) return 0f
  val u = ((p - 0.04f) / 0.70f).coerceIn(0f, 1f)
  return sin(u * Math.PI).toFloat().coerceIn(0f, 1f)
}

/**
 * Shared animated cross-window Liquid Glass popup surface powering [LiuliSelect],
 * [LiuliDropdownMenu], [LiuliPopover], and [LiuliMenu].
 *
 * Waits for Android's popup window to attach before launching its spring so opening frames are
 * never skipped, keeps the `Popup` mounted during dismiss for smooth reverse playback, and
 * propagates Liuli theme polarity (`LocalLiuliIsDark`) & live backdrop locals across windows.
 */
@Composable
fun LiuliPopupHost(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  opening: LiuliPopupOpening = LiuliPopupOpening.Stretch,
  alignment: Alignment = Alignment.TopStart,
  offset: IntOffset = IntOffset.Zero,
  popupPositionProvider: PopupPositionProvider? = null,
  transformOrigin: TransformOrigin = TransformOrigin(0.5f, 0f),
  cornerRadius: Dp = 24.dp,
  quick: Boolean = false,
  morphFromBottom: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  onProgressChange: ((Float) -> Unit)? = null,
  content: @Composable BoxScope.(openProgress: Float) -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var mounted by remember { mutableStateOf(expanded) }
  var popupAttached by remember { mutableStateOf(false) }
  val progress = remember { Animatable(if (expanded) 1f else 0f) }

  // Mount immediately when expanded flips true so Popup attaches on the next frame
  LaunchedEffect(expanded) {
    if (expanded && !mounted) {
      progress.snapTo(0f)
      onProgressChange?.invoke(0f)
      mounted = true
    }
  }

  // Run open/close spring ONLY once the Popup window is actually attached, preventing skipped opening frames
  LaunchedEffect(expanded, mounted, popupAttached, a11y.reduceMotion, quick, opening) {
    if (!mounted) return@LaunchedEffect
    if (expanded) {
      if (!popupAttached) return@LaunchedEffect
      // Yield 1 choreographer frame after window attach so frame 0 renders at progress = 0f
      withFrameNanos { }
      if (a11y.reduceMotion) {
        progress.snapTo(1f)
        onProgressChange?.invoke(1f)
      } else if (quick) {
        progress.animateTo(1f, tween(durationMillis = 250, easing = PopupOpenEase)) {
          onProgressChange?.invoke(value)
        }
      } else {
        val damping = when (opening) {
          LiuliPopupOpening.Stretch -> 0.64f
          LiuliPopupOpening.Morph -> 0.66f
          LiuliPopupOpening.Grow -> 0.68f
        }
        val stiffness = when (opening) {
          LiuliPopupOpening.Stretch -> 310f
          LiuliPopupOpening.Morph -> 320f
          LiuliPopupOpening.Grow -> 350f
        }
        progress.animateTo(1f, spring(dampingRatio = damping, stiffness = stiffness)) {
          onProgressChange?.invoke(value)
        }
      }
    } else {
      if (a11y.reduceMotion) {
        progress.snapTo(0f)
        onProgressChange?.invoke(0f)
      } else {
        val closeMs = if (quick) 190 else 240
        progress.animateTo(0f, tween(durationMillis = closeMs, easing = PopupCloseEase)) {
          onProgressChange?.invoke(value)
        }
      }
      mounted = false
    }
  }

  if (!mounted) return

  val t = progress.value.coerceIn(0f, 1.12f)
  val alphaVal = (progress.value / 0.35f).coerceIn(0f, 1f)
  val settledProgress = progress.value.coerceIn(0f, 1f)
  val stretchShiftPx = with(density) { 26.dp.toPx() }
  val morphShiftPx = with(density) { 28.dp.toPx() }
  val neckTension = if (opening == LiuliPopupOpening.Stretch && !a11y.reduceMotion) {
    resolvePopupNeckTension(settledProgress)
  } else {
    0f
  }
  val surfaceStyle = remember(colors.isDark, a11y.reduceTransparency) {
    resolveLiuliPopupCardStyle(
      isDark = colors.isDark,
      reduceTransparency = a11y.reduceTransparency,
    )
  }

  val bleedDp = 20.dp
  val bleedPx = with(density) { bleedDp.roundToPx() }

  val popupBody: @Composable () -> Unit = {
    DisposableEffect(Unit) {
      popupAttached = true
      onDispose { popupAttached = false }
    }
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliIsDark provides colors.isDark,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides effectiveBackdrop,
    ) {
      // Bleed padding inside the Popup window gives real pixel room on all 4 sides for the
      // liquid stretch neck, spring overshoot, and diffused drop shadow without shifting alignment.
      Box(modifier = Modifier.padding(bleedDp)) {
        // Liquid glass neck bridging the 12dp gap between trigger and panel while stretching out
        if (neckTension > 0.02f) {
          val neckColor = if (colors.isDark) {
            Color(0xFF0B0D12).copy(alpha = 0.52f * neckTension)
          } else {
            Color.White.copy(alpha = 0.72f * neckTension)
          }
          val neckRimColor = if (colors.isDark) {
            Color.White.copy(alpha = 0.22f * neckTension)
          } else {
            Color.Black.copy(alpha = 0.06f * neckTension)
          }
          Canvas(
            modifier = Modifier
              .matchParentSize()
              .graphicsLayer { clip = false },
          ) {
            val w = size.width
            val neckH = 16.dp.toPx() * neckTension
            val halfTop = w * (0.28f - 0.14f * (1f - neckTension))
            val halfWaist = halfTop * (0.38f + 0.25f * neckTension)
            val cx = w * 0.5f
            val path = Path().apply {
              moveTo(cx - halfTop, -neckH)
              cubicTo(cx - halfWaist, -neckH * 0.45f, cx - halfWaist, -neckH * 0.15f, cx - halfTop * 1.15f, 4.dp.toPx())
              lineTo(cx + halfTop * 1.15f, 4.dp.toPx())
              cubicTo(cx + halfWaist, -neckH * 0.15f, cx + halfWaist, -neckH * 0.45f, cx + halfTop, -neckH)
              close()
            }
            drawPath(path, color = neckColor)
            drawPath(path, color = neckRimColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f))
          }
        }

        LiuliSurface(
          modifier = modifier.graphicsLayer {
            this.transformOrigin = transformOrigin
            when (opening) {
              LiuliPopupOpening.Stretch -> {
                scaleX = (0.86f + 0.14f * t).coerceIn(0.70f, 1.06f)
                scaleY = (0.20f + 0.80f * t).coerceIn(0.15f, 1.08f)
                translationY = (1f - t) * -stretchShiftPx
              }
              LiuliPopupOpening.Morph -> {
                scaleX = (0.48f + 0.52f * t).coerceIn(0.35f, 1.06f)
                scaleY = (0.32f + 0.68f * t).coerceIn(0.25f, 1.07f)
                val morphShift = if (morphFromBottom) morphShiftPx else -morphShiftPx
                translationY = (1f - t) * morphShift
              }
              LiuliPopupOpening.Grow -> {
                scaleX = (0.42f + 0.58f * t).coerceIn(0.30f, 1.05f)
                scaleY = (0.30f + 0.70f * t).coerceIn(0.22f, 1.06f)
              }
            }
            alpha = alphaVal
          },
          shape = ContinuousRoundedCornerShape(cornerRadius),
          style = surfaceStyle,
          backdrop = effectiveBackdrop,
        ) {
          Box(content = { content(settledProgress) })
        }
      }
    }
  }

  if (popupPositionProvider != null) {
    val paddedProvider = remember(popupPositionProvider, bleedPx) {
      object : PopupPositionProvider {
        override fun calculatePosition(
          anchorBounds: IntRect,
          windowSize: IntSize,
          layoutDirection: LayoutDirection,
          popupContentSize: IntSize,
        ): IntOffset {
          val logicalContentSize = IntSize(
            width = (popupContentSize.width - bleedPx * 2).coerceAtLeast(0),
            height = (popupContentSize.height - bleedPx * 2).coerceAtLeast(0),
          )
          val base = popupPositionProvider.calculatePosition(
            anchorBounds = anchorBounds,
            windowSize = windowSize,
            layoutDirection = layoutDirection,
            popupContentSize = logicalContentSize,
          )
          return IntOffset(base.x - bleedPx, base.y - bleedPx)
        }
      }
    }
    Popup(
      popupPositionProvider = paddedProvider,
      onDismissRequest = onDismissRequest,
      properties = PopupProperties(focusable = true, clippingEnabled = false),
      content = popupBody,
    )
  } else {
    val bleedShiftX = when (alignment) {
      Alignment.TopStart, Alignment.CenterStart, Alignment.BottomStart -> -bleedPx
      Alignment.TopEnd, Alignment.CenterEnd, Alignment.BottomEnd -> bleedPx
      else -> 0
    }
    val bleedShiftY = when (alignment) {
      Alignment.TopStart, Alignment.TopCenter, Alignment.TopEnd -> -bleedPx
      Alignment.BottomStart, Alignment.BottomCenter, Alignment.BottomEnd -> bleedPx
      else -> 0
    }
    Popup(
      alignment = alignment,
      offset = IntOffset(offset.x + bleedShiftX, offset.y + bleedShiftY),
      onDismissRequest = onDismissRequest,
      properties = PopupProperties(focusable = true, clippingEnabled = false),
      content = popupBody,
    )
  }
}

/**
 * Anchor placement modes for [LiuliAnchoredPopupPositionProvider].
 */
internal enum class LiuliPopupPlacement {
  /** Below the anchor separated by [gapPx] (Stretch dropdown / Select). */
  Below,
  /** Centered directly around the anchor (Morph `over = Center`). */
  OverCenter,
  /** Aligned to the anchor's top edge, expanding downward (Morph `over = Edge, from = Top`). */
  OverTopEdge,
  /** Aligned to the anchor's bottom edge, expanding upward (Morph `over = Edge, from = Bottom`). */
  OverBottomEdge,
}

/**
 * Pure pixel positioner for anchored Liquid Glass popups (unit-testable and clamped inside window).
 */
internal fun calculateAnchoredPopupPosition(
  anchorBounds: IntRect,
  windowSize: IntSize,
  popupSize: IntSize,
  placement: LiuliPopupPlacement,
  horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
  gapPx: Int = 0,
  marginPx: Int = 8,
): IntOffset {
  val rawX = when (horizontalAlignment) {
    Alignment.Start -> anchorBounds.left
    Alignment.End -> anchorBounds.right - popupSize.width
    else -> anchorBounds.left + (anchorBounds.width - popupSize.width) / 2
  }
  val rawY = when (placement) {
    LiuliPopupPlacement.Below -> anchorBounds.bottom + gapPx
    LiuliPopupPlacement.OverCenter -> anchorBounds.top + (anchorBounds.height - popupSize.height) / 2
    LiuliPopupPlacement.OverTopEdge -> anchorBounds.top + gapPx
    LiuliPopupPlacement.OverBottomEdge -> anchorBounds.bottom - popupSize.height - gapPx
  }
  val maxX = (windowSize.width - popupSize.width - marginPx).coerceAtLeast(marginPx)
  val maxY = (windowSize.height - popupSize.height - marginPx).coerceAtLeast(marginPx)
  return IntOffset(
    x = rawX.coerceIn(marginPx, maxX),
    y = rawY.coerceIn(marginPx, maxY),
  )
}

internal class LiuliAnchoredPopupPositionProvider(
  private val placement: LiuliPopupPlacement,
  private val horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
  private val gapPx: Int = 0,
  private val marginPx: Int = 8,
) : PopupPositionProvider {
  override fun calculatePosition(
    anchorBounds: IntRect,
    windowSize: IntSize,
    layoutDirection: LayoutDirection,
    popupContentSize: IntSize,
  ): IntOffset = calculateAnchoredPopupPosition(
    anchorBounds = anchorBounds,
    windowSize = windowSize,
    popupSize = popupContentSize,
    placement = placement,
    horizontalAlignment = horizontalAlignment,
    gapPx = gapPx,
    marginPx = marginPx,
  )
}

/**
 * Computes staggered arrival progress (`0..1`) for the [index]-th item inside an opening popup.
 * Items wait until the glass body has stretched past the neck (`0.22`) before cascading in.
 */
internal fun popupStaggerProgress(openProgress: Float, index: Int): Float {
  val lead = 0.22f
  val delay = lead + (index * 0.065f).coerceAtMost(0.36f)
  val span = (1f - delay).coerceAtLeast(0.26f)
  return ((openProgress - delay) / span).coerceIn(0f, 1f)
}

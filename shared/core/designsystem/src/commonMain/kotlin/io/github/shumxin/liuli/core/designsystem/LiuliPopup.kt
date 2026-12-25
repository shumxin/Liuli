package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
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
  return sin(u * PI).toFloat().coerceIn(0f, 1f)
}

/**
 * Pure stretch panel vertical offset aligned with `liquid-glass/glass-popup.tsx` `GOOEY`:
 * - Starts embedded inside the trigger capsule (`-(gapPx + embedPx)`) at `progress = 0` so the
 *   glass visibly melts out of the trigger button instead of appearing detached below it.
 * - Crosses the gap smoothly over `0..0.32` while leaning up toward the trigger (`-neckPullPx * bridge`)
 *   for as long as the liquid neck holds, then settles at `0f` with zero bounce.
 */
internal fun resolveStretchPanelTranslationYPx(
  openProgress: Float,
  bridge: Float,
  embedStartPx: Float,
  neckPullPx: Float,
): Float {
  val t = openProgress.coerceIn(0f, 1f)
  val b = bridge.coerceIn(0f, 1f)
  val u = (t / 0.34f).coerceIn(0f, 1f)
  val smoothU = u * u * (3f - 2f * u)
  val targetLean = -neckPullPx * b
  return -embedStartPx + (targetLean + embedStartPx) * smoothU
}

/**
 * Pure stretch surface-tension corner radius aligned with `glass-popup.tsx` line 621:
 * while the liquid neck is still attached (`bridge > 0`), corners stay rounder (`1.75x`) and relax
 * cleanly to [targetCornerRadius] as the neck snaps.
 */
internal fun resolveStretchCornerRadius(
  bridge: Float,
  targetCornerRadius: Dp,
): Dp {
  val b = bridge.coerceIn(0f, 1f)
  val tenseRadius = (targetCornerRadius * 1.75f).coerceAtMost(42.dp)
  return targetCornerRadius + (tenseRadius - targetCornerRadius) * b
}

/**
 * Pure morph carry offset aligned with `liquid-glass/glass-popup.tsx` `MORPH.drop`:
 * - When `morphFromBottom == true` (`way = -1`), returns positive `+Y` so the unfolding panel is
 *   carried below its target while `lead` outruns `drop`, then rises UP into place from below.
 * - When `morphFromBottom == false` (`way = +1`), returns negative `-Y` so the unfolding panel is
 *   carried above its target, then drops DOWN into place from above.
 * - When closing (`isClosing == true`), returns `0f` for a calm direct fold-back (`closeSoft = 1`).
 */
internal fun resolveMorphCarryOffsetPx(
  lead: Float,
  drop: Float,
  maxDropPx: Float,
  morphFromBottom: Boolean,
  isClosing: Boolean = false,
): Float {
  if (isClosing) return 0f
  val way = if (morphFromBottom) -1f else 1f
  val carry = (lead.coerceIn(0f, 1f) - drop.coerceIn(0f, 1f)).coerceAtLeast(0f)
  return -way * maxDropPx * carry
}

/**
 * Pure morph corner radius aligned with `MORPH.cornersFrom = 0.3`: stays pill-round during the
 * initial bloom (`0..0.3`) and eases into [targetCornerRadius] as the glass settles (`0.3..1.0`).
 */
internal fun resolveMorphCornerRadius(
  calmProgress: Float,
  targetCornerRadius: Dp,
  pillRadius: Dp = 44.dp,
): Dp {
  val t = ((calmProgress - 0.30f) / 0.70f).coerceIn(0f, 1f)
  val smooth = t * t * (3f - 2f * t)
  return pillRadius + (targetCornerRadius - pillRadius) * smooth
}

/**
 * Shared animated cross-window Liquid Glass popup surface powering [LiuliSelect],
 * [LiuliDropdownMenu], [LiuliPopover], and [LiuliMenu].
 *
 * Waits for Android's popup window to attach before launching its springs so opening frames are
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
  onMorphThrowChange: ((Float) -> Unit)? = null,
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
  val stretchBridge = remember { Animatable(0f) }
  val stretchItems = remember { Animatable(if (expanded) 1f else 0f) }
  val morphCross = remember { Animatable(if (expanded) 1f else 0f) }
  val morphDrop = remember { Animatable(if (expanded) 1f else 0f) }
  val morphContent = remember { Animatable(if (expanded) 1f else 0f) }
  val morphThrow = remember { Animatable(0f) }

  // Mount immediately when expanded flips true; for Morph, fire the trigger throw impulse first
  LaunchedEffect(expanded, opening, a11y.reduceMotion, quick) {
    if (expanded && !mounted) {
      progress.snapTo(0f)
      stretchBridge.snapTo(if (opening == LiuliPopupOpening.Stretch && !a11y.reduceMotion) 1f else 0f)
      stretchItems.snapTo(0f)
      morphCross.snapTo(0f)
      morphDrop.snapTo(0f)
      morphContent.snapTo(0f)
      onProgressChange?.invoke(0f)
      if (opening == LiuliPopupOpening.Morph && !a11y.reduceMotion) {
        morphThrow.snapTo(0f)
        mounted = true
        morphThrow.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = if (quick) 24 else 58, easing = PopupOpenEase),
        ) {
          onMorphThrowChange?.invoke(value)
        }
      } else {
        onMorphThrowChange?.invoke(0f)
        mounted = true
      }
    }
  }

  // Run open/close springs ONLY once the Popup window is actually attached, preventing skipped opening frames
  LaunchedEffect(expanded, mounted, popupAttached, a11y.reduceMotion, quick, opening) {
    if (!mounted) return@LaunchedEffect
    if (expanded) {
      if (!popupAttached) return@LaunchedEffect
      // Yield 1 choreographer frame after window attach so frame 0 renders at progress = 0f
      withFrameNanos { }
      if (a11y.reduceMotion) {
        progress.snapTo(1f)
        stretchBridge.snapTo(0f)
        stretchItems.snapTo(1f)
        morphCross.snapTo(1f)
        morphDrop.snapTo(1f)
        morphContent.snapTo(1f)
        morphThrow.snapTo(0f)
        onProgressChange?.invoke(1f)
        onMorphThrowChange?.invoke(0f)
      } else if (opening == LiuliPopupOpening.Stretch) {
        // Authentic liquid-glass GOOEY Stretch choreography (engine.ts: openSpeed=11, openDamping=1,
        // detachAt=0.10, snapSpeed=5.6): ZERO bounce, viscous honey-like glass flow out of the trigger,
        // liquid neck holding then gracefully thinning & snapping, followed by staggered item arrival.
        coroutineScope {
          launch {
            progress.animateTo(
              targetValue = 1f,
              animationSpec = if (quick) {
                tween(durationMillis = 250, easing = PopupOpenEase)
              } else {
                spring(dampingRatio = 1.0f, stiffness = 132f)
              },
            ) {
              onProgressChange?.invoke(value)
            }
          }
          launch {
            // Neck stays fused briefly while the glass emerges (detachAt ≈ 0.10), then thins smoothly (snapSpeed = 5.6)
            delay(if (quick) 38L else 72L)
            stretchBridge.animateTo(
              targetValue = 0f,
              animationSpec = if (quick) {
                tween(durationMillis = 165, easing = PopupOpenEase)
              } else {
                spring(dampingRatio = 1.0f, stiffness = 34f)
              },
            )
          }
          launch {
            // Options cascade in once the glass body stretches out past the neck
            delay(if (quick) 70L else 145L)
            stretchItems.animateTo(
              targetValue = 1f,
              animationSpec = tween(durationMillis = if (quick) 180 else 280, easing = PopupOpenEase),
            )
          }
        }
      } else if (opening == LiuliPopupOpening.Morph) {
        // Authentic liquid-glass MORPH choreography:
        // 1. Brief throw delay (60ms default / 20ms quick) while the trigger kicks away
        delay(if (quick) 18L else 55L)
        coroutineScope {
          // 2. Trigger throw swings back smoothly
          launch {
            morphThrow.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 320f)) {
              onMorphThrowChange?.invoke(value)
            }
          }
          // 3. Lead axis (height) expands briskly with crisp settling (openDamping ≈ 1)
          launch {
            progress.animateTo(
              targetValue = 1f,
              animationSpec = if (quick) {
                tween(durationMillis = 230, easing = PopupOpenEase)
              } else {
                spring(dampingRatio = 0.94f, stiffness = 460f)
              },
            ) {
              onProgressChange?.invoke(value)
            }
          }
          // 4. Cross axis (width) follows on a bouncier spring (crossDamping = 0.58)
          launch {
            morphCross.animateTo(
              targetValue = 1f,
              animationSpec = if (quick) {
                spring(dampingRatio = 0.66f, stiffness = 620f)
              } else {
                spring(dampingRatio = 0.58f, stiffness = 230f)
              },
            )
          }
          // 5. Calm content focus & corner sharpening
          launch {
            morphContent.animateTo(
              targetValue = 1f,
              animationSpec = tween(durationMillis = if (quick) 190 else 310, easing = PopupOpenEase),
            )
          }
          // 6. Vertical carry/drop settles from below (from=Bottom) or above (from=Top)
          launch {
            delay(if (quick) 35L else 105L)
            morphDrop.animateTo(
              targetValue = 1f,
              animationSpec = if (quick) {
                tween(durationMillis = 210, easing = PopupOpenEase)
              } else {
                spring(dampingRatio = 1.0f, stiffness = 92f)
              },
            )
          }
        }
      } else if (quick) {
        progress.animateTo(1f, tween(durationMillis = 250, easing = PopupOpenEase)) {
          onProgressChange?.invoke(value)
        }
      } else {
        progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 340f)) {
          onProgressChange?.invoke(value)
        }
      }
    } else {
      if (a11y.reduceMotion) {
        progress.snapTo(0f)
        stretchBridge.snapTo(0f)
        stretchItems.snapTo(0f)
        morphCross.snapTo(0f)
        morphDrop.snapTo(0f)
        morphContent.snapTo(0f)
        morphThrow.snapTo(0f)
        onProgressChange?.invoke(0f)
        onMorphThrowChange?.invoke(0f)
      } else if (opening == LiuliPopupOpening.Stretch) {
        // GOOEY rewind close: items fade out first (LIST_OUT = 70ms), liquid bridge briefly reforms,
        // and the glass body glides smoothly back up into the trigger with zero bounce.
        val closeMs = if (quick) 185 else 240
        coroutineScope {
          launch {
            stretchItems.animateTo(0f, tween(durationMillis = 75, easing = PopupCloseEase))
          }
          launch {
            stretchBridge.animateTo(0.85f, tween(durationMillis = closeMs / 2, easing = PopupOpenEase))
            stretchBridge.animateTo(0f, tween(durationMillis = closeMs / 2, easing = PopupCloseEase))
          }
          launch {
            progress.animateTo(0f, tween(durationMillis = closeMs, easing = PopupCloseEase)) {
              onProgressChange?.invoke(value)
            }
          }
        }
      } else if (opening == LiuliPopupOpening.Morph) {
        // Calmer soft close (closeSoft = 1): content fades first (115ms), glass folds calmly with no bounce
        val closeMs = if (quick) 190 else 260
        coroutineScope {
          launch {
            morphContent.animateTo(0f, tween(durationMillis = if (quick) 85 else 115, easing = PopupCloseEase))
          }
          launch {
            progress.animateTo(0f, tween(durationMillis = closeMs, easing = PopupCloseEase)) {
              onProgressChange?.invoke(value)
            }
          }
          launch {
            morphCross.animateTo(0f, tween(durationMillis = closeMs, easing = PopupCloseEase))
          }
          launch {
            morphDrop.animateTo(0f, tween(durationMillis = closeMs, easing = PopupCloseEase))
          }
          launch {
            morphThrow.animateTo(0f, tween(durationMillis = 90, easing = PopupCloseEase)) {
              onMorphThrowChange?.invoke(value)
            }
          }
        }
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
  val tClamped = progress.value.coerceIn(0f, 1f)
  val bridgeT = stretchBridge.value.coerceIn(0f, 1f)
  val crossT = morphCross.value.coerceIn(0f, 1.16f)
  val calmT = morphContent.value.coerceIn(0f, 1f)
  val alphaVal = when (opening) {
    // Stretch emerges as solid liquid glass immediately from inside the trigger rim
    LiuliPopupOpening.Stretch -> (progress.value / 0.08f).coerceIn(0f, 1f)
    LiuliPopupOpening.Morph -> (progress.value / 0.16f).coerceIn(0f, 1f)
    LiuliPopupOpening.Grow -> (progress.value / 0.25f).coerceIn(0f, 1f)
  }
  val settledProgress = when (opening) {
    LiuliPopupOpening.Stretch -> stretchItems.value.coerceIn(0f, 1f)
    LiuliPopupOpening.Morph -> calmT
    LiuliPopupOpening.Grow -> tClamped
  }
  val stretchEmbedStartPx = with(density) { 36.dp.toPx() }
  val stretchNeckPullPx = with(density) { 10.dp.toPx() }
  val stretchPanelTopOffsetPx = if (opening == LiuliPopupOpening.Stretch && !a11y.reduceMotion) {
    resolveStretchPanelTranslationYPx(
      openProgress = tClamped,
      bridge = bridgeT,
      embedStartPx = stretchEmbedStartPx,
      neckPullPx = stretchNeckPullPx,
    )
  } else {
    0f
  }
  val morphDropPx = with(density) { 56.dp.toPx() }
  val morphThrowStartPx = with(density) { 14.dp.toPx() }
  val stretchBridgeVis = if (opening == LiuliPopupOpening.Stretch && !a11y.reduceMotion) {
    val emerge = ((tClamped - 0.02f) / 0.16f).coerceIn(0f, 1f)
    (bridgeT * emerge).coerceIn(0f, 1f)
  } else {
    0f
  }
  val surfaceStyle = remember(colors.isDark, a11y.reduceTransparency) {
    resolveLiuliPopupCardStyle(
      isDark = colors.isDark,
      reduceTransparency = a11y.reduceTransparency,
    )
  }
  val activeCornerRadius = when {
    a11y.reduceMotion -> cornerRadius
    opening == LiuliPopupOpening.Stretch -> resolveStretchCornerRadius(bridge = bridgeT, targetCornerRadius = cornerRadius)
    opening == LiuliPopupOpening.Morph -> resolveMorphCornerRadius(calmProgress = calmT, targetCornerRadius = cornerRadius)
    else -> cornerRadius
  }

  // Stretch needs generous top bleed (64dp) so the emerging panel starts INSIDE the trigger capsule
  // and its metaball liquid neck bridges across the 12dp gap without clipping.
  val bleedXDp = when (opening) {
    LiuliPopupOpening.Morph -> 26.dp
    else -> 20.dp
  }
  val bleedTopDp = when (opening) {
    LiuliPopupOpening.Stretch -> 64.dp
    LiuliPopupOpening.Morph -> 68.dp
    LiuliPopupOpening.Grow -> 20.dp
  }
  val bleedBottomDp = when (opening) {
    LiuliPopupOpening.Morph -> 68.dp
    else -> 24.dp
  }
  val bleedXPx = with(density) { bleedXDp.roundToPx() }
  val bleedTopPx = with(density) { bleedTopDp.roundToPx() }
  val bleedBottomPx = with(density) { bleedBottomDp.roundToPx() }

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
      // liquid stretch neck, morph arrival sweep, spring overshoot, and diffused drop shadow.
      // Tapping the transparent bleed gutter dismisses cleanly; taps inside the panel are absorbed.
      Box(
        modifier = Modifier
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismissRequest,
          )
          .padding(start = bleedXDp, end = bleedXDp, top = bleedTopDp, bottom = bleedBottomDp),
      ) {
        // Viscous metaball hourglass neck fusing the trigger's bottom rim into the emerging panel
        if (stretchBridgeVis > 0.02f) {
          val neckFill = if (colors.isDark) {
            Color(0xFF0E1117).copy(alpha = 0.66f * stretchBridgeVis)
          } else {
            Color.White.copy(alpha = 0.78f * stretchBridgeVis)
          }
          val neckRim = if (colors.isDark) {
            Color.White.copy(alpha = 0.24f * stretchBridgeVis)
          } else {
            Color.Black.copy(alpha = 0.07f * stretchBridgeVis)
          }
          Canvas(
            modifier = Modifier
              .matchParentSize()
              .graphicsLayer { clip = false },
          ) {
            val w = size.width
            val cx = w * 0.5f
            val yAnchor = -12.dp.toPx() - 2.dp.toPx() * bridgeT
            val yPanel = stretchPanelTopOffsetPx + 14.dp.toPx()
            val span = (yPanel - yAnchor).coerceAtLeast(8.dp.toPx())
            val yMid = (yAnchor + yPanel) * 0.5f
            // Wide fused melt at start -> graceful concave pinch as bridge thins before snapping
            val halfAnchor = w * (0.16f + 0.22f * stretchBridgeVis)
            val halfPanel = w * (0.18f + 0.24f * stretchBridgeVis)
            val halfWaist = w * (0.04f + 0.24f * stretchBridgeVis * stretchBridgeVis)
            val path = Path().apply {
              moveTo(cx - halfAnchor, yAnchor)
              cubicTo(
                cx - halfAnchor * 0.85f, yAnchor + span * 0.34f,
                cx - halfWaist, yMid - span * 0.14f,
                cx - halfWaist, yMid,
              )
              cubicTo(
                cx - halfWaist, yMid + span * 0.14f,
                cx - halfPanel * 0.88f, yPanel - span * 0.30f,
                cx - halfPanel, yPanel,
              )
              lineTo(cx + halfPanel, yPanel)
              cubicTo(
                cx + halfPanel * 0.88f, yPanel - span * 0.30f,
                cx + halfWaist, yMid + span * 0.14f,
                cx + halfWaist, yMid,
              )
              cubicTo(
                cx + halfWaist, yMid - span * 0.14f,
                cx + halfAnchor * 0.85f, yAnchor + span * 0.34f,
                cx + halfAnchor, yAnchor,
              )
              close()
            }
            val neckBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
              0.0f to neckFill.copy(alpha = 0f),
              0.24f to neckFill,
              1.0f to neckFill,
              startY = yAnchor,
              endY = yPanel,
            )
            drawPath(path, brush = neckBrush)
            // Subtle curved side rim lines on the left & right concave edges of the liquid waist
            val leftRim = Path().apply {
              moveTo(cx - halfAnchor, yAnchor)
              cubicTo(
                cx - halfAnchor * 0.85f, yAnchor + span * 0.34f,
                cx - halfWaist, yMid - span * 0.14f,
                cx - halfWaist, yMid,
              )
              cubicTo(
                cx - halfWaist, yMid + span * 0.14f,
                cx - halfPanel * 0.88f, yPanel - span * 0.30f,
                cx - halfPanel, yPanel,
              )
            }
            val rightRim = Path().apply {
              moveTo(cx + halfAnchor, yAnchor)
              cubicTo(
                cx + halfAnchor * 0.85f, yAnchor + span * 0.34f,
                cx + halfWaist, yMid - span * 0.14f,
                cx + halfWaist, yMid,
              )
              cubicTo(
                cx + halfWaist, yMid + span * 0.14f,
                cx + halfPanel * 0.88f, yPanel - span * 0.30f,
                cx + halfPanel, yPanel,
              )
            }
            val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
              0.0f to neckRim.copy(alpha = 0f),
              0.28f to neckRim,
              1.0f to neckRim,
              startY = yAnchor,
              endY = yPanel,
            )
            val rimStroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f)
            drawPath(leftRim, brush = rimBrush, style = rimStroke)
            drawPath(rightRim, brush = rimBrush, style = rimStroke)
          }
        }

        LiuliSurface(
          modifier = modifier
            .graphicsLayer {
              this.transformOrigin = transformOrigin
              when (opening) {
                LiuliPopupOpening.Stretch -> {
                  // Smooth viscous emergence from inside the trigger capsule -> full panel with ZERO bounce
                  scaleX = (0.64f + 0.36f * tClamped).coerceIn(0.60f, 1.0f)
                  scaleY = (0.14f + 0.86f * tClamped).coerceIn(0.12f, 1.0f)
                  translationY = stretchPanelTopOffsetPx
                }
                LiuliPopupOpening.Morph -> {
                  // Cross axis (width) carries the elastic 0.58-damped overshoot; lead axis (height) settles crisply
                  scaleX = (0.44f + 0.56f * crossT).coerceIn(0.32f, 1.085f)
                  scaleY = (0.20f + 0.80f * t).coerceIn(0.16f, 1.05f)
                  val carryY = resolveMorphCarryOffsetPx(
                    lead = progress.value,
                    drop = morphDrop.value,
                    maxDropPx = morphDropPx,
                    morphFromBottom = morphFromBottom,
                    isClosing = !expanded,
                  )
                  val way = if (morphFromBottom) -1f else 1f
                  val initialKickY = if (expanded) (1f - t).coerceAtLeast(0f) * way * morphThrowStartPx else 0f
                  translationY = carryY + initialKickY
                }
                LiuliPopupOpening.Grow -> {
                  scaleX = (0.42f + 0.58f * t).coerceIn(0.30f, 1.05f)
                  scaleY = (0.30f + 0.70f * t).coerceIn(0.22f, 1.06f)
                }
              }
              alpha = alphaVal
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
          shape = ContinuousRoundedCornerShape(activeCornerRadius),
          style = surfaceStyle,
          backdrop = effectiveBackdrop,
        ) {
          Box(content = { content(settledProgress) })
        }
      }
    }
  }

  if (popupPositionProvider != null) {
    val paddedProvider = remember(popupPositionProvider, bleedXPx, bleedTopPx, bleedBottomPx) {
      object : PopupPositionProvider {
        override fun calculatePosition(
          anchorBounds: IntRect,
          windowSize: IntSize,
          layoutDirection: LayoutDirection,
          popupContentSize: IntSize,
        ): IntOffset {
          val logicalContentSize = IntSize(
            width = (popupContentSize.width - bleedXPx * 2).coerceAtLeast(0),
            height = (popupContentSize.height - bleedTopPx - bleedBottomPx).coerceAtLeast(0),
          )
          val base = popupPositionProvider.calculatePosition(
            anchorBounds = anchorBounds,
            windowSize = windowSize,
            layoutDirection = layoutDirection,
            popupContentSize = logicalContentSize,
          )
          return IntOffset(base.x - bleedXPx, base.y - bleedTopPx)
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
      Alignment.TopStart, Alignment.CenterStart, Alignment.BottomStart -> -bleedXPx
      Alignment.TopEnd, Alignment.CenterEnd, Alignment.BottomEnd -> bleedXPx
      else -> 0
    }
    val bleedShiftY = when (alignment) {
      Alignment.TopStart, Alignment.TopCenter, Alignment.TopEnd -> -bleedTopPx
      Alignment.BottomStart, Alignment.BottomCenter, Alignment.BottomEnd -> bleedBottomPx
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

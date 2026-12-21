package io.github.shumxin.liuli.core.designsystem

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
import io.github.shumxin.liuli.core.optics.LiuliStretchGlassState
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliIsDark
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode
import io.github.shumxin.liuli.core.optics.liuliStretchGlass
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin single-spring physics engine replicating `liquid-glass`'s `MENU` (`opening: 'grow'`)
 * motion (`GlassMenu`):
 * - One shape on one spring (`open`: period `0.94s`, bounce `0.18`; `close`: period `0.56s`, bounce `0.10`).
 * - The side the menu lies on leads (`1 - (1 - p)^1.6`) while the cross axis follows (`p^1.4`),
 *   so the button's outline genuinely pours toward the menu instead of scaling uniformly.
 * - Trigger label softens & fades away (`0.02..0.30`); menu content stays stationary in place,
 *   clipped to the growing glass outline, arriving out of a `6dp` blur (`0.40..0.90`) and fading
 *   quickly (`120ms`) ahead of the shrinking glass on close.
 * - Mid-close reversal carries on seamlessly from the exact current position & velocity.
 */
internal class LiuliGrowPhysics {
  val openSpring = LiuliDampedSpring()

  var contentOut: Float = 0f
    private set

  val isFullyClosed: Boolean
    get() = openSpring.value <= 0.012f && abs(openSpring.velocity) <= 0.15f

  fun snap(open: Boolean) {
    val g = if (open) 1f else 0f
    openSpring.snapTo(g)
    contentOut = g
  }

  fun step(
    goalOpen: Boolean,
    rawDtSeconds: Float,
    quick: Boolean,
    reduceMotion: Boolean,
  ): Boolean {
    if (reduceMotion) {
      snap(goalOpen)
      return false
    }

    val dt = rawDtSeconds.coerceIn(0.001f, 0.05f)
    val goal = if (goalOpen) 1f else 0f
    val period = if (goalOpen) {
      if (quick) QUICK_OPEN_PERIOD else OPEN_PERIOD
    } else {
      if (quick) QUICK_CLOSE_PERIOD else CLOSE_PERIOD
    }
    val bounce = if (goalOpen) OPEN_BOUNCE else CLOSE_BOUNCE
    val springParams = LiuliSpringParams(
      omega = (2.0 * PI / max(period.toDouble(), 0.05)).toFloat(),
      zeta = (1f - bounce).coerceIn(0.05f, 1f),
    )

    val moving = openSpring.step(goal, springParams, dt)
    val pClamped = openSpring.value.coerceIn(0f, 1f)
    val follows = stretchSmoothstep(CONTENT_FROM, CONTENT_TO, pClamped)
    contentOut = if (!goalOpen) {
      min(follows, (contentOut - dt / CLOSE_FADE_SEC).coerceAtLeast(0f))
    } else {
      follows
    }

    if (!goalOpen && isFullyClosed) {
      snap(open = false)
      return false
    }
    return moving || (!goalOpen && contentOut > 0.004f)
  }

  fun computeGeometry(
    density: Float,
    triggerCx: Float,
    triggerCy: Float,
    triggerWidthPx: Float,
    triggerHeightPx: Float,
    panelCx: Float,
    panelCy: Float,
    panelWidthPx: Float,
    panelHeightPx: Float,
    panelCornerPx: Float,
    alongY: Boolean,
  ): GrowLayoutGeometry {
    val p = openSpring.value
    val far = p.coerceIn(0f, 1f)

    fun easeAxis(leads: Boolean): Float = when {
      p >= 1f -> p
      leads -> 1f - (1f - p.coerceAtLeast(0f)).toDouble().pow(LEAD_EXP.toDouble()).toFloat()
      else -> p.coerceAtLeast(0f).toDouble().pow(FOLLOW_EXP.toDouble()).toFloat()
    }

    val px = easeAxis(leads = !alongY)
    val py = easeAxis(leads = alongY)

    val trigHx = triggerWidthPx * 0.5f
    val trigHy = triggerHeightPx * 0.5f
    val hx = max(stretchLerp(trigHx, panelWidthPx * 0.5f, px), 2f)
    val hy = max(stretchLerp(trigHy, panelHeightPx * 0.5f, py), 2f)
    val cx = stretchLerp(triggerCx, panelCx, px)
    val cy = stretchLerp(triggerCy, panelCy, py)

    val half = min(hx, hy)
    val own = stretchLerp(min(trigHx, trigHy), min(panelCornerPx, half), far)
    val round = min(half, max(own, 2f * ROUND_RATIO * half))
    val r = min(half, stretchLerp(own, round, 1f - stretchSmoothstep(ROUND_FROM, ROUND_UNTIL, far)))

    val labelAway = stretchSmoothstep(LABEL_FROM, LABEL_TO, far)
    val triggerLabelAlpha = (1f - labelAway).coerceIn(0f, 1f)
    val triggerLabelBlurPx = LABEL_BLUR_DP * density * labelAway
    val contentBlurPx = if (contentOut in 0.001f..0.999f) {
      CONTENT_BLUR_DP * density * (1f - contentOut)
    } else {
      0f
    }
    val cardMix = stretchSmoothstep(FROST_FROM, FROST_TO, far)
    val outFactor = stretchSmoothstep(0f, 48f * density, 2f * max(hx - trigHx, hy - trigHy))

    return GrowLayoutGeometry(
      glass = LiuliStretchGlassState(
        triggerCx = triggerCx,
        triggerCy = triggerCy,
        triggerHx = trigHx,
        triggerHy = trigHy,
        triggerRadius = min(trigHx, trigHy),
        panelCx = cx,
        panelCy = cy,
        panelHx = hx,
        panelHy = hy,
        panelRadius = r,
        neckSoftness = 0.05f,
        neckWidth = 1f,
        panelActive = 2f, // Single pouring glass outline
        cardMix = cardMix,
        shadowStrength = stretchLerp(0.55f, 1f, outFactor),
        pressGlow = 0f,
      ),
      triggerLabelAlpha = triggerLabelAlpha,
      triggerLabelBlurPx = triggerLabelBlurPx,
      contentAlpha = contentOut,
      contentBlurPx = contentBlurPx,
      clipLeft = cx - hx,
      clipTop = cy - hy,
      clipRight = cx + hx,
      clipBottom = cy + hy,
      clipRadius = r,
    )
  }

  companion object {
    const val OPEN_PERIOD = 0.94f
    const val OPEN_BOUNCE = 0.18f
    const val CLOSE_PERIOD = 0.56f
    const val CLOSE_BOUNCE = 0.10f
    const val QUICK_OPEN_PERIOD = 0.44f
    const val QUICK_CLOSE_PERIOD = 0.34f
    const val LEAD_EXP = 1.6f
    const val FOLLOW_EXP = 1.4f
    const val ROUND_RATIO = 0.34f
    const val ROUND_FROM = 0.35f
    const val ROUND_UNTIL = 0.80f
    const val LABEL_FROM = 0.02f
    const val LABEL_TO = 0.30f
    const val LABEL_BLUR_DP = 3f
    const val CONTENT_FROM = 0.40f
    const val CONTENT_TO = 0.90f
    const val CONTENT_BLUR_DP = 6f
    const val CLOSE_FADE_SEC = 0.12f
    const val FROST_FROM = 0f
    const val FROST_TO = 0.30f
  }
}

internal data class GrowLayoutGeometry(
  val glass: LiuliStretchGlassState,
  val triggerLabelAlpha: Float,
  val triggerLabelBlurPx: Float,
  val contentAlpha: Float,
  val contentBlurPx: Float,
  val clipLeft: Float,
  val clipTop: Float,
  val clipRight: Float,
  val clipBottom: Float,
  val clipRadius: Float,
)

/**
 * Unified single-canvas Grow Popup (`GlassMenu` motion):
 * mounts a cross-window `Popup` spanning `[triggerRect ∪ panelRect]` so the trigger button's own
 * glass outline pours continuously on a single spring into the menu box on any [side]
 * (`Bottom / Top / Start / End`), leaving the menu rows stationary and clipped to the growing glass.
 */
@Composable
internal fun LiuliGrowPopup(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  onPopupVisibleChange: (Boolean) -> Unit,
  triggerWidthDp: Dp,
  triggerHeightDp: Dp,
  side: LiuliMenuSide,
  sideOffset: Dp,
  panelCornerRadius: Dp = LiuliMenuDefaults.CornerRadius,
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  triggerOverlayContent: @Composable () -> Unit,
  panelContent: @Composable () -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility
  val isDarkOverride = LocalLiuliIsDark.current
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  val physics = remember { LiuliGrowPhysics() }
  var mounted by remember { mutableStateOf(expanded) }
  var frameTick by remember { mutableIntStateOf(0) }
  var panelWidthPx by remember { mutableIntStateOf(0) }
  var panelHeightPx by remember { mutableIntStateOf(0) }

  // Anchor & union coordinates captured from the PopupPositionProvider on layout
  var trigRelX by remember { mutableIntStateOf(0) }
  var trigRelY by remember { mutableIntStateOf(0) }
  var panelRelX by remember { mutableIntStateOf(0) }
  var panelRelY by remember { mutableIntStateOf(0) }
  var unionWidthPx by remember { mutableIntStateOf(0) }
  var unionHeightPx by remember { mutableIntStateOf(0) }

  LaunchedEffect(expanded) {
    if (expanded) {
      mounted = true
    }
  }

  LaunchedEffect(mounted, expanded, quick, a11y.reduceMotion) {
    if (!mounted) return@LaunchedEffect
    if (a11y.reduceMotion) {
      physics.snap(expanded)
      frameTick++
      if (!expanded) {
        onPopupVisibleChange(false)
        mounted = false
      }
      return@LaunchedEffect
    }

    var lastNanos = 0L
    while (mounted) {
      val stillMoving = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now
        val moving = physics.step(
          goalOpen = expanded,
          rawDtSeconds = dt,
          quick = quick,
          reduceMotion = false,
        )
        frameTick++
        moving
      }
      if (!stillMoving) {
        if (!expanded && physics.isFullyClosed) {
          onPopupVisibleChange(false)
          mounted = false
        }
        break
      }
    }
  }

  if (!mounted) return

  val padXPx = with(density) { 28.dp.roundToPx() }
  val padYPx = with(density) { 32.dp.roundToPx() }
  val triggerWidthPx = with(density) { triggerWidthDp.roundToPx() }
  val triggerHeightPx = with(density) { triggerHeightDp.roundToPx() }
  val sideOffsetPx = with(density) { sideOffset.roundToPx() }
  val edgeMarginPx = with(density) { LiuliMenuDefaults.MarginFromScreenEdge.roundToPx() }
  val panelCornerPx = with(density) { panelCornerRadius.toPx() }

  val resolvedPanelW = if (panelWidthPx > 0) panelWidthPx else with(density) { LiuliMenuDefaults.MinWidth.roundToPx() }
  val resolvedPanelH = if (panelHeightPx > 0) panelHeightPx else with(density) { 180.dp.roundToPx() }

  val positionProvider = remember(side, sideOffsetPx, edgeMarginPx, resolvedPanelW, resolvedPanelH, padXPx, padYPx) {
    object : PopupPositionProvider {
      override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
      ): IntOffset {
        val menuPos = LiuliMenuDefaults.calculatePosition(
          anchorBounds = anchorBounds,
          windowSize = windowSize,
          popupContentSize = IntSize(resolvedPanelW, resolvedPanelH),
          side = side,
          sideOffsetPx = sideOffsetPx,
          edgeMarginPx = edgeMarginPx,
        )
        val minX = min(anchorBounds.left, menuPos.x) - padXPx
        val minY = min(anchorBounds.top, menuPos.y) - padYPx
        val maxX = max(anchorBounds.right, menuPos.x + resolvedPanelW) + padXPx
        val maxY = max(anchorBounds.bottom, menuPos.y + resolvedPanelH) + padYPx

        trigRelX = anchorBounds.left - minX
        trigRelY = anchorBounds.top - minY
        panelRelX = menuPos.x - minX
        panelRelY = menuPos.y - minY
        unionWidthPx = max(maxX - minX, 1)
        unionHeightPx = max(maxY - minY, 1)
        return IntOffset(minX, minY)
      }
    }
  }

  val safeTrigX = if (unionWidthPx > 0) trigRelX else padXPx
  val safeTrigY = if (unionHeightPx > 0) trigRelY else padYPx
  val safePanelX = if (unionWidthPx > 0) panelRelX else padXPx
  val safePanelY = if (unionHeightPx > 0) panelRelY else padYPx + triggerHeightPx + sideOffsetPx
  val canvasW = if (unionWidthPx > 0) unionWidthPx else max(triggerWidthPx, resolvedPanelW) + padXPx * 2
  val canvasH = if (unionHeightPx > 0) unionHeightPx else triggerHeightPx + sideOffsetPx + resolvedPanelH + padYPx * 2

  val alongY = side == LiuliMenuSide.Bottom || side == LiuliMenuSide.Top
  val tick = frameTick
  val geom = if (tick >= 0) {
    physics.computeGeometry(
      density = density.density,
      triggerCx = safeTrigX + triggerWidthPx * 0.5f,
      triggerCy = safeTrigY + triggerHeightPx * 0.5f,
      triggerWidthPx = triggerWidthPx.toFloat(),
      triggerHeightPx = triggerHeightPx.toFloat(),
      panelCx = safePanelX + resolvedPanelW * 0.5f,
      panelCy = safePanelY + resolvedPanelH * 0.5f,
      panelWidthPx = resolvedPanelW.toFloat(),
      panelHeightPx = resolvedPanelH.toFloat(),
      panelCornerPx = panelCornerPx,
      alongY = alongY,
    )
  } else {
    error("unreachable")
  }

  val panelClipShape = remember(geom.clipLeft, geom.clipTop, geom.clipRight, geom.clipBottom, geom.clipRadius, safePanelX, safePanelY) {
    object : Shape {
      override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val l = (geom.clipLeft - safePanelX).coerceIn(0f, size.width)
        val t = (geom.clipTop - safePanelY).coerceIn(0f, size.height)
        val r = (geom.clipRight - safePanelX).coerceIn(l, size.width)
        val b = (geom.clipBottom - safePanelY).coerceIn(t, size.height)
        return Outline.Rounded(
          RoundRect(
            left = l,
            top = t,
            right = r,
            bottom = b,
            cornerRadius = CornerRadius(geom.clipRadius, geom.clipRadius),
          )
        )
      }
    }
  }

  Popup(
    popupPositionProvider = positionProvider,
    onDismissRequest = onDismissRequest,
    properties = PopupProperties(
      focusable = true,
      dismissOnBackPress = true,
      dismissOnClickOutside = true,
      clippingEnabled = false,
    ),
  ) {
    LaunchedEffect(Unit) {
      withFrameNanos { }
      if (mounted) onPopupVisibleChange(true)
    }
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliIsDark provides (isDarkOverride ?: colors.isDark),
      LocalLiuliBackdropState provides effectiveBackdrop,
    ) {
      Box(
        modifier = Modifier
          .size(
            width = with(density) { canvasW.toDp() },
            height = with(density) { canvasH.toDp() },
          )
          .liuliStretchGlass(
            stateProvider = { geom.glass },
            blurRadius = 10.dp,
            backdrop = effectiveBackdrop,
          ),
      ) {
        // Trigger foreground fades & blurs away as the glass pours out of it (and returns on close)
        if (geom.triggerLabelAlpha > 0.01f) {
          val trigBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && geom.triggerLabelBlurPx >= 1.0f) {
            AndroidRenderEffect
              .createBlurEffect(geom.triggerLabelBlurPx, geom.triggerLabelBlurPx, Shader.TileMode.DECAL)
              .asComposeRenderEffect()
          } else {
            null
          }
          Box(
            modifier = Modifier
              .offset { IntOffset(safeTrigX, safeTrigY) }
              .size(width = triggerWidthDp, height = triggerHeightDp)
              .graphicsLayer {
                alpha = geom.triggerLabelAlpha
                renderEffect = trigBlur
              },
          ) {
            triggerOverlayContent()
          }
        }

        // Stationary menu list clipped cleanly to the pouring glass outline
        val contentBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && geom.contentBlurPx >= 1.5f) {
          remember(geom.contentBlurPx.toInt()) {
            AndroidRenderEffect
              .createBlurEffect(geom.contentBlurPx, geom.contentBlurPx, Shader.TileMode.DECAL)
              .asComposeRenderEffect()
          }
        } else {
          null
        }
        Box(
          modifier = Modifier
            .offset { IntOffset(safePanelX, safePanelY) }
            .onSizeChanged {
              panelWidthPx = it.width
              panelHeightPx = it.height
            }
            .graphicsLayer {
              clip = geom.contentAlpha > 0.01f && geom.contentAlpha < 0.99f
              shape = panelClipShape
            },
        ) {
          Box(
            modifier = Modifier.graphicsLayer {
              alpha = geom.contentAlpha
              renderEffect = contentBlur
            },
          ) {
            panelContent()
          }
        }
      }
    }
  }
}

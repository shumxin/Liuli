package io.github.shumxin.liuli.core.designsystem

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin dual-spring physics state machine replicating `liquid-glass`'s `MORPH` popup
 * (`GlassPopover` and `GlassDropdownMenu(over = Center | Edge)`):
 * - Press throws the trigger (`kick = 8 / weight = 8`, `throw = 80dp`, `openDelay = 0.10s`) before
 *   the surface unfolds out of it.
 * - Dominant axis leads on `open` (`omega = 30, zeta = 1`), cross axis follows on bouncy `cross`
 *   (`omega = 16, zeta = 0.58`), corners/frost/focus follow calmly (`calm`, `omega = 12, zeta = 1`),
 *   and `drop` (`60dp`, `dropDelay = 0.20s`, `omega = 9`) settles the panel into place.
 * - Closing (`closeSoft = true`): content fades quickly (`closeFade = 0.12s`), and the glass slides
 *   back into the trigger on one critically-damped spring (`omega = 14, zeta = 1`) slowing gently as
 *   it lands.
 */
internal class LiuliMorphPhysics {
  val openSpring = LiuliDampedSpring()
  val crossSpring = LiuliDampedSpring()
  val calmSpring = LiuliDampedSpring()
  val dropSpring = LiuliDampedSpring()
  val recoilSpring = LiuliDampedSpring()

  var contentOut: Float = 0f
    private set
  var pressGlow: Float = 0f
    private set

  private var pushed: Boolean = false
  private var waited: Float = 0f

  val isFullyClosed: Boolean
    get() = max(openSpring.value, max(crossSpring.value, calmSpring.value)) < 0.004f &&
      abs(recoilSpring.value) < 0.008f

  fun snap(open: Boolean) {
    val g = if (open) 1f else 0f
    openSpring.snapTo(g)
    crossSpring.snapTo(g)
    calmSpring.snapTo(g)
    dropSpring.snapTo(g)
    recoilSpring.snapTo(0f)
    contentOut = g
    pressGlow = 0f
    pushed = open
    waited = if (open) DROP_DELAY else 0f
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

    val paceScale = if (quick) {
      if (goalOpen) QUICK_OPEN_PACE else QUICK_CLOSE_PACE
    } else {
      1f
    }
    val dt = rawDtSeconds.coerceIn(0.001f, 0.05f) * paceScale
    val goal = if (goalOpen) 1f else 0f

    if (goalOpen && !pushed) {
      pushed = true
      pressGlow = 1f
      if (openSpring.value > 0.02f) {
        waited = max(OPEN_DELAY, DROP_DELAY)
      } else {
        waited = 0f
        recoilSpring.velocity += KICK / WEIGHT
      }
    }
    if (!goalOpen) {
      pushed = false
    }

    if (pressGlow > 0.004f) {
      pressGlow = (pressGlow - dt * 3.6f).coerceAtLeast(0f)
    } else {
      pressGlow = 0f
    }

    val held = goalOpen && waited < OPEN_DELAY
    if (goalOpen) waited += dt

    val m1 = held || openSpring.step(goal, if (goalOpen) OPEN_SPRING else CLOSE_SPRING, dt)
    val m2 = held || crossSpring.step(goal, if (goalOpen) CROSS_SPRING else CLOSE_SPRING, dt)
    val m3 = held || calmSpring.step(goal, if (goalOpen) CALM_SPRING else CLOSE_SPRING, dt)
    val falls = goalOpen && waited >= DROP_DELAY
    val m5 = (goalOpen && !falls) || dropSpring.step(if (falls) 1f else goal, if (goalOpen) DROP_SPRING else CLOSE_SPRING, dt)
    var m4 = recoilSpring.step(0f, if (goalOpen) RECOIL_SPRING else CLOSE_SPRING, dt)
    if (m4 && abs(recoilSpring.value) < 0.006f && abs(recoilSpring.velocity) < 0.02f) {
      recoilSpring.snapTo(0f)
      m4 = false
    }

    val follows = stretchSmoothstep(0f, CONTENT_FADE, calmSpring.value.coerceIn(0f, 1f))
    contentOut = if (!goalOpen) {
      min(follows, (contentOut - dt / CLOSE_FADE_SEC).coerceAtLeast(0f))
    } else {
      follows
    }

    if (!goalOpen && isFullyClosed) {
      snap(open = false)
      return false
    }

    return m1 || m2 || m3 || m4 || m5 || pressGlow > 0.004f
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
    fromBottom: Boolean,
  ): MorphLayoutGeometry {
    val way = if (fromBottom) -1f else 1f
    val thrown = (recoilSpring.value * 128f).toInt() / 128f
    val trigCyThrown = triggerCy + way * THROW_DP * density * thrown
    val trigHx = triggerWidthPx * 0.5f
    val trigHy = triggerHeightPx * 0.5f

    val tall = abs(panelHeightPx - triggerHeightPx) >= abs(panelWidthPx - triggerWidthPx)
    val lead = openSpring.value
    val follow = crossSpring.value
    val calm = calmSpring.value.coerceIn(0f, 1f)
    val leadClamped = lead.coerceIn(0f, 1f)

    val hx = max(stretchLerp(trigHx, panelWidthPx * 0.5f, if (tall) follow else lead), 2f)
    val hy = max(stretchLerp(trigHy, panelHeightPx * 0.5f, if (tall) lead else follow), 2f)
    val cx = stretchLerp(triggerCx, panelCx, if (tall) follow else lead)
    val dropLag = leadClamped - min(dropSpring.value, leadClamped)
    val cy = stretchLerp(trigCyThrown, panelCy, if (tall) lead else follow) - way * DROP_DP * density * dropLag

    val r = min(
      stretchLerp(min(hx, hy), panelCornerPx, stretchSmoothstep(CORNERS_FROM, 1f, calm)),
      min(hx, hy),
    )

    val fx = hx / max(panelWidthPx * 0.5f, 1f)
    val fy = hy / max(panelHeightPx * 0.5f, 1f)
    val even = sqrt(max(fx * fy, 0.0001f))
    val zoomX = (even * (fx / max(even, 0.01f)).coerceIn(1f / MAX_STRETCH, MAX_STRETCH)).coerceIn(0.15f, 1.35f)
    val zoomY = (even * (fy / max(even, 0.01f)).coerceIn(1f / MAX_STRETCH, MAX_STRETCH)).coerceIn(0.15f, 1.35f)

    val cardMix = stretchSmoothstep(FROST_FROM, FROST_TO, calm)
    val outFactor = stretchSmoothstep(0f, 48f * density, 2f * max(hx - trigHx, hy - trigHy))
    val contentBlurPx = CONTENT_BLUR_DP * density * (1f - calm)
    val triggerLabelAlpha = (1f - stretchSmoothstep(0f, LABEL_OUT, leadClamped)).coerceIn(0f, 1f)

    return MorphLayoutGeometry(
      glass = LiuliStretchGlassState(
        triggerCx = triggerCx,
        triggerCy = trigCyThrown,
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
        panelActive = 2f, // Single morphing glass body
        cardMix = cardMix,
        shadowStrength = stretchLerp(0.55f, 1f, outFactor),
        pressGlow = pressGlow,
      ),
      contentAlpha = contentOut,
      contentScaleX = zoomX,
      contentScaleY = zoomY,
      contentOffsetX = cx - panelCx,
      contentOffsetY = cy - panelCy,
      contentBlurPx = contentBlurPx,
      triggerLabelAlpha = triggerLabelAlpha,
      triggerThrowY = trigCyThrown - triggerCy,
      clipLeft = cx - hx,
      clipTop = cy - hy,
      clipRight = cx + hx,
      clipBottom = cy + hy,
      clipRadius = r,
    )
  }

  companion object {
    const val WEIGHT = 8f
    const val KICK = 8f
    const val THROW_DP = 80f
    const val DROP_DP = 60f
    const val OPEN_DELAY = 0.10f
    const val DROP_DELAY = 0.20f
    const val CORNERS_FROM = 0.30f
    const val FROST_FROM = 0f
    const val FROST_TO = 0.05f
    const val LABEL_OUT = 0.02f
    const val CONTENT_FADE = 0.75f
    const val CONTENT_BLUR_DP = 5.5f
    const val CLOSE_FADE_SEC = 0.12f
    const val MAX_STRETCH = 1.06f
    const val QUICK_OPEN_PACE = 1.85f
    const val QUICK_CLOSE_PACE = 1.50f

    private val OPEN_SPRING = LiuliSpringParams(omega = 30f, zeta = 1.0f)
    private val CROSS_SPRING = LiuliSpringParams(omega = 16f, zeta = 0.58f)
    private val CALM_SPRING = LiuliSpringParams(omega = 12f, zeta = 1.0f)
    private val DROP_SPRING = LiuliSpringParams(omega = 9f, zeta = 1.0f)
    private val CLOSE_SPRING = LiuliSpringParams(omega = 14f, zeta = 1.0f)
    private val RECOIL_SPRING = LiuliSpringParams(
      omega = 17.5f / sqrt(WEIGHT.toDouble()).toFloat(),
      zeta = 0.6f,
    )
  }
}

internal data class MorphLayoutGeometry(
  val glass: LiuliStretchGlassState,
  val contentAlpha: Float,
  val contentScaleX: Float,
  val contentScaleY: Float,
  val contentOffsetX: Float,
  val contentOffsetY: Float,
  val contentBlurPx: Float,
  val triggerLabelAlpha: Float,
  val triggerThrowY: Float,
  val clipLeft: Float,
  val clipTop: Float,
  val clipRight: Float,
  val clipBottom: Float,
  val clipRadius: Float,
)

/**
 * Placement of a [LiuliMorphPopup] over its trigger button (`center` or `edge`).
 */
internal enum class LiuliMorphPlacement {
  Center,
  TopEdge,
  BottomEdge,
}

/**
 * Unified single-canvas Morph Popup (`GlassPopover` & `GlassDropdownMenu(over = Center | Edge)`):
 * the trigger glass throws, then unfolds on dual springs (`open` + bouncy `cross` + `calm` + `drop`)
 * into the frosted card directly over the trigger, bringing its content smoothly into focus out of
 * a soft blur; closing fades content first and glides the glass calmly back into the trigger pill.
 */
@Composable
internal fun LiuliMorphPopup(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  onPopupVisibleChange: (Boolean) -> Unit,
  onMorphLanded: () -> Unit = {},
  triggerWidthDp: Dp,
  triggerHeightDp: Dp,
  placement: LiuliMorphPlacement = LiuliMorphPlacement.Center,
  horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
  fromBottom: Boolean = true,
  panelCornerRadius: Dp = 24.dp,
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

  val physics = remember { LiuliMorphPhysics() }
  var mounted by remember { mutableStateOf(expanded) }
  var frameTick by remember { mutableIntStateOf(0) }
  var panelWidthPx by remember { mutableIntStateOf(0) }
  var panelHeightPx by remember { mutableIntStateOf(0) }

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
        onMorphLanded()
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
          onMorphLanded()
        }
        break
      }
    }
  }

  if (!mounted) return

  val padXDp = 32.dp
  val padYDp = 64.dp
  val padXPx = with(density) { padXDp.toPx() }
  val padYPx = with(density) { padYDp.toPx() }
  val triggerWidthPx = with(density) { triggerWidthDp.toPx() }
  val triggerHeightPx = with(density) { triggerHeightDp.toPx() }
  val panelCornerPx = with(density) { panelCornerRadius.toPx() }

  val resolvedPanelW = if (panelWidthPx > 0) panelWidthPx.toFloat() else max(triggerWidthPx, with(density) { 200.dp.toPx() })
  val resolvedPanelH = if (panelHeightPx > 0) panelHeightPx.toFloat() else max(triggerHeightPx * 3f, with(density) { 168.dp.toPx() })

  // Compute trigger position relative to the panel's top-left
  val trigRelX = when (horizontalAlignment) {
    Alignment.Start -> 0f
    Alignment.End -> resolvedPanelW - triggerWidthPx
    else -> (resolvedPanelW - triggerWidthPx) * 0.5f
  }
  val trigRelY = when (placement) {
    LiuliMorphPlacement.Center -> (resolvedPanelH - triggerHeightPx) * 0.5f
    LiuliMorphPlacement.TopEdge -> 0f
    LiuliMorphPlacement.BottomEdge -> resolvedPanelH - triggerHeightPx
  }

  val panelCx = padXPx + resolvedPanelW * 0.5f
  val panelCy = padYPx + resolvedPanelH * 0.5f
  val triggerCx = padXPx + trigRelX + triggerWidthPx * 0.5f
  val triggerCy = padYPx + trigRelY + triggerHeightPx * 0.5f

  val tick = frameTick
  val geom = if (tick >= 0) {
    physics.computeGeometry(
      density = density.density,
      triggerCx = triggerCx,
      triggerCy = triggerCy,
      triggerWidthPx = triggerWidthPx,
      triggerHeightPx = triggerHeightPx,
      panelCx = panelCx,
      panelCy = panelCy,
      panelWidthPx = resolvedPanelW,
      panelHeightPx = resolvedPanelH,
      panelCornerPx = panelCornerPx,
      fromBottom = fromBottom,
    )
  } else {
    error("unreachable")
  }

  val positionProvider = remember(padXPx, padYPx, trigRelX, trigRelY) {
    val offX = (padXPx + trigRelX).toInt()
    val offY = (padYPx + trigRelY).toInt()
    object : PopupPositionProvider {
      override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
      ): IntOffset = IntOffset(anchorBounds.left - offX, anchorBounds.top - offY)
    }
  }

  val clipShape = remember(geom.clipLeft, geom.clipTop, geom.clipRight, geom.clipBottom, geom.clipRadius) {
    object : Shape {
      override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val l = (geom.clipLeft - padXPx).coerceAtLeast(0f)
        val t = (geom.clipTop - padYPx).coerceAtLeast(0f)
        val r = (geom.clipRight - padXPx).coerceAtLeast(l + 1f)
        val b = (geom.clipBottom - padYPx).coerceAtLeast(t + 1f)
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
          .liuliStretchGlass(
            stateProvider = { geom.glass },
            blurRadius = 10.dp,
            backdrop = effectiveBackdrop,
          )
          .padding(horizontal = padXDp, vertical = padYDp),
      ) {
        // Brief trigger foreground label during initial 100ms throw before fading away
        if (geom.triggerLabelAlpha > 0.02f) {
          Box(
            modifier = Modifier
              .align(
                when (placement) {
                  LiuliMorphPlacement.Center -> when (horizontalAlignment) {
                    Alignment.Start -> Alignment.CenterStart
                    Alignment.End -> Alignment.CenterEnd
                    else -> Alignment.Center
                  }
                  LiuliMorphPlacement.TopEdge -> when (horizontalAlignment) {
                    Alignment.Start -> Alignment.TopStart
                    Alignment.End -> Alignment.TopEnd
                    else -> Alignment.TopCenter
                  }
                  LiuliMorphPlacement.BottomEdge -> when (horizontalAlignment) {
                    Alignment.Start -> Alignment.BottomStart
                    Alignment.End -> Alignment.BottomEnd
                    else -> Alignment.BottomCenter
                  }
                }
              )
              .graphicsLayer {
                alpha = geom.triggerLabelAlpha
                translationY = geom.triggerThrowY
              },
          ) {
            triggerOverlayContent()
          }
        }

        // Panel content clipped to the morphing rounded glass, coming smoothly into focus
        val blurEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && geom.contentBlurPx >= 1.5f) {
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
            .onSizeChanged {
              panelWidthPx = it.width
              panelHeightPx = it.height
            }
            .graphicsLayer {
              clip = geom.contentAlpha > 0.01f && geom.contentAlpha < 0.99f
              shape = clipShape
            },
        ) {
          Box(
            modifier = Modifier.graphicsLayer {
              alpha = geom.contentAlpha
              scaleX = geom.contentScaleX
              scaleY = geom.contentScaleY
              translationX = geom.contentOffsetX
              translationY = geom.contentOffsetY
              renderEffect = blurEffect
            },
          ) {
            panelContent()
          }
        }
      }
    }
  }
}

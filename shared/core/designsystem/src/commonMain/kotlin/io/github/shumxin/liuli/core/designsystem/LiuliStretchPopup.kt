package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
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
 * Recorded physics frame enabling exact reverse-rewind closing (`glass-popup.tsx` `rec[]`).
 */
@Immutable
internal data class LiuliStretchFrame(
  val t: Float,
  val open: Float,
  val bridge: Float,
  val recoil: Float,
  val reveal: Float,
  val snapped: Boolean,
)

/**
 * Pure-Kotlin spring & frame-recorder state machine replicating `liquid-glass`'s `GOOEY` Stretch
 * popup physics:
 * - Opening: panel emerges from inside the trigger while a liquid glass neck stretches, thins into
 *   a thread (`detachAt = 0.10`, `snapSpeed = 5.6`), and snaps apart with recoil + staggered item reveal.
 * - Closing: replays the exact recorded opening frames backwards at `26 / 11 ≈ 2.36×` pace while
 *   items fade out ahead of the glass (`70ms`), visibly re-forming the liquid neck and melting back
 *   into one unified trigger body.
 * - Mid-flight reversal: re-opening while rewinding resumes smoothly from the exact current frame.
 */
internal class LiuliStretchPhysics {
  val openSpring = LiuliDampedSpring()
  val bridgeSpring = LiuliDampedSpring()
  val recoilSpring = LiuliDampedSpring()

  var reveal: Float = 0f
    private set
  var listOut: Float = 0f
    private set
  var pressGlow: Float = 0f
    private set
  var joined: Boolean = false
    private set

  private var wasJoined: Boolean = false
  private var pushed: Boolean = false
  private var snapped: Boolean = false
  private val recorded = ArrayList<LiuliStretchFrame>(128)
  private var recTime: Float = 0f
  private var rewindTime: Float? = null

  /** Whether the popup is completely closed and ready to unmount. */
  val isFullyClosed: Boolean
    get() = rewindTime == null && openSpring.value <= 0.004f && listOut <= 0.001f

  fun snap(open: Boolean) {
    val g = if (open) 1f else 0f
    openSpring.snapTo(g)
    bridgeSpring.snapTo(0f)
    recoilSpring.snapTo(0f)
    reveal = if (open) 99f else 0f
    listOut = g
    pressGlow = 0f
    joined = false
    wasJoined = false
    pushed = open
    snapped = open
    recorded.clear()
    recTime = 0f
    rewindTime = null
  }

  /**
   * Advances physics by [rawDtSeconds] toward [goalOpen] (`true` = open, `false` = close).
   * Returns `true` while any spring, rewind, or item stagger is still actively animating.
   */
  fun step(
    goalOpen: Boolean,
    rawDtSeconds: Float,
    itemCount: Int,
    quick: Boolean,
    reduceMotion: Boolean,
    currentlyJoined: Boolean,
  ): Boolean {
    if (reduceMotion) {
      snap(goalOpen)
      return false
    }
    joined = currentlyJoined

    val paceScale = if (quick) {
      if (goalOpen) QUICK_OPEN_PACE else QUICK_CLOSE_PACE
    } else {
      1f
    }
    val dt = (rawDtSeconds.coerceIn(0.001f, 0.05f)) * paceScale

    // Opening flash lift when freshly starting from shut
    if (goalOpen && openSpring.value <= 0.004f && !pushed) {
      recorded.clear()
      recTime = 0f
      pressGlow = 1f
    }
    if (pressGlow > 0.004f) {
      pressGlow = (pressGlow - dt * 3.8f).coerceAtLeast(0f)
    } else {
      pressGlow = 0f
    }

    // Begin exact reverse-rewind when closing after a recorded opening
    if (!goalOpen && rewindTime == null && recorded.size > 1 && openSpring.value > 0.004f) {
      val shown = itemCount * ITEMS_GAP + ITEMS_FADE
      var idx = recorded.lastIndex
      while (idx > 0) {
        val f = recorded[idx]
        val rested = f.open >= 0.995f && f.bridge <= 0.02f && f.reveal >= shown
        if (!rested) break
        idx--
      }
      rewindTime = recorded[min(idx + 1, recorded.lastIndex)].t
    }

    // Re-opened mid-rewind: truncate future frames and resume smoothly from this exact frame
    if (goalOpen && rewindTime != null) {
      val at = rewindTime!!
      while (recorded.isNotEmpty() && recorded.last().t > at) {
        recorded.removeAt(recorded.lastIndex)
      }
      recTime = at
      rewindTime = null
      openSpring.velocity = 0f
      bridgeSpring.velocity = 0f
      recoilSpring.velocity = 0f
      pushed = openSpring.value > 0.02f
    }

    // Active reverse-rewind playback
    val rw = rewindTime
    if (rw != null) {
      val nextRw = rw - dt * (CLOSE_SPEED / OPEN_SPEED)
      if (nextRw <= 0f) {
        snap(open = false)
        return false
      }
      rewindTime = nextRw
      var j = recorded.size - 2
      while (j > 0 && recorded[j].t > nextRw) j--
      val f0 = recorded[j]
      val f1 = recorded[j + 1]
      val u = ((nextRw - f0.t) / max(f1.t - f0.t, 1e-4f)).coerceIn(0f, 1f)
      openSpring.value = stretchLerp(f0.open, f1.open, u)
      bridgeSpring.value = stretchLerp(f0.bridge, f1.bridge, u)
      recoilSpring.value = stretchLerp(f0.recoil, f1.recoil, u)
      openSpring.velocity = 0f
      bridgeSpring.velocity = 0f
      recoilSpring.velocity = 0f
      snapped = f0.snapped
      wasJoined = joined
      reveal = stretchLerp(f0.reveal, f1.reveal, u)
      listOut = (listOut - dt / LIST_OUT_SEC).coerceAtLeast(0f)
      return true
    }

    // Forward spring integration (exact GOOEY constants from liquid-glass/engine.ts)
    val goal = if (goalOpen) 1f else 0f
    val kick = KICK / WEIGHT
    val m1 = openSpring.step(
      target = goal,
      params = if (goalOpen) OPEN_SPRING else CLOSE_FALLBACK_SPRING,
      dtSeconds = dt,
    )
    val attached = if (goalOpen) openSpring.value < DETACH_AT else true
    val bridgeParams = when {
      attached || !goalOpen -> ATTACH_SPRING
      snapped -> LET_GO_SPRING
      else -> SNAP_SPRING
    }
    val m2 = bridgeSpring.step(if (attached) 1f else 0f, bridgeParams, dt)

    if (goalOpen && !pushed && openSpring.value > 0.02f) {
      pushed = true
      recoilSpring.velocity += kick * 0.5f
    }
    if (!goalOpen) {
      pushed = false
      snapped = false
    }
    if (wasJoined && !joined && goalOpen && !snapped) {
      snapped = true
      recoilSpring.velocity += kick
    }
    if (!wasJoined && joined && !goalOpen) {
      recoilSpring.velocity += kick * 0.5f
    }
    wasJoined = joined

    var m3 = recoilSpring.step(0f, RECOIL_SPRING, dt)
    if (m3 && abs(recoilSpring.value) < 0.006f && abs(recoilSpring.velocity) < 0.02f) {
      recoilSpring.snapTo(0f)
      m3 = false
    }

    // Staggered item reveal (starts once open > 0.85; fades out swiftly in 70ms when closing)
    val itemsMoving: Boolean
    if (goalOpen) {
      listOut = 1f
      if (openSpring.value > ITEMS_AT) {
        reveal = min(reveal + dt, 99f)
      }
      val totalReveal = itemCount * ITEMS_GAP + ITEMS_FADE
      itemsMoving = reveal < totalReveal
    } else {
      listOut = (listOut - dt / LIST_OUT_SEC).coerceAtLeast(0f)
      if (listOut <= 0.001f) reveal = 0f
      itemsMoving = listOut > 0.001f
    }

    if (!goalOpen && openSpring.value < 0.004f && !itemsMoving) {
      snap(open = false)
      return false
    }

    val moving = m1 || m2 || m3 || itemsMoving || pressGlow > 0.004f
    if (goalOpen && moving && recorded.size < 600) {
      recTime += dt
      recorded.add(
        LiuliStretchFrame(
          t = recTime,
          open = openSpring.value,
          bridge = bridgeSpring.value,
          recoil = recoilSpring.value,
          reveal = reveal,
          snapped = snapped,
        )
      )
    }
    return moving
  }

  /** Per-item arrival progress (`0..1`) matching `glass-popup.tsx` `--glass-in`. */
  fun itemRevealProgress(index: Int): Float {
    val raw = (reveal - index * ITEMS_GAP) / ITEMS_FADE
    return raw.coerceIn(0f, 1f)
  }

  /**
   * Computes live metaball geometry & trigger sway for the current frame.
   */
  fun computeGeometry(
    density: Float,
    triggerLeftPx: Float,
    padTopPx: Float,
    triggerWidthPx: Float,
    triggerHeightPx: Float,
    gapPx: Float,
    panelLeftPx: Float,
    panelWidthPx: Float,
    panelHeightPx: Float,
    panelCornerPx: Float,
  ): StretchLayoutGeometry {
    val b = bridgeSpring.value.coerceIn(0f, 1.1f)
    val rc = (recoilSpring.value * 128f).toInt() / 128f
    val y = openSpring.value.coerceIn(-0.04f, 1.08f)
    val t = y.coerceIn(0f, 1f)
    val hold = b * stretchSmoothstep(0f, 0.6f, t)

    val baseTrigCx = triggerLeftPx + triggerWidthPx * 0.5f
    val baseTrigCy = padTopPx + triggerHeightPx * 0.5f
    val baseTrigHx = triggerWidthPx * 0.5f
    val baseTrigHy = triggerHeightPx * 0.5f

    val triggerSagPx = TRIGGER_SAG_DP * density
    val trigCy = baseTrigCy + triggerSagPx * hold
    val trigHx = (baseTrigHx - 1.5f * density * hold + 3.2f * density * rc).coerceAtLeast(4f)
    val trigHy = (baseTrigHy + 1.0f * density * hold - 2.0f * density * rc).coerceAtLeast(4f)

    val edge = padTopPx + triggerHeightPx
    val panelNearRest = edge + gapPx
    val panelFarRest = panelNearRest + max(panelHeightPx, triggerHeightPx)
    val neckPullPx = NECK_PULL_DP * density

    val near = stretchLerp(
      edge - 6f * density,
      panelNearRest - neckPullPx * b,
      stretchSmoothstep(0f, NEAR_EDGE, t),
    )
    val far = stretchLerp(edge - 1f * density, panelFarRest, y)
    val panelHx = (stretchLerp(triggerWidthPx * 0.30f, panelWidthPx * 0.5f, y) * (1f - 0.012f * rc)).coerceAtLeast(1f)
    val panelHy = max(abs(far - near) * 0.5f, 0.5f)
    val panelCy = (near + far) * 0.5f
    val panelRestCx = panelLeftPx + panelWidthPx * 0.5f
    val panelCx = stretchLerp(baseTrigCx, panelRestCx, t)

    val small = 1f - stretchSmoothstep(2.0f, 2.4f, triggerWidthPx / max(triggerHeightPx, 1f))
    val baseNeckSoftPx = stretchLerp(NECK_SOFTNESS_DP, SMALL_NECK_SOFTNESS_DP, small) * density
    val stickOut = far - edge
    val neckSoftness = max(baseNeckSoftPx * b * stretchSmoothstep(0f, 90f * density, stickOut), 0.05f)
    val neckWidth = max(
      triggerWidthPx * stretchLerp(0.20f, 0.60f, b.coerceIn(0f, 1f)),
      small * triggerHeightPx * stretchLerp(0.6f, 1.2f, b.coerceIn(0f, 1f)),
    )
    val currentGap = max(near - (trigCy + trigHy), 0f)
    val isCurrentlyJoined = neckSoftness > 2f * currentGap

    val panelRadius = min(
      stretchLerp(panelCornerPx, panelCornerPx * 1.8f, b.coerceIn(0f, 1f)),
      min(panelHx, panelHy),
    )
    val cardMix = (1f - stretchSmoothstep(0f, 0.35f, b.coerceIn(0f, 1f))) * stretchSmoothstep(0.35f, 0.80f, t)
    val outFactor = stretchSmoothstep(0f, 48f * density, stickOut)
    val panelActive = if (y > 0.002f && stickOut > 0.5f) 1f else 0f

    val swayY = trigCy - baseTrigCy
    val swayScaleX = (1f + (3.2f * density * rc - 1.5f * density * hold) / max(baseTrigHx, 1f)).coerceIn(0.88f, 1.12f)
    val swayScaleY = (1f + (1.0f * density * hold - 2.0f * density * rc) / max(baseTrigHy, 1f)).coerceIn(0.88f, 1.12f)

    return StretchLayoutGeometry(
      glass = LiuliStretchGlassState(
        triggerCx = baseTrigCx,
        triggerCy = trigCy,
        triggerHx = trigHx,
        triggerHy = trigHy,
        triggerRadius = min(trigHx, trigHy),
        panelCx = panelCx,
        panelCy = panelCy,
        panelHx = panelHx,
        panelHy = panelHy,
        panelRadius = panelRadius,
        neckSoftness = neckSoftness,
        neckWidth = neckWidth,
        panelActive = panelActive,
        cardMix = cardMix,
        shadowStrength = stretchLerp(0.55f, 1.0f, outFactor),
        pressGlow = pressGlow,
      ),
      joined = isCurrentlyJoined,
      triggerSwayY = swayY,
      triggerScaleX = swayScaleX,
      triggerScaleY = swayScaleY,
    )
  }

  companion object {
    const val WEIGHT = 6f
    const val OPEN_SPEED = 11f
    const val CLOSE_SPEED = 26f
    const val DETACH_AT = 0.10f
    const val SNAP_SPEED = 5.6f
    const val NECK_SOFTNESS_DP = 50f
    const val SMALL_NECK_SOFTNESS_DP = 14f
    const val NECK_PULL_DP = 11f
    const val KICK = 6f
    const val RECOIL_SPEED = 4f
    const val TRIGGER_SAG_DP = 6f
    const val NEAR_EDGE = 0.30f
    const val ITEMS_AT = 0.85f
    const val ITEMS_GAP = 0.06f
    const val ITEMS_FADE = 0.22f
    const val LIST_OUT_SEC = 0.07f
    const val QUICK_OPEN_PACE = 1.9f
    const val QUICK_CLOSE_PACE = 1.45f

    private val OPEN_SPRING = LiuliSpringParams(omega = OPEN_SPEED, zeta = 1.0f)
    private val CLOSE_FALLBACK_SPRING = LiuliSpringParams(omega = CLOSE_SPEED, zeta = 0.7f)
    private val ATTACH_SPRING = LiuliSpringParams(omega = 28f, zeta = 1.0f)
    private val LET_GO_SPRING = LiuliSpringParams(omega = 16f, zeta = 1.0f)
    private val SNAP_SPRING = LiuliSpringParams(omega = SNAP_SPEED, zeta = 1.0f)
    private val RECOIL_SPRING = LiuliSpringParams(
      omega = RECOIL_SPEED / sqrt(WEIGHT.toDouble()).toFloat(),
      zeta = 0.999f,
    )
  }
}

internal data class StretchLayoutGeometry(
  val glass: LiuliStretchGlassState,
  val joined: Boolean,
  val triggerSwayY: Float,
  val triggerScaleX: Float,
  val triggerScaleY: Float,
)

internal fun stretchLerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun stretchSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
  val t = ((x - edge0) / max(edge1 - edge0, 1e-5f)).coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

/**
 * Scope passed to [LiuliStretchPopup]'s list content so each option item staggers smoothly in
 * after the liquid neck snaps (`open > 0.85`) and fades swiftly ahead of the glass when closing.
 */
internal class LiuliStretchPopupScope(
  val listAlpha: Float,
  private val physics: LiuliStretchPhysics,
) {
  fun itemProgress(index: Int): Float = physics.itemRevealProgress(index)
}

/**
 * Unified single-canvas Gooey Stretch Popup (`GlassSelect` / Stretch `GlassDropdownMenu` motion):
 * mounts a cross-window `Popup` positioned directly over the trigger so one single AGSL metaball
 * shader renders `[trigger ∪ liquid neck ∪ dropdown panel]` with zero seam, authentic thinning
 * neck snap, trigger sag, and exact reverse-rewind closing.
 */
@Composable
internal fun LiuliStretchPopup(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  onPopupVisibleChange: (Boolean) -> Unit,
  triggerWidthDp: Dp,
  triggerHeightDp: Dp,
  itemCount: Int,
  gapDp: Dp = 12.dp,
  panelCornerRadius: Dp = 24.dp,
  horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
  matchTriggerWidth: Boolean = true,
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = null,
  triggerOverlayContent: @Composable () -> Unit,
  panelContent: @Composable LiuliStretchPopupScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility
  val isDarkOverride = LocalLiuliIsDark.current
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliWindowBackdropState.current ?: LocalLiuliBackdropState.current

  val physics = remember { LiuliStretchPhysics() }
  var mounted by remember { mutableStateOf(expanded) }
  var frameTick by remember { mutableIntStateOf(0) }
  var panelWidthPx by remember { mutableIntStateOf(0) }
  var panelHeightPx by remember { mutableIntStateOf(0) }
  var latestJoined by remember { mutableStateOf(false) }

  LaunchedEffect(expanded) {
    if (expanded) {
      mounted = true
    }
  }

  LaunchedEffect(mounted, expanded, quick, a11y.reduceMotion, itemCount) {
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
          itemCount = itemCount,
          quick = quick,
          reduceMotion = false,
          currentlyJoined = latestJoined,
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

  val padXDp = 24.dp
  val padTopDp = 20.dp
  val padBottomDp = 44.dp
  val padXPx = with(density) { padXDp.toPx() }
  val padTopPx = with(density) { padTopDp.toPx() }
  val triggerWidthPx = with(density) { triggerWidthDp.toPx() }
  val triggerHeightPx = with(density) { triggerHeightDp.toPx() }
  val gapPx = with(density) { gapDp.toPx() }
  val panelCornerPx = with(density) { panelCornerRadius.toPx() }

  val resolvedPanelWidthPx = if (matchTriggerWidth) {
    triggerWidthPx
  } else if (panelWidthPx > 0) {
    panelWidthPx.toFloat()
  } else {
    max(triggerWidthPx, with(density) { 184.dp.toPx() })
  }
  val unionContentWidthPx = max(triggerWidthPx, resolvedPanelWidthPx)
  val triggerOffsetInUnionPx = when (horizontalAlignment) {
    Alignment.Start -> 0f
    Alignment.End -> (unionContentWidthPx - triggerWidthPx).coerceAtLeast(0f)
    else -> ((unionContentWidthPx - triggerWidthPx) * 0.5f).coerceAtLeast(0f)
  }
  val panelOffsetInUnionPx = when (horizontalAlignment) {
    Alignment.Start -> 0f
    Alignment.End -> (unionContentWidthPx - resolvedPanelWidthPx).coerceAtLeast(0f)
    else -> ((unionContentWidthPx - resolvedPanelWidthPx) * 0.5f).coerceAtLeast(0f)
  }

  // Read frameTick so draw-phase geometry and sway stay synchronized at 60/120fps
  val tick = frameTick
  val layoutGeom = if (tick >= 0) {
    physics.computeGeometry(
      density = density.density,
      triggerLeftPx = padXPx + triggerOffsetInUnionPx,
      padTopPx = padTopPx,
      triggerWidthPx = triggerWidthPx,
      triggerHeightPx = triggerHeightPx,
      gapPx = gapPx,
      panelLeftPx = padXPx + panelOffsetInUnionPx,
      panelWidthPx = resolvedPanelWidthPx,
      panelHeightPx = if (panelHeightPx > 0) panelHeightPx.toFloat() else (itemCount.coerceIn(1, 7) * with(density) { 42.dp.toPx() }),
      panelCornerPx = panelCornerPx,
    )
  } else {
    error("unreachable")
  }
  latestJoined = layoutGeom.joined

  val positionProvider = remember(padXPx, padTopPx, triggerOffsetInUnionPx) {
    val offX = (padXPx + triggerOffsetInUnionPx).toInt()
    val offY = padTopPx.toInt()
    object : PopupPositionProvider {
      override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
      ): IntOffset = IntOffset(anchorBounds.left - offX, anchorBounds.top - offY)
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
      // Wait one frame after the Popup window attaches before hiding the underlying resting trigger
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
            stateProvider = { layoutGeom.glass },
            blurRadius = 9.dp,
            backdrop = effectiveBackdrop,
          )
          .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
      ) {
        Column(horizontalAlignment = horizontalAlignment) {
          // Trigger foreground (sags and stretches seamlessly with the metaball trigger glass)
          Box(
            modifier = Modifier
              .width(triggerWidthDp)
              .height(triggerHeightDp)
              .graphicsLayer {
                translationY = layoutGeom.triggerSwayY
                scaleX = layoutGeom.triggerScaleX
                scaleY = layoutGeom.triggerScaleY
              },
            contentAlignment = Alignment.Center,
          ) {
            triggerOverlayContent()
          }

          Spacer(Modifier.height(gapDp))

          // Panel list content (staggers in after neck snap, fades swiftly ahead of glass on close)
          val scope = LiuliStretchPopupScope(
            listAlpha = physics.listOut,
            physics = physics,
          )
          Box(
            modifier = Modifier
              .then(if (matchTriggerWidth) Modifier.width(triggerWidthDp) else Modifier)
              .onSizeChanged {
                panelWidthPx = it.width
                panelHeightPx = it.height
              }
              .graphicsLayer {
                alpha = scope.listAlpha
              },
          ) {
            panelContent(scope)
          }
        }
      }
    }
  }
}

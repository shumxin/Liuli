package io.github.shumxin.liuli.core.designsystem

import io.github.shumxin.liuli.core.model.liuliPlatformSdkInt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliOpticsSpec
import io.github.shumxin.liuli.core.model.LiuliRenderTier
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.liuliShaderCompileFailed
import io.github.shumxin.liuli.core.optics.liuliTabsLensEffect
import io.github.shumxin.liuli.core.optics.LocalInsideLiuli
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class LiuliSlideState {
  Idle,
  Pending,
  Success,
}

/**
 * Track & thumb size scale aligned with Liquid Glass SlideToConfirm
 * (`sm`: 40dp, `md`: 48dp, `lg`: 56dp, `xl`: 96dp; 4dp thumb inset).
 */
enum class LiuliSlideSize(
  val trackHeight: Dp,
  val thumbSize: Dp,
  val fontSize: TextUnit,
  val iconSize: Dp,
) {
  Sm(trackHeight = 40.dp, thumbSize = 32.dp, fontSize = 13.sp, iconSize = 16.dp),
  Md(trackHeight = 48.dp, thumbSize = 40.dp, fontSize = 14.sp, iconSize = 18.dp),
  Lg(trackHeight = 56.dp, thumbSize = 48.dp, fontSize = 15.sp, iconSize = 20.dp),
  Xl(trackHeight = 96.dp, thumbSize = 88.dp, fontSize = 20.sp, iconSize = 32.dp),
}

internal val SLIDE_TAIL_SPRING = LiuliSpringParams(omega = 17f, zeta = 0.8f)
internal val SLIDE_DRAW_SPRING = LiuliSpringParams(omega = 13.4f, zeta = 1.0f)
internal val SLIDE_HOME_SPRING = LiuliSpringParams(omega = 22f, zeta = 0.75f)
internal val SLIDE_DISSOLVE_SPRING = LiuliSpringParams(omega = 40f, zeta = 1.0f)
internal val SLIDE_MORPH_SPRING = LiuliSpringParams(omega = 20f, zeta = 1.0f)
internal val SLIDE_SWAP_SPRING = LiuliSpringParams(omega = 30f, zeta = 1.0f)
internal val SLIDE_POP_X_SPRING = LiuliSpringParams(omega = 15.8f, zeta = 0.42f)
internal val SLIDE_POP_Y_SPRING = LiuliSpringParams(omega = 18.2f, zeta = 0.48f)
internal val SLIDE_FLASH_SPRING = LiuliSpringParams(omega = 10.5f, zeta = 0.95f)

internal const val SLIDE_DEFAULT_THRESHOLD = 0.9f
internal const val SLIDE_FLICK_MIN_PROGRESS = 0.5f
internal const val SLIDE_FLICK_SPEED_PX_PER_MS = 0.6f
internal const val SLIDE_SWELL = 0.12f
internal const val SLIDE_STRETCH_W = 0.20f
internal const val SLIDE_STRETCH_H = 0.12f
internal const val SLIDE_DRAWN_COLLAPSE = 0.92f
internal const val SLIDE_SWAP_MIN_SCALE = 0.25f

internal fun resolveSlideThumbGlassAlpha(
  pressProgress: Float,
  dissolve: Float,
  hasAgslLens: Boolean,
): Float {
  if (!hasAgslLens) return 1f
  val frostAlpha = ((0.42f - pressProgress.coerceIn(0f, 1f)) / 0.42f).coerceIn(0f, 1f)
  return max(frostAlpha, dissolve.coerceIn(0f, 1f))
}

internal fun resolveSlideCustomIconScale(swap: Float): Float {
  val v = swap.coerceIn(0f, 1f)
  return 1f + (SLIDE_SWAP_MIN_SCALE - 1f) * v
}

internal fun resolveSlideCheckScale(swap: Float): Float {
  val v = swap.coerceIn(0f, 1f)
  return SLIDE_SWAP_MIN_SCALE + (1f - SLIDE_SWAP_MIN_SCALE) * v
}

/**
 * Pure decision helper: returns `true` if releasing at [progress] with forward velocity
 * [velocityPxPerMs] should trigger confirmation.
 */
internal fun shouldConfirmSlideRelease(
  progress: Float,
  velocityPxPerMs: Float,
  threshold: Float = SLIDE_DEFAULT_THRESHOLD,
): Boolean {
  if (progress >= threshold) return true
  return progress >= SLIDE_FLICK_MIN_PROGRESS && velocityPxPerMs >= SLIDE_FLICK_SPEED_PX_PER_MS
}

// 3-point stroke coordinates in 24x24 viewBox: chevron (k=0) morphing smoothly into check (k=1)
internal val SLIDE_CHEVRON_PTS = floatArrayOf(9.5f, 5.5f, 16.0f, 12.0f, 9.5f, 18.5f)
internal val SLIDE_CHECK_PTS = floatArrayOf(4.5f, 12.75f, 10.5f, 18.75f, 19.5f, 5.25f)

internal fun interpolateSlideMarkPoints(k: Float): FloatArray {
  val t = k.coerceIn(0f, 1f)
  return FloatArray(6) { i ->
    SLIDE_CHEVRON_PTS[i] + (SLIDE_CHECK_PTS[i] - SLIDE_CHEVRON_PTS[i]) * t
  }
}

/**
 * Slide-to-confirm track with a refracting Liquid Glass thumb lens
 * (`https://liquidglass.onemorethink.dev/docs/slide-to-confirm`).
 *
 * - **Idle**: frosted white glass thumb on the left; dim instruction with a periodic light shimmer
 *   and subtle idle nudge hint.
 * - **Drag**: thumb turns into clear magnifying glass (+12% swell, velocity stretch) bending the
 *   shimmer label and optional elastic trailing fill underneath. Reaching the end confirms
 *   immediately; releasing early springs smoothly back.
 * - **Pending**: track draws into a compact ring around the thumb while a spinner turns beside
 *   [pendingLabel].
 * - **Success**: thumb dissolves into [fillColor], chevron bends point-by-point into a check
 *   beside [successLabel] with an elastic pop. Set [resetAfterMillis] > 0 to reopen and fly home.
 * - **Error**: if [onConfirm] throws, track reopens, thumb returns home, and [errorLabel] shows.
 */
@Composable
fun LiuliSlideToConfirm(
  text: String,
  onConfirm: suspend () -> Unit,
  modifier: Modifier = Modifier,
  onConfirmError: ((Throwable) -> Unit)? = null,
  pendingLabel: String? = null,
  successLabel: String? = null,
  errorLabel: String? = null,
  threshold: Float = SLIDE_DEFAULT_THRESHOLD,
  resetAfterMillis: Long = 0L,
  hint: Boolean = true,
  shimmer: Boolean = true,
  size: LiuliSlideSize = LiuliSlideSize.Md,
  fillColor: Color = Color(0xFF3291FF),
  fillContentColor: Color = Color.Unspecified,
  showFill: Boolean = true,
  icon: (@Composable (Color) -> Unit)? = null,
  enabled: Boolean = true,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  var slideState by remember { mutableStateOf(LiuliSlideState.Idle) }
  var failed by remember { mutableStateOf(false) }
  var touched by remember { mutableStateOf(false) }
  var runNonce by remember { mutableIntStateOf(0) }

  val currentOnConfirm by rememberUpdatedState(onConfirm)
  val currentOnError by rememberUpdatedState(onConfirmError)
  val currentThreshold by rememberUpdatedState(threshold.coerceIn(0.4f, 0.99f))
  val currentShowFill by rememberUpdatedState(showFill)
  val currentReduceMotion by rememberUpdatedState(a11y.reduceMotion)

  val resolvedFillInk = when {
    fillContentColor != Color.Unspecified -> fillContentColor
    fillColor.luminance() > 0.62f -> Color(0xFF171717)
    else -> Color.White
  }
  val trackBg = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
  val restThumbColor = Color.White
  val restIconInk = Color(0xFF171717)

  // Physics springs
  val posSpring = remember { LiuliDampedSpring() }
  val tailSpring = remember { LiuliDampedSpring() }
  val pressSpring = remember { LiuliDampedSpring() }
  val collapseSpring = remember { LiuliDampedSpring() }
  val dissolveSpring = remember { LiuliDampedSpring() }
  val morphSpring = remember { LiuliDampedSpring() }
  val swapSpring = remember { LiuliDampedSpring() }
  val popXSpring = remember { LiuliDampedSpring() }
  val popYSpring = remember { LiuliDampedSpring() }
  val flashSpring = remember { LiuliDampedSpring() }
  val thumbInteractiveState = rememberLiuliInteractiveState()

  var isDragging by remember { mutableStateOf(false) }
  var dragTargetX by remember { mutableFloatStateOf(0f) }
  var isReopening by remember { mutableStateOf(false) }
  var isHoming by remember { mutableStateOf(false) }
  var confirmedPopFired by remember { mutableStateOf(false) }
  var simTrigger by remember { mutableIntStateOf(0) }
  var frameTick by remember { mutableIntStateOf(0) }
  var trackWidthPx by remember { mutableFloatStateOf(0f) }

  val trackHPx = with(density) { size.trackHeight.toPx() }
  val thumbPx = with(density) { size.thumbSize.toPx() }
  val insetPx = (trackHPx - thumbPx) * 0.5f
  val travelPx = max(1f, trackWidthPx - trackHPx)

  fun wakeSim() {
    simTrigger++
  }

  fun triggerConfirm() {
    if (slideState != LiuliSlideState.Idle) return
    touched = true
    failed = false
    isDragging = false
    isReopening = false
    isHoming = false
    confirmedPopFired = false
    slideState = LiuliSlideState.Pending
    val myNonce = ++runNonce
    wakeSim()
    scope.launch {
      try {
        currentOnConfirm()
        if (myNonce == runNonce) {
          slideState = LiuliSlideState.Success
          wakeSim()
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        if (myNonce == runNonce) {
          failed = true
          slideState = LiuliSlideState.Idle
          isReopening = true
          isHoming = true
          wakeSim()
          currentOnError?.invoke(t)
        }
      }
    }
  }

  // Optional auto-reset timer after success
  LaunchedEffect(slideState, resetAfterMillis, runNonce) {
    if (slideState == LiuliSlideState.Success && resetAfterMillis > 0L) {
      delay(resetAfterMillis)
      slideState = LiuliSlideState.Idle
      isReopening = true
      isHoming = true
      wakeSim()
    }
  }

  // Subtle periodic idle nudge until the user touches the slide
  LaunchedEffect(hint, touched, slideState, enabled, a11y.reduceMotion) {
    if (!hint || touched || slideState != LiuliSlideState.Idle || !enabled || a11y.reduceMotion) return@LaunchedEffect
    while (slideState == LiuliSlideState.Idle && !touched && !isDragging) {
      delay(4200L)
      if (slideState == LiuliSlideState.Idle && !touched && !isDragging && travelPx > 12f) {
        posSpring.velocity = min(220f, travelPx * 1.15f)
        wakeSim()
      }
    }
  }

  // Ambient shimmer & pending spinner are scoped to dedicated leaf composables below so
  // `rememberInfiniteTransition` never runs when idle/disabled and never recomposes the thumb or track.
  val markPath = remember { Path() }

  // Frame-accurate spring driver (stops completely when at rest)
  LaunchedEffect(simTrigger, slideState, isDragging, a11y.reduceMotion, travelPx) {
    if (a11y.reduceMotion) {
      val locked = slideState != LiuliSlideState.Idle
      val isSuccess = slideState == LiuliSlideState.Success
      posSpring.snapTo(if (locked) travelPx else 0f)
      tailSpring.snapTo(posSpring.value)
      pressSpring.snapTo(0f)
      collapseSpring.snapTo(if (locked) 1f else 0f)
      dissolveSpring.snapTo(if (isSuccess) 1f else 0f)
      morphSpring.snapTo(if (isSuccess) 1f else 0f)
      swapSpring.snapTo(if (isSuccess) 1f else 0f)
      popXSpring.snapTo(0f)
      popYSpring.snapTo(0f)
      flashSpring.snapTo(0f)
      thumbInteractiveState.setExternalLight(glow = 0f, press = 0f)
      isReopening = false
      isHoming = false
      confirmedPopFired = isSuccess
      frameTick++
      return@LaunchedEffect
    }

    var lastNanos = 0L
    while (true) {
      val keepGoing = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now

        val locked = slideState != LiuliSlideState.Idle
        val targetCollapse = if (locked) 1f else 0f
        val mCollapse = collapseSpring.step(targetCollapse, SLIDE_DRAW_SPRING, dt)

        if (isReopening && collapseSpring.value <= 0.09f) {
          isReopening = false
        }

        val targetPos = when {
          isDragging -> dragTargetX.coerceIn(0f, travelPx)
          locked || isReopening -> travelPx
          else -> 0f
        }
        val posParams = when {
          isDragging -> LiuliEngineSprings.Drag
          isHoming && !locked -> SLIDE_HOME_SPRING
          else -> LiuliEngineSprings.Slide
        }
        val mPos = posSpring.step(targetPos, posParams, dt)
        if (!locked && posSpring.value < 1f && abs(posSpring.velocity) < 5f) {
          isHoming = false
        }

        val mTail = tailSpring.step(posSpring.value.coerceIn(0f, travelPx), SLIDE_TAIL_SPRING, dt)

        val traveling = !locked && !isReopening && (isDragging || posSpring.value > 2f || abs(posSpring.velocity) > 12f)
        val mPress = pressSpring.step(if (isDragging || traveling) 1f else 0f, LiuliEngineSprings.Press, dt)

        val drawn = slideState == LiuliSlideState.Success && collapseSpring.value >= SLIDE_DRAWN_COLLAPSE
        if (drawn && !confirmedPopFired) {
          confirmedPopFired = true
          // Asymmetric elastic confirmation pop + luminous press-halo flash (matches glass-slide-to-confirm.tsx)
          popXSpring.velocity += 2.9f
          popYSpring.velocity += 1.87f
          flashSpring.snapTo(1f)
        } else if (slideState != LiuliSlideState.Success) {
          confirmedPopFired = false
        }

        val targetDissolve = if (drawn) 1f else 0f
        val mDissolve = dissolveSpring.step(targetDissolve, SLIDE_DISSOLVE_SPRING, dt)

        val targetMorph = if (drawn) 1f else 0f
        val mMorph = morphSpring.step(targetMorph, SLIDE_MORPH_SPRING, dt)
        val mSwap = swapSpring.step(targetMorph, SLIDE_SWAP_SPRING, dt)

        val mPopX = popXSpring.step(0f, SLIDE_POP_X_SPRING, dt)
        val mPopY = popYSpring.step(0f, SLIDE_POP_Y_SPRING, dt)
        val mFlash = flashSpring.step(0f, SLIDE_FLASH_SPRING, dt)

        val flashAmt = flashSpring.value.coerceIn(0f, 1f)
        thumbInteractiveState.setExternalLight(
          glow = flashAmt * 0.92f,
          press = flashAmt * 0.65f,
          glowRadius = 1.25f + (1f - flashAmt) * 0.85f,
        )

        frameTick++
        isDragging || mPos || mTail || mPress || mCollapse || mDissolve || mMorph || mSwap || mPopX || mPopY || mFlash
      }
      if (!keepGoing) break
    }
  }

  // Read frameTick so RenderEffect and Canvas observe every spring frame
  val tick = frameTick
  val progress = (posSpring.value / travelPx).coerceIn(0f, 1f)
  val collapse = collapseSpring.value.coerceIn(0f, 1f)
  val pressClamped = pressSpring.value.coerceIn(0f, 1f)
  val dissolve = dissolveSpring.value.coerceIn(0f, 1f)
  val morph = morphSpring.value.coerceIn(0f, 1f)
  val swap = swapSpring.value.coerceIn(0f, 1f)
  val popX = popXSpring.value.coerceIn(-0.08f, 0.24f)
  val popY = popYSpring.value.coerceIn(-0.08f, 0.20f)
  val flash = flashSpring.value.coerceIn(0f, 1f)

  val speedNorm = (abs(posSpring.velocity) / max(travelPx * 3.5f, 400f)).coerceIn(0f, 1f)
  val stretchW = (1f + SLIDE_STRETCH_W * speedNorm * pressClamped) * (1f + popX * 0.55f)
  val stretchH = (1f - SLIDE_STRETCH_H * speedNorm * pressClamped) * (1f + popY * 0.55f)
  val lensScaleW = (1f + SLIDE_SWELL * pressClamped) * stretchW
  val lensScaleH = (1f + SLIDE_SWELL * pressClamped) * stretchH

  val thumbCenterXInTrack = insetPx + thumbPx * 0.5f + posSpring.value.coerceIn(-insetPx * 0.5f, travelPx)
  val thumbCenterYInTrack = trackHPx * 0.5f
  val fillRightInTrack = insetPx + thumbPx * 0.5f + max(posSpring.value, tailSpring.value).coerceIn(0f, travelPx)

  val padXDp = 24.dp
  val padTopDp = 24.dp
  val padBottomDp = 28.dp
  val padXPx = with(density) { padXDp.roundToPx() }
  val padTopPx = with(density) { padTopDp.roundToPx() }
  val padBottomPx = with(density) { padBottomDp.roundToPx() }

  var paddedLayerSize by remember { mutableStateOf(IntSize.Zero) }
  val useClearLens = pressClamped > 0.03f && dissolve < 0.85f
  val lensCapable = LiuliCapabilities.resolveTier(
    sdkInt = liuliPlatformSdkInt(),
    performanceMode = LiuliTheme.performanceMode,
    accessibility = LiuliTheme.accessibility,
    shaderCompileFailed = liuliShaderCompileFailed,
  ) == LiuliRenderTier.FullAgsl

  val agslLensActive = useClearLens &&
    lensCapable &&
    paddedLayerSize.width > 0 &&
    paddedLayerSize.height > 0 &&
    tick >= 0
  val lensHalfW = (thumbPx * 0.5f) * lensScaleW
  val lensHalfH = (thumbPx * 0.5f) * lensScaleH

  val activeInstruction = if (failed && errorLabel != null) errorLabel else text
  val statusText = when (slideState) {
    LiuliSlideState.Pending -> pendingLabel ?: text
    LiuliSlideState.Success -> successLabel ?: text
    LiuliSlideState.Idle -> ""
  }
  val shimmerActive = shimmer && !failed && enabled && !a11y.reduceMotion && slideState == LiuliSlideState.Idle
  val collapsedLeftPx = collapse * travelPx

  // The icon only inverts against the fill when the AGSL clear lens is actually rendering the
  // thumb; on fallback tiers the thumb stays opaque white, so the icon must keep its resting ink.
  val iconColor = when {
    dissolve > 0.01f -> lerp(restIconInk, resolvedFillInk, dissolve)
    agslLensActive && currentShowFill && progress > 0.08f -> resolvedFillInk
    agslLensActive && !currentShowFill -> colors.inkPrimary
    else -> restIconInk
  }

  val thumbGlassStyle = remember(fillColor, restThumbColor, dissolve, colors.surfaceBase, colors.isDark) {
    val body = lerp(restThumbColor, fillColor, dissolve)
    val darkBodyBoost = (1f - (body.luminance() / 0.24f).coerceIn(0f, 1f))
    LiuliStyle.Control.copy(
      isTintedMaterial = true,
      edgeClear = 0.02f + 0.07f * darkBodyBoost,
      tintColor = body,
      surfaceColor = colors.surfaceBase,
      rimStyle = LiuliRimStyle.Diagonal,
      optics = LiuliOpticsSpec.Control.copy(
        rimIntensity = 1.12f + 0.34f * darkBodyBoost,
        fresnelIntensity = 1.15f + 0.35f * darkBodyBoost,
        innerShade = 0.11f,
        causticStrength = 0.10f + 0.05f * darkBodyBoost,
      ),
      shadowElevation = 9.dp,
    )
  }

  Layout(
    modifier = modifier
      .fillMaxWidth()
      .height(size.trackHeight)
      .alpha(if (enabled) 1f else 0.45f)
      .semantics {
        contentDescription = activeInstruction
        progressBarRangeInfo = ProgressBarRangeInfo(current = progress, range = 0f..1f)
        if (slideState != LiuliSlideState.Idle) {
          stateDescription = statusText
        }
        if (!enabled) disabled()
      },
    content = {
      // Padded host container: Layer A (track + fill + shimmer under clear-lens RenderEffect)
      // and Layer B (status label + 3D Liquid Glass thumb orb + crisp icon on top).
      Box(
        modifier = Modifier
          .fillMaxSize()
          .onSizeChanged { paddedLayerSize = it },
      ) {
        // Layer A: Track bed, elastic fill, and shimmering instruction (refracted by clear lens while dragging)
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliTabsLensEffect(
              enabled = agslLensActive,
              lensCenterX = { padXPx + thumbCenterXInTrack },
              lensCenterY = { padTopPx + thumbCenterYInTrack },
              lensHalfWidth = { lensHalfW },
              lensHalfHeight = { lensHalfH },
              lensRadius = { min(lensHalfW, lensHalfH) },
              pressProgress = { pressClamped },
              strength = { 1f - dissolve },
              highlightColor = lerp(restThumbColor, fillColor, dissolve),
              isDark = colors.isDark,
              landingGlow = { (flash * 0.9f + max(popX, popY) * 2.0f).coerceIn(0f, 1f) },
            )
            .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp),
        ) {
          val bedWidthFraction = ((trackWidthPx - collapsedLeftPx) / max(trackWidthPx, 1f)).coerceIn(0f, 1f)
          val bedAlpha = (1f - dissolve).coerceIn(0f, 1f)
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .fillMaxWidth(if (trackWidthPx > 1f) bedWidthFraction else 1f)
              .fillMaxHeight()
              .graphicsLayer { alpha = bedAlpha }
              .clip(ContinuousRoundedCornerShape.Capsule)
              .background(trackBg),
          ) {
            // Elastic trailing color fill behind the thumb (hidden cleanly when at rest at x=0)
            if (currentShowFill && collapse < 0.96f && max(posSpring.value, tailSpring.value) > 2f) {
              val fillVisiblePx = (fillRightInTrack - collapsedLeftPx).coerceAtLeast(0f)
              if (fillVisiblePx > 2f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val fHeight = thumbPx
                  val fTop = insetPx
                  val fLeft = insetPx
                  val fWidth = (fillRightInTrack + thumbPx * 0.5f - insetPx - collapsedLeftPx)
                    .coerceIn(0f, this.size.width - insetPx * 2f)
                  if (fWidth > 4f) {
                    val r = fHeight * 0.5f
                    drawRoundRect(
                      color = fillColor,
                      topLeft = Offset(fLeft, fTop),
                      size = Size(fWidth, fHeight),
                      cornerRadius = CornerRadius(r, r),
                    )
                  }
                }
              }
            }

            // Instruction label with optional sweeping shimmer band
            val labelAlpha = (1f - collapse * 2.4f).coerceIn(0f, 1f)
            if (labelAlpha > 0.01f) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(start = size.trackHeight, end = 16.dp)
                  .graphicsLayer { alpha = labelAlpha },
                contentAlignment = Alignment.Center,
              ) {
                val baseInk = if (failed) {
                  colors.accentCoral
                } else if (colors.isDark) {
                  Color.White.copy(alpha = 0.44f)
                } else {
                  Color.Black.copy(alpha = 0.44f)
                }
                val shimmerInk = if (colors.isDark) Color.White else Color(0xFF171717)

                SlideInstructionText(
                  text = activeInstruction,
                  fontSize = size.fontSize,
                  baseInk = baseInk,
                  shimmerInk = shimmerInk,
                  shimmerActive = shimmerActive,
                )
              }
            }
          }
        }

        // Layer B: Pointer hit target + crisp status label + 3D Liquid Glass thumb orb & icon
        Box(
          modifier = Modifier
            .matchParentSize()
            .padding(start = padXDp, end = padXDp, top = padTopDp, bottom = padBottomDp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(enabled, slideState, travelPx) {
              if (!enabled || slideState != LiuliSlideState.Idle) return@pointerInput
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val thumbRectLeft = insetPx + posSpring.value - thumbPx * 0.25f
                val thumbRectRight = insetPx + posSpring.value + thumbPx * 1.25f
                if (down.position.x !in thumbRectLeft..thumbRectRight) {
                  return@awaitEachGesture
                }

                touched = true
                failed = false
                val grabOffset = down.position.x - (insetPx + posSpring.value)
                var moved = false
                val touchSlop = with(density) { 4.dp.toPx() }
                val trail = ArrayDeque<Pair<Float, Long>>()
                trail.addLast(down.position.x to down.uptimeMillis)

                isDragging = true
                dragTargetX = posSpring.value
                wakeSim()

                var released = false
                var confirmedEarly = false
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
                  if (!moved && abs(dx) < touchSlop && abs(dy) < touchSlop) {
                    continue
                  }
                  if (!moved && abs(dy) > abs(dx) * 1.3f) {
                    // Vertical scroll intent -> yield cleanly to parent Scrollable
                    break
                  }
                  moved = true
                  change.consume()

                  val desired = (change.position.x - insetPx - grabOffset).coerceIn(0f, travelPx)
                  dragTargetX = desired
                  val nowMs = change.uptimeMillis
                  trail.addLast(change.position.x to nowMs)
                  while (trail.size > 1 && nowMs - trail.first().second > 80L) {
                    trail.removeFirst()
                  }
                  wakeSim()

                  // Reaching the end confirms immediately without waiting for finger lift
                  if (desired >= travelPx * 0.99f) {
                    confirmedEarly = true
                    triggerConfirm()
                    break
                  }
                }

                isDragging = false
                if (!confirmedEarly) {
                  val curProgress = (dragTargetX / travelPx).coerceIn(0f, 1f)
                  val velPxPerMs = if (trail.size >= 2) {
                    val dtMs = (trail.last().second - trail.first().second).coerceAtLeast(1L)
                    (trail.last().first - trail.first().first) / dtMs.toFloat()
                  } else {
                    0f
                  }
                  if (released && shouldConfirmSlideRelease(curProgress, velPxPerMs, currentThreshold)) {
                    triggerConfirm()
                  } else {
                    wakeSim()
                  }
                }
              }
            },
        ) {
          // Status label shown beside the collapsed ring during Pending / Success
          if (collapse > 0.25f && statusText.isNotEmpty()) {
            val statusAlpha = ((collapse - 0.25f) / 0.55f).coerceIn(0f, 1f)
            Box(
              modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .padding(end = size.trackHeight + 12.dp)
                .graphicsLayer {
                  alpha = statusAlpha
                  translationX = (1f - statusAlpha) * 14f
                },
              contentAlignment = Alignment.CenterEnd,
            ) {
              AnimatedContent(
                targetState = statusText,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "slideStatusText",
              ) { label ->
                BasicText(
                  text = label,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = size.fontSize,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
              }
            }
          }

          // Thumb visual body: always 3D Liquid Glass (frosted white at rest/pending, tinted fillColor on success),
          // cross-fading smoothly with the clear magnifying AGSL lens while actively dragged.
          val thumbOffsetX = (insetPx + posSpring.value.coerceIn(-insetPx * 0.5f, travelPx)).roundToInt()
          val solidGlassAlpha = resolveSlideThumbGlassAlpha(
            pressProgress = pressClamped,
            dissolve = dissolve,
            hasAgslLens = agslLensActive,
          )

          Box(
            modifier = Modifier
              .offset { IntOffset(x = thumbOffsetX, y = insetPx.roundToInt()) }
              .size(size.thumbSize)
              .graphicsLayer {
                clip = false
                scaleX = stretchW
                scaleY = stretchH
              },
            contentAlignment = Alignment.Center,
          ) {
            // Brief confirmation outer luminous halo (matches glass-slide-to-confirm.tsx `engine.light(..., brief: true)`)
            if (flash > 0.01f && !a11y.reduceMotion) {
              Canvas(modifier = Modifier.matchParentSize()) {
                val haloR = this.size.minDimension * (0.85f + (1f - flash) * 0.45f)
                val haloCol = if (colors.isDark) Color.White else Color.White
                drawCircle(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      haloCol.copy(alpha = (flash * (if (colors.isDark) 0.34f else 0.42f)).coerceIn(0f, 0.5f)),
                      haloCol.copy(alpha = (flash * 0.14f).coerceIn(0f, 0.2f)),
                      Color.Transparent,
                    ),
                    center = Offset(this.size.width * 0.5f, this.size.height * 0.5f),
                    radius = haloR,
                  ),
                  radius = haloR,
                  center = Offset(this.size.width * 0.5f, this.size.height * 0.5f),
                )
              }
            }

            // 3D Sculpted Liquid Glass thumb orb (API 33+ LIULI_TINTED_GLASS_AGSL, API 26-32 specular fallback)
            if (solidGlassAlpha > 0.01f) {
              CompositionLocalProvider(LocalInsideLiuli provides false) {
                LiuliSurface(
                  modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = solidGlassAlpha },
                  shape = ContinuousRoundedCornerShape.Capsule,
                  style = thumbGlassStyle,
                  interactiveState = thumbInteractiveState,
                  contentAlignment = Alignment.Center,
                ) {}
              }
            }

            // Thumb icon: Spinner (Pending) / Smoothly swapped Custom Icon -> Check / Morphing Chevron -> Check
            Box(
              modifier = Modifier.size(size.iconSize),
              contentAlignment = Alignment.Center,
            ) {
              when {
                slideState == LiuliSlideState.Pending -> {
                  SlidePendingSpinner(
                    color = iconColor,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                icon != null -> {
                  val customAlpha = (1f - swap).coerceIn(0f, 1f)
                  if (customAlpha > 0.01f) {
                    val customScale = resolveSlideCustomIconScale(swap)
                    Box(
                      modifier = Modifier.graphicsLayer {
                        alpha = customAlpha
                        scaleX = customScale
                        scaleY = customScale
                      },
                      contentAlignment = Alignment.Center,
                    ) {
                      icon(iconColor)
                    }
                  }
                  if (swap > 0.01f) {
                    val checkScale = resolveSlideCheckScale(swap)
                    Canvas(
                      modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                          alpha = swap
                          scaleX = checkScale
                          scaleY = checkScale
                        },
                    ) {
                      val sx = this.size.width / 24f
                      val sy = this.size.height / 24f
                      markPath.reset()
                      markPath.moveTo(SLIDE_CHECK_PTS[0] * sx, SLIDE_CHECK_PTS[1] * sy)
                      markPath.lineTo(SLIDE_CHECK_PTS[2] * sx, SLIDE_CHECK_PTS[3] * sy)
                      markPath.lineTo(SLIDE_CHECK_PTS[4] * sx, SLIDE_CHECK_PTS[5] * sy)
                      drawPath(
                        path = markPath,
                        color = iconColor,
                        style = Stroke(
                          width = this.size.minDimension * 0.125f,
                          cap = StrokeCap.Round,
                          join = StrokeJoin.Round,
                        ),
                      )
                    }
                  }
                }
                else -> {
                  val pts = interpolateSlideMarkPoints(morph)
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    val sx = this.size.width / 24f
                    val sy = this.size.height / 24f
                    markPath.reset()
                    markPath.moveTo(pts[0] * sx, pts[1] * sy)
                    markPath.lineTo(pts[2] * sx, pts[3] * sy)
                    markPath.lineTo(pts[4] * sx, pts[5] * sy)
                    drawPath(
                      path = markPath,
                      color = iconColor,
                      style = Stroke(
                        width = this.size.minDimension * 0.125f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                      ),
                    )
                  }
                }
              }
            }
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

@Composable
private fun SlideInstructionText(
  text: String,
  fontSize: TextUnit,
  baseInk: Color,
  shimmerInk: Color,
  shimmerActive: Boolean,
) {
  if (!shimmerActive) {
    BasicText(
      text = text,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      style = TextStyle(
        color = baseInk,
        fontSize = fontSize,
        fontWeight = FontWeight.SemiBold,
      ),
    )
    return
  }

  val infinite = rememberInfiniteTransition(label = "slideShimmer")
  val shimmerPhase by infinite.animateFloat(
    initialValue = -0.6f,
    targetValue = 1.6f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "slideShimmerPhase",
  )
  val brush = Brush.linearGradient(
    0f to baseInk,
    (shimmerPhase - 0.28f).coerceIn(0f, 1f) to baseInk,
    shimmerPhase.coerceIn(0f, 1f) to shimmerInk,
    (shimmerPhase + 0.28f).coerceIn(0f, 1f) to baseInk,
    1f to baseInk,
  )
  BasicText(
    text = text,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    style = TextStyle(
      brush = brush,
      fontSize = fontSize,
      fontWeight = FontWeight.SemiBold,
    ),
  )
}

@Composable
private fun SlidePendingSpinner(
  color: Color,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "slideSpinner")
  val angleState = infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 820, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "slideSpinnerAngle",
  )
  Canvas(modifier = modifier) {
    val sw = this.size.minDimension * 0.125f
    val inset = sw * 0.8f
    drawArc(
      color = color,
      startAngle = angleState.value,
      sweepAngle = 250f,
      useCenter = false,
      topLeft = Offset(inset, inset),
      size = Size(this.size.width - inset * 2f, this.size.height - inset * 2f),
      style = Stroke(width = sw, cap = StrokeCap.Round),
    )
  }
}

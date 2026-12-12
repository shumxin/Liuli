package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Execution lifecycle of [LiuliActionButton]:
 * - [Idle]: arrow/icon floats apart as a separate circular glass droplet.
 * - [Pending]: droplet melts into the pill body; label morphs to `pendingLabel` + spinner turns.
 * - [Success]: stays merged; label morphs to `successLabel` + animated checkmark draws in + glass swells.
 */
enum class LiuliActionState {
  Idle,
  Pending,
  Success,
}

/**
 * Standard height, padding, and droplet-slot scale for [LiuliActionButton] (`32 / 40 / 48 dp`),
 * calibrated directly to `liquid-glass`'s `glass-action-button.tsx`.
 */
enum class LiuliActionButtonSize(
  val height: Dp,
  val startPadding: Dp,
  val apartEndSlot: Dp,
  val mergedEndSlot: Dp,
  val fontSize: TextUnit,
  val iconSize: Dp,
) {
  Sm(
    height = 32.dp,
    startPadding = 16.dp,
    apartEndSlot = 52.dp,
    mergedEndSlot = 30.dp,
    fontSize = 13.sp,
    iconSize = 14.dp,
  ),
  Md(
    height = 40.dp,
    startPadding = 20.dp,
    apartEndSlot = 65.dp,
    mergedEndSlot = 36.dp,
    fontSize = 14.sp,
    iconSize = 16.dp,
  ),
  Lg(
    height = 48.dp,
    startPadding = 24.dp,
    apartEndSlot = 78.dp,
    mergedEndSlot = 42.dp,
    fontSize = 15.sp,
    iconSize = 18.dp,
  ),
}

private const val DROPLET_GAP_RATIO = 0.25f
private const val MERGED_ICON_SHIFT_DP = 3f
private val ActionEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val CheckDrawEase = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val DropletOutSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 85f)
private val DropletInSpring = spring<Float>(dampingRatio = 0.70f, stiffness = 190f)

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
  val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

/**
 * Pure droplet separation & gooey smooth-min bridge solver matching `liquid-glass` `glass-layer.tsx`.
 *
 * - `apartProgress = 0f`: fully merged single pill (`LiuliDropletGeometry.None`).
 * - `apartProgress = 1f`: pill body pulled back by `1.25 * height`, circular droplet (`r = height / 2`)
 *   floating apart by a `0.25 * height` gap with `bridgeK = 0f`.
 * - In between (`0.05..0.95`): smooth-min liquid neck (`0.34 * height`) bridges body and droplet.
 */
internal fun computeActionDropletGeometry(
  widthPx: Float,
  heightPx: Float,
  apartProgress: Float,
  closing: Boolean,
): LiuliDropletGeometry {
  val t = apartProgress.coerceIn(0f, 1.06f)
  if (t <= 0.002f || widthPx <= heightPx * 1.15f || heightPx <= 1f) {
    return LiuliDropletGeometry.None
  }
  val pull = heightPx * (1f + DROPLET_GAP_RATIO) * t
  val radius = heightPx * 0.5f
  val bodyHalfW = ((widthPx - pull) * 0.5f).coerceAtLeast(radius)
  // Left edge of pill body stays pinned at -widthPx/2; right edge retracts by `pull`
  val bodyOffsetX = -widthPx * 0.5f + bodyHalfW
  val dropletX = widthPx * 0.5f - radius

  val bridge = heightPx * 0.34f * smoothStep(0f, 0.15f, t) * (1f - smoothStep(0.80f, 1f, t))
  val k = if (closing) {
    val dip = hypot(radius, pull * 0.5f) - radius
    minOf(bridge, 4f * dip).coerceAtLeast(0f)
  } else {
    bridge
  }

  return LiuliDropletGeometry(
    bodyOffsetX = bodyOffsetX,
    bodyHalfWidth = bodyHalfW,
    dropletX = dropletX,
    dropletRadius = radius,
    bridgeK = k,
  )
}

/**
 * Async Liquid Glass action button with a separating circular
 * glass droplet that melts into the body across a gooey AGSL smooth-min bridge on press.
 *
 * Flow:
 * - **Idle**: icon floats apart as a detached glass droplet (`0.25 * height` gap).
 * - **Pending**: droplet melts into one body; label morphs to [pendingLabel] and a spinner turns.
 * - **Success**: stays merged; label morphs to [successLabel], a checkmark draws itself in, and
 *   the glass swells with a central `GLOW` flash. Set [resetAfterMillis] > 0 or change [resetKey]
 *   to split the droplet back off.
 * - **Error**: if [onAction] throws, droplet splits back immediately, [errorLabel] is shown until
 *   the next press, and [onActionError] receives the error.
 */
@Composable
fun LiuliActionButton(
  text: String,
  onAction: suspend () -> Unit,
  modifier: Modifier = Modifier,
  pendingLabel: String = text,
  successLabel: String = text,
  errorLabel: String = text,
  onActionError: ((Throwable) -> Unit)? = null,
  resetAfterMillis: Long = 0L,
  resetKey: Any? = null,
  enabled: Boolean = true,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  size: LiuliActionButtonSize = LiuliActionButtonSize.Md,
  tint: Float = 0.6f,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  contentColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  icon: (@Composable (Color) -> Unit)? = null,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val scope = rememberCoroutineScope()
  val interactiveState = rememberLiuliInteractiveState()
  val interactionSource = remember { MutableInteractionSource() }

  var actionState by remember { mutableStateOf(LiuliActionState.Idle) }
  var failed by remember { mutableStateOf(false) }
  var runNonce by remember { mutableIntStateOf(0) }
  var hostSize by remember { mutableStateOf(IntSize.Zero) }

  // Reset from any state when `resetKey` changes (keeps composable mounted so droplet splits smoothly)
  var lastResetKey by remember { mutableStateOf(resetKey) }
  LaunchedEffect(resetKey) {
    if (resetKey != lastResetKey) {
      lastResetKey = resetKey
      runNonce += 1
      actionState = LiuliActionState.Idle
      failed = false
    }
  }

  // Optional auto-reset timer after success
  LaunchedEffect(actionState, resetAfterMillis, runNonce) {
    if (actionState == LiuliActionState.Success && resetAfterMillis > 0L) {
      delay(resetAfterMillis)
      actionState = LiuliActionState.Idle
    }
  }

  // Droplet separation spring (apart in Idle unless currently pressed; merged in Pending / Success)
  val targetApart = actionState == LiuliActionState.Idle && !interactiveState.isPressed
  val apartAnim = remember { Animatable(1f) }
  var isClosing by remember { mutableStateOf(false) }
  LaunchedEffect(targetApart, a11y.reduceMotion) {
    val target = if (targetApart) 1f else 0f
    isClosing = !targetApart
    if (a11y.reduceMotion) {
      apartAnim.snapTo(target)
    } else {
      apartAnim.animateTo(
        targetValue = target,
        animationSpec = if (targetApart) DropletOutSpring else DropletInSpring,
      )
    }
  }

  val activeLabel = when (actionState) {
    LiuliActionState.Pending -> pendingLabel
    LiuliActionState.Success -> successLabel
    LiuliActionState.Idle -> if (failed) errorLabel else text
  }

  val style = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = if (material == LiuliButtonMaterial.Tinted) accentColor else Color.Unspecified,
    borderColor = borderColor,
    enabled = enabled,
  )

  val resolvedTextColor = when {
    contentColor != Color.Unspecified -> contentColor
    material == LiuliButtonMaterial.Tinted -> {
      if (accentColor.luminance() > 0.62f) Color(0xFF171717) else Color.White
    }
    else -> colors.inkPrimary
  }
  val darkTextShadow = material == LiuliButtonMaterial.Tinted && resolvedTextColor.luminance() > 0.5f
  val labelStyle = TextStyle(
    color = resolvedTextColor,
    fontSize = size.fontSize,
    fontWeight = FontWeight.SemiBold,
    shadow = if (material == LiuliButtonMaterial.Clear && tint < 0.35f) {
      liuliTextShadow(isDark = colors.isDark)
    } else if (darkTextShadow) {
      liuliTextShadow(isDark = true)
    } else {
      null
    },
  )

  val spacerWidth by animateDpAsState(
    targetValue = if (actionState == LiuliActionState.Idle) size.apartEndSlot - size.mergedEndSlot else 0.dp,
    animationSpec = if (a11y.reduceMotion) tween(0) else tween(durationMillis = 300, easing = ActionEase),
    label = "actionSpacerWidth",
  )
  val iconShiftX by animateDpAsState(
    targetValue = if (actionState == LiuliActionState.Idle) 0.dp else (-MERGED_ICON_SHIFT_DP).dp,
    animationSpec = if (a11y.reduceMotion) tween(0) else tween(durationMillis = 300, easing = ActionEase),
    label = "actionIconShift",
  )

  val dropletGeometry = computeActionDropletGeometry(
    widthPx = hostSize.width.toFloat(),
    heightPx = hostSize.height.toFloat(),
    apartProgress = apartAnim.value,
    closing = isClosing,
  )

  val isInteractive = enabled && actionState == LiuliActionState.Idle

  LiuliSurface(
    modifier = modifier
      .height(size.height)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
      .onSizeChanged { hostSize = it }
      .semantics {
        contentDescription = activeLabel
        if (actionState != LiuliActionState.Idle || failed) {
          liveRegion = LiveRegionMode.Polite
        }
      }
      .liuliInteractiveFeedback(
        state = interactiveState,
        enabled = isInteractive,
        accessibility = a11y,
        pressScale = 1.08f,
        enableDragSquish = true,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = isInteractive,
        role = Role.Button,
        onClick = {
          val id = ++runNonce
          failed = false
          actionState = LiuliActionState.Pending
          scope.launch {
            runCatching { onAction() }
              .onSuccess {
                if (id == runNonce) {
                  actionState = LiuliActionState.Success
                  interactiveState.pulse()
                }
              }
              .onFailure { err ->
                if (id == runNonce) {
                  actionState = LiuliActionState.Idle
                  failed = true
                }
                onActionError?.invoke(err)
              }
          }
        },
      ),
    shape = LiuliTheme.shapes.capsule,
    style = style.copy(interactive = isInteractive),
    backdrop = backdrop,
    interactiveState = interactiveState,
    droplet = dropletGeometry,
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier = Modifier
        .height(size.height)
        .animateContentSize(
          animationSpec = if (a11y.reduceMotion) tween(0) else tween(durationMillis = 300, easing = ActionEase),
        ),
      contentAlignment = Alignment.CenterStart,
    ) {
      Row(
        modifier = Modifier.padding(start = size.startPadding, end = size.mergedEndSlot),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiuliTextSwap(
          text = activeLabel,
          style = labelStyle,
          quick = true,
        )
        Spacer(modifier = Modifier.width(spacerWidth))
      }

      // Trailing droplet / merged status icon slot
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .size(size.height)
          .graphicsLayer { translationX = iconShiftX.toPx() },
        contentAlignment = Alignment.Center,
      ) {
        AnimatedContent(
          targetState = actionState,
          transitionSpec = {
            if (a11y.reduceMotion) {
              fadeIn(tween(120)) togetherWith fadeOut(tween(100))
            } else {
              (fadeIn(tween(240, easing = ActionEase)) + scaleIn(initialScale = 0.82f, animationSpec = tween(240, easing = ActionEase))) togetherWith
                (fadeOut(tween(150, easing = ActionEase)) + scaleOut(targetScale = 0.85f, animationSpec = tween(150, easing = ActionEase)))
            }
          },
          label = "actionDropletIcon",
        ) { state ->
          when (state) {
            LiuliActionState.Idle -> {
              if (icon != null) {
                Box(modifier = Modifier.size(size.iconSize), contentAlignment = Alignment.Center) {
                  icon(resolvedTextColor)
                }
              } else {
                ActionArrowIcon(color = resolvedTextColor, size = size.iconSize)
              }
            }
            LiuliActionState.Pending -> {
              ActionSpinnerIcon(
                color = resolvedTextColor,
                size = size.iconSize,
                reduceMotion = a11y.reduceMotion,
              )
            }
            LiuliActionState.Success -> {
              ActionCheckIcon(
                color = resolvedTextColor,
                size = size.iconSize,
                reduceMotion = a11y.reduceMotion,
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Optically centered right-pointing arrow matching `glass-action-button.tsx` (`M4 12h14`, `m11 5 7 7 -7 7`).
 */
@Composable
private fun ActionArrowIcon(
  color: Color,
  size: Dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val strokePx = 2.1f * s
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(
      color = color,
      start = Offset(4f * s, 12f * s),
      end = Offset(18f * s, 12f * s),
      strokeWidth = strokePx,
      cap = StrokeCap.Round,
    )
    val head = Path().apply {
      moveTo(11f * s, 5f * s)
      lineTo(18f * s, 12f * s)
      lineTo(11f * s, 19f * s)
    }
    drawPath(path = head, color = color, style = stroke)
  }
}

/**
 * Crisp 270-degree rotating arc spinner matching `glass-action-button.tsx` (`0.8s linear infinite`;
 * breathes gently under `reduceMotion`).
 */
@Composable
private fun ActionSpinnerIcon(
  color: Color,
  size: Dp,
  reduceMotion: Boolean,
) {
  val transition = rememberInfiniteTransition(label = "actionSpinner")
  val rotation by transition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "spinnerRotation",
  )
  val breatheAlpha by transition.animateFloat(
    initialValue = 1f,
    targetValue = 0.35f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 800, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "spinnerBreathe",
  )

  Canvas(
    modifier = Modifier
      .size(size)
      .graphicsLayer {
        if (reduceMotion) {
          alpha = breatheAlpha
        } else {
          rotationZ = rotation
        }
      },
  ) {
    val s = this.size.minDimension / 24f
    val strokePx = 2.5f * s
    val inset = strokePx * 0.5f + 2f * s
    val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
    drawArc(
      color = color,
      startAngle = -90f,
      sweepAngle = 270f,
      useCenter = false,
      topLeft = Offset(inset, inset),
      size = arcSize,
      style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )
  }
}

/**
 * Self-drawing checkmark matching `glass-action-button.tsx` (`M4.5 12.75 l6 6 l9 -13.5`,
 * draws in over `420ms` after `120ms` delay).
 */
@Composable
private fun ActionCheckIcon(
  color: Color,
  size: Dp,
  reduceMotion: Boolean,
) {
  val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
  LaunchedEffect(reduceMotion) {
    if (reduceMotion) {
      progress.snapTo(1f)
    } else {
      delay(120L)
      progress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 420, easing = CheckDrawEase),
      )
    }
  }

  val fullPath = remember { Path() }
  val drawnPath = remember { Path() }
  val measure = remember { PathMeasure() }

  Canvas(modifier = Modifier.size(size)) {
    val s = this.size.minDimension / 24f
    fullPath.reset()
    fullPath.moveTo(4.5f * s, 12.75f * s)
    fullPath.lineTo(10.5f * s, 18.75f * s)
    fullPath.lineTo(19.5f * s, 5.25f * s)

    measure.setPath(fullPath, forceClosed = false)
    drawnPath.reset()
    measure.getSegment(
      startDistance = 0f,
      stopDistance = measure.length * progress.value.coerceIn(0f, 1f),
      destination = drawnPath,
      startWithMoveTo = true,
    )
    drawPath(
      path = drawnPath,
      color = color,
      style = Stroke(width = 2.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

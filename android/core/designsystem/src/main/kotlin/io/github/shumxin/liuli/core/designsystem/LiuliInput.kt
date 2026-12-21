package io.github.shumxin.liuli.core.designsystem

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.liuliSearchGlass
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Three height tiers for [LiuliInput], matching `GlassInputSize` (`32 / 40 / 48 dp`).
 */
enum class LiuliInputSize(
  val height: Dp,
  val horizontalPadding: Dp,
  val fontSize: TextUnit,
) {
  Sm(height = 32.dp, horizontalPadding = 12.dp, fontSize = 13.sp),
  Md(height = 40.dp, horizontalPadding = 16.dp, fontSize = 14.sp),
  Lg(height = 48.dp, horizontalPadding = 18.dp, fontSize = 16.sp),
}

/**
 * Spec tokens for [LiuliInput] and [LiuliInputError] aligned with Liquid Glass `Input` (`TYPE`).
 */
object LiuliInputDefaults {
  const val DropletGapRatio: Float = 0.25f
  const val ShakeDurationMs: Int = 200
  const val ErrorHideAfterMs: Long = 2000L
  const val ErrorLeaveDurationMs: Int = 300
  val ErrorBgLight: Color = Color(0x1FCE2C3C)
  val ErrorTextLight: Color = Color(0xFFA12D39)
  val ErrorBgDark: Color = Color(0x29FF5C6C)
  val ErrorTextDark: Color = Color(0xFFFFA3AC)

  fun dropletGap(size: LiuliInputSize): Dp = size.height * DropletGapRatio

  internal fun iconSize(size: LiuliInputSize): Dp = when (size) {
    LiuliInputSize.Sm -> 14.dp
    LiuliInputSize.Md -> 16.dp
    LiuliInputSize.Lg -> 18.dp
  }
}

private val InputEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val ShakeEaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val ErrorLeaveEase = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/**
 * Liquid Glass Text Input (`TYPE`) aligned with `GlassInput`:
 *
 * - Shares `GlassSearch`'s exact optical material (`OPTICS`: `3.5dp` frost, `2×` saturation,
 *   quarter-strength inner bevel & top reflection, `0.75×` rim, `0.85dp` hairline, and airy
 *   downward Card-style flush shadow) so `LiuliInput` and `LiuliSearch` side by side are one glass.
 * - Typed (when [clearable] is true): the capsule's trailing end pulls leftward (`dropletOut`,
 *   `ω=5, ζ=0.72`) while a round clear droplet (`×`) pinches off through a glowing `sminPoly`
 *   liquid bridge at `0.25 × height` gap; the `×` glyph clears out of a `6dp` blur and scales
 *   `0.40 → 1.0` after `150ms`. Clearing melts it seamlessly back in (`dropletIn`, `ω=13, ζ=0.70`)
 *   with `4 × dip` anti-bulge bridge clamping.
 * - Supports [startText]/[endText] (or custom [startContent]/[endContent]) adornments inside the
 *   glass, and Lué Studio's `200ms` 5-step horizontal validation shake driven by [isError] or
 *   incrementing [shakeKey].
 */
@Composable
fun LiuliInput(
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  size: LiuliInputSize = LiuliInputSize.Md,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  containerColor: Color = Color.Unspecified,
  startText: String? = null,
  endText: String? = null,
  startContent: (@Composable (tint: Color) -> Unit)? = null,
  endContent: (@Composable (tint: Color) -> Unit)? = null,
  clearable: Boolean = true,
  clearLabel: String = "Clear",
  enabled: Boolean = true,
  readOnly: Boolean = false,
  isError: Boolean = false,
  shake: Boolean = true,
  shakeKey: Int = 0,
  tint: Float = 0.74f,
  blur: Dp = 3.5.dp,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current
  val focusRequester = remember { FocusRequester() }

  val showDroplet = clearable && value.isNotEmpty() && enabled && !readOnly

  // Single-droplet liquid pinch physics (`dropletOut` / `dropletIn` + `dip` anti-bulge bridge)
  val dropletEngine = remember {
    LiuliInputDropletEngine().apply { snap(apart = showDroplet) }
  }
  var frameTick by remember { mutableIntStateOf(0) }
  var isFirstLaunch by remember { mutableStateOf(true) }
  LaunchedEffect(showDroplet, a11y.reduceMotion) {
    if (isFirstLaunch) {
      isFirstLaunch = false
      dropletEngine.snap(apart = showDroplet)
      frameTick++
      return@LaunchedEffect
    }
    if (a11y.reduceMotion) {
      dropletEngine.snap(apart = showDroplet)
      frameTick++
      return@LaunchedEffect
    }
    var lastNanos = 0L
    var running = true
    while (running) {
      withFrameNanos { frameNanos ->
        val dt = if (lastNanos == 0L) 1f / 60f else (frameNanos - lastNanos) / 1_000_000_000f
        lastNanos = frameNanos
        running = dropletEngine.step(
          dtSec = dt,
          apart = showDroplet,
          reducedMotion = false,
        )
        frameTick++
      }
    }
  }

  // Clear cross focus reveal (exact glass-input.tsx line 294):
  // Out: 150ms delay -> 300ms ease (scale 0.4->1, alpha 0->0.70, blur 6dp->0dp)
  // In:  0ms delay   -> 150ms ease (scale 1->0.4, alpha 0.70->0, blur 0dp->6dp)
  val crossProgress = remember { Animatable(if (showDroplet) 1f else 0f) }
  var isFirstCross by remember { mutableStateOf(true) }
  LaunchedEffect(showDroplet, a11y.reduceMotion) {
    if (isFirstCross) {
      isFirstCross = false
      crossProgress.snapTo(if (showDroplet) 1f else 0f)
      return@LaunchedEffect
    }
    if (a11y.reduceMotion) {
      crossProgress.snapTo(if (showDroplet) 1f else 0f)
    } else if (showDroplet) {
      crossProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = LiuliInputDropletTokens.CrossDurationOutMs,
          delayMillis = LiuliInputDropletTokens.CrossDelayOutMs,
          easing = InputEase,
        ),
      )
    } else {
      crossProgress.animateTo(
        targetValue = 0f,
        animationSpec = tween(
          durationMillis = LiuliInputDropletTokens.CrossDurationInMs,
          easing = InputEase,
        ),
      )
    }
  }

  // Validation shake: exact Lué Studio INPUT_SHAKE ([0, -2, 2, -2, 2, 0] over 200ms, easeIn per step)
  val shakeOffsetPx = remember { Animatable(0f) }
  var prevError by remember { mutableStateOf(isError) }
  var prevShakeKey by remember { mutableStateOf(shakeKey) }
  LaunchedEffect(isError, shakeKey, shake, a11y.reduceMotion) {
    val shouldShake = shake && !a11y.reduceMotion && (
      (isError && !prevError) || (shakeKey != prevShakeKey && shakeKey > 0)
      )
    prevError = isError
    prevShakeKey = shakeKey
    if (shouldShake) {
      val amp = with(density) { 2.dp.toPx() }
      shakeOffsetPx.snapTo(0f)
      shakeOffsetPx.animateTo(
        targetValue = 0f,
        animationSpec = keyframes {
          durationMillis = LiuliInputDefaults.ShakeDurationMs
          0f at 0 using ShakeEaseIn
          -amp at 40 using ShakeEaseIn
          amp at 80 using ShakeEaseIn
          -amp at 120 using ShakeEaseIn
          amp at 160 using ShakeEaseIn
          0f at 200
        },
      )
    }
  }

  val isCustomTinted = material == LiuliButtonMaterial.Tinted && containerColor != Color.Unspecified
  val resolvedTintColor = if (isCustomTinted) containerColor else Color.Unspecified
  val effectiveTint = if (isCustomTinted) {
    0.88f
  } else if (colors.isDark) {
    0.72f
  } else {
    tint
  }

  val textPrimary = if (isCustomTinted) {
    val luma = 0.2126f * containerColor.red + 0.7152f * containerColor.green + 0.0722f * containerColor.blue
    if (luma < 0.55f) Color.White else Color(0xFF171717)
  } else if (colors.isDark) {
    Color.White
  } else {
    Color(0xFF171717)
  }

  val crossIconSize = LiuliInputDefaults.iconSize(size)
  val maxCrossBlurPx = with(density) { LiuliInputDropletTokens.CrossMaxBlurDp.dp.toPx() }
  val heightPx = with(density) { size.height.toPx() }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(size.height)
      .graphicsLayer {
        translationX = shakeOffsetPx.value
        alpha = if (enabled) 1f else 0.40f
      },
  ) {
    val fullWidthPx = with(density) { maxWidth.toPx() }
    val dropletFrame = remember(frameTick, fullWidthPx, heightPx, effectiveTint, resolvedTintColor) {
      dropletEngine.snapshot(
        fullWidthPx = fullWidthPx,
        heightPx = heightPx,
        tintAlpha = effectiveTint,
        tintColor = resolvedTintColor,
      )
    }
    val pullDp = with(density) { dropletFrame.bodyPullPx.coerceAtLeast(0f).toDp() }
    val bodyTapInteraction = remember { MutableInteractionSource() }

    // Unified liquid glass host: renders both the capsule body, smooth-min bridge, clear droplet,
    // and Card-style airy downward flush shadow in a single AGSL pass.
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(size.height)
        .liuliSearchGlass(
          stateProvider = {
            frameTick
            dropletEngine.snapshot(
              fullWidthPx = fullWidthPx,
              heightPx = heightPx,
              tintAlpha = effectiveTint,
              tintColor = resolvedTintColor,
            ).glassState
          },
          blurRadius = blur,
          backdrop = effectiveBackdrop,
        ),
    ) {
      // Capsule body text row: narrows smoothly in lockstep with the AGSL liquid pull
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(size.height)
          .padding(end = pullDp)
          .clip(ContinuousRoundedCornerShape.Capsule)
          .clickable(
            enabled = enabled,
            interactionSource = bodyTapInteraction,
            indication = null,
            onClick = { focusRequester.requestFocus() },
          )
          .padding(horizontal = size.horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (startContent != null) {
          Box(modifier = Modifier.size(crossIconSize), contentAlignment = Alignment.Center) {
            startContent(textPrimary.copy(alpha = 0.60f))
          }
        } else if (startText != null) {
          BasicText(
            text = startText,
            style = TextStyle(
              color = textPrimary.copy(alpha = 0.60f),
              fontSize = size.fontSize,
              fontWeight = FontWeight.Normal,
            ),
          )
        }

        Box(
          modifier = Modifier.weight(1f),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (value.isEmpty() && placeholder.isNotEmpty()) {
            BasicText(
              text = placeholder,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(
                color = textPrimary.copy(alpha = 0.48f),
                fontSize = size.fontSize,
                fontWeight = FontWeight.Normal,
              ),
            )
          }
          BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = readOnly,
            singleLine = true,
            textStyle = TextStyle(
              color = textPrimary,
              fontSize = size.fontSize,
              fontWeight = FontWeight.Medium,
            ),
            cursorBrush = SolidColor(colors.accentBlue),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            modifier = Modifier
              .fillMaxWidth()
              .focusRequester(focusRequester),
          )
        }

        if (endContent != null) {
          Box(modifier = Modifier.size(crossIconSize), contentAlignment = Alignment.Center) {
            endContent(textPrimary.copy(alpha = 0.60f))
          }
        } else if (endText != null) {
          BasicText(
            text = endText,
            style = TextStyle(
              color = textPrimary.copy(alpha = 0.60f),
              fontSize = size.fontSize,
              fontWeight = FontWeight.Normal,
            ),
          )
        }
      }

      // Pinched-off clear droplet hit-target anchored at the trailing end (glass is drawn by AGSL above)
      if (clearable && (showDroplet || crossProgress.value > 0.01f)) {
        val clearInteraction = remember { MutableInteractionSource() }
        Box(
          modifier = Modifier
            .align(Alignment.CenterEnd)
            .size(size.height)
            .clip(CircleShape)
            .semantics { contentDescription = clearLabel }
            .then(
              if (showDroplet) {
                Modifier.clickable(
                  interactionSource = clearInteraction,
                  indication = null,
                  role = Role.Button,
                  onClick = {
                    onValueChange("")
                    focusRequester.requestFocus()
                  },
                )
              } else {
                Modifier
              },
            ),
          contentAlignment = Alignment.Center,
        ) {
          val cp = crossProgress.value
          if (cp > 0.01f) {
            val crossScale = LiuliInputDropletTokens.CrossMinScale +
              (1f - LiuliInputDropletTokens.CrossMinScale) * cp
            val crossBlurPx = (1f - cp) * maxCrossBlurPx
            Canvas(
              modifier = Modifier
                .size(crossIconSize)
                .graphicsLayer {
                  scaleX = crossScale
                  scaleY = crossScale
                  alpha = cp * LiuliInputDropletTokens.CrossMaxAlpha
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && crossBlurPx > 0.35f) {
                    renderEffect = AndroidRenderEffect
                      .createBlurEffect(crossBlurPx, crossBlurPx, AndroidShader.TileMode.DECAL)
                      .asComposeRenderEffect()
                  } else {
                    renderEffect = null
                  }
                },
            ) {
              // Exact GlassInput Cross: viewBox 24x24, strokeWidth 2.25, M7 7l10 10 M17 7 7 17
              val pad = this.size.minDimension * (7f / 24f)
              val strokeW = this.size.minDimension * (2.25f / 24f)
              drawLine(
                color = textPrimary,
                start = Offset(pad, pad),
                end = Offset(this.size.width - pad, this.size.height - pad),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
              )
              drawLine(
                color = textPrimary,
                start = Offset(this.size.width - pad, pad),
                end = Offset(pad, this.size.height - pad),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Animated validation error pill for [LiuliInput], matching `GlassInputError` (`INPUT_ERROR`).
 *
 * Rises in from below (`+20dp`, scale `0.9`, blur `4dp → 0dp`) on Lué Studio's exact spring
 * (`bounce = 0.2, visualDuration = 0.2` → `ζ = 0.80, stiffness ≈ 685.4`) when [message] is non-null
 * or [triggerKey] increments, stays visible for [hideAfterMs] (`2000ms` by default; `0L` keeps it
 * visible until cleared), and dissolves upward (`-20dp`, scale `1.4`, blur `0dp → 12dp`) over `300ms`.
 */
@Composable
fun LiuliInputError(
  message: String?,
  modifier: Modifier = Modifier,
  triggerKey: Int = 0,
  hideAfterMs: Long = LiuliInputDefaults.ErrorHideAfterMs,
  onShownChange: ((Boolean) -> Unit)? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current

  var displayed by remember { mutableStateOf<String?>(null) }
  val alphaAnim = remember { Animatable(0f) }
  val translateYAnim = remember { Animatable(0f) }
  val scaleAnim = remember { Animatable(1f) }
  val blurDpAnim = remember { Animatable(0f) }

  LaunchedEffect(message, triggerKey, hideAfterMs, a11y.reduceMotion) {
    if (message.isNullOrBlank()) {
      if (displayed != null) {
        onShownChange?.invoke(false)
        if (a11y.reduceMotion) {
          alphaAnim.snapTo(0f)
          blurDpAnim.snapTo(0f)
        } else {
          val leaveY = with(density) { -20.dp.toPx() }
          coroutineScope {
            launch { translateYAnim.animateTo(leaveY, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
            launch { scaleAnim.animateTo(1.40f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
            launch { blurDpAnim.animateTo(12f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
            launch { alphaAnim.animateTo(0f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
          }
        }
        displayed = null
      }
      return@LaunchedEffect
    }

    displayed = message
    onShownChange?.invoke(true)

    val fromY = with(density) { 20.dp.toPx() }
    val leaveY = with(density) { -20.dp.toPx() }

    if (a11y.reduceMotion) {
      translateYAnim.snapTo(0f)
      scaleAnim.snapTo(1f)
      blurDpAnim.snapTo(0f)
      alphaAnim.snapTo(1f)
    } else {
      translateYAnim.snapTo(fromY)
      scaleAnim.snapTo(0.90f)
      blurDpAnim.snapTo(4f)
      alphaAnim.snapTo(0f)
      // Exact motion spring(bounce = 0.2, visualDuration = 0.2):
      // omega = 2*pi / (0.2 * 1.2) = 26.18 -> stiffness = 685.4, dampingRatio = 0.80
      val arriveSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 685.4f)
      coroutineScope {
        launch { alphaAnim.animateTo(1f, arriveSpring) }
        launch { translateYAnim.animateTo(0f, arriveSpring) }
        launch { scaleAnim.animateTo(1f, arriveSpring) }
        launch { blurDpAnim.animateTo(0f, arriveSpring) }
      }
    }

    if (hideAfterMs > 0L) {
      delay(hideAfterMs)
      onShownChange?.invoke(false)
      if (a11y.reduceMotion) {
        alphaAnim.snapTo(0f)
        blurDpAnim.snapTo(0f)
      } else {
        coroutineScope {
          launch { translateYAnim.animateTo(leaveY, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
          launch { scaleAnim.animateTo(1.40f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
          launch { blurDpAnim.animateTo(12f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
          launch { alphaAnim.animateTo(0f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
        }
      }
      displayed = null
    }
  }

  val text = displayed ?: return
  val pillBg = if (colors.isDark) LiuliInputDefaults.ErrorBgDark else LiuliInputDefaults.ErrorBgLight
  val pillFg = if (colors.isDark) LiuliInputDefaults.ErrorTextDark else LiuliInputDefaults.ErrorTextLight

  Box(
    modifier = modifier
      .graphicsLayer {
        alpha = alphaAnim.value.coerceIn(0f, 1f)
        translationY = translateYAnim.value
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
        val blurPx = with(density) { blurDpAnim.value.coerceAtLeast(0f).dp.toPx() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.35f) {
          renderEffect = AndroidRenderEffect
            .createBlurEffect(blurPx, blurPx, AndroidShader.TileMode.DECAL)
            .asComposeRenderEffect()
        } else {
          renderEffect = null
        }
      }
      .clip(ContinuousRoundedCornerShape.Capsule)
      .background(pillBg)
      .padding(horizontal = 14.dp, vertical = 6.dp),
  ) {
    BasicText(
      text = text,
      style = TextStyle(
        color = pillFg,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.25.sp,
      ),
    )
  }
}

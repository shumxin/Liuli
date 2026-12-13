package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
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
}

private val InputEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val ErrorLeaveEase = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/**
 * Liquid Glass Text Input (`TYPE`) aligned with `GlassInput`.
 *
 * - Empty: one continuous frosted glass capsule (`Clear` by default, or `Tinted` with [containerColor]).
 * - Typed (when [clearable] is true): a round clear droplet (`×`) pinches off the trailing end
 *   at `0.25 × height` gap while the capsule pulls back to make room; tapping it clears the value
 *   and melts the droplet back in.
 * - Supports [startText]/[endText] (or custom [startContent]/[endContent]) adornments inside the
 *   glass, and horizontal validation shake (`200ms`) driven by [isError] or incrementing [shakeKey].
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

  val showDroplet = clearable && value.isNotEmpty() && enabled && !readOnly
  val dropletGap = LiuliInputDefaults.dropletGap(size)
  val dropletSlotTarget = if (showDroplet) size.height + dropletGap else 0.dp
  val dropletSlotWidth by animateDpAsState(
    targetValue = dropletSlotTarget,
    animationSpec = if (a11y.reduceMotion) tween(1) else tween(300, easing = InputEase),
    label = "inputDropletSlot",
  )
  val dropletProgress by animateFloatAsState(
    targetValue = if (showDroplet) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) tween(1) else tween(if (showDroplet) 280 else 160, easing = InputEase),
    label = "inputDropletAlpha",
  )

  // Validation shake: [0, -2, 2, -2, 2, 0] over 200ms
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
      val amp = with(density) { 3.dp.toPx() }
      shakeOffsetPx.snapTo(0f)
      shakeOffsetPx.animateTo(
        targetValue = 0f,
        animationSpec = keyframes {
          durationMillis = LiuliInputDefaults.ShakeDurationMs
          -amp at 40
          amp at 80
          -amp at 120
          amp at 160
          0f at 200
        },
      )
    }
  }

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val borderColor = if (isError) {
    (if (colors.isDark) Color(0xFFFF5C6C) else Color(0xFFCE2C3C)).copy(alpha = 0.55f)
  } else if (colors.isDark) {
    Color.White.copy(alpha = 0.20f)
  } else {
    Color.Black.copy(alpha = 0.10f)
  }
  val effectiveTint = if (material == LiuliButtonMaterial.Tinted && containerColor != Color.Unspecified) {
    1f
  } else if (colors.isDark) {
    0.72f
  } else {
    tint
  }

  Row(
    modifier = modifier
      .graphicsLayer {
        translationX = shakeOffsetPx.value
        alpha = if (enabled) 1f else 0.40f
      },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Primary glass capsule body
    LiuliCard(
      modifier = Modifier
        .weight(1f)
        .height(size.height),
      shape = ContinuousRoundedCornerShape.Capsule,
      tint = effectiveTint,
      blur = blur,
      containerColor = if (material == LiuliButtonMaterial.Tinted) containerColor else Color.Unspecified,
      borderColor = borderColor,
      backdrop = effectiveBackdrop,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(size.height)
          .padding(horizontal = size.horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (startContent != null) {
          startContent(textPrimary.copy(alpha = 0.60f))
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
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (endContent != null) {
          endContent(textPrimary.copy(alpha = 0.60f))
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
    }

    // Pinched-off clear droplet at the trailing end
    if (dropletSlotWidth > 1.dp) {
      Box(
        modifier = Modifier
          .width(dropletSlotWidth)
          .height(size.height),
        contentAlignment = Alignment.CenterEnd,
      ) {
        LiuliCard(
          modifier = Modifier
            .size(size.height)
            .graphicsLayer {
              alpha = dropletProgress
              val s = 0.72f + 0.28f * dropletProgress
              scaleX = s
              scaleY = s
            }
            .clickable(
              enabled = showDroplet,
              role = Role.Button,
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { onValueChange("") },
            ),
          shape = ContinuousRoundedCornerShape.Capsule,
          tint = effectiveTint,
          blur = blur,
          containerColor = if (material == LiuliButtonMaterial.Tinted) containerColor else Color.Unspecified,
          borderColor = borderColor,
          backdrop = effectiveBackdrop,
        ) {
          Box(
            modifier = Modifier.size(size.height),
            contentAlignment = Alignment.Center,
          ) {
            val crossScale = 0.40f + 0.60f * dropletProgress
            Canvas(
              modifier = Modifier
                .size(14.dp)
                .graphicsLayer {
                  scaleX = crossScale
                  scaleY = crossScale
                  alpha = dropletProgress * 0.72f
                },
            ) {
              val pad = this.size.minDimension * 0.20f
              val strokeW = 2.dp.toPx()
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
 * Rises in from below (`+20dp`, scale `0.9`) on a spring when [message] is non-null (or when
 * [triggerKey] increments), stays visible for [hideAfterMs] (`2000ms` by default; `0L` keeps it
 * visible until cleared), and floats upward and out smoothly.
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

  LaunchedEffect(message, triggerKey, hideAfterMs, a11y.reduceMotion) {
    if (message.isNullOrBlank()) {
      if (displayed != null) {
        onShownChange?.invoke(false)
        if (a11y.reduceMotion) {
          alphaAnim.snapTo(0f)
        } else {
          alphaAnim.animateTo(0f, tween(160, easing = ErrorLeaveEase))
        }
        displayed = null
      }
      return@LaunchedEffect
    }

    displayed = message
    onShownChange?.invoke(true)

    val fromY = with(density) { 18.dp.toPx() }
    val leaveY = with(density) { -16.dp.toPx() }

    if (a11y.reduceMotion) {
      translateYAnim.snapTo(0f)
      scaleAnim.snapTo(1f)
      alphaAnim.snapTo(1f)
    } else {
      translateYAnim.snapTo(fromY)
      scaleAnim.snapTo(0.90f)
      alphaAnim.snapTo(0f)
      coroutineScope {
        launch { alphaAnim.animateTo(1f, tween(160)) }
        launch { translateYAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 460f)) }
        launch { scaleAnim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 460f)) }
      }
    }

    if (hideAfterMs > 0L) {
      delay(hideAfterMs)
      onShownChange?.invoke(false)
      if (a11y.reduceMotion) {
        alphaAnim.snapTo(0f)
      } else {
        coroutineScope {
          launch { translateYAnim.animateTo(leaveY, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
          launch { scaleAnim.animateTo(1.20f, tween(LiuliInputDefaults.ErrorLeaveDurationMs, easing = ErrorLeaveEase)) }
          launch { alphaAnim.animateTo(0f, tween(220, easing = ErrorLeaveEase)) }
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
        alpha = alphaAnim.value
        translationY = translateYAnim.value
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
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
        letterSpacing = 0.2.sp,
      ),
    )
  }
}

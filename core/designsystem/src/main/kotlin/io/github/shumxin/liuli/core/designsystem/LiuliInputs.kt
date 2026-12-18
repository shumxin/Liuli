package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliSprings
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Layer 3 matte inset input field (`44.dp`, `12.dp` continuous corner, luminous focus ring,
 * and semantic helper/error line) following Liquid-Glass-Design-Spec legibility rules.
 */
@Composable
fun LiuliTextField(
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  helperText: String? = null,
  isError: Boolean = false,
  enabled: Boolean = true,
  singleLine: Boolean = true,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  var focused by remember { mutableStateOf(false) }

  val fillColor = if (colors.isDark) {
    Color.Black.copy(alpha = if (a11y.reduceTransparency) 0.50f else 0.36f)
  } else {
    Color.White.copy(alpha = if (a11y.reduceTransparency) 0.92f else 0.72f)
  }

  val borderColor = when {
    isError -> colors.accentCoral
    focused -> colors.inkPrimary.copy(alpha = 0.42f)
    a11y.highContrast -> colors.inkPrimary.copy(alpha = 0.30f)
    else -> colors.hairline
  }
  val borderWidth = if (focused || isError) 1.dp else 0.5.dp
  val shape = LiuliTheme.shapes.md

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 44.dp)
        .clip(shape)
        .background(fillColor)
        .border(width = borderWidth, color = borderColor, shape = shape)
        .padding(horizontal = 14.dp, vertical = 11.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (value.isEmpty() && placeholder.isNotEmpty()) {
        BasicText(
          text = placeholder,
          style = TextStyle(color = colors.inkTertiary, fontSize = 14.sp),
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        modifier = Modifier
          .fillMaxWidth()
          .onFocusChanged { focused = it.isFocused },
        textStyle = TextStyle(
          color = if (enabled) colors.inkPrimary else colors.inkTertiary,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
        ),
        cursorBrush = SolidColor(if (isError) colors.accentCoral else colors.accentBlue),
      )
    }

    if (helperText != null) {
      Spacer(Modifier.height(6.dp))
      BasicText(
        text = helperText,
        modifier = Modifier.padding(horizontal = 4.dp),
        style = TextStyle(
          color = if (isError) colors.accentCoral else colors.inkSecondary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
        ),
      )
    }
  }
}

/**
 * Tactile spring-animated Liuli circular radio indicator.
 */
@Composable
fun LiuliRadioButton(
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  accentColor: Color = LiuliTheme.colors.accentBlue,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val anim by animateFloatAsState(
    targetValue = if (selected) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) snap() else LiuliSprings.IconPress,
    label = "radioAnim",
  )

  Box(
    modifier = modifier
      .size(24.dp)
      .clip(CircleShape)
      .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
      .border(
        width = if (selected) 2.dp else 1.5.dp,
        color = if (selected) accentColor else colors.inkSecondary.copy(alpha = 0.45f),
        shape = CircleShape,
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
        role = Role.RadioButton,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    if (anim > 0.05f) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .graphicsLayer {
            scaleX = anim
            scaleY = anim
            alpha = anim
          }
          .clip(CircleShape)
          .background(accentColor),
      )
    }
  }
}

/**
 * Selectable Liquid Glass filter/category chip pill.
 */
@Composable
fun LiuliChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val style = remember(selected, accentColor) {
    LiuliStyle.Control.copy(
      tintColor = if (selected) accentColor.copy(alpha = 0.56f) else Color.Unspecified,
      rimStyle = LiuliRimStyle.Field,
      shadowElevation = if (selected) 8.dp else 4.dp,
    )
  }

  LiuliSurface(
    modifier = modifier
      .height(34.dp)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        role = Role.Tab,
        onClick = onClick,
      ),
    shape = LiuliTheme.shapes.capsule,
    style = style,
    backdrop = backdrop,
    contentAlignment = Alignment.Center,
  ) {
    BasicText(
      text = label,
      modifier = Modifier.padding(horizontal = 14.dp),
      style = TextStyle(
        color = if (selected) Color.White else colors.inkPrimary,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        shadow = liuliTextShadow(isDark = selected || colors.isDark),
      ),
    )
  }
}

/**
 * Horizontally scrollable row of [LiuliChip] tabs.
 */
@Composable
fun LiuliChipTabRow(
  items: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = null,
  contentPadding: androidx.compose.foundation.layout.PaddingValues =
    androidx.compose.foundation.layout.PaddingValues(0.dp),
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(contentPadding),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    items.forEachIndexed { index, label ->
      LiuliChip(
        label = label,
        selected = index == selectedIndex,
        onClick = { onSelect(index) },
        backdrop = backdrop,
      )
    }
  }
}

/**
 * Pure clamping logic for [LiuliStepper] (unit-testable).
 */
internal fun stepClamped(current: Int, delta: Int, range: IntRange): Int =
  (current + delta).coerceIn(range.first, range.last)

/**
 * Single-body Liquid Glass numeric stepper (`− | value | +`) aligned with [LiuliButtonGroup] and
 * [LiuliFloatingToolbar] optics.
 *
 * Uses one continuous refractive (`Clear`) or sculpted 3D (`Tinted`) glass capsule at the standard
 * `Sm 32 / Md 40 / Lg 48 dp` height scale, whole-body press swell with directional white `LIGHT + GLOW`
 * sweeping from whichever side (`−` or `+`) was pressed, crisp vector glyphs, hairline separators,
 * and rolling odometer digits via [LiuliCounter].
 */
@Composable
fun LiuliStepper(
  value: Int,
  onValueChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: IntRange = 0..100,
  step: Int = 1,
  size: LiuliButtonSize = LiuliButtonSize.Md,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  tint: Float = LiuliToolbarDefaults.DefaultClearTint,
  containerColor: Color = Color.Unspecified,
  contentColor: Color = Color.Unspecified,
  enabled: Boolean = true,
  backdrop: LiuliBackdropState? = null,
  valueFormatter: ((Int) -> String)? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val interactiveState = rememberLiuliInteractiveState()
  val canDec = enabled && value > valueRange.first
  val canInc = enabled && value < valueRange.last

  val resolvedContainer = when {
    material == LiuliButtonMaterial.Clear -> containerColor
    containerColor != Color.Unspecified -> containerColor
    colors.isDark -> Color(0xFF1F2229)
    else -> Color.White
  }
  val resolvedBorder = when {
    material == LiuliButtonMaterial.Tinted && resolvedContainer == Color.White && !colors.isDark ->
      Color.Black.copy(alpha = 0.10f)
    else -> Color.Unspecified
  }
  val resolvedInk = LiuliToolbarDefaults.resolveInkColor(
    material = material,
    containerColor = resolvedContainer,
    isDark = colors.isDark,
    override = contentColor,
  )
  val style = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = resolvedContainer,
    borderColor = resolvedBorder,
    enabled = enabled,
  )

  val buttonSlotWidth = when (size) {
    LiuliButtonSize.Sm -> 32.dp
    LiuliButtonSize.Md -> 38.dp
    LiuliButtonSize.Lg, LiuliButtonSize.Xl -> 44.dp
  }
  val valueMinWidth = when (size) {
    LiuliButtonSize.Sm -> 34.dp
    LiuliButtonSize.Md -> 40.dp
    LiuliButtonSize.Lg, LiuliButtonSize.Xl -> 46.dp
  }
  val dividerHeight = (size.iconSize).coerceAtLeast(14.dp)
  val valueTextStyle = remember(resolvedInk, size) {
    TextStyle(
      color = resolvedInk,
      fontSize = size.fontSize,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
      fontFeatureSettings = "tnum",
    )
  }

  LiuliSurface(
    modifier = modifier
      .height(size.height)
      .alpha(if (enabled) 1f else 0.42f)
      .liuliInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.08f,
        enableDragSquish = true,
      ),
    shape = LiuliTheme.shapes.capsule,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StepperIconSlot(
        isPlus = false,
        enabled = canDec,
        slotWidth = buttonSlotWidth,
        slotHeight = size.height - 6.dp,
        iconSize = size.iconSize - 2.dp,
        ink = resolvedInk,
        reduceMotion = a11y.reduceMotion,
        description = "Decrease",
        onClick = { onValueChange(stepClamped(value, -step, valueRange)) },
      )

      Box(
        modifier = Modifier
          .width(1.dp)
          .height(dividerHeight)
          .background(resolvedInk.copy(alpha = 0.16f)),
      )

      Box(
        modifier = Modifier
          .widthIn(min = valueMinWidth)
          .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (valueFormatter != null) {
          BasicText(
            text = valueFormatter(value),
            maxLines = 1,
            style = valueTextStyle,
          )
        } else {
          LiuliCounter(
            value = value.toDouble(),
            style = valueTextStyle,
            maximumFractionDigits = 0,
          )
        }
      }

      Box(
        modifier = Modifier
          .width(1.dp)
          .height(dividerHeight)
          .background(resolvedInk.copy(alpha = 0.16f)),
      )

      StepperIconSlot(
        isPlus = true,
        enabled = canInc,
        slotWidth = buttonSlotWidth,
        slotHeight = size.height - 6.dp,
        iconSize = size.iconSize - 2.dp,
        ink = resolvedInk,
        reduceMotion = a11y.reduceMotion,
        description = "Increase",
        onClick = { onValueChange(stepClamped(value, step, valueRange)) },
      )
    }
  }
}

@Composable
private fun StepperIconSlot(
  isPlus: Boolean,
  enabled: Boolean,
  slotWidth: androidx.compose.ui.unit.Dp,
  slotHeight: androidx.compose.ui.unit.Dp,
  iconSize: androidx.compose.ui.unit.Dp,
  ink: Color,
  reduceMotion: Boolean,
  description: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reduceMotion) 0.92f else 1f,
    animationSpec = tween(90),
    label = "stepperIconScale",
  )

  Box(
    modifier = Modifier
      .width(slotWidth)
      .height(slotHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .alpha(if (enabled) 1f else 0.34f)
      .clip(ContinuousRoundedCornerShape.Capsule)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      )
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(iconSize)) {
      val s = size.minDimension / 24f
      val stroke = 2.15f * s
      drawLine(
        color = ink,
        start = Offset(5.5f * s, 12f * s),
        end = Offset(18.5f * s, 12f * s),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
      if (isPlus) {
        drawLine(
          color = ink,
          start = Offset(12f * s, 5.5f * s),
          end = Offset(12f * s, 18.5f * s),
          strokeWidth = stroke,
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

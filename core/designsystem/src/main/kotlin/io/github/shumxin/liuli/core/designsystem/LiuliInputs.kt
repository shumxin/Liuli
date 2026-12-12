package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliSprings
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
 * Tactile spring-animated Liuli checkbox with continuous rounded corners.
 */
@Composable
fun LiuliCheckbox(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  accentColor: Color = LiuliTheme.colors.accentBlue,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val shape = remember { ContinuousRoundedCornerShape(7.dp) }
  val anim by animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) snap() else LiuliSprings.IconPress,
    label = "checkboxAnim",
  )

  Box(
    modifier = modifier
      .size(24.dp)
      .clip(shape)
      .background(if (checked) accentColor else colors.trackInactive.copy(alpha = 0.35f))
      .border(
        width = 1.dp,
        color = if (checked) Color.White.copy(alpha = 0.45f) else colors.inkSecondary.copy(alpha = 0.45f),
        shape = shape,
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
        role = Role.Checkbox,
        onClick = { onCheckedChange(!checked) },
      ),
    contentAlignment = Alignment.Center,
  ) {
    if (anim > 0.05f) {
      BasicText(
        text = "✓",
        modifier = Modifier.graphicsLayer {
          scaleX = 0.6f + 0.4f * anim
          scaleY = 0.6f + 0.4f * anim
          alpha = anim
        },
        style = TextStyle(
          color = Color.White,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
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
 * Compact Liquid Glass numeric stepper (`− / value / +`) with tabular digits (`tnum`).
 */
@Composable
fun LiuliStepper(
  value: Int,
  onValueChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
  valueRange: IntRange = 0..100,
  step: Int = 1,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val canDec = value > valueRange.first
  val canInc = value < valueRange.last

  LiuliSurface(
    modifier = modifier.height(36.dp),
    shape = LiuliTheme.shapes.capsule,
    style = LiuliStyle.Control.copy(
      rimStyle = LiuliRimStyle.Field,
      shadowElevation = 6.dp,
    ),
    backdrop = backdrop,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .clickable(
            enabled = canDec,
            role = Role.Button,
            onClick = { onValueChange(stepClamped(value, -step, valueRange)) },
          ),
        contentAlignment = Alignment.Center,
      ) {
        BasicText(
          text = "−",
          style = TextStyle(
            color = if (canDec) colors.inkPrimary else colors.inkTertiary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      }

      BasicText(
        text = value.toString(),
        modifier = Modifier.widthIn(min = 34.dp),
        style = TextStyle(
          color = colors.inkPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          fontFeatureSettings = "tnum",
        ),
      )

      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .clickable(
            enabled = canInc,
            role = Role.Button,
            onClick = { onValueChange(stepClamped(value, step, valueRange)) },
          ),
        contentAlignment = Alignment.Center,
      ) {
        BasicText(
          text = "+",
          style = TextStyle(
            color = if (canInc) colors.inkPrimary else colors.inkTertiary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }
  }
}

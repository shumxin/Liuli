package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.concentricRadius
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

@Immutable
data class LiuliSelectOption<T>(
  val value: T,
  val label: String,
  val disabled: Boolean = false,
)

/**
 * Liquid Glass Select (`https://liquidglass.onemorethink.dev/docs/select`).
 *
 * Its trigger wears Clear [LiuliButton] glass (`48dp` capsule, `256dp` default width). Opening
 * stretches a frosted [LiuliCard] option list out from the trigger across a `12dp` gap with
 * staggered item arrival; closing plays the exact reverse motion.
 */
@Composable
fun <T> LiuliSelect(
  options: List<LiuliSelectOption<T>>,
  value: T?,
  onValueChange: (T) -> Unit,
  modifier: Modifier = Modifier,
  label: String? = null,
  placeholder: String = "Select an option",
  enabled: Boolean = true,
  quick: Boolean = false,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val interactiveState = rememberLiuliInteractiveState()

  var expanded by remember { mutableStateOf(false) }
  var popupProgress by remember { mutableFloatStateOf(0f) }
  var triggerWidthPx by remember { mutableIntStateOf(0) }
  val neckTension = if (a11y.reduceMotion) 0f else resolvePopupNeckTension(popupProgress)
  val sagPx = with(density) { 4.5.dp.toPx() }

  val selectedOption = remember(options, value) {
    options.firstOrNull { it.value == value }
  }
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = tween(if (a11y.reduceMotion) 0 else if (quick) 180 else 280),
    label = "selectChevron",
  )

  val triggerStyle = resolveLiuliButtonStyle(
    material = LiuliButtonMaterial.Clear,
    tint = 0.6f,
    borderColor = if (colors.isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f),
    enabled = enabled,
  )

  val gapPx = with(density) { 12.dp.roundToPx() }
  val marginPx = with(density) { 8.dp.roundToPx() }
  val positionProvider = remember(gapPx, marginPx) {
    LiuliAnchoredPopupPositionProvider(
      placement = LiuliPopupPlacement.Below,
      horizontalAlignment = Alignment.Start,
      gapPx = gapPx,
      marginPx = marginPx,
    )
  }
  val matchWidthDp = with(density) { triggerWidthPx.toDp() }.coerceAtLeast(180.dp)

  Column(
    modifier = modifier.width(256.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (!label.isNullOrEmpty()) {
      BasicText(
        text = label,
        style = TextStyle(
          color = colors.inkPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
        ),
      )
    }

    Box(modifier = Modifier.fillMaxWidth()) {
      LiuliSurface(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .alpha(if (enabled) 1f else 0.40f)
          .graphicsLayer {
            // Calm viscous downward sag & subtle elongation toward the pulling glass neck (GOOEY)
            translationY = neckTension * sagPx
            scaleX = 1f - neckTension * 0.012f
            scaleY = 1f + neckTension * 0.022f
          }
          .onSizeChanged {
            triggerWidthPx = it.width
          }
          .liuliInteractiveFeedback(
            state = interactiveState,
            enabled = enabled,
            accessibility = a11y,
            pressScale = 1.02f,
            enableDragSquish = false,
          )
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = enabled,
            role = Role.DropdownList,
            onClick = { expanded = !expanded },
          )
          .semantics {
            if (!label.isNullOrEmpty()) contentDescription = label
            if (!enabled) disabled()
          },
        shape = ContinuousRoundedCornerShape.Capsule,
        style = triggerStyle,
        backdrop = backdrop,
        interactiveState = interactiveState,
        contentAlignment = Alignment.CenterStart,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = selectedOption?.label ?: placeholder,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
          Box(
            modifier = Modifier
              .size(16.dp)
              .graphicsLayer { rotationZ = chevronRotation },
            contentAlignment = Alignment.Center,
          ) {
            SelectChevronIcon(tint = colors.inkPrimary.copy(alpha = 0.60f))
          }
        }
      }

      LiuliPopupHost(
        expanded = expanded,
        onDismissRequest = { expanded = false },
        opening = LiuliPopupOpening.Stretch,
        popupPositionProvider = positionProvider,
        transformOrigin = TransformOrigin(0.5f, 0f),
        cornerRadius = 24.dp,
        quick = quick,
        backdrop = backdrop,
        onProgressChange = { popupProgress = it },
        modifier = Modifier.width(matchWidthDp),
      ) { openProgress ->
        val itemShape = remember { ContinuousRoundedCornerShape(concentricRadius(24.dp, 6.dp)) }
        val selectedBg = if (colors.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.065f)
        val itemRisePx = with(density) { 6.dp.toPx() }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 288.dp)
            .verticalScroll(rememberScrollState())
            .padding(6.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          options.forEachIndexed { idx, option ->
            val isSelected = option.value == value
            val itemProgress = if (a11y.reduceMotion) 1f else popupStaggerProgress(openProgress, idx)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .graphicsLayer {
                  alpha = itemProgress * (if (option.disabled) 0.40f else 1f)
                  // Options gently rise upward (+6dp -> 0) into place matching glass-popup.tsx
                  translationY = (1f - itemProgress) * itemRisePx
                }
                .clip(itemShape)
                .background(if (isSelected) selectedBg else Color.Transparent)
                .clickable(
                  enabled = !option.disabled,
                  role = Role.RadioButton,
                  onClick = {
                    onValueChange(option.value)
                    expanded = false
                  },
                )
                .padding(horizontal = 14.dp)
                .semantics {
                  role = Role.RadioButton
                  selected = isSelected
                  if (option.disabled) disabled()
                },
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BasicText(
                text = option.label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 15.sp,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                ),
              )
              if (isSelected) {
                Box(modifier = Modifier.size(15.dp)) {
                  SelectCheckIcon(tint = colors.inkPrimary)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SelectChevronIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.13f
    val path = Path().apply {
      moveTo(size.width * 0.22f, size.height * 0.36f)
      lineTo(size.width * 0.50f, size.height * 0.66f)
      lineTo(size.width * 0.78f, size.height * 0.36f)
    }
    drawPath(path, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun SelectCheckIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.15f
    val path = Path().apply {
      moveTo(size.width * 0.18f, size.height * 0.52f)
      lineTo(size.width * 0.42f, size.height * 0.76f)
      lineTo(size.width * 0.84f, size.height * 0.26f)
    }
    drawPath(path, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

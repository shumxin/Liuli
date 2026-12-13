package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.UnevenContinuousRoundedCornerShape

/**
 * Two visual forms for [LiuliAccordion]:
 * - [Pills]: compact `56dp` pills that grow in width and height into frosted cards.
 * - [Tiles]: a joined vertical stack of tiles that part with `10dp` gaps when opened.
 */
enum class LiuliAccordionVariant {
  Pills,
  Tiles,
}

/**
 * An item displayed inside [LiuliAccordion].
 */
@Immutable
data class LiuliAccordionEntry(
  val value: String,
  val title: String,
  val body: String = "",
  val disabled: Boolean = false,
  val content: (@Composable () -> Unit)? = null,
)

/**
 * Computed corner radii for a single tile in [LiuliAccordionVariant.Tiles].
 */
@Immutable
data class LiuliTileCorners(
  val top: Dp,
  val bottom: Dp,
  val topGap: Dp,
  val bottomGap: Dp,
)

/**
 * Spec tokens and pure state helpers for [LiuliAccordion] aligned with Liquid Glass `Accordion` (`EXPAND`).
 */
object LiuliAccordionDefaults {
  val PillHeight: Dp = 56.dp
  val PillCornerRadius: Dp = 28.dp
  val PillGap: Dp = 10.dp
  val TileCornerRadius: Dp = 18.dp
  val TilePartGap: Dp = 10.dp
  val Blur: Dp = 10.25.dp
  const val DefaultTint: Float = 0.60f

  /**
   * Computes the next open item set when [target] is toggled.
   */
  fun toggle(
    openValues: Set<String>,
    target: String,
    multiple: Boolean,
    collapsible: Boolean,
  ): Set<String> {
    val isOpen = target in openValues
    return if (isOpen) {
      if (!collapsible && openValues.size == 1) openValues else openValues - target
    } else {
      if (multiple) openValues + target else setOf(target)
    }
  }

  /**
   * Steps to the previous (`delta = -1`) or next (`delta = +1`) enabled item from [current].
   */
  fun step(
    entries: List<LiuliAccordionEntry>,
    current: String?,
    delta: Int,
  ): String? {
    if (entries.isEmpty() || current == null || delta == 0) return null
    val idx = entries.indexOfFirst { it.value == current }
    if (idx < 0) return null
    var cursor = idx + delta
    while (cursor in entries.indices) {
      if (!entries[cursor].disabled) return entries[cursor].value
      cursor += delta
    }
    return null
  }

  /**
   * Computes dynamic corner rounding and neighbor separation for tile [index].
   * Open tiles get all four corners rounded (`18dp`) and `10dp` vertical spacing; adjacent closed
   * tiles round the edge facing an open neighbor.
   */
  fun tileCorners(
    index: Int,
    count: Int,
    openIndices: Set<Int>,
  ): LiuliTileCorners {
    val isOpen = index in openIndices
    val prevOpen = (index - 1) in openIndices
    val nextOpen = (index + 1) in openIndices
    val topRound = index == 0 || isOpen || prevOpen
    val bottomRound = index == count - 1 || isOpen || nextOpen
    return LiuliTileCorners(
      top = if (topRound) TileCornerRadius else 0.dp,
      bottom = if (bottomRound) TileCornerRadius else 0.dp,
      topGap = if (isOpen && index > 0) TilePartGap else 0.dp,
      bottomGap = if (isOpen && index < count - 1) TilePartGap else 0.dp,
    )
  }
}

private val PillMorphEase = CubicBezierEasing(0.645f, 0.045f, 0.355f, 1f)
private val AnswerEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Liquid Glass Accordion (`EXPAND`) aligned with `GlassAccordion`.
 *
 * - [LiuliAccordionVariant.Pills]: each closed entry is a compact `56dp` frosted glass pill;
 *   tapping expands it in width and height into a `28dp`-rounded card while siblings make room,
 *   with optional Previous / Next / Close glass controls while a card is open.
 * - [LiuliAccordionVariant.Tiles]: a continuous stack of frosted glass tiles that part away by
 *   `10dp` on a bouncy spring when opened and round facing neighbor corners (`18dp`).
 */
@Composable
fun LiuliAccordion(
  entries: List<LiuliAccordionEntry>,
  openValues: Set<String>,
  onOpenValuesChange: (Set<String>) -> Unit,
  modifier: Modifier = Modifier,
  variant: LiuliAccordionVariant = LiuliAccordionVariant.Pills,
  multiple: Boolean = false,
  collapsible: Boolean = true,
  bounce: Boolean = true,
  quick: Boolean = false,
  showControls: Boolean = true,
  tint: Float = LiuliAccordionDefaults.DefaultTint,
  blur: Dp = LiuliAccordionDefaults.Blur,
  backdrop: LiuliBackdropState? = null,
) {
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current
  when (variant) {
    LiuliAccordionVariant.Pills -> PillsAccordion(
      entries = entries,
      openValues = openValues,
      onOpenValuesChange = onOpenValuesChange,
      modifier = modifier,
      multiple = multiple,
      collapsible = collapsible,
      quick = quick,
      showControls = showControls,
      tint = tint,
      blur = blur,
      backdrop = effectiveBackdrop,
    )
    LiuliAccordionVariant.Tiles -> TilesAccordion(
      entries = entries,
      openValues = openValues,
      onOpenValuesChange = onOpenValuesChange,
      modifier = modifier,
      multiple = multiple,
      collapsible = collapsible,
      bounce = bounce,
      quick = quick,
      tint = tint,
      blur = blur,
      backdrop = effectiveBackdrop,
    )
  }
}

@Composable
private fun PillsAccordion(
  entries: List<LiuliAccordionEntry>,
  openValues: Set<String>,
  onOpenValuesChange: (Set<String>) -> Unit,
  modifier: Modifier,
  multiple: Boolean,
  collapsible: Boolean,
  quick: Boolean,
  showControls: Boolean,
  tint: Float,
  blur: Dp,
  backdrop: LiuliBackdropState?,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)

  val activeValue = entries.firstOrNull { it.value in openValues }?.value
  val hasOpen = activeValue != null
  val prevValue = LiuliAccordionDefaults.step(entries, activeValue, -1)
  val nextValue = LiuliAccordionDefaults.step(entries, activeValue, +1)

  val morphMs = if (a11y.reduceMotion) 1 else if (quick) 280 else 450
  val controlsAlpha by animateFloatAsState(
    targetValue = if (hasOpen) 1f else 0f,
    animationSpec = tween(if (a11y.reduceMotion) 1 else 200),
    label = "accordionControlsAlpha",
  )

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (showControls && hasOpen) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = controlsAlpha },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AccordionControlCircle(
            glyph = "↑",
            enabled = prevValue != null,
            backdrop = backdrop,
            onClick = { if (prevValue != null) onOpenValuesChange(setOf(prevValue)) },
          )
          AccordionControlCircle(
            glyph = "↓",
            enabled = nextValue != null,
            backdrop = backdrop,
            onClick = { if (nextValue != null) onOpenValuesChange(setOf(nextValue)) },
          )
        }
        if (collapsible) {
          AccordionControlCircle(
            glyph = "×",
            enabled = true,
            backdrop = backdrop,
            onClick = { onOpenValuesChange(emptySet()) },
          )
        }
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(LiuliAccordionDefaults.PillGap),
      horizontalAlignment = Alignment.Start,
    ) {
      entries.forEach { entry ->
        val isOpen = entry.value in openValues
        LiuliCard(
          modifier = Modifier
            .then(if (isOpen) Modifier.fillMaxWidth() else Modifier)
            .widthIn(max = 400.dp)
            .animateContentSize(
              animationSpec = tween(durationMillis = morphMs, easing = PillMorphEase),
            )
            .graphicsLayer { alpha = if (entry.disabled) 0.40f else 1f },
          shape = ContinuousRoundedCornerShape(LiuliAccordionDefaults.PillCornerRadius),
          tint = if (colors.isDark) 0.72f else tint,
          blur = blur,
          borderColor = borderColor,
          backdrop = backdrop,
        ) {
          if (!isOpen) {
            // Compact 56dp pill trigger
            Row(
              modifier = Modifier
                .height(LiuliAccordionDefaults.PillHeight)
                .clickable(
                  enabled = !entry.disabled,
                  role = Role.Button,
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = {
                    onOpenValuesChange(
                      LiuliAccordionDefaults.toggle(openValues, entry.value, multiple, collapsible),
                    )
                  },
                )
                .padding(start = 16.dp, end = 24.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              PlusCircleGlyph(color = textPrimary)
              BasicText(
                text = entry.title,
                style = TextStyle(
                  color = textPrimary,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Medium,
                ),
              )
            }
          } else {
            // Expanded frosted card
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clickable(
                  enabled = collapsible && !showControls,
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = {
                    if (collapsible) {
                      onOpenValuesChange(
                        LiuliAccordionDefaults.toggle(openValues, entry.value, multiple, collapsible),
                      )
                    }
                  },
                )
                .padding(horizontal = 24.dp, vertical = 22.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (entry.content != null) {
                entry.content.invoke()
              } else {
                BasicText(
                  text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textPrimary)) {
                      append("${entry.title}. ")
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = textPrimary.copy(alpha = 0.82f))) {
                      append(entry.body)
                    }
                  },
                  style = TextStyle(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                  ),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TilesAccordion(
  entries: List<LiuliAccordionEntry>,
  openValues: Set<String>,
  onOpenValuesChange: (Set<String>) -> Unit,
  modifier: Modifier,
  multiple: Boolean,
  collapsible: Boolean,
  bounce: Boolean,
  quick: Boolean,
  tint: Float,
  blur: Dp,
  backdrop: LiuliBackdropState?,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)

  val openIndices = remember(entries, openValues) {
    entries.mapIndexedNotNull { idx, e -> if (e.value in openValues) idx else null }.toSet()
  }

  val dampingRatio = when {
    !bounce -> 1.0f
    quick -> 0.75f
    else -> 0.58f
  }
  val stiffness = if (quick) 545f else 300f

  val dpSpec = remember(a11y.reduceMotion, dampingRatio, stiffness) {
    if (a11y.reduceMotion) tween<Dp>(1) else spring(dampingRatio = dampingRatio, stiffness = stiffness)
  }
  val sizeSpec = remember(a11y.reduceMotion, dampingRatio, stiffness) {
    if (a11y.reduceMotion) tween<IntSize>(1) else spring(dampingRatio = dampingRatio, stiffness = stiffness)
  }

  Column(modifier = modifier.fillMaxWidth()) {
    entries.forEachIndexed { index, entry ->
      val isOpen = entry.value in openValues
      val target = LiuliAccordionDefaults.tileCorners(index, entries.size, openIndices)

      val topRadius by animateDpAsState(target.top, dpSpec, label = "tileTopR_$index")
      val bottomRadius by animateDpAsState(target.bottom, dpSpec, label = "tileBotR_$index")
      val topGap by animateDpAsState(target.topGap, dpSpec, label = "tileTopG_$index")
      val bottomGap by animateDpAsState(target.bottomGap, dpSpec, label = "tileBotG_$index")
      val chevronDeg by animateFloatAsState(
        targetValue = if (isOpen) 45f else 0f,
        animationSpec = if (a11y.reduceMotion) tween(1) else spring(dampingRatio = 0.72f, stiffness = stiffness),
        label = "tileIconRot_$index",
      )

      if (topGap > 0.dp) Spacer(Modifier.height(topGap))

      val shape = UnevenContinuousRoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomEnd = bottomRadius,
        bottomStart = bottomRadius,
      )

      LiuliCard(
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize(animationSpec = sizeSpec)
          .clip(shape)
          .border(width = 0.75.dp, color = borderColor, shape = shape)
          .graphicsLayer { alpha = if (entry.disabled) 0.40f else 1f },
        shape = ContinuousRoundedCornerShape(0.dp),
        tint = if (colors.isDark) 0.72f else tint,
        blur = blur,
        borderColor = Color.Transparent,
        backdrop = backdrop,
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable(
                enabled = !entry.disabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                  onOpenValuesChange(
                    LiuliAccordionDefaults.toggle(openValues, entry.value, multiple, collapsible),
                  )
                },
              )
              .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            BasicText(
              text = entry.title,
              modifier = Modifier.weight(1f),
              style = TextStyle(
                color = textPrimary,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
              ),
            )
            PlusGlyph(
              color = textPrimary.copy(alpha = 0.55f),
              modifier = Modifier.graphicsLayer { rotationZ = chevronDeg },
            )
          }

          AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(tween(if (a11y.reduceMotion) 1 else 260, easing = AnswerEase)) +
              expandVertically(animationSpec = sizeSpec),
            exit = fadeOut(tween(if (a11y.reduceMotion) 1 else 160)) +
              shrinkVertically(animationSpec = sizeSpec),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
            ) {
              if (entry.content != null) {
                entry.content.invoke()
              } else {
                BasicText(
                  text = entry.body,
                  style = TextStyle(
                    color = textPrimary.copy(alpha = 0.76f),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                  ),
                )
              }
            }
          }
        }
      }

      if (bottomGap > 0.dp) Spacer(Modifier.height(bottomGap))
    }
  }
}

@Composable
private fun AccordionControlCircle(
  glyph: String,
  enabled: Boolean,
  backdrop: LiuliBackdropState?,
  onClick: () -> Unit,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  LiuliButton(
    onClick = onClick,
    modifier = Modifier.size(40.dp),
    size = LiuliButtonSize.Md,
    contentPadding = PaddingValues(0.dp),
    enabled = enabled,
    backdrop = backdrop,
  ) {
    BasicText(
      text = glyph,
      style = TextStyle(
        color = tint,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

@Composable
private fun PlusCircleGlyph(color: Color) {
  Canvas(modifier = Modifier.size(24.dp)) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    drawCircle(color = color.copy(alpha = 0.10f), radius = size.minDimension / 2f)
    val arm = size.minDimension * 0.22f
    val strokeW = 1.8.dp.toPx()
    drawLine(color, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeW, StrokeCap.Round)
  }
}

@Composable
private fun PlusGlyph(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(16.dp)) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val arm = size.minDimension * 0.36f
    val strokeW = 1.9.dp.toPx()
    drawLine(color, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeW, StrokeCap.Round)
    drawLine(color, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeW, StrokeCap.Round)
  }
}

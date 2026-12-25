package io.github.shumxin.liuli.core.designsystem

import io.github.shumxin.liuli.core.model.liuliPlatformSdkInt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.LiuliOpticsSpec
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.UnevenContinuousRoundedCornerShape
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Two visual forms for [LiuliAccordion]:
 * - [Pills]: compact `56dp` pills that grow in width and height together into frosted cards.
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
 * Computed corner radii and separation gaps for a single tile in [LiuliAccordionVariant.Tiles].
 */
@Immutable
data class LiuliTileCorners(
  val top: Dp,
  val bottom: Dp,
  val topGap: Dp,
  val bottomGap: Dp,
)

/**
 * Timing budget for [LiuliAccordionVariant.Pills] aligned with `GlassAccordion` (`MORPH` / `MORPH_QUICK`).
 */
@Immutable
internal data class LiuliAccordionPillTimings(
  val openMs: Int,
  val closeMs: Int,
  val labelOutMs: Int,
  val labelInDelayMs: Int,
  val labelInMs: Int,
  val contentInDelayMs: Int,
  val contentInMs: Int,
  val contentOutMs: Int,
)

/**
 * Spring configuration for [LiuliAccordionVariant.Tiles] aligned with `GlassAccordion` (`STIFFNESS` / `TILES_QUICK`).
 */
@Immutable
internal data class LiuliAccordionTilesSpring(
  val dampingRatio: Float,
  val stiffness: Float,
)

/**
 * Spec tokens and pure state helpers for [LiuliAccordion] aligned with `GlassAccordion` (`EXPAND`).
 */
object LiuliAccordionDefaults {
  val PillHeight: Dp = 56.dp
  val PillCornerRadius: Dp = 28.dp
  val PillGap: Dp = 12.dp
  val PillMaxCardWidth: Dp = 400.dp
  val ControlButtonSize: Dp = 36.dp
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
private val QuickEase = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
private val AnswerEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

internal fun resolveLiuliAccordionPillTimings(quick: Boolean): LiuliAccordionPillTimings = if (quick) {
  LiuliAccordionPillTimings(
    openMs = 300,
    closeMs = 250,
    labelOutMs = 150,
    labelInDelayMs = 150,
    labelInMs = 150,
    contentInDelayMs = 100,
    contentInMs = 200,
    contentOutMs = 120,
  )
} else {
  LiuliAccordionPillTimings(
    openMs = 450,
    closeMs = 450,
    labelOutMs = 150,
    labelInDelayMs = 200,
    labelInMs = 300,
    contentInDelayMs = 150,
    contentInMs = 400,
    contentOutMs = 150,
  )
}

internal fun resolveLiuliAccordionTilesSpring(
  bounce: Boolean,
  quick: Boolean,
): LiuliAccordionTilesSpring = when {
  quick && bounce -> LiuliAccordionTilesSpring(dampingRatio = 0.75f, stiffness = 545f)
  quick -> LiuliAccordionTilesSpring(dampingRatio = 1.0f, stiffness = 545f)
  bounce -> LiuliAccordionTilesSpring(dampingRatio = 0.58f, stiffness = 300f)
  else -> LiuliAccordionTilesSpring(dampingRatio = 1.0f, stiffness = 300f)
}

/**
 * Pure surface style aligned with `glass-accordion.tsx` `OPTICS` + `DARK`:
 * 60% frosted tint (white Light / obsidian `#0B0D12` Dark), `10.25dp` blur, `1.5x` saturation,
 * radial edge bend, subtle 2dp lift shadow, and crisp hairline border.
 */
internal fun resolveLiuliAccordionSurfaceStyle(
  isDark: Boolean,
  tint: Float = LiuliAccordionDefaults.DefaultTint,
  blur: Dp = LiuliAccordionDefaults.Blur,
  reduceTransparency: Boolean = false,
): LiuliStyle {
  val clampedTint = tint.coerceIn(0f, 1f)
  val alpha = if (reduceTransparency) 0.96f else clampedTint
  val baseRgb = if (isDark) Color(0xFF0B0D12) else Color.White
  val borderCol = if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f)
  return LiuliStyle(
    variant = LiuliVariant.Regular,
    tintColor = baseRgb.copy(alpha = alpha),
    separatesTint = false,
    rimStyle = LiuliRimStyle.None,
    optics = LiuliOpticsSpec(
      blurRadius = blur.coerceAtLeast(0.dp),
      refractionBand = 16.dp,
      refractionStrength = 1.0f,
      cornerExponent = 12f,
      dispersion = 0f,
      saturation = 1.5f,
      rimIntensity = 0f,
      fresnelIntensity = 0f,
      mirrorStrength = 0f,
      causticStrength = 0f,
      innerShade = 0f,
      topReflectionStrength = 0f,
      radialBend = true,
      magnify = 0f,
      vastAreaThresholdPx = 1_200_000f,
    ),
    shadowElevation = 2.dp,
    interactive = false,
    isTintedMaterial = false,
    borderColor = borderCol,
    borderWidth = 0.6.dp,
  )
}

/**
 * Liquid Glass Accordion (`EXPAND`) aligned with `GlassAccordion`.
 *
 * - [LiuliAccordionVariant.Pills]: each closed entry is a compact `56dp` frosted glass pill with a
 *   `28dp` stroked plus-circle icon; tapping morphs width and height together (`450ms`, or `300ms` /
 *   `250ms` in `quick` tempo) into a `28dp`-rounded card while its label exits (`150ms`) and content
 *   rises `+16dp -> 0` once the card has room. Optional `36dp` Previous / Next / Close glass discs
 *   appear smoothly beside the list without shifting layout height.
 * - [LiuliAccordionVariant.Tiles]: a joined stack of frosted glass tiles that part away by `10dp`
 *   on a bouncy spring (`ζ = 0.58`, `k = 300`, or `ζ = 0.75`, `k = 545` when `quick`), rounding
 *   facing neighbor corners to `18dp` with a `180°` rotating chevron and blur-to-sharp answer reveal.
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
  val surfaceStyle = remember(colors.isDark, tint, blur, a11y.reduceTransparency) {
    resolveLiuliAccordionSurfaceStyle(
      isDark = colors.isDark,
      tint = tint,
      blur = blur,
      reduceTransparency = a11y.reduceTransparency,
    )
  }
  val timings = remember(quick) { resolveLiuliAccordionPillTimings(quick) }

  val activeValue = entries.firstOrNull { it.value in openValues }?.value
  val hasOpen = activeValue != null
  val prevValue = LiuliAccordionDefaults.step(entries, activeValue, -1)
  val nextValue = LiuliAccordionDefaults.step(entries, activeValue, +1)

  val controlsAlpha by animateFloatAsState(
    targetValue = if (hasOpen) 1f else 0f,
    animationSpec = tween(if (a11y.reduceMotion) 1 else if (hasOpen) 250 else 150),
    label = "accordionControlsAlpha",
  )
  val controlsScale by animateFloatAsState(
    targetValue = if (hasOpen || a11y.reduceMotion) 1f else 0.90f,
    animationSpec = tween(if (a11y.reduceMotion) 1 else 150),
    label = "accordionControlsScale",
  )

  // Floating side/corner controls match GlassAccordion: Previous & Next discs stacked vertically on
  // the start edge, Close disc at top-end, scaling & fading in without shifting the pill list.
  Box(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = if (showControls && collapsible) 44.dp else 0.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (showControls) {
        Column(
          modifier = Modifier.graphicsLayer {
            alpha = controlsAlpha
            scaleX = controlsScale
            scaleY = controlsScale
          },
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          AccordionControlCircle(
            icon = { AccordionChevronUpIcon(it) },
            contentDescription = "Previous",
            enabled = hasOpen && prevValue != null,
            backdrop = backdrop,
            onClick = { if (prevValue != null) onOpenValuesChange(setOf(prevValue)) },
          )
          AccordionControlCircle(
            icon = { AccordionChevronDownIcon(it) },
            contentDescription = "Next",
            enabled = hasOpen && nextValue != null,
            backdrop = backdrop,
            onClick = { if (nextValue != null) onOpenValuesChange(setOf(nextValue)) },
          )
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(end = if (showControls && collapsible) 0.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(LiuliAccordionDefaults.PillGap),
        horizontalAlignment = Alignment.Start,
      ) {
        entries.forEach { entry ->
          val isOpen = entry.value in openValues
          MorphingPillItem(
            entry = entry,
            isOpen = isOpen,
            collapsible = collapsible,
            showControls = showControls,
            quick = quick,
            timings = timings,
            textPrimary = textPrimary,
            surfaceStyle = surfaceStyle,
            backdrop = backdrop,
            onToggle = {
              onOpenValuesChange(
                LiuliAccordionDefaults.toggle(openValues, entry.value, multiple, collapsible),
              )
            },
          )
        }
      }
    }

    if (showControls && collapsible && controlsAlpha > 0.01f) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .graphicsLayer {
            alpha = controlsAlpha
            scaleX = controlsScale
            scaleY = controlsScale
          },
      ) {
        AccordionControlCircle(
          icon = { AccordionCloseIcon(it) },
          contentDescription = "Close",
          enabled = hasOpen,
          backdrop = backdrop,
          onClick = { onOpenValuesChange(emptySet()) },
        )
      }
    }
  }
}

@Composable
private fun MorphingPillItem(
  entry: LiuliAccordionEntry,
  isOpen: Boolean,
  collapsible: Boolean,
  showControls: Boolean,
  quick: Boolean,
  timings: LiuliAccordionPillTimings,
  textPrimary: Color,
  surfaceStyle: LiuliStyle,
  backdrop: LiuliBackdropState?,
  onToggle: () -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val colors = LiuliTheme.colors

  // Continuous width+height morph progress (0f = compact pill, 1f = expanded card)
  val morph = remember { Animatable(if (isOpen) 1f else 0f) }
  // Soft glass illumination flash when a pill opens (lightGlass(host) in glass-accordion.tsx)
  val openGlow = remember { Animatable(0f) }
  var prevOpen by remember { mutableStateOf(isOpen) }

  LaunchedEffect(isOpen, a11y.reduceMotion, quick) {
    val target = if (isOpen) 1f else 0f
    if (a11y.reduceMotion) {
      morph.snapTo(target)
      openGlow.snapTo(0f)
    } else {
      val remaining = abs(target - morph.value).coerceIn(0.15f, 1f)
      val baseMs = if (isOpen) timings.openMs else timings.closeMs
      val duration = (baseMs * remaining).roundToInt().coerceAtLeast(60)
      morph.animateTo(
        targetValue = target,
        animationSpec = tween(durationMillis = duration, easing = PillMorphEase),
      )
    }
  }

  LaunchedEffect(isOpen, a11y.reduceMotion) {
    if (isOpen && !prevOpen && !a11y.reduceMotion) {
      openGlow.snapTo(0f)
      openGlow.animateTo(1f, tween(durationMillis = 120, easing = AnswerEase))
      openGlow.animateTo(0f, tween(durationMillis = 260, easing = AnswerEase))
    }
    prevOpen = isOpen
  }

  // Label leaves fast (150ms, scale 1.0 -> 0.90 anchored left) and returns after card shrinks back
  val labelAlpha by animateFloatAsState(
    targetValue = if (isOpen) 0f else 1f,
    animationSpec = if (a11y.reduceMotion) {
      tween(1)
    } else if (isOpen) {
      tween(durationMillis = timings.labelOutMs, delayMillis = 0, easing = AnswerEase)
    } else {
      tween(
        durationMillis = timings.labelInMs,
        delayMillis = timings.labelInDelayMs,
        easing = if (quick) QuickEase else AnswerEase,
      )
    },
    label = "pillLabelAlpha_${entry.value}",
  )
  val labelScale by animateFloatAsState(
    targetValue = if (isOpen && !a11y.reduceMotion) 0.90f else 1f,
    animationSpec = if (a11y.reduceMotion) {
      tween(1)
    } else if (isOpen) {
      tween(durationMillis = timings.labelOutMs, delayMillis = 0, easing = AnswerEase)
    } else {
      tween(
        durationMillis = timings.labelInMs,
        delayMillis = timings.labelInDelayMs,
        easing = if (quick) QuickEase else AnswerEase,
      )
    },
    label = "pillLabelScale_${entry.value}",
  )

  // Card content waits for glass room (150ms / 100ms), rises +16dp -> 0, and exits fast (150ms / 120ms)
  val contentAlpha by animateFloatAsState(
    targetValue = if (isOpen) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) {
      tween(1)
    } else if (isOpen) {
      tween(
        durationMillis = timings.contentInMs,
        delayMillis = timings.contentInDelayMs,
        easing = if (quick) QuickEase else AnswerEase,
      )
    } else {
      tween(durationMillis = timings.contentOutMs, delayMillis = 0, easing = AnswerEase)
    },
    label = "pillContentAlpha_${entry.value}",
  )
  val contentRiseDp by animateDpAsState(
    targetValue = if (isOpen || a11y.reduceMotion) 0.dp else 16.dp,
    animationSpec = if (a11y.reduceMotion) {
      tween(1)
    } else if (isOpen) {
      tween(
        durationMillis = timings.contentInMs,
        delayMillis = timings.contentInDelayMs,
        easing = if (quick) QuickEase else AnswerEase,
      )
    } else {
      tween(durationMillis = timings.contentOutMs, delayMillis = 0, easing = AnswerEase)
    },
    label = "pillContentRise_${entry.value}",
  )

  val pillShape = remember { ContinuousRoundedCornerShape(LiuliAccordionDefaults.PillCornerRadius) }
  val maxCardWidthPx = with(density) { LiuliAccordionDefaults.PillMaxCardWidth.roundToPx() }
  val glowOverlayColor = if (colors.isDark) {
    Color.White.copy(alpha = 0.09f * openGlow.value)
  } else {
    Color.White.copy(alpha = 0.24f * openGlow.value)
  }

  LiuliSurface(
    modifier = Modifier
      .widthIn(max = LiuliAccordionDefaults.PillMaxCardWidth)
      .graphicsLayer { alpha = if (entry.disabled) 0.40f else 1f },
    shape = pillShape,
    style = surfaceStyle,
    backdrop = backdrop,
  ) {
    // Clipped morph container: measures the pill at its intrinsic label width and the card at its
    // full final card width (preventing text re-wrapping mid-morph), then interpolates W & H smoothly.
    Box(
      modifier = Modifier
        .clip(pillShape)
        .background(glowOverlayColor),
    ) {
      Layout(
        content = {
          // Child 0: Compact 56dp pill trigger
          Row(
            modifier = Modifier
              .height(LiuliAccordionDefaults.PillHeight)
              .graphicsLayer {
                alpha = labelAlpha
                scaleX = labelScale
                scaleY = labelScale
                transformOrigin = TransformOrigin(0f, 0.5f)
              }
              .clickable(
                enabled = !entry.disabled && !isOpen,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
              )
              .padding(start = 14.dp, end = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            PlusCircleGlyph(color = textPrimary)
            BasicText(
              text = entry.title,
              maxLines = 1,
              style = TextStyle(
                color = textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
              ),
            )
          }

          // Child 1: Expanded card body (always laid out at card width so text never re-wraps mid-morph)
          Column(
            modifier = Modifier
              .graphicsLayer {
                alpha = contentAlpha
                translationY = with(density) { contentRiseDp.toPx() }
              }
              .clickable(
                enabled = isOpen && collapsible && !showControls,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
              )
              .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (entry.content != null) {
              entry.content.invoke()
            } else {
              BasicText(
                text = buildAnnotatedString {
                  withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textPrimary)) {
                    append("${entry.title}. ")
                  }
                  withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = textPrimary.copy(alpha = 0.85f))) {
                    append(entry.body)
                  }
                },
                style = TextStyle(
                  fontSize = 15.sp,
                  lineHeight = 23.sp,
                ),
              )
            }
          }
        },
      ) { measurables, constraints ->
        val availMaxW = if (constraints.hasBoundedWidth) {
          minOf(constraints.maxWidth, maxCardWidthPx)
        } else {
          maxCardWidthPx
        }
        val labelPlaceable = measurables[0].measure(
          Constraints(minWidth = 0, maxWidth = availMaxW, minHeight = 0, maxHeight = constraints.maxHeight),
        )
        val cardPlaceable = measurables[1].measure(
          Constraints(minWidth = availMaxW, maxWidth = availMaxW, minHeight = 0, maxHeight = constraints.maxHeight),
        )
        val p = morph.value.coerceIn(0f, 1f)
        val width = (labelPlaceable.width + (cardPlaceable.width - labelPlaceable.width) * p).roundToInt()
          .coerceIn(constraints.minWidth, availMaxW)
        val height = (labelPlaceable.height + (cardPlaceable.height - labelPlaceable.height) * p).roundToInt()
          .coerceAtLeast(constraints.minHeight)
        layout(width, height) {
          if (labelAlpha > 0.005f) {
            labelPlaceable.placeRelative(0, 0)
          }
          if (contentAlpha > 0.005f) {
            cardPlaceable.placeRelative(0, 0)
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
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)
  val surfaceStyle = remember(colors.isDark, tint, blur, a11y.reduceTransparency) {
    resolveLiuliAccordionSurfaceStyle(
      isDark = colors.isDark,
      tint = tint,
      blur = blur,
      reduceTransparency = a11y.reduceTransparency,
    ).copy(borderColor = Color.Transparent, borderWidth = 0.dp)
  }

  val openIndices = remember(entries, openValues) {
    entries.mapIndexedNotNull { idx, e -> if (e.value in openValues) idx else null }.toSet()
  }

  val tilesSpring = remember(bounce, quick) {
    resolveLiuliAccordionTilesSpring(bounce = bounce, quick = quick)
  }
  val dpSpec = remember(a11y.reduceMotion, tilesSpring) {
    if (a11y.reduceMotion) tween<Dp>(1) else spring(dampingRatio = tilesSpring.dampingRatio, stiffness = tilesSpring.stiffness)
  }

  Column(modifier = modifier.fillMaxWidth()) {
    entries.forEachIndexed { index, entry ->
      val isOpen = entry.value in openValues
      val prevOpen = (index - 1) in openIndices
      val target = LiuliAccordionDefaults.tileCorners(index, entries.size, openIndices)

      val topRadius by animateDpAsState(target.top, dpSpec, label = "tileTopR_$index")
      val bottomRadius by animateDpAsState(target.bottom, dpSpec, label = "tileBotR_$index")
      val topGap by animateDpAsState(target.topGap, dpSpec, label = "tileTopG_$index")
      val bottomGap by animateDpAsState(target.bottomGap, dpSpec, label = "tileBotG_$index")
      val overlapY by animateDpAsState(
        targetValue = if (index > 0 && !isOpen && !prevOpen) (-0.75).dp else 0.dp,
        animationSpec = dpSpec,
        label = "tileOverlap_$index",
      )
      val chevronDeg by animateFloatAsState(
        targetValue = if (isOpen) 180f else 0f,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 1 else 200, easing = AnswerEase),
        label = "tileChevronRot_$index",
      )
      val answerAlpha by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = tween(
          durationMillis = if (a11y.reduceMotion) 1 else if (isOpen) 300 else 200,
          easing = AnswerEase,
        ),
        label = "tileAnswerAlpha_$index",
      )
      val answerBlur by animateDpAsState(
        targetValue = if (isOpen || a11y.reduceMotion) 0.dp else 2.dp,
        animationSpec = tween(durationMillis = if (a11y.reduceMotion) 1 else 300, easing = AnswerEase),
        label = "tileAnswerBlur_$index",
      )

      // Single unified spring driving ONLY the inner answer panel height so the outer tile's
      // rounded shape & border always hug the true animated bottom edge (zero straight-line clipping).
      val panelProgress = remember { Animatable(if (isOpen) 1f else 0f) }
      LaunchedEffect(isOpen, a11y.reduceMotion, tilesSpring) {
        val goal = if (isOpen) 1f else 0f
        if (a11y.reduceMotion) {
          panelProgress.snapTo(goal)
        } else {
          panelProgress.animateTo(
            targetValue = goal,
            animationSpec = spring(
              dampingRatio = tilesSpring.dampingRatio,
              stiffness = tilesSpring.stiffness,
            ),
          )
        }
      }

      // Subtle illumination flash when a tile parts open (lightGlass(host))
      val openGlow = remember { Animatable(0f) }
      var prevIsOpen by remember { mutableStateOf(isOpen) }
      LaunchedEffect(isOpen, a11y.reduceMotion) {
        if (isOpen && !prevIsOpen && !a11y.reduceMotion) {
          openGlow.snapTo(0f)
          openGlow.animateTo(1f, tween(durationMillis = 120, easing = AnswerEase))
          openGlow.animateTo(0f, tween(durationMillis = 260, easing = AnswerEase))
        }
        prevIsOpen = isOpen
      }

      val clampedTopGap = topGap.coerceAtLeast(0.dp)
      val clampedBottomGap = bottomGap.coerceAtLeast(0.dp)
      if (clampedTopGap > 0.dp) Spacer(Modifier.height(clampedTopGap))

      val shape = UnevenContinuousRoundedCornerShape(
        topStart = topRadius.coerceAtLeast(0.dp),
        topEnd = topRadius.coerceAtLeast(0.dp),
        bottomEnd = bottomRadius.coerceAtLeast(0.dp),
        bottomStart = bottomRadius.coerceAtLeast(0.dp),
      )
      val glowColor = if (colors.isDark) {
        Color.White.copy(alpha = 0.08f * openGlow.value)
      } else {
        Color.White.copy(alpha = 0.22f * openGlow.value)
      }

      LiuliSurface(
        modifier = Modifier
          .fillMaxWidth()
          .then(if (overlapY != 0.dp) Modifier.offset(y = overlapY) else Modifier)
          .clip(shape)
          .border(width = 0.75.dp, color = borderColor, shape = shape)
          .graphicsLayer { alpha = if (entry.disabled) 0.40f else 1f },
        shape = ContinuousRoundedCornerShape(0.dp),
        style = surfaceStyle,
        backdrop = backdrop,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(glowColor),
        ) {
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
              .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            BasicText(
              text = entry.title,
              modifier = Modifier.weight(1f),
              style = TextStyle(
                color = textPrimary,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
              ),
            )
            Box(
              modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = chevronDeg },
              contentAlignment = Alignment.Center,
            ) {
              AccordionChevronDownIcon(tint = textPrimary.copy(alpha = 0.60f), strokeFraction = 0.125f)
            }
          }

          val p = panelProgress.value
          if (isOpen || p > 0.002f) {
            val blurMod = if (liuliPlatformSdkInt() >= 31 && answerBlur > 0.1.dp) {
              Modifier.blur(answerBlur)
            } else {
              Modifier
            }
            Layout(
              modifier = Modifier
                .fillMaxWidth()
                .clipToBounds(),
              content = {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = answerAlpha }
                    .then(blurMod)
                    .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                ) {
                  if (entry.content != null) {
                    entry.content.invoke()
                  } else {
                    BasicText(
                      text = entry.body,
                      style = TextStyle(
                        color = textPrimary.copy(alpha = 0.70f),
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                      ),
                    )
                  }
                }
              },
            ) { measurables, constraints ->
              val placeable = measurables[0].measure(
                constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
              )
              val animatedH = (placeable.height * p).roundToInt().coerceAtLeast(0)
              layout(placeable.width, animatedH) {
                placeable.placeRelative(0, 0)
              }
            }
          }
        }
      }

      if (clampedBottomGap > 0.dp) Spacer(Modifier.height(clampedBottomGap))
    }
  }
}

@Composable
private fun AccordionControlCircle(
  icon: @Composable (Color) -> Unit,
  contentDescription: String,
  enabled: Boolean,
  backdrop: LiuliBackdropState?,
  onClick: () -> Unit,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  val style = resolveLiuliButtonStyle(
    material = LiuliButtonMaterial.Clear,
    tint = 0.6f,
    borderColor = if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f),
    enabled = enabled,
  )
  LiuliButton(
    onClick = onClick,
    modifier = Modifier
      .size(LiuliAccordionDefaults.ControlButtonSize)
      .semantics { this.contentDescription = contentDescription },
    size = LiuliButtonSize.Sm,
    pull = false,
    style = style,
    contentPadding = PaddingValues(0.dp),
    enabled = enabled,
    backdrop = backdrop,
  ) {
    Box(
      modifier = Modifier.size(18.dp),
      contentAlignment = Alignment.Center,
    ) {
      icon(tint)
    }
  }
}

/**
 * Crisp stroked `28dp` plus-in-circle matching `GlassAccordionTrigger` (`circle r=10` + `M8 12h8 M12 8v8`).
 */
@Composable
private fun PlusCircleGlyph(color: Color) {
  Canvas(modifier = Modifier.size(28.dp)) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val sw = size.minDimension * 0.068f
    drawCircle(
      color = color,
      radius = size.minDimension * 0.415f,
      center = Offset(cx, cy),
      style = Stroke(width = sw),
    )
    val arm = size.minDimension * 0.165f
    drawLine(color, Offset(cx - arm, cy), Offset(cx + arm, cy), sw, StrokeCap.Round)
    drawLine(color, Offset(cx, cy - arm), Offset(cx, cy + arm), sw, StrokeCap.Round)
  }
}

@Composable
private fun AccordionChevronUpIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * 0.13f
    val path = Path().apply {
      moveTo(w * 0.22f, h * 0.62f)
      lineTo(w * 0.50f, h * 0.34f)
      lineTo(w * 0.78f, h * 0.62f)
    }
    drawPath(path, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun AccordionChevronDownIcon(tint: Color, strokeFraction: Float = 0.13f) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * strokeFraction
    val path = Path().apply {
      moveTo(w * 0.22f, h * 0.36f)
      lineTo(w * 0.50f, h * 0.66f)
      lineTo(w * 0.78f, h * 0.36f)
    }
    drawPath(path, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun AccordionCloseIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * 0.13f
    drawLine(tint, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), sw, StrokeCap.Round)
  }
}

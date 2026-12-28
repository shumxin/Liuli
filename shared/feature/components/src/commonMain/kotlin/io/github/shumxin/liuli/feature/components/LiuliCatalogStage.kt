package io.github.shumxin.liuli.feature.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.model.concentricRadius
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlin.math.hypot

/** Outer corner radius of `ComponentSpecimenCard` in `ComponentsRoute`. */
internal val LiuliSpecimenCardCornerRadius: Dp = 28.dp

/** Inset padding around the mini preview stage inside `ComponentSpecimenCard`. */
internal val LiuliSpecimenCardPreviewPadding: Dp = 8.dp

/** Exact concentric inner corner radius for specimen preview stages (`28dp - 8dp = 20dp`). */
internal val LiuliSpecimenPreviewCornerRadius: Dp =
  concentricRadius(LiuliSpecimenCardCornerRadius, LiuliSpecimenCardPreviewPadding)

/**
 * Quiet neutral specimen stage with a dedicated sibling [LocalLiuliBackdropState] and pluggable
 * optical reference pattern (`Grid`, `Ruled`, `Aurora`, `Plain`) so glass refraction stays the focal point.
 */
@Composable
internal fun LiuliSpecimenStage(
  backdropKind: LiuliStageBackdrop,
  modifier: Modifier = Modifier,
  minHeight: Dp = 156.dp,
  cornerRadius: Dp = 24.dp,
  contentPadding: PaddingValues = PaddingValues(18.dp),
  contentAlignment: Alignment = Alignment.Center,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val stageBackdrop = rememberLiuliBackdropState()
  val shape = remember(cornerRadius) { ContinuousRoundedCornerShape(cornerRadius) }
  val stageBg = when (backdropKind) {
    LiuliStageBackdrop.Aurora -> Color(0xFF0B1030)
    else -> if (colors.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)
  }
  val lineInk = if (colors.isDark) Color.White else Color.Black

  Box(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = minHeight)
      .clip(shape)
      .border(width = 0.5.dp, color = colors.hairline, shape = shape),
    contentAlignment = contentAlignment,
  ) {
    val stageStaticKey = remember(backdropKind, colors.isDark, stageBg) {
      Triple(backdropKind, colors.isDark, stageBg)
    }
    Box(
      modifier = Modifier
        .matchParentSize()
        .liuliBackdropSource(stageBackdrop, staticContentKey = stageStaticKey)
        .background(stageBg),
    ) {
      when (backdropKind) {
        LiuliStageBackdrop.Grid -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .drawWithCache {
                val cellPx = 30.dp.toPx()
                val strokePx = 1.dp.toPx()
                val cols = (size.width / cellPx).toInt() + 2
                val rows = (size.height / cellPx).toInt() + 2
                val startX = (size.width % cellPx) * 0.5f - cellPx
                val halfW = (size.width * 0.48f).coerceAtLeast(1f)
                val halfH = (size.height * 0.48f).coerceAtLeast(1f)
                val maxAlpha = if (colors.isDark) 0.13f else 0.10f
                val maxCells = (rows + 1) * (cols + 1)
                val xs = FloatArray(maxCells)
                val ys = FloatArray(maxCells)
                val colsOut = ArrayList<Color>(maxCells)
                var count = 0

                for (r in 0..rows) {
                  val y = r * cellPx
                  for (c in 0..cols) {
                    val x = startX + c * cellPx
                    val d = hypot((x - size.width * 0.5f) / halfW, (y - size.height * 0.5f) / halfH)
                    val fade = ((1f - d) / 0.48f).coerceIn(0f, 1f)
                    if (fade > 0.01f) {
                      xs[count] = x
                      ys[count] = y
                      colsOut.add(lineInk.copy(alpha = fade * maxAlpha))
                      count++
                    }
                  }
                }

                onDrawBehind {
                  for (i in 0 until count) {
                    val x = xs[i]
                    val y = ys[i]
                    val col = colsOut[i]
                    drawLine(col, Offset(x, y), Offset(x + cellPx, y), strokePx)
                    drawLine(col, Offset(x, y), Offset(x, y + cellPx), strokePx)
                  }
                }
              },
          )
        }

        LiuliStageBackdrop.Ruled -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .drawWithCache {
                val spacing = 12.dp.toPx()
                val strokePx = 1.dp.toPx()
                val col = lineInk.copy(alpha = if (colors.isDark) 0.09f else 0.08f)
                onDrawBehind {
                  var y = spacing
                  while (y < size.height) {
                    drawLine(col, Offset(0f, y), Offset(size.width, y), strokePx)
                    y += spacing
                  }
                }
              },
          )
        }

        LiuliStageBackdrop.Aurora -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .drawWithCache {
                val c1 = Offset(size.width * 0.10f, size.height * 0.14f)
                val r1 = size.width * 0.34f
                val c2 = Offset(size.width * 0.84f, size.height * 0.12f)
                val r2 = size.width * 0.30f
                val c3 = Offset(size.width * 0.88f, size.height * 0.94f)
                val r3 = size.width * 0.36f
                val c4 = Offset(size.width * 0.28f, size.height * 1.02f)
                val r4 = size.width * 0.34f
                val dimOverlay = Color.Black.copy(alpha = 0.34f)
                onDrawBehind {
                  drawCircle(Color(0xFF22D3EE), r1, c1)
                  drawCircle(Color(0xFFA855F7), r2, c2)
                  drawCircle(Color(0xFFEC4899), r3, c3)
                  drawCircle(Color(0xFF1D4ED8), r4, c4)
                  drawRect(dimOverlay)
                }
              },
          )
        }

        LiuliStageBackdrop.Plain -> Unit
      }
    }

    CompositionLocalProvider(LocalLiuliBackdropState provides stageBackdrop) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content,
      )
    }
  }
}

/**
 * Section 1 of every component detail screen: 224dp interactive Hero Stage with a built-in
 * top-right backdrop switcher (`Grid` / `Ruled` / `Aurora` / `Plain`).
 */
@Composable
internal fun LiuliHeroStageCard(
  backdropKind: LiuliStageBackdrop,
  onBackdropChange: (LiuliStageBackdrop) -> Unit,
  modifier: Modifier = Modifier,
  stageContentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
  caption: String? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val isAurora = backdropKind == LiuliStageBackdrop.Aurora

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BasicText(
        text = "STAGE",
        style = TextStyle(
          color = colors.inkTertiary,
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 1.2.sp,
        ),
      )
      Row(
        modifier = Modifier
          .clip(ContinuousRoundedCornerShape.Capsule)
          .background(if (colors.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
          .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        LiuliStageBackdrop.entries.forEach { option ->
          val selected = option == backdropKind
          val pillBg = when {
            selected && colors.isDark -> Color.White.copy(alpha = 0.16f)
            selected -> Color.White
            else -> Color.Transparent
          }
          Box(
            modifier = Modifier
              .liuliPromoAnchor("stage_backdrop_${option.label}")
              .clip(ContinuousRoundedCornerShape.Capsule)
              .background(pillBg)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onBackdropChange(option) },
              )
              .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
          ) {
            BasicText(
              text = option.label,
              style = TextStyle(
                color = if (selected) colors.inkPrimary else colors.inkSecondary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              ),
            )
          }
        }
      }
    }

    LiuliSpecimenStage(
      backdropKind = backdropKind,
      minHeight = 216.dp,
      cornerRadius = 26.dp,
      contentPadding = stageContentPadding,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier.liuliPromoAnchor("hero_stage_content"),
          contentAlignment = Alignment.Center,
          content = content,
        )
        if (caption != null) {
          BasicText(
            text = caption,
            modifier = Modifier.padding(horizontal = 16.dp),
            style = TextStyle(
              color = if (isAurora) Color.White.copy(alpha = 0.70f) else colors.inkTertiary,
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
        }
      }
    }
  }
}

/**
 * Section wrapper for Variants & States gallery blocks inside a detail page.
 */
@Composable
internal fun LiuliDetailSection(
  title: String,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      BasicText(
        text = title,
        style = TextStyle(
          color = colors.inkPrimary,
          fontSize = 16.sp,
          fontWeight = FontWeight.SemiBold,
        ),
      )
      if (subtitle != null) {
        BasicText(
          text = subtitle,
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
          ),
        )
      }
    }
    content()
  }
}

/**
 * Layer 3 matte container for Interactive Playground controls.
 */
@Composable
internal fun LiuliPlaygroundCard(
  title: String = "Interactive Playground",
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  LiuliInsetCard(
    modifier = modifier.fillMaxWidth(),
    shape = ContinuousRoundedCornerShape(22.dp),
    contentPadding = PaddingValues(16.dp),
  ) {
    BasicText(
      text = title.uppercase(),
      style = TextStyle(
        color = colors.inkTertiary,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
      ),
    )
    Spacer(Modifier.height(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> LiuliPlaygroundOptionRow(
  label: String,
  options: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
) {
  val colors = LiuliTheme.colors
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    BasicText(
      text = label,
      style = TextStyle(
        color = colors.inkSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
      ),
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      options.forEach { item ->
        val isSelected = item == selected
        val bg = when {
          isSelected -> colors.accentBlue
          colors.isDark -> Color.White.copy(alpha = 0.08f)
          else -> Color.Black.copy(alpha = 0.06f)
        }
        Box(
          modifier = Modifier
            .clip(ContinuousRoundedCornerShape.Capsule)
            .background(bg)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { onSelect(item) },
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = labelOf(item),
            style = TextStyle(
              color = if (isSelected) Color.White else colors.inkPrimary,
              fontSize = 12.sp,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
          )
        }
      }
    }
  }
}

@Composable
internal fun LiuliPlaygroundSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = LiuliTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BasicText(
      text = label,
      style = TextStyle(
        color = colors.inkPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
      ),
    )
    LiuliSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
    )
  }
}

@Composable
internal fun LiuliColorSwatchRow(
  label: String,
  swatches: List<Pair<String, Color>>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
) {
  val colors = LiuliTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BasicText(
      text = label,
      style = TextStyle(
        color = colors.inkSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
      ),
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      swatches.forEachIndexed { idx, (_, color) ->
        val selected = idx == selectedIndex
        Box(
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .border(
              width = if (selected) 2.dp else 0.75.dp,
              color = if (selected) colors.accentBlue else colors.hairline,
              shape = CircleShape,
            )
            .padding(3.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { onSelect(idx) },
            ),
        )
      }
    }
  }
}

/**
 * Section 4 of every component detail screen: Design Guidelines & key specs in a Layer 3 matte card.
 */
@Composable
internal fun LiuliGuidelinesCard(
  spec: LiuliComponentSpec,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  LiuliInsetCard(
    modifier = modifier.fillMaxWidth(),
    shape = ContinuousRoundedCornerShape(22.dp),
    contentPadding = PaddingValues(16.dp),
  ) {
    BasicText(
      text = "DESIGN GUIDELINES",
      style = TextStyle(
        color = colors.inkTertiary,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
      ),
    )
    Spacer(Modifier.height(10.dp))

    BasicText(
      text = "Use for",
      style = TextStyle(
        color = colors.accentEmerald,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
    Spacer(Modifier.height(4.dp))
    spec.useFor.forEach { item ->
      BasicText(
        text = "✓  $item",
        style = TextStyle(
          color = colors.inkPrimary,
          fontSize = 13.sp,
          lineHeight = 19.sp,
        ),
        modifier = Modifier.padding(vertical = 2.dp),
      )
    }

    Spacer(Modifier.height(10.dp))
    BasicText(
      text = "Avoid",
      style = TextStyle(
        color = colors.accentCoral,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
    Spacer(Modifier.height(4.dp))
    spec.avoidFor.forEach { item ->
      BasicText(
        text = "✕  $item",
        style = TextStyle(
          color = colors.inkSecondary,
          fontSize = 13.sp,
          lineHeight = 19.sp,
        ),
        modifier = Modifier.padding(vertical = 2.dp),
      )
    }

    if (spec.specNotes.isNotEmpty()) {
      Spacer(Modifier.height(12.dp))
      LiuliHairlineDivider(horizontalInset = 0.dp)
      Spacer(Modifier.height(10.dp))
      spec.specNotes.forEach { (key, value) ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = key,
            style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
          )
          BasicText(
            text = value,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 12.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Medium,
            ),
          )
        }
      }
    }
  }
}

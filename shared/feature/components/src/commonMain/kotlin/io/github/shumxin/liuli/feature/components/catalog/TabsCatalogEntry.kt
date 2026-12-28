package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliCounter
import io.github.shumxin.liuli.core.designsystem.LiuliTabOption
import io.github.shumxin.liuli.core.designsystem.LiuliTabSize
import io.github.shumxin.liuli.core.designsystem.LiuliTabs
import io.github.shumxin.liuli.core.designsystem.LiuliTabsOrientation
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.components.LiuliColorSwatchRow
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor

internal fun tabsCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "tabs",
  indexLabel = "03",
  verb = "TRAVEL",
  name = "LiuliTabs",
  category = LiuliComponentCategory.Navigation,
  summary = "带游走放大液态玻璃透镜的分组切换器：点击或拖拽时选区膨大为澄澈玻璃掠过文字并折射放大，落位后平滑收束为纯平胶囊。",
  aligned = true,
  keywords = "tabs segmented control travel lens glasslens counter vertical icons horizontal",
  useFor = listOf(
    "就地切换视图模式或时间范围：Day / Week / Month、List / Grid。",
    "2 到 5 个简短标签或图文图标的互斥选项。",
    "需要拖拽连续滑动选区并实时折射掠过文字的精细切换场景。",
  ),
  avoidFor = listOf(
    "跨页面全局主导航（请用 LiuliNavBar）。",
    "选项超过 5 项的长列表（请用下拉选择或 LiuliWheelPicker）。",
  ),
  specNotes = listOf(
    "Segment Height" to "Sm 28 · Md 32 · Lg 40 dp",
    "Travel Swell" to "+12% W · +35% H clear lens",
    "Hold to Bud" to "100 ms on unselected option",
    "Lens Springs" to "Slide ω=14 ζ=0.75 · Drag ω=40",
  ),
  preview = {
    var selected by remember { mutableStateOf("week") }
    val previewOptions = remember {
      listOf(
        LiuliTabOption("day", "Day"),
        LiuliTabOption("week", "Week"),
        LiuliTabOption("month", "Month"),
      )
    }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliTabs(
        options = previewOptions,
        selectedValue = selected,
        onValueChange = { selected = it },
        size = LiuliTabSize.Lg,
      )
    }
  },
  detailContent = {
    TabsDetailShowcase()
  },
)

private enum class RangeKey(val label: String, val km: Double, val caption: String) {
  Day("Day", 8.4, "Distance this day"),
  Week("Week", 52.1, "Distance this week"),
  Month("Month", 214.0, "Distance this month"),
  Year("Year", 2480.0, "Distance this year"),
}

private enum class LayoutKey(val label: String) {
  List("List"),
  Grid("Grid"),
  Rows("Rows"),
}

private enum class ToolKey(val label: String, val hint: String) {
  Select("Select", "Move, align and resize layers"),
  Crop("Crop", "Trim frame to 16:9 or 4:5"),
  Type("Type", "Add heading or caption text"),
  Layers("Layers", "Group, mask and reorder"),
}

@Composable
private fun TabsDetailShowcase() {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var heroRange by remember { mutableStateOf(RangeKey.Week) }
  var orientation by remember { mutableStateOf(LiuliTabsOrientation.Horizontal) }
  var size by remember { mutableStateOf(LiuliTabSize.Lg) }
  var equalWidth by remember { mutableStateOf(false) }
  var highlightIdx by remember { mutableIntStateOf(0) }

  val highlightSwatches = remember(colors.isDark) {
    listOf(
      "Default" to (if (colors.isDark) Color(0xFF404040) else Color.White),
      "Blue" to Color(0xFF2563EB),
      "Emerald" to Color(0xFF059669),
      "Rose" to Color(0xFFE11D48),
      "Amber" to Color(0xFFF59E0B),
    )
  }
  val activeHighlight = if (highlightIdx == 0) Color.Unspecified else highlightSwatches[highlightIdx].second
  val activeSelectedInk = when {
    highlightIdx == 0 -> Color.Unspecified
    highlightSwatches[highlightIdx].second.luminance() > 0.6f -> Color(0xFF171717)
    else -> Color.White
  }

  val rangeOptions = remember {
    RangeKey.entries.map { LiuliTabOption(value = it, label = it.label) }
  }

  // 1. Hero Stage: rolling LiuliCounter + traveling lens LiuliTabs
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Tap, press & hold, or drag the glass lens across labels",
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
          LiuliCounter(
            value = heroRange.km,
            maximumFractionDigits = if (heroRange.km >= 100.0) 0 else 1,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 44.sp,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = (-1.2).sp,
            ),
          )
          Spacer(Modifier.width(6.dp))
          BasicText(
            text = "km",
            modifier = Modifier.padding(bottom = 7.dp),
            style = TextStyle(
              color = colors.inkSecondary,
              fontSize = 18.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
        }
        BasicText(
          text = heroRange.caption,
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 13.sp,
          ),
        )
      }

      LiuliTabs(
        options = rangeOptions,
        selectedValue = heroRange,
        onValueChange = { heroRange = it },
        orientation = orientation,
        size = size,
        highlightColor = activeHighlight,
        selectedContentColor = activeSelectedInk,
        equalWidth = equalWidth && orientation == LiuliTabsOrientation.Horizontal,
        modifier = (if (equalWidth && orientation == LiuliTabsOrientation.Horizontal) {
          Modifier.fillMaxWidth()
        } else {
          Modifier
        }).liuliPromoAnchor("tabs_hero"),
      )
    }
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Orientation",
      options = LiuliTabsOrientation.entries,
      selected = orientation,
      labelOf = { it.name },
      onSelect = { orientation = it },
    )

    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliTabSize.entries,
      selected = size,
      labelOf = { "${it.name} (${it.itemHeight.value.toInt()}dp)" },
      onSelect = { size = it },
    )

    LiuliColorSwatchRow(
      label = "Highlight Lens Color",
      swatches = highlightSwatches,
      selectedIndex = highlightIdx,
      onSelect = { highlightIdx = it },
    )

    if (orientation == LiuliTabsOrientation.Horizontal) {
      LiuliPlaygroundSwitchRow(
        label = "Equal Width Segments",
        checked = equalWidth,
        onCheckedChange = { equalWidth = it },
      )
    }
  }

  // 3. Variants & States Gallery: With Icons
  LiuliDetailSection(
    title = "With Icons",
    subtitle = "Icons sit beside labels and bend cleanly under the magnifying traveling lens.",
  ) {
    var layout by remember { mutableStateOf(LayoutKey.Grid) }
    val layoutOptions = remember {
      listOf(
        LiuliTabOption(
          value = LayoutKey.List,
          label = "List",
          icon = { tint -> TabListIcon(tint) },
        ),
        LiuliTabOption(
          value = LayoutKey.Grid,
          label = "Grid",
          icon = { tint -> TabGridIcon(tint) },
        ),
        LiuliTabOption(
          value = LayoutKey.Rows,
          label = "Rows",
          icon = { tint -> TabRowsIcon(tint) },
        ),
      )
    }
    val blockColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)
    val blockShape = remember { ContinuousRoundedCornerShape(8.dp) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 228.dp) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Box(
          modifier = Modifier
            .width(240.dp)
            .height(104.dp),
        ) {
          when (layout) {
            LayoutKey.List -> {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(4) {
                  Box(
                    Modifier
                      .fillMaxWidth()
                      .height(20.dp)
                      .clip(blockShape)
                      .background(blockColor),
                  )
                }
              }
            }
            LayoutKey.Grid -> {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    repeat(3) {
                      Box(
                        Modifier
                          .weight(1f)
                          .height(46.dp)
                          .clip(blockShape)
                          .background(blockColor),
                      )
                    }
                  }
                }
              }
            }
            LayoutKey.Rows -> {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) {
                  Box(
                    Modifier
                      .fillMaxWidth()
                      .height(46.dp)
                      .clip(blockShape)
                      .background(blockColor),
                  )
                }
              }
            }
          }
        }

        LiuliTabs(
          options = layoutOptions,
          selectedValue = layout,
          onValueChange = { layout = it },
          size = LiuliTabSize.Lg,
        )
      }
    }
  }

  // 4. Vertical Orientation
  LiuliDetailSection(
    title = "Vertical",
    subtitle = "Concentric outer corners (`itemHalfHeight + 4dp`) with vertical drag-to-select lens.",
  ) {
    var tool by remember { mutableStateOf(ToolKey.Select) }
    val toolOptions = remember {
      listOf(
        LiuliTabOption(ToolKey.Select, ToolKey.Select.label, icon = { TabCursorIcon(it) }),
        LiuliTabOption(ToolKey.Crop, ToolKey.Crop.label, icon = { TabCropIcon(it) }),
        LiuliTabOption(ToolKey.Type, ToolKey.Type.label, icon = { TabTypeIcon(it) }),
        LiuliTabOption(ToolKey.Layers, ToolKey.Layers.label, icon = { TabLayersIcon(it) }),
      )
    }
    val cardBg = if (colors.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 228.dp) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        LiuliTabs(
          options = toolOptions,
          selectedValue = tool,
          onValueChange = { tool = it },
          orientation = LiuliTabsOrientation.Vertical,
          size = LiuliTabSize.Lg,
        )
        Column(
          modifier = Modifier
            .width(156.dp)
            .clip(ContinuousRoundedCornerShape(18.dp))
            .background(cardBg)
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          BasicText(
            text = tool.label,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          BasicText(
            text = tool.hint,
            style = TextStyle(
              color = colors.inkSecondary,
              fontSize = 12.sp,
              lineHeight = 17.sp,
            ),
          )
        }
      }
    }
  }

  // 5. Size Scale comparison
  LiuliDetailSection(
    title = "Size Scale",
    subtitle = "Sm (28dp / 36dp total), Md (32dp / 40dp total), and Lg (40dp / 48dp total).",
  ) {
    var smVal by remember { mutableStateOf("a") }
    var mdVal by remember { mutableStateOf("b") }
    var lgVal by remember { mutableStateOf("c") }
    val scaleOpts = remember {
      listOf(
        LiuliTabOption("a", "Auto"),
        LiuliTabOption("b", "Light"),
        LiuliTabOption("c", "Dark"),
      )
    }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 200.dp) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        LiuliTabs(options = scaleOpts, selectedValue = smVal, onValueChange = { smVal = it }, size = LiuliTabSize.Sm)
        LiuliTabs(options = scaleOpts, selectedValue = mdVal, onValueChange = { mdVal = it }, size = LiuliTabSize.Md)
        LiuliTabs(options = scaleOpts, selectedValue = lgVal, onValueChange = { lgVal = it }, size = LiuliTabSize.Lg)
      }
    }
  }
}

@Composable
private fun TabListIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.13f
    listOf(0.24f, 0.50f, 0.76f).forEach { y ->
      drawLine(
        color = tint,
        start = Offset(size.width * 0.16f, size.height * y),
        end = Offset(size.width * 0.84f, size.height * y),
        strokeWidth = sw,
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
private fun TabGridIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val r = CornerRadius(size.minDimension * 0.12f)
    val cell = size.minDimension * 0.30f
    val p1 = size.minDimension * 0.14f
    val p2 = size.minDimension * 0.56f
    listOf(Offset(p1, p1), Offset(p2, p1), Offset(p1, p2), Offset(p2, p2)).forEach { tl ->
      drawRoundRect(
        color = tint,
        topLeft = tl,
        size = Size(cell, cell),
        cornerRadius = r,
        style = Stroke(width = sw),
      )
    }
  }
}

@Composable
private fun TabRowsIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val r = CornerRadius(size.minDimension * 0.12f)
    drawRoundRect(
      color = tint,
      topLeft = Offset(size.width * 0.14f, size.height * 0.18f),
      size = Size(size.width * 0.72f, size.height * 0.26f),
      cornerRadius = r,
      style = Stroke(width = sw),
    )
    drawRoundRect(
      color = tint,
      topLeft = Offset(size.width * 0.14f, size.height * 0.56f),
      size = Size(size.width * 0.72f, size.height * 0.26f),
      cornerRadius = r,
      style = Stroke(width = sw),
    )
  }
}

@Composable
private fun TabCursorIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val path = Path().apply {
      moveTo(size.width * 0.22f, size.height * 0.14f)
      lineTo(size.width * 0.78f, size.height * 0.52f)
      lineTo(size.width * 0.48f, size.height * 0.58f)
      lineTo(size.width * 0.34f, size.height * 0.84f)
      close()
    }
    drawPath(path, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
  }
}

@Composable
private fun TabCropIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val p1 = Path().apply {
      moveTo(size.width * 0.30f, size.height * 0.12f)
      lineTo(size.width * 0.30f, size.height * 0.70f)
      lineTo(size.width * 0.88f, size.height * 0.70f)
    }
    val p2 = Path().apply {
      moveTo(size.width * 0.12f, size.height * 0.30f)
      lineTo(size.width * 0.70f, size.height * 0.30f)
      lineTo(size.width * 0.70f, size.height * 0.88f)
    }
    drawPath(p1, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(p2, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun TabTypeIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.12f
    drawLine(tint, Offset(size.width * 0.20f, size.height * 0.22f), Offset(size.width * 0.80f, size.height * 0.22f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.50f, size.height * 0.22f), Offset(size.width * 0.50f, size.height * 0.82f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.36f, size.height * 0.82f), Offset(size.width * 0.64f, size.height * 0.82f), sw, StrokeCap.Round)
  }
}

@Composable
private fun TabLayersIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val top = Path().apply {
      moveTo(size.width * 0.50f, size.height * 0.16f)
      lineTo(size.width * 0.84f, size.height * 0.38f)
      lineTo(size.width * 0.50f, size.height * 0.58f)
      lineTo(size.width * 0.16f, size.height * 0.38f)
      close()
    }
    val bot = Path().apply {
      moveTo(size.width * 0.16f, size.height * 0.62f)
      lineTo(size.width * 0.50f, size.height * 0.82f)
      lineTo(size.width * 0.84f, size.height * 0.62f)
    }
    drawPath(top, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
    drawPath(bot, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
  }
}

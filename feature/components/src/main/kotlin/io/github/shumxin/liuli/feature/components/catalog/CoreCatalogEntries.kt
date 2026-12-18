package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliActionBar
import io.github.shumxin.liuli.core.designsystem.LiuliBottomSheet
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliCircularProgress
import io.github.shumxin.liuli.core.designsystem.LiuliFab
import io.github.shumxin.liuli.core.designsystem.LiuliFloatingToolbar
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliProgressBar
import io.github.shumxin.liuli.core.designsystem.LiuliProgressPill
import io.github.shumxin.liuli.core.designsystem.LiuliProgressSize
import io.github.shumxin.liuli.core.designsystem.LiuliSpinner
import io.github.shumxin.liuli.core.designsystem.LiuliSpinnerStyle
import io.github.shumxin.liuli.core.designsystem.LiuliStepper
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LiuliToolbarDivider
import io.github.shumxin.liuli.core.designsystem.LiuliToolbarItem
import io.github.shumxin.liuli.core.designsystem.LiuliWheelPicker
import io.github.shumxin.liuli.feature.components.LiuliColorSwatchRow
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailContext
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop

/**
 * Complete ordered registry of all Liuli components shown in the Specimen Catalog.
 * Aligned entries appear first so progress across the library is immediately visible.
 */
internal object LiuliComponentRegistry {
  val all: List<LiuliComponentSpec> by lazy {
    listOf(
      buttonCatalogSpec(),
      actionButtonCatalogSpec(),
      tabsCatalogSpec(),
      badgeCatalogSpec(),
      slideToConfirmCatalogSpec(),
      cardCatalogSpec(),
      buttonGroupCatalogSpec(),
      sliderCatalogSpec(),
      switchCatalogSpec(),
      checkboxCatalogSpec(),
      selectCatalogSpec(),
      dropdownMenuCatalogSpec(),
      popoverCatalogSpec(),
      menuCatalogSpec(),
      searchCatalogSpec(),
      inputCatalogSpec(),
      dialogCatalogSpec(),
      accordionCatalogSpec(),
      toastCatalogSpec(),
      dateReelCatalogSpec(),
      carouselCatalogSpec(),
      sweepCatalogSpec(),
      barsAndFabSpec(),
      pickersAndProgressSpec(),
      bottomSheetSpec(),
    )
  }

  fun findById(id: String): LiuliComponentSpec? = all.firstOrNull { it.id == id }
}

private fun barsAndFabSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "bars",
  indexLabel = "09",
  verb = "BAR",
  name = "LiuliFloatingToolbar & FAB",
  category = LiuliComponentCategory.Actions,
  summary = "单块折射液态玻璃悬浮工具栏、3D 立体着色 FAB 与分体式底部快捷操作条；子项纯平无玻璃套叠，与相邻 FAB 等高对齐并支持拉近融合。",
  aligned = true,
  keywords = "toolbar fab actionbar floating capsule share edit cohesion",
  useFor = listOf(
    "画布 / 媒体 / 文档上方悬浮工具组、页面主创建入口与快捷评论底栏。",
    "工具栏与主 FAB 并排时保持等高（Sm 32 / Md 40 / Lg 48 dp），组内用纯图标项避免玻璃套玻璃。",
  ),
  avoidFor = listOf(
    "在 LiuliFloatingToolbar 内部嵌套 LiuliIconButton 或 LiuliButton（玻璃套玻璃会破坏折射光学）。",
    "把过长文案按钮塞进悬浮工具栏（工具栏优先使用图标项，必要时辅以极短单行标签）。",
  ),
  specNotes = listOf(
    "Row Scale" to "Sm 32 · Md 40 · Lg 48 dp (flush with FAB)",
    "Single Body" to "1 glass capsule · plain LiuliToolbarItem",
    "FAB Optics" to "3D Tinted bevel glass · Hold & Pull cohesion",
    "Split Bar" to "48 dp Clear / Tinted capsules · 10 dp gap",
  ),
  preview = { ctx ->
    val colors = LiuliTheme.colors
    var starred by remember { mutableStateOf(true) }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Grid,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliButtonGroup(spacing = 10.dp) {
        LiuliFloatingToolbar(size = LiuliButtonSize.Lg) {
          LiuliToolbarItem(
            onClick = { ctx.onShowToast("Toolbar: Edit", LiuliToastKind.Info) },
            icon = { ink -> ToolbarEditIcon(ink) },
            contentDescription = "Edit",
          )
          LiuliToolbarItem(
            onClick = {
              starred = !starred
              ctx.onShowToast(if (starred) "Added to favorites" else "Removed from favorites", LiuliToastKind.Info)
            },
            icon = { ink -> ToolbarStarIcon(if (starred) Color(0xFFF59E0B) else ink, filled = starred) },
            selected = starred,
            contentDescription = "Star",
          )
          LiuliToolbarItem(
            onClick = { ctx.onShowToast("Toolbar: Share", LiuliToastKind.Info) },
            icon = { ink -> ToolbarShareIcon(ink) },
            contentDescription = "Share",
          )
        }
        LiuliFab(
          onClick = { ctx.onShowToast("Created new layer", LiuliToastKind.Success) },
          size = LiuliButtonSize.Lg,
          accentColor = colors.accentBlue,
          icon = { ink -> ToolbarPlusIcon(ink) },
          contentDescription = "Create new layer",
        )
      }
    }
  },
  detailContent = { ctx ->
    BarsAndFabDetailShowcase(ctx)
  },
)

@Composable
private fun BarsAndFabDetailShowcase(ctx: LiuliDetailContext) {
  val colors = LiuliTheme.colors
  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
  var toolbarMaterial by remember { mutableStateOf(LiuliButtonMaterial.Clear) }
  var rowSize by remember { mutableStateOf(LiuliButtonSize.Lg) }
  var fabSwatchIdx by remember { mutableIntStateOf(0) }
  var enabled by remember { mutableStateOf(true) }
  var starred by remember { mutableStateOf(true) }
  var liked by remember { mutableStateOf(false) }
  var likeCount by remember { mutableIntStateOf(128) }
  var bookmarked by remember { mutableStateOf(false) }

  val rowSizes = remember { listOf(LiuliButtonSize.Sm, LiuliButtonSize.Md, LiuliButtonSize.Lg) }
  val fabSwatches = remember {
    listOf(
      "Blue" to Color(0xFF2563EB),
      "Violet" to Color(0xFF7C3AED),
      "Emerald" to Color(0xFF059669),
      "Obsidian" to Color(0xFF171717),
      "Coral" to Color(0xFFE11D48),
    )
  }
  val fabColor = fabSwatches[fabSwatchIdx].second

  // 1. Hero Stage: Unified refractive toolbar + flush 3D Tinted FAB in a cohesion group
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Single-body glass toolbar · 10 dp gap · flush FAB (Hold & Pull to merge)",
  ) {
    LiuliButtonGroup(spacing = 10.dp) {
      LiuliFloatingToolbar(
        size = rowSize,
        material = toolbarMaterial,
        enabled = enabled,
      ) {
        LiuliToolbarItem(
          onClick = { ctx.onShowToast("Toolbar: Edit", LiuliToastKind.Info) },
          icon = { ink -> ToolbarEditIcon(ink) },
          contentDescription = "Edit",
        )
        LiuliToolbarItem(
          onClick = {
            starred = !starred
            ctx.onShowToast(if (starred) "Starred" else "Unstarred", LiuliToastKind.Info)
          },
          icon = { ink -> ToolbarStarIcon(if (starred) Color(0xFFF59E0B) else ink, filled = starred) },
          selected = starred,
          contentDescription = "Star",
        )
        LiuliToolbarItem(
          onClick = { ctx.onShowToast("Toolbar: Share", LiuliToastKind.Info) },
          icon = { ink -> ToolbarShareIcon(ink) },
          contentDescription = "Share",
        )
        LiuliToolbarDivider()
        LiuliToolbarItem(
          onClick = { ctx.onShowToast("Toolbar: More options", LiuliToastKind.Info) },
          icon = { ink -> ToolbarMoreIcon(ink) },
          contentDescription = "More",
        )
      }
      LiuliFab(
        onClick = { ctx.onShowToast("Created new layer", LiuliToastKind.Success) },
        size = rowSize,
        accentColor = fabColor,
        enabled = enabled,
        icon = { ink -> ToolbarPlusIcon(ink) },
        contentDescription = "Create new layer",
      )
    }
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Toolbar Material",
      options = LiuliButtonMaterial.entries,
      selected = toolbarMaterial,
      labelOf = { it.name },
      onSelect = { toolbarMaterial = it },
    )
    LiuliPlaygroundOptionRow(
      label = "Row Size",
      options = rowSizes,
      selected = rowSize,
      labelOf = { "${it.name} (${it.height.value.toInt()}dp)" },
      onSelect = { rowSize = it },
    )
    LiuliColorSwatchRow(
      label = "FAB Colour",
      swatches = fabSwatches,
      selectedIndex = fabSwatchIdx,
      onSelect = { fabSwatchIdx = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Enabled",
      checked = enabled,
      onCheckedChange = { enabled = it },
    )
  }

  // 3. Extended FAB & Split ActionBar over vibrant Aurora glass backdrop
  LiuliDetailSection(title = "Extended FAB & Split ActionBar") {
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 168.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        LiuliFab(
          onClick = { ctx.onShowToast("New canvas created", LiuliToastKind.Success) },
          size = LiuliButtonSize.Lg,
          accentColor = fabColor,
          enabled = enabled,
          icon = { ink -> ToolbarSparkleIcon(ink) },
          label = "New Canvas",
        )
        LiuliActionBar(
          inputPlaceholder = "Write a quick note...",
          onInputClick = { ctx.onShowToast("Quick-reply composer", LiuliToastKind.Info) },
          material = toolbarMaterial,
        ) {
          LiuliToolbarItem(
            onClick = {
              liked = !liked
              likeCount += if (liked) 1 else -1
            },
            icon = { ink ->
              ToolbarHeartIcon(
                color = if (liked) colors.accentCoral else ink,
                filled = liked,
              )
            },
            label = likeCount.toString(),
            selected = liked,
            contentDescription = "Like",
          )
          LiuliToolbarDivider()
          LiuliToolbarItem(
            onClick = {
              bookmarked = !bookmarked
              ctx.onShowToast(if (bookmarked) "Saved to collection" else "Removed bookmark", LiuliToastKind.Info)
            },
            icon = { ink ->
              ToolbarBookmarkIcon(
                color = if (bookmarked) fabColor else ink,
                filled = bookmarked,
              )
            },
            selected = bookmarked,
            contentDescription = "Bookmark",
          )
        }
      }
    }
  }
}

@Composable
private fun ToolbarEditIcon(color: Color) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val body = Path().apply {
      moveTo(16.8f * s, 3.6f * s)
      lineTo(20.4f * s, 7.2f * s)
      lineTo(8.4f * s, 19.2f * s)
      lineTo(4f * s, 20f * s)
      lineTo(4.8f * s, 15.6f * s)
      close()
    }
    drawPath(body, color = color, style = stroke)
    drawLine(
      color = color,
      start = Offset(14.2f * s, 6.2f * s),
      end = Offset(17.8f * s, 9.8f * s),
      strokeWidth = 1.8f * s,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
private fun ToolbarStarIcon(color: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val star = Path().apply {
      moveTo(12f * s, 3.2f * s)
      lineTo(14.7f * s, 8.7f * s)
      lineTo(20.8f * s, 9.6f * s)
      lineTo(16.4f * s, 13.8f * s)
      lineTo(17.4f * s, 19.9f * s)
      lineTo(12f * s, 17.0f * s)
      lineTo(6.6f * s, 19.9f * s)
      lineTo(7.6f * s, 13.8f * s)
      lineTo(3.2f * s, 9.6f * s)
      lineTo(9.3f * s, 8.7f * s)
      close()
    }
    if (filled) {
      drawPath(star, color = color, style = Fill)
    }
    drawPath(star, color = color, style = Stroke(width = 1.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun ToolbarShareIcon(color: Color) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Upward arrow
    drawLine(color, Offset(12f * s, 14.5f * s), Offset(12f * s, 4f * s), strokeWidth = 1.9f * s, cap = StrokeCap.Round)
    val chevron = Path().apply {
      moveTo(8f * s, 7.8f * s)
      lineTo(12f * s, 3.8f * s)
      lineTo(16f * s, 7.8f * s)
    }
    drawPath(chevron, color = color, style = stroke)
    // Open tray
    val tray = Path().apply {
      moveTo(5f * s, 12.5f * s)
      lineTo(5f * s, 18.5f * s)
      quadraticTo(5f * s, 20f * s, 6.5f * s, 20f * s)
      lineTo(17.5f * s, 20f * s)
      quadraticTo(19f * s, 20f * s, 19f * s, 18.5f * s)
      lineTo(19f * s, 12.5f * s)
    }
    drawPath(tray, color = color, style = stroke)
  }
}

@Composable
private fun ToolbarMoreIcon(color: Color) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val r = 1.75f * s
    drawCircle(color, radius = r, center = Offset(6f * s, 12f * s))
    drawCircle(color, radius = r, center = Offset(12f * s, 12f * s))
    drawCircle(color, radius = r, center = Offset(18f * s, 12f * s))
  }
}

@Composable
private fun ToolbarPlusIcon(color: Color) {
  Canvas(modifier = Modifier.size(20.dp)) {
    val s = size.minDimension / 24f
    drawLine(color, Offset(12f * s, 5f * s), Offset(12f * s, 19f * s), strokeWidth = 2.3f * s, cap = StrokeCap.Round)
    drawLine(color, Offset(5f * s, 12f * s), Offset(19f * s, 12f * s), strokeWidth = 2.3f * s, cap = StrokeCap.Round)
  }
}

@Composable
private fun ToolbarSparkleIcon(color: Color) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val sparkle = Path().apply {
      moveTo(12f * s, 2.5f * s)
      quadraticTo(12.6f * s, 11.4f * s, 21.5f * s, 12f * s)
      quadraticTo(12.6f * s, 12.6f * s, 12f * s, 21.5f * s)
      quadraticTo(11.4f * s, 12.6f * s, 2.5f * s, 12f * s)
      quadraticTo(11.4f * s, 11.4f * s, 12f * s, 2.5f * s)
      close()
    }
    drawPath(sparkle, color = color, style = Fill)
  }
}

@Composable
private fun ToolbarHeartIcon(color: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(17.dp)) {
    val s = size.minDimension / 24f
    val heart = Path().apply {
      moveTo(12f * s, 20.2f * s)
      cubicTo(12f * s, 20.2f * s, 3.6f * s, 14.8f * s, 3.6f * s, 9.0f * s)
      cubicTo(3.6f * s, 5.8f * s, 6.0f * s, 3.8f * s, 8.6f * s, 3.8f * s)
      cubicTo(10.3f * s, 3.8f * s, 11.4f * s, 4.8f * s, 12f * s, 5.9f * s)
      cubicTo(12.6f * s, 4.8f * s, 13.7f * s, 3.8f * s, 15.4f * s, 3.8f * s)
      cubicTo(18.0f * s, 3.8f * s, 20.4f * s, 5.8f * s, 20.4f * s, 9.0f * s)
      cubicTo(20.4f * s, 14.8f * s, 12f * s, 20.2f * s, 12f * s, 20.2f * s)
      close()
    }
    if (filled) {
      drawPath(heart, color = color, style = Fill)
    }
    drawPath(heart, color = color, style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun ToolbarBookmarkIcon(color: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(17.dp)) {
    val s = size.minDimension / 24f
    val bookmark = Path().apply {
      moveTo(6.2f * s, 4f * s)
      lineTo(17.8f * s, 4f * s)
      lineTo(17.8f * s, 20.2f * s)
      lineTo(12f * s, 16.0f * s)
      lineTo(6.2f * s, 20.2f * s)
      close()
    }
    if (filled) {
      drawPath(bookmark, color = color, style = Fill)
    }
    drawPath(bookmark, color = color, style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

private fun pickersAndProgressSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "pickers",
  indexLabel = "10",
  verb = "PICK",
  name = "LiuliWheelPicker & Progress",
  category = LiuliComponentCategory.Selection,
  summary = "单块折射玻璃步进器、悬浮玻璃进度胶囊、苹果系 12 瓣/单色弧加载珠与玻璃透镜滚轮选择器；克制单色原子指示器与实时折射玻璃载体深度融合。",
  aligned = true,
  keywords = "picker wheel stepper progress pill spinner activity loading",
  useFor = listOf(
    "离散步进微调（LiuliStepper）、下载/导出/同步浮层（LiuliProgressPill）与页面加载反馈。",
    "浮在图片/画布上方时用折射玻璃圆珠或状态胶囊承托，嵌在纯色面板内时使用克制细轨与单色指示器。",
  ),
  avoidFor = listOf(
    "给细进度条或加载环强加多色霓虹渐变（与 Liquid Glass 物理折射美学冲突）。",
    "超过百项的无过滤长列表滚轮选择。",
  ),
  specNotes = listOf(
    "Stepper Scale" to "Sm 32 · Md 40 · Lg 48 dp · directional glow",
    "Linear Track" to "4 / 6 / 8 dp recessed vibrancy · solid fill",
    "Spinner" to "Monochrome 12-petal Activity or 270° Arc",
    "Glass Carrier" to "LiuliProgressPill & inGlassDisc floating bead",
  ),
  preview = {
    val colors = LiuliTheme.colors
    var progress by remember { mutableIntStateOf(65) }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Grid,
      minHeight = 160.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliStepper(
            value = progress,
            onValueChange = { progress = it },
            valueRange = 0..100,
            step = 5,
            size = LiuliButtonSize.Md,
          )
          LiuliSpinner(
            size = 18.dp,
            inGlassDisc = true,
          )
        }
        LiuliProgressPill(
          title = "Rendering glass",
          progress = progress / 100f,
          accentColor = colors.accentBlue,
        )
      }
    }
  },
  detailContent = {
    PickersAndProgressDetailShowcase()
  },
)

@Composable
private fun PickersAndProgressDetailShowcase() {
  val colors = LiuliTheme.colors
  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
  var material by remember { mutableStateOf(LiuliButtonMaterial.Clear) }
  var stepperSize by remember { mutableStateOf(LiuliButtonSize.Md) }
  var spinnerStyle by remember { mutableStateOf(LiuliSpinnerStyle.Activity) }
  var indeterminate by remember { mutableStateOf(false) }
  var accentSwatchIdx by remember { mutableIntStateOf(0) }
  var progress by remember { mutableIntStateOf(65) }
  var wheelIdx by remember { mutableIntStateOf(2) }

  val stepperSizes = remember { listOf(LiuliButtonSize.Sm, LiuliButtonSize.Md, LiuliButtonSize.Lg) }
  val accentSwatches = remember {
    listOf(
      "Blue" to Color(0xFF2563EB),
      "Violet" to Color(0xFF7C3AED),
      "Emerald" to Color(0xFF059669),
      "Coral" to Color(0xFFE11D48),
    )
  }
  val accentColor = accentSwatches[accentSwatchIdx].second
  val presets = remember { listOf("8 dp", "16 dp", "24 dp", "32 dp", "48 dp · Kawase", "64 dp · Kawase") }

  // 1. Hero Stage: Unified Stepper + Floating Glass Activity Bead + Floating Glass Progress Pill
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Single-body Stepper · Floating Activity Bead · Glass Progress Pill",
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiuliStepper(
          value = progress,
          onValueChange = { progress = it },
          valueRange = 0..100,
          step = 5,
          size = stepperSize,
          material = material,
        )
        LiuliSpinner(
          size = when (stepperSize) {
            LiuliButtonSize.Sm -> 16.dp
            LiuliButtonSize.Md -> 18.dp
            LiuliButtonSize.Lg, LiuliButtonSize.Xl -> 20.dp
          },
          style = spinnerStyle,
          inGlassDisc = true,
          material = material,
        )
      }
      LiuliProgressPill(
        title = if (indeterminate) "Syncing optical shaders" else "Exporting canvas",
        progress = if (indeterminate) null else progress / 100f,
        statusText = if (indeterminate) "Live" else null,
        accentColor = accentColor,
        material = material,
        spinnerStyle = spinnerStyle,
      )
    }
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Glass Material",
      options = LiuliButtonMaterial.entries,
      selected = material,
      labelOf = { it.name },
      onSelect = { material = it },
    )
    LiuliPlaygroundOptionRow(
      label = "Stepper Size",
      options = stepperSizes,
      selected = stepperSize,
      labelOf = { "${it.name} (${it.height.value.toInt()}dp)" },
      onSelect = { stepperSize = it },
    )
    LiuliPlaygroundOptionRow(
      label = "Spinner Style",
      options = LiuliSpinnerStyle.entries,
      selected = spinnerStyle,
      labelOf = { it.name },
      onSelect = { spinnerStyle = it },
    )
    LiuliColorSwatchRow(
      label = "Progress Accent",
      swatches = accentSwatches,
      selectedIndex = accentSwatchIdx,
      onSelect = { accentSwatchIdx = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Indeterminate Mode",
      checked = indeterminate,
      onCheckedChange = { indeterminate = it },
    )
  }

  // 3. Floating over Aurora & Restrained Bare Atomic Controls
  LiuliDetailSection(title = "Floating Glass Carrier & Bare Atomic Controls") {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LiuliSpinner(size = 18.dp, style = LiuliSpinnerStyle.Activity, inGlassDisc = true, material = material)
            LiuliSpinner(size = 18.dp, style = LiuliSpinnerStyle.Arc, inGlassDisc = true, material = material)
          }
          LiuliProgressPill(
            title = "Preparing Liquid Glass layer",
            progress = if (indeterminate) null else progress / 100f,
            accentColor = accentColor,
            material = material,
            spinnerStyle = spinnerStyle,
          )
        }
      }

      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            "Inline tracks (4 / 6 / 8 dp)",
            style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
          )
          BasicText(
            if (indeterminate) "Indeterminate" else "$progress%",
            style = TextStyle(
              color = colors.inkSecondary,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              fontFeatureSettings = "tnum",
            ),
          )
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LiuliProgressBar(
            progress = if (indeterminate) null else progress / 100f,
            height = LiuliProgressSize.Sm.trackHeight,
            accentColor = accentColor,
          )
          LiuliProgressBar(
            progress = if (indeterminate) null else progress / 100f,
            height = LiuliProgressSize.Md.trackHeight,
            accentColor = accentColor,
          )
          LiuliProgressBar(
            progress = if (indeterminate) null else progress / 100f,
            height = LiuliProgressSize.Lg.trackHeight,
            accentColor = accentColor,
          )
        }
        Spacer(Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliSpinner(size = 20.dp, style = LiuliSpinnerStyle.Activity)
          LiuliSpinner(size = 20.dp, style = LiuliSpinnerStyle.Arc)
          LiuliCircularProgress(progress = progress / 100f, size = 22.dp, accentColor = accentColor)
        }
      }
    }
  }

  // 4. LiuliWheelPicker with central Liquid Glass refractive lens
  LiuliDetailSection(title = "LiuliWheelPicker") {
    LiuliSpecimenStage(backdropKind = heroBackdrop, minHeight = 206.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        LiuliWheelPicker(
          items = presets,
          selectedIndex = wheelIdx,
          onSelect = { wheelIdx = it },
          material = material,
        )
        BasicText(
          text = "Selected: ${presets[wheelIdx]}",
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          ),
        )
      }
    }
  }
}

private fun bottomSheetSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "bottom-sheet",
  indexLabel = "12",
  verb = "SHEET",
  name = "LiuliBottomSheet",
  category = LiuliComponentCategory.Overlays,
  summary = "支持手势下拉关闭与跨窗口大半径玻璃折射的底部抽屉容器。",
  aligned = false,
  keywords = "bottom sheet drawer modal overlay swipe",
  useFor = listOf("移动端上下文操作面板、筛选器与二级详情抽屉。"),
  avoidFor = listOf("极简二选一确认（请用 LiuliDialog）。"),
  specNotes = listOf("Dismiss Gesture" to "Drag down + backdrop tap"),
  preview = { ctx ->
    var open by remember { mutableStateOf(false) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliButton(
        text = "Show Sheet",
        material = LiuliButtonMaterial.Clear,
        size = LiuliButtonSize.Md,
        tint = 0.25f,
        contentColor = Color.White,
        onClick = { open = true },
      )
    }
    if (open) {
      LiuliBottomSheet(title = "Liuli Sheet", onDismissRequest = { open = false }) {
        BasicText(
          "Drag downward or tap outside to dismiss.",
          style = TextStyle(color = LiuliTheme.colors.inkSecondary, fontSize = 13.sp),
        )
        Spacer(Modifier.height(14.dp))
        LiuliButton(
          text = "Done",
          material = LiuliButtonMaterial.Tinted,
          onClick = {
            open = false
            ctx.onShowToast("Sheet confirmed", LiuliToastKind.Success)
          },
        )
      }
    }
  },
  detailContent = { ctx ->
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Aurora) }
    var open by remember { mutableStateOf(false) }

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      LiuliButton(
        text = "Open LiuliBottomSheet",
        material = LiuliButtonMaterial.Tinted,
        size = LiuliButtonSize.Lg,
        accentColor = Color(0xFF0A6CFF),
        onClick = { open = true },
      )
    }

    if (open) {
      LiuliBottomSheet(title = "Optical Inspector", onDismissRequest = { open = false }) {
        LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
          BasicText("Cross-window backdrop sampling", style = TextStyle(color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
          Spacer(Modifier.height(4.dp))
          BasicText("Long-form sheet content sits inside a Layer 3 matte card for maximum legibility.", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, lineHeight = 18.sp))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiuliButton(text = "Dismiss", onClick = { open = false })
          LiuliButton(
            text = "Apply",
            material = LiuliButtonMaterial.Tinted,
            onClick = {
              open = false
              ctx.onShowToast("Applied settings", LiuliToastKind.Success)
            },
          )
        }
      }
    }
  },
)

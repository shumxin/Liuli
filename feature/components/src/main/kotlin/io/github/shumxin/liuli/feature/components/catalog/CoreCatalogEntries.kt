package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliActionBar
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliBottomSheet
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliCheckbox
import io.github.shumxin.liuli.core.designsystem.LiuliChoiceDialog
import io.github.shumxin.liuli.core.designsystem.LiuliConfirmDialog
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownMenu
import io.github.shumxin.liuli.core.designsystem.LiuliFab
import io.github.shumxin.liuli.core.designsystem.LiuliFloatingToolbar
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliMenuItem
import io.github.shumxin.liuli.core.designsystem.LiuliProgressBar
import io.github.shumxin.liuli.core.designsystem.LiuliRadioButton
import io.github.shumxin.liuli.core.designsystem.LiuliSearchBar
import io.github.shumxin.liuli.core.designsystem.LiuliSegmentedControl
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliSpinner
import io.github.shumxin.liuli.core.designsystem.LiuliStepper
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliTextField
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LiuliWheelPicker
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlin.math.roundToInt

/**
 * Complete ordered registry of all Liuli components shown in the Specimen Catalog.
 * Aligned entries appear first so progress across the library is immediately visible.
 */
internal object LiuliComponentRegistry {
  val all: List<LiuliComponentSpec> by lazy {
    listOf(
      buttonCatalogSpec(),
      actionButtonCatalogSpec(),
      segmentedControlSpec(),
      badgeSpec(),
      switchSpec(),
      sliderSpec(),
      selectionInputsSpec(),
      textInputsSpec(),
      barsAndFabSpec(),
      pickersAndProgressSpec(),
      dialogSpec(),
      bottomSheetSpec(),
      dropdownMenuSpec(),
      toastSpec(),
    )
  }

  fun findById(id: String): LiuliComponentSpec? = all.firstOrNull { it.id == id }
}

private fun segmentedControlSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "tabs",
  indexLabel = "03",
  verb = "TRAVEL",
  name = "LiuliSegmentedControl",
  category = LiuliComponentCategory.Navigation,
  summary = "带弹簧滑动玻璃滑块的分组切换器，适用于 2–5 个互斥视图或区间切换。",
  aligned = false,
  keywords = "tabs segmented control travel lens switch view",
  useFor = listOf(
    "就地切换视图模式或时间范围：Day / Week / Month、List / Grid。",
    "2 到 5 个简短标签的互斥选项。",
  ),
  avoidFor = listOf(
    "跨页面全局主导航（请用 LiuliTabBar）。",
    "选项超过 5 项的长列表（请用 LiuliWheelPicker 或弹窗选择）。",
  ),
  specNotes = listOf(
    "Options Count" to "2 – 5 short labels",
    "Lens Motion" to "TabLensRest spring",
  ),
  preview = {
    var idx by remember { mutableIntStateOf(1) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 148.dp, cornerRadius = 22.dp) {
      LiuliSegmentedControl(
        options = listOf("Day", "Week", "Month"),
        selectedIndex = idx,
        onSelect = { idx = it },
      )
    }
  },
  detailContent = {
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var rangeIdx by remember { mutableIntStateOf(1) }
    var layoutIdx by remember { mutableIntStateOf(0) }
    val distances = listOf("8.4 km", "52.1 km", "214 km", "2,480 km")

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "Selected: ${distances[rangeIdx]}",
    ) {
      LiuliSegmentedControl(
        options = listOf("Day", "Week", "Month", "Year"),
        selectedIndex = rangeIdx,
        onSelect = { rangeIdx = it },
      )
    }

    LiuliDetailSection(title = "Compact Binary & Triple Modes") {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 112.dp) {
        LiuliSegmentedControl(
          options = listOf("List", "Grid", "Rows"),
          selectedIndex = layoutIdx,
          onSelect = { layoutIdx = it },
        )
      }
    }
  },
)

@OptIn(ExperimentalLayoutApi::class)
private fun badgeSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "badge",
  indexLabel = "04",
  verb = "FLOW",
  name = "LiuliBadge",
  category = LiuliComponentCategory.Feedback,
  summary = "紧凑发光的 22dp Clear 玻璃微徽章，用于短词状态标注与版本角标。",
  aligned = false,
  keywords = "badge tag pill status new beta label",
  useFor = listOf("单个短词角标（New、Beta、API 34、Aligned）。"),
  avoidFor = listOf("多词长句状态说明（请用普通文本元素）。"),
  specNotes = listOf(
    "Min Height" to "22 dp capsule",
    "Recommended Copy" to "1 short word (≤ 8 chars)",
  ),
  preview = {
    val colors = LiuliTheme.colors
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp, cornerRadius = 22.dp) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiuliBadge(text = "New", accentColor = colors.accentEmerald)
        LiuliBadge(text = "Beta", accentColor = colors.accentBlue)
        LiuliBadge(text = "Pro", accentColor = colors.accentViolet)
      }
    }
  },
  detailContent = {
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Aurora) }

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      LiuliBadge(text = "New", accentColor = colors.accentEmerald)
    }

    LiuliDetailSection(title = "Semantic Accents") {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 120.dp) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiuliBadge(text = "Live", accentColor = colors.accentEmerald)
          LiuliBadge(text = "Info", accentColor = colors.accentBlue)
          LiuliBadge(text = "Warn", accentColor = colors.accentAmber)
          LiuliBadge(text = "Error", accentColor = colors.accentCoral)
          LiuliBadge(text = "Optics", accentColor = colors.accentCyan)
          LiuliBadge(text = "Beta", accentColor = colors.accentViolet)
        }
      }
    }
  },
)

private fun switchSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "switch",
  indexLabel = "05",
  verb = "FLIP",
  name = "LiuliSwitch",
  category = LiuliComponentCategory.Selection,
  summary = "内置零 Backdrop 合成折射透镜（Synthetic Lens）的即时开关，按压抬升时滑块实时折射下方轨道。",
  aligned = false,
  keywords = "switch toggle flip boolean lens",
  useFor = listOf("立即生效的布尔型系统或功能开关。"),
  avoidFor = listOf("需要点击提交才生效的表单勾选（请用 LiuliCheckbox）。"),
  specNotes = listOf(
    "Track Size" to "58 × 32 dp",
    "Thumb Lens" to "LIULI_CONTROL_LENS_AGSL",
  ),
  preview = {
    var on by remember { mutableStateOf(true) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 148.dp, cornerRadius = 22.dp) {
      LiuliSwitch(checked = on, onCheckedChange = { on = it })
    }
  },
  detailContent = {
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    var checked by remember { mutableStateOf(true) }
    var enabled by remember { mutableStateOf(true) }
    var alt1 by remember { mutableStateOf(true) }
    var alt2 by remember { mutableStateOf(false) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "Press & hold thumb to inspect synthetic track refraction",
    ) {
      LiuliSwitch(checked = checked, onCheckedChange = { checked = it }, enabled = enabled)
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundSwitchRow(label = "Checked", checked = checked, onCheckedChange = { checked = it })
      LiuliPlaygroundSwitchRow(label = "Enabled", checked = enabled, onCheckedChange = { enabled = it })
    }

    LiuliDetailSection(title = "Accent Colors & States") {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 104.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
          LiuliSwitch(checked = alt1, onCheckedChange = { alt1 = it }, activeColor = colors.accentBlue)
          LiuliSwitch(checked = !alt2, onCheckedChange = { alt2 = !it }, activeColor = colors.accentViolet)
          LiuliSwitch(checked = true, onCheckedChange = {}, enabled = false)
        }
      }
    }
  },
)

private fun sliderSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "slider",
  indexLabel = "06",
  verb = "SLIDE",
  name = "LiuliSlider",
  category = LiuliComponentCategory.Selection,
  summary = "带合成折射玻璃滑块的连续区间滑杆，拖动时滑块抬升并透射轨道色彩与色散边光。",
  aligned = false,
  keywords = "slider range volume brightness scrub",
  useFor = listOf("连续数值调节：音量、亮度、透明度、模糊半径等。"),
  avoidFor = listOf("离散少量精确步进（请用 LiuliStepper）。"),
  specNotes = listOf(
    "Thumb Lens" to "Zero-backdrop synthetic AGSL",
    "Spring" to "LiuliSprings.Lift",
  ),
  preview = {
    var value by remember { mutableFloatStateOf(0.62f) }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = 22.dp,
      contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
    ) {
      LiuliSlider(value = value, onValueChange = { value = it })
    }
  },
  detailContent = {
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    var v1 by remember { mutableFloatStateOf(0.65f) }
    var v2 by remember { mutableFloatStateOf(0.40f) }
    var v3 by remember { mutableFloatStateOf(0.80f) }
    var enabled by remember { mutableStateOf(true) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "Value: ${(v1 * 100f).roundToInt()}%",
    ) {
      Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        LiuliSlider(value = v1, onValueChange = { v1 = it }, enabled = enabled)
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundSwitchRow(label = "Enabled", checked = enabled, onCheckedChange = { enabled = it })
    }

    LiuliDetailSection(title = "Accent Tracks") {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 136.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
          LiuliSlider(value = v2, onValueChange = { v2 = it }, activeColor = colors.accentEmerald)
          LiuliSlider(value = v3, onValueChange = { v3 = it }, activeColor = colors.accentCoral)
        }
      }
    }
  },
)

private fun selectionInputsSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "selection",
  indexLabel = "07",
  verb = "TICK",
  name = "LiuliCheckbox & Radio",
  category = LiuliComponentCategory.Selection,
  summary = "表单复选框与单选钮，具备弹性勾选反馈与语义强调色。",
  aligned = false,
  keywords = "checkbox radio tick form select option",
  useFor = listOf("表单多选（Checkbox）与互斥单选（RadioButton）。"),
  avoidFor = listOf("即时生效的系统开关（请用 LiuliSwitch）。"),
  specNotes = listOf("Hit Target" to "Accessible touch area"),
  preview = {
    val colors = LiuliTheme.colors
    var checked by remember { mutableStateOf(true) }
    var radio by remember { mutableIntStateOf(0) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 148.dp, cornerRadius = 22.dp) {
      Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        LiuliCheckbox(checked = checked, onCheckedChange = { checked = it })
        LiuliCheckbox(checked = !checked, onCheckedChange = { checked = !it }, accentColor = colors.accentEmerald)
        LiuliRadioButton(selected = radio == 0, onClick = { radio = 0 })
        LiuliRadioButton(selected = radio == 1, onClick = { radio = 1 })
      }
    }
  },
  detailContent = {
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    var c1 by remember { mutableStateOf(true) }
    var c2 by remember { mutableStateOf(true) }
    var radioIdx by remember { mutableIntStateOf(0) }
    val choices = listOf("Standard", "Dense", "Compact")

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        LiuliCheckbox(checked = c1, onCheckedChange = { c1 = it })
        LiuliRadioButton(selected = radioIdx == 0, onClick = { radioIdx = 0 })
      }
    }

    LiuliDetailSection(title = "Form Rows inside Layer 3 Inset Card") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText("Hybrid Kawase Blur", style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium))
          LiuliCheckbox(checked = c1, onCheckedChange = { c1 = it })
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText("Gel Drag Squish", style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium))
          LiuliCheckbox(checked = c2, onCheckedChange = { c2 = it }, accentColor = colors.accentEmerald)
        }
        Spacer(Modifier.height(12.dp))
        LiuliHairlineDivider(horizontalInset = 0.dp)
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          choices.forEachIndexed { idx, label ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { radioIdx = idx },
              ),
            ) {
              LiuliRadioButton(selected = radioIdx == idx, onClick = { radioIdx = idx })
              BasicText(label, style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp))
            }
          }
        }
      }
    }
  },
)

private fun textInputsSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "inputs",
  indexLabel = "08",
  verb = "TYPE",
  name = "LiuliTextField & SearchBar",
  category = LiuliComponentCategory.Selection,
  summary = "胶囊玻璃搜索框与 Layer 3 哑光内凹表单输入框，兼顾玻璃通透感与输入文字对比度。",
  aligned = false,
  keywords = "input textfield search bar query validation form",
  useFor = listOf("页面顶部搜索过滤（LiuliSearchBar）与表单短文本录入（LiuliTextField）。"),
  avoidFor = listOf("在强透明折射背景上直接放高密度多行长文输入。"),
  specNotes = listOf("Contrast" to "Layer 3 matte fill for TextField"),
  preview = {
    var query by remember { mutableStateOf("") }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp, cornerRadius = 22.dp) {
      LiuliSearchBar(
        query = query,
        onQueryChange = { query = it },
        placeholder = "Search components...",
      )
    }
  },
  detailContent = {
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Aurora) }
    var query by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("Liuli Optics") }
    var slug by remember { mutableStateOf("li") }

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      LiuliSearchBar(
        query = query,
        onQueryChange = { query = it },
        placeholder = "Filter glass components...",
      )
    }

    LiuliDetailSection(title = "Form TextField & Validation State") {
      val isErr = slug.trim().length < 3
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        LiuliTextField(
          value = name,
          onValueChange = { name = it },
          placeholder = "Display name",
          helperText = "Layer 3 matte inset field preserves contrast.",
        )
        Spacer(Modifier.height(12.dp))
        LiuliTextField(
          value = slug,
          onValueChange = { slug = it },
          placeholder = "Workspace slug",
          isError = isErr,
          helperText = if (isErr) "Must be at least 3 characters." else "Valid workspace identifier.",
        )
      }
    }
  },
)

private fun barsAndFabSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "bars",
  indexLabel = "09",
  verb = "BAR",
  name = "LiuliFloatingToolbar & FAB",
  category = LiuliComponentCategory.Actions,
  summary = "悬浮胶囊工具栏、玻璃 FAB 悬浮动作按钮与分体式底部快捷操作条。",
  aligned = false,
  keywords = "toolbar fab actionbar floating capsule share edit",
  useFor = listOf("画布/媒体上方悬浮工具组、页面主创建入口与快捷评论底栏。"),
  avoidFor = listOf("把过多文字按钮塞进工具栏（工具栏优先使用图标按钮）。"),
  specNotes = listOf("Toolbar Actions" to "Icon glyphs with consistent height"),
  preview = { ctx ->
    val colors = LiuliTheme.colors
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp, cornerRadius = 22.dp) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiuliFloatingToolbar {
          listOf("✎" to "Edit", "☆" to "Star", "↗" to "Share").forEach { (glyph, name) ->
            LiuliIconButton(
              size = 38.dp,
              onClick = { ctx.onShowToast("Toolbar: $name", LiuliToastKind.Info) },
            ) {
              BasicText(glyph, style = TextStyle(color = colors.inkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
          }
        }
        LiuliFab(
          glyph = "+",
          onClick = { ctx.onShowToast("Created new layer", LiuliToastKind.Success) },
        )
      }
    }
  },
  detailContent = { ctx ->
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Aurora) }
    var liked by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(128) }

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LiuliFloatingToolbar {
          listOf("✎" to "Edit", "☆" to "Star", "↗" to "Share", "⋯" to "More").forEach { (glyph, name) ->
            LiuliIconButton(
              size = 38.dp,
              onClick = { ctx.onShowToast("Toolbar: $name", LiuliToastKind.Info) },
            ) {
              BasicText(glyph, style = TextStyle(color = colors.inkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            }
          }
        }
        LiuliFab(glyph = "+", onClick = { ctx.onShowToast("FAB tapped", LiuliToastKind.Success) })
      }
    }

    LiuliDetailSection(title = "Extended FAB & Split ActionBar") {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 156.dp) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          LiuliFab(
            glyph = "✦",
            label = "Extended Liuli FAB",
            accentColor = colors.accentViolet,
            onClick = { ctx.onShowToast("Extended FAB tapped", LiuliToastKind.Info) },
          )
          LiuliActionBar(
            inputPlaceholder = "Write a quick note...",
            onInputClick = { ctx.onShowToast("Quick-reply composer", LiuliToastKind.Info) },
          ) {
            Row(
              modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                  liked = !liked
                  count += if (liked) 1 else -1
                },
              ),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val tint = if (liked) colors.accentCoral else colors.inkPrimary
              BasicText(if (liked) "♥" else "♡", style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold))
              BasicText(count.toString(), style = TextStyle(color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            }
          }
        }
      }
    }
  },
)

private fun pickersAndProgressSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "pickers",
  indexLabel = "10",
  verb = "PICK",
  name = "LiuliWheelPicker & Progress",
  category = LiuliComponentCategory.Selection,
  summary = "磁吸滚轮选择器、步进器、玻璃进度条与加载指示器组合。",
  aligned = false,
  keywords = "picker wheel stepper progress spinner loading",
  useFor = listOf("离散数值微调、滚轮单选与任务进度反馈。"),
  avoidFor = listOf("超过百项的无过滤长列表选择。"),
  specNotes = listOf("Wheel Snap" to "Fling snapping + center highlight"),
  preview = {
    val colors = LiuliTheme.colors
    var progress by remember { mutableIntStateOf(65) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 148.dp, cornerRadius = 22.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        LiuliStepper(value = progress, onValueChange = { progress = it }, valueRange = 0..100, step = 5)
        LiuliProgressBar(progress = progress / 100f, accentColor = colors.accentBlue)
      }
    }
  },
  detailContent = {
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    var progress by remember { mutableIntStateOf(65) }
    var wheelIdx by remember { mutableIntStateOf(2) }
    val presets = remember { listOf("8 dp", "16 dp", "24 dp", "32 dp", "48 dp · Kawase", "64 dp · Kawase") }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "Selected: ${presets[wheelIdx]}",
    ) {
      LiuliWheelPicker(items = presets, selectedIndex = wheelIdx, onSelect = { wheelIdx = it })
    }

    LiuliDetailSection(title = "Stepper, ProgressBar & Spinners") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText("Optical blend: $progress%", style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
          LiuliStepper(value = progress, onValueChange = { progress = it }, valueRange = 0..100, step = 5)
        }
        Spacer(Modifier.height(12.dp))
        LiuliProgressBar(progress = progress / 100f, accentColor = colors.accentBlue)
        Spacer(Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliSpinner(size = 24.dp, accentColor = colors.accentCyan)
          LiuliSpinner(size = 30.dp, accentColor = colors.accentBlue)
          LiuliSpinner(size = 24.dp, accentColor = colors.accentViolet)
        }
      }
    }
  },
)

private fun dialogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "dialog",
  indexLabel = "11",
  verb = "RISE",
  name = "LiuliDialog",
  category = LiuliComponentCategory.Overlays,
  summary = "跨窗口实时折射背景的玻璃确认弹窗与单选列表弹窗，支持破坏性确认样式。",
  aligned = false,
  keywords = "dialog alert confirm modal popup overlay",
  useFor = listOf("不可撤销操作前的显式确认、短表单或单选确认。"),
  avoidFor = listOf("可撤回的常规操作通知（改用 LiuliToast）。"),
  specNotes = listOf("Window Backdrop" to "Cross-window live coordinate mapping"),
  preview = { ctx ->
    var show by remember { mutableStateOf(false) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp, cornerRadius = 22.dp) {
      LiuliButton(
        text = "Open Dialog",
        material = LiuliButtonMaterial.Clear,
        size = LiuliButtonSize.Md,
        tint = 0.25f,
        contentColor = Color.White,
        onClick = { show = true },
      )
    }
    if (show) {
      LiuliConfirmDialog(
        title = "Discard changes?",
        message = "Your unsaved edits to this optical preset will be lost.",
        confirmText = "Discard",
        dismissText = "Cancel",
        destructive = true,
        onConfirm = { ctx.onShowToast("Changes discarded", LiuliToastKind.Warning) },
        onDismissRequest = { show = false },
      )
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Aurora) }
    var showConfirm by remember { mutableStateOf(false) }
    var showChoice by remember { mutableStateOf(false) }
    var selectedOpt by remember { mutableIntStateOf(1) }
    val options = remember { listOf("Quality (7-tap)", "Balanced (3-tap)", "Performance", "Minimal") }

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LiuliButton(
          text = "Confirm Dialog",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Lg,
          accentColor = Color(0xFF2563EB),
          onClick = { showConfirm = true },
        )
        LiuliButton(
          text = "Choice Dialog",
          material = LiuliButtonMaterial.Clear,
          size = LiuliButtonSize.Lg,
          tint = 0.3f,
          contentColor = if (stage == LiuliStageBackdrop.Aurora) Color.White else Color.Unspecified,
          onClick = { showChoice = true },
        )
      }
    }

    if (showConfirm) {
      LiuliConfirmDialog(
        title = "Reset optical calibration?",
        message = "Restores bevel depth, dispersion, and shadow tokens to defaults.",
        confirmText = "Reset",
        dismissText = "Cancel",
        destructive = true,
        onConfirm = { ctx.onShowToast("Optics reset", LiuliToastKind.Info) },
        onDismissRequest = { showConfirm = false },
      )
    }
    if (showChoice) {
      LiuliChoiceDialog(
        title = "Render Quality Preset",
        options = options,
        selectedIndex = selectedOpt,
        onSelect = {
          selectedOpt = it
          ctx.onShowToast("Selected ${options[it]}", LiuliToastKind.Success)
        },
        onDismissRequest = { showChoice = false },
      )
    }
  },
)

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
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 148.dp, cornerRadius = 22.dp) {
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

private fun dropdownMenuSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "menu",
  indexLabel = "13",
  verb = "OPEN",
  name = "LiuliDropdownMenu",
  category = LiuliComponentCategory.Overlays,
  summary = "从触发按钮展开的液态玻璃弹出菜单，支持图标前缀与破坏性红字选项。",
  aligned = false,
  keywords = "menu dropdown popup actions overlay",
  useFor = listOf("从单个按钮展开 3–6 个快捷上下文命令。"),
  avoidFor = listOf("表单值单选（优先使用专门的 Selector 或 Dialog）。"),
  specNotes = listOf("Items" to "Glyph + label + optional destructive flag"),
  preview = { ctx ->
    var expanded by remember { mutableStateOf(false) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Ruled, minHeight = 148.dp, cornerRadius = 22.dp) {
      Box {
        LiuliButton(
          text = "Actions ▾",
          material = LiuliButtonMaterial.Clear,
          size = LiuliButtonSize.Md,
          onClick = { expanded = true },
        )
        LiuliDropdownMenu(
          expanded = expanded,
          onDismissRequest = { expanded = false },
          alignment = Alignment.TopStart,
          items = listOf(
            LiuliMenuItem("Duplicate", "⧉") { ctx.onShowToast("Duplicated", LiuliToastKind.Info) },
            LiuliMenuItem("Share", "↗") { ctx.onShowToast("Shared link", LiuliToastKind.Success) },
            LiuliMenuItem("Delete", "⌫", destructive = true) { ctx.onShowToast("Deleted", LiuliToastKind.Warning) },
          ),
        )
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Ruled) }
    var expanded by remember { mutableStateOf(false) }

    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      Box {
        LiuliButton(
          text = "Open Menu ▾",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Lg,
          accentColor = Color(0xFF7C3AED),
          onClick = { expanded = true },
        )
        LiuliDropdownMenu(
          expanded = expanded,
          onDismissRequest = { expanded = false },
          alignment = Alignment.TopStart,
          items = listOf(
            LiuliMenuItem("Rename", "✎") { ctx.onShowToast("Rename selected", LiuliToastKind.Info) },
            LiuliMenuItem("Duplicate", "⧉") { ctx.onShowToast("Duplicated layer", LiuliToastKind.Info) },
            LiuliMenuItem("Export PNG", "↗") { ctx.onShowToast("Exported", LiuliToastKind.Success) },
            LiuliMenuItem("Delete", "⌫", destructive = true) { ctx.onShowToast("Deleted item", LiuliToastKind.Error) },
          ),
        )
      }
    }
  },
)

private fun toastSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "toast",
  indexLabel = "14",
  verb = "ARRIVE",
  name = "LiuliToast",
  category = LiuliComponentCategory.Feedback,
  summary = "胶囊悬浮液态玻璃轻提示，支持 Info / Success / Warning / Error 四态与上滑关闭。",
  aligned = false,
  keywords = "toast snackbar notification feedback arrive",
  useFor = listOf("轻量操作反馈、可撤回结果提示与非阻断状态通知。"),
  avoidFor = listOf("需要用户必须确认才能继续的危险操作（请用 LiuliDialog）。"),
  specNotes = listOf("Dismiss" to "Auto-timeout + swipe up"),
  preview = { ctx ->
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 148.dp, cornerRadius = 22.dp) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiuliButton(
          text = "Info",
          material = LiuliButtonMaterial.Clear,
          size = LiuliButtonSize.Md,
          onClick = { ctx.onShowToast("Liuli optics calibrated", LiuliToastKind.Info) },
        )
        LiuliButton(
          text = "Success",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Md,
          accentColor = Color(0xFF059669),
          onClick = { ctx.onShowToast("Saved successfully", LiuliToastKind.Success) },
        )
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    LiuliHeroStageCard(backdropKind = stage, onBackdropChange = { stage = it }) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiuliButton(
          text = "Info",
          material = LiuliButtonMaterial.Clear,
          size = LiuliButtonSize.Md,
          onClick = { ctx.onShowToast("Liuli optics calibrated", LiuliToastKind.Info) },
        )
        LiuliButton(
          text = "Success",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Md,
          accentColor = Color(0xFF059669),
          onClick = { ctx.onShowToast("Saved to workspace", LiuliToastKind.Success) },
        )
        LiuliButton(
          text = "Error",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Md,
          accentColor = Color(0xFFE11D48),
          onClick = { ctx.onShowToast("Connection lost", LiuliToastKind.Error) },
        )
      }
    }
  },
)

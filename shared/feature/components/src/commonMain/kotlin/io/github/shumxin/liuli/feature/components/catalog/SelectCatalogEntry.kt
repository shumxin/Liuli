package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliSelect
import io.github.shumxin.liuli.core.designsystem.LiuliSelectOption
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

internal fun selectCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "select",
  indexLabel = "11",
  verb = "STRETCH",
  name = "LiuliSelect",
  category = LiuliComponentCategory.Selection,
  summary = "从 Clear 玻璃触发钮中延展出的单选下拉列表：展开时列表由按钮本体拉伸而出并逐项错峰入场，收起时沿同一路径反向回缩。",
  aligned = true,
  keywords = "select dropdown combobox listbox stretch options delivery pick",
  useFor = listOf(
    "从 4 项以上的离散选项中择一，且平时收起以保持界面简洁的表单字段。",
    "有纹理、网格或色彩背景衬托 Clear 玻璃触发钮与磨砂列表的焦点场景。",
  ),
  avoidFor = listOf(
    "2–5 个可并排展示的互斥短项（请用 LiuliTabs）。",
    "开/关二元设置（请用 LiuliSwitch）。",
    "同一屏幕堆叠十几个玻璃下拉框（延展动效过多会造成视觉噪音）。",
  ),
  specNotes = listOf(
    "Trigger Size" to "256 × 48 dp Clear capsule",
    "Popup Offset" to "12 dp gap · 24 dp radius",
    "Opening Motion" to "Stretch + staggered items",
    "Tempo" to "Default spring · Quick 250/190 ms",
  ),
  preview = {
    var speed by remember { mutableStateOf<String?>(null) }
    val deliveryOptions = remember {
      listOf(
        LiuliSelectOption("standard", "Standard"),
        LiuliSelectOption("express", "Express"),
        LiuliSelectOption("same-day", "Same day"),
        LiuliSelectOption("pickup", "Pickup (closed today)", disabled = true),
      )
    }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Grid,
      minHeight = 160.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliSelect(
        label = "Delivery",
        placeholder = "Choose a speed",
        options = deliveryOptions,
        value = speed,
        onValueChange = { speed = it },
      )
    }
  },
  detailContent = {
    SelectDetailShowcase()
  },
)

@Composable
private fun SelectDetailShowcase() {
  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
  var speed by remember { mutableStateOf<String?>(null) }
  var quick by remember { mutableStateOf(false) }
  var enabled by remember { mutableStateOf(true) }

  val deliveryOptions = remember {
    listOf(
      LiuliSelectOption("standard", "Standard"),
      LiuliSelectOption("express", "Express"),
      LiuliSelectOption("same-day", "Same day"),
      LiuliSelectOption("pickup", "Pickup (closed today)", disabled = true),
    )
  }

  // 1. Hero Stage: Delivery selector over faded Grid
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Tap trigger to stretch the frosted option list over the grid",
  ) {
    LiuliSelect(
      label = "Delivery",
      placeholder = "Choose a speed",
      modifier = Modifier.liuliPromoAnchor("select_hero"),
      options = deliveryOptions,
      value = speed,
      onValueChange = { speed = it },
      enabled = enabled,
      quick = quick,
    )
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Tempo",
      options = listOf(false, true),
      selected = quick,
      labelOf = { if (it) "Quick (250ms)" else "Default Spring" },
      onSelect = { quick = it },
    )

    LiuliPlaygroundSwitchRow(
      label = "Enabled",
      checked = enabled,
      onCheckedChange = { enabled = it },
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      LiuliButton(
        text = "Clear selection",
        size = LiuliButtonSize.Sm,
        onClick = { speed = null },
      )
    }
  }

  // 3. Long Scrollable List & Pre-selected State
  LiuliDetailSection(
    title = "Scrollable List & Disabled Field",
    subtitle = "Lists taller than 288dp scroll smoothly inside the frosted card; disabled fields dim to 40%.",
  ) {
    var tz by remember { mutableStateOf<String?>("UTC+8") }
    val timezones = remember {
      listOf(
        LiuliSelectOption("UTC-8", "Pacific Time (UTC-8)"),
        LiuliSelectOption("UTC-5", "Eastern Time (UTC-5)"),
        LiuliSelectOption("UTC+0", "London (UTC+0)"),
        LiuliSelectOption("UTC+1", "Berlin (UTC+1)"),
        LiuliSelectOption("UTC+3", "Istanbul (UTC+3)"),
        LiuliSelectOption("UTC+8", "Shanghai (UTC+8)"),
        LiuliSelectOption("UTC+9", "Tokyo (UTC+9)"),
        LiuliSelectOption("UTC+10", "Sydney (UTC+10)"),
      )
    }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 224.dp) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        LiuliSelect(
          label = "Timezone",
          options = timezones,
          value = tz,
          onValueChange = { tz = it },
        )
        LiuliSelect(
          label = "Region (Locked)",
          options = deliveryOptions,
          value = "standard",
          onValueChange = {},
          enabled = false,
        )
      }
    }
  }
}

package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliAccordion
import io.github.shumxin.liuli.core.designsystem.LiuliAccordionEntry
import io.github.shumxin.liuli.core.designsystem.LiuliAccordionVariant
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

internal fun accordionCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "accordion",
  indexLabel = "18",
  verb = "EXPAND",
  name = "LiuliAccordion",
  category = LiuliComponentCategory.Navigation,
  summary = "双形态液态玻璃手风琴：Pills 形态点击 56dp 胶囊后宽高同步生长为磨砂卡片并支持上下步进；Tiles 形态以 10dp 弹性裂距分离展开项并动态圆角化相邻边缘。",
  aligned = true,
  keywords = "accordion expand pills tiles faq collapsible bounce previous next",
  useFor = listOf(
    "产品卖点、分步导览等每次聚焦一条、配有数行解说的紧凑胶囊列表（Pills）。",
    "常见问题 FAQ、设置分组与订单明细等可展开/收起的块状列表（Tiles）。",
  ),
  avoidFor = listOf(
    "同级视图互斥切换（请使用 LiuliTabs）或命令菜单（请使用 LiuliMenu）。",
    "所有用户都必须第一时间阅读的核心信息（不要折叠隐藏）。",
  ),
  specNotes = listOf(
    "Pills Mode" to "56dp pill · 28dp radius · 450ms W×H morph · 36dp ^ / v / × discs",
    "Tiles Mode" to "18dp free corners · 10dp open separation · spring bounce (ζ=0.58) · 180° chevron",
    "Glass Surface" to "60% frosted tint · 10.25dp blur · 1.5× saturation · radial rim bend",
    "Behavior" to "Single or Multiple open · collapsible option · Default / Quick tempo",
  ),
  preview = {
    var open by remember { mutableStateOf(emptySet<String>()) }
    val items = remember {
      listOf(
        LiuliAccordionEntry("optics", "Refraction", "Real-time AGSL Fresnel rim and convex edge bending."),
        LiuliAccordionEntry("motion", "Springs", "Closed-form damped springs keep glass and labels in sync."),
      )
    }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 176.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliAccordion(
        entries = items,
        openValues = open,
        onOpenValuesChange = { open = it },
        variant = LiuliAccordionVariant.Pills,
        showControls = false,
      )
    }
  },
  detailContent = {
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var pillOpen by remember { mutableStateOf(setOf("frost")) }
    var quick by remember { mutableStateOf(false) }

    val pillars = remember {
      listOf(
        LiuliAccordionEntry("refraction", "Refraction", "Bends whatever sits behind the pane along a continuous superellipse contour."),
        LiuliAccordionEntry("frost", "Frost & Tint", "A 60% frosted face with 10.25dp blur keeps text legible even over vivid photography."),
        LiuliAccordionEntry("springs", "Damped Springs", "Width, height, and neighbor displacement advance smoothly on unified spring physics."),
        LiuliAccordionEntry("concentric", "Concentricity", "Outer pane radii derive directly from inner control radii plus edge padding."),
      )
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = pillOpen.firstOrNull()?.let { id -> "Open: ${pillars.first { it.value == id }.title} · Step with ^ / v or ×" }
        ?: "Tap any pill to morph into a glass card",
    ) {
      LiuliAccordion(
        entries = pillars,
        openValues = pillOpen,
        onOpenValuesChange = { pillOpen = it },
        variant = LiuliAccordionVariant.Pills,
        quick = quick,
        showControls = true,
      )
    }

    var tilesOpen by remember { mutableStateOf(setOf("tier")) }
    var bounce by remember { mutableStateOf(true) }
    var multiple by remember { mutableStateOf(false) }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Tempo",
        options = listOf("Default", "Quick"),
        selected = if (quick) "Quick" else "Default",
        labelOf = { it },
        onSelect = { quick = it == "Quick" },
      )
      LiuliPlaygroundSwitchRow(
        label = "Tiles spring bounce",
        checked = bounce,
        onCheckedChange = { bounce = it },
      )
      LiuliPlaygroundSwitchRow(
        label = "Tiles allow multiple open",
        checked = multiple,
        onCheckedChange = { multiple = it },
      )
    }

    LiuliDetailSection(
      title = "Parting Tiles (FAQ Variant)",
      subtitle = "Opened tiles step 10dp away from neighbors and round facing corners to 18dp.",
    ) {
      val faqs = remember {
        listOf(
          LiuliAccordionEntry(
            "tier",
            "How does Liuli degrade below Android 13?",
            "API 33+ runs full AGSL RenderEffect shaders; API 31–32 uses RenderEffect blur with Canvas specular rims; API 26–30 uses frosted translucent surfaces.",
          ),
          LiuliAccordionEntry(
            "m3",
            "Does :core:designsystem depend on Material 3?",
            "No. All core Liuli optics, motion, and components have zero Material 3 dependencies and ship an optional :adapter:material3 bridge.",
          ),
          LiuliAccordionEntry(
            "motion",
            "What happens when Reduce Motion is enabled?",
            "Springs and morph durations collapse cleanly to instant or simple fades so no spatial displacement occurs.",
          ),
        )
      }
      LiuliSpecimenStage(
        backdropKind = LiuliStageBackdrop.Grid,
        minHeight = 340.dp,
        contentAlignment = Alignment.TopCenter,
      ) {
        LiuliAccordion(
          entries = faqs,
          openValues = tilesOpen,
          onOpenValuesChange = { tilesOpen = it },
          variant = LiuliAccordionVariant.Tiles,
          bounce = bounce,
          multiple = multiple,
          quick = quick,
        )
      }
    }
  },
)

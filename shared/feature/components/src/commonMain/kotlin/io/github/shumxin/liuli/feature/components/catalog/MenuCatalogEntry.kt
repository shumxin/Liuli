package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliMenu
import io.github.shumxin.liuli.core.designsystem.LiuliMenuAction
import io.github.shumxin.liuli.core.designsystem.LiuliMenuCheckboxItem
import io.github.shumxin.liuli.core.designsystem.LiuliMenuLabel
import io.github.shumxin.liuli.core.designsystem.LiuliMenuRadioItem
import io.github.shumxin.liuli.core.designsystem.LiuliMenuSeparator
import io.github.shumxin.liuli.core.designsystem.LiuliMenuSide
import io.github.shumxin.liuli.core.designsystem.LiuliMenuSub
import io.github.shumxin.liuli.core.designsystem.LiuliMenuTrigger
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons

internal fun menuCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "menu",
  indexLabel = "14",
  verb = "GROW",
  name = "LiuliMenu",
  category = LiuliComponentCategory.Overlays,
  summary = "由触发按钮本体生长而成的结构化玻璃菜单：支持四向展开（Top / Bottom / Start / End）、复选开关、单选分组、快捷键标注与二级悬浮子菜单。",
  aligned = true,
  keywords = "menu grow context submenu checkbox radio group shortcut four sides ellipsis",
  useFor = listOf(
    "带层级结构的菜单：包含保持勾选状态的选项、互斥单选组、分组标题、快捷键与子菜单。",
    "需要指定展开方向（如底栏上方、侧边栏旁侧）或卡片右上角圆形“•••”触发的场景。",
  ),
  avoidFor = listOf(
    "仅 3–5 个平铺命令（请使用 LiuliDropdownMenu）；表单单选值（请使用 LiuliSelect）。",
    "承载说明文字或自定义表单内容的小浮层（请使用 LiuliPopover）。",
  ),
  specNotes = listOf(
    "Opening" to "Grow from trigger · 8dp sideOffset · auto edge-flip",
    "Sides" to "Bottom (default) · Top · Start · End",
    "Rows" to "40dp height · Action / Checkbox / Radio / Submenu / Label / Separator",
    "Stateful Rows" to "Checkbox & Radio keep menu open for multi-toggle visits",
  ),
  preview = { ctx ->
    var open by remember { mutableStateOf(false) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliMenu(
        expanded = open,
        onExpandedChange = { open = it },
        trigger = { _, onToggle ->
          LiuliMenuTrigger(
            onClick = onToggle,
            icon = { tint -> CatalogIcon(CatalogIcons.MoreHorizontal, tint = tint, size = 18.dp) },
          )
        },
      ) {
        LiuliMenuAction(
          "Save to library",
          icon = { tint -> CatalogIcon(CatalogIcons.Heart, tint = tint, size = 16.dp) },
        ) { ctx.onShowToast("Saved to library", LiuliToastKind.Success) }
        LiuliMenuAction(
          "Share",
          icon = { tint -> CatalogIcon(CatalogIcons.Share, tint = tint, size = 16.dp) },
        ) { ctx.onShowToast("Shared", LiuliToastKind.Info) }
        LiuliMenuSub(
          "Move to",
          icon = { tint -> CatalogIcon(CatalogIcons.Folder, tint = tint, size = 16.dp) },
        ) {
          LiuliMenuAction("Favourites") { ctx.onShowToast("Moved to Favourites", LiuliToastKind.Success) }
          LiuliMenuAction("Archive") { ctx.onShowToast("Moved to Archive", LiuliToastKind.Info) }
        }
        LiuliMenuSeparator()
        LiuliMenuAction(
          "Delete",
          icon = { tint -> CatalogIcon(CatalogIcons.Trash2, tint = tint, size = 16.dp) },
          destructive = true,
        ) { ctx.onShowToast("Deleted", LiuliToastKind.Error) }
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var heroOpen by remember { mutableStateOf(false) }
    var side by remember { mutableStateOf(LiuliMenuSide.Bottom) }
    var quick by remember { mutableStateOf(false) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "Tap ••• to grow menu · Side: ${side.name}",
    ) {
      LiuliMenu(
        expanded = heroOpen,
        onExpandedChange = { heroOpen = it },
        side = side,
        quick = quick,
        trigger = { _, onToggle ->
          LiuliMenuTrigger(
            onClick = onToggle,
            icon = { tint -> CatalogIcon(CatalogIcons.MoreHorizontal, tint = tint, size = 18.dp) },
          )
        },
      ) {
        LiuliMenuAction(
          "Save to library",
          icon = { tint -> CatalogIcon(CatalogIcons.Heart, tint = tint, size = 16.dp) },
        ) { ctx.onShowToast("Saved to library", LiuliToastKind.Success) }
        LiuliMenuAction(
          "Share",
          icon = { tint -> CatalogIcon(CatalogIcons.Share, tint = tint, size = 16.dp) },
        ) { ctx.onShowToast("Share sheet", LiuliToastKind.Info) }
        LiuliMenuAction(
          "Download",
          icon = { tint -> CatalogIcon(CatalogIcons.Download, tint = tint, size = 16.dp) },
        ) { ctx.onShowToast("Downloading…", LiuliToastKind.Info) }
        LiuliMenuSub(
          "Move to",
          icon = { tint -> CatalogIcon(CatalogIcons.Folder, tint = tint, size = 16.dp) },
        ) {
          LiuliMenuAction("Favourites") { ctx.onShowToast("Moved to Favourites", LiuliToastKind.Success) }
          LiuliMenuAction("Archive") { ctx.onShowToast("Moved to Archive", LiuliToastKind.Info) }
          LiuliMenuAction("New folder…") { ctx.onShowToast("Create new folder", LiuliToastKind.Info) }
        }
        LiuliMenuSeparator()
        LiuliMenuAction(
          "Delete",
          icon = { tint -> CatalogIcon(CatalogIcons.Trash2, tint = tint, size = 16.dp) },
          destructive = true,
        ) { ctx.onShowToast("Deleted", LiuliToastKind.Error) }
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Side",
        options = LiuliMenuSide.entries,
        selected = side,
        labelOf = { it.name },
        onSelect = { side = it },
      )
      LiuliPlaygroundOptionRow(
        label = "Tempo",
        options = listOf("Default", "Quick"),
        selected = if (quick) "Quick" else "Default",
        labelOf = { it },
        onSelect = { quick = it == "Quick" },
      )
    }

    LiuliDetailSection(
      title = "Options, Groups & Shortcuts",
      subtitle = "Checkboxes and radio choices keep the menu open so multiple view settings can be adjusted in one visit.",
    ) {
      var viewOpen by remember { mutableStateOf(false) }
      var showSidebar by remember { mutableStateOf(true) }
      var showPreview by remember { mutableStateOf(false) }
      var sortBy by remember { mutableStateOf("name") }

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 168.dp) {
        LiuliMenu(
          expanded = viewOpen,
          onExpandedChange = { viewOpen = it },
          minWidth = 224.dp,
          trigger = { _, onToggle ->
            LiuliMenuTrigger(
              label = "View",
              icon = { tint -> CatalogIcon(CatalogIcons.LayoutGrid, tint = tint, size = 16.dp) },
              onClick = onToggle,
            )
          },
        ) {
          LiuliMenuLabel("Show")
          LiuliMenuCheckboxItem("Sidebar", checked = showSidebar, onCheckedChange = { showSidebar = it })
          LiuliMenuCheckboxItem("Preview", checked = showPreview, onCheckedChange = { showPreview = it })
          LiuliMenuSeparator()
          LiuliMenuLabel("Sort by")
          LiuliMenuRadioItem("Name", selected = sortBy == "name", onSelect = { sortBy = "name" })
          LiuliMenuRadioItem("Date modified", selected = sortBy == "date", onSelect = { sortBy = "date" })
          LiuliMenuRadioItem("Size", selected = sortBy == "size", onSelect = { sortBy = "size" })
          LiuliMenuSeparator()
          LiuliMenuAction("Reset view", shortcut = "⌘0") {
            showSidebar = true
            showPreview = false
            sortBy = "name"
            ctx.onShowToast("View reset", LiuliToastKind.Info)
          }
        }
      }
    }

    LiuliDetailSection(
      title = "Four Buttons, Four Sides",
      subtitle = "Each directional trigger grows its glass menu onto its assigned side and auto-flips near viewport edges.",
    ) {
      var openSide by remember { mutableStateOf<LiuliMenuSide?>(null) }
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 196.dp) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LiuliMenu(
            expanded = openSide == LiuliMenuSide.Top,
            onExpandedChange = { openSide = if (it) LiuliMenuSide.Top else null },
            side = LiuliMenuSide.Top,
            trigger = { _, onToggle ->
              LiuliMenuTrigger(
                onClick = onToggle,
                icon = { tint -> CatalogIcon(CatalogIcons.ArrowUp, tint = tint, size = 18.dp) },
              )
            },
          ) {
            LiuliMenuAction("Rename") { ctx.onShowToast("Rename (Top)", LiuliToastKind.Info) }
            LiuliMenuAction("Duplicate") { ctx.onShowToast("Duplicate (Top)", LiuliToastKind.Info) }
            LiuliMenuAction("Archive") { ctx.onShowToast("Archive (Top)", LiuliToastKind.Info) }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LiuliMenu(
              expanded = openSide == LiuliMenuSide.Start,
              onExpandedChange = { openSide = if (it) LiuliMenuSide.Start else null },
              side = LiuliMenuSide.Start,
              trigger = { _, onToggle ->
                LiuliMenuTrigger(
                  onClick = onToggle,
                  icon = { tint -> CatalogIcon(CatalogIcons.ArrowLeft, tint = tint, size = 18.dp) },
                )
              },
            ) {
              LiuliMenuAction("Rename") { ctx.onShowToast("Rename (Start)", LiuliToastKind.Info) }
              LiuliMenuAction("Duplicate") { ctx.onShowToast("Duplicate (Start)", LiuliToastKind.Info) }
            }
            Spacer(Modifier.size(48.dp))
            LiuliMenu(
              expanded = openSide == LiuliMenuSide.End,
              onExpandedChange = { openSide = if (it) LiuliMenuSide.End else null },
              side = LiuliMenuSide.End,
              trigger = { _, onToggle ->
                LiuliMenuTrigger(
                  onClick = onToggle,
                  icon = { tint -> CatalogIcon(CatalogIcons.ArrowRight, tint = tint, size = 18.dp) },
                )
              },
            ) {
              LiuliMenuAction("Rename") { ctx.onShowToast("Rename (End)", LiuliToastKind.Info) }
              LiuliMenuAction("Duplicate") { ctx.onShowToast("Duplicate (End)", LiuliToastKind.Info) }
            }
          }
          LiuliMenu(
            expanded = openSide == LiuliMenuSide.Bottom,
            onExpandedChange = { openSide = if (it) LiuliMenuSide.Bottom else null },
            side = LiuliMenuSide.Bottom,
            trigger = { _, onToggle ->
              LiuliMenuTrigger(
                onClick = onToggle,
                icon = { tint -> CatalogIcon(CatalogIcons.ArrowDown, tint = tint, size = 18.dp) },
              )
            },
          ) {
            LiuliMenuAction("Rename") { ctx.onShowToast("Rename (Bottom)", LiuliToastKind.Info) }
            LiuliMenuAction("Duplicate") { ctx.onShowToast("Duplicate (Bottom)", LiuliToastKind.Info) }
            LiuliMenuAction("Archive") { ctx.onShowToast("Archive (Bottom)", LiuliToastKind.Info) }
          }
        }
      }
    }
  },
)

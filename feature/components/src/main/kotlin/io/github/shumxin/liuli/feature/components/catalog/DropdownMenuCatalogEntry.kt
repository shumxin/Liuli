package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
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
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupItem
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupSize
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownEntry
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownFrom
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownMenu
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownMenuTrigger
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownOver
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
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

internal fun dropdownMenuCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "dropdown-menu",
  indexLabel = "12",
  verb = "OPEN",
  name = "LiuliDropdownMenu",
  category = LiuliComponentCategory.Overlays,
  summary = "与触发按钮融为一体的液态玻璃命令菜单：支持颈部拉伸错峰展开（Stretch）、原位中心/边缘形变展开（Over Center / Edge）与 ButtonGroup 工具栏联结。",
  aligned = true,
  keywords = "dropdown menu open actions popup stretch morph over center edge button group destructive",
  useFor = listOf(
    "从按钮或工具栏的“更多（•••）”展开 3–6 个快捷上下文命令。",
    "需要区分普通命令与破坏性红字命令（如 Delete）的操作列表。",
  ),
  avoidFor = listOf(
    "表单单选值选择（请使用 LiuliSelect，它会保留当前选中值）。",
    "包含复选框、单选组或二级子菜单的完整菜单（请使用 LiuliMenu）。",
  ),
  specNotes = listOf(
    "Stretch Mode" to "over = null · 12dp gap · staggered item entrance",
    "Morph Mode" to "over = Center / Edge · unfolds over trigger (from = Top / Bottom)",
    "Surface" to "minWidth 176dp · rounded 24dp · 40dp items · 16dp item radius",
    "Destructive" to "Light #DC2626 / Dark #F87171 with hairline separator",
  ),
  preview = { ctx ->
    var open by remember { mutableStateOf(false) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliDropdownMenu(
        expanded = open,
        onExpandedChange = { open = it },
        entries = listOf(
          LiuliDropdownEntry.Action("rename", "Rename", glyph = "✎") {
            ctx.onShowToast("Rename", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("duplicate", "Duplicate", glyph = "⧉") {
            ctx.onShowToast("Duplicate", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("share", "Share", glyph = "↗") {
            ctx.onShowToast("Share", LiuliToastKind.Success)
          },
          LiuliDropdownEntry.Separator,
          LiuliDropdownEntry.Action("delete", "Delete", glyph = "⌫", destructive = true) {
            ctx.onShowToast("Deleted", LiuliToastKind.Error)
          },
        ),
      ) { _, onToggle ->
        LiuliDropdownMenuTrigger(
          label = "Actions",
          size = LiuliButtonSize.Lg,
          onClick = onToggle,
        )
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var heroOpen by remember { mutableStateOf(false) }
    var openingMode by remember { mutableStateOf("Stretch") }
    var fromMode by remember { mutableStateOf(LiuliDropdownFrom.Top) }
    var quickTempo by remember { mutableStateOf(false) }
    var lastAction by remember { mutableStateOf("Tap Actions to open") }

    val selectedOver = when (openingMode) {
      "Over Center" -> LiuliDropdownOver.Center
      "Over Edge" -> LiuliDropdownOver.Edge
      else -> null
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "$lastAction · Mode: $openingMode",
    ) {
      LiuliDropdownMenu(
        expanded = heroOpen,
        onExpandedChange = { heroOpen = it },
        over = selectedOver,
        from = fromMode,
        quick = quickTempo,
        entries = listOf(
          LiuliDropdownEntry.Action("rename", "Rename", glyph = "✎") {
            lastAction = "Ran Rename"
            ctx.onShowToast("Rename", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("duplicate", "Duplicate", glyph = "⧉") {
            lastAction = "Ran Duplicate"
            ctx.onShowToast("Duplicate", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("share", "Share", glyph = "↗") {
            lastAction = "Ran Share"
            ctx.onShowToast("Share", LiuliToastKind.Success)
          },
          LiuliDropdownEntry.Separator,
          LiuliDropdownEntry.Action("delete", "Delete", glyph = "⌫", destructive = true) {
            lastAction = "Ran Delete"
            ctx.onShowToast("Deleted", LiuliToastKind.Error)
          },
        ),
      ) { _, onToggle ->
        LiuliDropdownMenuTrigger(
          label = "Actions",
          size = LiuliButtonSize.Lg,
          onClick = onToggle,
        )
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Opening",
        options = listOf("Stretch", "Over Center", "Over Edge"),
        selected = openingMode,
        labelOf = { it },
        onSelect = { openingMode = it },
      )
      if (selectedOver != null) {
        LiuliPlaygroundOptionRow(
          label = "From",
          options = listOf("Top", "Bottom"),
          selected = if (fromMode == LiuliDropdownFrom.Top) "Top" else "Bottom",
          labelOf = { it },
          onSelect = { fromMode = if (it == "Top") LiuliDropdownFrom.Top else LiuliDropdownFrom.Bottom },
        )
      }
      LiuliPlaygroundOptionRow(
        label = "Tempo",
        options = listOf("Default", "Quick"),
        selected = if (quickTempo) "Quick" else "Default",
        labelOf = { it },
        onSelect = { quickTempo = it == "Quick" },
      )
    }

    LiuliDetailSection(
      title = "Out of a Button Group",
      subtitle = "Wrap the toolbar's More (•••) group with over = Center so the menu unfolds directly around it.",
    ) {
      var groupOpen by remember { mutableStateOf(false) }
      val colors = LiuliTheme.colors

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 196.dp) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LiuliButtonGroup(
              size = LiuliButtonGroupSize.Md,
              material = LiuliButtonMaterial.Tinted,
              containerColor = Color(0xFF171717),
              contentColor = Color.White,
            ) {
              LiuliButtonGroupItem(
                icon = { tint ->
                  BasicText("←", style = TextStyle(color = tint, fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                },
                contentDescription = "Back",
                onClick = { ctx.onShowToast("Back", LiuliToastKind.Info) },
              )
            }

            LiuliButtonGroup(size = LiuliButtonGroupSize.Md) {
              LiuliButtonGroupItem(
                text = "Archive",
                onClick = { ctx.onShowToast("Archived", LiuliToastKind.Success) },
              )
              LiuliButtonGroupItem(
                text = "Report",
                onClick = { ctx.onShowToast("Reported", LiuliToastKind.Warning) },
              )
            }

            LiuliButtonGroup(
              size = LiuliButtonGroupSize.Md,
              material = LiuliButtonMaterial.Clear,
            ) {
              LiuliButtonGroupItem(
                text = "Snooze",
                onClick = { ctx.onShowToast("Snoozed", LiuliToastKind.Info) },
              )
            }

            LiuliDropdownMenu(
              expanded = groupOpen,
              onExpandedChange = { groupOpen = it },
              over = LiuliDropdownOver.Center,
              alignment = Alignment.TopEnd,
              entries = listOf(
                LiuliDropdownEntry.Action("read", "Mark as read", glyph = "✉") {
                  ctx.onShowToast("Marked as read", LiuliToastKind.Info)
                },
                LiuliDropdownEntry.Action("label", "Add label", glyph = "⚑") {
                  ctx.onShowToast("Label added", LiuliToastKind.Info)
                },
                LiuliDropdownEntry.Action("mute", "Mute thread", glyph = "🔕") {
                  ctx.onShowToast("Thread muted", LiuliToastKind.Info)
                },
                LiuliDropdownEntry.Separator,
                LiuliDropdownEntry.Action("delete", "Delete", glyph = "⌫", destructive = true) {
                  ctx.onShowToast("Thread deleted", LiuliToastKind.Error)
                },
              ),
            ) { _, onToggle ->
              LiuliButtonGroup(size = LiuliButtonGroupSize.Md) {
                LiuliButtonGroupItem(
                  icon = { tint ->
                    BasicText("•••", style = TextStyle(color = tint, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                  },
                  contentDescription = "More",
                  onClick = onToggle,
                )
              }
            }
          }
        }
      }
    }
  },
)

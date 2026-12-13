package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliPopover
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverClose
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverCloseVariant
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverDescription
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverFrom
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverOver
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverTitle
import io.github.shumxin.liuli.core.designsystem.LiuliPopoverTrigger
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

internal fun popoverCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "popover",
  indexLabel = "13",
  verb = "UNFOLD",
  name = "LiuliPopover",
  category = LiuliComponentCategory.Overlays,
  summary = "由触发按钮就地展开的小型浮层卡片：按下后按钮原位化作 26dp 圆角磨砂面板，承载标题、说明与 Quiet / Solid 关闭操作，关闭时沿原路径折叠回按钮。",
  aligned = true,
  keywords = "popover unfold morph remind card overlay close quiet solid",
  useFor = listOf(
    "就地展示单个控件的补充信息或 2–4 个轻量选择（如提醒时间、颜色、简短确认）。",
    "内容归属于按钮本身、需要“从按钮展开又折回按钮”的一体化动效。",
  ),
  avoidFor = listOf(
    "纯动作命令列表（请使用 LiuliDropdownMenu）；表单单选值（请使用 LiuliSelect）。",
    "悬停提示 Tooltip（展开期间原按钮会隐藏，必须通过点击触发）。",
  ),
  specNotes = listOf(
    "Panel Geometry" to "288dp wide · 26dp radius · 16dp padding · 12dp gap",
    "Placement" to "over = Center (default) or Edge",
    "Motion" to "from = Bottom (default) or Top · Default / Quick tempo",
    "Close Actions" to "Quiet (10% tone fill) or Solid (high-contrast pill)",
  ),
  preview = { ctx ->
    var open by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }
    val options = remember {
      listOf(
        Triple("hour", "In an hour", "⏰"),
        Triple("tonight", "Tonight at 8", "☾"),
        Triple("tomorrow", "Tomorrow morning", "☀"),
      )
    }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliPopover(
        expanded = open,
        onExpandedChange = { open = it },
        trigger = { _, onToggle ->
          LiuliPopoverTrigger(
            label = options.firstOrNull { it.first == picked }?.second ?: "Remind me",
            leadingGlyph = "⏰",
            onClick = onToggle,
          )
        },
      ) {
        LiuliPopoverTitle("Remind me")
        LiuliPopoverDescription("We will send one notification, then leave you alone.")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          options.forEach { (id, label, glyph) ->
            LiuliPopoverClose(
              text = label,
              leadingGlyph = glyph,
              fillWidth = true,
              alignStart = true,
              onClick = {
                picked = id
                ctx.onShowToast("Reminder set: $label", LiuliToastKind.Success)
              },
            )
          }
        }
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var open by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }
    var over by remember { mutableStateOf(LiuliPopoverOver.Center) }
    var from by remember { mutableStateOf(LiuliPopoverFrom.Bottom) }
    var quick by remember { mutableStateOf(false) }

    val options = remember {
      listOf(
        Triple("hour", "In an hour", "⏰"),
        Triple("tonight", "Tonight at 8", "☾"),
        Triple("tomorrow", "Tomorrow morning", "☀"),
      )
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = picked?.let { id -> "Scheduled: ${options.first { it.first == id }.second}" }
        ?: "Tap Remind me to unfold popover",
    ) {
      LiuliPopover(
        expanded = open,
        onExpandedChange = { open = it },
        over = over,
        from = from,
        quick = quick,
        trigger = { _, onToggle ->
          LiuliPopoverTrigger(
            label = options.firstOrNull { it.first == picked }?.second ?: "Remind me",
            leadingGlyph = "⏰",
            onClick = onToggle,
          )
        },
      ) {
        LiuliPopoverTitle("Remind me")
        LiuliPopoverDescription("We will send one notification, then leave you alone.")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          options.forEach { (id, label, glyph) ->
            LiuliPopoverClose(
              text = label,
              leadingGlyph = glyph,
              fillWidth = true,
              alignStart = true,
              onClick = {
                picked = id
                ctx.onShowToast("Reminder set: $label", LiuliToastKind.Success)
              },
            )
          }
        }
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Over",
        options = listOf(LiuliPopoverOver.Center, LiuliPopoverOver.Edge),
        selected = over,
        labelOf = { it.name },
        onSelect = { over = it },
      )
      LiuliPlaygroundOptionRow(
        label = "From",
        options = listOf(LiuliPopoverFrom.Bottom, LiuliPopoverFrom.Top),
        selected = from,
        labelOf = { it.name },
        onSelect = { from = it },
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
      title = "Quiet & Solid Actions",
      subtitle = "Pair a quiet cancel pill with a solid primary close action for lightweight confirmations.",
    ) {
      var shareOpen by remember { mutableStateOf(false) }
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 168.dp) {
        LiuliPopover(
          expanded = shareOpen,
          onExpandedChange = { shareOpen = it },
          over = LiuliPopoverOver.Edge,
          from = LiuliPopoverFrom.Top,
          trigger = { _, onToggle ->
            LiuliPopoverTrigger(
              label = "Publish snapshot",
              leadingGlyph = "↗",
              onClick = onToggle,
            )
          },
        ) {
          LiuliPopoverTitle("Publish snapshot?")
          LiuliPopoverDescription("Anyone with the preview link will see this version.")
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LiuliPopoverClose(
              text = "Cancel",
              variant = LiuliPopoverCloseVariant.Quiet,
              modifier = Modifier.weight(1f),
            )
            LiuliPopoverClose(
              text = "Publish",
              variant = LiuliPopoverCloseVariant.Solid,
              modifier = Modifier.weight(1f),
              onClick = { ctx.onShowToast("Snapshot published", LiuliToastKind.Success) },
            )
          }
        }
      }
    }
  },
)

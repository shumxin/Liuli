package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
        "hour" to "In an hour",
        "tonight" to "Tonight at 8",
        "tomorrow" to "Tomorrow morning",
      )
    }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliPopover(
        expanded = open,
        onExpandedChange = { open = it },
        trigger = { _, onToggle ->
          LiuliPopoverTrigger(
            label = options.firstOrNull { it.first == picked }?.second ?: "Remind me",
            leadingIcon = { PopoverReminderIcon(picked ?: "hour", it) },
            onClick = onToggle,
          )
        },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          LiuliPopoverTitle("Remind me")
          LiuliPopoverDescription("We will send one notification, then leave you alone.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          options.forEach { (id, label) ->
            LiuliPopoverClose(
              text = label,
              leadingIcon = { PopoverReminderIcon(id, it) },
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
        "hour" to "In an hour",
        "tonight" to "Tonight at 8",
        "tomorrow" to "Tomorrow morning",
      )
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = picked?.let { id -> "Scheduled: ${options.first { it.first == id }.second}" }
        ?: "Tap Remind me · Over ${over.name} · From ${from.name}",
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
            leadingIcon = { PopoverReminderIcon(picked ?: "hour", it) },
            animateTextSwap = true,
            onClick = onToggle,
          )
        },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          LiuliPopoverTitle("Remind me")
          LiuliPopoverDescription("We will send one notification, then leave you alone.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          options.forEach { (id, label) ->
            LiuliPopoverClose(
              text = label,
              leadingIcon = { PopoverReminderIcon(id, it) },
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
              leadingIcon = { PopoverArrowUpRightIcon(it) },
              onClick = onToggle,
            )
          },
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LiuliPopoverTitle("Publish snapshot?")
            LiuliPopoverDescription("Anyone with the preview link will see this version.")
          }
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

@Composable
private fun PopoverReminderIcon(id: String, tint: Color) {
  when (id) {
    "tonight" -> PopoverMoonIcon(tint)
    "tomorrow" -> PopoverSunriseIcon(tint)
    else -> PopoverAlarmIcon(tint)
  }
}

@Composable
private fun PopoverAlarmIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      // Clock face
      drawCircle(tint, radius = size.minDimension * 0.31f, center = Offset(w * 0.50f, h * 0.54f), style = stroke)
      // Hands
      val hands = Path().apply {
        moveTo(w * 0.50f, h * 0.39f)
        lineTo(w * 0.50f, h * 0.54f)
        lineTo(w * 0.61f, h * 0.61f)
      }
      drawPath(hands, tint, style = stroke)
      // Top bells
      drawLine(tint, Offset(w * 0.16f, h * 0.30f), Offset(w * 0.30f, h * 0.18f), sw, StrokeCap.Round)
      drawLine(tint, Offset(w * 0.84f, h * 0.30f), Offset(w * 0.70f, h * 0.18f), sw, StrokeCap.Round)
      // Bottom feet
      drawLine(tint, Offset(w * 0.28f, h * 0.77f), Offset(w * 0.20f, h * 0.86f), sw, StrokeCap.Round)
      drawLine(tint, Offset(w * 0.72f, h * 0.77f), Offset(w * 0.80f, h * 0.86f), sw, StrokeCap.Round)
    }
  }
}

@Composable
private fun PopoverMoonIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val crescent = Path().apply {
        moveTo(w * 0.58f, h * 0.18f)
        cubicTo(w * 0.28f, h * 0.20f, w * 0.18f, h * 0.50f, w * 0.34f, h * 0.72f)
        cubicTo(w * 0.48f, h * 0.88f, w * 0.76f, h * 0.82f, w * 0.84f, h * 0.60f)
        cubicTo(w * 0.66f, h * 0.66f, w * 0.48f, h * 0.52f, w * 0.52f, h * 0.34f)
        cubicTo(w * 0.53f, h * 0.28f, w * 0.55f, h * 0.22f, w * 0.58f, h * 0.18f)
        close()
      }
      drawPath(crescent, tint, style = stroke)
    }
  }
}

@Composable
private fun PopoverSunriseIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      // Horizon lines
      drawLine(tint, Offset(w * 0.14f, h * 0.78f), Offset(w * 0.86f, h * 0.78f), sw, StrokeCap.Round)
      drawLine(tint, Offset(w * 0.32f, h * 0.90f), Offset(w * 0.68f, h * 0.90f), sw, StrokeCap.Round)
      // Rising half-sun arc
      val arc = Path().apply {
        moveTo(w * 0.30f, h * 0.76f)
        cubicTo(w * 0.30f, h * 0.52f, w * 0.70f, h * 0.52f, w * 0.70f, h * 0.76f)
      }
      drawPath(arc, tint, style = stroke)
      // Upward arrow / rays
      drawLine(tint, Offset(w * 0.50f, h * 0.44f), Offset(w * 0.50f, h * 0.16f), sw, StrokeCap.Round)
      val head = Path().apply {
        moveTo(w * 0.38f, h * 0.28f)
        lineTo(w * 0.50f, h * 0.16f)
        lineTo(w * 0.62f, h * 0.28f)
      }
      drawPath(head, tint, style = stroke)
      drawLine(tint, Offset(w * 0.20f, h * 0.54f), Offset(w * 0.26f, h * 0.60f), sw, StrokeCap.Round)
      drawLine(tint, Offset(w * 0.80f, h * 0.54f), Offset(w * 0.74f, h * 0.60f), sw, StrokeCap.Round)
    }
  }
}

@Composable
private fun PopoverArrowUpRightIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val sw = size.minDimension * 0.12f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      drawLine(tint, Offset(w * 0.24f, h * 0.76f), Offset(w * 0.76f, h * 0.24f), sw, StrokeCap.Round)
      val head = Path().apply {
        moveTo(w * 0.34f, h * 0.24f)
        lineTo(w * 0.76f, h * 0.24f)
        lineTo(w * 0.76f, h * 0.66f)
      }
      drawPath(head, tint, style = stroke)
    }
  }
}

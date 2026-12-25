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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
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
        over = LiuliDropdownOver.Center,
        entries = listOf(
          LiuliDropdownEntry.Action("rename", "Rename", leadingIcon = { DropdownPencilIcon(it) }) {
            ctx.onShowToast("Rename", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("duplicate", "Duplicate", leadingIcon = { DropdownDuplicateIcon(it) }) {
            ctx.onShowToast("Duplicate", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("share", "Share", leadingIcon = { DropdownShareIcon(it) }) {
            ctx.onShowToast("Share", LiuliToastKind.Success)
          },
          LiuliDropdownEntry.Separator,
          LiuliDropdownEntry.Action("delete", "Delete", leadingIcon = { DropdownTrashIcon(it) }, destructive = true) {
            ctx.onShowToast("Deleted", LiuliToastKind.Error)
          },
        ),
      ) { _, onToggle ->
        LiuliDropdownMenuTrigger(
          label = "Options",
          size = LiuliButtonSize.Lg,
          onClick = onToggle,
        )
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var heroOpen by remember { mutableStateOf(false) }
    var openingMode by remember { mutableStateOf("Over Center") }
    var fromMode by remember { mutableStateOf(LiuliDropdownFrom.Top) }
    var quickTempo by remember { mutableStateOf(false) }
    var lastAction by remember { mutableStateOf("Tap Options to open") }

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
          LiuliDropdownEntry.Action("rename", "Rename", leadingIcon = { DropdownPencilIcon(it) }) {
            lastAction = "Ran Rename"
            ctx.onShowToast("Rename", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("duplicate", "Duplicate", leadingIcon = { DropdownDuplicateIcon(it) }) {
            lastAction = "Ran Duplicate"
            ctx.onShowToast("Duplicate", LiuliToastKind.Info)
          },
          LiuliDropdownEntry.Action("share", "Share", leadingIcon = { DropdownShareIcon(it) }) {
            lastAction = "Ran Share"
            ctx.onShowToast("Share", LiuliToastKind.Success)
          },
          LiuliDropdownEntry.Separator,
          LiuliDropdownEntry.Action("delete", "Delete", leadingIcon = { DropdownTrashIcon(it) }, destructive = true) {
            lastAction = "Ran Delete"
            ctx.onShowToast("Deleted", LiuliToastKind.Error)
          },
        ),
      ) { _, onToggle ->
        LiuliDropdownMenuTrigger(
          label = "Options",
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
                icon = { tint -> DropdownBackArrowIcon(tint) },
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
                LiuliDropdownEntry.Action("read", "Mark as read", leadingIcon = { DropdownMailIcon(it) }) {
                  ctx.onShowToast("Marked as read", LiuliToastKind.Info)
                },
                LiuliDropdownEntry.Action("label", "Add label", leadingIcon = { DropdownTagIcon(it) }) {
                  ctx.onShowToast("Label added", LiuliToastKind.Info)
                },
                LiuliDropdownEntry.Action("mute", "Mute thread", leadingIcon = { DropdownMuteIcon(it) }) {
                  ctx.onShowToast("Thread muted", LiuliToastKind.Info)
                },
                LiuliDropdownEntry.Separator,
                LiuliDropdownEntry.Action("delete", "Delete", leadingIcon = { DropdownTrashIcon(it) }, destructive = true) {
                  ctx.onShowToast("Thread deleted", LiuliToastKind.Error)
                },
              ),
            ) { _, onToggle ->
              LiuliButtonGroup(size = LiuliButtonGroupSize.Md) {
                LiuliButtonGroupItem(
                  icon = { tint -> DropdownEllipsisIcon(tint) },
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

@Composable
private fun DropdownPencilIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val body = Path().apply {
        moveTo(size.width * 0.68f, size.height * 0.16f)
        lineTo(size.width * 0.84f, size.height * 0.32f)
        lineTo(size.width * 0.34f, size.height * 0.82f)
        lineTo(size.width * 0.14f, size.height * 0.86f)
        lineTo(size.width * 0.18f, size.height * 0.66f)
        close()
      }
      drawPath(body, tint, style = stroke)
      drawLine(
        color = tint,
        start = Offset(size.width * 0.56f, size.height * 0.28f),
        end = Offset(size.width * 0.72f, size.height * 0.44f),
        strokeWidth = sw,
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
private fun DropdownDuplicateIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val r = CornerRadius(size.minDimension * 0.14f)
      // Front card
      drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.34f, size.height * 0.34f),
        size = Size(size.width * 0.50f, size.height * 0.50f),
        cornerRadius = r,
        style = stroke,
      )
      // Back card top/left L-bracket
      val back = Path().apply {
        moveTo(size.width * 0.34f, size.height * 0.66f)
        lineTo(size.width * 0.22f, size.height * 0.66f)
        quadraticBezierTo(size.width * 0.16f, size.height * 0.66f, size.width * 0.16f, size.height * 0.60f)
        lineTo(size.width * 0.16f, size.height * 0.22f)
        quadraticBezierTo(size.width * 0.16f, size.height * 0.16f, size.width * 0.22f, size.height * 0.16f)
        lineTo(size.width * 0.60f, size.height * 0.16f)
        quadraticBezierTo(size.width * 0.66f, size.height * 0.16f, size.width * 0.66f, size.height * 0.22f)
        lineTo(size.width * 0.66f, size.height * 0.34f)
      }
      drawPath(back, tint, style = stroke)
    }
  }
}

@Composable
private fun DropdownShareIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      // Upward arrow
      drawLine(
        color = tint,
        start = Offset(size.width * 0.50f, size.height * 0.62f),
        end = Offset(size.width * 0.50f, size.height * 0.16f),
        strokeWidth = sw,
        cap = StrokeCap.Round,
      )
      val head = Path().apply {
        moveTo(size.width * 0.32f, size.height * 0.34f)
        lineTo(size.width * 0.50f, size.height * 0.16f)
        lineTo(size.width * 0.68f, size.height * 0.34f)
      }
      drawPath(head, tint, style = stroke)
      // Open tray
      val tray = Path().apply {
        moveTo(size.width * 0.20f, size.height * 0.52f)
        lineTo(size.width * 0.20f, size.height * 0.78f)
        quadraticBezierTo(size.width * 0.20f, size.height * 0.84f, size.width * 0.26f, size.height * 0.84f)
        lineTo(size.width * 0.74f, size.height * 0.84f)
        quadraticBezierTo(size.width * 0.80f, size.height * 0.84f, size.width * 0.80f, size.height * 0.78f)
        lineTo(size.width * 0.80f, size.height * 0.52f)
      }
      drawPath(tray, tint, style = stroke)
    }
  }
}

@Composable
private fun DropdownTrashIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      // Lid
      drawLine(
        color = tint,
        start = Offset(size.width * 0.18f, size.height * 0.28f),
        end = Offset(size.width * 0.82f, size.height * 0.28f),
        strokeWidth = sw,
        cap = StrokeCap.Round,
      )
      val handle = Path().apply {
        moveTo(size.width * 0.38f, size.height * 0.28f)
        lineTo(size.width * 0.38f, size.height * 0.18f)
        lineTo(size.width * 0.62f, size.height * 0.18f)
        lineTo(size.width * 0.62f, size.height * 0.28f)
      }
      drawPath(handle, tint, style = stroke)
      // Can body
      val can = Path().apply {
        moveTo(size.width * 0.26f, size.height * 0.28f)
        lineTo(size.width * 0.30f, size.height * 0.80f)
        quadraticBezierTo(size.width * 0.31f, size.height * 0.86f, size.width * 0.37f, size.height * 0.86f)
        lineTo(size.width * 0.63f, size.height * 0.86f)
        quadraticBezierTo(size.width * 0.69f, size.height * 0.86f, size.width * 0.70f, size.height * 0.80f)
        lineTo(size.width * 0.74f, size.height * 0.28f)
      }
      drawPath(can, tint, style = stroke)
      drawLine(tint, Offset(size.width * 0.43f, size.height * 0.44f), Offset(size.width * 0.43f, size.height * 0.70f), sw, StrokeCap.Round)
      drawLine(tint, Offset(size.width * 0.57f, size.height * 0.44f), Offset(size.width * 0.57f, size.height * 0.70f), sw, StrokeCap.Round)
    }
  }
}

@Composable
private fun DropdownBackArrowIcon(tint: Color) {
  Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      drawLine(tint, Offset(size.width * 0.78f, size.height * 0.50f), Offset(size.width * 0.24f, size.height * 0.50f), sw, StrokeCap.Round)
      val head = Path().apply {
        moveTo(size.width * 0.46f, size.height * 0.26f)
        lineTo(size.width * 0.22f, size.height * 0.50f)
        lineTo(size.width * 0.46f, size.height * 0.74f)
      }
      drawPath(head, tint, style = stroke)
    }
  }
}

@Composable
private fun DropdownEllipsisIcon(tint: Color) {
  Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val r = size.minDimension * 0.085f
      val cy = size.height * 0.50f
      drawCircle(tint, radius = r, center = Offset(size.width * 0.22f, cy))
      drawCircle(tint, radius = r, center = Offset(size.width * 0.50f, cy))
      drawCircle(tint, radius = r, center = Offset(size.width * 0.78f, cy))
    }
  }
}

@Composable
private fun DropdownMailIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.14f, size.height * 0.24f),
        size = Size(size.width * 0.72f, size.height * 0.52f),
        cornerRadius = CornerRadius(size.minDimension * 0.12f),
        style = stroke,
      )
      val flap = Path().apply {
        moveTo(size.width * 0.18f, size.height * 0.30f)
        lineTo(size.width * 0.50f, size.height * 0.54f)
        lineTo(size.width * 0.82f, size.height * 0.30f)
      }
      drawPath(flap, tint, style = stroke)
    }
  }
}

@Composable
private fun DropdownTagIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val tag = Path().apply {
        moveTo(size.width * 0.18f, size.height * 0.18f)
        lineTo(size.width * 0.48f, size.height * 0.18f)
        lineTo(size.width * 0.84f, size.height * 0.54f)
        lineTo(size.width * 0.54f, size.height * 0.84f)
        lineTo(size.width * 0.18f, size.height * 0.48f)
        close()
      }
      drawPath(tag, tint, style = stroke)
      drawCircle(tint, radius = size.minDimension * 0.065f, center = Offset(size.width * 0.34f, size.height * 0.34f))
    }
  }
}

@Composable
private fun DropdownMuteIcon(tint: Color) {
  Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sw = size.minDimension * 0.11f
      val stroke = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val bell = Path().apply {
        moveTo(size.width * 0.24f, size.height * 0.68f)
        lineTo(size.width * 0.76f, size.height * 0.68f)
        lineTo(size.width * 0.70f, size.height * 0.46f)
        cubicTo(size.width * 0.70f, size.height * 0.24f, size.width * 0.30f, size.height * 0.24f, size.width * 0.30f, size.height * 0.46f)
        close()
      }
      drawPath(bell, tint, style = stroke)
      drawLine(tint, Offset(size.width * 0.18f, size.height * 0.18f), Offset(size.width * 0.82f, size.height * 0.82f), sw, StrokeCap.Round)
    }
  }
}

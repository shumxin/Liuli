package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupItem
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupOrientation
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupSeparator
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupSize
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroupText
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownEntry
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownMenu
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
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
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons

internal fun buttonGroupCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "button-group",
  indexLabel = "07",
  verb = "SHARE",
  name = "LiuliButtonGroup",
  category = LiuliComponentCategory.Actions,
  summary = "将 2–5 个关联动作收纳在同一块液态玻璃体内：子项为无玻璃的纯按钮，按下任一项整块玻璃联动响应，支持图标展开文案、分隔线与竖向地图控件。",
  aligned = true,
  keywords = "button group toolbar split share separator reveal vertical map actions",
  useFor = listOf(
    "2 到 5 个紧密关联的操作组合成工具栏、拆分按钮（Follow | ⌄）或地图缩放控制条。",
    "通过外层 8dp 间距分离主从玻璃组（如独立返回钮 + 关联操作组）。",
  ),
  avoidFor = listOf(
    "在 LiuliButtonGroup 内部嵌套 LiuliButton（玻璃套玻璃会破坏光学折射与层级）。",
    "互斥状态切换（请用 LiuliTabs）。",
  ),
  specNotes = listOf(
    "Total Row Height" to "Sm 32 · Md 40 · Lg 48 dp",
    "Default Look" to "Tinted white glass (or Clear)",
    "Icon Reveal" to "320 ms expand · 1200 ms hold",
    "Vertical Corners" to "Concentric 16 / 20 / 24 dp",
  ),
  preview = { ctx ->
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Grid,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      ButtonGroupPreviewToolbar(
        ctx = ctx,
        size = LiuliButtonGroupSize.Md,
      )
    }
  },
  detailContent = { ctx ->
    ButtonGroupDetailShowcase(ctx)
  },
)

@Composable
private fun ButtonGroupPreviewToolbar(
  ctx: LiuliDetailContext,
  size: LiuliButtonGroupSize,
  primaryMaterial: LiuliButtonMaterial = LiuliButtonMaterial.Tinted,
  primaryColor: Color = Color.White,
  orientation: LiuliButtonGroupOrientation = LiuliButtonGroupOrientation.Horizontal,
  enabled: Boolean = true,
) {
  val colors = LiuliTheme.colors
  var moreOpen by remember { mutableStateOf(false) }

  val moreEntries = remember(ctx) {
    listOf(
      LiuliDropdownEntry.Action(
        id = "read",
        label = "Mark as read",
        leadingIcon = { tint -> CatalogIcon(CatalogIcons.Check, tint = tint, size = 16.dp) },
        onSelect = { ctx.onShowToast("Marked as read", LiuliToastKind.Info) },
      ),
      LiuliDropdownEntry.Action(
        id = "label",
        label = "Add label",
        leadingIcon = { tint -> CatalogIcon(CatalogIcons.Hash, tint = tint, size = 16.dp) },
        onSelect = { ctx.onShowToast("Label picker opened", LiuliToastKind.Info) },
      ),
      LiuliDropdownEntry.Action(
        id = "mute",
        label = "Mute thread",
        leadingIcon = { tint -> CatalogIcon(CatalogIcons.Ban, tint = tint, size = 16.dp) },
        onSelect = { ctx.onShowToast("Thread muted", LiuliToastKind.Warning) },
      ),
      LiuliDropdownEntry.Separator,
      LiuliDropdownEntry.Action(
        id = "delete",
        label = "Delete",
        leadingIcon = { tint -> CatalogIcon(CatalogIcons.Trash2, tint = tint, size = 16.dp) },
        destructive = true,
        onSelect = { ctx.onShowToast("Message deleted", LiuliToastKind.Error) },
      ),
    )
  }

  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (orientation == LiuliButtonGroupOrientation.Horizontal) {
      // 1. Dark obsidian Back pill (taps to expand "Back" inside the dark glass body)
      LiuliButtonGroup(
        size = size,
        material = LiuliButtonMaterial.Tinted,
        containerColor = if (colors.isDark) Color.White else Color(0xFF171717),
        enabled = enabled,
      ) {
        LiuliButtonGroupItem(
          icon = { GroupBackIcon(it) },
          reveal = "Back",
          onClick = { ctx.onShowToast("Navigated back", LiuliToastKind.Info) },
        )
      }
    }

    // 2. Shared Archive + Report pill with crisp leading icons
    LiuliButtonGroup(
      orientation = orientation,
      size = size,
      material = primaryMaterial,
      containerColor = primaryColor,
      enabled = enabled,
    ) {
      LiuliButtonGroupItem(
        text = "Archive",
        icon = { GroupArchiveIcon(it) },
        onClick = { ctx.onShowToast("Message archived", LiuliToastKind.Success) },
      )
      LiuliButtonGroupItem(
        text = "Report",
        icon = { GroupFlagIcon(it) },
        onClick = { ctx.onShowToast("Reported spam", LiuliToastKind.Warning) },
      )
    }

    if (orientation == LiuliButtonGroupOrientation.Horizontal) {
      // 3. Clear glass Snooze icon (refracts the grid behind it, taps to expand "Snooze")
      LiuliButtonGroup(
        size = size,
        material = LiuliButtonMaterial.Clear,
        tint = 0.6f,
        enabled = enabled,
      ) {
        LiuliButtonGroupItem(
          icon = { GroupClockIcon(it) },
          reveal = "Snooze",
          onClick = { ctx.onShowToast("Snoozed until tomorrow", LiuliToastKind.Info) },
        )
      }

      // 4. White tinted More (...) circle triggering a real LiuliDropdownMenu
      LiuliDropdownMenu(
        expanded = moreOpen,
        onExpandedChange = { moreOpen = it },
        entries = moreEntries,
        alignment = Alignment.TopEnd,
        trigger = { _, onToggle ->
          LiuliButtonGroup(
            size = size,
            material = LiuliButtonMaterial.Tinted,
            containerColor = Color.White,
            enabled = enabled,
          ) {
            LiuliButtonGroupItem(
              icon = { GroupMoreIcon(it) },
              contentDescription = "More actions",
              onClick = onToggle,
            )
          }
        },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonGroupDetailShowcase(ctx: LiuliDetailContext) {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
  var material by remember { mutableStateOf(LiuliButtonMaterial.Tinted) }
  var orientation by remember { mutableStateOf(LiuliButtonGroupOrientation.Horizontal) }
  var size by remember { mutableStateOf(LiuliButtonGroupSize.Md) }
  var swatchIdx by remember { mutableIntStateOf(0) }
  var enabled by remember { mutableStateOf(true) }

  val swatches = remember(colors.isDark) {
    listOf(
      "White" to Color.White,
      "Blue" to Color(0xFF2563EB),
      "Emerald" to Color(0xFF059669),
      "Obsidian" to Color(0xFF171717),
      "Rose" to Color(0xFFE11D48),
    )
  }

  // 1. Hero Stage: Full 4-control reference toolbar (Back + Archive/Report + Clear Snooze + More menu)
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Obsidian Back · Shared Archive & Report · Clear Snooze · More menu",
  ) {
    ButtonGroupPreviewToolbar(
      ctx = ctx,
      size = size,
      primaryMaterial = material,
      primaryColor = swatches[swatchIdx].second,
      orientation = orientation,
      enabled = enabled,
    )
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Material",
      options = LiuliButtonMaterial.entries,
      selected = material,
      labelOf = { it.name },
      onSelect = { material = it },
    )

    LiuliPlaygroundOptionRow(
      label = "Orientation",
      options = LiuliButtonGroupOrientation.entries,
      selected = orientation,
      labelOf = { it.name },
      onSelect = { orientation = it },
    )

    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliButtonGroupSize.entries,
      selected = size,
      labelOf = { "${it.name} (${(it.itemHeight + it.bodyPadding * 2).value.toInt()}dp)" },
      onSelect = { size = it },
    )

    if (material == LiuliButtonMaterial.Tinted) {
      LiuliColorSwatchRow(
        label = "Glass Colour",
        swatches = swatches,
        selectedIndex = swatchIdx,
        onSelect = { swatchIdx = it },
      )
    }

    LiuliPlaygroundSwitchRow(
      label = "Enabled",
      checked = enabled,
      onCheckedChange = { enabled = it },
    )
  }

  // 3. Tinted, Split, Text & Sizes
  LiuliDetailSection(
    title = "Tinted, Split, Text & Sizes",
    subtitle = "Split button, static branch text + action, and Sm / Md / Lg emerald scale.",
  ) {
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 232.dp) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Split button
          LiuliButtonGroup(size = LiuliButtonGroupSize.Lg, containerColor = Color(0xFF2563EB)) {
            LiuliButtonGroupItem(text = "Follow", onClick = { ctx.onShowToast("Followed", LiuliToastKind.Success) })
            LiuliButtonGroupSeparator()
            LiuliButtonGroupItem(
              icon = { GroupChevronDownIcon(it) },
              contentDescription = "Follow options",
              onClick = { ctx.onShowToast("Follow options", LiuliToastKind.Info) },
            )
          }

          // Text + Action group
          LiuliButtonGroup(
            size = LiuliButtonGroupSize.Lg,
            containerColor = if (colors.isDark) Color.White else Color(0xFF171717),
          ) {
            LiuliButtonGroupText(text = "main", icon = { GroupBranchIcon(it) })
            LiuliButtonGroupSeparator()
            LiuliButtonGroupItem(
              text = "Copy",
              icon = { GroupCopyIcon(it) },
              onClick = { ctx.onShowToast("Copied branch name", LiuliToastKind.Success) },
            )
          }
        }

        // Sm / Md / Lg emerald scale
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          LiuliButtonGroupSize.entries.forEach { sz ->
            LiuliButtonGroup(size = sz, containerColor = Color(0xFF059669)) {
              LiuliButtonGroupItem(text = "Cut", onClick = { ctx.onShowToast("Cut (${sz.name})", LiuliToastKind.Info) })
              LiuliButtonGroupItem(text = "Copy", onClick = { ctx.onShowToast("Copy (${sz.name})", LiuliToastKind.Info) })
              LiuliButtonGroupItem(text = "Paste", onClick = { ctx.onShowToast("Paste (${sz.name})", LiuliToastKind.Info) })
            }
          }
        }
      }
    }
  }

  // 4. Vertical Map Controls
  LiuliDetailSection(
    title = "Vertical Map Controls",
    subtitle = "Stacked items with horizontal separator and concentric outer corners over a styled map.",
  ) {
    var zoom by remember { mutableIntStateOf(3) }
    val mapBackdrop = rememberLiuliBackdropState()
    val mapBase = if (colors.isDark) Color(0xFF292524) else Color(0xFFE7E5E4)
    val mapBlock = if (colors.isDark) Color(0xFF44403C) else Color(0xFFD6D3D1)
    val mapRoad = if (colors.isDark) Color(0xFF57534E) else Color.White

    LiuliBackdropHost(
      backdrop = mapBackdrop,
      modifier = Modifier
        .fillMaxWidth()
        .height(268.dp)
        .clip(ContinuousRoundedCornerShape(26.dp)),
      content = {
        Box(modifier = Modifier.fillMaxSize().background(mapBase)) {
          // Water & park blocks
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .size(width = 180.dp, height = 94.dp)
              .background(if (colors.isDark) Color(0xFF0369A1) else Color(0xFF38BDF8)),
          )
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .offset(x = (-74).dp)
              .size(width = 136.dp, height = 120.dp)
              .background(if (colors.isDark) Color(0xFF047857) else Color(0xFF34D399)),
          )
          Box(
            modifier = Modifier
              .offset(x = 22.dp, y = 24.dp)
              .size(width = 130.dp, height = 80.dp)
              .clip(ContinuousRoundedCornerShape(12.dp))
              .background(mapBlock),
          )
          Box(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .offset(x = 22.dp, y = (-24).dp)
              .size(width = 96.dp, height = 96.dp)
              .clip(ContinuousRoundedCornerShape(12.dp))
              .background(mapBlock),
          )
          Box(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .offset(x = 132.dp, y = (-24).dp)
              .size(width = 80.dp, height = 96.dp)
              .clip(ContinuousRoundedCornerShape(12.dp))
              .background(if (colors.isDark) Color(0xFFD97706) else Color(0xFFFCD34D)),
          )
          // Roads
          Box(modifier = Modifier.fillMaxWidth().offset(y = 122.dp).height(16.dp).background(mapRoad))
          Box(modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-54).dp).fillMaxHeight().width(16.dp).background(mapRoad))
          // Zoom label
          BasicText(
            text = "Zoom $zoom",
            modifier = Modifier.padding(start = 34.dp, top = 36.dp),
            style = TextStyle(
              color = if (colors.isDark) Color(0xFFA8A29E) else Color(0xFF78716C),
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
        }
      },
      overlay = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(end = 22.dp),
          contentAlignment = Alignment.CenterEnd,
        ) {
          LiuliButtonGroup(
            orientation = LiuliButtonGroupOrientation.Vertical,
            size = LiuliButtonGroupSize.Lg,
          ) {
            LiuliButtonGroupItem(
              icon = { GroupPlusIcon(it) },
              enabled = zoom < 5,
              contentDescription = "Zoom in",
              onClick = { zoom = (zoom + 1).coerceAtMost(5) },
            )
            LiuliButtonGroupItem(
              icon = { GroupMinusIcon(it) },
              enabled = zoom > 1,
              contentDescription = "Zoom out",
              onClick = { zoom = (zoom - 1).coerceAtLeast(1) },
            )
            LiuliButtonGroupSeparator()
            LiuliButtonGroupItem(
              icon = { GroupLocateIcon(it) },
              contentDescription = "My location",
              onClick = { ctx.onShowToast("Centered on location (Zoom $zoom)", LiuliToastKind.Info) },
            )
          }
        }
      },
    )
  }
}

@Composable
private fun GroupBackIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.12f
    val p = Path().apply {
      moveTo(size.width * 0.78f, size.height * 0.50f)
      lineTo(size.width * 0.24f, size.height * 0.50f)
      moveTo(size.width * 0.46f, size.height * 0.26f)
      lineTo(size.width * 0.22f, size.height * 0.50f)
      lineTo(size.width * 0.46f, size.height * 0.74f)
    }
    drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun GroupMoreIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val r = size.minDimension * 0.085f
    listOf(0.24f, 0.50f, 0.76f).forEach { x ->
      drawCircle(tint, radius = r, center = Offset(size.width * x, size.height * 0.50f))
    }
  }
}

@Composable
private fun GroupChevronDownIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.12f
    val p = Path().apply {
      moveTo(size.width * 0.24f, size.height * 0.38f)
      lineTo(size.width * 0.50f, size.height * 0.64f)
      lineTo(size.width * 0.76f, size.height * 0.38f)
    }
    drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun GroupBranchIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val r = size.minDimension * 0.11f
    drawCircle(tint, r, Offset(size.width * 0.30f, size.height * 0.24f), style = Stroke(sw))
    drawCircle(tint, r, Offset(size.width * 0.30f, size.height * 0.76f), style = Stroke(sw))
    drawCircle(tint, r, Offset(size.width * 0.72f, size.height * 0.32f), style = Stroke(sw))
    drawLine(tint, Offset(size.width * 0.30f, size.height * 0.36f), Offset(size.width * 0.30f, size.height * 0.64f), sw, StrokeCap.Round)
    val curve = Path().apply {
      moveTo(size.width * 0.72f, size.height * 0.44f)
      quadraticBezierTo(size.width * 0.72f, size.height * 0.64f, size.width * 0.41f, size.height * 0.70f)
    }
    drawPath(curve, tint, style = Stroke(sw, cap = StrokeCap.Round))
  }
}

@Composable
private fun GroupCopyIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val cr = CornerRadius(size.minDimension * 0.10f)
    drawRoundRect(tint, Offset(size.width * 0.34f, size.height * 0.34f), Size(size.width * 0.50f, size.height * 0.50f), cr, style = Stroke(sw))
    val back = Path().apply {
      moveTo(size.width * 0.24f, size.height * 0.64f)
      lineTo(size.width * 0.18f, size.height * 0.64f)
      lineTo(size.width * 0.18f, size.height * 0.18f)
      lineTo(size.width * 0.64f, size.height * 0.18f)
      lineTo(size.width * 0.64f, size.height * 0.24f)
    }
    drawPath(back, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun GroupPlusIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.12f
    drawLine(tint, Offset(size.width * 0.50f, size.height * 0.22f), Offset(size.width * 0.50f, size.height * 0.78f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.22f, size.height * 0.50f), Offset(size.width * 0.78f, size.height * 0.50f), sw, StrokeCap.Round)
  }
}

@Composable
private fun GroupMinusIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.12f
    drawLine(tint, Offset(size.width * 0.22f, size.height * 0.50f), Offset(size.width * 0.78f, size.height * 0.50f), sw, StrokeCap.Round)
  }
}

@Composable
private fun GroupLocateIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    drawCircle(tint, size.minDimension * 0.26f, style = Stroke(sw))
    drawCircle(tint, size.minDimension * 0.08f)
    drawLine(tint, Offset(size.width * 0.50f, size.height * 0.10f), Offset(size.width * 0.50f, size.height * 0.22f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.50f, size.height * 0.78f), Offset(size.width * 0.50f, size.height * 0.90f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.10f, size.height * 0.50f), Offset(size.width * 0.22f, size.height * 0.50f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.78f, size.height * 0.50f), Offset(size.width * 0.90f, size.height * 0.50f), sw, StrokeCap.Round)
  }
}

@Composable
private fun GroupArchiveIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val cr = CornerRadius(size.minDimension * 0.10f)
    // Lid
    drawRoundRect(tint, Offset(size.width * 0.14f, size.height * 0.18f), Size(size.width * 0.72f, size.height * 0.22f), cr, style = Stroke(sw))
    // Box body
    drawRoundRect(tint, Offset(size.width * 0.20f, size.height * 0.40f), Size(size.width * 0.60f, size.height * 0.42f), cr, style = Stroke(sw))
    // Handle slot
    drawLine(tint, Offset(size.width * 0.40f, size.height * 0.56f), Offset(size.width * 0.60f, size.height * 0.56f), sw, StrokeCap.Round)
  }
}

@Composable
private fun GroupFlagIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val path = Path().apply {
      moveTo(size.width * 0.24f, size.height * 0.84f)
      lineTo(size.width * 0.24f, size.height * 0.18f)
      lineTo(size.width * 0.78f, size.height * 0.18f)
      lineTo(size.width * 0.66f, size.height * 0.38f)
      lineTo(size.width * 0.78f, size.height * 0.56f)
      lineTo(size.width * 0.24f, size.height * 0.56f)
    }
    drawPath(path, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun GroupClockIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    drawCircle(tint, radius = size.minDimension * 0.36f, style = Stroke(sw))
    drawLine(tint, Offset(size.width * 0.50f, size.height * 0.30f), Offset(size.width * 0.50f, size.height * 0.52f), sw, StrokeCap.Round)
    drawLine(tint, Offset(size.width * 0.50f, size.height * 0.52f), Offset(size.width * 0.66f, size.height * 0.60f), sw, StrokeCap.Round)
  }
}

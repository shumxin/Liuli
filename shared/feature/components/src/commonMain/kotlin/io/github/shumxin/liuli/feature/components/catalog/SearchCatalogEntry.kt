package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliSearch
import io.github.shumxin.liuli.core.designsystem.LiuliSearchItem
import io.github.shumxin.liuli.core.designsystem.LiuliSearchLayer
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlinx.coroutines.delay

@Composable
private fun SearchAppsGridIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.105f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val pad = size.minDimension * 0.14f
    val gap = size.minDimension * 0.13f
    val cell = (size.minDimension - pad * 2f - gap) * 0.5f
    val cr = CornerRadius(cell * 0.28f, cell * 0.28f)
    val positions = listOf(
      Offset(pad, pad),
      Offset(pad + cell + gap, pad),
      Offset(pad, pad + cell + gap),
      Offset(pad + cell + gap, pad + cell + gap),
    )
    positions.forEach { topLeft ->
      drawRoundRect(
        color = tint,
        topLeft = topLeft,
        size = Size(cell, cell),
        cornerRadius = cr,
        style = stroke,
      )
    }
  }
}

@Composable
private fun SearchFolderIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * 0.105f
    val path = Path().apply {
      moveTo(w * 0.14f, h * 0.28f)
      quadraticBezierTo(w * 0.14f, h * 0.20f, w * 0.22f, h * 0.20f)
      lineTo(w * 0.42f, h * 0.20f)
      lineTo(w * 0.50f, h * 0.30f)
      lineTo(w * 0.78f, h * 0.30f)
      quadraticBezierTo(w * 0.86f, h * 0.30f, w * 0.86f, h * 0.38f)
      lineTo(w * 0.86f, h * 0.72f)
      quadraticBezierTo(w * 0.86f, h * 0.80f, w * 0.78f, h * 0.80f)
      lineTo(w * 0.22f, h * 0.80f)
      quadraticBezierTo(w * 0.14f, h * 0.80f, w * 0.14f, h * 0.72f)
      close()
    }
    drawPath(
      path = path,
      color = tint,
      style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
private fun SearchPeopleIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * 0.105f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(
      color = tint,
      radius = size.minDimension * 0.17f,
      center = Offset(w * 0.50f, h * 0.33f),
      style = stroke,
    )
    val shoulders = Path().apply {
      moveTo(w * 0.20f, h * 0.82f)
      cubicTo(w * 0.20f, h * 0.61f, w * 0.34f, h * 0.56f, w * 0.50f, h * 0.56f)
      cubicTo(w * 0.66f, h * 0.56f, w * 0.80f, h * 0.61f, w * 0.80f, h * 0.82f)
    }
    drawPath(path = shoulders, color = tint, style = stroke)
  }
}

@Composable
private fun SearchBoltIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * 0.105f
    val bolt = Path().apply {
      moveTo(w * 0.56f, h * 0.14f)
      lineTo(w * 0.24f, h * 0.54f)
      lineTo(w * 0.49f, h * 0.54f)
      lineTo(w * 0.44f, h * 0.86f)
      lineTo(w * 0.76f, h * 0.46f)
      lineTo(w * 0.51f, h * 0.46f)
      close()
    }
    drawPath(
      path = bolt,
      color = tint,
      style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

private fun sampleSearchLayers(): List<LiuliSearchLayer> {
  val files = listOf(
    "Design tokens.md",
    "Optics spec.pdf",
    "Release checklist.pdf",
    "Motion springs.md",
    "Shader notes.md",
    "Budget sheet.xlsx",
  )
  return listOf(
    LiuliSearchLayer(
      value = "apps",
      label = "Apps",
      glyph = "⊞",
      icon = { tint -> SearchAppsGridIcon(tint) },
      items = listOf(
        LiuliSearchItem("calendar", "Calendar", keywords = listOf("schedule", "date")),
        LiuliSearchItem("maps", "Maps", keywords = listOf("navigation")),
        LiuliSearchItem("notes", "Notes", keywords = listOf("write", "memo")),
        LiuliSearchItem("photos", "Photos", keywords = listOf("gallery", "images")),
        LiuliSearchItem("weather", "Weather", keywords = listOf("forecast")),
      ),
    ),
    LiuliSearchLayer(
      value = "files",
      label = "Files",
      glyph = "▤",
      icon = { tint -> SearchFolderIcon(tint) },
      search = { q ->
        delay(450L)
        val needle = q.trim().lowercase()
        files
          .filter { needle.isEmpty() || it.lowercase().contains(needle) }
          .map { LiuliSearchItem(it, it, description = "Documents") }
      },
    ),
    LiuliSearchLayer(
      value = "people",
      label = "People",
      glyph = "☺",
      icon = { tint -> SearchPeopleIcon(tint) },
      items = listOf(
        LiuliSearchItem("maya", "Maya Lin", description = "Design Systems"),
        LiuliSearchItem("noah", "Noah Park", description = "Graphics & Shaders"),
        LiuliSearchItem("sara", "Sara Chen", description = "Motion Engineering"),
      ),
    ),
    LiuliSearchLayer(
      value = "actions",
      label = "Actions",
      glyph = "⚡",
      icon = { tint -> SearchBoltIcon(tint) },
      items = listOf(
        LiuliSearchItem("new-note", "New note", keywords = listOf("create", "write")),
        LiuliSearchItem("night-mode", "Night mode", keywords = listOf("dark", "theme")),
        LiuliSearchItem("export-pdf", "Export PDF", keywords = listOf("save", "share")),
      ),
    ),
  )
}

internal fun searchCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "search",
  indexLabel = "15",
  verb = "FIND",
  name = "LiuliSearch",
  category = LiuliComponentCategory.Navigation,
  summary = "多层同步检索的液态玻璃搜索栏：单块 AGSL 融滴玻璃配轻盈底部漫射投影，空置聚焦后末端按序分芽出最多 4 枚分类液滴，输入后液滴融回并向下平滑生长展开分层结果。",
  aligned = true,
  keywords = "search find command palette layers droplets async completion filter",
  useFor = listOf(
    "从单一入口同时检索多类数据源（应用、文档、联系人、快捷命令）。",
    "本地实时列表与异步慢查询混合返回并按相关度统一排序的场景。",
  ),
  avoidFor = listOf(
    "普通表单文本录入（请使用 LiuliInput）或固定选项单选（请使用 LiuliSelect）。",
    "仅有单一数据源的简单列表过滤。",
  ),
  specNotes = listOf(
    "Optics & Shadow" to "3.5dp frost · 2× sat · 0.25× inner/refl · Card flush shadow",
    "Layer Droplets" to "Unified sminPoly buds (BudBody 9/0.6 · BudOut 10.8/0.75)",
    "Icon Reveal" to "Focuses over d = 0.70..0.99 (scale 0.4→1, blur 7→0dp)",
    "Melt & Expand" to "BudIn (31.46/1.0) · 91ms melt delay before result growth",
  ),
  preview = { ctx ->
    val layers = remember { sampleSearchLayers() }
    var opened by remember { mutableStateOf<String?>(null) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliSearch(
        layers = layers,
        placeholder = opened?.let { "Opened $it" } ?: "Search apps, files, people…",
        limit = 3,
        layersAfterMs = 900L,
        onAction = { item, layer ->
          opened = item.label
          ctx.onShowToast("${layer.label}: ${item.label}", LiuliToastKind.Success)
        },
      )
    }
  },
  detailContent = { ctx ->
    val layers = remember { sampleSearchLayers() }
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var query by remember { mutableStateOf("") }
    var quick by remember { mutableStateOf(false) }
    var layersAfterMs by remember { mutableLongStateOf(1200L) }
    var dropletsMode by remember { mutableStateOf("Auto") }
    var lastOpened by remember { mutableStateOf("Tap a budding layer droplet or type below") }

    // Showcase the staggered BUD separation shortly after entering the detail stage
    LaunchedEffect(Unit) {
      delay(360L)
      if (query.isEmpty() && dropletsMode == "Auto") {
        dropletsMode = "Budded"
      }
    }

    val expandDropletsOverride = when (dropletsMode) {
      "Budded" -> true
      "Merged" -> false
      else -> null
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = lastOpened,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        LiuliSearch(
          layers = layers,
          query = query,
          onQueryChange = {
            query = it
            if (it.isNotEmpty() && dropletsMode == "Budded") {
              dropletsMode = "Auto"
            }
          },
          onLayerChange = { layerId ->
            if (layerId != null && dropletsMode == "Budded") {
              dropletsMode = "Auto"
            }
          },
          placeholder = "Search",
          limit = 4,
          quick = quick,
          layersAfterMs = layersAfterMs,
          expandDroplets = expandDropletsOverride,
          onAction = { item, layer ->
            lastOpened = "Opened ${item.label} (${layer.label})"
            ctx.onShowToast("Opened ${item.label}", LiuliToastKind.Success)
          },
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliButton(
            text = "Bud",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Sm,
            onClick = {
              query = ""
              dropletsMode = "Budded"
            },
          )
          listOf("n", "pdf", "").forEach { sample ->
            LiuliButton(
              text = if (sample.isEmpty()) "Merged" else "\"$sample\"",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = {
                query = sample
                dropletsMode = if (sample.isEmpty()) "Merged" else "Auto"
              },
            )
          }
        }
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Droplets",
        options = listOf("Auto", "Budded", "Merged"),
        selected = dropletsMode,
        labelOf = { it },
        onSelect = {
          dropletsMode = it
          if (it != "Auto") query = ""
        },
      )
      LiuliPlaygroundOptionRow(
        label = "Tempo",
        options = listOf("Default", "Quick"),
        selected = if (quick) "Quick" else "Default",
        labelOf = { it },
        onSelect = { quick = it == "Quick" },
      )
      LiuliPlaygroundOptionRow(
        label = "Droplet Delay",
        options = listOf(400L, 1200L, 2000L),
        selected = layersAfterMs,
        labelOf = { "${it} ms" },
        onSelect = { layersAfterMs = it },
      )
    }
  },
)

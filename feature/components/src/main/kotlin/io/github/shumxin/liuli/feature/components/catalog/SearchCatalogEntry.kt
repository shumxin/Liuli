package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
  summary = "多层同步检索的液态玻璃搜索栏：空置聚焦后末端分芽出最多 4 枚分类液滴，输入后液滴融回、自动补全首项，单块玻璃向下生长展开分层过滤标签与排序结果。",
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
    "Rest Geometry" to "48dp capsule · 24dp radius · Clear frosted glass",
    "Layer Droplets" to "Up to 4 × 48dp buds (keeps ≥120dp field width)",
    "Ranking" to "Prefix (5) > Word start (4) > Contains (3) > Keyword (2)",
    "Async Layers" to "Coroutines auto-cancel on query edit & merge results",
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
    var query by remember { mutableStateOf("n") }
    var quick by remember { mutableStateOf(false) }
    var layersAfterMs by remember { mutableLongStateOf(1200L) }
    var lastOpened by remember { mutableStateOf("Type or pick a quick query below") }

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
          onQueryChange = { query = it },
          placeholder = "Search",
          limit = 4,
          quick = quick,
          layersAfterMs = layersAfterMs,
          onAction = { item, layer ->
            lastOpened = "Opened ${item.label} (${layer.label})"
            ctx.onShowToast("Opened ${item.label}", LiuliToastKind.Success)
          },
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          listOf("n", "m", "pdf", "").forEach { sample ->
            LiuliButton(
              text = if (sample.isEmpty()) "Empty" else "\"$sample\"",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { query = sample },
            )
          }
        }
      }
    }

    LiuliPlaygroundCard {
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

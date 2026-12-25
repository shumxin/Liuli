package io.github.shumxin.liuli.feature.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind

/**
 * Functional taxonomy for the Liuli component specimen catalog.
 */
enum class LiuliComponentCategory(val label: String) {
  All("All"),
  Actions("Actions"),
  Navigation("Navigation"),
  Selection("Selection"),
  Overlays("Overlays"),
  Feedback("Feedback"),
}

/**
 * Selectable optical stage background inside a component detail Hero Stage.
 */
enum class LiuliStageBackdrop(val label: String) {
  Grid("Grid"),
  Ruled("Ruled"),
  Aurora("Aurora"),
  Plain("Plain"),
}

/**
 * Runtime callbacks passed to component detail screens (e.g. firing toasts on the root host).
 */
@Immutable
data class LiuliDetailContext(
  val onShowToast: (message: String, kind: LiuliToastKind) -> Unit,
)

/**
 * Declarative specification for one entry in the Liuli component specimen catalog.
 *
 * Each entry owns:
 * - Index card metadata (`indexLabel`, `verb`, `name`, `category`, `summary`, `aligned`).
 * - A lightweight live [preview] rendered directly inside the index card's mini-stage.
 * - A full interactive [detailContent] rendered inside the dedicated component detail screen.
 */
@Immutable
data class LiuliComponentSpec(
  val id: String,
  val indexLabel: String,
  val verb: String,
  val name: String,
  val category: LiuliComponentCategory,
  val summary: String,
  val aligned: Boolean = false,
  val keywords: String = "",
  val useFor: List<String>,
  val avoidFor: List<String>,
  val specNotes: List<Pair<String, String>> = emptyList(),
  val preview: @Composable (LiuliDetailContext) -> Unit,
  val detailContent: @Composable (LiuliDetailContext) -> Unit,
) {
  fun matches(categoryFilter: LiuliComponentCategory, normalizedQuery: String): Boolean {
    val catOk = categoryFilter == LiuliComponentCategory.All || category == categoryFilter
    if (!catOk) return false
    if (normalizedQuery.isEmpty()) return true
    return name.lowercase().contains(normalizedQuery) ||
      verb.lowercase().contains(normalizedQuery) ||
      summary.lowercase().contains(normalizedQuery) ||
      keywords.lowercase().contains(normalizedQuery) ||
      category.label.lowercase().contains(normalizedQuery)
  }
}

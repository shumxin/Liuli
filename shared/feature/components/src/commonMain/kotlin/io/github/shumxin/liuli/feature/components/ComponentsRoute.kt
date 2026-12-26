package io.github.shumxin.liuli.feature.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliChipTabRow
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliSearchBar
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LocalLiuliScaffoldPadding
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons
import io.github.shumxin.liuli.feature.components.catalog.LiuliComponentRegistry

/**
 * Lightweight descriptor exposed to the catalog shell (`app-catalog`) for top-bar titles.
 */
data class LiuliComponentHeaderInfo(
  val id: String,
  val name: String,
  val subtitle: String,
)

fun findLiuliComponentHeader(componentId: String): LiuliComponentHeaderInfo? {
  val spec = LiuliComponentRegistry.findById(componentId) ?: return null
  return LiuliComponentHeaderInfo(
    id = spec.id,
    name = spec.name,
    subtitle = "${spec.indexLabel} · ${spec.verb}",
  )
}

/**
 * Specimen Index screen: searchable, filterable list of live interactive component cards.
 * Each card displays a quiet live mini-stage preview on top and component metadata + arrow entry below.
 */
@Composable
fun ComponentsRoute(
  listState: LazyListState,
  onOpenComponent: (componentId: String) -> Unit,
  onShowToast: (message: String, kind: LiuliToastKind) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val detailCtx = remember(onShowToast) { LiuliDetailContext(onShowToast) }
  val scaffoldPadding = LocalLiuliScaffoldPadding.current
  val layoutDirection = LocalLayoutDirection.current

  var searchQuery by remember { mutableStateOf("") }
  var selectedCategoryIdx by remember { mutableIntStateOf(0) }
  val categories = remember { LiuliComponentCategory.entries }
  val categoryLabels = remember { categories.map { it.label } }

  val allSpecs = remember { LiuliComponentRegistry.all }
  val alignedCount = remember(allSpecs) { allSpecs.count { it.aligned } }
  val normalizedQuery = searchQuery.trim().lowercase()
  val activeCategory = categories[selectedCategoryIdx]
  val filteredSpecs = remember(allSpecs, activeCategory, normalizedQuery) {
    allSpecs.filter { it.matches(activeCategory, normalizedQuery) }
  }

  LazyColumn(
    state = listState,
    modifier = modifier
      .fillMaxSize()
      .consumeWindowInsets(scaffoldPadding)
      .imePadding(),
    contentPadding = PaddingValues(
      start = scaffoldPadding.calculateStartPadding(layoutDirection),
      top = scaffoldPadding.calculateTopPadding(),
      end = scaffoldPadding.calculateEndPadding(layoutDirection),
      bottom = scaffoldPadding.calculateBottomPadding(),
    ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "catalog_header_filter") {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            BasicText(
              text = "Component Specimens",
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
              ),
            )
            BasicText(
              text = "Interact on stage, tap footer for full spec",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(
                color = colors.inkSecondary,
                fontSize = 12.sp,
              ),
            )
          }

          Box(
            modifier = Modifier
              .clip(ContinuousRoundedCornerShape.Capsule)
              .background(colors.accentEmerald.copy(alpha = if (colors.isDark) 0.18f else 0.14f))
              .border(
                width = 0.5.dp,
                color = colors.accentEmerald.copy(alpha = 0.35f),
                shape = ContinuousRoundedCornerShape.Capsule,
              )
              .padding(horizontal = 10.dp, vertical = 5.dp),
          ) {
            BasicText(
              text = "$alignedCount/${allSpecs.size} Aligned",
              maxLines = 1,
              softWrap = false,
              style = TextStyle(
                color = colors.accentEmerald,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
              ),
            )
          }
        }

        LiuliSearchBar(
          query = searchQuery,
          onQueryChange = { searchQuery = it },
          placeholder = "Search LiuliButton, Action, Switch, Dialog...",
          modifier = Modifier.padding(horizontal = 16.dp),
        )

        LiuliChipTabRow(
          items = categoryLabels,
          selectedIndex = selectedCategoryIdx,
          onSelect = { selectedCategoryIdx = it },
          contentPadding = PaddingValues(horizontal = 16.dp),
        )
      }
    }

    if (filteredSpecs.isEmpty()) {
      item(key = "empty_spec_filter") {
        LiuliInsetCard(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        ) {
          BasicText(
            text = "No components match \"$searchQuery\".",
            style = TextStyle(color = colors.inkSecondary, fontSize = 13.sp),
          )
        }
      }
    } else {
      items(
        items = filteredSpecs,
        key = { it.id },
      ) { spec ->
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
          ComponentSpecimenCard(
            spec = spec,
            detailContext = detailCtx,
            onOpenDetail = { onOpenComponent(spec.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun ComponentSpecimenCard(
  spec: LiuliComponentSpec,
  detailContext: LiuliDetailContext,
  onOpenDetail: () -> Unit,
) {
  val colors = LiuliTheme.colors
  val cardShape = remember { ContinuousRoundedCornerShape(LiuliSpecimenCardCornerRadius) }
  val cardBg = if (colors.isDark) Color(0xFF151822) else Color.White

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(cardShape)
      .background(cardBg)
      .border(width = 0.5.dp, color = colors.hairline, shape = cardShape),
  ) {
    // Upper section: live interactive mini-stage (gestures stay dedicated to the component)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          start = LiuliSpecimenCardPreviewPadding,
          top = LiuliSpecimenCardPreviewPadding,
          end = LiuliSpecimenCardPreviewPadding,
        ),
    ) {
      spec.preview(detailContext)
    }

    // Lower section: component spec metadata + chevron button to open full detail screen
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onOpenDetail,
        )
        .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = "${spec.indexLabel} · ${spec.verb}",
            style = TextStyle(
              color = colors.inkTertiary,
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 1.sp,
            ),
          )
          if (spec.aligned) {
            Box(
              modifier = Modifier
                .clip(ContinuousRoundedCornerShape.Capsule)
                .background(colors.accentEmerald.copy(alpha = if (colors.isDark) 0.20f else 0.14f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
              BasicText(
                text = "Aligned",
                style = TextStyle(
                  color = colors.accentEmerald,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
          }
        }

        BasicText(
          text = spec.name,
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )

        BasicText(
          text = spec.summary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
          ),
        )
      }

      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
      ) {
        CatalogIcon(
          imageVector = CatalogIcons.ArrowRight,
          tint = colors.inkPrimary,
          size = 16.dp,
        )
      }
    }
  }
}

/**
 * Dedicated full-screen component detail view:
 * 1. Editorial header & summary
 * 2. Hero Stage with selectable optical backdrop (`Grid` / `Ruled` / `Aurora` / `Plain`)
 * 3. Interactive Playground (live prop controls)
 * 4. Complete Variants & States gallery
 * 5. Design Guidelines card (`Use for`, `Avoid`, key specs)
 */
@Composable
fun ComponentDetailRoute(
  componentId: String,
  onShowToast: (message: String, kind: LiuliToastKind) -> Unit,
  modifier: Modifier = Modifier,
  listState: LazyListState = rememberLazyListState(),
) {
  val colors = LiuliTheme.colors
  val spec = remember(componentId) { LiuliComponentRegistry.findById(componentId) }
  val detailCtx = remember(onShowToast) { LiuliDetailContext(onShowToast) }
  val scaffoldPadding = LocalLiuliScaffoldPadding.current
  val layoutDirection = LocalLayoutDirection.current

  if (spec == null) {
    Box(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
    ) {
      BasicText(
        text = "Component \"$componentId\" not found.",
        style = TextStyle(color = colors.inkSecondary, fontSize = 14.sp),
      )
    }
    return
  }

  LazyColumn(
    state = listState,
    modifier = modifier
      .fillMaxSize()
      .consumeWindowInsets(scaffoldPadding)
      .imePadding(),
    contentPadding = PaddingValues(
      start = scaffoldPadding.calculateStartPadding(layoutDirection) + 16.dp,
      top = scaffoldPadding.calculateTopPadding(),
      end = scaffoldPadding.calculateEndPadding(layoutDirection) + 16.dp,
      bottom = scaffoldPadding.calculateBottomPadding() + 32.dp,
    ),
    verticalArrangement = Arrangement.spacedBy(22.dp),
  ) {
    item(key = "detail_intro_${spec.id}") {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = "${spec.indexLabel} · ${spec.verb} · ${spec.category.label.uppercase()}",
            style = TextStyle(
              color = colors.inkTertiary,
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 1.1.sp,
            ),
          )
          if (spec.aligned) {
            Box(
              modifier = Modifier
                .clip(ContinuousRoundedCornerShape.Capsule)
                .background(colors.accentEmerald.copy(alpha = if (colors.isDark) 0.20f else 0.14f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              BasicText(
                text = "Aligned",
                style = TextStyle(
                  color = colors.accentEmerald,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
            }
          }
        }
        BasicText(
          text = spec.summary,
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
          ),
        )
      }
    }

    item(key = "detail_body_${spec.id}") {
      Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        spec.detailContent(detailCtx)
      }
    }

    item(key = "detail_guidelines_${spec.id}") {
      LiuliGuidelinesCard(spec = spec)
      Spacer(Modifier.height(8.dp))
    }
  }
}

package io.github.shumxin.liuli.core.designsystem

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.concentricRadius
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.liuliSearchGlass
import java.text.Normalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A single searchable result inside a [LiuliSearchLayer].
 */
@Immutable
data class LiuliSearchItem(
  val value: String,
  val label: String,
  val description: String? = null,
  val glyph: String? = null,
  val keywords: List<String> = emptyList(),
  val disabled: Boolean = false,
  val icon: (@Composable (tint: Color) -> Unit)? = null,
)

/**
 * A search source (layer) queried simultaneously by [LiuliSearch]: Apps, Files, People, Actions, etc.
 *
 * Provide static [items] for instant ranked filtering, and/or an async [search] suspend function
 * whose results join the list once resolved (cancelled automatically if the query changes).
 * Provide [icon] for crisp vector artwork inside budding droplets, chips, and result rows;
 * [glyph] is used as a text fallback when [icon] is omitted.
 */
@Immutable
data class LiuliSearchLayer(
  val value: String,
  val label: String,
  val glyph: String,
  val items: List<LiuliSearchItem> = emptyList(),
  val search: (suspend (query: String) -> List<LiuliSearchItem>)? = null,
  val icon: (@Composable (tint: Color) -> Unit)? = null,
)

/**
 * Spec tokens and pure helpers for [LiuliSearch] aligned with Liquid Glass `Search` (`FIND`).
 */
object LiuliSearchDefaults {
  val FieldHeight: Dp = 48.dp
  val DropletSize: Dp = 48.dp
  val DropletGap: Dp = 8.dp
  val MinFieldWidth: Dp = 120.dp
  val MaxDroplets: Int = 4
  val CornerRadius: Dp = 24.dp
  const val DefaultLayersAfterMs: Long = 2000L

  private val CombiningMarks = Regex("\\p{InCombiningDiacriticalMarks}+")
  private val WordSplit = Regex("[\\s\\-_./]+")

  /** Accent- and case-folded string normalization matching `fold()` in `glass-search.tsx`. */
  fun fold(text: String): String {
    val nfd = Normalizer.normalize(text, Normalizer.Form.NFKD)
    return CombiningMarks.replace(nfd, "").replace('ı', 'i').lowercase()
  }

  /**
   * Ranks how well [item] matches already-folded [typed] query:
   * - `5`: label starts with query
   * - `4`: any word in label starts with query
   * - `3`: label contains query
   * - `2`: any keyword contains query
   * - `1`: empty query (layer browsing)
   * - `0`: no match
   */
  fun rank(item: LiuliSearchItem, typed: String): Int {
    if (typed.isEmpty()) return 1
    val text = fold(item.label)
    if (text.startsWith(typed)) return 5
    if (text.split(WordSplit).any { it.startsWith(typed) }) return 4
    if (text.contains(typed)) return 3
    if (item.keywords.any { fold(it).contains(typed) }) return 2
    return 0
  }

  /**
   * Computes inline ghost completion suffix for [query] against [topLabel].
   */
  fun completion(query: String, topLabel: String?): String {
    if (topLabel == null || query.isEmpty() || query.length >= 32) return ""
    if (topLabel.length <= query.length) return ""
    return if (fold(topLabel.substring(0, query.length)) == fold(query)) {
      topLabel.substring(query.length)
    } else {
      ""
    }
  }

  /**
   * Computes how many `48dp` layer droplets can bud off beside the field while preserving at least
   * [MinFieldWidth] (`120dp`) for typing.
   */
  fun maxVisibleDroplets(availableWidthDp: Float, layerCount: Int): Int {
    val room = availableWidthDp - MinFieldWidth.value
    if (room <= 0f) return 0
    val perDroplet = DropletSize.value + DropletGap.value
    return (room / perDroplet).toInt().coerceIn(0, minOf(MaxDroplets, layerCount))
  }
}

private data class RankedSearchRow(
  val key: String,
  val item: LiuliSearchItem,
  val layer: LiuliSearchLayer,
  val score: Int,
)

/**
 * Multi-layer Liquid Glass Search (`FIND`) aligned with `GlassSearch` (`OPTICS` + `BUD`):
 *
 * - Unified multi-droplet AGSL glass surface (`[field ∪ 0..4 droplets]`) with Card-style airy
 *   downward flush ambient shadow, `3.5dp` frost, `2×` vivid saturation, quarter-strength inner
 *   shading & top reflection, `0.75×` rim highlight, and `0.85dp` outer hairline.
 * - Focused & empty for [layersAfterMs] (or when [expandDroplets] is `true`): the search bar pulls
 *   back (`BudBody`) and up to 4 layer droplets bud out in staggered liquid succession (`BudOut`)
 *   through smooth-min metaball bridges while each icon scales and clears into focus (`0.70..0.99`).
 * - Typing or picking a layer: droplets melt cleanly back in (`BudIn`), waiting `91ms` before the
 *   unified glass capsule grows downward into layer filter chips and ranked results.
 */
@Composable
fun LiuliSearch(
  layers: List<LiuliSearchLayer>,
  modifier: Modifier = Modifier,
  query: String? = null,
  onQueryChange: ((String) -> Unit)? = null,
  placeholder: String = "Search",
  defaultLayer: String? = null,
  onLayerChange: ((String?) -> Unit)? = null,
  layersAfterMs: Long = LiuliSearchDefaults.DefaultLayersAfterMs,
  expandDroplets: Boolean? = null,
  arrive: Boolean = false,
  emptyMessage: String = "No results",
  limit: Int = 50,
  quick: Boolean = false,
  tint: Float = 0.74f,
  blur: Dp = 3.5.dp,
  backdrop: LiuliBackdropState? = null,
  onAction: (item: LiuliSearchItem, layer: LiuliSearchLayer) -> Unit = { _, _ -> },
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var internalQuery by remember { mutableStateOf("") }
  val currentQuery = query ?: internalQuery
  val updateQuery: (String) -> Unit = { next ->
    if (query == null) internalQuery = next
    onQueryChange?.invoke(next)
  }

  var chosenLayerId by remember { mutableStateOf(defaultLayer) }
  val chosenLayer = remember(layers, chosenLayerId) { layers.firstOrNull { it.value == chosenLayerId } }
  val selectLayer: (String?) -> Unit = { next ->
    chosenLayerId = next
    onLayerChange?.invoke(next)
  }

  var isFocused by remember { mutableStateOf(false) }
  var dropletsRested by remember { mutableStateOf(false) }

  val active = currentQuery.isNotEmpty() || chosenLayer != null

  // Wait `layersAfterMs` while focused and empty before budding layer droplets off the trailing end.
  LaunchedEffect(isFocused, active, layersAfterMs, layers.size, expandDroplets) {
    if (expandDroplets != null) {
      dropletsRested = expandDroplets && !active && layers.isNotEmpty()
    } else if (active || !isFocused || layers.isEmpty()) {
      dropletsRested = false
    } else {
      if (layersAfterMs > 0L) delay(layersAfterMs)
      dropletsRested = true
    }
  }

  // Optional mount arrival animation (`arrive = true`).
  val arriveProgress = remember { Animatable(if (arrive && !a11y.reduceMotion) 0f else 1f) }
  LaunchedEffect(arrive, a11y.reduceMotion) {
    if (arrive && !a11y.reduceMotion) {
      arriveProgress.snapTo(0f)
      arriveProgress.animateTo(1f, tween(durationMillis = 150))
    } else {
      arriveProgress.snapTo(1f)
    }
  }

  // Async layer searches: auto-cancelled whenever query or chosenLayer changes.
  val remoteResults = remember { mutableStateMapOf<String, List<LiuliSearchItem>>() }
  var pendingCount by remember { mutableIntStateOf(0) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(currentQuery, chosenLayerId, active, layers) {
    if (!active) {
      remoteResults.clear()
      pendingCount = 0
      return@LaunchedEffect
    }
    val asyncLayers = layers.filter { it.search != null && (chosenLayerId == null || it.value == chosenLayerId) }
    if (asyncLayers.isEmpty()) {
      pendingCount = 0
      return@LaunchedEffect
    }
    pendingCount = asyncLayers.size
    asyncLayers.forEach { layer ->
      launch {
        try {
          val found = layer.search!!.invoke(currentQuery)
          remoteResults[layer.value] = found
        } finally {
          pendingCount = (pendingCount - 1).coerceAtLeast(0)
        }
      }
    }
  }

  // Rank static + remote results across active layers.
  val (rows, answeredLayerIds) = remember(active, currentQuery, layers, chosenLayer, remoteResults.toMap(), limit) {
    if (!active) {
      emptyList<RankedSearchRow>() to emptySet<String>()
    } else {
      val typed = LiuliSearchDefaults.fold(currentQuery.trim())
      val seen = HashSet<String>()
      val found = ArrayList<RankedSearchRow>()
      for (layer in layers) {
        if (chosenLayer != null && layer.value != chosenLayer.value) continue
        for (item in layer.items) {
          val s = LiuliSearchDefaults.rank(item, typed)
          val key = "${layer.value}:${item.value}"
          if (s > 0 && seen.add(key)) {
            found.add(RankedSearchRow(key, item, layer, s))
          }
        }
        val remote = remoteResults[layer.value].orEmpty()
        for (item in remote) {
          val s = maxOf(1, LiuliSearchDefaults.rank(item, typed))
          val key = "${layer.value}:${item.value}"
          if (seen.add(key)) {
            found.add(RankedSearchRow(key, item, layer, s))
          }
        }
      }
      val answered = found.mapTo(HashSet()) { it.layer.value }
      val sorted = found.sortedByDescending { it.score }.take(limit.coerceAtLeast(1))
      sorted to answered
    }
  }

  val chips = remember(chosenLayer, layers, answeredLayerIds) {
    if (chosenLayer != null) emptyList() else layers.filter { it.value in answeredLayerIds }
  }
  val topRow = rows.firstOrNull()
  val completionSuffix = remember(currentQuery, topRow) {
    LiuliSearchDefaults.completion(currentQuery, topRow?.item?.label)
  }

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val pillHighlight = textPrimary.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
  val effectiveTint = if (colors.isDark) 0.72f else tint

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .graphicsLayer {
        val a = arriveProgress.value
        alpha = a
        val s = 1f + (1f - a) * 0.10f
        scaleX = s
        scaleY = s
      },
  ) {
    val visibleDroplets = remember(maxWidth, layers.size) {
      LiuliSearchDefaults.maxVisibleDroplets(maxWidth.value, layers.size)
    }
    val dropletList = remember(layers, visibleDroplets) {
      if (layers.size > 1 && visibleDroplets > 1) layers.take(visibleDroplets) else emptyList()
    }
    val showDroplets = dropletsRested && !active && dropletList.isNotEmpty()

    // Wait `91ms` for budding droplets to melt back into the bar before growing height into results.
    var wasApart by remember { mutableStateOf(false) }
    var melting by remember { mutableStateOf(false) }
    LaunchedEffect(showDroplets, a11y.reduceMotion) {
      if (wasApart && !showDroplets && !a11y.reduceMotion) {
        melting = true
        delay(LiuliSearchBudTokens.MeltMs)
        melting = false
      } else if (showDroplets) {
        melting = false
      }
      wasApart = showDroplets
    }

    val openResults = active && !melting && (rows.isNotEmpty() || pendingCount == 0)

    val heightAnimSpec = remember(openResults, quick, a11y.reduceMotion) {
      if (a11y.reduceMotion) {
        tween<IntSize>(durationMillis = 1)
      } else if (quick) {
        if (openResults) {
          spring(dampingRatio = 1.01f, stiffness = 545f)
        } else {
          spring(dampingRatio = 1.00f, stiffness = 841f)
        }
      } else {
        if (openResults) {
          spring(dampingRatio = 1.03f, stiffness = 120f)
        } else {
          spring(dampingRatio = 1.25f, stiffness = 95f)
        }
      }
    }

    // Exact BUD physics loop: runs on display vsync only while body/droplet springs are in motion.
    val budEngine = remember { LiuliSearchBudEngine() }
    var frameTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(showDroplets, dropletList.size, a11y.reduceMotion) {
      if (a11y.reduceMotion) {
        budEngine.snap(apart = showDroplets, dropletCount = dropletList.size)
        frameTick++
        return@LaunchedEffect
      }
      var lastNanos = 0L
      var running = true
      while (running) {
        withFrameNanos { frameNanos ->
          val dt = if (lastNanos == 0L) 1f / 60f else (frameNanos - lastNanos) / 1_000_000_000f
          lastNanos = frameNanos
          running = budEngine.step(
            dtSec = dt,
            apart = showDroplets,
            dropletCount = dropletList.size,
            reducedMotion = false,
          )
          frameTick++
        }
      }
    }

    val restHeightPx = with(density) { LiuliSearchDefaults.FieldHeight.toPx() }
    val gapPx = with(density) { LiuliSearchDefaults.DropletGap.toPx() }
    val cornerRadiusPx = with(density) { LiuliSearchDefaults.CornerRadius.toPx() }
    val maxIconBlurPx = with(density) { LiuliSearchBudTokens.IconMaxBlurDp.dp.toPx() }
    val fullWidthPx = with(density) { maxWidth.toPx() }
    var containerHeightPx by remember { mutableFloatStateOf(restHeightPx) }

    val budFrame = remember(
      frameTick,
      fullWidthPx,
      containerHeightPx,
      restHeightPx,
      gapPx,
      cornerRadiusPx,
      dropletList.size,
      effectiveTint,
    ) {
      budEngine.snapshot(
        fullWidthPx = fullWidthPx,
        currentHeightPx = containerHeightPx,
        restHeightPx = restHeightPx,
        gapPx = gapPx,
        cornerRadiusPx = cornerRadiusPx,
        dropletCount = dropletList.size,
        tintAlpha = effectiveTint,
      )
    }

    val pullDp = with(density) { budFrame.bodyPullPx.coerceAtLeast(0f).toDp() }

    // Unified glass container: draws search body + liquid metaball bridges + 0..4 droplets + flush shadow in one pass.
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .onSizeChanged { measured ->
          val h = measured.height.toFloat()
          if (h > 1f) containerHeightPx = h
        }
        .liuliSearchGlass(
          stateProvider = {
            frameTick
            budEngine.snapshot(
              fullWidthPx = fullWidthPx,
              currentHeightPx = containerHeightPx,
              restHeightPx = restHeightPx,
              gapPx = gapPx,
              cornerRadiusPx = cornerRadiusPx,
              dropletCount = dropletList.size,
              tintAlpha = effectiveTint,
            ).glassState
          },
          blurRadius = blur,
          backdrop = effectiveBackdrop,
        ),
    ) {
      // Search field + expanded results clipped inside the live capsule body width
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = pullDp)
          .clip(ContinuousRoundedCornerShape(LiuliSearchDefaults.CornerRadius))
          .animateContentSize(animationSpec = heightAnimSpec),
      ) {
        // Top 48dp input row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(LiuliSearchDefaults.FieldHeight)
            .padding(start = 16.dp, end = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Magnifying lens icon
          Canvas(modifier = Modifier.size(18.dp)) {
            val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
            val r = size.minDimension * 0.34f
            val cx = size.width * 0.44f
            val cy = size.height * 0.44f
            drawCircle(
              color = textPrimary.copy(alpha = 0.60f),
              radius = r,
              center = Offset(cx, cy),
              style = stroke,
            )
            drawLine(
              color = textPrimary.copy(alpha = 0.60f),
              start = Offset(cx + r * 0.72f, cy + r * 0.72f),
              end = Offset(size.width * 0.88f, size.height * 0.88f),
              strokeWidth = 1.9.dp.toPx(),
              cap = StrokeCap.Round,
            )
          }

          // Chosen layer badge pill (tap to clear layer filter)
          if (chosenLayer != null) {
            Row(
              modifier = Modifier
                .clip(ContinuousRoundedCornerShape.Capsule)
                .background(pillHighlight)
                .clickable(role = Role.Button) { selectLayer(null) }
                .padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                SearchLayerIcon(
                  layer = chosenLayer,
                  tint = textPrimary.copy(alpha = 0.86f),
                  glyphSizeSp = 12f,
                )
              }
              BasicText(
                text = chosenLayer.label,
                style = TextStyle(color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
              )
              BasicText(
                text = "×",
                style = TextStyle(color = textPrimary.copy(alpha = 0.55f), fontSize = 13.sp, fontWeight = FontWeight.Bold),
              )
            }
          }

          // Text field with inline ghost completion and placeholder
          Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (currentQuery.isEmpty()) {
              BasicText(
                text = if (chosenLayer != null) "Search ${chosenLayer.label}" else placeholder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                  color = textPrimary.copy(alpha = 0.48f),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Normal,
                ),
              )
            } else if (completionSuffix.isNotEmpty() && topRow != null) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                  text = currentQuery,
                  maxLines = 1,
                  style = TextStyle(
                    color = Color.Transparent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                )
                Box(
                  modifier = Modifier
                    .clip(ContinuousRoundedCornerShape(5.dp))
                    .background(textPrimary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)),
                ) {
                  BasicText(
                    text = completionSuffix,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    style = TextStyle(
                      color = textPrimary.copy(alpha = 0.62f),
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Medium,
                    ),
                  )
                }
                BasicText(
                  text = " — ${topRow.layer.label}",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  style = TextStyle(
                    color = textPrimary.copy(alpha = 0.45f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                  ),
                )
              }
            }

            BasicTextField(
              value = currentQuery,
              onValueChange = updateQuery,
              singleLine = true,
              textStyle = TextStyle(
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
              ),
              cursorBrush = SolidColor(colors.accentBlue),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(
                onSearch = {
                  val first = rows.firstOrNull { !it.item.disabled }
                  if (first != null) {
                    onAction(first.item, first.layer)
                    updateQuery("")
                    selectLayer(null)
                  }
                },
              ),
              modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused },
            )
          }

          // Top match icon when expanded (matching GlassSearch's trailing match glyph)
          if (openResults && topRow != null && pendingCount == 0) {
            Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
              SearchItemIcon(
                item = topRow.item,
                layer = topRow.layer,
                tint = textPrimary.copy(alpha = 0.72f),
                glyphSizeSp = 15f,
              )
            }
          }

          // Pending async indicator or clear button
          if (pendingCount > 0) {
            LiuliSpinner(size = 16.dp, accentColor = textPrimary.copy(alpha = 0.55f))
          } else if (currentQuery.isNotEmpty() || chosenLayer != null) {
            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(textPrimary.copy(alpha = 0.12f))
                .clickable(role = Role.Button) {
                  updateQuery("")
                  selectLayer(null)
                },
              contentAlignment = Alignment.Center,
            ) {
              BasicText(
                text = "×",
                style = TextStyle(
                  color = textPrimary.copy(alpha = 0.72f),
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )
            }
          }
        }

        // Expanded results section inside the same unified glass body
        if (openResults) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp)
              .height(1.dp)
              .background(textPrimary.copy(alpha = 0.10f)),
          )

          // Answering layer filter chips
          if (chips.size > 1) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              chips.forEach { chipLayer ->
                Row(
                  modifier = Modifier
                    .clip(ContinuousRoundedCornerShape.Capsule)
                    .background(pillHighlight)
                    .clickable(role = Role.Button) { selectLayer(chipLayer.value) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                    SearchLayerIcon(
                      layer = chipLayer,
                      tint = textPrimary.copy(alpha = 0.78f),
                      glyphSizeSp = 12f,
                    )
                  }
                  BasicText(
                    text = chipLayer.label,
                    style = TextStyle(
                      color = textPrimary.copy(alpha = 0.88f),
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Medium,
                    ),
                  )
                }
              }
            }
          }

          // Result rows or empty state
          if (rows.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
              contentAlignment = Alignment.Center,
            ) {
              BasicText(
                text = emptyMessage,
                style = TextStyle(
                  color = textPrimary.copy(alpha = 0.50f),
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Normal,
                ),
              )
            }
          } else {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              rows.forEach { row ->
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()

                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedCornerShape(concentricRadius(LiuliSearchDefaults.CornerRadius, 6.dp)))
                    .background(if (pressed && !row.item.disabled) pillHighlight else Color.Transparent)
                    .clickable(
                      enabled = !row.item.disabled,
                      role = Role.Button,
                      interactionSource = interactionSource,
                      indication = null,
                      onClick = {
                        scope.launch {
                          onAction(row.item, row.layer)
                          updateQuery("")
                          selectLayer(null)
                        }
                      },
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .graphicsLayer { alpha = if (row.item.disabled) 0.40f else 1f },
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    SearchItemIcon(
                      item = row.item,
                      layer = row.layer,
                      tint = textPrimary.copy(alpha = 0.78f),
                      glyphSizeSp = 15f,
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                      text = row.item.label,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      style = TextStyle(
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                      ),
                    )
                    if (!row.item.description.isNullOrBlank()) {
                      BasicText(
                        text = row.item.description,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                          color = textPrimary.copy(alpha = 0.55f),
                          fontSize = 12.sp,
                        ),
                      )
                    }
                  }
                  if (chosenLayer == null) {
                    BasicText(
                      text = row.layer.label,
                      style = TextStyle(
                        color = textPrimary.copy(alpha = 0.45f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                      ),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Interactive droplet icon overlays riding on top of the unified AGSL glass droplets
      dropletList.forEachIndexed { idx, dropletLayer ->
        val dFrame = budFrame.droplets.getOrNull(idx)
        val isDropletVisible = dFrame != null && dFrame.progress > 0.01f
        if (isDropletVisible) {
          val dropletInteraction = remember(dropletLayer.value) { MutableInteractionSource() }
          Box(
            modifier = Modifier
              .align(Alignment.TopStart)
              .size(LiuliSearchDefaults.DropletSize)
              .graphicsLayer {
                translationX = dFrame.centerX - restHeightPx * 0.5f
                scaleX = dFrame.sizeScale
                scaleY = dFrame.sizeScale
              }
              .clip(CircleShape)
              .semantics { contentDescription = dropletLayer.label }
              .then(
                if (showDroplets) {
                  Modifier.clickable(
                    interactionSource = dropletInteraction,
                    indication = null,
                    role = Role.Button,
                  ) {
                    selectLayer(dropletLayer.value)
                  }
                } else {
                  Modifier
                },
              ),
            contentAlignment = Alignment.Center,
          ) {
            if (dFrame.iconAlpha > 0.01f) {
              val blurPx = dFrame.iconBlurFraction * maxIconBlurPx
              Box(
                modifier = Modifier
                  .size(20.dp)
                  .graphicsLayer {
                    alpha = dFrame.iconAlpha
                    scaleX = dFrame.iconScale
                    scaleY = dFrame.iconScale
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.35f) {
                      renderEffect = AndroidRenderEffect
                        .createBlurEffect(blurPx, blurPx, AndroidShader.TileMode.DECAL)
                        .asComposeRenderEffect()
                    } else {
                      renderEffect = null
                    }
                  },
                contentAlignment = Alignment.Center,
              ) {
                SearchLayerIcon(
                  layer = dropletLayer,
                  tint = textPrimary.copy(alpha = 0.88f),
                  glyphSizeSp = 17f,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchLayerIcon(
  layer: LiuliSearchLayer,
  tint: Color,
  glyphSizeSp: Float,
) {
  val custom = layer.icon
  if (custom != null) {
    custom(tint)
  } else {
    BasicText(
      text = layer.glyph,
      style = TextStyle(color = tint, fontSize = glyphSizeSp.sp),
    )
  }
}

@Composable
private fun SearchItemIcon(
  item: LiuliSearchItem,
  layer: LiuliSearchLayer,
  tint: Color,
  glyphSizeSp: Float,
) {
  val itemIcon = item.icon
  val layerIcon = layer.icon
  when {
    itemIcon != null -> itemIcon(tint)
    item.glyph != null -> BasicText(
      text = item.glyph,
      style = TextStyle(color = tint, fontSize = glyphSizeSp.sp),
    )
    layerIcon != null -> layerIcon(tint)
    else -> BasicText(
      text = layer.glyph,
      style = TextStyle(color = tint, fontSize = glyphSizeSp.sp),
    )
  }
}

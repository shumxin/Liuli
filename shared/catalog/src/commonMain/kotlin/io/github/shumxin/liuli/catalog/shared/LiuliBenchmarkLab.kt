package io.github.shumxin.liuli.catalog.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliCheckbox
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliLoadingDialog
import io.github.shumxin.liuli.core.designsystem.LiuliNavBar
import io.github.shumxin.liuli.core.designsystem.LiuliNavBarDefaults
import io.github.shumxin.liuli.core.designsystem.LiuliNavItem
import io.github.shumxin.liuli.core.designsystem.LiuliScaffold
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliSurface
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliTabOption
import io.github.shumxin.liuli.core.designsystem.LiuliTabs
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastHost
import io.github.shumxin.liuli.core.designsystem.LiuliTopAppBar
import io.github.shumxin.liuli.core.designsystem.liuliTextShadow
import io.github.shumxin.liuli.core.designsystem.rememberLiuliToastHostState
import io.github.shumxin.liuli.core.model.LiuliOpticsSpec
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class LiuliBenchmarkCase(
  val id: String,
  val label: String,
  val description: String,
) {
  GlassMatrix(
    id = "glass_matrix",
    label = "24-Glass Matrix",
    description = "24 live AGSL/blur/badge surfaces over 60fps animated backdrop",
  ),
  DynamicScroll(
    id = "dynamic_scroll",
    label = "Dynamic Scroll",
    description = "Fast-scrolling rich feed behind TopBar + Search + NavBar",
  ),
  HeavyFrost(
    id = "heavy_frost",
    label = "Heavy Frost",
    description = "Large 24/30/36dp frosted cards + overlay stress over motion",
  ),
  ScrollingGlassList(
    id = "scrolling_glass_list",
    label = "Glass Feed",
    description = "40 scrolling glass cards moving over fixed aurora backdrop",
  ),
  InteractiveLens(
    id = "interactive_lens",
    label = "Lens Scrub",
    description = "NavBar crystal lens + Tabs + Slider + Switch over motion",
  ),
  ;

  companion object {
    fun fromId(id: String?): LiuliBenchmarkCase =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GlassMatrix
  }
}

/**
 * Shared Heavy Benchmark Lab for profiling real-device GPU, RenderThread, and Compose
 * performance with Perfetto / gfxinfo / hitrace.
 */
@Composable
fun LiuliBenchmarkRoute(
  initialCaseId: String?,
  controlsState: ControlsUiState,
  onControlsStateChange: (ControlsUiState) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeCase by remember(initialCaseId) {
    mutableStateOf(LiuliBenchmarkCase.fromId(initialCaseId))
  }

  LiuliTheme(
    darkTheme = controlsState.darkTheme,
    performanceMode = controlsState.performanceMode,
    accessibility = controlsState.accessibility,
  ) {
    val colors = LiuliTheme.colors
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(colors.surfaceBase),
    ) {
      when (activeCase) {
        LiuliBenchmarkCase.GlassMatrix -> GlassMatrixStressScene(isDark = controlsState.darkTheme)
        LiuliBenchmarkCase.DynamicScroll -> DynamicScrollStressScene(isDark = controlsState.darkTheme)
        LiuliBenchmarkCase.HeavyFrost -> HeavyFrostStressScene(isDark = controlsState.darkTheme)
        LiuliBenchmarkCase.ScrollingGlassList -> ScrollingGlassFeedStressScene(isDark = controlsState.darkTheme)
        LiuliBenchmarkCase.InteractiveLens -> InteractiveLensStressScene(isDark = controlsState.darkTheme)
      }

      // Lightweight non-glass HUD strip so benchmark controls don't distort glass measurements
      BenchmarkControlStrip(
        activeCase = activeCase,
        isDark = controlsState.darkTheme,
        onSelectCase = { activeCase = it },
        onToggleDark = { onControlsStateChange(controlsState.copy(darkTheme = !controlsState.darkTheme)) },
        onBack = onBack,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(horizontal = 8.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun BenchmarkControlStrip(
  activeCase: LiuliBenchmarkCase,
  isDark: Boolean,
  onSelectCase: (LiuliBenchmarkCase) -> Unit,
  onToggleDark: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bg = if (isDark) Color(0xCC0D1018) else Color(0xDCF4F6FA)
  val fg = if (isDark) Color.White else Color(0xFF111520)
  val chipBg = if (isDark) Color(0x33FFFFFF) else Color(0x18000000)
  val activeBg = Color(0xFF2B7FFF)

  Row(
    modifier = modifier
      .clip(ContinuousRoundedCornerShape(14.dp))
      .background(bg)
      .padding(horizontal = 6.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier
        .clip(ContinuousRoundedCornerShape(10.dp))
        .background(chipBg)
        .clickable(onClick = onBack)
        .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      BasicText(
        text = "Exit",
        style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
      )
    }

    Row(
      modifier = Modifier
        .weight(1f)
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      for (item in LiuliBenchmarkCase.entries) {
        val selected = item == activeCase
        Box(
          modifier = Modifier
            .clip(ContinuousRoundedCornerShape(10.dp))
            .background(if (selected) activeBg else chipBg)
            .clickable { onSelectCase(item) }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          BasicText(
            text = item.label,
            style = TextStyle(
              color = if (selected) Color.White else fg,
              fontSize = 11.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
          )
        }
      }
    }

    Box(
      modifier = Modifier
        .clip(ContinuousRoundedCornerShape(10.dp))
        .background(chipBg)
        .clickable(onClick = onToggleDark)
        .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      BasicText(
        text = if (isDark) "Dark" else "Light",
        style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
      )
    }
  }
}

/**
 * Animated colorful multi-blob aurora + geometric grid drawn directly in Canvas without
 * triggering Compose recomposition (reads [phaseProvider] strictly inside DrawScope).
 */
@Composable
private fun AnimatedStressBackdropCanvas(
  isDark: Boolean,
  phaseProvider: () -> Float,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val phase = phaseProvider()
    val w = size.width
    val h = size.height
    drawRect(color = if (isDark) Color(0xFF0A0D18) else Color(0xFFEDF2FA))

    val a1 = phase * 2f * PI.toFloat()
    val a2 = a1 * 1.37f + 1.1f
    val a3 = a1 * 0.83f + 2.4f

    val c1 = Offset(w * (0.28f + 0.22f * cos(a1)), h * (0.22f + 0.14f * sin(a1)))
    val c2 = Offset(w * (0.74f + 0.20f * sin(a2)), h * (0.48f + 0.18f * cos(a2)))
    val c3 = Offset(w * (0.38f + 0.26f * cos(a3)), h * (0.78f + 0.14f * sin(a3)))

    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0xFF00C2FF).copy(alpha = if (isDark) 0.78f else 0.62f), Color.Transparent),
        center = c1,
        radius = w * 0.68f,
      ),
      center = c1,
      radius = w * 0.68f,
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0xFFFF3B8D).copy(alpha = if (isDark) 0.74f else 0.58f), Color.Transparent),
        center = c2,
        radius = w * 0.72f,
      ),
      center = c2,
      radius = w * 0.72f,
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0xFF7B61FF).copy(alpha = if (isDark) 0.72f else 0.56f), Color.Transparent),
        center = c3,
        radius = w * 0.70f,
      ),
      center = c3,
      radius = w * 0.70f,
    )

    // High-contrast moving stripes + grid so refraction & blur quality are unmistakable
    val step = 36.dp.toPx()
    val shift = (phase * step * 4f) % step
    val lineColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.11f)
    var x = -step + shift
    while (x < w + step) {
      drawLine(color = lineColor, start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1.5f)
      x += step
    }
    var y = -step + shift
    while (y < h + step) {
      drawLine(color = lineColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.5f)
      y += step
    }
  }
}

@Composable
private fun rememberContinuousPhase(periodSeconds: Float = 6f): () -> Float {
  val phaseState = remember { mutableFloatStateOf(0f) }
  LaunchedEffect(periodSeconds) {
    var startNs = -1L
    val periodNs = (periodSeconds * 1_000_000_000f).toDouble()
    while (true) {
      withFrameNanos { now ->
        if (startNs < 0L) startNs = now
        val elapsed = (now - startNs).toDouble()
        phaseState.floatValue = ((elapsed % periodNs) / periodNs).toFloat()
      }
    }
  }
  return remember { { phaseState.floatValue } }
}

/**
 * Case 1: 24 simultaneous live glass widgets over a 60fps animated backdrop.
 * Stresses GPU fill-rate, AGSL shader throughput, RenderNode blur passes, and G2 clipPath.
 */
@Composable
private fun GlassMatrixStressScene(isDark: Boolean) {
  val backdrop = rememberLiuliBackdropState()
  val phaseProvider = rememberContinuousPhase(periodSeconds = 5f)
  val colors = LiuliTheme.colors

  val clearStyle = remember { LiuliStyle.Clear }
  val regularStyle = remember { LiuliStyle.Regular }
  val heavyFrostStyle = remember {
    LiuliStyle(
      variant = LiuliVariant.Regular,
      rimStyle = LiuliRimStyle.Diagonal,
      optics = LiuliOpticsSpec.Regular.copy(blurRadius = 24.dp, refractionStrength = 0.58f),
      shadowElevation = 10.dp,
    )
  }
  var toggleChecked by remember { mutableStateOf(true) }
  var checkChecked by remember { mutableStateOf(true) }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedStressBackdropCanvas(
      isDark = isDark,
      phaseProvider = phaseProvider,
      modifier = Modifier
        .fillMaxSize()
        .liuliBackdropSource(backdrop),
    )

    CompositionLocalProvider(LocalLiuliBackdropState provides backdrop) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(top = 52.dp, start = 12.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // 6 Clear refractive tiles (2 rows x 3)
        for (row in 0 until 2) {
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            for (col in 0 until 3) {
              val idx = row * 3 + col + 1
              LiuliSurface(
                modifier = Modifier.weight(1f).fillMaxSize(),
                shape = ContinuousRoundedCornerShape(18.dp),
                style = clearStyle,
                contentAlignment = Alignment.Center,
              ) {
                BasicText(
                  text = "Clear #$idx",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = liuliTextShadow(),
                  ),
                )
              }
            }
          }
        }

        // 6 Regular frosted tiles (2 rows x 3)
        for (row in 0 until 2) {
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            for (col in 0 until 3) {
              val idx = row * 3 + col + 1
              LiuliSurface(
                modifier = Modifier.weight(1f).fillMaxSize(),
                shape = ContinuousRoundedCornerShape(18.dp),
                style = regularStyle,
                contentAlignment = Alignment.Center,
              ) {
                BasicText(
                  text = "Reg #$idx",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = liuliTextShadow(),
                  ),
                )
              }
            }
          }
        }

        // 6 Heavy 24dp frosted tiles (2 rows x 3)
        for (row in 0 until 2) {
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            for (col in 0 until 3) {
              val idx = row * 3 + col + 1
              LiuliSurface(
                modifier = Modifier.weight(1f).fillMaxSize(),
                shape = ContinuousRoundedCornerShape(20.dp),
                style = heavyFrostStyle,
                contentAlignment = Alignment.Center,
              ) {
                BasicText(
                  text = "Frost #$idx",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = liuliTextShadow(),
                  ),
                )
              }
            }
          }
        }

        // Row 7: 3 animated marquee LiuliBadges
        Row(
          modifier = Modifier.fillMaxWidth().height(42.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliBadge(text = "LIVE", accentColor = Color(0xFFFF3B8D))
          LiuliBadge(text = "AGSL", accentColor = Color(0xFF3291FF))
          LiuliBadge(text = "60FPS", accentColor = Color(0xFF10B981))
        }

        // Row 8: Interactive controls (Switch, Checkbox, Button)
        Row(
          modifier = Modifier.fillMaxWidth().height(54.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliSwitch(checked = toggleChecked, onCheckedChange = { toggleChecked = it })
          LiuliCheckbox(checked = checkChecked, onCheckedChange = { checkChecked = it })
          LiuliButton(
            text = "Glass",
            onClick = { toggleChecked = !toggleChecked },
            size = LiuliButtonSize.Md,
          )
        }
      }
    }
  }
}

private enum class BenchNavKey(val label: String) {
  Feed("Feed"),
  Explore("Explore"),
  Studio("Studio"),
  Profile("Profile"),
}

/**
 * Case 2: High-density dynamic feed behind floating TopAppBar + Search Pill + NavBar + Action Button.
 */
@Composable
private fun DynamicScrollStressScene(isDark: Boolean) {
  val listState = rememberLazyListState()
  val colors = LiuliTheme.colors
  var selectedKey by remember { mutableStateOf(BenchNavKey.Feed) }
  val navItems = remember {
    listOf(
      LiuliNavItem(BenchNavKey.Feed, "Feed") { t -> CatalogIcon(CatalogIcons.LayoutGrid, tint = t, size = 18.dp) },
      LiuliNavItem(BenchNavKey.Explore, "Explore") { t -> CatalogIcon(CatalogIcons.Sparkles, tint = t, size = 18.dp) },
      LiuliNavItem(BenchNavKey.Studio, "Studio") { t -> CatalogIcon(CatalogIcons.SlidersHorizontal, tint = t, size = 18.dp) },
      LiuliNavItem(BenchNavKey.Profile, "Profile") { t -> CatalogIcon(CatalogIcons.Sun, tint = t, size = 18.dp) },
    )
  }

  val palette = remember {
    listOf(
      listOf(Color(0xFF1E3A8A), Color(0xFF0EA5E9), Color(0xFF34D399)),
      listOf(Color(0xFF7C2D12), Color(0xFFEA580C), Color(0xFFFACC15)),
      listOf(Color(0xFF581C87), Color(0xFFDB2777), Color(0xFFFB7185)),
      listOf(Color(0xFF064E3B), Color(0xFF0D9488), Color(0xFF38BDF8)),
    )
  }

  LiuliScaffold(
    containerColor = colors.surfaceBase,
    bottomBarClearance = LiuliNavBarDefaults.ContentBottomPadding,
    topBar = {
      Column(modifier = Modifier.padding(top = 42.dp)) {
        LiuliTopAppBar(
          title = "Dynamic Feed Stress",
          subtitle = "4 floating glass chrome layers",
        )
      }
    },
    bottomBar = {
      LiuliNavBar(
        items = navItems,
        selectedKey = selectedKey,
        onSelect = { selectedKey = it },
        style = LiuliNavBarDefaults.style(isDark = isDark),
        trailingAction = {
          LiuliIconButton(
            size = LiuliNavBarDefaults.CapsuleHeight,
            style = LiuliNavBarDefaults.style(isDark = isDark),
            onClick = {},
          ) {
            CatalogIcon(CatalogIcons.ArrowUp, tint = colors.inkPrimary, size = 20.dp)
          }
        },
      )
    },
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(top = 128.dp, bottom = 120.dp, start = 14.dp, end = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(80, key = { it }) { index ->
        val grad = palette[index % palette.size]
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
            .clip(ContinuousRoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors = grad))
            .padding(16.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText(
              text = "Feed Item #${index + 1} · High Contrast Backdrop",
              style = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
            BasicText(
              text = "Dense visual content scrolling beneath TopAppBar, NavBar, and floating controls to stress real-time backdrop blur & refraction.",
              style = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp),
            )
          }
        }
      }
    }
  }
}

/**
 * Case 3: Large 24dp / 30dp / 36dp frosted glass panels + Dialog/Toast over animated backdrop.
 * Specifically hits Android's KAWASE_THRESHOLD_PX (>42px blur) multi-pass blur path.
 */
@Composable
private fun HeavyFrostStressScene(isDark: Boolean) {
  val backdrop = rememberLiuliBackdropState()
  val phaseProvider = rememberContinuousPhase(periodSeconds = 5f)
  val colors = LiuliTheme.colors
  val toastHostState = rememberLiuliToastHostState()
  var showLoadingDialog by remember { mutableStateOf(false) }

  val frost24 = remember {
    LiuliStyle.Regular.copy(optics = LiuliOpticsSpec.Regular.copy(blurRadius = 24.dp, refractionStrength = 0.62f))
  }
  val frost30 = remember {
    LiuliStyle.Regular.copy(optics = LiuliOpticsSpec.Regular.copy(blurRadius = 30.dp, refractionStrength = 0.62f))
  }
  val frost36 = remember {
    LiuliStyle.Regular.copy(optics = LiuliOpticsSpec.Regular.copy(blurRadius = 36.dp, refractionStrength = 0.62f))
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedStressBackdropCanvas(
      isDark = isDark,
      phaseProvider = phaseProvider,
      modifier = Modifier
        .fillMaxSize()
        .liuliBackdropSource(backdrop),
    )

    CompositionLocalProvider(LocalLiuliBackdropState provides backdrop) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(top = 56.dp, start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        for ((title, style) in listOf(
          "Large Frosted Panel · 24dp Blur" to frost24,
          "Large Frosted Panel · 30dp Blur (Kawase)" to frost30,
          "Large Frosted Panel · 36dp Blur (Kawase)" to frost36,
        )) {
          LiuliSurface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = ContinuousRoundedCornerShape(26.dp),
            style = style,
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              BasicText(
                text = title,
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                  shadow = liuliTextShadow(),
                ),
              )
              BasicText(
                text = "Full-width frosted refraction surface over 60fps dynamic backdrop",
                style = TextStyle(
                  color = colors.inkSecondary,
                  fontSize = 12.sp,
                  shadow = liuliTextShadow(),
                ),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          LiuliButton(
            text = "Loading Dialog",
            onClick = { showLoadingDialog = true },
            modifier = Modifier.weight(1f),
          )
          LiuliButton(
            text = "Show Toast",
            onClick = { toastHostState.show(message = "Heavy frost benchmark toast") },
            modifier = Modifier.weight(1f),
          )
        }
      }

      LiuliToastHost(hostState = toastHostState)

      if (showLoadingDialog) {
        LiuliLoadingDialog(
          message = "Benchmarking Heavy Frost...",
          description = "Nested dialog blur over animated backdrop",
          cancelText = "Close",
          onCancel = { showLoadingDialog = false },
          onDismissRequest = { showLoadingDialog = false },
        )
      }
    }
  }
}

/**
 * Case 4: Scrolling LazyColumn of 2-column glass cards moving over a fixed aurora backdrop.
 * Stresses moving consumers whose relativeOffset changes every frame -> per-frame glassNode re-record.
 */
@Composable
private fun ScrollingGlassFeedStressScene(isDark: Boolean) {
  val backdrop = rememberLiuliBackdropState()
  val listState = rememberLazyListState()
  val colors = LiuliTheme.colors
  val clearStyle = remember { LiuliStyle.Clear }
  val regularStyle = remember { LiuliStyle.Regular }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedStressBackdropCanvas(
      isDark = isDark,
      phaseProvider = { 0.25f },
      modifier = Modifier
        .fillMaxSize()
        .liuliBackdropSource(backdrop, staticContentKey = if (isDark) "bench_dark" else "bench_light"),
    )

    CompositionLocalProvider(LocalLiuliBackdropState provides backdrop) {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(top = 56.dp, bottom = 32.dp, start = 12.dp, end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(30, key = { it }) { rowIdx ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            for (col in 0 until 2) {
              val cardNum = rowIdx * 2 + col + 1
              val isClear = cardNum % 2 == 0
              LiuliSurface(
                modifier = Modifier.weight(1f).height(112.dp),
                shape = ContinuousRoundedCornerShape(22.dp),
                style = if (isClear) clearStyle else regularStyle,
                contentAlignment = Alignment.Center,
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  BasicText(
                    text = if (isClear) "Clear Card #$cardNum" else "Frost Card #$cardNum",
                    style = TextStyle(
                      color = colors.inkPrimary,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.SemiBold,
                      shadow = liuliTextShadow(),
                    ),
                  )
                  BasicText(
                    text = "Moving consumer stress",
                    style = TextStyle(
                      color = colors.inkSecondary,
                      fontSize = 11.sp,
                      shadow = liuliTextShadow(),
                    ),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Case 5: Continuous gesture scrubbing stage for NavBar lens, Tabs lens, Slider, and Buttons.
 */
@Composable
private fun InteractiveLensStressScene(isDark: Boolean) {
  val backdrop = rememberLiuliBackdropState()
  val phaseProvider = rememberContinuousPhase(periodSeconds = 6f)
  val colors = LiuliTheme.colors

  var selectedNav by remember { mutableStateOf(BenchNavKey.Feed) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var sliderValue by remember { mutableFloatStateOf(0.5f) }
  var switchChecked by remember { mutableStateOf(true) }

  val navItems = remember {
    listOf(
      LiuliNavItem(BenchNavKey.Feed, "Feed") { t -> CatalogIcon(CatalogIcons.LayoutGrid, tint = t, size = 18.dp) },
      LiuliNavItem(BenchNavKey.Explore, "Explore") { t -> CatalogIcon(CatalogIcons.Sparkles, tint = t, size = 18.dp) },
      LiuliNavItem(BenchNavKey.Studio, "Studio") { t -> CatalogIcon(CatalogIcons.SlidersHorizontal, tint = t, size = 18.dp) },
      LiuliNavItem(BenchNavKey.Profile, "Profile") { t -> CatalogIcon(CatalogIcons.Sun, tint = t, size = 18.dp) },
    )
  }
  val tabOptions = remember {
    listOf(
      LiuliTabOption(0, "Alpha"),
      LiuliTabOption(1, "Beta"),
      LiuliTabOption(2, "Gamma"),
      LiuliTabOption(3, "Delta"),
    )
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedStressBackdropCanvas(
      isDark = isDark,
      phaseProvider = phaseProvider,
      modifier = Modifier
        .fillMaxSize()
        .liuliBackdropSource(backdrop),
    )

    CompositionLocalProvider(LocalLiuliBackdropState provides backdrop) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(top = 68.dp, start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        LiuliSurface(
          modifier = Modifier.fillMaxWidth(),
          shape = ContinuousRoundedCornerShape(24.dp),
          style = LiuliStyle.Regular,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            BasicText(
              text = "Tabs Lens Scrubbing",
              style = TextStyle(color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            )
            LiuliTabs(
              options = tabOptions,
              selectedValue = selectedTab,
              onValueChange = { selectedTab = it },
              equalWidth = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        LiuliSurface(
          modifier = Modifier.fillMaxWidth(),
          shape = ContinuousRoundedCornerShape(24.dp),
          style = LiuliStyle.Regular,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            BasicText(
              text = "Segmented Slider (${(sliderValue * 100).toInt()}%)",
              style = TextStyle(color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            )
            LiuliSlider(
              value = sliderValue,
              onValueChange = { sliderValue = it },
              step = 0.2f,
              modifier = Modifier.fillMaxWidth(),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiuliSwitch(checked = switchChecked, onCheckedChange = { switchChecked = it })
              LiuliButton(text = "Hold & Pull", onClick = { switchChecked = !switchChecked })
            }
          }
        }
      }

      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 24.dp),
      ) {
        LiuliNavBar(
          items = navItems,
          selectedKey = selectedNav,
          onSelect = { selectedNav = it },
          style = LiuliNavBarDefaults.style(isDark = isDark),
        )
      }
    }
  }
}

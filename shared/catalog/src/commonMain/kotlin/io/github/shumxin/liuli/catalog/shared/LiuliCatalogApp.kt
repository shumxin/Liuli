package io.github.shumxin.liuli.catalog.shared

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliNavBar
import io.github.shumxin.liuli.core.designsystem.LiuliNavBarDefaults
import io.github.shumxin.liuli.core.designsystem.LiuliNavItem
import io.github.shumxin.liuli.core.designsystem.LiuliScaffold
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastHost
import io.github.shumxin.liuli.core.designsystem.LiuliTopAppBar
import io.github.shumxin.liuli.core.designsystem.rememberLiuliNavBarCollapseState
import io.github.shumxin.liuli.core.designsystem.rememberLiuliScrollEdgeProgress
import io.github.shumxin.liuli.core.designsystem.rememberLiuliToastHostState
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.liuliPlatformBanner
import io.github.shumxin.liuli.core.model.liuliPlatformSdkInt
import io.github.shumxin.liuli.core.optics.liuliShaderCompileFailed
import io.github.shumxin.liuli.feature.components.ComponentDetailRoute
import io.github.shumxin.liuli.feature.components.ComponentsRoute
import io.github.shumxin.liuli.feature.components.findLiuliComponentHeader
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor
import io.github.shumxin.liuli.feature.controls.ControlsRoute
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.gallery.GalleryRoute
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons
import kotlinx.coroutines.launch

@Composable
expect fun LiuliPlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

private val DetailEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private enum class CatalogNavKey(val label: String, val appBarTitle: String) {
  Components("Components", "Liuli"),
  Gallery("Gallery", "Gallery"),
  Controls("Controls", "Controls Lab"),
}

/**
 * Shared Liquid Glass Catalog app rendered identically on Android (AGSL `RenderNode`) and
 * HarmonyOS (`ovCompose` Skiko `RuntimeEffect`).
 */
@Composable
fun LiuliCatalogApp(
  controlsState: ControlsUiState? = null,
  onControlsStateChange: ((ControlsUiState) -> Unit)? = null,
  onDarkThemeChanged: (Boolean) -> Unit = {},
  onOpenMaterial3Demo: (() -> Unit)? = null,
  initialBenchmarkCase: String? = null,
  initialComponentId: String? = null,
  initialTab: String? = null,
) {
  var internalControls by remember { mutableStateOf(ControlsUiState()) }
  val activeControls = controlsState ?: internalControls
  val updateControls: (ControlsUiState) -> Unit = { next ->
    internalControls = next
    onControlsStateChange?.invoke(next)
  }

  var activeBenchmarkCase by remember(initialBenchmarkCase) { mutableStateOf(initialBenchmarkCase) }
  if (activeBenchmarkCase != null) {
    SideEffect {
      onDarkThemeChanged(activeControls.darkTheme)
    }
    LiuliPlatformBackHandler(enabled = true) {
      activeBenchmarkCase = null
    }
    LiuliBenchmarkRoute(
      initialCaseId = activeBenchmarkCase,
      controlsState = activeControls,
      onControlsStateChange = updateControls,
      onBack = { activeBenchmarkCase = null },
    )
    return
  }

  val resolvedInitialTab = remember(initialTab) {
    when (initialTab?.lowercase()) {
      "gallery" -> CatalogNavKey.Gallery
      "controls" -> CatalogNavKey.Controls
      else -> CatalogNavKey.Components
    }
  }
  var selectedTab by remember(resolvedInitialTab) { mutableStateOf(resolvedInitialTab) }
  var selectedComponentId by remember(initialComponentId) { mutableStateOf(initialComponentId) }

  val componentsListState = rememberLazyListState()
  val galleryListState = rememberLazyListState()
  val controlsListState = rememberLazyListState()
  val navCollapseState = rememberLiuliNavBarCollapseState()
  val toastHostState = rememberLiuliToastHostState()

  val activeDetailId = if (selectedTab == CatalogNavKey.Components) selectedComponentId else null
  val activeDetailHeader = remember(activeDetailId) {
    activeDetailId?.let { findLiuliComponentHeader(it) }
  }
  val detailListState = remember(activeDetailId) { LazyListState() }

  SideEffect {
    onDarkThemeChanged(activeControls.darkTheme)
  }

  LiuliPlatformBackHandler(enabled = activeDetailId != null) {
    selectedComponentId = null
  }

  val activeListState = when {
    activeDetailId != null -> detailListState
    selectedTab == CatalogNavKey.Components -> componentsListState
    selectedTab == CatalogNavKey.Gallery -> galleryListState
    else -> controlsListState
  }
  val scope = rememberCoroutineScope()

  val navItems = remember {
    listOf(
      LiuliNavItem(
        key = CatalogNavKey.Components,
        label = CatalogNavKey.Components.label,
        icon = { tint -> CatalogIcon(CatalogIcons.LayoutGrid, tint = tint, size = 18.dp) },
      ),
      LiuliNavItem(
        key = CatalogNavKey.Gallery,
        label = CatalogNavKey.Gallery.label,
        icon = { tint -> CatalogIcon(CatalogIcons.Sparkles, tint = tint, size = 18.dp) },
      ),
      LiuliNavItem(
        key = CatalogNavKey.Controls,
        label = CatalogNavKey.Controls.label,
        icon = { tint -> CatalogIcon(CatalogIcons.SlidersHorizontal, tint = tint, size = 18.dp) },
      ),
    )
  }

  LiuliTheme(
    darkTheme = activeControls.darkTheme,
    performanceMode = activeControls.performanceMode,
    accessibility = activeControls.accessibility,
  ) {
    val colors = LiuliTheme.colors
    val activeTier = LiuliCapabilities.resolveTier(
      sdkInt = liuliPlatformSdkInt(),
      performanceMode = activeControls.performanceMode,
      accessibility = activeControls.accessibility,
      shaderCompileFailed = liuliShaderCompileFailed,
    )
    val scrollEdgeProgress = rememberLiuliScrollEdgeProgress(activeListState)

    LiuliScaffold(
      modifier = Modifier.nestedScroll(navCollapseState.nestedScrollConnection),
      containerColor = colors.surfaceBase,
      bottomBarClearance = if (activeDetailId == null) LiuliNavBarDefaults.ContentBottomPadding else 0.dp,
      topBar = {
        val subtitleText = activeDetailHeader?.subtitle ?: liuliPlatformBanner(activeTier)
        val titleText = activeDetailHeader?.name ?: selectedTab.appBarTitle

        val themeToggleAction: @Composable RowScope.() -> Unit = {
          if (activeDetailId == null && onOpenMaterial3Demo != null) {
            LiuliIconButton(
              onClick = onOpenMaterial3Demo,
            ) {
              BasicText(
                text = "M3",
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )
            }
          }
          LiuliIconButton(
            onClick = {
              updateControls(activeControls.copy(darkTheme = !activeControls.darkTheme))
            },
          ) {
            CatalogIcon(
              imageVector = if (activeControls.darkTheme) CatalogIcons.Sun else CatalogIcons.Moon,
              tint = colors.inkPrimary,
              size = 18.dp,
            )
          }
        }

        LiuliTopAppBar(
          title = titleText,
          subtitle = subtitleText,
          scrollEdgeProgress = scrollEdgeProgress,
          navigationIcon = if (activeDetailId != null) {
            {
              LiuliIconButton(
                onClick = { selectedComponentId = null },
              ) {
                CatalogIcon(
                  imageVector = CatalogIcons.ArrowLeft,
                  tint = colors.inkPrimary,
                  size = 19.dp,
                )
              }
            }
          } else {
            null
          },
          actions = themeToggleAction,
        )
      },
      toastHost = {
        LiuliToastHost(hostState = toastHostState)
      },
      bottomBar = {
        LiuliNavBar(
          modifier = Modifier.liuliPromoAnchor("nav_bar"),
          items = navItems,
          selectedKey = selectedTab,
          onSelect = { key ->
            selectedTab = key
            navCollapseState.expand()
          },
          onReselect = {
            scope.launch { activeListState.animateScrollToItem(0) }
            navCollapseState.expand()
          },
          visible = activeDetailId == null,
          collapsed = navCollapseState.isCollapsed,
          onExpand = { navCollapseState.expand() },
          style = LiuliNavBarDefaults.style(isDark = activeControls.darkTheme).copy(
            scrimOpacity = if (activeControls.darkTheme) {
              activeControls.scrimOpacity
            } else {
              maxOf(activeControls.scrimOpacity, 0.42f)
            },
          ),
          trailingAction = {
            LiuliIconButton(
              size = LiuliNavBarDefaults.CapsuleHeight,
              style = LiuliNavBarDefaults.style(isDark = activeControls.darkTheme).copy(
                scrimOpacity = if (activeControls.darkTheme) {
                  activeControls.scrimOpacity
                } else {
                  maxOf(activeControls.scrimOpacity, 0.42f)
                },
              ),
              onClick = {
                scope.launch { activeListState.animateScrollToItem(0) }
                navCollapseState.expand()
              },
            ) {
              CatalogIcon(
                imageVector = CatalogIcons.ArrowUp,
                tint = colors.inkPrimary,
                size = 20.dp,
              )
            }
          },
        )
      },
    ) {
      when (selectedTab) {
        CatalogNavKey.Components -> {
          AnimatedContent(
            targetState = selectedComponentId,
            transitionSpec = {
              if (targetState != null) {
                (slideInHorizontally(tween(280, easing = DetailEase)) { it / 4 } +
                  fadeIn(tween(240, easing = DetailEase))) togetherWith
                  (slideOutHorizontally(tween(240, easing = DetailEase)) { -it / 8 } +
                    fadeOut(tween(180)))
              } else {
                (slideInHorizontally(tween(260, easing = DetailEase)) { -it / 8 } +
                  fadeIn(tween(220, easing = DetailEase))) togetherWith
                  (slideOutHorizontally(tween(240, easing = DetailEase)) { it / 4 } +
                    fadeOut(tween(180)))
              }
            },
            label = "componentsNav",
          ) { compId ->
            if (compId == null) {
              ComponentsRoute(
                listState = componentsListState,
                onOpenComponent = { id ->
                  selectedComponentId = id
                  navCollapseState.expand()
                },
                onShowToast = { msg, kind -> toastHostState.show(message = msg, kind = kind) },
              )
            } else {
              ComponentDetailRoute(
                componentId = compId,
                listState = detailListState,
                onShowToast = { msg, kind -> toastHostState.show(message = msg, kind = kind) },
              )
            }
          }
        }

        CatalogNavKey.Gallery -> GalleryRoute(listState = galleryListState)

        CatalogNavKey.Controls -> ControlsRoute(
          uiState = activeControls,
          onUiStateChange = updateControls,
          listState = controlsListState,
          onOpenBenchmarkLab = { activeBenchmarkCase = LiuliBenchmarkCase.GlassMatrix.id },
        )
      }
    }
  }
}

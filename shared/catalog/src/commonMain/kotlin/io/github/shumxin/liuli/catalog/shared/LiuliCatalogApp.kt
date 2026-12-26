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
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.shumxin.liuli.core.designsystem.LiuliScaffold
import io.github.shumxin.liuli.core.designsystem.LiuliTabBar
import io.github.shumxin.liuli.core.designsystem.LiuliTabItem
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastHost
import io.github.shumxin.liuli.core.designsystem.LiuliTopAppBar
import io.github.shumxin.liuli.core.designsystem.rememberLiuliScrollEdgeProgress
import io.github.shumxin.liuli.core.designsystem.rememberLiuliTabBarCollapseState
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
import io.github.shumxin.liuli.feature.controls.ControlsRoute
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.gallery.GalleryRoute
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons
import kotlinx.coroutines.launch

@Composable
expect fun LiuliPlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

private val DetailEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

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
) {
  var internalControls by remember { mutableStateOf(ControlsUiState()) }
  val activeControls = controlsState ?: internalControls
  val updateControls: (ControlsUiState) -> Unit = { next ->
    internalControls = next
    onControlsStateChange?.invoke(next)
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedComponentId by remember { mutableStateOf<String?>(null) }

  val componentsListState = rememberLazyListState()
  val galleryListState = rememberLazyListState()
  val controlsListState = rememberLazyListState()
  val tabCollapseState = rememberLiuliTabBarCollapseState()
  val toastHostState = rememberLiuliToastHostState()

  val activeDetailId = if (selectedTab == 0) selectedComponentId else null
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
    selectedTab == 0 -> componentsListState
    selectedTab == 1 -> galleryListState
    else -> controlsListState
  }
  val scope = rememberCoroutineScope()

  val tabs = remember {
    listOf(
      LiuliTabItem(
        label = "Components",
        icon = { tint -> CatalogIcon(CatalogIcons.LayoutGrid, tint = tint, size = 18.dp) },
      ),
      LiuliTabItem(
        label = "Gallery",
        icon = { tint -> CatalogIcon(CatalogIcons.Sparkles, tint = tint, size = 18.dp) },
      ),
      LiuliTabItem(
        label = "Controls",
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
      modifier = Modifier.nestedScroll(tabCollapseState.nestedScrollConnection),
      containerColor = colors.surfaceBase,
      topBar = {
        val subtitleText = activeDetailHeader?.subtitle ?: liuliPlatformBanner(activeTier)
        val titleText = activeDetailHeader?.name ?: when (selectedTab) {
          0 -> "Liuli"
          1 -> "Gallery"
          else -> "Controls Lab"
        }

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
      bottomBar = if (activeDetailId == null) {
        {
          LiuliTabBar(
            items = tabs,
            selectedIndex = selectedTab,
            onSelect = { idx ->
              selectedTab = idx
              tabCollapseState.isCollapsed = false
            },
            collapsed = tabCollapseState.isCollapsed,
            onExpand = { tabCollapseState.isCollapsed = false },
            style = LiuliStyle.Regular.copy(
              rimStyle = LiuliRimStyle.Field,
              scrimOpacity = activeControls.scrimOpacity,
              shadowElevation = 14.dp,
            ),
            trailingAction = {
              LiuliIconButton(
                size = 56.dp,
                onClick = {
                  scope.launch { activeListState.animateScrollToItem(0) }
                  tabCollapseState.isCollapsed = false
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
        }
      } else {
        null
      },
    ) {
      when (selectedTab) {
        0 -> {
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
                  tabCollapseState.isCollapsed = false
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

        1 -> GalleryRoute(listState = galleryListState)

        else -> ControlsRoute(
          uiState = activeControls,
          onUiStateChange = updateControls,
          listState = controlsListState,
        )
      }
    }
  }
}

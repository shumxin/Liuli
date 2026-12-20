package io.github.shumxin.liuli.catalog

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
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
import io.github.shumxin.liuli.feature.components.ComponentDetailRoute
import io.github.shumxin.liuli.feature.components.ComponentsRoute
import io.github.shumxin.liuli.feature.components.findLiuliComponentHeader
import io.github.shumxin.liuli.feature.controls.ControlsRoute
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.gallery.GalleryRoute
import io.github.shumxin.liuli.feature.m3demo.Material3AdapterRoute
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    setContent {
      LiuliCatalogApp()
    }
  }
}

private val DetailEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun LiuliCatalogApp() {
  var controlsState by remember { mutableStateOf(ControlsUiState()) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedComponentId by remember { mutableStateOf<String?>(null) }
  var showMaterial3Demo by remember { mutableStateOf(false) }

  val componentsListState = rememberLazyListState()
  val galleryListState = rememberLazyListState()
  val controlsListState = rememberLazyListState()
  val tabCollapseState = rememberLiuliTabBarCollapseState()
  val toastHostState = rememberLiuliToastHostState()

  if (showMaterial3Demo) {
    BackHandler { showMaterial3Demo = false }
    Material3AdapterRoute(
      darkTheme = controlsState.darkTheme,
      onToggleDarkTheme = {
        controlsState = controlsState.copy(darkTheme = !controlsState.darkTheme)
      },
      onBack = { showMaterial3Demo = false },
      performanceMode = controlsState.performanceMode,
      accessibility = controlsState.accessibility,
    )
    return
  }

  val activeDetailId = if (selectedTab == 0) selectedComponentId else null
  val activeDetailHeader = remember(activeDetailId) {
    activeDetailId?.let { findLiuliComponentHeader(it) }
  }
  val detailListState = remember(activeDetailId) { LazyListState() }

  val view = LocalView.current
  SideEffect {
    val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = !controlsState.darkTheme
    controller.isAppearanceLightNavigationBars = !controlsState.darkTheme
  }

  if (activeDetailId != null) {
    BackHandler { selectedComponentId = null }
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
      LiuliTabItem(label = "Components", glyph = "❖"),
      LiuliTabItem(label = "Gallery", glyph = "✦"),
      LiuliTabItem(label = "Controls", glyph = "◎"),
    )
  }

  LiuliTheme(
    darkTheme = controlsState.darkTheme,
    performanceMode = controlsState.performanceMode,
    accessibility = controlsState.accessibility,
  ) {
    val colors = LiuliTheme.colors
    val activeTier = LiuliCapabilities.resolveTier(
      sdkInt = Build.VERSION.SDK_INT,
      performanceMode = controlsState.performanceMode,
      accessibility = controlsState.accessibility,
    )
    val scrollEdgeProgress = rememberLiuliScrollEdgeProgress(activeListState)

    LiuliScaffold(
      modifier = Modifier.nestedScroll(tabCollapseState.nestedScrollConnection),
      containerColor = colors.surfaceBase,
      topBar = {
        val subtitleText = activeDetailHeader?.subtitle
          ?: "${activeTier.name} · API ${Build.VERSION.SDK_INT}"
        val titleText = activeDetailHeader?.name ?: when (selectedTab) {
          0 -> "Liuli"
          1 -> "Gallery"
          else -> "Controls Lab"
        }

        val themeToggleAction: @Composable RowScope.() -> Unit = {
          if (activeDetailId == null) {
            LiuliIconButton(
              onClick = { showMaterial3Demo = true },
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
              controlsState = controlsState.copy(darkTheme = !controlsState.darkTheme)
            },
          ) {
            BasicText(
              text = if (controlsState.darkTheme) "☀" else "☾",
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
              ),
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
                BasicText(
                  text = "←",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                  ),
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
              scrimOpacity = controlsState.scrimOpacity,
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
                BasicText(
                  text = "↑",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                  ),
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
          uiState = controlsState,
          onUiStateChange = { controlsState = it },
          listState = controlsListState,
        )
      }
    }
  }
}

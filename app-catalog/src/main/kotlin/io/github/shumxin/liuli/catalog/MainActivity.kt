package io.github.shumxin.liuli.catalog

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
import io.github.shumxin.liuli.core.designsystem.LiuliCollapsingTopAppBar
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
import io.github.shumxin.liuli.feature.components.ComponentsRoute
import io.github.shumxin.liuli.feature.controls.ControlsRoute
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.gallery.GalleryRoute
import io.github.shumxin.liuli.feature.m3demo.Material3AdapterRoute
import io.github.shumxin.liuli.feature.overlays.OverlaysRoute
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

@Composable
private fun LiuliCatalogApp() {
  var controlsState by remember { mutableStateOf(ControlsUiState()) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var showMaterial3Demo by remember { mutableStateOf(false) }

  val galleryListState = rememberLazyListState()
  val componentsListState = rememberLazyListState()
  val overlaysListState = rememberLazyListState()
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

  val activeListState = when (selectedTab) {
    0 -> galleryListState
    1 -> componentsListState
    2 -> overlaysListState
    else -> controlsListState
  }
  val scope = rememberCoroutineScope()

  val tabs = remember {
    listOf(
      LiuliTabItem(label = "Gallery", glyph = "✦"),
      LiuliTabItem(label = "Kit", glyph = "❖"),
      LiuliTabItem(label = "Overlays", glyph = "◈"),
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
        val subtitleText = "${activeTier.name} · API ${Build.VERSION.SDK_INT}"
        val themeToggleAction: @Composable RowScope.() -> Unit = {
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
        if (selectedTab == 1) {
          LiuliCollapsingTopAppBar(
            title = "Components",
            subtitle = subtitleText,
            collapseProgress = scrollEdgeProgress,
            actions = themeToggleAction,
          )
        } else {
          LiuliTopAppBar(
            title = when (selectedTab) {
              0 -> "Liuli"
              2 -> "Overlays"
              else -> "Controls Lab"
            },
            subtitle = subtitleText,
            scrollEdgeProgress = scrollEdgeProgress,
            actions = themeToggleAction,
          )
        }
      },
      toastHost = {
        LiuliToastHost(hostState = toastHostState)
      },
      bottomBar = {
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
      },
    ) {
      when (selectedTab) {
        0 -> GalleryRoute(listState = galleryListState)
        1 -> ComponentsRoute(
          listState = componentsListState,
          onShowToast = { msg, kind -> toastHostState.show(message = msg, kind = kind) },
        )
        2 -> OverlaysRoute(
          listState = overlaysListState,
          onShowToast = { msg, kind -> toastHostState.show(message = msg, kind = kind) },
        )
        else -> ControlsRoute(
          uiState = controlsState,
          onUiStateChange = { controlsState = it },
          listState = controlsListState,
        )
      }
    }
  }
}

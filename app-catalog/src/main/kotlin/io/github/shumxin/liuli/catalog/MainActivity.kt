package io.github.shumxin.liuli.catalog

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliTabBar
import io.github.shumxin.liuli.core.designsystem.LiuliTabItem
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliTopAppBar
import io.github.shumxin.liuli.core.designsystem.rememberLiuliScrollEdgeProgress
import io.github.shumxin.liuli.core.designsystem.rememberLiuliTabBarCollapseState
import io.github.shumxin.liuli.core.model.LiuliCapabilities
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.feature.controls.ControlsRoute
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.gallery.GalleryRoute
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

  val galleryListState = rememberLazyListState()
  val controlsListState = rememberLazyListState()
  val activeListState = if (selectedTab == 0) galleryListState else controlsListState
  val tabCollapseState = rememberLiuliTabBarCollapseState()
  val scope = rememberCoroutineScope()

  val tabs = remember {
    listOf(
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
    val backdropState = rememberLiuliBackdropState(backgroundColor = colors.surfaceBase)
    val activeTier = LiuliCapabilities.resolveTier(
      sdkInt = Build.VERSION.SDK_INT,
      performanceMode = controlsState.performanceMode,
      accessibility = controlsState.accessibility,
    )
    val scrollEdgeProgress = rememberLiuliScrollEdgeProgress(activeListState)

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.surfaceBase)
        .nestedScroll(tabCollapseState.nestedScrollConnection),
    ) {
      // Sibling backdrop source layer — explicitly clear LocalLiuliBackdropState inside
      // content so child controls never attempt to sample their own ancestor layer.
      Box(
        modifier = Modifier
          .fillMaxSize()
          .liuliBackdropSource(backdropState),
      ) {
        CompositionLocalProvider(LocalLiuliBackdropState provides null) {
          if (selectedTab == 0) {
            GalleryRoute(listState = galleryListState)
          } else {
            ControlsRoute(
              uiState = controlsState,
              onUiStateChange = { controlsState = it },
              listState = controlsListState,
            )
          }
        }
      }

      // Floating overlay chrome sampling the sibling backdropState
      CompositionLocalProvider(LocalLiuliBackdropState provides backdropState) {
        // Floating Top App Bar + Scroll Edge Effect
        LiuliTopAppBar(
          title = if (selectedTab == 0) "Liuli" else "Controls Lab",
          subtitle = "${activeTier.name} · API ${Build.VERSION.SDK_INT}",
          scrollEdgeProgress = scrollEdgeProgress,
          modifier = Modifier.align(Alignment.TopCenter),
          actions = {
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
          },
        )

        // Floating Tab Bar with drag scrubbing, scroll-collapse, and detached action pill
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
          modifier = Modifier.align(Alignment.BottomCenter),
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
    }
  }
}

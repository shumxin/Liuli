package io.github.shumxin.liquidglass.catalog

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
import io.github.shumxin.liquidglass.core.backdrop.LocalGlassBackdropState
import io.github.shumxin.liquidglass.core.backdrop.glassBackdropSource
import io.github.shumxin.liquidglass.core.backdrop.rememberGlassBackdropState
import io.github.shumxin.liquidglass.core.designsystem.GlassFloatingTabBar
import io.github.shumxin.liquidglass.core.designsystem.GlassIconButton
import io.github.shumxin.liquidglass.core.designsystem.GlassTabItem
import io.github.shumxin.liquidglass.core.designsystem.GlassTopAppBar
import io.github.shumxin.liquidglass.core.designsystem.LiquidGlassTheme
import io.github.shumxin.liquidglass.core.designsystem.rememberGlassTabBarCollapseState
import io.github.shumxin.liquidglass.core.designsystem.rememberScrollEdgeProgress
import io.github.shumxin.liquidglass.core.model.GlassCapabilities
import io.github.shumxin.liquidglass.core.model.GlassRimStyle
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.feature.controls.ControlsRoute
import io.github.shumxin.liquidglass.feature.controls.ControlsUiState
import io.github.shumxin.liquidglass.feature.gallery.GalleryRoute
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    setContent {
      LiquidGlassCatalogApp()
    }
  }
}

@Composable
private fun LiquidGlassCatalogApp() {
  var controlsState by remember { mutableStateOf(ControlsUiState()) }
  var selectedTab by remember { mutableIntStateOf(0) }

  val galleryListState = rememberLazyListState()
  val controlsListState = rememberLazyListState()
  val activeListState = if (selectedTab == 0) galleryListState else controlsListState
  val tabCollapseState = rememberGlassTabBarCollapseState()
  val scope = rememberCoroutineScope()

  val tabs = remember {
    listOf(
      GlassTabItem(label = "Gallery", glyph = "✦"),
      GlassTabItem(label = "Controls", glyph = "◎"),
    )
  }

  LiquidGlassTheme(
    darkTheme = controlsState.darkTheme,
    performanceMode = controlsState.performanceMode,
    accessibility = controlsState.accessibility,
  ) {
    val colors = LiquidGlassTheme.colors
    val backdropState = rememberGlassBackdropState(backgroundColor = colors.surfaceBase)
    val activeTier = GlassCapabilities.resolveTier(
      sdkInt = Build.VERSION.SDK_INT,
      performanceMode = controlsState.performanceMode,
      accessibility = controlsState.accessibility,
    )
    val scrollEdgeProgress = rememberScrollEdgeProgress(activeListState)

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.surfaceBase)
        .nestedScroll(tabCollapseState.nestedScrollConnection),
    ) {
      // Sibling backdrop source layer — explicitly clear LocalGlassBackdropState inside
      // content so child controls never attempt to sample their own ancestor layer.
      Box(
        modifier = Modifier
          .fillMaxSize()
          .glassBackdropSource(backdropState),
      ) {
        CompositionLocalProvider(LocalGlassBackdropState provides null) {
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
      CompositionLocalProvider(LocalGlassBackdropState provides backdropState) {
        // Floating Top App Bar + Scroll Edge Effect
        GlassTopAppBar(
          title = if (selectedTab == 0) "LiquidGlass" else "Controls Lab",
          subtitle = "${activeTier.name} · API ${Build.VERSION.SDK_INT}",
          scrollEdgeProgress = scrollEdgeProgress,
          modifier = Modifier.align(Alignment.TopCenter),
          actions = {
            GlassIconButton(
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
        GlassFloatingTabBar(
          items = tabs,
          selectedIndex = selectedTab,
          onSelect = { idx ->
            selectedTab = idx
            tabCollapseState.isCollapsed = false
          },
          collapsed = tabCollapseState.isCollapsed,
          onExpand = { tabCollapseState.isCollapsed = false },
          style = GlassStyle.Regular.copy(
            rimStyle = GlassRimStyle.Field,
            scrimOpacity = controlsState.scrimOpacity,
            shadowElevation = 14.dp,
          ),
          modifier = Modifier.align(Alignment.BottomCenter),
          trailingAction = {
            GlassIconButton(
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

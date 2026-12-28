package io.github.shumxin.liuli.catalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.shumxin.liuli.catalog.shared.LiuliCatalogApp
import io.github.shumxin.liuli.feature.components.LiuliPromoAnchors
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.m3demo.Material3AdapterRoute

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    val promoScene = intent?.getStringExtra("promo_scene")
    LiuliPromoAnchors.enabled = !promoScene.isNullOrBlank()
    val initialBenchmarkCase = intent?.getStringExtra("benchmark_case")
    val initialComponentId = intent?.getStringExtra("promo_component")
      ?: PromoScenes.initialComponentFor(promoScene)
    val initialTab = intent?.getStringExtra("promo_tab")
    val initialDarkTheme = intent?.let {
      if (it.hasExtra("benchmark_dark")) it.getBooleanExtra("benchmark_dark", true) else null
    }
    setContent {
      AndroidLiuliCatalogRoot(
        initialBenchmarkCase = initialBenchmarkCase,
        initialComponentId = initialComponentId,
        initialTab = initialTab,
        initialDarkTheme = initialDarkTheme,
        promoScene = promoScene,
      )
    }
  }
}

@Composable
private fun AndroidLiuliCatalogRoot(
  initialBenchmarkCase: String? = null,
  initialComponentId: String? = null,
  initialTab: String? = null,
  initialDarkTheme: Boolean? = null,
  promoScene: String? = null,
) {
  var controlsState by remember {
    mutableStateOf(
      if (initialDarkTheme != null) ControlsUiState(darkTheme = initialDarkTheme) else ControlsUiState()
    )
  }
  var activeComponentId by remember(initialComponentId) { mutableStateOf(initialComponentId) }
  var showMaterial3Demo by remember { mutableStateOf(false) }
  val view = LocalView.current

  fun syncSystemBars(darkTheme: Boolean) {
    val window = (view.context as? android.app.Activity)?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = !darkTheme
    controller.isAppearanceLightNavigationBars = !darkTheme
  }

  PromoDirectorEffect(
    sceneId = promoScene,
    onSetDarkTheme = { dark ->
      controlsState = controlsState.copy(darkTheme = dark)
      syncSystemBars(dark)
    },
    onSetComponentId = { compId ->
      activeComponentId = compId
    },
  )

  if (showMaterial3Demo) {
    BackHandler { showMaterial3Demo = false }
    Material3AdapterRoute(
      darkTheme = controlsState.darkTheme,
      onToggleDarkTheme = {
        val next = !controlsState.darkTheme
        controlsState = controlsState.copy(darkTheme = next)
        syncSystemBars(next)
      },
      onBack = { showMaterial3Demo = false },
      performanceMode = controlsState.performanceMode,
      accessibility = controlsState.accessibility,
    )
    return
  }

  LiuliCatalogApp(
    controlsState = controlsState,
    onControlsStateChange = { controlsState = it },
    onDarkThemeChanged = ::syncSystemBars,
    onOpenMaterial3Demo = { showMaterial3Demo = true },
    initialBenchmarkCase = initialBenchmarkCase,
    initialComponentId = activeComponentId,
    initialTab = initialTab,
  )
}

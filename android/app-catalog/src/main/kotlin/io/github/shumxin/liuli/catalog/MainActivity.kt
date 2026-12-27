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
import io.github.shumxin.liuli.feature.controls.ControlsUiState
import io.github.shumxin.liuli.feature.m3demo.Material3AdapterRoute

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    val initialBenchmarkCase = intent?.getStringExtra("benchmark_case")
    val initialDarkTheme = intent?.let {
      if (it.hasExtra("benchmark_dark")) it.getBooleanExtra("benchmark_dark", true) else null
    }
    setContent {
      AndroidLiuliCatalogRoot(
        initialBenchmarkCase = initialBenchmarkCase,
        initialDarkTheme = initialDarkTheme,
      )
    }
  }
}

@Composable
private fun AndroidLiuliCatalogRoot(
  initialBenchmarkCase: String? = null,
  initialDarkTheme: Boolean? = null,
) {
  var controlsState by remember {
    mutableStateOf(
      if (initialDarkTheme != null) ControlsUiState(darkTheme = initialDarkTheme) else ControlsUiState()
    )
  }
  var showMaterial3Demo by remember { mutableStateOf(false) }
  val view = LocalView.current

  fun syncSystemBars(darkTheme: Boolean) {
    val window = (view.context as? android.app.Activity)?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = !darkTheme
    controller.isAppearanceLightNavigationBars = !darkTheme
  }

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
  )
}

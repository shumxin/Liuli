package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState

/**
 * Ambient inset-aware content padding published by [LiuliScaffold], combining system bar &
 * display cutout insets with active floating [LiuliTopAppBar] / [LiuliTabBar] clearance.
 */
val LocalLiuliScaffoldPadding = compositionLocalOf { PaddingValues(0.dp) }

/**
 * One-stop page scaffold for Liuli apps.
 *
 * Structurally separates the live backdrop source ([content]) from floating Liuli chrome
 * ([topBar], [bottomBar], [floatingActionButton], [toastHost]) via [LiuliBackdropHost]:
 * - Inline widgets inside [content] receive `LocalLiuliBackdropState = null` (preventing
 *   accidental cyclic `RenderNode` self-sampling).
 * - Floating bars and toast hosts automatically refract live scrolling content behind them.
 * - Cross-window overlays (`LiuliDialog`, `LiuliBottomSheet`, `LiuliDropdownMenu`) opened from
 *   anywhere inside [content] inherit `LocalLiuliWindowBackdropState` to refract the host screen.
 * - [LocalLiuliScaffoldPadding] propagates exact system-bar + floating-chrome clearance for
 *   scrolling lists inside [content].
 */
@Composable
fun LiuliScaffold(
  modifier: Modifier = Modifier,
  containerColor: Color = LiuliTheme.colors.surfaceBase,
  contentWindowInsets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
  topBarClearance: Dp = LiuliTopAppBarDefaults.ContentTopPadding,
  bottomBarClearance: Dp = LiuliTabBarDefaults.ContentBottomPadding,
  backdrop: LiuliBackdropState = rememberLiuliBackdropState(backgroundColor = containerColor),
  sweepState: LiuliSweepState = rememberLiuliSweepState(),
  topBar: (@Composable () -> Unit)? = null,
  bottomBar: (@Composable () -> Unit)? = null,
  floatingActionButton: (@Composable () -> Unit)? = null,
  toastHost: (@Composable () -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val layoutDirection = LocalLayoutDirection.current
  val insetPadding = contentWindowInsets.asPaddingValues()
  val scaffoldPadding = PaddingValues(
    start = insetPadding.calculateStartPadding(layoutDirection),
    top = insetPadding.calculateTopPadding() + if (topBar != null) topBarClearance else 0.dp,
    end = insetPadding.calculateEndPadding(layoutDirection),
    bottom = insetPadding.calculateBottomPadding() + if (bottomBar != null) bottomBarClearance else 0.dp,
  )

  LiuliSweepHost(
    state = sweepState,
    modifier = modifier.fillMaxSize(),
  ) {
    LiuliBackdropHost(
      backdrop = backdrop,
      modifier = Modifier
        .fillMaxSize()
        .background(containerColor),
      content = {
        CompositionLocalProvider(LocalLiuliScaffoldPadding provides scaffoldPadding) {
          content()
        }
      },
      overlay = {
        if (topBar != null) {
          Box(modifier = Modifier.align(Alignment.TopCenter)) {
            topBar()
          }
        }

        if (toastHost != null) {
          Box(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .statusBarsPadding()
              .padding(top = if (topBar != null) 70.dp else 12.dp, start = 16.dp, end = 16.dp),
          ) {
            toastHost()
          }
        }

        if (floatingActionButton != null) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .navigationBarsPadding()
              .padding(end = 20.dp, bottom = if (bottomBar != null) 92.dp else 20.dp),
          ) {
            floatingActionButton()
          }
        }

        if (bottomBar != null) {
          Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            bottomBar()
          }
        }
      },
    )
  }
}

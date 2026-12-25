package io.github.shumxin.liuli.catalog.shared

import androidx.compose.runtime.Composable

@Composable
actual fun LiuliPlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
  // Handled by ArkUI Index.ets onBackPress() forwarding into Compose.
}

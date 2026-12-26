package io.github.shumxin.liuli.catalog.shared

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.window.ComposeArkUIViewController
import io.github.shumxin.liuli.core.designsystem.LocalLiuliPlatformSystemInsets
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.invoke
import kotlinx.coroutines.initMainHandler
import platform.ohos.napi_env
import platform.ohos.napi_value
import kotlin.experimental.ExperimentalNativeApi

private val ohosSystemBarInsets = mutableStateOf(WindowInsets(0, 0, 0, 0))

@OptIn(ExperimentalForeignApi::class)
private var ohosDarkThemeCallback: CPointer<CFunction<(Int) -> Unit>>? = null

@OptIn(ExperimentalNativeApi::class)
@CName("LiuliUpdateSystemBarInsets")
fun LiuliUpdateSystemBarInsets(leftPx: Int, topPx: Int, rightPx: Int, bottomPx: Int) {
  ohosSystemBarInsets.value = WindowInsets(
    left = leftPx.coerceAtLeast(0),
    top = topPx.coerceAtLeast(0),
    right = rightPx.coerceAtLeast(0),
    bottom = bottomPx.coerceAtLeast(0),
  )
}

@OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class)
@CName("LiuliSetDarkThemeCallback")
fun LiuliSetDarkThemeCallback(callback: CPointer<CFunction<(Int) -> Unit>>?) {
  ohosDarkThemeCallback = callback
}

@OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class)
@CName("MainArkUIViewController")
fun MainArkUIViewController(env: napi_env): napi_value {
  initMainHandler(env)
  return ComposeArkUIViewController(env) {
    CompositionLocalProvider(
      LocalLiuliPlatformSystemInsets provides ohosSystemBarInsets.value,
    ) {
      LiuliCatalogApp(
        onDarkThemeChanged = { isDark ->
          ohosDarkThemeCallback?.invoke(if (isDark) 1 else 0)
        },
      )
    }
  }
}

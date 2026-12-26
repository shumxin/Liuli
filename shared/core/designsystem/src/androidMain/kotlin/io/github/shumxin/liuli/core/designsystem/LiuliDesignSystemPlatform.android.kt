package io.github.shumxin.liuli.core.designsystem

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import java.text.Normalizer

private val AndroidCombiningMarks = Regex("\\p{InCombiningDiacriticalMarks}+")

internal actual fun liuliFullScreenDialogProperties(
  dismissOnBackPress: Boolean,
  dismissOnClickOutside: Boolean,
): DialogProperties = DialogProperties(
  dismissOnBackPress = dismissOnBackPress,
  dismissOnClickOutside = dismissOnClickOutside,
  usePlatformDefaultWidth = false,
  decorFitsSystemWindows = false,
)

@Composable
@Suppress("DEPRECATION")
internal actual fun ConfigureLiuliFullScreenDialogWindow(
  isDarkTheme: Boolean,
  dimAlpha: Float,
): Boolean {
  val view = LocalView.current
  val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return false
  val clampedDim = dimAlpha.coerceIn(0f, 1f)
  SideEffect {
    dialogWindow.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dialogWindow.addFlags(
      WindowManager.LayoutParams.FLAG_DIM_BEHIND or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
    )
    dialogWindow.setDimAmount(clampedDim)
    dialogWindow.statusBarColor = Color.TRANSPARENT
    dialogWindow.navigationBarColor = Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      dialogWindow.isStatusBarContrastEnforced = false
      dialogWindow.isNavigationBarContrastEnforced = false
    }
    dialogWindow.attributes = dialogWindow.attributes.apply {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        fitInsetsTypes = 0
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      dialogWindow.setDecorFitsSystemWindows(false)
      val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
      dialogWindow.insetsController?.setSystemBarsAppearance(
        if (isDarkTheme) 0 else mask,
        mask,
      )
    } else {
      val decor = dialogWindow.decorView
      var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
      if (!isDarkTheme) {
        flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
      }
      decor.systemUiVisibility = flags
    }
  }
  return true
}

internal actual fun liuliFoldDiacritics(text: String): String {
  val nfd = Normalizer.normalize(text, Normalizer.Form.NFKD)
  return AndroidCombiningMarks.replace(nfd, "").replace('ı', 'i').lowercase()
}

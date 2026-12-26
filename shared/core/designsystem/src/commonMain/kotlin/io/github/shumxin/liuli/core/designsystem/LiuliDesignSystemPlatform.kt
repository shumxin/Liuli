package io.github.shumxin.liuli.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

internal expect fun liuliFullScreenDialogProperties(
  dismissOnBackPress: Boolean = true,
  dismissOnClickOutside: Boolean = true,
): DialogProperties

/**
 * Configures a modal [androidx.compose.ui.window.Dialog] window and returns whether the platform
 * window compositor itself renders the full-screen dim scrim (`true` on Android via
 * `FLAG_DIM_BEHIND` so SurfaceFlinger uniformly dims behind both the status bar and bottom
 * navigation bar; `false` on HarmonyOS where Compose draws the full-screen scrim directly).
 */
@Composable
internal expect fun ConfigureLiuliFullScreenDialogWindow(
  isDarkTheme: Boolean,
  dimAlpha: Float,
): Boolean

internal expect fun liuliFoldDiacritics(text: String): String

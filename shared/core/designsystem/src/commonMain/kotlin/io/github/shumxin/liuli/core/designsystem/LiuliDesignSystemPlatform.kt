package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.window.DialogProperties

internal expect fun liuliFullScreenDialogProperties(
  dismissOnBackPress: Boolean = true,
  dismissOnClickOutside: Boolean = true,
): DialogProperties

internal expect fun liuliFoldDiacritics(text: String): String

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.window.DialogProperties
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

internal actual fun liuliFoldDiacritics(text: String): String {
  val nfd = Normalizer.normalize(text, Normalizer.Form.NFKD)
  return AndroidCombiningMarks.replace(nfd, "").replace('ı', 'i').lowercase()
}

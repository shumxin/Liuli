package io.github.shumxin.liuli.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

internal actual fun liuliFullScreenDialogProperties(
  dismissOnBackPress: Boolean,
  dismissOnClickOutside: Boolean,
): DialogProperties = DialogProperties(
  dismissOnBackPress = dismissOnBackPress,
  dismissOnClickOutside = dismissOnClickOutside,
  usePlatformDefaultWidth = false,
)

@Composable
internal actual fun ConfigureLiuliFullScreenDialogWindow(
  isDarkTheme: Boolean,
  dimAlpha: Float,
): Boolean = false

internal actual fun liuliFoldDiacritics(text: String): String =
  buildString(text.length) {
    for (ch in text.lowercase()) {
      append(
        when (ch) {
          'à', 'á', 'â', 'ã', 'ä', 'å', 'ā' -> 'a'
          'ç', 'ć', 'č' -> 'c'
          'è', 'é', 'ê', 'ë', 'ē' -> 'e'
          'ì', 'í', 'î', 'ï', 'ī', 'ı' -> 'i'
          'ñ', 'ń' -> 'n'
          'ò', 'ó', 'ô', 'õ', 'ö', 'ø', 'ō' -> 'o'
          'ù', 'ú', 'û', 'ü', 'ū' -> 'u'
          'ý', 'ÿ' -> 'y'
          else -> ch
        },
      )
    }
  }

package io.github.shumxin.liuli.core.optics

import android.os.Build
import com.kyant.shapes.RoundedCornerStyle

internal actual fun resolveEffectiveCornerStyle(style: RoundedCornerStyle): RoundedCornerStyle =
  if (Build.VERSION.SDK_INT in 1 until Build.VERSION_CODES.TIRAMISU) {
    RoundedCornerStyle.Circular
  } else {
    style
  }

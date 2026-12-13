package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Builds an Android 13+ (API 33+) AGSL [RenderEffect] for the crystal glass cap of `LiuliCheckbox`.
 * Returns `null` on older API levels where Canvas fallback is used.
 */
object LiuliCheckboxCapEffect {

  fun create(
    widthPx: Float,
    heightPx: Float,
    capCenterX: Float,
    capCenterY: Float,
    capHalf: Float,
    capRadius: Float,
    pressProgress: Float,
    isDark: Boolean,
  ): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (widthPx < 2f || heightPx < 2f || capHalf < 2f) return null

    val shader = RuntimeShader(LiuliShaders.LIULI_CHECKBOX_CAP_AGSL).apply {
      setFloatUniform("resolution", widthPx, heightPx)
      setFloatUniform("capCenter", capCenterX, capCenterY)
      setFloatUniform("capHalf", capHalf)
      setFloatUniform("capRadius", capRadius)
      setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
      setFloatUniform("isDark", if (isDark) 1f else 0f)
    }
    return AndroidRenderEffect
      .createRuntimeShaderEffect(shader, "content")
      .asComposeRenderEffect()
  }
}

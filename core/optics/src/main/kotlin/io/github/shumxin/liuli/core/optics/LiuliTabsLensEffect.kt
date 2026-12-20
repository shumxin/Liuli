package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Builds an Android 13+ (API 33+) AGSL [RenderEffect] for the traveling magnifying Liquid Glass
 * lens of `LiuliTabs`. Returns `null` on older API levels where Canvas fallback is used.
 */
object LiuliTabsLensEffect {

  @Volatile
  private var compileFailed: Boolean = false

  /** True if AGSL shader compilation failed at runtime for either the lens or surface pipeline. */
  val isAgslCompileFailed: Boolean
    get() = compileFailed || LiuliRenderEffectFactory.agslCompileFailed

  fun create(
    widthPx: Float,
    heightPx: Float,
    lensCenterX: Float,
    lensCenterY: Float,
    lensHalfWidth: Float,
    lensHalfHeight: Float,
    lensRadius: Float,
    pressProgress: Float,
    strength: Float,
    highlightColor: Color,
    isDark: Boolean,
    landingGlow: Float = 0f,
    magnify: Float = 0.12f,
    transparentLens: Boolean = false,
    bendScale: Float = 1f,
  ): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (isAgslCompileFailed || widthPx < 2f || heightPx < 2f || strength <= 0.005f) return null

    return runCatching {
      val shader = RuntimeShader(LiuliShaders.LIULI_TABS_LENS_AGSL).apply {
        setFloatUniform("resolution", widthPx, heightPx)
        setFloatUniform("lensCenter", lensCenterX, lensCenterY)
        setFloatUniform("lensHalfSize", lensHalfWidth, lensHalfHeight)
        setFloatUniform("lensRadius", lensRadius)
        setFloatUniform("pressProgress", pressProgress.coerceIn(0f, 1f))
        setFloatUniform("strength", strength.coerceIn(0f, 1f))
        setFloatUniform(
          "highlightColor",
          highlightColor.red,
          highlightColor.green,
          highlightColor.blue,
          highlightColor.alpha,
        )
        setFloatUniform("isDark", if (isDark) 1f else 0f)
        setFloatUniform("landingGlow", landingGlow.coerceIn(0f, 1f))
        setFloatUniform("magnify", magnify.coerceIn(0f, 0.25f))
        setFloatUniform("transparentLens", if (transparentLens) 1f else 0f)
        setFloatUniform("bendScale", bendScale.coerceIn(0f, 1.5f))
      }
      AndroidRenderEffect
        .createRuntimeShaderEffect(shader, "content")
        .asComposeRenderEffect()
    }.onFailure {
      compileFailed = true
    }.getOrNull()
  }
}

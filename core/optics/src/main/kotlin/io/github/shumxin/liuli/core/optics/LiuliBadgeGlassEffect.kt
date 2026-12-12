package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Builds an Android 13+ (API 33+) AGSL [RenderEffect] for the flowing marquee Liquid Glass
 * capsule of `LiuliBadge`. Returns `null` on API < 33 where Compose Canvas fallback is used.
 */
object LiuliBadgeGlassEffect {

  fun create(
    widthPx: Float,
    heightPx: Float,
    badgeCenterX: Float,
    badgeCenterY: Float,
    badgeHalfWidth: Float,
    badgeHalfHeight: Float,
    isDark: Boolean,
  ): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (widthPx < 2f || heightPx < 2f || badgeHalfWidth < 2f || badgeHalfHeight < 2f) return null

    val shader = RuntimeShader(LiuliShaders.LIULI_BADGE_GLASS_AGSL).apply {
      setFloatUniform("resolution", widthPx, heightPx)
      setFloatUniform("badgeCenter", badgeCenterX, badgeCenterY)
      setFloatUniform("badgeHalfSize", badgeHalfWidth, badgeHalfHeight)
      setFloatUniform("isDark", if (isDark) 1f else 0f)
    }
    return AndroidRenderEffect
      .createRuntimeShaderEffect(shader, "content")
      .asComposeRenderEffect()
  }
}

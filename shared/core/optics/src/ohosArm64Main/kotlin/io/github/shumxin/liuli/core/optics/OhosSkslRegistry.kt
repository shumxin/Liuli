package io.github.shumxin.liuli.core.optics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Picture
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.concurrent.Volatile

internal object OhosSkslRegistry {
  @Volatile
  var compileFailed: Boolean = false
    private set

  private fun compile(source: String): RuntimeEffect? =
    runCatching { RuntimeEffect.makeForShader(source) }
      .onFailure { compileFailed = true }
      .getOrNull()

  val surfaceEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_SURFACE_AGSL) }
  val tintedEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_TINTED_GLASS_AGSL) }
  val controlLensEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_CONTROL_LENS_AGSL) }
  val tabsLensEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_TABS_LENS_AGSL) }
  val badgeGlassEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_BADGE_GLASS_AGSL) }
  val checkboxCapEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_CHECKBOX_CAP_AGSL) }
  val stretchPopupEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_STRETCH_POPUP_AGSL) }
  val searchGlassEffect: RuntimeEffect? by lazy { compile(LiuliShaders.LIULI_SEARCH_GLASS_AGSL) }
  val sweepWaveEffect: RuntimeEffect? by lazy { compile(LiuliSweepWaveShaderSource.LIULI_SWEEP_WAVE_AGSL) }
}

/**
 * Per-node reusable offscreen raster surface for cropping/blurring backdrop pictures or capturing
 * live widget subtrees into an `ImageShader`. Never calls `.close()` manually to stay safe with
 * Skiko Kotlin/Native cleaners.
 */
internal class OhosReusableSurface {
  private var surface: Surface? = null
  private var width: Int = 0
  private var height: Int = 0

  fun obtain(w: Int, h: Int): Surface {
    val cw = w.coerceAtLeast(2)
    val ch = h.coerceAtLeast(2)
    val cur = surface
    if (cur != null && width == cw && height == ch) return cur
    val created = Surface.makeRasterN32Premul(cw, ch)
    surface = created
    width = cw
    height = ch
    return created
  }

  fun clear() {
    surface = null
    width = 0
    height = 0
  }
}

/**
 * Rasterizes the `[relOffset - pad, paddedW x paddedH]` slice of a recorded Skia [Picture] into
 * a reusable local [Surface] (optionally applying Skia's separable Gaussian [ImageFilter.makeBlur])
 * and returns a linear-sampled [Shader] mapped into `[0..paddedW, 0..paddedH]` shader space.
 */
internal fun OhosReusableSurface.rasterizeBackdropCrop(
  picture: Picture?,
  relativeOffset: Offset?,
  padX: Float,
  padY: Float,
  paddedW: Float,
  paddedH: Float,
  blurRadiusPx: Float,
  rasterScale: Float,
  fallbackColor: Color,
): Shader {
  val scale = rasterScale.coerceIn(0.25f, 1.0f)
  val sw = (paddedW * scale).toInt().coerceAtLeast(4)
  val sh = (paddedH * scale).toInt().coerceAtLeast(4)
  val surf = obtain(sw, sh)
  val c = surf.canvas
  c.clear(fallbackColor.toArgb())
  if (picture != null && relativeOffset != null) {
    val blurred = blurRadiusPx > 0.5f
    if (blurred) {
      val sigma = (blurRadiusPx * scale).coerceIn(0.5f, 28f)
      val blurPaint = Paint().apply {
        imageFilter = ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP)
      }
      c.saveLayer(null, blurPaint)
    } else {
      c.save()
    }
    c.scale(scale, scale)
    c.translate(-(relativeOffset.x - padX), -(relativeOffset.y - padY))
    c.drawPicture(picture)
    c.restore()
  }
  val snap = surf.makeImageSnapshot()
  return snap.makeShader(
    FilterTileMode.CLAMP,
    FilterTileMode.CLAMP,
    SamplingMode.LINEAR,
    if (scale < 0.999f) Matrix33.makeScale(1f / scale, 1f / scale) else null,
  )
}

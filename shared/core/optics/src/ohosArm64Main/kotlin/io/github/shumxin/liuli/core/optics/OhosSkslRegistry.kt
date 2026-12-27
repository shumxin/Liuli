package io.github.shumxin.liuli.core.optics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Picture
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.Managed
import kotlin.concurrent.Volatile
import kotlin.math.roundToInt

internal fun Managed?.closeQuietly() {
  if (this != null && !isClosed) {
    runCatching { close() }
  }
}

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
 * Per-node reusable offscreen raster surface with Level-1 backdrop-crop shader caching
 * and deterministic native C++ resource disposal (`.closeQuietly()`) so Skia pixel buffers never
 * pile up in `jemalloc` between Kotlin/Native GC cycles.
 */
internal class OhosReusableSurface {
  private var surface: Surface? = null
  private var width: Int = 0
  private var height: Int = 0

  private var cachedPicture: Picture? = null
  private var cachedHasOffset: Boolean = false
  private var cachedOffsetX: Int = 0
  private var cachedOffsetY: Int = 0
  private var cachedPadX: Int = 0
  private var cachedPadY: Int = 0
  private var cachedSw: Int = 0
  private var cachedSh: Int = 0
  private var cachedScaleBucket: Int = -1
  private var cachedCropSigmaBucket: Int = -1
  private var cachedFallbackArgb: Int = 0
  private var cachedShader: Shader? = null

  fun obtain(w: Int, h: Int): Surface {
    val cw = w.coerceAtLeast(2)
    val ch = h.coerceAtLeast(2)
    val cur = surface
    if (cur != null && !cur.isClosed && width == cw && height == ch) return cur
    val created = Surface.makeRasterN32Premul(cw, ch)
    cachedShader.closeQuietly()
    cachedShader = null
    cur.closeQuietly()
    surface = created
    width = cw
    height = ch
    return created
  }

  /**
   * Returns a cached or freshly rasterized local backdrop [Shader] mapped into
   * `[0..paddedW, 0..paddedH]` shader space.
   *
   * [beforeRerasterize] runs only on a cache miss right before mutating `surface.canvas`, letting
   * callers drop any downstream `RuntimeShader` holding the prior snapshot so Skia's copy-on-write
   * sees `refCount == 1` and reuses backing pixels in-place with zero `jemalloc` duplication.
   */
  fun obtainBackdropCropShader(
    picture: Picture?,
    relativeOffset: Offset?,
    padX: Float,
    padY: Float,
    paddedW: Float,
    paddedH: Float,
    blurRadiusPx: Float,
    rasterScale: Float,
    fallbackColor: Color,
    beforeRerasterize: (() -> Unit)? = null,
  ): Shader {
    val scale = rasterScale.coerceIn(0.20f, 1.0f)
    val sw = (paddedW * scale).toInt().coerceAtLeast(4)
    val sh = (paddedH * scale).toInt().coerceAtLeast(4)
    val blurred = blurRadiusPx > 0.5f
    val sigma = if (blurred) (blurRadiusPx * scale).coerceIn(0.5f, 24f) else 0f
    val sigmaBucket = if (blurred) (sigma * 4f).roundToInt() else 0
    val scaleBucket = (scale * 100f).roundToInt()
    val hasOffset = relativeOffset != null
    val offX = relativeOffset?.x?.roundToInt() ?: 0
    val offY = relativeOffset?.y?.roundToInt() ?: 0
    val padXi = padX.roundToInt()
    val padYi = padY.roundToInt()
    val fallbackArgb = fallbackColor.toArgb()

    val existing = cachedShader
    if (
      existing != null &&
      !existing.isClosed &&
      cachedPicture === picture &&
      cachedHasOffset == hasOffset &&
      cachedOffsetX == offX &&
      cachedOffsetY == offY &&
      cachedPadX == padXi &&
      cachedPadY == padYi &&
      cachedSw == sw &&
      cachedSh == sh &&
      cachedScaleBucket == scaleBucket &&
      cachedCropSigmaBucket == sigmaBucket &&
      cachedFallbackArgb == fallbackArgb
    ) {
      return existing
    }

    beforeRerasterize?.invoke()
    cachedShader.closeQuietly()
    cachedShader = null

    val surf = obtain(sw, sh)
    val c = surf.canvas
    c.clear(fallbackArgb)
    if (picture != null && relativeOffset != null) {
      val bounds = Rect.makeWH(sw.toFloat(), sh.toFloat())
      if (blurred) {
        val bf = ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP)
        val bp = Paint().apply { imageFilter = bf }
        try {
          c.saveLayer(null, bp)
          c.scale(scale, scale)
          c.translate(-(relativeOffset.x - padX), -(relativeOffset.y - padY))
          c.drawPicture(picture)
          c.restore()
        } finally {
          bp.closeQuietly()
          bf.closeQuietly()
        }
      } else {
        c.save()
        c.clipRect(bounds)
        c.scale(scale, scale)
        c.translate(-(relativeOffset.x - padX), -(relativeOffset.y - padY))
        c.drawPicture(picture)
        c.restore()
      }
    }
    val snap = surf.makeImageSnapshot()
    val shader = try {
      snap.makeShader(
        FilterTileMode.CLAMP,
        FilterTileMode.CLAMP,
        SamplingMode.LINEAR,
        if (scale < 0.999f) Matrix33.makeScale(1f / scale, 1f / scale) else null,
      )
    } finally {
      snap.closeQuietly()
    }

    cachedPicture = picture
    cachedHasOffset = hasOffset
    cachedOffsetX = offX
    cachedOffsetY = offY
    cachedPadX = padXi
    cachedPadY = padYi
    cachedSw = sw
    cachedSh = sh
    cachedScaleBucket = scaleBucket
    cachedCropSigmaBucket = sigmaBucket
    cachedFallbackArgb = fallbackArgb
    cachedShader = shader
    return shader
  }

  fun clear() {
    cachedShader.closeQuietly()
    cachedShader = null
    cachedPicture = null
    surface.closeQuietly()
    surface = null
    width = 0
    height = 0
  }
}

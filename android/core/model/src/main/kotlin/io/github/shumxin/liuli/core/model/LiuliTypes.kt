package io.github.shumxin.liuli.core.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Semantic glass material variant aligned with Apple Liquid Glass and design-spec guidance.
 */
enum class LiuliVariant {
  /** High frost, balanced refraction; suited for general chrome, sheets, and dialogs. */
  Regular,

  /** Minimal frost, strong edge refraction; suited for media/aurora overlays and micro-badges. */
  Clear,

  /** Medium frost with boosted vibrancy; suited for interactive buttons, tabs, and inputs. */
  Control,
}

/**
 * Tone override allowing surfaces (e.g., video player chrome) to force Dark or Light glass
 * independently of the system appearance.
 */
enum class LiuliTone {
  Auto,
  Dark,
  Light,
}

/**
 * Specular rim lighting distribution calibrated for glass archetypes.
 */
enum class LiuliRimStyle {
  /** Diagonal key/fill highlight for floating cards, badges, and panels. */
  Diagonal,

  /** Top/bottom field rim with soft inner glow for bars, buttons, and inputs. */
  Field,

  /** No procedural specular rim. */
  None,
}

/**
 * Rendering quality tier balancing optical fidelity against mobile TBDR GPU fillrate.
 */
enum class LiuliPerformanceMode(
  val inputScale: Float,
  val dispersionTaps: Int,
  val allowRefraction: Boolean,
  val allowMirror: Boolean,
) {
  /** Full 1:1 identity GPU path with 3-tap spectral dispersion & surroundings mirror. */
  Quality(
    inputScale = 1.0f,
    dispersionTaps = 3,
    allowRefraction = true,
    allowMirror = true,
  ),

  /** Full 1:1 zero-resample GPU path with 3-tap early-exit edge dispersion + rim mirror + native 1x rim. */
  Balanced(
    inputScale = 1.0f,
    dispersionTaps = 3,
    allowRefraction = true,
    allowMirror = true,
  ),

  /** Reduced-blur 1:1 GPU path without dispersion/mirror for budget devices. */
  Performance(
    inputScale = 1.0f,
    dispersionTaps = 0,
    allowRefraction = true,
    allowMirror = false,
  ),

  /** Disables shader refraction & blur; uses lightweight 4-layer scrim fallback. */
  Minimal(
    inputScale = 0f,
    dispersionTaps = 0,
    allowRefraction = false,
    allowMirror = false,
  ),
}

/**
 * Resolved runtime rendering tier based on Android API level, hardware acceleration,
 * performance policy, and accessibility preferences.
 */
enum class LiuliRenderTier {
  /** Android 13+ (API 33+): Hardware blur + fused AGSL refraction/dispersion/specular. */
  FullAgsl,

  /** Android 12-12L (API 31-32): Hardware RenderEffect blur + adaptive specular rim & shadow. */
  BlurFallback,

  /** Android 8.0-11 (API 26-30) or ReduceTransparency / Minimal: 4-layer lightweight scrim glass. */
  ScrimFallback,
}

/**
 * Accessibility settings honored globally across all Liquid Glass components.
 */
@Immutable
data class LiuliAccessibility(
  val reduceTransparency: Boolean = false,
  val reduceMotion: Boolean = false,
  val highContrast: Boolean = false,
)

/**
 * Resolves the effective [LiuliRenderTier] without side effects (pure & unit-testable).
 */
object LiuliCapabilities {
  fun resolveTier(
    sdkInt: Int,
    hardwareAccelerated: Boolean = true,
    performanceMode: LiuliPerformanceMode = LiuliPerformanceMode.Balanced,
    accessibility: LiuliAccessibility = LiuliAccessibility(),
    shaderCompileFailed: Boolean = false,
  ): LiuliRenderTier {
    if (accessibility.reduceTransparency || performanceMode == LiuliPerformanceMode.Minimal) {
      return LiuliRenderTier.ScrimFallback
    }
    if (!hardwareAccelerated) {
      return LiuliRenderTier.ScrimFallback
    }
    return when {
      sdkInt >= 33 && !shaderCompileFailed -> LiuliRenderTier.FullAgsl
      sdkInt >= 31 -> LiuliRenderTier.BlurFallback
      else -> LiuliRenderTier.ScrimFallback
    }
  }
}

/**
 * Physical and aesthetic optical parameters for the AGSL kernel and fallback layers.
 */
@Immutable
data class LiuliOpticsSpec(
  val blurRadius: Dp = 10.dp,
  val refractionBand: Dp = 20.dp,
  val refractionStrength: Float = 0.54f,
  val cornerExponent: Float = 1.6f,
  val dispersion: Float = 0.12f,
  val saturation: Float = 1.08f,
  val rimIntensity: Float = 1.0f,
  val fresnelIntensity: Float = 1.0f,
  val mirrorStrength: Float = 0.24f,
  val causticStrength: Float = 0.08f,
  /**
   * 3-layer multiplicative inner bevel depth shading intensity (`innerBand` + `deepBand` + `ring`),
   * calibrated to `liquid-glass`'s `uInner = 0.10`.
   */
  val innerShade: Float = 0.10f,
  /**
   * Cool upper-dome reflection darkening multiplier (`1f` for buttons/bars, `0f` for frosted cards
   * matching `glass-card.tsx`'s `light: 0`).
   */
  val topReflectionStrength: Float = 1f,
  /**
   * When true, uses `glass-card.tsx`'s radial high-order edge refraction (`(1 - d / (0.7*half))^12`
   * pulling gently toward the card center) instead of the wider button bevel pull.
   */
  val radialBend: Boolean = false,
  /**
   * Subtle center lens magnification (`0f` = crisp undistorted center for buttons and controls).
   */
  val magnify: Float = 0f,
  /**
   * Surfaces whose pixel area exceeds this threshold automatically skip per-pixel refraction
   * (keeping frost + specular rim) to preserve 60fps on large sheets and dialogs.
   */
  val vastAreaThresholdPx: Float = 420_000f,
) {
  companion object {
    val Regular = LiuliOpticsSpec(
      blurRadius = 10.dp,
      refractionBand = 18.dp,
      refractionStrength = 0.62f,
      dispersion = 0.14f,
      saturation = 1.18f,
      rimIntensity = 0.92f,
      fresnelIntensity = 0.90f,
      mirrorStrength = 0.22f,
      causticStrength = 0.08f,
      innerShade = 0.09f,
      magnify = 0f,
    )

    val Clear = LiuliOpticsSpec(
      blurRadius = 0.dp,
      refractionBand = 18.dp,
      refractionStrength = 1.0f,
      dispersion = 0.14f,
      saturation = 1.06f,
      rimIntensity = 1.0f,
      fresnelIntensity = 1.0f,
      mirrorStrength = 0.28f,
      causticStrength = 0.08f,
      innerShade = 0.10f,
      magnify = 0f,
    )

    val Control = LiuliOpticsSpec(
      blurRadius = 0.dp,
      refractionBand = 18.dp,
      refractionStrength = 1.0f,
      dispersion = 0.12f,
      saturation = 1.04f,
      rimIntensity = 1.0f,
      fresnelIntensity = 1.0f,
      mirrorStrength = 0.24f,
      causticStrength = 0.08f,
      innerShade = 0.10f,
      magnify = 0f,
    )
  }
}

/**
 * Local-coordinate neighbor descriptor enabling seamless COHESION smooth-min merging
 * between adjacent glass surfaces without allocating a giant shared container layer.
 */
@Immutable
data class LiuliNeighbor(
  val centerX: Float,
  val centerY: Float,
  val halfWidth: Float,
  val halfHeight: Float,
  val cornerRadius: Float,
)

/**
 * Gooey separating/merging droplet geometry (in pixels relative to the host's center)
 * used by `LiuliActionButton` to split a circular glass droplet off the pill's trailing end
 * and melt it back across a smooth-min liquid bridge on press.
 */
@Immutable
data class LiuliDropletGeometry(
  val bodyOffsetX: Float = 0f,
  val bodyHalfWidth: Float = 0f,
  val dropletX: Float = 0f,
  val dropletRadius: Float = 0f,
  val bridgeK: Float = 0f,
) {
  val isActive: Boolean
    get() = dropletRadius > 0.5f && bodyHalfWidth > 0.5f

  companion object {
    val None = LiuliDropletGeometry()
  }
}

/**
 * Complete styling specification for a Liquid Glass surface.
 */
@Immutable
data class LiuliStyle(
  val variant: LiuliVariant = LiuliVariant.Regular,
  val tone: LiuliTone = LiuliTone.Auto,
  val tintColor: Color = Color.Unspecified,
  /**
   * Additional neutral legibility fill (0f..1f). Use ~0.45f-0.55f over dense scrolling text
   * such as comment bars, and 0f-0.12f over media feeds.
   */
  val scrimOpacity: Float = 0f,
  /**
   * When true, dark tints are painted beneath the optical refraction pass instead of
   * muddying the lens shader directly (design-spec `separatesTint` rule).
   */
  val separatesTint: Boolean = true,
  val rimStyle: LiuliRimStyle = LiuliRimStyle.Field,
  val optics: LiuliOpticsSpec = LiuliOpticsSpec.Regular,
  val shadowElevation: Dp = 10.dp,
  val interactive: Boolean = false,
  /**
   * When true, renders as solid tinted glass (`material = Tinted` in `liquid-glass`):
   * paints the control's own [tintColor] with optional bevel-edge thinning ([edgeClear])
   * plus full 3D liquid-glass lighting, without reading the backdrop behind it.
   */
  val isTintedMaterial: Boolean = false,
  /**
   * Fraction of [surfaceColor] blended into the outer bevel edge of tinted glass (`0f..1f`).
   * Buttons default to `0.20f` (translucent rim); solid tinted orbs like `LiuliSlideToConfirm`'s
   * confirmed disc use `0f..0.06f` to preserve deep obsidian edge saturation under the Fresnel rim.
   */
  val edgeClear: Float = 0.20f,
  /**
   * Optional crisp border line painted just inside the glass edge (e.g. `border-black/15`
   * on white tinted buttons).
   */
  val borderColor: Color = Color.Unspecified,
  val borderWidth: Dp = 1.dp,
  /**
   * Optional underlying page surface color toward which tinted glass thins at its rim (`uSurface`).
   * When [Color.Unspecified], resolves automatically from the active theme polarity.
   */
  val surfaceColor: Color = Color.Unspecified,
) {
  fun resolveDarkTone(systemDark: Boolean): Boolean = when (tone) {
    LiuliTone.Auto -> systemDark
    LiuliTone.Dark -> true
    LiuliTone.Light -> false
  }

  companion object {
    val Regular = LiuliStyle(
      variant = LiuliVariant.Regular,
      rimStyle = LiuliRimStyle.Diagonal,
      optics = LiuliOpticsSpec.Regular,
      shadowElevation = 12.dp,
    )

    val Clear = LiuliStyle(
      variant = LiuliVariant.Clear,
      rimStyle = LiuliRimStyle.Diagonal,
      optics = LiuliOpticsSpec.Clear,
      shadowElevation = 8.dp,
    )

    val Control = LiuliStyle(
      variant = LiuliVariant.Control,
      rimStyle = LiuliRimStyle.Field,
      optics = LiuliOpticsSpec.Control,
      shadowElevation = 8.dp,
      interactive = true,
    )

    /** Tuned for bottom bars floating over dense scrolling text (e.g., feeds/comments). */
    val DenseTextBar = LiuliStyle(
      variant = LiuliVariant.Regular,
      scrimOpacity = 0.45f,
      rimStyle = LiuliRimStyle.Field,
      optics = LiuliOpticsSpec.Regular.copy(blurRadius = 12.dp),
      shadowElevation = 12.dp,
    )
  }
}

/**
 * Computes concentric inner corner radius: `max(0.dp, outer - inset)`.
 */
fun concentricRadius(outer: Dp, inset: Dp): Dp = (outer - inset).coerceAtLeast(0.dp)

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

  /** Full 1:1 zero-resample GPU path with 1-tap edge refraction + native 1x rim. 60fps on 7+ surfaces. */
  Balanced(
    inputScale = 1.0f,
    dispersionTaps = 0,
    allowRefraction = true,
    allowMirror = false,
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
  val cornerExponent: Float = 2.6f,
  val dispersion: Float = 0.48f,
  val saturation: Float = 1.32f,
  val rimIntensity: Float = 0.90f,
  val fresnelIntensity: Float = 0.24f,
  val mirrorStrength: Float = 0.24f,
  val causticStrength: Float = 0.14f,
  /**
   * 3D inner bevel depth shading intensity (inner groove + deep side shade + concave ring).
   * Gives glass surfaces physical thickness and contrast alongside the inset optical rim.
   */
  val innerShade: Float = 0.06f,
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
      refractionStrength = 0.48f,
      dispersion = 0.42f,
      saturation = 1.30f,
      rimIntensity = 0.88f,
      mirrorStrength = 0.22f,
      causticStrength = 0.11f,
      innerShade = 0.055f,
    )

    val Clear = LiuliOpticsSpec(
      blurRadius = 0.dp,
      refractionBand = 18.dp,
      refractionStrength = 0.72f,
      dispersion = 0.65f,
      saturation = 1.24f,
      rimIntensity = 0.96f,
      mirrorStrength = 0.28f,
      causticStrength = 0.14f,
      innerShade = 0.065f,
    )

    val Control = LiuliOpticsSpec(
      blurRadius = 1.5.dp,
      refractionBand = 16.dp,
      refractionStrength = 0.64f,
      dispersion = 0.50f,
      saturation = 1.28f,
      rimIntensity = 0.92f,
      mirrorStrength = 0.22f,
      causticStrength = 0.13f,
      innerShade = 0.060f,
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

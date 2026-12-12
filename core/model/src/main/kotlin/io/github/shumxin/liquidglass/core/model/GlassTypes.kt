package io.github.shumxin.liquidglass.core.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Semantic glass material variant aligned with Apple Liquid Glass and design-spec guidance.
 */
enum class GlassVariant {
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
enum class GlassTone {
  Auto,
  Dark,
  Light,
}

/**
 * Specular rim lighting distribution calibrated for glass archetypes.
 */
enum class GlassRimStyle {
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
enum class GlassPerformanceMode(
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
enum class GlassRenderTier {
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
data class GlassAccessibility(
  val reduceTransparency: Boolean = false,
  val reduceMotion: Boolean = false,
  val highContrast: Boolean = false,
)

/**
 * Resolves the effective [GlassRenderTier] without side effects (pure & unit-testable).
 */
object GlassCapabilities {
  fun resolveTier(
    sdkInt: Int,
    hardwareAccelerated: Boolean = true,
    performanceMode: GlassPerformanceMode = GlassPerformanceMode.Balanced,
    accessibility: GlassAccessibility = GlassAccessibility(),
    shaderCompileFailed: Boolean = false,
  ): GlassRenderTier {
    if (accessibility.reduceTransparency || performanceMode == GlassPerformanceMode.Minimal) {
      return GlassRenderTier.ScrimFallback
    }
    if (!hardwareAccelerated) {
      return GlassRenderTier.ScrimFallback
    }
    return when {
      sdkInt >= 33 && !shaderCompileFailed -> GlassRenderTier.FullAgsl
      sdkInt >= 31 -> GlassRenderTier.BlurFallback
      else -> GlassRenderTier.ScrimFallback
    }
  }
}

/**
 * Physical and aesthetic optical parameters for the AGSL kernel and fallback layers.
 */
@Immutable
data class GlassOpticsSpec(
  val blurRadius: Dp = 10.dp,
  val refractionBand: Dp = 18.dp,
  val refractionStrength: Float = 0.28f,
  val cornerExponent: Float = 2.6f,
  val dispersion: Float = 0.45f,
  val saturation: Float = 1.45f,
  val rimIntensity: Float = 0.75f,
  val fresnelIntensity: Float = 0.22f,
  val mirrorStrength: Float = 0.20f,
  val causticStrength: Float = 0.10f,
  /**
   * Surfaces whose pixel area exceeds this threshold automatically skip per-pixel refraction
   * (keeping frost + specular rim) to preserve 60fps on large sheets and dialogs.
   */
  val vastAreaThresholdPx: Float = 420_000f,
) {
  companion object {
    val Regular = GlassOpticsSpec(
      blurRadius = 12.dp,
      refractionBand = 18.dp,
      refractionStrength = 0.36f,
      dispersion = 0.42f,
      saturation = 1.48f,
      rimIntensity = 0.85f,
      mirrorStrength = 0.20f,
    )

    val Clear = GlassOpticsSpec(
      blurRadius = 2.dp,
      refractionBand = 20.dp,
      refractionStrength = 0.44f,
      dispersion = 0.65f,
      saturation = 1.58f,
      rimIntensity = 0.92f,
      mirrorStrength = 0.28f,
    )

    val Control = GlassOpticsSpec(
      blurRadius = 6.dp,
      refractionBand = 16.dp,
      refractionStrength = 0.38f,
      dispersion = 0.45f,
      saturation = 1.65f,
      rimIntensity = 0.88f,
      mirrorStrength = 0.22f,
    )
  }
}

/**
 * Local-coordinate neighbor descriptor enabling seamless COHESION smooth-min merging
 * between adjacent glass surfaces without allocating a giant shared container layer.
 */
@Immutable
data class GlassNeighbor(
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
data class GlassStyle(
  val variant: GlassVariant = GlassVariant.Regular,
  val tone: GlassTone = GlassTone.Auto,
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
  val rimStyle: GlassRimStyle = GlassRimStyle.Field,
  val optics: GlassOpticsSpec = GlassOpticsSpec.Regular,
  val shadowElevation: Dp = 10.dp,
  val interactive: Boolean = false,
) {
  fun resolveDarkTone(systemDark: Boolean): Boolean = when (tone) {
    GlassTone.Auto -> systemDark
    GlassTone.Dark -> true
    GlassTone.Light -> false
  }

  companion object {
    val Regular = GlassStyle(
      variant = GlassVariant.Regular,
      rimStyle = GlassRimStyle.Diagonal,
      optics = GlassOpticsSpec.Regular,
      shadowElevation = 12.dp,
    )

    val Clear = GlassStyle(
      variant = GlassVariant.Clear,
      rimStyle = GlassRimStyle.Diagonal,
      optics = GlassOpticsSpec.Clear,
      shadowElevation = 8.dp,
    )

    val Control = GlassStyle(
      variant = GlassVariant.Control,
      rimStyle = GlassRimStyle.Field,
      optics = GlassOpticsSpec.Control,
      shadowElevation = 8.dp,
      interactive = true,
    )

    /** Tuned for bottom bars floating over dense scrolling text (e.g., feeds/comments). */
    val DenseTextBar = GlassStyle(
      variant = GlassVariant.Regular,
      scrimOpacity = 0.45f,
      rimStyle = GlassRimStyle.Field,
      optics = GlassOpticsSpec.Regular.copy(blurRadius = 12.dp),
      shadowElevation = 12.dp,
    )
  }
}

/**
 * Computes concentric inner corner radius: `max(0.dp, outer - inset)`.
 */
fun concentricRadius(outer: Dp, inset: Dp): Dp = (outer - inset).coerceAtLeast(0.dp)

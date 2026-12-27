package io.github.shumxin.liuli.core.optics

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliDropletGeometry
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState

/** Ambient performance policy controlling input scaling, dispersion taps, and refraction. */
val LocalLiuliPerformanceMode = compositionLocalOf { LiuliPerformanceMode.Balanced }

/** Ambient accessibility overrides propagated across windows and dialogs. */
val LocalLiuliAccessibility = compositionLocalOf { LiuliAccessibility() }

/**
 * Ambient theme polarity override provided by `LiuliTheme`.
 * When `null`, falls back to [isSystemInDarkTheme].
 */
val LocalLiuliIsDark = compositionLocalOf<Boolean?> { null }

/**
 * Tracks whether the current composable sits inside an outer glass surface.
 * Prevents costly & visually muddy glass-on-glass nesting automatically.
 */
val LocalInsideLiuli = compositionLocalOf { false }

/**
 * Suppresses [Modifier.liuliSurface] background/shadow rendering while keeping children intact.
 */
val LocalLiuliSuppressSurfaceGlass = compositionLocalOf { false }

/**
 * True if runtime AGSL/SkSL shader compilation failed on the current device.
 */
expect val liuliShaderCompileFailed: Boolean

/**
 * True when the current platform/device supports real-time AGSL/SkSL lens effects.
 */
expect fun liuliSupportsRealtimeShaders(): Boolean

/**
 * Single budding circular droplet in local coordinates of [Modifier.liuliSearchGlass].
 */
@Immutable
data class LiuliSearchDropletRender(
  val cx: Float,
  val cy: Float,
  val radius: Float,
  val softness: Float,
)

/**
 * Live geometric snapshot (in local px) for [Modifier.liuliSearchGlass].
 */
@Immutable
data class LiuliSearchGlassState(
  val bodyCx: Float,
  val bodyCy: Float,
  val bodyHx: Float,
  val bodyHy: Float,
  val bodyRadius: Float,
  val restHeightPx: Float,
  val droplets: List<LiuliSearchDropletRender>,
  val tintAlpha: Float,
  val tintColor: Color = Color.Unspecified,
)

/**
 * Live geometric & optical snapshot (in local px) for [Modifier.liuliStretchGlass].
 */
@Immutable
data class LiuliStretchGlassState(
  val triggerCx: Float,
  val triggerCy: Float,
  val triggerHx: Float,
  val triggerHy: Float,
  val triggerRadius: Float,
  val panelCx: Float,
  val panelCy: Float,
  val panelHx: Float,
  val panelHy: Float,
  val panelRadius: Float,
  val neckSoftness: Float,
  val neckWidth: Float,
  val panelActive: Float,
  val cardMix: Float,
  val shadowStrength: Float,
  val pressGlow: Float = 0f,
)

/**
 * Parameters passed per frame to the AGSL/SkSL Distortion Wave effect (`LiuliSweep`).
 */
data class LiuliSweepShaderParams(
  val widthPx: Float,
  val heightPx: Float,
  val widthPt: Float,
  val heightPt: Float,
  val flipX: Boolean,
  val flipY: Boolean,
  val ox: Float,
  val oy: Float,
  val spine: Float,
  val radius: Float,
  val squash: Float,
  val time: Float,
  val energy: Float,
  val swell: Float,
  val gravity: Float,
  val glow: Float,
  val clearRadius: Float,
  val rim: Float,
  val tilt: Float,
  val isRing: Boolean,
  val hold: Float,
  val hairClearRadius: Float,
  val amplitude: Float,
  val lensWidth: Float,
  val aberration: Float,
  val blur: Float,
  val blurAhead: Float,
  val blurBehind: Float,
  val lead: Float,
  val tail: Float,
  val strength: Float,
  val rimWidth: Float,
  val rimSoftness: Float,
  val cornerRadius: Float,
  val rimUnevenness: Float,
  val rimPulse: Float,
  val hairlineWidth: Float,
  val hairlineOpacity: Float,
  val hairlineWhite: Float,
  val isLightSurface: Boolean,
  val paletteOklab: FloatArray,
  val aheadOklab: FloatArray,
  val behindOklab: FloatArray,
  val rimLumps: FloatArray,
)

/**
 * Applies the tiered Liquid Glass rendering pipeline to a composable on both Android (AGSL
 * `RenderNode`/`RenderEffect`) and HarmonyOS (`ovCompose` Skiko `RuntimeEffect`).
 */
expect fun Modifier.liuliSurface(
  shape: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(20.dp),
  style: LiuliStyle = LiuliStyle.Regular,
  backdrop: LiuliBackdropState? = null,
  interactiveState: LiuliInteractiveState? = null,
  neighbors: List<LiuliNeighbor> = emptyList(),
  cohesionRadiusPx: Float = 0f,
  droplet: LiuliDropletGeometry = LiuliDropletGeometry.None,
  dropletProvider: ((Size) -> LiuliDropletGeometry)? = null,
  performanceMode: LiuliPerformanceMode? = null,
  accessibility: LiuliAccessibility? = null,
): Modifier

/**
 * Draws a zero-backdrop synthetic Control Lens (Switch / Slider thumb).
 */
expect fun Modifier.liuliSyntheticLens(
  cornerRadiusPx: () -> Float,
  liftProgress: () -> Float,
  isDark: Boolean,
  trackRectPx: (Size) -> FloatArray,
  fillRectPx: (Size) -> FloatArray,
  trackColor: Color,
  fillColor: Color,
  baseSurfaceColor: Color,
  thumbFaceColor: Color,
): Modifier

/**
 * Draws the unified `GlassSearch` metaball body (`[searchField ∪ 0..4 budding droplets]`).
 */
expect fun Modifier.liuliSearchGlass(
  stateProvider: () -> LiuliSearchGlassState,
  blurRadius: Dp = 3.5.dp,
  backdrop: LiuliBackdropState? = null,
): Modifier

/**
 * Draws a unified Liquid Glass metaball field spanning `[trigger ∪ liquid neck ∪ dropdown panel]`.
 */
expect fun Modifier.liuliStretchGlass(
  stateProvider: () -> LiuliStretchGlassState,
  blurRadius: Dp = 8.dp,
  backdrop: LiuliBackdropState? = null,
): Modifier

/**
 * Applies the traveling magnifying / crystal Liquid Glass lens (`LIULI_TABS_LENS_AGSL`)
 * directly over live composable content (`LiuliTabs`, `LiuliSwitch`, `LiuliSlider`, `LiuliSlideToConfirm`).
 */
expect fun Modifier.liuliTabsLensEffect(
  enabled: Boolean,
  lensCenterX: () -> Float,
  lensCenterY: () -> Float,
  lensHalfWidth: () -> Float,
  lensHalfHeight: () -> Float,
  lensRadius: () -> Float,
  pressProgress: () -> Float,
  strength: () -> Float,
  highlightColor: Color,
  isDark: Boolean,
  landingGlow: () -> Float = { 0f },
  magnify: Float = 0.12f,
  transparentLens: Boolean = false,
  bendScale: Float = 1f,
  shadowScale: Float = 1f,
): Modifier

/**
 * Applies the flowing marquee Liquid Glass capsule shader (`LIULI_BADGE_GLASS_AGSL`) for `LiuliBadge`.
 */
expect fun Modifier.liuliBadgeGlassEffect(
  enabled: Boolean,
  badgeCenterX: () -> Float,
  badgeCenterY: () -> Float,
  badgeHalfWidth: () -> Float,
  badgeHalfHeight: () -> Float,
  isDark: Boolean,
): Modifier

/**
 * Applies the crystal glass cap shader (`LIULI_CHECKBOX_CAP_AGSL`) for `LiuliCheckbox`.
 */
expect fun Modifier.liuliCheckboxCapEffect(
  enabled: Boolean,
  capCenterX: () -> Float,
  capCenterY: () -> Float,
  capHalf: () -> Float,
  capRadius: () -> Float,
  pressProgress: () -> Float,
  isDark: Boolean,
): Modifier

/**
 * Applies the full Distortion Wave shader (`LIULI_SWEEP_WAVE_AGSL`) over live content for `LiuliSweep`.
 */
expect fun Modifier.liuliSweepEffect(
  paramsProvider: (widthPx: Float, heightPx: Float) -> LiuliSweepShaderParams?,
): Modifier

/**
 * Computes the adaptive Skia CPU-raster crop scale for blurred/clear glass surfaces based on
 * active [blurPx], cropped area, and [inputScale] (`LiuliPerformanceMode.inputScale`).
 *
 * Heavily blurred frosted glass (`blurPx >= 16px`, e.g. TopAppBar / NavBar) discards all
 * high-frequency detail, so rasterizing at `~0.26x` cuts CPU separable-blur pixels by >85%
 * compared to `0.75x` while preserving identical smooth frost under linear upsampling.
 */
internal fun resolveAdaptiveBackdropRasterScale(
  blurPx: Float,
  paddedAreaPx: Float,
  inputScale: Float,
): Float {
  val base = inputScale.coerceIn(0.40f, 1.0f)
  return when {
    blurPx >= 16f -> (base * 0.26f).coerceIn(0.22f, 0.30f)
    blurPx > 2f -> (base * 0.40f).coerceIn(0.30f, 0.44f)
    paddedAreaPx > 180_000f -> (base * 0.65f).coerceIn(0.45f, 0.72f)
    else -> base
  }
}

/**
 * Applies a platform GPU Gaussian blur directly to a composable's own layer (e.g. popup/input morph blur).
 */
expect fun Modifier.liuliLayerBlur(radiusPx: () -> Float): Modifier

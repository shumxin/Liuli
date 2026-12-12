# LiquidGlass Android (`io.github.shumxin.liquidglass`)

Lightweight, self-contained Jetpack Compose Liquid Glass optical engine & component library for Android (`minSdk = 26`, zero Material 3 dependency).

## Modularization (Now in Android Architecture)

Strictly follows [Now in Android Modularization](https://github.com/android/nowinandroid/blob/main/docs/ModularizationLearningJourney.md) with a downward-only DAG and centralized `build-logic` convention plugins:

```
:app-catalog
 ├── :feature:gallery  ──┐
 ├── :feature:controls ──┼──> :core:designsystem
                         │       ├──> :core:optics
                         │       │       ├──> :core:backdrop ──> :core:model
                         │       │       ├──> :core:motion   ──> :core:model
                         │       │       └──> :core:model
                         │       └──> :core:motion / :core:backdrop / :core:model
```

- **`build-logic/`**: Convention plugins (`liquidglass.android.{library,library.compose,application,application.compose,feature}`).
- **`:core:model`**: Pure immutable optical specs, variants (`Regular`/`Clear`/`Control`), tone overrides, performance modes (`Quality`/`Balanced`/`Performance`/`Minimal`), accessibility, and API 26+ render-tier resolver.
- **`:core:motion`**: Calibrated spring constants, `rubberBand()`, area-preserving `computeGelStretch()`, and `Modifier.glassInteractiveFeedback`.
- **`:core:backdrop`**: Live GPU `GraphicsLayer` capture (`Modifier.glassBackdropSource`), reference-counted idle de-isolation, cross-window coordinate offset mapping, and cyclic self-sampling guard.
- **`:core:optics`**:
  - **API 33+ (`FullAgsl`)**: Scaled local capture + hardware blur + single-pass fused AGSL (continuous superellipse SDF, edge-band refraction, early-exit 3/7-tap spectral dispersion, surroundings `MIRROR`, calibrated diagonal/field specular rim, Fresnel, warm caustic, luminance-preserving press `GLOW`, local `COHESION` neighbor merging, IGN anti-banding dither, `VAST` area cutoff) + zero-backdrop synthetic `CONTROL_LENS_AGSL` for Switch/Slider thumbs.
  - **API 31–32 (`BlurFallback`)**: Hardware `RenderEffect.createBlurEffect` + adaptive specular rim & shadow.
  - **API 26–30 / ReduceTransparency (`ScrimFallback`)**: 4-layer lightweight glass fallback.
- **`:core:designsystem`**: `LiquidGlassTheme`, `GlassSurface`, `GlassInsetCard`, `GlassHairlineDivider`, `GlassBadge`, `ScrollEdgeEffect`, `GlassButton`, `GlassIconButton`, `GlassButtonGroup`, `GlassTopAppBar`, `GlassFloatingTabBar`, `GlassSwitch`, `GlassSlider`, `GlassSegmentedControl`.
- **`:feature:gallery` / `:feature:controls` / `:app-catalog`**: Isolated demo features and interactive catalog application.

## Build & Test

```bash
./gradlew testDebugUnitTest
./gradlew :app-catalog:assembleDebug
```

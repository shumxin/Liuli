# Liuli for Android (`android/`)

Jetpack Compose Liquid Glass optical engine & component library for Android (`minSdk = 26`, zero Material 3 dependency).

Open this directory (`android/`) directly in Android Studio.

## Modularization (Now in Android Architecture)

Strictly follows [Now in Android Modularization](https://github.com/android/nowinandroid/blob/main/docs/ModularizationLearningJourney.md) with a downward-only DAG and centralized `build-logic` convention plugins:

```
:app-catalog
 ├── :feature:gallery    ──┐
 ├── :feature:components ──┤
 ├── :feature:overlays   ──┤
 ├── :feature:controls   ──┼──> :core:designsystem
                           │       ├──> :core:optics
                           │       │       ├──> :core:backdrop ──> :core:model
                           │       │       ├──> :core:motion   ──> :core:model
                           │       │       └──> :core:model
                           │       └──> :core:motion / :core:backdrop / :core:model
:adapter:material3 (opt) ──┴──> :core:designsystem + androidx.compose.material3
```

- **`build-logic/`**: Convention plugins (`liuli.android.{library,library.compose,application,application.compose,feature}`) + `META-INF/LIULI-LICENSE` & `META-INF/LIULI-NOTICE` resource packaging from the repository root.
- **`:core:model`**: Pure immutable optical specs, variants (`LiuliVariant`: `Regular`/`Clear`/`Control`), tone overrides (`LiuliTone`), performance modes (`LiuliPerformanceMode`), accessibility, and API 26+ render-tier resolver (`LiuliCapabilities`).
- **`:core:motion`**: Calibrated spring constants (`LiuliSprings`, `LiuliEngineSprings`), `LiuliDampedSpring`, `rubberBand()`, area-preserving `computeGelStretch()`, and `Modifier.liuliInteractiveFeedback`.
- **`:core:backdrop`**: Live GPU `GraphicsLayer` capture (`Modifier.liuliBackdropSource`), reference-counted idle de-isolation, cross-window coordinate offset mapping, and structural cyclic self-sampling guard.
- **`:core:optics`**:
  - **API 33+ (`FullAgsl`)**: 1:1 identity GPU path with tight `clipRect`, hardware blur (with hybrid Fast Kawase AGSL expansion for radii `> 42 px`) + single-pass fused AGSL (`LiuliShaders.LIULI_SURFACE_AGSL`), native 1.0x directional specular rim, analytic GPU `Blur.OUTER` shadow, plus zero-backdrop `Modifier.liuliSyntheticLens` for Switch/Slider thumbs.
  - **API 31–32 (`BlurFallback`)**: Hardware `RenderEffect.createBlurEffect` + adaptive specular rim & shadow.
  - **API 26–30 / ReduceTransparency (`ScrimFallback`)**: 4-layer lightweight glass fallback.
- **`:core:designsystem`**: `LiuliTheme`, `LiuliScaffold`, `LiuliSurface`, `LiuliInsetCard`, `LiuliHairlineDivider`, `LiuliBadge`, `LiuliScrollEdgeEffect`, `LiuliTextSwap`, `LiuliButton`, `LiuliIconButton`, `LiuliButtonGroup`, `LiuliTopAppBar`, `LiuliCollapsingTopAppBar`, `LiuliSearchBar`, `LiuliFloatingToolbar`, `LiuliFab`, `LiuliActionBar`, `LiuliTabBar`, `LiuliTabs`, `LiuliSwitch`, `LiuliSlider`, `LiuliSegmentedControl`, `LiuliTextField`, `LiuliCheckbox`, `LiuliRadioButton`, `LiuliChip`, `LiuliChipTabRow`, `LiuliStepper`, `LiuliWheelPicker`, `LiuliProgressBar`, `LiuliSpinner`, `LiuliDialog`, `LiuliConfirmDialog`, `LiuliChoiceDialog`, `LiuliBottomSheet`, `LiuliDropdownMenu`, `LiuliToastHost`, `LiuliAccordion`, `LiuliCarousel`, `LiuliDateReel`, `LiuliSweep`, `LiuliSlideToConfirm`, `LiuliActionButton`.
- **`:adapter:material3`** *(optional)*: Zero-lock-in Material 3 bridge (`ColorScheme.toLiuliColorScheme()`, `LiuliMaterialTheme`, `ProvideLiuliMaterialContentColor`, `LiuliMaterialSurface`, `LiuliMaterialIconButton`, `LiuliMaterialFab`, `LiuliMaterialScaffold`) keeping `:core:*` 100% free of Material 3 dependencies.
- **`:feature:gallery` / `:feature:components` / `:feature:overlays` / `:feature:controls` / `:feature:m3demo` / `:app-catalog`**: Isolated demo features and interactive catalog application (`Liuli Catalog`).

## Build & Test

Run from `android/`:

```bash
./gradlew testDebugUnitTest
./gradlew :app-catalog:assembleDebug :app-catalog:assembleRelease
```

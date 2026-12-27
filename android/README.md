# Liuli for Android (`android/`)

Android host application and Android-only Material 3 extensions built on top of the shared KMP Compose modules in [`../shared/`](../shared/).

Open the **repository root** (`Liuli/`) in Android Studio.

## Module Graph

```text
:android:app-catalog
 ├── :shared:catalog
 │    ├── :shared:feature:{components,gallery,overlays,controls}
 │    └── :shared:core:{designsystem,optics,backdrop,motion,model}
 └── :android:feature:m3demo
      └── :android:adapter:material3 ──> :shared:core:designsystem + androidx.compose.material3
```

- **`:shared:core:backdrop` (`androidMain`)**: Zero-copy HWUI `android.graphics.RenderNode` backdrop recording (API 29+) with GPU compositing layer caching, shared downsampled blurred backdrop layers, static display-list caching (`staticContentKey`), reference-counted idle de-isolation, cross-window `ViewTreeObserver` tracking, and structural cyclic self-sampling guard.
- **`:shared:core:optics` (`androidMain`)**:
  - **API 33+ (`FullAgsl`)**: Compositing-layer `RenderNode` batching (avoiding TBDR main-framebuffer splits) + native Skia hardware blur (`RenderEffect.createBlurEffect`) + single-pass fused AGSL (`LiuliShaders.LIULI_SURFACE_AGSL`), standalone 3D tinted glass, and cached lens/badge/checkbox/sweep shaders.
  - **API 31–32 (`BlurFallback`)**: Hardware `RenderEffect.createBlurEffect` + adaptive specular rim & shadow.
  - **API 26–30 / ReduceTransparency (`ScrimFallback`)**: 4-layer lightweight glass fallback.
- **`:android:adapter:material3`** *(optional)*: Zero-lock-in Material 3 bridge (`ColorScheme.toLiuliColorScheme()`, `LiuliMaterialTheme`, `LiuliMaterialSurface`, `LiuliMaterialIconButton`, `LiuliMaterialFab`, `LiuliMaterialScaffold`) keeping `:shared:core:*` 100% free of Material 3 dependencies.
- **`:android:feature:m3demo` & `:android:app-catalog`**: Material 3 dynamic-color demo and thin `ComponentActivity` host mounting `LiuliCatalogApp`.

## Build & Test

Run from the repository root (`Liuli/`):

```bash
./gradlew :shared:core:model:testDebugUnitTest \
          :shared:core:motion:testDebugUnitTest \
          :shared:core:backdrop:testDebugUnitTest \
          :shared:core:optics:testDebugUnitTest \
          :shared:core:designsystem:testDebugUnitTest \
          :android:adapter:material3:testDebugUnitTest

./gradlew :android:app-catalog:assembleDebug :android:app-catalog:assembleRelease
```

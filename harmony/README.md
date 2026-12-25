# Liuli for HarmonyOS (`harmony/`)

> **Status**: Active (`HarmonyOS 5.0.3 / API 15+`, powered by KMP Compose Multiplatform + `Tencent ovCompose` Skiko SkSL)

HarmonyOS host application (`io.github.shumxin.liuli.catalog`) rendering **100% of the shared KMP Liquid Glass components, 10 shared AGSL/SkSL shaders, and all 25+ interactive catalog specimens** from [`../shared/`](../shared/).

## Architecture

- **Shared UI & Shaders (`../shared/`)**: All 41 components (`:shared:core:designsystem`), 26 specimen routes (`:shared:feature:components`), Gallery, Controls, Overlays, and all 10 AGSL/SkSL shaders (`:shared:core:optics`) are compiled for `ohosArm64` into `libliuli_shared.so`.
- **Optical Pipeline (`ohosArm64Main`)**:
  - `:shared:core:backdrop`: Records sibling Compose subtrees via Skia `PictureRecorder` and notifies subscribed floating glass surfaces on repaint for frame-locked scrolling refraction.
  - `:shared:core:optics`: Compiles all 10 shared shaders verbatim via Skiko `RuntimeEffect.makeForShader`, feeding cropped & Gaussian-blurred (`ImageFilter.makeBlur`) offscreen `Surface` snapshots into `RuntimeShaderBuilder.child("content", imageShader)`.
- **Thin ArkUI Host (`harmony/entry/`)**:
  - `EntryAbility.ets` / `Index.ets`: Full-screen immersive window hosting `Compose` (`compose.har` + `skikobridge.har`) and forwarding lifecycle & back events into `MainArkUIViewController`.
  - `src/main/cpp/napi_init.cpp`: Minimal NAPI bridge linking `libliuli_shared.so` and registering `androidx_compose_ui_arkui_init` + `MainArkUIViewController`.

## Build & Run

1. Build and sync `libliuli_shared.so` + C header from the repository root:

```bash
./gradlew :shared:catalog:syncDebugOhosBinaries
```

2. Install OHPM bridge packages and assemble the HAP (or open `harmony/` in DevEco Studio):

```bash
cd harmony
ohpm install --all
hvigorw assembleHap --no-daemon
```

The assembled HAP is generated at `harmony/entry/build/default/outputs/default/entry-default-unsigned.hap`.

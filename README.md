# Liuli (琉璃)

**English** | [简体中文](README_ZH.md)

[![CI](https://github.com/shumxin/Liuli/actions/workflows/ci.yml/badge.svg)](https://github.com/shumxin/Liuli/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-API_26%2B_(AGSL_API_33%2B)-3DDC84?logo=android&logoColor=white)](android/README.md)
[![HarmonyOS](https://img.shields.io/badge/HarmonyOS-API_15%2B_(ovCompose)-0A59F7)](harmony/README.md)
[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin_Multiplatform-Compose-7F52FF?logo=kotlin&logoColor=white)](shared/)

**Liuli (`io.github.shumxin.liuli`)** is a cross-platform **Liquid Glass** optical design system and component library built with **Kotlin Multiplatform Compose** — sharing 100% of UI components, spring physics, and AGSL/SkSL shaders across **Android** and **HarmonyOS**, with a native **iOS** SwiftUI/Metal target planned on the same design spec ([`spec/`](spec/README.md)).

> Design language, optical shaders, and interaction physics are inspired by and ported from [**bilalgursen/liquid-glass**](https://github.com/bilalgursen/liquid-glass) — rebuilt natively in KMP Compose (AGSL/SkSL) for Android & HarmonyOS.

<p align="center">
  <a href="https://github.com/shumxin/Liuli/releases/download/v0.1.0/liuli-showcase-1080p.mp4">
    <picture>
      <source media="(prefers-reduced-motion: reduce)" srcset="docs/media/showcase-still.png">
      <img src="docs/media/showcase.webp" width="100%" alt="Liuli Liquid Glass showcase: LiuliNavBar, LiuliButton, LiuliTabs, LiuliSwitch, LiuliDialog, LiuliCarousel, and LiuliSweep running at 60fps.">
    </picture>
  </a>
  <br>
  <sub>Android &amp; HarmonyOS · 1080p real-device showcase · <a href="https://github.com/shumxin/Liuli/releases/download/v0.1.0/liuli-showcase-1080p.mp4">Watch full 44s 60fps MP4 ↗</a></sub>
</p>

---

## Highlights

- **Real-Time Optical Shaders (AGSL & SkSL)**: Single-pass refraction, chromatic dispersion, 3-layer inner bevel depth shading, studio Fresnel rim lighting, backlit press glow, warm caustics, and metaball stretch/droplet morphing — sharing 10 shaders verbatim across Android (`RuntimeShader`) and HarmonyOS (Skiko `RuntimeEffect`).
- **True G2 Continuous Corners**: Powered by a vendored KMP build of [**Kyant0/Shapes**](third-party/shapes/README.md) (`com.kyant.shapes`) for authentic curvature-continuous squircle corners across cards, pills, sheets, and controls.
- **Tactile Damped-Spring Physics**: Analytic damped spring motion for interactive lens magnification (`LiuliNavBar`, `LiuliTabs`, `LiuliSwitch`, `LiuliSlider`), gel pull deformation (`LiuliButton`), and liquid bridge merging (`LiuliActionButton`, `LiuliSelect`).
- **Zero Material 3 Lock-In**: `:shared:core:*` depends only on Compose Foundation/UI/Animation. Optional Material 3 interoperability lives in `:android:adapter:material3`.
- **Production-Grade Performance & Graceful Fallbacks**: Hardware `RenderNode` compositing layers, shared downsampled backdrop blur caches, zero-recomposition animation hot paths, and automatic fallback tiers (`FullAgsl` -> `BlurFallback` -> `ScrimFallback`, plus `reduceTransparency` / `reduceMotion` / `highContrast` accessibility support).

---

## Platform Support

| Platform | Directory | Status | Rendering Stack |
| --- | --- | --- | --- |
| **Android** | [`shared/`](shared/) + [`android/`](android/README.md) | Active (`minSdk 26`) | KMP Compose + API 33+ AGSL (`RuntimeShader` / `RenderEffect`) + HWUI `RenderNode` layers & shared blur cache; API 31–32 hardware blur fallback; API 26–30 scrim fallback |
| **HarmonyOS** | [`shared/`](shared/) + [`harmony/`](harmony/README.md) | Active (`API 15+`) | KMP Compose (`Tencent ovCompose` `1.6.1-KBA-007`) + Skiko SkSL (`RuntimeEffect`) + two-level backdrop/shader caching & adaptive downsampling |
| **iOS** | [`ios/`](ios/README.md) | Planned | Native SwiftUI / UIKit — iOS 26+ `.glassEffect()` / `GlassEffectContainer`, iOS 17–25 Metal fallback |

---

## Component Catalog

`:shared:core:designsystem` ships **40+ Liquid Glass composables** showcased across **26 interactive specimens** in the Catalog app:

| Category | Components |
| --- | --- |
| **Actions** | `LiuliButton` (Clear/Tinted, press glow & drag pull), `LiuliIconButton`, `LiuliActionButton` (gooey droplet merge), `LiuliButtonGroup`, `LiuliSlideToConfirm`, `LiuliFab`, `LiuliActionBar` |
| **Navigation** | `LiuliNavBar` (crystal scrub lens + auto-collapse), `LiuliTabs` / `LiuliSegmentedControl`, `LiuliTabBar`, `LiuliTopAppBar`, `LiuliCollapsingTopAppBar`, `LiuliFloatingToolbar` |
| **Selection & Inputs** | `LiuliSwitch` (lens lift + loading state), `LiuliSlider` (magnifier thumb + segmented ticks), `LiuliCheckbox` (refractive cap), `LiuliInput`, `LiuliSearchBar`, `LiuliSelect` (stretch morph), `LiuliWheelPicker`, `LiuliDateReel`, `LiuliCounter` |
| **Overlays & Feedback** | `LiuliDialog` / `LiuliConfirmDialog` / `LiuliChoiceDialog` / `LiuliLoadingDialog`, `LiuliBottomSheet`, `LiuliDropdownMenu`, `LiuliPopover`, `LiuliToastHost` / `LiuliToaster`, `LiuliBadge` (marquee lens), `LiuliProgressBar`, `LiuliCircularProgress`, `LiuliSpinner`, `LiuliProgressPill` |
| **Containers & Surfaces** | `LiuliSurface`, `LiuliScaffold`, `LiuliCard` / `LiuliInsetCard`, `LiuliCarousel`, `LiuliAccordion`, `LiuliSweepHost` |

---

## Quick Usage

Wrap your screen in `LiuliTheme` and place background content and floating glass overlays inside `LiuliBackdropHost` (or use `LiuliScaffold` for automatic top/bottom bar backdrop wiring):

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.designsystem.*

@Composable
fun LiquidGlassScreen() {
  var enabled by remember { mutableStateOf(true) }
  var volume by remember { mutableFloatStateOf(0.6f) }

  LiuliTheme(darkTheme = true) {
    LiuliBackdropHost(
      modifier = Modifier.fillMaxSize(),
      // Optional: set staticContentKey when the backdrop does not change per frame
      staticContentKey = "hero_gradient",
      content = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.linearGradient(
                listOf(Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFFDB2777))
              )
            )
        )
      },
      overlay = {
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          LiuliButton(
            text = "Play Glass",
            onClick = { enabled = !enabled },
          )
          LiuliSwitch(
            checked = enabled,
            onCheckedChange = { enabled = it },
          )
          LiuliSlider(
            value = volume,
            onValueChange = { volume = it },
            step = 0.2f,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
    )
  }
}
```

> **Note on Showcase Icons**: Demo icons in `:shared:feature:icons` are intentionally kept out of `:shared:core:designsystem` so consumers bring their own icon set without extra asset bloat.

---

## Performance Benchmarks

Liuli includes a shared **Heavy Benchmark Lab** ([`LiuliBenchmarkLab.kt`](shared/catalog/src/commonMain/kotlin/io/github/shumxin/liuli/catalog/shared/LiuliBenchmarkLab.kt)) accessible from the **Controls** tab or directly via Android Intent:

```bash
adb shell am start -n io.github.shumxin.liuli.catalog/.MainActivity \
  --es benchmark_case scrolling_glass_list
```

### Android Real Device — Pixel 4a (5G)
*Snapdragon 765G · Adreno 620 · Android 14 (API 34) · 1080x2340 @ 60Hz · Profileable Release + AOT (`cmd package compile -m speed`)*

| Heavy Stress Case | Metric | Before Optimization | After Optimization | Delta |
| --- | --- | :---: | :---: | :---: |
| **`scrolling_glass_list`**<br>40 scrolling glass cards over aurora | Janky frames | 44.8% | **1.3%** | **-97.1%** |
| | Frame total (avg) | 81.7 ms | **20.3 ms** | **4.0x faster** |
| | GPU P50 / P90 / P99 | 23 / >4000 / >4000 ms | **9 / 9 / 16 ms** | Locked 60 FPS |
| **`heavy_frost`**<br>3 full-width 24/30/36dp frosted panels + Dialog | Janky frames | 40.9% | **0.4%** | **-99.0%** |
| | Frame total (avg) | 80.7 ms | **30.8 ms** | **2.6x faster** |
| | GPU P50 / P90 / P99 | 22 / >4000 / >4000 ms | **11 / 12 / 13 ms** | Locked 60 FPS |
| **`interactive_lens`**<br>NavBar lens + Tabs + Slider scrub | Janky frames | 5.5% | **0.5%** | **-90.9%** |
| | GPU P50 / P90 | 16 / 24 ms | **14 / 19 ms** | Smooth 60 FPS |
| **`glass_matrix`** (extreme)<br>24 simultaneous live glass tiles over 60fps motion | P50 / P90 / P99 | 97 / 105 / 113 ms | **73 / 81 / 81 ms** | **-23% ~ -28%** |

### HarmonyOS — Emulator 6-Scenario Suite (`ovCompose` Skiko)
*CPU & Native Heap measured via `hidumper` across idle, feed scroll, NavBar drag, category filter, card showcase, and control scrub:*

- **CPU usage**: Reduced **19% – 50%** across all 6 scenarios (e.g. main-thread NavBar drag `76.9% -> 48.0%`, feed scroll `41.3% -> 28.4%`).
- **Native Heap**: Reduced **39% – 56%** across all 6 scenarios (`63.7–82.9 MB -> 31.5–44.5 MB`) via adaptive backdrop downsampling and deterministic Skiko `Managed` resource lifecycle cleanup.

---

## Monorepo Layout

```text
Liuli/
├── spec/                  # Single source of truth: design tokens, spring params, and golden motion test vectors
├── third-party/shapes/    # Vendored Kyant0/Shapes (v1.2.1) adapted for androidTarget + ohosArm64
├── build-logic/           # Shared KMP + Android + ovCompose convention plugins & LICENSE/NOTICE packaging
├── shared/                # Android + HarmonyOS shared KMP Compose modules (androidTarget + ohosArm64)
│   ├── core/              # model, motion, backdrop, optics (10 shared AGSL/SkSL shaders), designsystem
│   ├── feature/           # components (26 specimen pages), gallery, overlays, controls, icons (demo-only)
│   └── catalog/           # Shared LiuliCatalogApp, LiuliBenchmarkLab & HarmonyOS libliuli_shared.so export
├── android/               # Android-specific extensions (adapter:material3, feature:m3demo) & app-catalog host
├── harmony/               # HarmonyOS DevEco Studio host shell (ArkUI Compose XComponent + libliuli_shared.so)
├── ios/                   # iOS native SwiftUI/UIKit library + Catalog app (planned)
├── LICENSE                # Apache License, Version 2.0
└── NOTICE                 # Third-party copyright & license attributions
```

---

## Build & Run

> **Toolchain Note**: This monorepo currently uses the Tencent `ovCompose` KMP toolchain (`Kotlin 2.4.21-KBA-010`, `Compose Multiplatform 1.6.1-KBA-007`) configured in [`settings.gradle.kts`](settings.gradle.kts) and [`gradle/libs.versions.toml`](gradle/libs.versions.toml) so a single build produces both Android APKs and HarmonyOS `ohosArm64` shared binaries. JDK 17 is recommended.

### Android

```bash
./gradlew testDebugUnitTest
./gradlew :android:app-catalog:assembleDebug :android:app-catalog:assembleRelease
```

### HarmonyOS

```bash
./gradlew :shared:catalog:syncDebugOhosBinaries
cd harmony
ohpm install --all
hvigorw assembleHap --no-daemon
```

See [`android/README.md`](android/README.md), [`harmony/README.md`](harmony/README.md), and [`spec/README.md`](spec/README.md) for platform architecture and module graphs.

---

## Acknowledgements

- **[Liquid Glass UI (`bilalgursen/liquid-glass`)](https://github.com/bilalgursen/liquid-glass)** ([docs](https://liquidglass.onemorethink.dev)) — MIT License (`Copyright (c) 2026 Bilal Abdullah Gürşen`). Liuli's AGSL/SkSL optical lighting/refraction pipeline, spring physics constants, component interaction choreography, and portions of the catalog showcase are ported to mobile from or inspired by this project.
- **[Kyant0/Shapes (`Kyant0/Shapes`)](https://github.com/Kyant0/Shapes)** — Apache License 2.0 (`Copyright (C) 2026 Kyant`). Vendored (`v1.2.1` `commonMain`) into [`third-party/shapes`](third-party/shapes/README.md) for exact G2 curvature-continuous rounded corners across Android and HarmonyOS.
- **[Tencent ovCompose (`Tencent-TDS/ovCompose-sample`)](https://github.com/Tencent-TDS/ovCompose-sample)** — Apache License 2.0 (`Copyright (C) 2025 THL A29 Limited`). Provides Kotlin Multiplatform Compose & Skiko SkSL runtime bridging for HarmonyOS (`ohosArm64`).
- **[Lucide Icons](https://lucide.dev)** — ISC License. Selected vector icon paths are used exclusively in the demo/catalog showcase module (`:shared:feature:icons`).
- **[Now in Android](https://github.com/android/nowinandroid)** — Apache License 2.0. Reference for the downward-only Gradle modularization and `build-logic` convention plugin layout.

---

## License

Copyright 2026 shumxin.

Licensed under the **Apache License, Version 2.0** — see [LICENSE](LICENSE) for the full license text and [NOTICE](NOTICE) for third-party copyright and license attributions.

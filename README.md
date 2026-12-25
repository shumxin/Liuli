# Liuli (琉璃) · `io.github.shumxin.liuli`

Cross-platform Liquid Glass design system & optical component libraries — **shared Kotlin Multiplatform Compose (`ovCompose`) for Android & HarmonyOS, native SwiftUI for iOS, unified design/physics spec (`spec/`)**.

## Platforms

| Platform | Directory | Status | Rendering Stack |
| --- | --- | --- | --- |
| **Android** | [`shared/`](shared/) + [`android/`](android/README.md) | Active (`minSdk = 26`) | Shared KMP Compose UI + Android API 33+ AGSL (`RuntimeShader` / `RenderEffect`) + zero-copy HWUI `RenderNode` + API 26–32 fallbacks |
| **HarmonyOS** | [`shared/`](shared/) + [`harmony/`](harmony/README.md) | Active (`API 15+`) | Shared KMP Compose UI (`Tencent ovCompose` `1.6.1-KBA-007`) + Skiko SkSL (`RuntimeEffect` / `RuntimeShaderBuilder`) running 100% of the shared shaders |
| **iOS** | [`ios/`](ios/README.md) | Planned | Native SwiftUI / UIKit — iOS 26+ native `.glassEffect()` / `GlassEffectContainer`, iOS 17–25 Metal fallback |

## Monorepo Layout

```text
Liuli/
├── spec/                  # Single source of truth: design tokens, spring params, and golden motion test vectors
├── build-logic/           # Shared KMP + Android + ovCompose convention plugins & LICENSE/NOTICE packaging
├── shared/                # Android + HarmonyOS shared KMP Compose modules (androidTarget + ohosArm64)
│   ├── core/              # model, motion, backdrop, optics (10 shared AGSL/SkSL shaders), designsystem (41 components)
│   ├── feature/           # components (26 specimen pages), gallery, overlays, controls
│   └── catalog/           # Shared LiuliCatalogApp + HarmonyOS libliuli_shared.so export
├── android/               # Android-specific extensions (adapter:material3, feature:m3demo) & app-catalog host
├── harmony/               # HarmonyOS DevEco Studio host shell (ArkUI Compose XComponent + libliuli_shared.so)
├── ios/                   # iOS native SwiftUI/UIKit library + Catalog app (planned; open in Xcode)
├── LICENSE                # Apache License, Version 2.0
└── NOTICE                 # Third-party copyright & license attributions
```

## Quick Start

### Android (open repository root in Android Studio)

```bash
./gradlew testDebugUnitTest
./gradlew :android:app-catalog:assembleDebug :android:app-catalog:assembleRelease
```

### HarmonyOS (compile KMP `.so`, then open `harmony/` in DevEco Studio)

```bash
./gradlew :shared:catalog:syncDebugOhosBinaries
cd harmony
ohpm install --all
hvigorw assembleHap --no-daemon
```

See [`android/README.md`](android/README.md), [`harmony/README.md`](harmony/README.md), and [`spec/README.md`](spec/README.md) for module DAGs and platform details.

## Acknowledgements

- **[Liquid Glass UI (`bilalgursen/liquid-glass`)](https://github.com/bilalgursen/liquid-glass)** ([docs](https://liquidglass.onemorethink.dev)) — MIT License (`Copyright (c) 2026 Bilal Abdullah Gürşen`). Liuli's AGSL/SkSL optical lighting/refraction pipeline, spring physics constants, component interaction choreography, and portions of the catalog showcase are ported to mobile from or inspired by this project.
- **[Tencent ovCompose (`Tencent-TDS/ovCompose-sample`)](https://github.com/Tencent-TDS/ovCompose-sample)** — Apache License 2.0 (`Copyright (C) 2025 THL A29 Limited`). Provides Kotlin Multiplatform Compose & Skiko SkSL runtime bridging for HarmonyOS (`ohosArm64`).
- **[Now in Android](https://github.com/android/nowinandroid)** — Apache License 2.0. Reference for the downward-only Gradle modularization and `build-logic` convention plugin layout.

## License

Copyright 2026 shumxin.

Licensed under the **Apache License, Version 2.0** — see [LICENSE](LICENSE) for the full license text and [NOTICE](NOTICE) for third-party copyright and license attributions.

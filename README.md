# Liuli (琉璃) · `io.github.shumxin.liuli`

Cross-platform Liquid Glass design system & native optical component libraries — **shared design/physics specification (`spec/`), native platform rendering**.

## Platforms

| Platform | Directory | Status | Rendering Stack |
| --- | --- | --- | --- |
| **Android** | [`android/`](android/README.md) | Active (`minSdk = 26`) | Jetpack Compose + API 33+ AGSL (`RuntimeShader` / `RenderEffect`) + HWUI `GraphicsLayer` + API 26–32 fallbacks |
| **iOS** | [`ios/`](ios/README.md) | Planned | SwiftUI / UIKit — iOS 26+ native `.glassEffect()` / `GlassEffectContainer`, iOS 17–25 Metal fallback |
| **HarmonyOS** | [`harmony/`](harmony/README.md) | Planned | ArkUI (ArkTS) — `displaySync` VSync physics + ArkUI blur / `RenderNode` / GLSL aligned to Android |

## Monorepo Layout

```text
Liuli/
├── spec/          # Single source of truth: design tokens, spring params, and golden motion test vectors
├── android/       # Android Jetpack Compose library + Liuli Catalog app (open in Android Studio)
├── ios/           # iOS SwiftUI/UIKit native library + Catalog app (planned; open in Xcode)
├── harmony/       # HarmonyOS NEXT ArkTS HAR library + Catalog app (planned; open in DevEco Studio)
├── LICENSE        # Apache License, Version 2.0
└── NOTICE         # Third-party copyright & license attributions
```

## Quick Start (Android)

```bash
cd android
./gradlew testDebugUnitTest
./gradlew :app-catalog:assembleDebug :app-catalog:assembleRelease
```

See [`android/README.md`](android/README.md) for the full module DAG and architecture notes, and [`spec/README.md`](spec/README.md) for cross-platform tokens and test vectors.

## Acknowledgements

- **[Liquid Glass UI (`bilalgursen/liquid-glass`)](https://github.com/bilalgursen/liquid-glass)** ([docs](https://liquidglass.onemorethink.dev)) — MIT License (`Copyright (c) 2026 Bilal Abdullah Gürşen`). Liuli's AGSL optical lighting/refraction pipeline, spring physics constants, component interaction choreography, and portions of the catalog showcase are ported to mobile from or inspired by this project.
- **[Kyant0/Shapes](https://github.com/Kyant0/Shapes)** — Apache License 2.0. Provides G2 continuous-curvature rounded rectangle and capsule geometry on Android.
- **[Now in Android](https://github.com/android/nowinandroid)** — Apache License 2.0. Reference for the downward-only Gradle modularization and `build-logic` convention plugin layout.

## License

Copyright 2026 shumxin.

Licensed under the **Apache License, Version 2.0** — see [LICENSE](LICENSE) for the full license text and [NOTICE](NOTICE) for third-party copyright and license attributions.

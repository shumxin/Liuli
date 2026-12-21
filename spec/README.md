# Liuli Cross-Platform Specification (`spec/`)

`spec/` is the **single source of truth** shared by all native platform implementations of Liuli (`android/`, `ios/`, `harmony/`).

Instead of forcing a single cross-platform rendering runtime (which would sacrifice iOS 26 native Liquid Glass or introduce heavy KMP/N-API bridging on HarmonyOS), each platform implements Liuli using its **native UI & GPU stack**, aligned against the shared tokens, behavioral specs, and golden test vectors in this directory.

## Platform Rendering Strategy

| Platform | UI Framework | Optical / Glass Engine | Physics Loop |
| --- | --- | --- | --- |
| **Android** (`android/`) | Jetpack Compose | API 33+ AGSL (`RuntimeShader` + `RenderEffect`) + HWUI `GraphicsLayer`; API 31–32 blur fallback; API 26–30 scrim fallback | Compose `withFrameNanos` + `LiuliDampedSpring` |
| **iOS** (`ios/`) | SwiftUI / UIKit | iOS 26+ native `.glassEffect()` / `GlassEffectContainer` / `UIGlassEffect`; iOS 17–25 `.ultraThinMaterial` + Metal `.layerEffect` fallback | Native SwiftUI spring / `CADisplayLink` |
| **HarmonyOS** (`harmony/`) | ArkUI (ArkTS) | ArkUI `backgroundEffect` / `backdropBlur` + `RenderNode` / GLSL optical shaders aligned to Android `LiuliShaders` | `displaySync` VSync + ArkTS `LiuliDampedSpring` |

## Directory Contents

- `tokens/` — Language-agnostic design & physics tokens (`colors.json`, `dimensions.json`, `springs.json`).
- `vectors/` — Mathematical golden test vectors (`motion-vectors.json`) validated by JUnit (`android/`), XCTest (`ios/`), and Hypium (`harmony/`).

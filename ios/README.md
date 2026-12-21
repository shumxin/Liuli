# Liuli for iOS (`ios/`)

> **Status**: Planned

Native SwiftUI / UIKit implementation of Liuli aligned to [`spec/`](../spec/README.md).

## Architecture Direction

- **iOS 26+ (Primary)**: Built directly on Apple's native Liquid Glass APIs (`.glassEffect()`, `GlassEffectContainer`, `UIGlassEffect`) to leverage system backdrop sampling, dynamic luminance adaptation, accessibility (`Reduce Transparency` / `Reduce Motion`), and battery efficiency, while exposing Liuli's unified component API & signature interactions (`ActionButton`, `SlideToConfirm`, `Tabs`, `Sweep`, etc.).
- **iOS 17–25 (Fallback)**: `.ultraThinMaterial` + SwiftUI Metal `.layerEffect` / `ShaderLibrary` shaders aligned to `android/core/optics`.
- **SwiftPM Layout**: Once Swift sources are added under `ios/Sources/Liuli` and `ios/Tests/LiuliTests`, a root `Package.swift` will expose the `Liuli` Swift package pointing to those paths, alongside `ios/CatalogApp/` for the interactive showcase.
- **Physics Parity**: Unit tests in `ios/Tests/LiuliTests` will validate spring and gesture parity against [`spec/vectors/motion-vectors.json`](../spec/vectors/motion-vectors.json).

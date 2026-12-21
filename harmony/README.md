# Liuli for HarmonyOS (`harmony/`)

> **Status**: Planned

Native HarmonyOS NEXT (ArkUI / ArkTS) implementation of Liuli aligned to [`spec/`](../spec/README.md) and the Android optical pipeline in [`android/`](../android/README.md).

## Architecture Direction

- **Motion & Physics**: Pure ArkTS `LiuliDampedSpring`, `rubberBand`, and gesture state machines driven by `displaySync` (VSync 60/120fps) and validated against [`spec/vectors/motion-vectors.json`](../spec/vectors/motion-vectors.json) using Hypium unit tests.
- **Optical Pipeline**:
  - Standard frosted glass surfaces & cards via ArkUI `backgroundEffect` / `backdropBlur` / `visualEffect`.
  - High-fidelity bevel refraction, dispersion, Fresnel rim, and smooth-min (`sminPoly`) metaball effects ported 1:1 from Android AGSL (`android/core/optics/.../LiuliShaders.kt`) to ArkGraphics / `RenderNode` / GLSL ES 3.00 shaders with graceful fallback tiers.
- **Planned Layout** (open `harmony/` directly in DevEco Studio):
  - `harmony/liuli/` — Publishable OHPM HAR library (`model`, `motion`, `optics`, `components`).
  - `harmony/entry/` — Interactive HarmonyOS Catalog Demo app.

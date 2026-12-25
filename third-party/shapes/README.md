# Kyant0/Shapes (Vendored KMP Module)

- **Upstream**: https://github.com/Kyant0/Shapes
- **Version**: `1.2.1` (`io.github.kyant0:shapes:1.2.1`, extracted from `commonMain` sources)
- **License**: Apache License, Version 2.0 (Copyright 2026 Kyant)

## Why Vendored?

1. Published `io.github.kyant0:shapes-android:1.2.1` declares `minCompileSdk = 37` and pulls in `org.jetbrains.compose.ui:ui-android:1.12.0`, conflicting with this repository's `ovCompose` KMP toolchain (`AGP 8.5.2`, `compileSdk = 35`, `Compose Multiplatform 1.6.1-KBA-007`).
2. Upstream does not publish an `ohosArm64` target yet.

## Local Adaptations

- Built via `:third-party:shapes` using `liuli.kmp.compose` (`androidTarget` + `ohosArm64`).
- Added `ComposeCompat.kt` providing internal `fastCoerceIn(Float/Double)` extensions and removed `import androidx.compose.ui.util.fastCoerceIn` from 5 files for Compose Multiplatform `1.6.1-KBA-007` compatibility.
- Original `com.kyant.shapes` package and exact G2 continuous-curvature mathematical solver are preserved verbatim.

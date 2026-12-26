package io.github.shumxin.liuli.core.optics

import com.kyant.shapes.RoundedCornerStyle

/**
 * On HarmonyOS (`ohosArm64` ovCompose / Skia Ganesh with 0× MSAA), `Outline.Generic(Path)` clips
 * fall back to a 1-bit stencil mask with zero anti-aliasing, causing staircase jaggies on clipped
 * rounded corners and capsules. Resolving to [RoundedCornerStyle.Circular] emits `Outline.Rounded`
 * so Skia Ganesh runs its analytic GPU RRect fragment-shader clip with crisp subpixel AA.
 */
internal actual fun resolveEffectiveCornerStyle(style: RoundedCornerStyle): RoundedCornerStyle =
  RoundedCornerStyle.Circular

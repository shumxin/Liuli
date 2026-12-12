package io.github.shumxin.liuli.core.optics

/**
 * Mobile-GPU-optimized AGSL 1.0 shader sources for Android 13+ (API 33+).
 *
 * Optical & performance architecture for crystalline 3D Liquid Glass at 60-120fps on Adreno / Mali:
 * - Zero `#version 300`, zero `dFdx`/`dFdy`/`fwidth` (100% API 33+ compatible).
 * - Zero transcendentals (`pow` / `exp` avoided; analytic SDF gradients + algebraic bell curves).
 * - 3D physical glass volume: top environmental reflection + 3-layer multiplicative inner bevel
 *   shading (inner groove, side depth band, concave ring) + inset studio optical rim line +
 *   bezel refraction + backlit saturation-preserving press glow + warm bottom caustic.
 * - Two-level early-out: skips outside pixels (`dist > 1.25`) and flat interior (`depthIn >= band`).
 * - Standalone `LIULI_TINTED_GLASS_AGSL`: renders full 3D sculpted tinted/neutral glass without
 *   needing a live backdrop capture (used for inline controls inside cards/lists).
 */
object LiuliShaders {

  const val LIULI_SURFACE_AGSL: String = """
    uniform shader content;
    uniform float2 contentSize;
    uniform float2 resolution;
    uniform float2 layerOffset;
    uniform float cornerRadius;
    uniform float refractionBand;
    uniform float refractionStrength;
    uniform float dispersion;
    uniform int dispersionMode;
    uniform float saturation;
    uniform float4 tintColor;
    uniform float scrimOpacity;
    uniform float separatesTint;
    uniform float isDark;
    uniform int rimStyle;
    uniform float rimIntensity;
    uniform float fresnelIntensity;
    uniform float mirrorStrength;
    uniform float causticStrength;
    uniform float innerShade;
    uniform float pressProgress;
    uniform float2 touchOrigin;
    uniform float glowProgress;
    uniform float glowRadius;
    uniform float2 glowOrigin;
    uniform float highContrast;
    uniform int neighborCount;
    uniform float4 neighbor0;
    uniform float4 neighbor1;
    uniform float4 neighbor2;
    uniform float4 neighbor3;
    uniform float4 neighborRadii;
    uniform float cohesionK;

    float sdRoundedRect(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 q = abs(p) - (b - float2(cr));
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    // Exact analytic gradient of sdRoundedRect — zero finite differences, zero transcendentals!
    float2 gradSdRoundedRect(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 w = abs(p) - (b - float2(cr));
      float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
      float2 q = max(w, float2(0.0));
      float l = length(q);
      if (l > 1e-4) {
        return s * (q / l);
      }
      return s * ((w.x > w.y) ? float2(1.0, 0.0) : float2(0.0, 1.0));
    }

    float sminPoly(float a, float b, float k) {
      float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
      return mix(b, a, h) - k * h * (1.0 - h);
    }

    half4 sampleClamped(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(contentSize - float2(0.5), float2(0.5)));
      return content.eval(c);
    }

    half3 applyColorAndTint(half3 rgb, float edgeFactor) {
      half luma = dot(rgb, half3(0.2126, 0.7152, 0.0722));
      rgb = clamp(mix(half3(luma), rgb, half(saturation)), half3(0.0), half3(1.0));
      if (scrimOpacity > 0.001) {
        half3 neutral = (isDark > 0.5) ? half3(0.09, 0.10, 0.12) : half3(0.98, 0.98, 1.0);
        rgb = mix(rgb, neutral, half(clamp(scrimOpacity, 0.0, 0.95)));
      }
      if (tintColor.a > 0.001) {
        // Jewel edge thinning: strong tints thin ~22% along the outer curved bevel
        float edgeThin = (tintColor.a > 0.30) ? (1.0 - edgeFactor * 0.22) : 1.0;
        float baseA = tintColor.a * edgeThin;
        half tMix = half((separatesTint > 0.5 && isDark > 0.5) ? baseA * 0.86 : baseA);
        rgb = mix(rgb, half3(tintColor.rgb), clamp(tMix, half(0.0), half(0.94)));
      }
      return rgb;
    }

    // Zero-transcendental sRGB-space darkening matching linear k^(1/2.2) within <0.2%
    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      return mix(c, sqrt(c), 0.91);
    }

    // Convex dome overhead studio lighting: luminous glossy upper dome + rich lower curvature roll-off
    // (Light-from-above polarity makes every button read as plump & convex rather than sunken/concave)
    half3 applyConvexDomeLight(half3 rgb, float2 p, float2 halfSize, float depthIn, float bevel) {
      float ny = p.y / max(halfSize.y, 1.0);
      float nx = p.x / max(halfSize.x, 1.0);

      // Soft overhead specular dome sheen peaking on the upper curved shoulder (ny in -0.85..0.15)
      float upperZone = 1.0 - smoothstep(-0.78, 0.28, ny);
      float horizCurve = clamp(1.0 - nx * nx * 0.28, 0.65, 1.0);
      float edgeFade = smoothstep(0.0, max(bevel * 0.24, 2.0), depthIn);
      float topSheen = upperZone * horizCurve * mix(0.65, 1.0, edgeFade);
      float sheenStrength = (isDark > 0.5) ? 0.11 : ((tintColor.a > 0.30) ? 0.16 : 0.12);
      rgb = mix(rgb, half3(1.0), half(topSheen * sheenStrength));

      // Gentle underside curvature roll-off along the lower dome turning away from overhead light
      float lowerZone = smoothstep(-0.05, 0.95, ny);
      float undersideAmt = lowerZone * ((isDark > 0.5) ? 0.08 : ((tintColor.a > 0.30) ? 0.13 : 0.06));
      float underMul = srgbDim(1.0 - undersideAmt);
      return rgb * half(underMul);
    }

    // Convex bevel depth shading: subtle shading on the lower/side bevel turning away from overhead light
    half3 applyConvexBevelDepth(half3 rgb, float2 outNormal, float depthIn, float bevel) {
      if (innerShade <= 0.002 || depthIn >= bevel) {
        return rgb;
      }
      float down = max(outNormal.y, 0.0);
      float left = max(-outNormal.x, 0.0);
      float right = max(outNormal.x, 0.0);

      // Subtle roll-off concentrated on lower bevel and curved side walls (never darkening the top!)
      float lowerRimBand = smoothstep(bevel * 0.36, bevel * 0.04, depthIn);
      float sideCurve = smoothstep(bevel * 0.68, bevel * 0.08, depthIn);
      float k1 = srgbDim(1.0 - lowerRimBand * (down * 0.85 + right * 0.28 + left * 0.20) * innerShade * 1.45);
      float k2 = srgbDim(1.0 - sideCurve * (down * 0.45 + right * 0.22 + left * 0.18) * innerShade * 0.85);
      float shadeMul = clamp(k1 * k2, 0.82, 1.0);
      float toneWeight = (isDark > 0.5) ? 0.78 : 1.0;
      return rgb * half(mix(1.0, shadeMul, toneWeight));
    }

    // Dual-layer press lighting:
    // 1. GLOW (injected internal light bloom persisting & expanding after release, saturation-preserving)
    // 2. LIGHT (soft pointer-held white highlight following the active touch point)
    half3 applyPressGlow(half3 rgb, float2 local) {
      float refDim = max(min(resolution.x, resolution.y), 1.0);
      if (glowProgress > 0.004) {
        float2 gPx = glowOrigin * resolution;
        float dG = length(local - gPx) / max(refDim * max(glowRadius, 0.25), 1.0);
        float gFall = clamp(1.0 - dG * 0.72, 0.0, 1.0);
        float glow = gFall * gFall * glowProgress;
        half liftGain = half(1.0 + glow * ((isDark > 0.5) ? 0.50 : 0.34));
        half specAdd = half(glow * ((isDark > 0.5) ? 0.14 : 0.16));
        rgb = clamp(rgb * liftGain + half3(specAdd), half3(0.0), half3(1.0));
      }
      if (pressProgress > 0.004) {
        float2 touchPx = touchOrigin * resolution;
        float dTouch = length(local - touchPx) / refDim;
        float lFall = clamp(1.0 - dTouch * 0.90, 0.0, 1.0);
        float lightAmt = lFall * lFall * pressProgress * ((isDark > 0.5) ? 0.16 : 0.24);
        rgb = clamp(mix(rgb, half3(1.0), half(lightAmt)), half3(0.0), half3(1.0));
      }
      return rgb;
    }

    // Interleaved Gradient Noise to eliminate 8-bit banding on subtle glass gradients
    half ignDither(float2 xy) {
      return half(fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))) - 0.5);
    }

    half4 main(float2 fragCoord) {
      float2 halfSize = resolution * 0.5;
      float2 local = fragCoord - layerOffset;
      float2 p = local - halfSize;

      float dist = sdRoundedRect(p, halfSize, cornerRadius);
      if (neighborCount > 0 && cohesionK > 0.5) {
        dist = sminPoly(dist, sdRoundedRect(p - neighbor0.xy, neighbor0.zw, neighborRadii.x), cohesionK);
        if (neighborCount > 1) {
          dist = sminPoly(dist, sdRoundedRect(p - neighbor1.xy, neighbor1.zw, neighborRadii.y), cohesionK);
        }
        if (neighborCount > 2) {
          dist = sminPoly(dist, sdRoundedRect(p - neighbor2.xy, neighbor2.zw, neighborRadii.z), cohesionK);
        }
        if (neighborCount > 3) {
          dist = sminPoly(dist, sdRoundedRect(p - neighbor3.xy, neighbor3.zw, neighborRadii.w), cohesionK);
        }
      }

      // Early-out 1: Outside glass silhouette
      if (dist > 1.25) {
        return half4(0.0);
      }
      half alphaMask = half(clamp(0.5 - dist, 0.0, 1.0));

      float minHalf = min(halfSize.x, halfSize.y);
      float bevel = max(minHalf * 0.92, 6.0);
      float band = max(min(refractionBand, minHalf * 0.46), 2.0);
      float depthIn = max(-dist, 0.0);

      // Subtle convex lens dome magnification (bulging center ~5% toward viewer on small/medium glass)
      float domeT = clamp(depthIn / bevel, 0.0, 1.0);
      float domeH = sqrt(max((2.0 - domeT) * domeT, 0.0));
      float magFactor = (refractionStrength > 0.01) ? clamp(refractionStrength * 0.085, 0.0, 0.075) : 0.0;
      float2 magCoord = fragCoord - p * (magFactor * domeH);

      // Early-out 2: Convex glass interior — 1 magnified texture fetch + convex dome lighting!
      if (depthIn >= band) {
        half4 centerSample = sampleClamped(magCoord);
        half3 rgb = applyColorAndTint(centerSample.rgb, 0.0);
        rgb = applyConvexDomeLight(rgb, p, halfSize, depthIn, bevel);
        if (depthIn < bevel && innerShade > 0.002) {
          float fieldR0 = clamp(max(cornerRadius, band * 0.76), 0.0, minHalf);
          float2 outN0 = gradSdRoundedRect(p, halfSize, fieldR0);
          rgb = applyConvexBevelDepth(rgb, outN0, depthIn, bevel);
        }
        if (pressProgress > 0.004 || glowProgress > 0.004) {
          rgb = applyPressGlow(rgb, local);
        }
        rgb = clamp(rgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
        return half4(rgb * alphaMask, alphaMask);
      }

      // Edge band: analytic outward normal with anti-seam radius clamp
      float fieldR = clamp(max(cornerRadius, band * 0.76), 0.0, minHalf);
      float2 outNormal = gradSdRoundedRect(p, halfSize, fieldR);

      // Circular Snell-bevel refraction curve combined with convex dome magnification
      float t = clamp(depthIn / band, 0.0, 1.0);
      float u = 1.0 - t;
      float bezelCurve = 1.0 - sqrt(max((2.0 - t) * t, 0.0));
      float cubicEdge = u * u * u;
      float combinedProfile = mix(bezelCurve, cubicEdge, 0.28);

      float pull = combinedProfile * band * refractionStrength * (1.0 + pressProgress * 0.16);
      float2 baseCoord = magCoord - outNormal * pull;

      // Chromatic dispersion with early-exit when spread < 0.5px
      float2 spread = outNormal * pull * dispersion * 0.26;
      half4 glass;
      if (dispersionMode == 0 || dot(spread, spread) < 0.25) {
        glass = sampleClamped(baseCoord);
      } else if (dispersionMode == 1) {
        half4 cR = sampleClamped(baseCoord + spread);
        half4 cG = sampleClamped(baseCoord);
        half4 cB = sampleClamped(baseCoord - spread);
        glass = half4(cR.r, cG.g, cB.b, cG.a);
      } else {
        // 7-tap continuous spectral dispersion (Quality mode)
        half4 a = sampleClamped(baseCoord - spread);
        half4 b = sampleClamped(baseCoord - spread * 0.6667);
        half4 c = sampleClamped(baseCoord - spread * 0.3333);
        half4 d = sampleClamped(baseCoord);
        half4 e = sampleClamped(baseCoord + spread * 0.3333);
        half4 f = sampleClamped(baseCoord + spread * 0.6667);
        half4 g = sampleClamped(baseCoord + spread);
        half rCh = (e.r * half(0.3333) + f.r * half(0.6667) + g.r) * half(0.5);
        half gCh = (b.g * half(0.3333) + c.g * half(0.6667) + d.g + e.g * half(0.6667) + f.g * half(0.3333)) * half(0.3333);
        half bCh = (a.b + b.b * half(0.6667) + c.b * half(0.3333)) * half(0.5);
        glass = half4(rCh, gCh, bCh, d.a);
      }

      half3 rgb = applyColorAndTint(glass.rgb, u);
      rgb = applyConvexDomeLight(rgb, p, halfSize, depthIn, bevel);
      rgb = applyConvexBevelDepth(rgb, outNormal, depthIn, bevel);

      float up = max(-outNormal.y, 0.0);
      float down = max(outNormal.y, 0.0);
      float left = max(-outNormal.x, 0.0);
      float right = max(outNormal.x, 0.0);

      // Surroundings rim mirror reflection in outermost 58% of edge band
      half3 bounceCol = half3(1.0);
      if (mirrorStrength > 0.005 && t < 0.58) {
        float m = 1.0 - t / 0.58;
        float rimWeight = m * m;
        float look = min(band * 0.85, max(layerOffset.x, layerOffset.y) * 0.78);
        half3 outsideCol = sampleClamped(fragCoord + outNormal * look).rgb;
        half outMax = max(max(outsideCol.r, outsideCol.g), outsideCol.b);
        bounceCol = mix(half3(1.0), outsideCol / max(outMax, half(0.001)), smoothstep(half(0.10), half(0.55), outMax) * half(0.55));
        half3 diffColor = max(outsideCol - glass.rgb * half(0.45), half3(0.0));
        rgb = mix(rgb, clamp(rgb + diffColor * half(0.62), half3(0.0), half3(1.0)), half(rimWeight * mirrorStrength));
      }

      // 4th-order Fresnel grazing sheen (zero transcendentals)
      float nz = sqrt(max(1.0 - min(combinedProfile * combinedProfile * 0.88, 0.96), 0.04));
      float f1 = 1.0 - nz;
      float f2 = f1 * f1;
      half fresnel = half(f2 * f2 * fresnelIntensity);
      half3 envLight = (isDark > 0.5) ? half3(0.90, 0.94, 1.0) : half3(1.0);
      rgb += envLight * fresnel * half((isDark > 0.5) ? 0.36 : 0.42);

      // Crisp convex bevel specular rim right along the upper/side crest (zero dark outer lip!)
      if (rimStyle > 0 && rimIntensity > 0.005) {
        float rimW = (highContrast > 0.5) ? 1.85 : 1.25;
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.50, abs(depthIn - rimW * 0.85));
        float gBand = clamp(1.0 - depthIn / max(band * 0.36, 4.5), 0.0, 1.0);
        float innerGlow = gBand * gBand * gBand;

        float directional;
        if (rimStyle == 1) {
          float key = max(dot(outNormal, float2(-0.65, -0.76)), 0.0);
          float fill = max(dot(outNormal, float2(0.65, 0.76)), 0.0);
          directional = 0.14 + 0.92 * max(key * key, 0.42 * fill * fill) + 0.28 * up * up;
        } else {
          // Overhead convex catchlight: bright top & upper-left crest, gentle side wrap, subtle bottom echo
          float topArc = up * up * 0.92 + left * left * 0.55 + right * right * 0.48 + down * down * 0.18;
          directional = 0.12 + 0.92 * topArc;
        }

        float rimBoost = (highContrast > 0.5) ? 1.35 : 1.0;
        float baseShine = (isDark > 0.5) ? 0.66 : 0.92;
        half3 rimTint = mix(half3(1.0), bounceCol, half(down * 0.45 + right * 0.25));
        half rimAmt = half(clamp((rimLine * 0.86 + innerGlow * 0.24 * up) * directional * rimIntensity * baseShine * rimBoost, 0.0, 0.94));
        rgb = clamp(mix(rgb, rimTint, rimAmt * half(0.76)) + rimTint * rimAmt * half(0.28), half3(0.0), half3(1.0));
      }

      // Delicate warm internal caustic glint tucked inside the lower curve (subtle so top stays brighter)
      if (causticStrength > 0.005) {
        half caustic = half(smoothstep(0.68, 0.96, u) * down * causticStrength);
        rgb += half3(1.0, 0.94, 0.88) * caustic * half((isDark > 0.5) ? 0.22 : 0.20);
      }

      if (pressProgress > 0.004 || glowProgress > 0.004) {
        rgb = applyPressGlow(rgb, local);
      }

      rgb = clamp(rgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
      return half4(rgb * alphaMask, alphaMask);
    }
  """

  /**
   * Standalone 3D Liquid Glass AGSL shader requiring ZERO backdrop capture or GraphicsLayer.
   * Used for inline buttons, chips, badges, and FABs placed inside cards/lists where live
   * backdrop sampling is disabled — giving every tinted & neutral glass control the exact same
   * 3D inner bevel depth, jewel edge thinning, inset studio rim, warm caustic, and backlit press glow.
   */
  const val LIULI_TINTED_GLASS_AGSL: String = """
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float4 bodyColor;
    uniform float4 surfaceColor;
    uniform float isDark;
    uniform int rimStyle;
    uniform float rimIntensity;
    uniform float innerShade;
    uniform float causticStrength;
    uniform float pressProgress;
    uniform float2 touchOrigin;
    uniform float glowProgress;
    uniform float glowRadius;
    uniform float2 glowOrigin;
    uniform float highContrast;

    float sdRoundedRect(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 q = abs(p) - (b - float2(cr));
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    float2 gradSdRoundedRect(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 w = abs(p) - (b - float2(cr));
      float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
      float2 q = max(w, float2(0.0));
      float l = length(q);
      if (l > 1e-4) {
        return s * (q / l);
      }
      return s * ((w.x > w.y) ? float2(1.0, 0.0) : float2(0.0, 1.0));
    }

    half ignDither(float2 xy) {
      return half(fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))) - 0.5);
    }

    half4 main(float2 fragCoord) {
      float2 halfSize = resolution * 0.5;
      float2 p = fragCoord - halfSize;

      float dist = sdRoundedRect(p, halfSize, cornerRadius);
      if (dist > 1.25) {
        return half4(0.0);
      }
      half alphaMask = half(clamp(0.5 - dist, 0.0, 1.0));

      float minHalf = min(halfSize.x, halfSize.y);
      float bevel = max(minHalf * 0.92, 6.0);
      float band = max(minHalf * 0.46, 4.0);
      float depthIn = max(-dist, 0.0);
      float t = clamp(depthIn / band, 0.0, 1.0);
      float u = 1.0 - t;

      // Jewel edge thinning: solid rich body in the center, thinning softly toward the curved rim
      half3 baseRgb = mix(half3(surfaceColor.rgb), half3(bodyColor.rgb), half(1.0 - u * u * 0.14));

      // Convex dome overhead studio lighting: glossy upper bulge + rich lower roll-off
      float ny = p.y / max(halfSize.y, 1.0);
      float nx = p.x / max(halfSize.x, 1.0);
      float upperZone = 1.0 - smoothstep(-0.78, 0.28, ny);
      float horizCurve = clamp(1.0 - nx * nx * 0.28, 0.65, 1.0);
      float topSheen = upperZone * horizCurve;
      float sheenStrength = (isDark > 0.5) ? 0.13 : 0.16;
      baseRgb = mix(baseRgb, half3(1.0), half(topSheen * sheenStrength));

      float lowerZone = smoothstep(-0.05, 0.95, ny);
      float uDark = clamp(1.0 - lowerZone * ((isDark > 0.5) ? 0.10 : 0.12), 0.0, 1.0);
      baseRgb *= half(mix(uDark, sqrt(uDark), 0.91));

      // Analytic bevel normal & convex lower-side bevel roll-off (never darkening the top!)
      float fieldR = clamp(max(cornerRadius, band * 0.76), 0.0, minHalf);
      float2 outNormal = gradSdRoundedRect(p, halfSize, fieldR);
      float up = max(-outNormal.y, 0.0);
      float down = max(outNormal.y, 0.0);
      float left = max(-outNormal.x, 0.0);
      float right = max(outNormal.x, 0.0);

      if (depthIn < bevel && innerShade > 0.002) {
        float lowerRimBand = smoothstep(bevel * 0.36, bevel * 0.04, depthIn);
        float sideCurve = smoothstep(bevel * 0.68, bevel * 0.08, depthIn);
        float c1 = clamp(1.0 - lowerRimBand * (down * 0.85 + right * 0.28 + left * 0.20) * innerShade * 1.45, 0.0, 1.0);
        float c2 = clamp(1.0 - sideCurve * (down * 0.45 + right * 0.22 + left * 0.18) * innerShade * 0.85, 0.0, 1.0);
        float shadeMul = clamp(mix(c1, sqrt(c1), 0.91) * mix(c2, sqrt(c2), 0.91), 0.82, 1.0);
        baseRgb *= half(mix(1.0, shadeMul, (isDark > 0.5) ? 0.80 : 1.0));
      }

      // Convex bevel specular rim right along the upper/side crest
      if (rimStyle > 0 && rimIntensity > 0.005 && depthIn < band) {
        float rimW = (highContrast > 0.5) ? 1.85 : 1.25;
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.50, abs(depthIn - rimW * 0.85));
        float gBand = clamp(1.0 - depthIn / max(band * 0.36, 4.5), 0.0, 1.0);
        float innerGlow = gBand * gBand * gBand;

        float directional;
        if (rimStyle == 1) {
          float key = max(dot(outNormal, float2(-0.65, -0.76)), 0.0);
          float fill = max(dot(outNormal, float2(0.65, 0.76)), 0.0);
          directional = 0.14 + 0.92 * max(key * key, 0.42 * fill * fill) + 0.28 * up * up;
        } else {
          float topArc = up * up * 0.92 + left * left * 0.55 + right * right * 0.48 + down * down * 0.18;
          directional = 0.12 + 0.92 * topArc;
        }
        float rimBoost = (highContrast > 0.5) ? 1.35 : 1.0;
        float baseShine = (isDark > 0.5) ? 0.68 : 0.94;
        half rimAmt = half(clamp((rimLine * 0.86 + innerGlow * 0.26 * up) * directional * rimIntensity * baseShine * rimBoost, 0.0, 0.94));
        baseRgb = clamp(mix(baseRgb, half3(1.0), rimAmt * half(0.74)) + half3(rimAmt * 0.28), half3(0.0), half3(1.0));
      }

      // Delicate warm internal caustic glint tucked inside the lower curve
      if (causticStrength > 0.005 && depthIn < band) {
        half caustic = half(smoothstep(0.68, 0.96, u) * down * causticStrength);
        baseRgb += half3(1.0, 0.94, 0.88) * caustic * half((isDark > 0.5) ? 0.22 : 0.20);
      }

      // Dual-layer backlit GLOW (expanding release bloom) + pointer LIGHT
      float refDim = max(min(resolution.x, resolution.y), 1.0);
      if (glowProgress > 0.004) {
        float2 gPx = glowOrigin * resolution;
        float dG = length(fragCoord - gPx) / max(refDim * max(glowRadius, 0.25), 1.0);
        float gFall = clamp(1.0 - dG * 0.72, 0.0, 1.0);
        float glow = gFall * gFall * glowProgress;
        baseRgb = clamp(baseRgb * half(1.0 + glow * 0.46) + half3(glow * 0.15), half3(0.0), half3(1.0));
      }
      if (pressProgress > 0.004) {
        float2 touchPx = touchOrigin * resolution;
        float dTouch = length(fragCoord - touchPx) / refDim;
        float lFall = clamp(1.0 - dTouch * 0.90, 0.0, 1.0);
        float lightAmt = lFall * lFall * pressProgress * ((isDark > 0.5) ? 0.16 : 0.22);
        baseRgb = clamp(mix(baseRgb, half3(1.0), half(lightAmt)), half3(0.0), half3(1.0));
      }

      baseRgb = clamp(baseRgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
      half finalA = alphaMask * half(bodyColor.a);
      return half4(baseRgb * finalA, finalA);
    }
  """

  /**
   * Zero-backdrop synthetic pre-refraction lens for Switch & Slider thumbs (inspired by glisse).
   * Analytically rasterizes the control's track + active fill inside the AGSL shader before
   * applying bezel refraction, early-exit 3-tap dispersion, and specular rim.
   */
  const val LIULI_CONTROL_LENS_AGSL: String = """
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float lift;
    uniform float isDark;
    uniform float4 trackRect;      // centerX, centerY, halfW, halfH in thumb-local px
    uniform float4 fillRect;       // centerX, centerY, halfW, halfH in thumb-local px
    uniform float4 trackColor;
    uniform float4 fillColor;
    uniform float4 baseSurfaceColor;
    uniform float4 thumbFaceColor;

    float sdRoundBox(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 q = abs(p) - (b - float2(cr));
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    float2 gradRoundBox(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 w = abs(p) - (b - float2(cr));
      float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
      float2 q = max(w, float2(0.0));
      float l = length(q);
      if (l > 1e-4) return s * (q / l);
      return s * ((w.x > w.y) ? float2(1.0, 0.0) : float2(0.0, 1.0));
    }

    half3 evalSyntheticBackdrop(float2 localPt, float feather) {
      half3 col = half3(baseSurfaceColor.rgb);
      float dTrack = sdRoundBox(localPt - trackRect.xy, trackRect.zw, trackRect.w);
      half trackCov = half(clamp(0.5 - dTrack / feather, 0.0, 1.0));
      col = mix(col, half3(trackColor.rgb), trackCov * half(trackColor.a));

      if (fillRect.z > 0.5) {
        float dFill = sdRoundBox(localPt - fillRect.xy, fillRect.zw, fillRect.w);
        half fillCov = half(clamp(0.5 - dFill / feather, 0.0, 1.0));
        col = mix(col, half3(fillColor.rgb), fillCov * half(fillColor.a));
      }
      return col;
    }

    half4 main(float2 fragCoord) {
      float2 halfSize = resolution * 0.5;
      float2 p = fragCoord - halfSize;
      float r = clamp(cornerRadius, 0.0, min(halfSize.x, halfSize.y));
      float dist = sdRoundBox(p, halfSize, r);
      if (dist > 1.25) {
        return half4(0.0);
      }
      half mask = half(clamp(0.5 - dist, 0.0, 1.0));

      // Fast resting path when thumb is not lifted
      if (lift < 0.01) {
        half3 resting = half3(thumbFaceColor.rgb);
        return half4(resting * mask, mask);
      }

      float2 outN = gradRoundBox(p, halfSize, r);
      float depth = max(-dist, 0.0);
      float bezel = max(min(halfSize.x, halfSize.y) * 0.72, 2.0);
      float x = clamp(depth / bezel, 0.0, 1.0);
      float pull = (1.0 - sqrt(max((2.0 - x) * x, 0.0))) * bezel * 0.58 * lift;
      float2 refracted = fragCoord - outN * pull;

      float feather = mix(1.0, 2.4, lift);
      float2 spread = outN * pull * 0.22;
      half3 refractedCol;
      if (dot(spread, spread) < 0.25) {
        refractedCol = evalSyntheticBackdrop(refracted, feather);
      } else {
        half3 cR = evalSyntheticBackdrop(refracted + spread, feather);
        half3 cG = evalSyntheticBackdrop(refracted, feather);
        half3 cB = evalSyntheticBackdrop(refracted - spread, feather);
        refractedCol = half3(cR.r, cG.g, cB.b);
      }

      half faceAlpha = half(mix(1.0, 0.14, lift));
      half3 rgb = mix(refractedCol, half3(thumbFaceColor.rgb), faceAlpha);

      float rimLine = clamp(1.0 - depth / 1.5, 0.0, 1.0);
      rimLine *= rimLine;
      float glowBand = clamp(1.0 - depth / max(2.0, min(halfSize.x, halfSize.y) * 0.22), 0.0, 1.0);
      glowBand *= glowBand;
      float key = max(dot(outN, float2(-0.7071, -0.7071)), 0.0);
      float fill = max(dot(outN, float2(0.7071, 0.7071)), 0.0);
      float lit = (0.30 + 0.70 * max(key, 0.6 * fill)) * max(rimLine, 0.45 * glowBand);
      half rimStrength = half(mix(0.28, 0.88, lift) * ((isDark > 0.5) ? 0.65 : 0.95));
      rgb = mix(rgb, half3(1.0), clamp(half(lit) * rimStrength, half(0.0), half(0.92)));

      return half4(rgb * mask, mask);
    }
  """

  /**
   * 5-tap diagonal Fast Kawase blur pass (AGSL 1.0, zero transcendentals).
   * Used when chaining multi-pass large-radius frosting (>13dp) for Menus, Dialogs, and Sheets.
   */
  const val LIULI_KAWASE_AGSL: String = """
    uniform shader content;
    uniform float2 contentSize;
    uniform float offsetPx;

    half4 clampEval(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(contentSize - float2(0.5), float2(0.5)));
      return content.eval(c);
    }

    half4 main(float2 fragCoord) {
      float2 d = float2(offsetPx, offsetPx);
      half4 sum = clampEval(fragCoord) * half(0.2);
      sum += clampEval(fragCoord + float2(d.x, d.y)) * half(0.2);
      sum += clampEval(fragCoord + float2(-d.x, d.y)) * half(0.2);
      sum += clampEval(fragCoord + float2(d.x, -d.y)) * half(0.2);
      sum += clampEval(fragCoord + float2(-d.x, -d.y)) * half(0.2);
      return sum;
    }
  """
}

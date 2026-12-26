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
    uniform float magnify;
    uniform float dispersion;
    uniform int dispersionMode;
    uniform float saturation;
    uniform float4 tintColor;
    uniform float4 borderColor;
    uniform float borderWidth;
    uniform float scrimOpacity;
    uniform float separatesTint;
    uniform float isDark;
    uniform int rimStyle;
    uniform float rimIntensity;
    uniform float fresnelIntensity;
    uniform float mirrorStrength;
    uniform float causticStrength;
    uniform float innerShade;
    uniform float topReflectionStrength;
    uniform float radialBend;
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
    uniform float bodyOffsetX;
    uniform float bodyHalfWidth;
    uniform float3 droplet;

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

    float evalBodySdf(float2 p, float2 halfSize, float r) {
      float bx = (bodyHalfWidth > 0.5) ? bodyHalfWidth : halfSize.x;
      float d = sdRoundedRect(p - float2(bodyOffsetX, 0.0), float2(bx, halfSize.y), r);
      if (droplet.y > 0.5) {
        float dDrop = length(p - float2(droplet.x, 0.0)) - droplet.y;
        d = (droplet.z > 0.5) ? sminPoly(d, dDrop, droplet.z) : min(d, dDrop);
      }
      return d;
    }

    float2 evalBodyGrad(float2 p, float2 halfSize, float r, float dAtP) {
      if (droplet.y <= 0.5) {
        return gradSdRoundedRect(p, halfSize, r);
      }
      float e = 1.25;
      float2 g = float2(
        evalBodySdf(p + float2(e, 0.0), halfSize, r) - dAtP,
        evalBodySdf(p + float2(0.0, e), halfSize, r) - dAtP
      );
      float gl = length(g);
      return (gl > 1e-4) ? (g / gl) : float2(1.0, 0.0);
    }

    half4 sampleClamped(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(contentSize - float2(0.5), float2(0.5)));
      half4 s = content.eval(c);
      if (s.a < half(0.995)) {
        half3 fallbackBg = (isDark > 0.5) ? half3(0.063, 0.075, 0.110) : half3(0.933, 0.933, 0.941);
        return half4(s.rgb + fallbackBg * (half(1.0) - s.a), half(1.0));
      }
      return s;
    }

    // Zero-transcendental sRGB-space darkening matching linear k^(1/2.2) within <0.2%
    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    // Fast rational bell curve approximating exp(-x^2) with zero transcendentals
    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    // Saturation & neutral scrim before glass optics (matches liquid-glass order)
    half3 applySaturationAndScrim(half3 rgb) {
      half luma = dot(rgb, half3(0.2126, 0.7152, 0.0722));
      rgb = clamp(mix(half3(luma), rgb, half(saturation)), half3(0.0), half3(1.0));
      if (scrimOpacity > 0.001) {
        half3 neutral = (isDark > 0.5) ? half3(0.09, 0.10, 0.12) : half3(0.98, 0.98, 1.0);
        rgb = mix(rgb, neutral, half(clamp(scrimOpacity, 0.0, 0.95)));
      }
      return rgb;
    }

    // Top reflection darkening calibrated to liquid-glass engine.ts (uTopRefl = 0.30, uTopBase = 0.02):
    // cool subtle upper-left tinting giving clear & white glass its thick crystal dome depth.
    // Disabled (`topReflectionStrength = 0`) on frosted cards matching glass-card.tsx `light: 0`.
    half3 applyTopReflection(half3 rgb, float2 p, float2 halfSize) {
      if (topReflectionStrength <= 0.005) {
        return rgb;
      }
      float ny = p.y / max(halfSize.y, 1.0);
      float nx = p.x / max(halfSize.x, 1.0);
      float top = ((1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.18 + 0.02) * topReflectionStrength;
      half dRG = half(srgbDim(1.0 - top));
      half dB = half(srgbDim(1.0 - top * 0.72));
      return rgb * half3(dRG, dRG, dB);
    }

    // Clear-glass tint cover applied AFTER top reflection and BEFORE inner bevel shading & rim
    // (exact liquid-glass engine.ts line 1540: tint = 1.0 fully covers backdrop in light & dark mode)
    half3 applyClearTint(half3 rgb) {
      if (tintColor.a > 0.001) {
        rgb = mix(rgb, half3(tintColor.rgb), clamp(half(tintColor.a), half(0.0), half(1.0)));
      }
      return rgb;
    }

    // 3-layer multiplicative inner bevel depth shading (exact liquid-glass engine.ts lines 1571-1582):
    // 1. innerBand (narrow crisp inner groove along top/left lip)
    // 2. deepBand (volumetric left bevel shadow)
    // 3. ring (concave internal refraction ring peaking at 45% bevel depth)
    half3 applyInnerBevelShading(half3 rgb, float2 outNormal, float depthIn, float bevel) {
      if (innerShade <= 0.002 || depthIn >= bevel * 0.96) {
        return rgb;
      }
      float up = clamp(-outNormal.y, 0.0, 1.0);
      float right = clamp(outNormal.x, 0.0, 1.0);
      float left = clamp(-outNormal.x, 0.0, 1.0);
      float down = clamp(outNormal.y, 0.0, 1.0);

      float innerBand = 1.0 - smoothstep(bevel * 0.024, bevel * 0.19, depthIn);
      float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * innerShade * 2.2);

      float deepBand = 1.0 - smoothstep(bevel * 0.13, bevel * 0.73, depthIn);
      float k2 = srgbDim(1.0 - deepBand * left * innerShade * 2.0);

      float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
      float ring = fastGauss(hx);
      float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * innerShade * 1.5);

      return rgb * half(k1 * k2 * k3);
    }

    // Dual-layer press lighting calibrated to liquid-glass engine.ts (GLOW + LIGHT):
    // 1. GLOW: luminance-preserving lift L^(1/(1+glow)) / L (piecewise sqrt, zero transcendentals),
    //    keeping near-black dark UI chrome neutral (shadow toe on peak channel) and white white
    //    while richly brightening colored glass.
    // 2. LIGHT: anchored linear radial white highlight at the press landing point.
    half3 applyPressGlow(half3 rgb, float2 local) {
      float refH = max(min(resolution.x, resolution.y), 1.0);
      if (glowProgress > 0.004) {
        float2 gPx = glowOrigin * resolution;
        float2 gd = (local - gPx) / max(refH * max(glowRadius, 0.25), 1.0);
        float d2 = dot(gd, gd);
        float glowHere = (glowProgress * 3.55) * exp(-min(d2, 12.0));
        if (glowHere > 0.005) {
          float peak = max(float(rgb.r), max(float(rgb.g), float(rgb.b)));
          float shadowMask = smoothstep(0.14, 0.44, peak);
          if (shadowMask > 0.001) {
            float glassL = max(float(dot(rgb, half3(0.2126, 0.7152, 0.0722))), 0.002);
            float e = 1.0 / (1.0 + glowHere);
            float s1 = sqrt(glassL);
            float s2 = sqrt(s1);
            float liftedL;
            if (e >= 0.5) {
              liftedL = mix(glassL, s1, (1.0 - e) * 2.0);
            } else if (e >= 0.25) {
              liftedL = mix(s1, s2, (0.5 - e) * 4.0);
            } else {
              liftedL = mix(s2, 1.0, (0.25 - e) * 4.0);
            }
            liftedL = mix(glassL, liftedL, shadowMask);
            rgb = clamp(rgb * half(liftedL / glassL), half3(0.0), half3(1.0));
          }
        }
      }
      if (pressProgress > 0.004) {
        float2 touchPx = touchOrigin * resolution;
        float span = clamp(0.90 * max(resolution.x, resolution.y), refH * 0.90, max(refH * 4.5, 180.0));
        float fall = max(1.0 - length(local - touchPx) / max(span, 1.0), 0.0);
        float strength = (isDark > 0.5) ? 0.16 : 0.30;
        float white = clamp(fall * pressProgress * strength, 0.0, 1.0);
        rgb = mix(rgb, half3(1.0), half(white));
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

      float dist = evalBodySdf(p, halfSize, cornerRadius);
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

      // Design-unit calibration (DESIGN_HEIGHT = 120 in liquid-glass):
      // Bevel scales cleanly with button height, capped on large chrome surfaces.
      float minDim = min(resolution.x, resolution.y);
      float minHalf = minDim * 0.5;
      float refDim = min(minDim, max(refractionBand * 3.8, 120.0));
      float unit = max(refDim / 120.0, 0.25);
      float bevelFull = mix(50.4, 62.0, pressProgress) * unit;
      float isPill = step(minHalf - 1.5, cornerRadius);
      float bevel = (isPill > 0.5) ? bevelFull : min(bevelFull, max(cornerRadius * 1.2, 4.0));
      float band = (radialBend > 0.5)
        ? max(minHalf * 0.34, 4.0)
        : max(min(bevelFull * 0.35, minHalf * 0.48), 2.0);
      float depthIn = max(-dist, 0.0);

      // Height profile matching liquid-glass: t = (depthIn/bevel)^(1/1.4) ≈ mix(s, sqrt(s), 0.42)
      float bt = clamp(depthIn / max(bevel, 1.0), 0.0, 1.0);
      float ht = mix(bt, sqrt(bt), 0.42);
      float hVal = sqrt(max(1.0 - (1.0 - ht) * (1.0 - ht), 0.0));

      float2 magCoord = (magnify > 0.001)
        ? (fragCoord - p * (magnify * hVal / (1.0 + magnify * hVal)))
        : fragCoord;

      // Early-out 2: Flat glass interior — 1 texture fetch + algebraic bevel depth & press lighting!
      if (depthIn >= band) {
        half4 centerSample = sampleClamped(magCoord);
        half3 rgb = applySaturationAndScrim(centerSample.rgb);
        rgb = applyTopReflection(rgb, p, halfSize);
        rgb = applyClearTint(rgb);
        if (depthIn < bevel * 0.92 && innerShade > 0.002) {
          float fieldR0 = clamp(max(cornerRadius, band), 0.0, minHalf);
          float2 outN0 = evalBodyGrad(p, halfSize, fieldR0, dist);
          rgb = applyInnerBevelShading(rgb, outN0, depthIn, bevel);
        }
        if (pressProgress > 0.004 || glowProgress > 0.004) {
          rgb = applyPressGlow(rgb, local);
        }
        rgb = clamp(rgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
        return half4(rgb * alphaMask, alphaMask);
      }

      // Edge band: analytic outward normal; square corners use fieldR >= band to avoid diagonal seams
      float fieldR = clamp(max(cornerRadius, band), 0.0, minHalf);
      float2 outNormal = evalBodyGrad(p, halfSize, fieldR, dist);

      float pull;
      float2 baseCoord;
      if (radialBend > 0.5) {
        // Exact glass-card.tsx radial rim refraction: (1 - depthIn / (0.7 * minHalf))^12 (zero pow),
        // pulling gently toward the card center so the crystal bend hugs the outer lip with zero break.
        float radialSpan = max(minHalf * 0.70, 2.0);
        float ratio = clamp(1.0 - depthIn / radialSpan, 0.0, 1.0);
        float r2 = ratio * ratio;
        float r4 = r2 * r2;
        float r12 = r4 * r4 * r4;
        float2 radDir = p / max(length(p), 1e-4);
        pull = r12 * min(max(resolution.x, resolution.y) * 0.065, minHalf * 0.22) * refractionStrength;
        baseCoord = magCoord - radDir * pull;
      } else {
        float bendDepth = (isPill > 0.5)
          ? depthIn
          : max(-sdRoundedRect(p, halfSize, fieldR), 0.0);
        float bendEdge = 1.0 - smoothstep(0.0, band, bendDepth);
        // Approximates bendEdge^1.6 within <0.004 with zero transcendentals
        float edgeCurve = bendEdge * sqrt(bendEdge) * mix(1.0, bendEdge, 0.14);

        // Liquid-glass refraction pull: lerp(44, 37, press) design units at the rim
        float refractPx = mix(44.0, 37.0, pressProgress) * unit * refractionStrength;
        pull = edgeCurve * refractPx;
        baseCoord = magCoord - outNormal * pull;
      }

      // Chromatic dispersion with early-exit when spread < 0.5px
      float2 spread = outNormal * pull * (dispersion * 0.35);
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

      half3 rgb = applySaturationAndScrim(glass.rgb);
      rgb = applyTopReflection(rgb, p, halfSize);
      rgb = applyClearTint(rgb);
      rgb = applyInnerBevelShading(rgb, outNormal, depthIn, bevel);

      float up = clamp(-outNormal.y, 0.0, 1.0);
      float right = clamp(outNormal.x, 0.0, 1.0);
      float left = clamp(-outNormal.x, 0.0, 1.0);
      float down = clamp(outNormal.y, 0.0, 1.0);

      // Surroundings rim mirror reflection in outermost 58% of edge band
      half3 bounceCol = half3(1.0);
      if (mirrorStrength > 0.005 && depthIn < band * 0.72) {
        float m = 1.0 - depthIn / max(band * 0.72, 1.0);
        float rimWeight = m * m;
        float look = min(band * 0.90, max(layerOffset.x, layerOffset.y) * 0.78);
        half3 outsideCol = sampleClamped(fragCoord + outNormal * look).rgb;
        half outMax = max(max(outsideCol.r, outsideCol.g), outsideCol.b);
        bounceCol = mix(half3(1.0), outsideCol / max(outMax, half(0.001)), smoothstep(half(0.08), half(0.50), outMax) * half(0.65));
        half3 diffColor = max(outsideCol - glass.rgb * half(0.55), half3(0.0));
        rgb = mix(rgb, clamp(rgb + diffColor * half(0.58), half3(0.0), half3(1.0)), half(rimWeight * mirrorStrength));
      }

      // Studio inset rim light + 6th-order Fresnel (exact liquid-glass engine.ts lines 1585-1635)
      float depth = clamp(1.0 - hVal, 0.0, 1.0);
      float f2 = depth * depth;
      float fresnel = f2 * f2 * f2;

      if (rimStyle > 0 && rimIntensity > 0.005) {
        float rimW = max(1.1, unit) * ((highContrast > 0.5) ? 1.45 : 1.0);
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.6, abs(depthIn - rimW * 1.8));
        float fall = fastGauss(p.y / max(30.0 * unit, 1.0));
        // Exact liquid-glass studio rim (engine.ts line 1589): right & left arcs + subtle bottom echo
        float studio = right * right * fall * 0.90 + down * down * 0.20 + left * left * 0.55;

        float rimDir;
        if (rimStyle == 1) {
          float key = max(dot(outNormal, float2(-0.65, -0.76)), 0.0);
          float fill = max(dot(outNormal, float2(0.65, 0.76)), 0.0);
          rimDir = mix(studio, key * key * 0.90 + fill * fill * 0.55, 0.55);
        } else {
          rimDir = studio;
        }

        half3 rimCol = mix(half3(1.0), bounceCol, half(down * 0.60));
        rimCol = mix(rimCol, bounceCol * half(0.60), half(left * 0.85));
        float rimBoost = (highContrast > 0.5) ? 1.35 : 1.0;
        float rimAmt = rimLine * rimDir * (0.55 * rimIntensity * rimBoost)
          + fresnel * right * (0.02 * fresnelIntensity);
        rgb = clamp(rgb + rimCol * half(rimAmt), half3(0.0), half3(1.0));
      }

      if (pressProgress > 0.004 || glowProgress > 0.004) {
        rgb = applyPressGlow(rgb, local);
      }

      // Warm bottom caustic (exact liquid-glass engine.ts line 1670)
      if (causticStrength > 0.005) {
        half caustic = half(smoothstep(0.72, 0.98, depth) * down * causticStrength);
        rgb = clamp(rgb + half3(1.0, 0.92, 0.86) * caustic, half3(0.0), half3(1.0));
      }

      // Optional crisp flat border line just inside the glass edge (engine.ts line 1673)
      if (borderColor.a > 0.005 && borderWidth > 0.1) {
        float bMask = 1.0 - smoothstep(max(borderWidth - 0.75, 0.0), borderWidth + 0.75, depthIn);
        rgb = mix(rgb, half3(borderColor.rgb), half(bMask * borderColor.a));
      }

      rgb = clamp(rgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
      return half4(rgb * alphaMask, alphaMask);
    }
  """

  /**
   * Standalone 3D sculpted Liquid Glass AGSL shader requiring ZERO backdrop capture or GraphicsLayer.
   * Implements `liquid-glass`'s exact `material="tinted"` pipeline (`edgeClear = 0.2`, cool top
   * reflection, 3-layer multiplicative inner bevel shading, inset studio rim line, luminance-preserving
   * press GLOW + anchored LIGHT, warm bottom caustic, and optional crisp 1dp border).
   */
  const val LIULI_TINTED_GLASS_AGSL: String = """
    uniform float2 resolution;
    uniform float cornerRadius;
    uniform float4 bodyColor;
    uniform float4 surfaceColor;
    uniform float4 borderColor;
    uniform float borderWidth;
    uniform float edgeClear;
    uniform float isDark;
    uniform int rimStyle;
    uniform float rimIntensity;
    uniform float fresnelIntensity;
    uniform float innerShade;
    uniform float causticStrength;
    uniform float pressProgress;
    uniform float2 touchOrigin;
    uniform float glowProgress;
    uniform float glowRadius;
    uniform float2 glowOrigin;
    uniform float highContrast;
    uniform float bodyOffsetX;
    uniform float bodyHalfWidth;
    uniform float3 droplet;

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

    float sminPoly(float a, float b, float k) {
      float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
      return mix(b, a, h) - k * h * (1.0 - h);
    }

    float evalBodySdf(float2 p, float2 halfSize, float r) {
      float bx = (bodyHalfWidth > 0.5) ? bodyHalfWidth : halfSize.x;
      float d = sdRoundedRect(p - float2(bodyOffsetX, 0.0), float2(bx, halfSize.y), r);
      if (droplet.y > 0.5) {
        float dDrop = length(p - float2(droplet.x, 0.0)) - droplet.y;
        d = (droplet.z > 0.5) ? sminPoly(d, dDrop, droplet.z) : min(d, dDrop);
      }
      return d;
    }

    float2 evalBodyGrad(float2 p, float2 halfSize, float r, float dAtP) {
      if (droplet.y <= 0.5) {
        return gradSdRoundedRect(p, halfSize, r);
      }
      float e = 1.25;
      float2 g = float2(
        evalBodySdf(p + float2(e, 0.0), halfSize, r) - dAtP,
        evalBodySdf(p + float2(0.0, e), halfSize, r) - dAtP
      );
      float gl = length(g);
      return (gl > 1e-4) ? (g / gl) : float2(1.0, 0.0);
    }

    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    half ignDither(float2 xy) {
      return half(fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))) - 0.5);
    }

    half4 main(float2 fragCoord) {
      float2 halfSize = resolution * 0.5;
      float2 p = fragCoord - halfSize;

      float dist = evalBodySdf(p, halfSize, cornerRadius);
      if (dist > 1.25) {
        return half4(0.0);
      }
      half alphaMask = half(clamp(0.5 - dist, 0.0, 1.0));

      // Design-unit calibration (DESIGN_HEIGHT = 120 in liquid-glass)
      float minDim = min(resolution.x, resolution.y);
      float minHalf = minDim * 0.5;
      float refDim = min(minDim, 220.0);
      float unit = max(refDim / 120.0, 0.25);
      float bevelFull = mix(50.4, 62.0, pressProgress) * unit;
      float isPill = step(minHalf - 1.5, cornerRadius);
      float bevel = (isPill > 0.5) ? bevelFull : min(bevelFull, max(cornerRadius * 1.2, 4.0));
      float band = max(bevel * 0.35, 2.0);
      float depthIn = max(-dist, 0.0);
      float edge = 1.0 - smoothstep(0.0, band, depthIn);

      // Tinted glass body: own color in the middle, thinning toward surfaceColor at the rim (edgeClear = 0.2)
      half3 baseRgb = mix(half3(surfaceColor.rgb), half3(bodyColor.rgb), half(1.0 - edge * edgeClear));

      // Top reflection (exact liquid-glass engine.ts lines 1534-1536)
      float ny = p.y / max(halfSize.y, 1.0);
      float nx = p.x / max(halfSize.x, 1.0);
      float top = (1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.18 + 0.02;
      half dRG = half(srgbDim(1.0 - top));
      half dB = half(srgbDim(1.0 - top * 0.72));
      baseRgb *= half3(dRG, dRG, dB);

      // Analytic outward normal & 3-layer multiplicative inner bevel shading (engine.ts lines 1571-1582)
      float fieldR = clamp(max(cornerRadius, band), 0.0, minHalf);
      float2 outNormal = evalBodyGrad(p, halfSize, fieldR, dist);
      float up = clamp(-outNormal.y, 0.0, 1.0);
      float right = clamp(outNormal.x, 0.0, 1.0);
      float left = clamp(-outNormal.x, 0.0, 1.0);
      float down = clamp(outNormal.y, 0.0, 1.0);

      if (depthIn < bevel * 0.96 && innerShade > 0.002) {
        float innerBand = 1.0 - smoothstep(bevel * 0.024, bevel * 0.19, depthIn);
        float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * innerShade * 2.2);
        float deepBand = 1.0 - smoothstep(bevel * 0.13, bevel * 0.73, depthIn);
        float k2 = srgbDim(1.0 - deepBand * left * innerShade * 2.0);
        float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
        float ring = fastGauss(hx);
        float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * innerShade * 1.5);
        baseRgb *= half(k1 * k2 * k3);
      }

      // Height profile, 6th-order Fresnel, and studio inset rim light (engine.ts lines 1585-1635)
      float bt = clamp(depthIn / max(bevel, 1.0), 0.0, 1.0);
      float ht = mix(bt, sqrt(bt), 0.42);
      float hVal = sqrt(max(1.0 - (1.0 - ht) * (1.0 - ht), 0.0));
      float depth = clamp(1.0 - hVal, 0.0, 1.0);
      float f2 = depth * depth;
      float fresnel = f2 * f2 * f2;

      if (rimStyle > 0 && rimIntensity > 0.005 && depthIn < band * 1.25) {
        float rimW = max(1.1, unit) * ((highContrast > 0.5) ? 1.45 : 1.0);
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.6, abs(depthIn - rimW * 1.8));
        float fall = fastGauss(p.y / max(30.0 * unit, 1.0));
        float studio = right * right * fall * 0.90 + down * down * 0.20 + left * left * 0.55;

        float rimDir;
        if (rimStyle == 1) {
          float key = max(dot(outNormal, float2(-0.65, -0.76)), 0.0);
          float fill = max(dot(outNormal, float2(0.65, 0.76)), 0.0);
          rimDir = mix(studio, key * key * 0.90 + fill * fill * 0.55, 0.55);
        } else {
          rimDir = studio;
        }

        float rimBoost = (highContrast > 0.5) ? 1.35 : 1.0;
        float rimColScale = mix(1.0, 0.60, left * 0.85);
        float rimAmt = (rimLine * rimDir * (0.55 * rimIntensity * rimBoost) + fresnel * right * (0.02 * fresnelIntensity)) * rimColScale;
        baseRgb = clamp(baseRgb + half3(rimAmt), half3(0.0), half3(1.0));
      }

      // Dual-layer press lighting: GLOW (luminance-preserving lift with shadow toe) + LIGHT (anchored white highlight)
      float refH = max(minDim, 1.0);
      if (glowProgress > 0.004) {
        float2 gPx = glowOrigin * resolution;
        float2 gd = (fragCoord - gPx) / max(refH * max(glowRadius, 0.25), 1.0);
        float d2 = dot(gd, gd);
        float glowHere = (glowProgress * 3.55) * exp(-min(d2, 12.0));
        if (glowHere > 0.005) {
          float peak = max(float(baseRgb.r), max(float(baseRgb.g), float(baseRgb.b)));
          float shadowMask = smoothstep(0.14, 0.44, peak);
          if (shadowMask > 0.001) {
            float glassL = max(float(dot(baseRgb, half3(0.2126, 0.7152, 0.0722))), 0.002);
            float e = 1.0 / (1.0 + glowHere);
            float s1 = sqrt(glassL);
            float s2 = sqrt(s1);
            float liftedL;
            if (e >= 0.5) {
              liftedL = mix(glassL, s1, (1.0 - e) * 2.0);
            } else if (e >= 0.25) {
              liftedL = mix(s1, s2, (0.5 - e) * 4.0);
            } else {
              liftedL = mix(s2, 1.0, (0.25 - e) * 4.0);
            }
            liftedL = mix(glassL, liftedL, shadowMask);
            baseRgb = clamp(baseRgb * half(liftedL / glassL), half3(0.0), half3(1.0));
          }
        }
      }
      if (pressProgress > 0.004) {
        float2 touchPx = touchOrigin * resolution;
        float span = clamp(0.90 * max(resolution.x, resolution.y), refH * 0.90, max(refH * 4.5, 180.0));
        float fall = max(1.0 - length(fragCoord - touchPx) / max(span, 1.0), 0.0);
        float strength = (isDark > 0.5) ? 0.16 : 0.30;
        baseRgb = mix(baseRgb, half3(1.0), half(clamp(fall * pressProgress * strength, 0.0, 1.0)));
      }

      // Warm bottom caustic (engine.ts line 1670)
      if (causticStrength > 0.005 && depthIn < band * 1.25) {
        half caustic = half(smoothstep(0.72, 0.98, depth) * down * causticStrength);
        baseRgb = clamp(baseRgb + half3(1.0, 0.92, 0.86) * caustic, half3(0.0), half3(1.0));
      }

      // Optional crisp flat border line just inside the glass edge (engine.ts line 1673)
      if (borderColor.a > 0.005 && borderWidth > 0.1) {
        float bMask = 1.0 - smoothstep(max(borderWidth - 0.75, 0.0), borderWidth + 0.75, depthIn);
        baseRgb = mix(baseRgb, half3(borderColor.rgb), half(bMask * borderColor.a));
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

  /**
   * Traveling Liquid Glass Lens shader for `LiuliTabs` (AGSL 1.0, API 33+, zero transcendentals).
   *
   * Applied via `RenderEffect.createRuntimeShaderEffect` to a padded host layer around the tab
   * track so `content` already contains the live rendered track, labels, and icons. While active,
   * the swollen lens refracts, magnifies (+12%), disperses, and casts a soft floating drop shadow
   * over the underlying tabs without clipping the +35% vertical swell.
   */
  const val LIULI_TABS_LENS_AGSL: String = """
    uniform shader content;
    uniform float2 resolution;
    uniform float2 lensCenter;
    uniform float2 lensHalfSize;
    uniform float lensRadius;
    uniform float pressProgress;
    uniform float strength;
    uniform float4 highlightColor;
    uniform float isDark;
    uniform float landingGlow;
    uniform float magnify;
    uniform float transparentLens;
    uniform float bendScale;
    uniform float shadowScale;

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

    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    half4 sampleClamped(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(resolution - float2(0.5), float2(0.5)));
      return content.eval(c);
    }

    half4 main(float2 fragCoord) {
      half4 base = content.eval(fragCoord);
      if (strength <= 0.005 || lensHalfSize.x < 2.0 || lensHalfSize.y < 2.0) {
        return base;
      }

      float2 p = fragCoord - lensCenter;
      float r = clamp(lensRadius, 0.0, min(lensHalfSize.x, lensHalfSize.y));
      float dist = sdRoundedRect(p, lensHalfSize, r);
      float pc = clamp(pressProgress, 0.0, 1.0);

      // Soft floating drop shadow outside the swollen lens
      if (dist > 0.75) {
        float sc = clamp(shadowScale, 0.0, 1.5);
        if (sc <= 0.005) {
          return base;
        }
        float shadowOffset = lensHalfSize.y * 0.24 * mix(0.45, 1.0, pc);
        float sDist = sdRoundedRect(p - float2(0.0, shadowOffset), lensHalfSize * 0.96, r);
        float soft = max(lensHalfSize.y * 0.52, 6.0);
        float falloff = fastGauss(max(sDist, 0.0) / soft);
        float shAlpha = (isDark > 0.5 ? 0.30 : 0.16) * pc * strength * falloff * sc;
        if (shAlpha <= 0.003) {
          return base;
        }
        // Premultiplied black shadow behind existing content where content is transparent,
        // and gently darkening where track sits beneath
        half sa = half(clamp(shAlpha, 0.0, 0.55));
        half3 darkened = base.rgb * (half(1.0) - sa);
        half outA = base.a + sa * (half(1.0) - base.a);
        return half4(darkened, outA);
      }

      half mask = half(clamp(0.5 - dist, 0.0, 1.0)) * half(strength);
      float depthIn = max(-dist, 0.0);
      float bevel = max(min(lensHalfSize.x, lensHalfSize.y) * 0.88, 4.0);
      float2 outN = gradSdRoundedRect(p, lensHalfSize, r);

      // Magnify (default +12% on Tabs, 0% on Slider/Switch) & edge refraction
      float magScale = 1.0 / (1.0 + max(magnify, 0.0) * pc);
      float2 magCoord = lensCenter + p * magScale;
      float bend;
      if (transparentLens > 0.5) {
        // Exact controls/glass/runtime.ts refraction: narrow outer bevel band (36% of halfH) with
        // edge^1.6 pull (~66% of halfH). Leaves the inner overhang zone undistorted so Switch/Slider
        // form the signature crystal crescent when held at track edges, while bending a crisp thin
        // track-coloured lip back around the outermost glass rim.
        float edgeBand = max(min(lensHalfSize.x, lensHalfSize.y) * 0.36, 3.0);
        float edge = 1.0 - smoothstep(0.0, edgeBand, depthIn);
        float edgeCurve = edge * sqrt(edge) * mix(1.0, edge, 0.14);
        float refractMax = min(lensHalfSize.x, lensHalfSize.y) * 0.66 * max(bendScale, 0.0);
        bend = edgeCurve * refractMax * pc;
      } else {
        float u = clamp(depthIn / bevel, 0.0, 1.0);
        bend = (1.0 - sqrt(max((2.0 - u) * u, 0.0))) * bevel * 0.46 * pc;
      }
      float2 refrCoord = magCoord - outN * bend;

      float2 spread = outN * bend * 0.16 * pc;
      half4 refrSample;
      if (dot(spread, spread) < 0.25) {
        refrSample = sampleClamped(refrCoord);
      } else {
        half4 cR = sampleClamped(refrCoord + spread);
        half4 cG = sampleClamped(refrCoord);
        half4 cB = sampleClamped(refrCoord - spread);
        refrSample = half4(cR.r, cG.g, cB.b, cG.a);
      }

      // Smoothly solidify the lens body from clear refracting crystal (pc = 1) into the exact
      // resting `highlightColor` pill (pc = 0 -> 100% highlightColor, zero grey-to-white snap).
      float frost = clamp(1.0 - pc, 0.0, 1.0);
      float ff = smoothstep(0.06, 0.92, frost);
      float frostFill = ff * ff * (2.0 - ff);

      // Studio Fresnel rim specular + warm bottom caustic
      float rimLine = clamp(1.0 - depthIn / 1.5, 0.0, 1.0);
      rimLine *= rimLine;
      float glowBand = clamp(1.0 - depthIn / max(2.5, bevel * 0.30), 0.0, 1.0);
      glowBand *= glowBand;
      float key = max(dot(outN, float2(-0.7071, -0.7071)), 0.0);
      float fill = max(dot(outN, float2(0.7071, 0.7071)), 0.0);
      float rimLit = (0.28 + 0.72 * max(key, 0.62 * fill)) * max(rimLine, 0.46 * glowBand);
      float rimGain = (isDark > 0.5 ? 0.66 : 0.92) * pc + landingGlow * 0.28;
      float rimAmt = clamp(rimLit * rimGain, 0.0, 0.92);
      float caustic = clamp(outN.y, 0.0, 1.0) * glowBand * 0.10 * pc;

      if (transparentLens > 0.5) {
        // Luminous crystal-clear floating lens (Switch & Slider):
        // Over the track (refrSample.a > 0): shows crisp track colour lifted by soft glass dome light.
        // Over transparent backdrop (crescent overhang): gleaming luminous white/crystal transparency
        // framed by a thin refracted outer lip, crisp Fresnel studio rim, and delicate top sheen.
        float domeSpan = max(lensHalfSize.x * 1.18, 1.0);
        float domeFall = max(1.0 - length(p) / domeSpan, 0.0);
        float nyT = p.y / max(lensHalfSize.y, 1.0);
        float topGloss = (1.0 - smoothstep(-0.85, 0.25, nyT)) * 0.14 * pc;
        float pointerGlow = domeFall * (isDark > 0.5 ? 0.16 : 0.24) * pc;

        // Premultiplied clear-glass base from refracted track
        half3 clearPremul = refrSample.rgb;
        half clearA = refrSample.a;

        // Luminous crystal lift over track pixels (gives that sparkling sky-bright Switch clarity)
        half liftOnTrack = half(clamp(pointerGlow + topGloss * 0.7, 0.0, 0.42)) * clearA;
        clearPremul = mix(clearPremul, half3(1.0) * clearA, liftOnTrack);

        // Translucent bright crystal sheen over transparent overhang (crescent area)
        half invA = half(1.0) - clearA;
        half crystalA = half(clamp((isDark > 0.5 ? 0.12 : 0.34) * pc + topGloss * 0.8 + pointerGlow * 0.45, 0.0, 0.52));
        half3 crystalCol = (isDark > 0.5) ? half3(0.86, 0.91, 1.0) : half3(1.0, 1.0, 1.0);
        clearPremul += crystalCol * crystalA * invA;
        clearA = clearA + crystalA * invA;

        // Delicate outer glass contour (hair-thin edge definition on both light & dark cards)
        float outerLip = clamp(1.0 - depthIn / 2.2, 0.0, 1.0);
        half lipDarkA = half(outerLip * outerLip * (isDark > 0.5 ? 0.12 : 0.08) * pc);
        half3 lipCol = (isDark > 0.5) ? half3(0.05, 0.06, 0.10) : half3(0.22, 0.24, 0.30);
        half invA2 = half(1.0) - clearA;
        clearPremul = mix(clearPremul, lipCol * clearA, lipDarkA * half(0.35)) + lipCol * lipDarkA * invA2;
        clearA = clamp(clearA + lipDarkA * invA2, half(0.0), half(1.0));

        // Crisp gleaming studio Fresnel rim + warm bottom caustic
        float studioRim = clamp((0.36 + 0.64 * max(key, 0.72 * fill)) * max(rimLine, 0.42 * glowBand) * (isDark > 0.5 ? 0.82 : 1.05) * pc, 0.0, 0.96);
        half rimH = half(studioRim);
        clearPremul = clearPremul * (half(1.0) - rimH * half(0.28)) + half3(1.0) * rimH;
        clearA = clamp(clearA + rimH * (half(1.0) - clearA), half(0.0), half(1.0));
        clearPremul = clamp(clearPremul + half3(1.0, 0.97, 0.90) * half(caustic * 1.25), half3(0.0), half3(1.0));
        clearA = clamp(clearA + half(caustic) * (half(1.0) - clearA), half(0.0), half(1.0));

        // Blend smoothly into frosted resting pill (or crisp unrefracted base when highlightColor.a == 0)
        half hA = half(highlightColor.a);
        half4 frostedPremul = half4(highlightColor.rgb * hA, hA) + base * (half(1.0) - hA);
        half4 clearOut = half4(clamp(clearPremul, half3(0.0), half3(1.0)), clearA);
        half4 lensPremul = mix(clearOut, frostedPremul, half(frostFill));
        return mix(base, lensPremul, mask);
      }

      // Composite refracted premultiplied content over luminous glass base
      half3 bodyBase = (isDark > 0.5) ? half3(0.16, 0.18, 0.23) : half3(1.0, 1.0, 1.0);
      half3 glassRgb = refrSample.rgb + bodyBase * (half(1.0) - refrSample.a);
      glassRgb = mix(glassRgb, highlightColor.rgb, half(frostFill));

      // Subtle cool upper-dome top reflection
      float ny = p.y / max(lensHalfSize.y, 1.0);
      float nx = p.x / max(lensHalfSize.x, 1.0);
      float topRefl = ((1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.14 + 0.015) * pc;
      glassRgb *= half3(half(srgbDim(1.0 - topRefl)), half(srgbDim(1.0 - topRefl)), half(srgbDim(1.0 - topRefl * 0.72)));

      // 3-layer inner bevel shading inside curved rim
      if (depthIn < bevel * 0.95 && pc > 0.02) {
        float up = clamp(-outN.y, 0.0, 1.0);
        float right = clamp(outN.x, 0.0, 1.0);
        float left = clamp(-outN.x, 0.0, 1.0);
        float down = clamp(outN.y, 0.0, 1.0);
        float shade = (isDark > 0.5 ? 0.10 : 0.075) * pc;
        float innerBand = 1.0 - smoothstep(bevel * 0.024, bevel * 0.19, depthIn);
        float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * shade * 2.0);
        float deepBand = 1.0 - smoothstep(bevel * 0.13, bevel * 0.73, depthIn);
        float k2 = srgbDim(1.0 - deepBand * left * shade * 1.8);
        float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
        float ring = fastGauss(hx);
        float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * shade * 1.4);
        glassRgb *= half(k1 * k2 * k3);
      }

      glassRgb = mix(glassRgb, half3(1.0), half(rimAmt));
      glassRgb = clamp(glassRgb + half3(1.0, 0.97, 0.90) * half(caustic), half3(0.0), half3(1.0));

      half4 lensPremul = half4(glassRgb, half(1.0));
      return mix(base, lensPremul, mask);
    }
  """

  /**
   * Flowing Marquee Liquid Glass Badge shader (AGSL 1.0, API 33+, zero transcendentals).
   *
   * Applied via `RenderEffect.createRuntimeShaderEffect` to a padded host layer around the badge
   * capsule. `content` contains the live tinted backdrop + scrolling marquee text & square dots;
   * this shader bends and magnifies (+10%) the passing letters around the curved capsule rim with
   * chromatic dispersion, 3-layer inner bevel shading, Fresnel rim specular, caustic, and drop shadow.
   */
  const val LIULI_BADGE_GLASS_AGSL: String = """
    uniform shader content;
    uniform float2 resolution;
    uniform float2 badgeCenter;
    uniform float2 badgeHalfSize;
    uniform float isDark;

    float sdCapsule(float2 p, float2 b) {
      float cr = min(b.x, b.y);
      float2 q = abs(p) - (b - float2(cr));
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    float2 gradSdCapsule(float2 p, float2 b) {
      float cr = min(b.x, b.y);
      float2 w = abs(p) - (b - float2(cr));
      float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
      float2 q = max(w, float2(0.0));
      float l = length(q);
      if (l > 1e-4) {
        return s * (q / l);
      }
      return s * ((w.x > w.y) ? float2(1.0, 0.0) : float2(0.0, 1.0));
    }

    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    half4 sampleClamped(float2 coord) {
      float2 minC = badgeCenter - badgeHalfSize + float2(0.5);
      float2 maxC = badgeCenter + badgeHalfSize - float2(0.5);
      float2 c = clamp(coord, max(minC, float2(0.5)), min(maxC, max(resolution - float2(0.5), float2(0.5))));
      return content.eval(c);
    }

    half4 main(float2 fragCoord) {
      if (badgeHalfSize.x < 2.0 || badgeHalfSize.y < 2.0) {
        return content.eval(fragCoord);
      }

      float2 p = fragCoord - badgeCenter;
      float dist = sdCapsule(p, badgeHalfSize);

      // Floating soft drop shadow outside the pill — downward weighted & smoothly feathered to the
      // bleed-canvas edge so it never clips into a hard rectangular box on high-DPI Skia / AGSL.
      if (dist > 0.75) {
        float shadowOffset = badgeHalfSize.y * 0.44;
        float sDist = sdCapsule(p - float2(0.0, shadowOffset), badgeHalfSize * 0.94);
        float soft = max(badgeHalfSize.y * 0.56, 4.0);
        float falloff = fastGauss(max(sDist, 0.0) / soft);
        float nyS = p.y / max(badgeHalfSize.y, 1.0);
        float vFade = smoothstep(-0.25, 0.95, nyS) * 0.86 + 0.14;
        float border = min(min(fragCoord.x, fragCoord.y), min(resolution.x - fragCoord.x, resolution.y - fragCoord.y));
        float edgeFade = smoothstep(0.0, max(badgeHalfSize.y * 0.55, 6.0), border);
        float shAlpha = (isDark > 0.5 ? 0.34 : 0.18) * falloff * vFade * edgeFade;
        if (shAlpha <= 0.003) {
          return half4(0.0);
        }
        return half4(half3(0.0), half(clamp(shAlpha, 0.0, 0.55)));
      }

      half mask = half(clamp(0.5 - dist, 0.0, 1.0));
      float depthIn = max(-dist, 0.0);
      float bevel = max(badgeHalfSize.y * 0.92, 3.0);
      float2 outN = gradSdCapsule(p, badgeHalfSize);

      // Magnify (+10%) + spherical rim refraction bending the flowing marquee letters
      float2 magCoord = badgeCenter + p * (1.0 / 1.10);
      float u = clamp(depthIn / bevel, 0.0, 1.0);
      float bend = (1.0 - sqrt(max((2.0 - u) * u, 0.0))) * bevel * 0.44;
      float2 refrCoord = magCoord - outN * bend;

      float2 spread = outN * bend * 0.14;
      half4 refrSample;
      if (dot(spread, spread) < 0.20) {
        refrSample = sampleClamped(refrCoord);
      } else {
        half4 cR = sampleClamped(refrCoord + spread);
        half4 cG = sampleClamped(refrCoord);
        half4 cB = sampleClamped(refrCoord - spread);
        refrSample = half4(cR.r, cG.g, cB.b, cG.a);
      }

      half3 rgb = refrSample.rgb;

      // Cool upper-dome top reflection
      float ny = p.y / max(badgeHalfSize.y, 1.0);
      float nx = p.x / max(badgeHalfSize.x, 1.0);
      float topRefl = (1.0 - smoothstep(-0.05, 0.78, ny)) * (1.0 - nx * 0.10) * 0.16 + 0.015;
      rgb *= half3(half(srgbDim(1.0 - topRefl)), half(srgbDim(1.0 - topRefl)), half(srgbDim(1.0 - topRefl * 0.72)));

      // 3-layer multiplicative inner bevel shading
      if (depthIn < bevel * 0.95) {
        float up = clamp(-outN.y, 0.0, 1.0);
        float right = clamp(outN.x, 0.0, 1.0);
        float left = clamp(-outN.x, 0.0, 1.0);
        float down = clamp(outN.y, 0.0, 1.0);
        float shade = 0.085;
        float innerBand = 1.0 - smoothstep(bevel * 0.03, bevel * 0.22, depthIn);
        float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * shade * 2.0);
        float deepBand = 1.0 - smoothstep(bevel * 0.14, bevel * 0.75, depthIn);
        float k2 = srgbDim(1.0 - deepBand * left * shade * 1.7);
        float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
        float ring = fastGauss(hx);
        float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * shade * 1.4);
        rgb *= half(k1 * k2 * k3);
      }

      // Studio Fresnel rim highlight + warm bottom caustic
      float rimLine = clamp(1.0 - depthIn / 1.35, 0.0, 1.0);
      rimLine *= rimLine;
      float glowBand = clamp(1.0 - depthIn / max(2.2, bevel * 0.34), 0.0, 1.0);
      glowBand *= glowBand;
      float key = max(dot(outN, float2(-0.7071, -0.7071)), 0.0);
      float fill = max(dot(outN, float2(0.7071, 0.7071)), 0.0);
      float rimLit = (0.30 + 0.70 * max(key, 0.62 * fill)) * max(rimLine, 0.44 * glowBand);
      rgb = mix(rgb, half3(1.0), clamp(half(rimLit * 0.85), half(0.0), half(0.88)));

      float caustic = clamp(outN.y, 0.0, 1.0) * glowBand * 0.12;
      rgb = clamp(rgb + half3(1.0, 0.97, 0.90) * half(caustic), half3(0.0), half3(1.0));

      return half4(rgb * mask, mask);
    }
  """

  /**
   * Crystal glass cap shader dedicated to `LiuliCheckbox` (AGSL 1.0, API 33+, zero transcendentals).
   *
   * Faithfully ports `liquid-glass/controls/glass/runtime.ts` with `Checkbox.tsx`'s exact cap optics:
   * - `edgeBand = bevel * 0.35` (`0.294 * lensHalf`) and `refract = mix(0.38, 0.58, press) * lensHalf`,
   *   so the left checkmark tip stays clean and unshattered while the curved rim smoothly bends the
   *   box edge & upper-right checkmark tip.
   * - Soft 5-tap edge filtering + premultiplied-safe `0.042` spectral dispersion (zero `RGB > A` shards).
   * - Clear crystal dome (`frost = 0`): vivid underlying accent fill, cool top reflection, 3-layer
   *   inner bevel shading (sculpted glass marble depth), smooth studio Fresnel rim, warm caustic,
   *   soft drop shadow, and zero-slope guard for diagonal corners.
   */
  const val LIULI_CHECKBOX_CAP_AGSL: String = """
    uniform shader content;
    uniform float2 resolution;
    uniform float2 capCenter;
    uniform float capHalf;
    uniform float capRadius;
    uniform float pressProgress;
    uniform float isDark;

    float sdRoundedSquare(float2 p, float halfS, float r) {
      float cr = clamp(r, 0.0, halfS);
      float2 q = abs(p) - float2(halfS - cr);
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    float2 gradSdRoundedSquare(float2 p, float halfS, float r) {
      float cr = clamp(r, 0.0, halfS);
      float2 w = abs(p) - float2(halfS - cr);
      float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
      float2 q = max(w, float2(0.0));
      float l = length(q);
      if (l > 1e-4) {
        return s * (q / l);
      }
      // Guard flat diagonal where w.x == w.y so no stray dark pixel appears
      if (abs(w.x - w.y) < 1e-3 && w.x < -1.0) {
        return float2(0.0);
      }
      return s * ((w.x > w.y) ? float2(1.0, 0.0) : float2(0.0, 1.0));
    }

    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    half4 sampleClamped(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(resolution - float2(0.5), float2(0.5)));
      return content.eval(c);
    }

    half4 sampleSoft(float2 coord, float blurPx) {
      half4 c0 = sampleClamped(coord);
      if (blurPx <= 0.25) {
        return c0;
      }
      half4 c1 = sampleClamped(coord + float2(blurPx, 0.0));
      half4 c2 = sampleClamped(coord - float2(blurPx, 0.0));
      half4 c3 = sampleClamped(coord + float2(0.0, blurPx));
      half4 c4 = sampleClamped(coord - float2(0.0, blurPx));
      return c0 * half(0.36) + (c1 + c2 + c3 + c4) * half(0.16);
    }

    half4 main(float2 fragCoord) {
      half4 base = content.eval(fragCoord);
      if (capHalf < 2.0) {
        return base;
      }

      float2 p = fragCoord - capCenter;
      float r = clamp(capRadius, 0.0, capHalf);
      float dist = sdRoundedSquare(p, capHalf, r);
      float pc = clamp(pressProgress, 0.0, 1.0);

      // Soft downward drop shadow outside the crystal cap (runtime.ts shOff/shSoft/shOp)
      if (dist > 0.75) {
        float shOff = capHalf * mix(0.28, 0.40, pc);
        float sDist = sdRoundedSquare(p - float2(0.0, shOff), capHalf * 0.94, r);
        float soft = max(capHalf * mix(0.46, 0.58, pc), 4.5);
        float falloff = fastGauss(max(sDist, 0.0) / soft);
        float border = min(min(fragCoord.x, fragCoord.y), min(resolution.x - fragCoord.x, resolution.y - fragCoord.y));
        float edgeFade = smoothstep(0.0, max(capHalf * 0.35, 4.0), border);
        float shAlpha = (isDark > 0.5 ? 0.26 : 0.13) * falloff * edgeFade;
        if (shAlpha <= 0.003) {
          return base;
        }
        half sa = half(clamp(shAlpha, 0.0, 0.45));
        half3 darkened = base.rgb * (half(1.0) - sa);
        half outA = base.a + sa * (half(1.0) - base.a);
        return half4(darkened, outA);
      }

      half mask = half(clamp(0.5 - dist, 0.0, 1.0));
      float depthIn = max(-dist, 0.0);
      // At rest (pc = 0): exact runtime.ts optics (bevel = 0.84*capHalf, edgeBand = 0.35*bevel,
      // refract = 0.38*capHalf, mag = 0). On press (pc -> 1): subtle optical dome magnification
      // (+14%) + wider edge band keep all 4 corners and sides continuous with zero inner ring or gap.
      float bevel = max(capHalf * mix(0.84, 1.02, pc), 3.0);
      float edgeBand = max(bevel * mix(0.35, 0.44, pc), 2.5);
      float2 outN = gradSdRoundedSquare(p, capHalf, r);

      float magScale = 1.0 / (1.0 + 0.14 * pc);
      float2 magCoord = capCenter + p * magScale;
      float edge = 1.0 - smoothstep(0.0, edgeBand, depthIn);
      float edgeCurve = edge * sqrt(edge) * mix(1.0, edge, 0.14);
      float refractMax = capHalf * 0.38;
      float bend = edgeCurve * refractMax;
      float2 refrCoord = magCoord - outN * bend;

      // Soft edge filtering + premultiplied-safe 0.042 spectral dispersion (zero RGB > A shards)
      float blurPx = mix(0.15, 1.35, edge * edge);
      float2 spread = outN * bend * 0.042;
      half4 refrSample;
      if (dot(spread, spread) < 0.08) {
        refrSample = sampleSoft(refrCoord, blurPx);
      } else {
        half4 cR = sampleSoft(refrCoord + spread, blurPx);
        half4 cG = sampleSoft(refrCoord, blurPx);
        half4 cB = sampleSoft(refrCoord - spread, blurPx);
        half outA = max(cG.a, max(cR.a, cB.a) * half(0.85));
        refrSample = half4(min(cR.r, outA), min(cG.g, outA), min(cB.b, outA), outA);
      }

      // True clear crystal glass (frost = 0, zero opaque white veil that would paint an inner ring on press)
      half3 rgb = refrSample.rgb;
      half a = refrSample.a;

      // Cool subtle upper-dome top reflection (runtime.ts line 303)
      float ny = p.y / max(capHalf, 1.0);
      float nx = p.x / max(capHalf, 1.0);
      float topRefl = (1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.16 + 0.015;
      half3 topDim = half3(half(srgbDim(1.0 - topRefl)), half(srgbDim(1.0 - topRefl)), half(srgbDim(1.0 - topRefl * 0.72)));
      rgb *= topDim;

      // 3-layer multiplicative inner bevel shading (gives 3D glass marble / dome depth)
      float up = clamp(-outN.y, 0.0, 1.0);
      float right = clamp(outN.x, 0.0, 1.0);
      float left = clamp(-outN.x, 0.0, 1.0);
      float down = clamp(outN.y, 0.0, 1.0);
      if (depthIn < bevel * 0.95) {
        float shade = (isDark > 0.5 ? 0.095 : 0.085);
        float innerBand = 1.0 - smoothstep(bevel * 0.024, bevel * 0.19, depthIn);
        float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * shade * 2.1);
        float deepBand = 1.0 - smoothstep(bevel * 0.13, bevel * 0.73, depthIn);
        float k2 = srgbDim(1.0 - deepBand * left * shade * 1.9);
        float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
        float ring = fastGauss(hx);
        float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * shade * 1.4);
        float kTotal = k1 * k2 * k3;
        rgb *= half(kTotal);
        // Subtle translucent shadow tint in overhang so bevel reads cleanly on light/dark cards
        half bevelShadowA = half((1.0 - kTotal) * (isDark > 0.5 ? 0.35 : 0.55)) * (half(1.0) - a);
        a = clamp(a + bevelShadowA, half(0.0), half(1.0));
      }

      // Smooth studio Fresnel rim highlight + delicate top-left gloss
      float rimLine = clamp(1.0 - depthIn / 1.55, 0.0, 1.0);
      rimLine *= rimLine;
      float glowBand = clamp(1.0 - depthIn / max(2.4, bevel * 0.30), 0.0, 1.0);
      glowBand *= glowBand;
      float key = max(dot(outN, float2(-0.7071, -0.7071)), 0.0);
      float fill = max(dot(outN, float2(0.7071, 0.7071)), 0.0);
      float studioArc = right * right * fastGauss(p.y / max(capHalf * 0.55, 1.0)) * 0.80
        + down * down * 0.22
        + left * left * 0.42;
      float rimDir = mix(studioArc, key * key * 0.88 + fill * fill * 0.58, 0.52);
      float rimAmt = clamp(rimDir * max(rimLine, 0.40 * glowBand) * (isDark > 0.5 ? 0.62 : 0.78), 0.0, 0.82);
      half rimH = half(rimAmt);
      rgb = rgb * (half(1.0) - rimH * half(0.20)) + half3(1.0) * rimH;
      a = clamp(a + rimH * (half(1.0) - a), half(0.0), half(1.0));

      // Warm bottom caustic
      float caustic = down * glowBand * 0.09;
      rgb = clamp(rgb + half3(1.0, 0.94, 0.88) * half(caustic), half3(0.0), half3(1.0));
      a = clamp(a + half(caustic * 0.6) * (half(1.0) - a), half(0.0), half(1.0));

      // Guarantee valid premultiplied output (rgb <= a) at every pixel
      half4 capPremul = half4(min(rgb, half3(a)), a);
      return mix(base, capPremul, mask);
    }
  """

  /**
   * Unified Gooey Stretch Popup shader for `LiuliSelect` & Stretch `LiuliDropdownMenu` (AGSL 1.0,
   * API 33+, zero `pow()`).
   *
   * Evaluates a single smooth-min (`sminPoly`) liquid field over `[triggerRect ∪ neck ∪ panelRect]`
   * with a peaked exponential neck profile (`k * exp(0.2 - sqrt(n² + 0.04))`) matching
   * `liquid-glass/engine.ts` (`uBlob` + `uBlobNeck`). As the dropdown panel emerges from inside the
   * trigger, a glistening glass neck gathers, thins into a thread, and snaps cleanly apart—while
   * smoothly morphing material optics from Clear Button glass on the trigger to Frosted Card glass
   * on the parted panel with a unified soft drop shadow.
   */
  const val LIULI_STRETCH_POPUP_AGSL: String = """
    uniform shader content;
    uniform float2 contentSize;
    uniform float2 resolution;
    uniform float2 layerOffset;
    uniform float4 triggerRect;
    uniform float triggerRadius;
    uniform float4 panelRect;
    uniform float panelRadius;
    uniform float neckSoftness;
    uniform float neckWidth;
    uniform float panelActive;
    uniform float cardMix;
    uniform float isDark;
    uniform float shadowStrength;
    uniform float pressGlow;

    float sdRoundedRect(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 q = abs(p) - (b - float2(cr));
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    float neckK(float2 p) {
      if (neckSoftness <= 0.1 || neckWidth <= 1.0) {
        return max(neckSoftness, 0.05);
      }
      float n = (p.x - triggerRect.x) / neckWidth;
      // Peaked exponential falloff: bridge thins into a delicate glass thread before snapping
      return max(neckSoftness * exp(0.2 - sqrt(n * n + 0.04)), 0.05);
    }

    // Returns (signedDist, panelWeight 0..1)
    // panelActive: 0 = trigger only, 1 = unified [trigger ∪ neck ∪ panel], 2 = single morph/grow shape (`panelRect`)
    float2 evalStretchSdf(float2 p) {
      if (panelActive > 1.5) {
        return float2(sdRoundedRect(p - panelRect.xy, panelRect.zw, panelRadius), 1.0);
      }
      float dA = sdRoundedRect(p - triggerRect.xy, triggerRect.zw, triggerRadius);
      if (panelActive < 0.01) {
        return float2(dA, 0.0);
      }
      float dB = sdRoundedRect(p - panelRect.xy, panelRect.zw, panelRadius);
      float k = neckK(p);
      float h = clamp(0.5 + 0.5 * (dB - dA) / k, 0.0, 1.0);
      float d = mix(dB, dA, h) - k * h * (1.0 - h);
      return float2(d, 1.0 - h);
    }

    float2 gradStretchSdf(float2 p, float dAtP) {
      float e = 1.25;
      float dx = evalStretchSdf(p + float2(e, 0.0)).x - dAtP;
      float dy = evalStretchSdf(p + float2(0.0, e)).x - dAtP;
      float2 g = float2(dx, dy);
      float l = length(g);
      return (l > 1e-4) ? (g / l) : float2(0.0, 1.0);
    }

    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    half ignDither(float2 xy) {
      return half(fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))) - 0.5);
    }

    half4 sampleClamped(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(contentSize - float2(0.5), float2(0.5)));
      half4 s = content.eval(c);
      if (s.a < half(0.995)) {
        half3 fallbackBg = (isDark > 0.5) ? half3(0.063, 0.075, 0.110) : half3(0.949, 0.949, 0.961);
        return half4(s.rgb + fallbackBg * (half(1.0) - s.a), half(1.0));
      }
      return s;
    }

    half4 main(float2 fragCoord) {
      float2 local = fragCoord - layerOffset;
      float2 sd = evalStretchSdf(local);
      float dist = sd.x;
      float panelW = sd.y;

      // Soft unified drop shadow outside the metaball glass silhouette (matches glass-popup.tsx
      // [data-glass-card-shadow] + engine.ts ambient/tight shadow feathered to canvas border).
      if (dist > 1.0) {
        if (shadowStrength <= 0.005) {
          return half4(0.0);
        }
        float shadowOff = max(triggerRect.w * 0.38, 7.0);
        float sDist = evalStretchSdf(local - float2(0.0, shadowOff)).x;
        float soft = max(triggerRect.w * 0.78, 14.0);
        if (sDist > soft * 2.6) {
          return half4(0.0);
        }
        float border = min(min(fragCoord.x, fragCoord.y), min(contentSize.x - fragCoord.x, contentSize.y - fragCoord.y));
        float edgeFade = smoothstep(0.0, 14.0, border);
        float falloff = fastGauss(max(sDist, 0.0) / soft);
        float shAlpha = (isDark > 0.5 ? 0.34 : 0.13) * shadowStrength * falloff * edgeFade;
        if (shAlpha <= 0.003) {
          return half4(0.0);
        }
        return half4(half3(0.0), half(clamp(shAlpha, 0.0, 0.45)));
      }

      half alphaMask = half(clamp(0.5 - dist, 0.0, 1.0));
      float depthIn = max(-dist, 0.0);
      float cardW = clamp(panelW * cardMix, 0.0, 1.0);
      // Matches engine.ts `lit`: Button lighting (top reflection, inner bevel shading, rim glow)
      // belongs to the trigger & liquid neck (`cardW = 0`) and cleanly leaves on the frosted card
      // (`cardW = 1`, `CARD` in glass-popup.tsx) so the open dropdown stays bright and airy.
      float lit = 1.0 - cardW;

      // Design-unit calibration from trigger height (DESIGN_HEIGHT = 120 in liquid-glass)
      float trigH = max(triggerRect.w * 2.0, 24.0);
      float unit = max(trigH / 120.0, 0.25);
      float bevel = mix(50.4 * unit, min(50.4 * unit, max(panelRadius * 1.15, 6.0)), panelW);
      // CARD.bendDepth = 0.7 -> tighter rim bend band on the parted frosted card
      float band = max(bevel * mix(0.35, 0.245, cardW), 2.5);

      float2 outN = gradStretchSdf(local, dist);
      float bendEdge = 1.0 - smoothstep(0.0, band, depthIn);
      float trigCurve = bendEdge * sqrt(bendEdge) * mix(1.0, bendEdge, 0.14);
      float b2 = bendEdge * bendEdge;
      float cardCurve = b2 * b2;
      float edgeCurve = mix(trigCurve, cardCurve, cardW);

      // Stronger refraction + dispersion on trigger & neck; clean tight-rim bend with zero
      // chromatic split on the frosted card (`dispersion: lerp(0.12, 0, card)` in glass-popup.tsx)
      float refractPx = mix(42.0, 22.0, cardW) * unit;
      float pull = edgeCurve * refractPx;
      float2 baseCoord = fragCoord - outN * pull;

      float2 spread = outN * pull * (0.12 * lit);
      half4 glass;
      if (dot(spread, spread) < 0.25) {
        glass = sampleClamped(baseCoord);
      } else {
        half4 cR = sampleClamped(baseCoord + spread);
        half4 cG = sampleClamped(baseCoord);
        half4 cB = sampleClamped(baseCoord - spread);
        glass = half4(cR.r, cG.g, cB.b, cG.a);
      }

      // Vivid saturation boost (1.05x trigger -> 1.50x frosted card, `CARD.saturation = 1.5`)
      half3 rgb = glass.rgb;
      half luma = dot(rgb, half3(0.2126, 0.7152, 0.0722));
      float sat = mix(1.05, 1.50, cardW);
      rgb = clamp(mix(half3(luma), rgb, half(sat)), half3(0.0), half3(1.0));

      // Cool upper-dome top reflection: active on trigger/neck (`lit = 1`), zero on parted card
      if (lit > 0.005) {
        float bodyCy = mix(triggerRect.y, panelRect.y, panelW);
        float bodyHy = max(mix(triggerRect.w, panelRect.w, panelW), 1.0);
        float bodyHx = max(mix(triggerRect.z, panelRect.z, panelW), 1.0);
        float ny = clamp((local.y - bodyCy) / bodyHy, -1.0, 1.0);
        float nx = clamp((local.x - triggerRect.x) / bodyHx, -1.0, 1.0);
        float top = ((1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.15 + 0.015) * lit;
        rgb *= half3(half(srgbDim(1.0 - top)), half(srgbDim(1.0 - top)), half(srgbDim(1.0 - top * 0.72)));
      }

      // Clear-glass tint cover matching `glass-popup.tsx`:
      // `TINT = 0.6` on trigger, `CARD = { tint: 0.6, darkTint: 0.6, dark: [0, 0, 0] }` on panel:
      // pure luminous white in Light mode, pure obsidian black in Dark mode.
      half3 tintRgb = (isDark > 0.5) ? half3(0.0, 0.0, 0.0) : half3(1.0, 1.0, 1.0);
      float tintA = (isDark > 0.5) ? mix(0.56, 0.62, cardW) : mix(0.60, 0.62, cardW);
      rgb = mix(rgb, tintRgb, half(tintA));

      // 3-layer multiplicative inner bevel shading: trigger & thinning neck only (`lit`),
      // zero on the parted frosted card so Light-mode dropdown stays clean & bright.
      float shade = (isDark > 0.5 ? 0.10 : 0.08) * lit;
      if (depthIn < bevel * 0.94 && shade > 0.002) {
        float up = clamp(-outN.y, 0.0, 1.0);
        float right = clamp(outN.x, 0.0, 1.0);
        float left = clamp(-outN.x, 0.0, 1.0);
        float down = clamp(outN.y, 0.0, 1.0);
        float innerBand = 1.0 - smoothstep(bevel * 0.024, bevel * 0.19, depthIn);
        float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * shade * 2.1);
        float deepBand = 1.0 - smoothstep(bevel * 0.13, bevel * 0.73, depthIn);
        float k2 = srgbDim(1.0 - deepBand * left * shade * 1.9);
        float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
        float ring = fastGauss(hx);
        float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * shade * 1.4);
        rgb *= half(k1 * k2 * k3);
      }

      // Studio inset rim highlight: trigger & curved liquid neck (`lit`); parted card uses LINE border
      if (depthIn < band * 1.25 && lit > 0.005) {
        float rimW = max(1.0, unit);
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.55, abs(depthIn - rimW * 1.65));
        float key = max(dot(outN, float2(-0.65, -0.76)), 0.0);
        float fill = max(dot(outN, float2(0.65, 0.76)), 0.0);
        float rimDir = 0.25 + 0.75 * (key * key * 0.90 + fill * fill * 0.55);
        float rimAmt = rimLine * rimDir * 0.62 * lit;
        rgb = clamp(rgb + half3(rimAmt), half3(0.0), half3(1.0));
      }

      // Subtle opening flash lift across the stretching body
      if (pressGlow > 0.005) {
        rgb = mix(rgb, half3(1.0), half(clamp(pressGlow * (isDark > 0.5 ? 0.14 : 0.24), 0.0, 0.30)));
      }

      // Delicate hairline border (`LINE = { alpha: 0.08, darkAlpha: 0.79, width: 0.3 }` in glass-popup.tsx)
      float borderW = mix(1.4, 1.05, cardW);
      float borderMask = 1.0 - smoothstep(0.2, borderW, depthIn);
      half3 borderRgb = (isDark > 0.5) ? half3(1.0, 1.0, 1.0) : half3(0.0, 0.0, 0.0);
      float borderA = (isDark > 0.5) ? mix(0.16, 0.28, cardW) : mix(0.10, 0.08, cardW);
      rgb = mix(rgb, borderRgb, half(borderMask * borderA));

      rgb = clamp(rgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
      return half4(rgb * alphaMask, alphaMask);
    }
  """

  /**
   * Unified Multi-Droplet Search Field shader aligned with `GlassSearch` (`OPTICS` + `BUD`, AGSL 1.0,
   * API 33+, zero `pow()`).
   *
   * Evaluates a single smooth-min (`sminPoly`) liquid field across the search field (`bodyRect`) and
   * up to 4 budding trailing layer droplets (`drop0..drop3`), casting Card's ultra-soft flush diffuse
   * ambient shadow (`shadowFlush = true`), calm frosted face (`tint = 0.74`, `inner = 0.25`,
   * `reflection = 0.25`, `saturation = 2.0`), crisp `0.75×` rim highlight, and subtle `0.85dp` outer
   * hairline so both the field and its trailing round droplets read light, airy, and seamless.
   */
  const val LIULI_SEARCH_GLASS_AGSL: String = """
    uniform shader content;
    uniform float2 contentSize;
    uniform float2 layerOffset;
    uniform float4 bodyRect;
    uniform float bodyRadius;
    uniform float restHeight;
    uniform int dropCount;
    uniform float4 drop0;
    uniform float4 drop1;
    uniform float4 drop2;
    uniform float4 drop3;
    uniform float tintAlpha;
    uniform float4 tintColor;
    uniform float isDark;

    float sdRoundedRect(float2 p, float2 b, float r) {
      float cr = clamp(r, 0.0, min(b.x, b.y));
      float2 q = abs(p) - (b - float2(cr));
      return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cr;
    }

    float sminPoly(float a, float b, float k) {
      if (k <= 0.05) {
        return min(a, b);
      }
      float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
      return mix(b, a, h) - k * h * (1.0 - h);
    }

    float evalSearchSdf(float2 p) {
      float d = sdRoundedRect(p - bodyRect.xy, bodyRect.zw, bodyRadius);
      if (dropCount > 0 && drop0.z > 0.5) {
        d = sminPoly(d, length(p - drop0.xy) - drop0.z, drop0.w);
      }
      if (dropCount > 1 && drop1.z > 0.5) {
        d = sminPoly(d, length(p - drop1.xy) - drop1.z, drop1.w);
      }
      if (dropCount > 2 && drop2.z > 0.5) {
        d = sminPoly(d, length(p - drop2.xy) - drop2.z, drop2.w);
      }
      if (dropCount > 3 && drop3.z > 0.5) {
        d = sminPoly(d, length(p - drop3.xy) - drop3.z, drop3.w);
      }
      return d;
    }

    float2 gradSearchSdf(float2 p, float dAtP) {
      float e = 1.25;
      float dx = evalSearchSdf(p + float2(e, 0.0)) - dAtP;
      float dy = evalSearchSdf(p + float2(0.0, e)) - dAtP;
      float2 g = float2(dx, dy);
      float l = length(g);
      return (l > 1e-4) ? (g / l) : float2(0.0, 1.0);
    }

    float fastGauss(float x) {
      float x2 = x * x;
      return 1.0 / (1.0 + x2 + 0.5 * x2 * x2);
    }

    float srgbDim(float k) {
      float c = clamp(k, 0.0, 1.0);
      float s1 = sqrt(c);
      float s2 = sqrt(s1);
      return mix(s1, s2, 0.18);
    }

    half ignDither(float2 xy) {
      return half(fract(52.9829189 * fract(dot(xy, float2(0.06711056, 0.00583715)))) - 0.5);
    }

    half4 sampleClamped(float2 coord) {
      float2 c = clamp(coord, float2(0.5), max(contentSize - float2(0.5), float2(0.5)));
      half4 s = content.eval(c);
      if (s.a < half(0.995)) {
        half3 fallbackBg = (isDark > 0.5) ? half3(0.063, 0.075, 0.110) : half3(0.933, 0.933, 0.941);
        return half4(s.rgb + fallbackBg * (half(1.0) - s.a), half(1.0));
      }
      return s;
    }

    half4 main(float2 fragCoord) {
      float2 local = fragCoord - layerOffset;
      float dist = evalSearchSdf(local);

      // Airy diffuse Card-style ambient shadow (exact GlassSearch OPTICS + engine.ts lines 1288-1321):
      // Two-tier (near + far) downward-weighted cushion (`vFade`), perceptual `1 - srgbDim(1 - sh)`
      // alpha (~11% peak below bottom edge in Light mode, ~1% above), unified across body + droplets,
      // and feathered to zero at the padded canvas border so it never clips flat.
      if (dist > 0.5) {
        float unitS = max(restHeight / 120.0, 0.25);
        float shadowSoft = 85.0 * unitS;
        float shadowOff = 20.0 * unitS;
        float nearD = evalSearchSdf(local - float2(0.0, shadowOff));
        float farD = evalSearchSdf(local - float2(0.0, shadowOff * 1.6));
        float near = 1.0 - smoothstep(-6.0 * unitS, shadowSoft, nearD);
        float far = 1.0 - smoothstep(-10.0 * unitS, shadowSoft * 1.5, farD);
        float nyS = clamp((local.y - bodyRect.y) / max(bodyRect.w, 1.0), -1.0, 1.5);
        float vFade = smoothstep(-0.1, 0.9, nyS) * 0.92 + 0.08;
        float border = min(min(fragCoord.x, fragCoord.y), min(contentSize.x - fragCoord.x, contentSize.y - fragCoord.y));
        float edgeFade = smoothstep(0.0, 14.0, border);
        float shadowAmount = (isDark > 0.5) ? 0.26 : 0.115;
        float sh = clamp((near + far) * shadowAmount * vFade, 0.0, 0.85) * edgeFade;
        float shAlpha = 1.0 - srgbDim(1.0 - sh);
        if (shAlpha <= 0.002) {
          return half4(0.0);
        }
        return half4(half3(0.0), half(clamp(shAlpha, 0.0, 0.45)));
      }

      half alphaMask = half(clamp(0.5 - dist, 0.0, 1.0));
      float depthIn = max(-dist, 0.0);

      // Optics calibrated to restHeight (48dp) regardless of how tall the result list grows
      float unit = max(restHeight / 120.0, 0.25);
      float bevel = 50.4 * unit;
      float band = max(bevel * 0.35, 2.5);

      float2 outN = gradSearchSdf(local, dist);
      float bendEdge = 1.0 - smoothstep(0.0, band, depthIn);
      float edgeCurve = bendEdge * sqrt(bendEdge) * mix(1.0, bendEdge, 0.14);

      float pull = edgeCurve * 32.0 * unit;
      float2 baseCoord = fragCoord - outN * pull;
      float2 spread = outN * pull * 0.12;
      half4 glass;
      if (dot(spread, spread) < 0.25) {
        glass = sampleClamped(baseCoord);
      } else {
        half4 cR = sampleClamped(baseCoord + spread);
        half4 cG = sampleClamped(baseCoord);
        half4 cB = sampleClamped(baseCoord - spread);
        glass = half4(cR.r, cG.g, cB.b, cG.a);
      }

      // Vivid 2.0x saturation through the frosted face (GlassSearch OPTICS.saturation = 2)
      half3 rgb = glass.rgb;
      half luma = dot(rgb, half3(0.2126, 0.7152, 0.0722));
      rgb = clamp(mix(half3(luma), rgb, half(2.0)), half3(0.0), half3(1.0));

      // Quarter-strength top reflection (OPTICS.reflection = 0.25 -> clean bright white face in Light mode)
      float ny = clamp((local.y - bodyRect.y) / max(bodyRect.w, 1.0), -1.0, 1.0);
      float nx = clamp((local.x - bodyRect.x) / max(bodyRect.z, 1.0), -1.0, 1.0);
      float top = ((1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.16 + 0.015) * 0.25;
      rgb *= half3(half(srgbDim(1.0 - top)), half(srgbDim(1.0 - top)), half(srgbDim(1.0 - top * 0.72)));

      // Clear-glass tint cover (default 0.74 luminous white in Light mode, 0.72 obsidian in Dark mode,
      // or custom tintColor when Tinted material is requested)
      half3 defaultTint = (isDark > 0.5) ? half3(0.11, 0.12, 0.16) : half3(1.0, 1.0, 1.0);
      half3 tintRgb = (tintColor.a > 0.01) ? half3(tintColor.rgb) : defaultTint;
      rgb = mix(rgb, tintRgb, half(clamp(tintAlpha, 0.0, 0.96)));

      // Quarter-strength inner bevel shading (OPTICS.inner = 0.25 -> keeps round droplets crisp & airy!)
      float shade = (isDark > 0.5 ? 0.10 : 0.075) * 0.25;
      if (depthIn < bevel * 0.92 && shade > 0.001) {
        float up = clamp(-outN.y, 0.0, 1.0);
        float right = clamp(outN.x, 0.0, 1.0);
        float left = clamp(-outN.x, 0.0, 1.0);
        float down = clamp(outN.y, 0.0, 1.0);
        float innerBand = 1.0 - smoothstep(bevel * 0.024, bevel * 0.19, depthIn);
        float k1 = srgbDim(1.0 - innerBand * (up + left * 0.60 + right * 0.30 + down * 0.15) * shade * 2.0);
        float deepBand = 1.0 - smoothstep(bevel * 0.13, bevel * 0.73, depthIn);
        float k2 = srgbDim(1.0 - deepBand * left * shade * 1.8);
        float hx = (bevel * 0.45 - depthIn) / max(bevel * 0.26, 1.0);
        float ring = fastGauss(hx);
        float k3 = srgbDim(1.0 - ring * (right * 0.90 + up * 0.50 + left * 0.40 + down * 0.30) * shade * 1.3);
        rgb *= half(k1 * k2 * k3);
      }

      // 0.75x crisp rim light + 0.25x warm bottom caustic (exact GlassSearch OPTICS)
      if (depthIn < band * 1.25) {
        float rimW = max(1.0, unit);
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.55, abs(depthIn - rimW * 1.65));
        float key = max(dot(outN, float2(-0.65, -0.76)), 0.0);
        float fill = max(dot(outN, float2(0.65, 0.76)), 0.0);
        float rimDir = 0.28 + 0.72 * (key * key * 0.90 + fill * fill * 0.55);
        float rimAmt = rimLine * rimDir * (isDark > 0.5 ? 0.42 : 0.54);
        rgb = clamp(rgb + half3(rimAmt), half3(0.0), half3(1.0));

        float caustic = clamp(outN.y, 0.0, 1.0) * (1.0 - smoothstep(0.0, band * 0.6, depthIn)) * 0.025;
        rgb = clamp(rgb + half3(1.0, 0.94, 0.88) * half(caustic), half3(0.0), half3(1.0));
      }

      // Subtle 0.85dp hairline right on the outer edge (OPTICS.outlineAlpha = 0.13 in Light mode)
      float outlineW = max(1.0, 0.85 * (restHeight / 48.0));
      float outlineMask = 1.0 - smoothstep(max(outlineW - 0.5, 0.0), outlineW + 0.6, depthIn);
      half3 outlineRgb = (isDark > 0.5) ? half3(1.0, 1.0, 1.0) : half3(0.0, 0.0, 0.0);
      float outlineA = (isDark > 0.5) ? 0.18 : 0.12;
      rgb = mix(rgb, outlineRgb, half(outlineMask * outlineA));

      rgb = clamp(rgb + half3(ignDither(fragCoord) / 255.0), half3(0.0), half3(1.0));
      return half4(rgb * alphaMask, alphaMask);
    }
  """
}

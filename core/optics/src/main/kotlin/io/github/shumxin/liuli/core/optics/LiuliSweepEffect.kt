package io.github.shumxin.liuli.core.optics

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Parameters passed per frame to the Android 13+ AGSL Distortion Wave [RenderEffect].
 */
data class LiuliSweepShaderParams(
  val widthPx: Float,
  val heightPx: Float,
  val widthPt: Float,
  val heightPt: Float,
  val flipX: Boolean,
  val flipY: Boolean,
  // Front state (in logical wave points)
  val ox: Float,
  val oy: Float,
  val spine: Float,
  val radius: Float,
  val squash: Float,
  val time: Float,
  val energy: Float,
  val swell: Float,
  val gravity: Float,
  val glow: Float,
  val clearRadius: Float,
  val rim: Float,
  val tilt: Float,
  val isRing: Boolean,
  val hold: Float,
  val hairClearRadius: Float,
  // Lens, blur, band, rim style parameters (in logical wave points)
  val amplitude: Float,
  val lensWidth: Float,
  val aberration: Float,
  val blur: Float,
  val blurAhead: Float,
  val blurBehind: Float,
  val lead: Float,
  val tail: Float,
  val strength: Float,
  val rimWidth: Float,
  val rimSoftness: Float,
  val cornerRadius: Float,
  val rimUnevenness: Float,
  val rimPulse: Float,
  val hairlineWidth: Float,
  val hairlineOpacity: Float,
  val hairlineWhite: Float,
  val isLightSurface: Boolean,
  // OKLab palette (7 stops × 3 floats = 21 floats) + ahead (3) + behind (3)
  val paletteOklab: FloatArray,
  val aheadOklab: FloatArray,
  val behindOklab: FloatArray,
  // 7 rim lumps × 3 floats (center, length, depth) = 21 floats
  val rimLumps: FloatArray,
)

/**
 * Builds an Android 13+ (API 33+) AGSL [RenderEffect] implementing the full Distortion Waves
 * shader directly over live Compose content:
 * - Organic 2-harmonic sine-modulated wave front (directional arc or radial center ring)
 * - Gravity inward pull during anticipation
 * - Asymmetric Gaussian lens displacement + 5-tap rainbow prism chromatic aberration
 * - Progressive golden-angle Gaussian blur through the wave crest
 * - OKLab multi-stop color band with quintic leading edge and lobe-modulated trailing wake
 * - 7-lump animated perimeter rim glow + shimmering edge hairline
 * - Light-surface vs dark-surface optical adaptation
 */
object LiuliSweepEffect {

  /** Reusable compiled shader instance (RuntimeShader is cheap to update uniforms on each frame). */
  private var cachedShader: Any? = null

  fun create(params: LiuliSweepShaderParams): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (params.widthPx < 4f || params.heightPx < 4f) return null
    if (params.paletteOklab.size < 21 || params.aheadOklab.size < 3 || params.behindOklab.size < 3 || params.rimLumps.size < 21) {
      return null
    }

    val shader = (cachedShader as? RuntimeShader) ?: RuntimeShader(LIULI_SWEEP_WAVE_AGSL).also {
      cachedShader = it
    }

    shader.setFloatUniform("uSizePx", params.widthPx, params.heightPx)
    shader.setFloatUniform("uSizePt", params.widthPt.coerceAtLeast(1f), params.heightPt.coerceAtLeast(1f))
    shader.setFloatUniform("uFlip", if (params.flipX) 1f else 0f, if (params.flipY) 1f else 0f)

    shader.setFloatUniform("uFront0", params.ox, params.oy, params.spine, params.radius)
    shader.setFloatUniform("uFront1", params.squash, params.time, params.energy, params.swell)
    shader.setFloatUniform("uFront2", params.gravity, params.glow, params.clearRadius, params.rim)
    shader.setFloatUniform(
      "uFront3",
      params.tilt,
      if (params.isRing) 1f else 0f,
      params.hold,
      params.hairClearRadius,
    )

    shader.setFloatUniform("uLens", params.amplitude, params.lensWidth, params.aberration, params.blur)
    shader.setFloatUniform("uBlur", params.blurAhead, params.blurBehind, params.lead, params.tail)
    shader.setFloatUniform("uBand", params.strength, params.rimWidth, params.rimSoftness, params.cornerRadius)
    shader.setFloatUniform("uRim", params.rimUnevenness, params.rimPulse, params.hairlineWidth, params.hairlineOpacity)
    shader.setFloatUniform("uFlags", params.hairlineWhite, if (params.isLightSurface) 1f else 0f)

    val p = params.paletteOklab
    shader.setFloatUniform("uPal0", p[0], p[1], p[2])
    shader.setFloatUniform("uPal1", p[3], p[4], p[5])
    shader.setFloatUniform("uPal2", p[6], p[7], p[8])
    shader.setFloatUniform("uPal3", p[9], p[10], p[11])
    shader.setFloatUniform("uPal4", p[12], p[13], p[14])
    shader.setFloatUniform("uPal5", p[15], p[16], p[17])
    shader.setFloatUniform("uPal6", p[18], p[19], p[20])
    shader.setFloatUniform("uAhead", params.aheadOklab[0], params.aheadOklab[1], params.aheadOklab[2])
    shader.setFloatUniform("uBehind", params.behindOklab[0], params.behindOklab[1], params.behindOklab[2])

    val l = params.rimLumps
    shader.setFloatUniform("uLump0", l[0], l[1], l[2])
    shader.setFloatUniform("uLump1", l[3], l[4], l[5])
    shader.setFloatUniform("uLump2", l[6], l[7], l[8])
    shader.setFloatUniform("uLump3", l[9], l[10], l[11])
    shader.setFloatUniform("uLump4", l[12], l[13], l[14])
    shader.setFloatUniform("uLump5", l[15], l[16], l[17])
    shader.setFloatUniform("uLump6", l[18], l[19], l[20])

    return AndroidRenderEffect
      .createRuntimeShaderEffect(shader, "content")
      .asComposeRenderEffect()
  }

  private const val LIULI_SWEEP_WAVE_AGSL = """
uniform shader content;
uniform float2 uSizePx;
uniform float2 uSizePt;
uniform float2 uFlip;

uniform float4 uFront0; // ox, oy, spine, radius
uniform float4 uFront1; // squash, time, energy, swell
uniform float4 uFront2; // gravity, glow, clearRadius, rim
uniform float4 uFront3; // tilt, isRing, hold, hairClearRadius

uniform float4 uLens;   // amplitude, lensWidth, aberration, blur
uniform float4 uBlur;   // blurAhead, blurBehind, lead, tail
uniform float4 uBand;   // strength, rimWidth, rimSoftness, cornerRadius
uniform float4 uRim;    // rimUnevenness, rimPulse, hairlineWidth, hairlineOpacity
uniform float2 uFlags;  // hairlineWhite, isLight

uniform float3 uPal0;
uniform float3 uPal1;
uniform float3 uPal2;
uniform float3 uPal3;
uniform float3 uPal4;
uniform float3 uPal5;
uniform float3 uPal6;
uniform float3 uAhead;
uniform float3 uBehind;

uniform float3 uLump0;
uniform float3 uLump1;
uniform float3 uLump2;
uniform float3 uLump3;
uniform float3 uLump4;
uniform float3 uLump5;
uniform float3 uLump6;

const float PI = 3.14159265;

float2 ptToScreenPx(float2 pt) {
    float2 unmirrored = float2(
        uFlip.x > 0.5 ? (uSizePt.x - pt.x) : pt.x,
        uFlip.y > 0.5 ? (uSizePt.y - pt.y) : pt.y
    );
    float2 px = unmirrored * (uSizePx / uSizePt);
    return clamp(px, float2(0.5), uSizePx - float2(0.5));
}

float ign(float2 p) {
    return fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715))));
}

float3 sampleBlurred(float2 pt, float radiusPt, float2 jitterSeed) {
    float2 centerPx = ptToScreenPx(pt);
    if (radiusPt < 0.55) {
        return content.eval(centerPx).rgb;
    }
    float pxPerPt = uSizePx.x / uSizePt.x;
    float rPx = min(radiusPt * pxPerPt, 20.0);
    // 16-tap golden-angle Vogel disc with per-pixel interleaved gradient rotation:
    // eliminates discrete ghost copies and produces a smooth optical Gaussian blur.
    float baseAngle = ign(jitterSeed) * 6.2831853;
    float3 acc = content.eval(centerPx).rgb * 0.14;
    float wSum = 0.14;
    for (int i = 1; i <= 15; i++) {
        float fi = float(i);
        float frac = fi / 15.0;
        float dist = sqrt(frac) * rPx;
        float ang = baseAngle + fi * 2.3999632;
        float w = exp(-2.2 * frac);
        float2 tap = clamp(centerPx + float2(cos(ang), sin(ang)) * dist, float2(0.5), uSizePx - 0.5);
        acc += content.eval(tap).rgb * w;
        wSum += w;
    }
    return acc / wSum;
}

float3 sampleLensed(float2 pt, float2 split, float radiusPt, float2 jitterSeed) {
    if (dot(split, split) < 0.0625) {
        return sampleBlurred(pt, radiusPt, jitterSeed);
    }
    // 5-band chromatic dispersion spectrum
    float3 o = float3(0.0);
    o += sampleBlurred(pt - split,        radiusPt * 0.65, jitterSeed + float2(1.7, 3.1)) * float3(0.571, 0.000, 0.000);
    o += sampleBlurred(pt - split * 0.5,  radiusPt * 0.65, jitterSeed + float2(5.3, 1.9)) * float3(0.343, 0.206, 0.000);
    o += sampleBlurred(pt,                radiusPt * 0.65, jitterSeed)                    * float3(0.086, 0.588, 0.086);
    o += sampleBlurred(pt + split * 0.5,  radiusPt * 0.65, jitterSeed + float2(2.9, 6.7)) * float3(0.000, 0.206, 0.343);
    o += sampleBlurred(pt + split,        radiusPt * 0.65, jitterSeed + float2(7.1, 4.3)) * float3(0.000, 0.000, 0.571);
    return o;
}

float edgeSDF(float2 p, float2 halfSize, float radius) {
    float r = min(radius, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - (halfSize - r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float2 perimeterAt(float2 p, float2 halfSize, float r) {
    float ex = max(halfSize.x - r, 0.0);
    float ey = max(halfSize.y - r, 0.0);
    float arc = 0.5 * PI * r;
    float P = 4.0 * (ex + ey + arc);
    float ax = abs(p.x);
    float ay = abs(p.y);
    if (ax > ex && ay > ey) {
        float2 v = p - float2(sign(p.x) * ex, sign(p.y) * ey);
        float a = 0.0;
        float base = 0.0;
        if (p.x >= 0.0 && p.y < 0.0) { a = atan(v.x, -v.y); base = ex; }
        else if (p.x >= 0.0) { a = atan(v.y, v.x); base = ex + arc + 2.0 * ey; }
        else if (p.y >= 0.0) { a = atan(-v.x, v.y); base = 3.0 * ex + 2.0 * arc + 2.0 * ey; }
        else { a = atan(-v.y, -v.x); base = 3.0 * ex + 3.0 * arc + 4.0 * ey; }
        return float2(base + r * clamp(a, 0.0, 0.5 * PI), P);
    }
    bool sideHit = ax > ex ? true : (ay > ey ? false : (halfSize.x - ax) < (halfSize.y - ay));
    if (sideHit) {
        return float2(p.x >= 0.0 ? ex + arc + (p.y + ey) : 3.0 * ex + 3.0 * arc + 2.0 * ey + (ey - p.y), P);
    }
    return float2(p.y < 0.0 ? (p.x >= 0.0 ? p.x : P + p.x) : ex + 2.0 * arc + 2.0 * ey + (ex - p.x), P);
}

float lumpContrib(float s, float P, float3 lump) {
    float ds = s - lump.x;
    ds -= P * floor(ds / P + 0.5);
    float k = ds / max(lump.y, 1.0);
    return lump.z * exp(-k * k);
}

float rimThickness(float s, float P) {
    float t = 0.08;
    t += lumpContrib(s, P, uLump0);
    t += lumpContrib(s, P, uLump1);
    t += lumpContrib(s, P, uLump2);
    t += lumpContrib(s, P, uLump3);
    t += lumpContrib(s, P, uLump4);
    t += lumpContrib(s, P, uLump5);
    t += lumpContrib(s, P, uLump6);
    return t / 1.0498;
}

float3 palByIndex(int i) {
    if (i == 0) return uPal0;
    if (i == 1) return uPal1;
    if (i == 2) return uPal2;
    if (i == 3) return uPal3;
    if (i == 4) return uPal4;
    if (i == 5) return uPal5;
    return uPal6;
}

float3 paletteAt(float u) {
    float x = fract(u) * 7.0;
    int i = int(floor(x));
    int j = (i >= 6) ? 0 : (i + 1);
    float m = fract(x);
    m = m * m * (3.0 - 2.0 * m);
    return mix(palByIndex(i), palByIndex(j), m);
}

float3 oklabToSRGB(float3 c) {
    float l = c.x + 0.3963377774 * c.y + 0.2158037573 * c.z;
    float m = c.x - 0.1055613458 * c.y - 0.0638541728 * c.z;
    float s = c.x - 0.0894841775 * c.y - 1.2914855480 * c.z;
    l = l * l * l;
    m = m * m * m;
    s = s * s * s;
    float3 lin = clamp(float3(
         4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    ), 0.0, 1.0);
    float3 hi = 1.055 * pow(max(lin, float3(1e-6)), float3(1.0 / 2.4)) - 0.055;
    return mix(12.92 * lin, hi, step(float3(0.0031308), lin));
}

float dither(float2 p) {
    return fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715)))) - 0.5;
}

half4 main(float2 fragCoord) {
    float2 screenPt = fragCoord * (uSizePt / uSizePx);
    float2 p = float2(
        uFlip.x > 0.5 ? (uSizePt.x - screenPt.x) : screenPt.x,
        uFlip.y > 0.5 ? (uSizePt.y - screenPt.y) : screenPt.y
    );

    // Wave field evaluation (fieldAt)
    float2 raw = p - uFront0.xy;
    float tilt = uFront3.x;
    float cs = cos(tilt);
    float sn = sin(tilt);
    float2 q = float2(cs * raw.x + sn * raw.y, -sn * raw.x + cs * raw.y);

    float spine = uFront0.z;
    float radius = uFront0.w;
    float squash = uFront1.x;
    float time = uFront1.y;
    float energy = uFront1.z;
    float swell = uFront1.w;
    bool isRing = uFront3.y > 0.5;
    float hold = uFront3.z;

    float mx = q.x * squash;
    float2 v = float2(max(abs(mx) - spine, 0.0), q.y);
    float l = max(length(v), 1e-3);
    float2 grad = float2(v.x * sign(q.x) * squash, v.y) / l;
    float g = max(length(grad), 1e-3);
    float bend;
    if (isRing) {
        float a = atan(q.y, q.x);
        bend = 0.62 * sin(2.0 * a + time * 1.1) + 0.38 * sin(3.0 * a - time * 1.5 + 1.7);
    } else {
        float sCoord = mx * 0.0058;
        bend = 0.62 * sin(sCoord + time * 1.1) + 0.38 * sin(sCoord * 2.1 - time * 1.5 + 1.7);
    }
    float2 nLocal = grad / g;
    float d = (l - radius) / g + swell * bend;
    float2 n = float2(cs * nLocal.x - sn * nLocal.y, sn * nLocal.x + cs * nLocal.y);

    float held = hold > 0.0 ? smoothstep(hold * 0.9, hold * 1.8, length(raw)) : 1.0;

    // Lens displacement + 5-tap chromatic split + progressive blur
    float gravity = uFront2.x;
    float amplitude = uLens.x;
    float lensWidth = max(uLens.y, 1.0);
    float aberration = uLens.z;
    float blurMax = uLens.w;

    float u = d / (lensWidth * (d > 0.0 ? 0.85 : 1.5));
    float lift = exp(-u * u);
    float rDist = max(length(raw), 1.0);
    float2 swollen = n * energy * amplitude * lift * held;
    float2 inward = raw / rDist;
    float2 samplePt = p - swollen + inward * gravity * exp(-rDist / 900.0) * held;
    float2 split = (swollen - inward * gravity * exp(-rDist / 240.0) * held) * aberration;

    float bu = d / max(d > 0.0 ? uBlur.x : uBlur.y, 1.0);
    float blurRadius = energy * blurMax * exp(-bu * bu) * held;

    float3 col = sampleLensed(samplePt, split, blurRadius, fragCoord);

    // Wave colour band + perimeter rim glow + edge hairline
    float glow = uFront2.y;
    float clearRadius = uFront2.z;
    float rim = uFront2.w;
    float hairClearRadius = uFront3.w;

    float lead = max(uBlur.z, 1.0);
    float tail = max(uBlur.w, 1.0);
    float strength = uBand.x;
    float rimWidth = max(uBand.y, 1.0);
    float rimSoftness = max(uBand.z, 1.0);
    float corner = uBand.w;
    float uneven = uRim.x;
    float pulse = uRim.y;
    float hairW = uRim.z;
    float hairO = uRim.w;
    float hairWhite = uFlags.x;
    float isLight = uFlags.y;

    float2 c = p - uSizePt * 0.5;
    float inset = max(-edgeSDF(c, uSizePt * 0.5, corner), 0.0);
    bool nearEdge = rim > 0.0 && inset < max(rimWidth * 2.2 * (1.0 + 1.9 * uneven), hairW * 0.5 + 0.75);

    if (glow <= 0.0005 && !nearEdge) {
        return half4(half3(col), 1.0);
    }

    float turn = atan(q.y, q.x);
    float along = q.x * 0.0068;
    float lobes = isRing
        ? 0.5 + 0.5 * sin(2.0 * turn + time * 1.4) * cos(turn - time * 0.7 + 1.2)
        : 0.5 + 0.5 * sin(along * 1.3 + time * 1.4) * cos(along * 0.6 - time * 0.7 + 1.2);

    float bandA = 0.0;
    if (glow > 0.0 && d < lead) {
        if (d >= 0.0) {
            float k = 1.0 - d / lead;
            bandA = k * k * k * (k * (k * 6.0 - 15.0) + 10.0);
        } else {
            bandA = pow(1.0 - clamp(-d / (tail * mix(0.6, 1.3, lobes)), 0.0, 1.0), 2.3);
        }
        bandA *= glow * strength * mix(0.6, 1.0, exp(-inset / 140.0)) * held;
    }

    float aroundA = atan(c.y / max(uSizePt.y, 1.0), c.x / max(uSizePt.x, 1.0));
    float rimA = 0.0;
    float hairA = 0.0;
    float shimmer = 0.5;
    if (nearEdge) {
        float2 edge = perimeterAt(c, uSizePt * 0.5, corner);
        float thickness = 1.0;
        if (uneven > 0.0) {
            thickness = max(1.0 + (rimThickness(edge.x, edge.y) - 1.0) * uneven, 0.04);
        }
        float hk = inset / (rimWidth * thickness);
        float hug = exp(-hk * hk);
        float reached = 1.0 - smoothstep(-lead * 0.7, lead * 0.5, d);
        float kept = smoothstep(-rimSoftness, rimSoftness, d + (radius - clearRadius) / g);
        shimmer = 0.5 + 0.5 * sin(time * 3.4 - (edge.x / max(edge.y, 1.0)) * 4.0 * PI);
        rimA = hug * reached * kept * rim * mix(1.0, 0.7 + 0.3 * shimmer, pulse);
        if (hairW > 0.0 && hairO > 0.0) {
            float line = 1.0 - smoothstep(hairW * 0.5, hairW * 0.5 + 0.75, inset);
            float hairKept = smoothstep(-rimSoftness, rimSoftness, d + (radius - hairClearRadius) / g);
            hairA = line * reached * hairKept * rim * hairO
                * mix(0.5, 1.0, smoothstep(0.1, 1.5, thickness))
                * mix(1.0, 0.55 + 0.45 * shimmer, pulse);
        }
    }

    float a = 1.0 - (1.0 - bandA) * (1.0 - rimA);
    float total = 1.0 - (1.0 - a) * (1.0 - hairA);
    if (total <= 0.0005) {
        return half4(half3(col), 1.0);
    }

    float flow = 0.62 + (isRing ? turn / (2.0 * PI) : along * 0.2) + time * 0.13 + d * 0.0015 + (isRing ? 0.0 : 0.05 * sin(q.y * 0.009 + time));
    float3 lab = paletteAt(flow);
    float aheadTerm = (d - 30.0) / 50.0;
    float behindTerm = (d + 84.0) / 72.0;
    lab = mix(lab, uAhead, 0.5 * exp(-(aheadTerm * aheadTerm)));
    lab = mix(lab, uBehind, 0.5 * exp(-(behindTerm * behindTerm)));
    lab.yz *= 1.22;

    float coreTerm = (d + 8.0) / 26.0;
    lab = mix(lab, float3(0.99, 0.0, 0.0), 0.7 * (1.0 - isLight) * exp(-(coreTerm * coreTerm)));

    float3 rimLab = paletteAt(aroundA / (2.0 * PI) + time * (0.12 + 0.25 * pulse) + inset * 0.0012);
    rimLab.yz *= 1.1;
    lab = mix(lab, rimLab, rimA / (rimA + bandA + 1e-4));

    float3 rgb = oklabToSRGB(lab);
    if (hairA > 0.0) {
        float3 hair = mix(oklabToSRGB(rimLab), mix(float3(1.0), float3(0.05), isLight), hairWhite * (0.5 + 0.5 * shimmer));
        rgb = (rgb * a * (1.0 - hairA) + hair * hairA) / total;
    }

    float noise = dither(fragCoord) * 2.0 / 255.0;
    float over = clamp(total + noise, 0.0, 1.0);
    float3 outRgb = col * (1.0 - over) + clamp(rgb + noise, 0.0, 1.0) * over;
    return half4(half3(outRgb), 1.0);
}
"""
}

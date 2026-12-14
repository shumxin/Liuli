package io.github.shumxin.liuli.core.designsystem

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import io.github.shumxin.liuli.core.optics.LiuliSweepEffect
import io.github.shumxin.liuli.core.optics.LiuliSweepShaderParams
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Origin of a [LiuliSweepHost] page-turn distortion wave.
 */
enum class LiuliSweepFrom {
  Top,
  Bottom,
  Left,
  Right,
  Center,
}

/**
 * Four-stop wave palette read from the back of the wake to its leading front (`deep -> vivid -> light -> pale`).
 */
@Immutable
data class LiuliSweepPalette(
  val name: String,
  val deep: Color,
  val vivid: Color,
  val light: Color,
  val pale: Color,
) {
  val colors: List<Color> get() = listOf(deep, vivid, light, pale)
}

/**
 * Current execution phase of a [LiuliSweepState].
 */
enum class LiuliSweepPhase {
  Idle,
  Gathering,
  Sweeping,
}

/**
 * Tuned Distortion Waves parameters in logical wave points (`glass-wave-model.ts`).
 */
@Immutable
data class LiuliSweepWaveStyle(
  val isCenter: Boolean,
  val isHorizontal: Boolean,
  // Timing (seconds)
  val anticipation: Float,
  val travel: Float,
  val launchGap: Float,
  val linger: Float,
  val rimFade: Float,
  // Gravity
  val pull: Float,
  val inhale: Float,
  val gatherGlow: Float,
  val gatherDots: Float,
  // Lens & progressive blur
  val amplitude: Float,
  val lensWidth: Float,
  val aberration: Float,
  val swell: Float,
  val blur: Float,
  val blurAhead: Float,
  val blurBehind: Float,
  // Color band & perimeter rim
  val lead: Float,
  val tail: Float,
  val strength: Float,
  val rimWidth: Float,
  val rimUnevenness: Float,
  val rimStrength: Float,
  val rimSoftness: Float,
  val cornerRadius: Float,
  val rimPulse: Float,
  val hairlineWidth: Float,
  val hairlineOpacity: Float,
  val hairlineWhite: Float,
  val hairlineLinger: Float,
  val hairlineFade: Float,
  // Particles
  val particleCount: Int,
  val particleSize: Float,
  val particleReach: Float,
  val particleFlight: Float,
  val particleGap: Float,
  val particleLife: Float,
  val particleSpread: Float,
)

/**
 * Instantaneous wave front kinematics computed by [LiuliSweepDefaults.waveFront].
 */
class LiuliSweepFrontState {
  var ox: Float = 0f
  var oy: Float = 0f
  var tilt: Float = 0f
  var spine: Float = 0f
  var radius: Float = 0f
  var moved: Float = 0f
  var squash: Float = 1f
  var time: Float = 0f
  var energy: Float = 0f
  var swell: Float = 0f
  var gravity: Float = 0f
  var glow: Float = 0f
  var clearRadius: Float = 0f
  var hairClearRadius: Float = 0f
  var rim: Float = 0f
  var sparkle: Float = 0f
  var flying: Float = 0f
  var launched: Boolean = false
  var ring: Boolean = false
  var sideways: Boolean = false
  var hold: Float = 0f
}

/**
 * Deterministic twinkling wave particle descriptor.
 */
@Immutable
data class LiuliSweepParticle(
  val index: Int,
  val column: Float,
  val heading: Float,
  val pace: Float,
  val drift: Float,
  val sway: Float,
  val swayRate: Float,
  val twinkleRate: Float,
  val phase: Float,
  val life: Float,
  val size: Float,
  val brightness: Float,
  val hop: Float,
  val hopOffset: Float,
)

/**
 * Source rectangle in logical wave points.
 */
@Immutable
data class LiuliSweepRect(
  val x: Float,
  val y: Float,
  val w: Float,
  val h: Float,
)

/**
 * Presets, curves, and pure Distortion Waves kinematics for [LiuliSweepHost] (`TURN`).
 */
object LiuliSweepDefaults {
  const val TravelPower: Float = 2.4f
  const val FadePower: Float = 1.2f
  const val CoverZone: Float = 60f
  const val RimLumpCount: Int = 7

  private const val ArcSquash = 1.4f
  private const val ReleaseDuration = 0.22f
  private const val GatheredGlow = 0.5f
  private const val Overshoot = 100f
  private const val SettleStart = 0.2f
  private const val SettleEnd = 0.55f
  private const val PhoneReferenceArea = 393f * 852f

  val Kit = LiuliSweepPalette("Kit", Color(0xFF35D6F2), Color(0xFF2F7DFF), Color(0xFF5A4BFF), Color(0xFF9A4DFF))
  val Green = LiuliSweepPalette("Green", Color(0xFF009646), Color(0xFF35BA00), Color(0xFF8CEB5A), Color(0xFFC4FF78))
  val Ocean = LiuliSweepPalette("Ocean", Color(0xFF18C8FF), Color(0xFF2F6BFF), Color(0xFF5B3DFF), Color(0xFF19E0C4))
  val Sunset = LiuliSweepPalette("Sunset", Color(0xFFFFC233), Color(0xFFFF7A2F), Color(0xFFFF3D6E), Color(0xFFB45CFF))
  val Candy = LiuliSweepPalette("Candy", Color(0xFFFF5AC8), Color(0xFFFFC233), Color(0xFF30D5FF), Color(0xFF8A5CFF))
  val Mono = LiuliSweepPalette("Mono", Color(0xFFF0F0F5), Color(0xFFB9BCC8), Color(0xFFF0F0F5), Color(0xFF8F93A3))

  val Presets: List<LiuliSweepPalette> = listOf(Kit, Green, Ocean, Sunset, Candy, Mono)

  /** Travel curve `1 - (1 - k)^2.4` (preserved for fallback and compatibility). */
  fun travelProgress(k: Float): Float {
    val clamped = k.coerceIn(0f, 1f)
    return 1f - (1f - clamped).pow(TravelPower)
  }

  /** Fade curve `(1 - k)^1.2` (preserved for fallback and compatibility). */
  fun fadeAlpha(k: Float): Float {
    val clamped = k.coerceIn(0f, 1f)
    return (1f - clamped).pow(FadePower)
  }

  /** Smoothstep interpolation matching GLSL `smoothstep(a, b, x)`. */
  fun smoothstep(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / max(b - a, 1e-5f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }

  /** Solves CSS `cubic-bezier(x1, y1, x2, y2)` via 24-step bisection. */
  fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
    if (x <= 0f) return 0f
    if (x >= 1f) return 1f
    var lo = 0f
    var hi = 1f
    repeat(24) {
      val s = (lo + hi) * 0.5f
      val r = 1f - s
      val bx = 3f * r * r * s * x1 + 3f * r * s * s * x2 + s * s * s
      if (bx < x) lo = s else hi = s
    }
    val s = (lo + hi) * 0.5f
    val r = 1f - s
    return 3f * r * r * s * y1 + 3f * r * s * s * y2 + s * s * s
  }

  /** Default Distortion Waves style for [from], optionally adapted for a light surface. */
  fun defaultStyle(from: LiuliSweepFrom, isLightSurface: Boolean = false, paletteName: String = ""): LiuliSweepWaveStyle {
    val isCenter = from == LiuliSweepFrom.Center
    val isHorizontal = from == LiuliSweepFrom.Left || from == LiuliSweepFrom.Right
    val base = if (!isCenter) {
      LiuliSweepWaveStyle(
        isCenter = false,
        isHorizontal = isHorizontal,
        anticipation = 0.42f,
        travel = 2.15f,
        launchGap = 0f,
        linger = -0.35f,
        rimFade = 2.40f,
        pull = 24f,
        inhale = 56f,
        gatherGlow = 0.33f,
        gatherDots = 1f,
        amplitude = 34f,
        lensWidth = 150f,
        aberration = 0.78f,
        swell = 22f,
        blur = 18f,
        blurAhead = 90f,
        blurBehind = 240f,
        lead = 130f,
        tail = 300f,
        strength = 0.92f,
        rimWidth = 14f,
        rimUnevenness = 1f,
        rimStrength = 0.82f,
        rimSoftness = 343f,
        cornerRadius = 0f,
        rimPulse = 0.6f,
        hairlineWidth = 1.5f,
        hairlineOpacity = 0.9f,
        hairlineWhite = 0.95f,
        hairlineLinger = 0.42f,
        hairlineFade = 2.40f,
        particleCount = 64,
        particleSize = 1.8f,
        particleReach = 150f,
        particleFlight = 30f,
        particleGap = 24f,
        particleLife = 2.15f,
        particleSpread = 1f,
      )
    } else {
      LiuliSweepWaveStyle(
        isCenter = true,
        isHorizontal = false,
        anticipation = 0.25f,
        travel = 3.00f,
        launchGap = 0f,
        linger = -0.35f,
        rimFade = 2.20f,
        pull = 14.4f,
        inhale = 33.6f,
        gatherGlow = 0f,
        gatherDots = 0f,
        amplitude = 20.4f,
        lensWidth = 90f,
        aberration = 0f,
        swell = 13.2f,
        blur = 10.8f,
        blurAhead = 54f,
        blurBehind = 144f,
        lead = 78f,
        tail = 180f,
        strength = 0.60f,
        rimWidth = 14f,
        rimUnevenness = 1f,
        rimStrength = 0.60f,
        rimSoftness = 205.8f,
        cornerRadius = 0f,
        rimPulse = 0.6f,
        hairlineWidth = 1.5f,
        hairlineOpacity = 0.9f,
        hairlineWhite = 0.95f,
        hairlineLinger = 0.72f,
        hairlineFade = 2.20f,
        particleCount = 89,
        particleSize = 1.8f,
        particleReach = 90f,
        particleFlight = 18f,
        particleGap = 11f,
        particleLife = 2.85f,
        particleSpread = 0.64f,
      )
    }
    return if (isLightSurface) applyLightSurface(base, isMono = paletteName.equals("Mono", ignoreCase = true)) else base
  }

  /** Light-surface optical adaptation (`colour = 0.6`, `blur = 0.35`, `trail = 0.5`). */
  fun applyLightSurface(style: LiuliSweepWaveStyle, isMono: Boolean = false): LiuliSweepWaveStyle =
    style.copy(
      strength = style.strength * 0.60f,
      rimStrength = style.rimStrength * 0.60f,
      hairlineOpacity = if (isMono) 0f else style.hairlineOpacity * 0.60f,
      gatherGlow = style.gatherGlow * 0.60f,
      blur = style.blur * 0.35f,
      blurBehind = style.blurBehind * 0.50f,
    )

  /** Total wave duration in seconds until the front, rim fade, hairline, and particles settle. */
  fun durationSec(style: LiuliSweepWaveStyle): Float =
    style.anticipation + maxOf(
      style.travel * 0.6f,
      style.linger + style.rimFade,
      style.linger + style.hairlineLinger + style.hairlineFade,
      style.particleLife,
    )

  /** Evaluates the instantaneous wave front state at [progress] (`0..1` of [durationSec]). */
  fun waveFront(
    progress: Float,
    source: LiuliSweepRect,
    widthPt: Float,
    heightPt: Float,
    style: LiuliSweepWaveStyle,
    out: LiuliSweepFrontState = LiuliSweepFrontState(),
  ): LiuliSweepFrontState {
    val dur = durationSec(style)
    val t = progress.coerceIn(0f, 1f) * dur
    val sinceLaunch = t - style.anticipation
    val gathered = smoothstep(0f, max(style.anticipation, 0.001f), t)
    val x = (sinceLaunch / max(style.travel, 0.001f)).coerceIn(0f, 1f)
    val moved = cubicBezier(0.22f, 1f, 0.36f, 1f, x)

    val ring = style.isCenter
    val sideways = style.isHorizontal
    val fullSquash = if (ring) 1f else ArcSquash
    val midX = source.x + source.w * 0.5f
    val midY = source.y + source.h * 0.5f
    val startRadius = min(source.w, source.h) * 0.5f
    val length = if (sideways) source.h else source.w
    val startSpine = if (ring) 0f else max(0f, length * 0.5f - startRadius)
    val turned = if (sideways) (PI * 0.5).toFloat() else 0f
    val opening = smoothstep(0f, 0.45f, moved)

    val cs = cos(turned)
    val sn = sin(turned)
    var reach = 0f
    for (i in 0 until 4) {
      val dx = (if ((i and 1) != 0) widthPt else 0f) - midX
      val dy = (if ((i and 2) != 0) heightPt else 0f) - midY
      reach = max(reach, hypot((cs * dx + sn * dy) * fullSquash, -sn * dx + cs * dy))
    }
    val crossed = reach + (style.swell + CoverZone) * fullSquash
    val settling = 1f - smoothstep(SettleStart, SettleEnd, x)
    val launchRadius = startRadius + max(style.launchGap, 0f)
    val radius = if (sinceLaunch < 0f) {
      launchRadius + style.inhale * (1f - gathered)
    } else {
      launchRadius + (crossed + Overshoot - launchRadius) * moved
    }
    val gatheredGlow = min(GatheredGlow * max(style.gatherGlow, 0f), 1f)
    val clearStart = startRadius - style.rimSoftness
    val clearEnd = reach + (style.rimSoftness + style.swell) * fullSquash

    val rimT = ((sinceLaunch - style.linger) / max(style.rimFade, 0.01f)).coerceIn(0f, 1f)
    val hairT = ((sinceLaunch - style.linger - style.hairlineLinger) / max(style.hairlineFade, 0.01f)).coerceIn(0f, 1f)

    out.ox = midX
    out.oy = midY
    out.tilt = turned
    out.spine = startSpine * (1f - opening)
    out.radius = radius
    out.moved = moved
    out.squash = 1f + (fullSquash - 1f) * smoothstep(0f, 0.5f, moved)
    out.time = t
    out.energy = smoothstep(0f, 0.05f, x) * settling
    out.swell = style.swell * smoothstep(0f, 0.3f, moved)
    out.gravity = style.pull * gathered * (1f - smoothstep(0f, ReleaseDuration, sinceLaunch))
    out.glow = if (sinceLaunch < 0f) {
      gatheredGlow * gathered
    } else {
      (gatheredGlow + (1f - gatheredGlow) * smoothstep(0f, 0.07f, x)) * settling
    }
    out.clearRadius = clearStart + (clearEnd - clearStart) * cubicBezier(0.42f, 0f, 0.58f, 1f, rimT)
    out.hairClearRadius = clearStart + (clearEnd - clearStart) * cubicBezier(0.42f, 0f, 0.58f, 1f, hairT)
    out.rim = style.rimStrength * smoothstep(0f, 0.1f, x) * (1f - smoothstep(0.9f, 1f, t / max(dur, 0.001f)))
    out.sparkle = smoothstep(0f, max(style.anticipation, 0.001f) * 0.35f, t)
    out.flying = max(sinceLaunch, 0f)
    out.launched = sinceLaunch > 0f
    out.ring = ring
    out.sideways = sideways
    out.hold = if (ring) startRadius else 0f
    return out
  }

  /** Computes the 7 organic traveling perimeter lumps (`center, length, depth` × 7 = 21 floats). */
  fun fillRimLumps(
    time: Float,
    widthPt: Float,
    heightPt: Float,
    cornerRadius: Float,
    pulse: Float,
    out: FloatArray,
  ) {
    val ex = max(widthPt * 0.5f - cornerRadius, 0f)
    val ey = max(heightPt * 0.5f - cornerRadius, 0f)
    val perimeter = 4f * (ex + ey + 0.5f * PI.toFloat() * cornerRadius)
    for (i in 0 until RimLumpCount) {
      val a = hash01(i * 12.9898f + 1.3f)
      val b = hash01(i * 78.233f + 4.1f)
      val c = hash01(i * 39.425f + 2.7f)
      val centre = (perimeter * (i + 0.35f * a)) / RimLumpCount + time * (-22f + 44f * b) * (1f + 2f * pulse)
      val length = (perimeter / RimLumpCount) * (0.2f + 0.25f * c)
      val breath = (0.25f + 0.3f * pulse) * sin(time * (1.1f + 1.2f * a) * (1f + pulse) + i * 2.4f)
      out[i * 3] = centre
      out[i * 3 + 1] = length
      out[i * 3 + 2] = (0.2f + 2.6f * b) * (1f + breath)
    }
  }

  /** Generates the deterministic particle ensemble for [style]. */
  fun makeParticles(style: LiuliSweepWaveStyle): List<LiuliSweepParticle> {
    val count = style.particleCount.coerceAtLeast(0)
    return List(count) { k ->
      val i = k + 1
      fun scatter(step: Float): Float = (i * step) % 1f
      val small = scatter(0.5497004779f)
      LiuliSweepParticle(
        index = i,
        column = (scatter(0.7548776662f) * 2f - 1f) * 0.92f,
        heading = scatter(0.7548776662f) * (2.0 * PI).toFloat(),
        pace = 0.35f + 0.72f * sqrt(scatter(0.8191725134f)),
        drift = 15f + 50f * scatter(0.6710436067f),
        sway = 3f + 11f * scatter(0.4142135624f),
        swayRate = 2.5f + 3.5f * scatter(0.7320508076f),
        twinkleRate = 8f + 12f * scatter(0.2360679775f),
        phase = scatter(0.6180339887f) * (2.0 * PI).toFloat(),
        life = style.particleLife * (0.4f + 0.6f * scatter(0.6457513111f)),
        size = style.particleSize * (0.55f + 0.45f * small * small),
        brightness = 0.3f + 0.7f * scatter(0.6055512755f),
        hop = 0.16f + 0.14f * scatter(0.1231056256f),
        hopOffset = scatter(0.472135955f),
      )
    }
  }

  /** Evaluates a single particle's `(xPt, yPt, alpha)` at the current [front] state. */
  fun particleAt(
    p: LiuliSweepParticle,
    front: LiuliSweepFrontState,
    source: LiuliSweepRect,
    style: LiuliSweepWaveStyle,
    out: FloatArray,
  ) {
    val twinkle = 0.5f + 0.5f * sin(front.time * p.twinkleRate + p.phase)
    val glint = p.brightness * (0.7f + 0.3f * twinkle)
    val spread = style.particleSpread.coerceIn(0f, 1f)
    val midX = source.x + source.w * 0.5f
    val midY = source.y + source.h * 0.5f

    if (!front.launched) {
      val hops = front.time / p.hop + p.hopOffset
      val count = floor(hops).toInt()
      val along = hops - count
      val hopping = smoothstep(0f, 0.25f, along) * (1f - smoothstep(0.55f, 1f, along))
      val ending = 1f - smoothstep(style.anticipation * 0.75f, style.anticipation, front.time)
      val alpha = front.sparkle * hopping * ending * glint * style.gatherDots
      if (front.ring) {
        val angle = particleHash(p.index, count, 1) * (2.0 * PI).toFloat()
        val nearest = min(source.w, source.h) * 0.5f + style.particleGap + style.particleFlight
        val away = nearest + max(style.particleReach - nearest, 0f) * particleHash(p.index, count, 2)
        val d = away - style.particleFlight * along * along
        out[0] = midX + cos(angle) * d
        out[1] = midY + sin(angle) * d
        out[2] = alpha
        return
      }
      val half = (if (front.sideways) source.h else source.w) * 0.5f
      val face = (if (front.sideways) source.w else source.h) * 0.5f
      val x = (particleHash(p.index, count, 1) * 2f - 1f) * (half + 24f)
      val nearest = style.particleGap + style.particleFlight
      val away = nearest + max(style.particleReach - nearest, 0f) * particleHash(p.index, count, 2)
      val corner = min(source.w, source.h) * 0.5f
      val far = face + away
      val landing = x.coerceIn(-half + corner, half - corner)
      val startX = if (front.sideways) midX + far else midX + x
      val startY = if (front.sideways) midY + x else midY - far
      val dx = (if (front.sideways) midX + face else midX + landing) - startX
      val dy = (if (front.sideways) midY + landing else midY - face) - startY
      val len = max(hypot(dx, dy), 1f)
      val travelled = style.particleFlight * along * along
      out[0] = startX + (dx / len) * travelled
      out[1] = startY + (dy / len) * travelled
      out[2] = alpha
      return
    }

    val burning = 1f - smoothstep(p.life * 0.55f, p.life, front.flying)
    val alpha = burning * glint
    val swaying = p.sway * sin(p.swayRate * front.flying + p.phase) * min(front.flying / 0.25f, 1f)
    if (front.ring) {
      val edge = min(source.w, source.h) * 0.5f
      val d = edge + ((front.radius - edge) * p.pace + p.drift * front.flying) * spread
      val dx = cos(p.heading)
      val dy = sin(p.heading)
      out[0] = front.ox + dx * d - dy * swaying
      out[1] = front.oy + dy * d + dx * swaying
      out[2] = alpha
      return
    }
    val start = min(source.w, source.h) * 0.5f
    val widening = 1f + 0.22f * front.moved * p.pace * spread
    val xx = (p.column * (if (front.sideways) source.h else source.w) * 0.5f) * widening + swaying
    val h = (start + (front.radius - start) * p.pace * spread) * (1f - 0.30f * p.column * p.column) + p.drift * front.flying * spread
    val cs = cos(front.tilt)
    val sn = sin(front.tilt)
    out[0] = front.ox + cs * xx + sn * h
    out[1] = front.oy + sn * xx - cs * h
    out[2] = alpha
  }

  /** Converts an sRGB [Color] to OKLab `(L, a, b)`. */
  fun colorToOklab(color: Color): FloatArray {
    fun lin(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    val r = lin(color.red)
    val g = lin(color.green)
    val b = lin(color.blue)
    val l = cbrt((0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)).toFloat()
    val m = cbrt((0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)).toFloat()
    val s = cbrt((0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)).toFloat()
    return floatArrayOf(
      0.2104542553f * l + 0.793617785f * m - 0.0040720468f * s,
      1.9779984951f * l - 2.428592205f * m + 0.4505937099f * s,
      0.0259040371f * l + 0.7827717662f * m - 0.808675766f * s,
    )
  }

  /** Expands a 4-stop [LiuliSweepPalette] into 7 cyclic OKLab stops + ahead/behind fringes. */
  internal fun expandPaletteOklab(
    palette: LiuliSweepPalette,
    isLightSurface: Boolean,
  ): Triple<FloatArray, FloatArray, FloatArray> {
    fun mixColor(a: Color, b: Color, t: Float): Color = Color(
      red = a.red + (b.red - a.red) * t,
      green = a.green + (b.green - a.green) * t,
      blue = a.blue + (b.blue - a.blue) * t,
      alpha = 1f,
    )
    // On light surfaces, avoid milky pale-white fringes (use vivid/light mid tones).
    val deep = palette.deep
    val vivid = palette.vivid
    val light = if (isLightSurface && palette.name == "Mono") Color(0xFF969AA2) else palette.light
    val pale = if (isLightSurface) {
      if (palette.name == "Mono") Color(0xFFAEB2BA) else mixColor(vivid, palette.pale, 0.35f)
    } else {
      palette.pale
    }

    val stops = listOf(
      vivid,
      light,
      deep,
      pale,
      vivid,
      mixColor(light, pale, 0.5f),
      mixColor(vivid, deep, 0.5f),
    )
    val palArray = FloatArray(21)
    stops.forEachIndexed { idx, color ->
      val lab = colorToOklab(color)
      palArray[idx * 3] = lab[0]
      palArray[idx * 3 + 1] = lab[1]
      palArray[idx * 3 + 2] = lab[2]
    }
    val aheadLab = colorToOklab(if (isLightSurface) vivid else pale)
    val behindLab = colorToOklab(deep)
    return Triple(palArray, aheadLab, behindLab)
  }

  /** Computes scale factor `k` normalizing wave geometry across cards and full phone screens. */
  internal fun logicalScaleFactor(widthDp: Float, heightDp: Float): Float =
    sqrt((widthDp * heightDp) / PhoneReferenceArea).coerceIn(0.45f, 2.2f)

  private fun hash01(v: Float): Float {
    val s = sin(v.toDouble()) * 43758.5453
    return (s - floor(s)).toFloat()
  }

  private fun particleHash(i: Int, n: Int, salt: Int): Float =
    hash01(i * 12.9898f + n * 78.233f + salt * 37.719f)
}

/**
 * Controller for triggering full-area Distortion Waves inside a [LiuliSweepHost].
 */
@Stable
class LiuliSweepState {
  var phase by mutableStateOf(LiuliSweepPhase.Idle)
    private set

  var from by mutableStateOf(LiuliSweepFrom.Top)
    private set

  var palette by mutableStateOf(LiuliSweepDefaults.Kit)
    private set

  var originFraction by mutableStateOf(Offset(0.5f, 0.5f))
    private set

  var originSizeDp by mutableStateOf(Size(58f, 58f))
    private set

  var gatherAmount by mutableFloatStateOf(0f)
    private set

  /** Normalized `0..1` timeline progress across the entire Distortion Waves duration. */
  var sweepProgress by mutableFloatStateOf(0f)
    private set

  internal var hostBoundsInRoot: Rect = Rect.Zero

  val isRunning: Boolean get() = phase != LiuliSweepPhase.Idle

  /**
   * Maps a trigger element's root-window [elementBoundsInRoot] into `(originFraction, originSizeDp)`
   * relative to the currently attached [LiuliSweepHost].
   */
  fun originFromRootRect(elementBoundsInRoot: Rect, density: Density): Pair<Offset, Size> {
    val host = hostBoundsInRoot
    if (host.width <= 1f || host.height <= 1f || elementBoundsInRoot == Rect.Zero) {
      return Offset(0.5f, 0.5f) to Size(58f, 58f)
    }
    val fx = ((elementBoundsInRoot.center.x - host.left) / host.width).coerceIn(0f, 1f)
    val fy = ((elementBoundsInRoot.center.y - host.top) / host.height).coerceIn(0f, 1f)
    val wDp = (elementBoundsInRoot.width / density.density).coerceAtLeast(36f)
    val hDp = (elementBoundsInRoot.height / density.density).coerceAtLeast(36f)
    return Offset(fx, fy) to Size(wDp, hDp)
  }

  /**
   * Runs an optional async [work] step, then launches the Distortion Waves shader & particles:
   * during anticipation the surface leans inward toward the wave source, [onChange] turns the
   * content right as the wave front launches, and the organic color/refraction wave sweeps across.
   *
   * Returns `false` if a sweep is already active. Under [reduceMotion], skips animations and
   * invokes [onChange] once [work] completes.
   */
  suspend fun sweep(
    from: LiuliSweepFrom = LiuliSweepFrom.Top,
    palette: LiuliSweepPalette = LiuliSweepDefaults.Kit,
    originFraction: Offset = Offset(0.5f, 0.5f),
    originSizeDp: Size = Size(58f, 58f),
    reduceMotion: Boolean = false,
    work: (suspend () -> Unit)? = null,
    onChange: () -> Unit,
  ): Boolean {
    if (isRunning) return false
    this.from = from
    this.palette = palette
    this.originFraction = originFraction
    this.originSizeDp = originSizeDp

    if (reduceMotion) {
      work?.invoke()
      onChange()
      return true
    }

    phase = LiuliSweepPhase.Gathering
    sweepProgress = 0f
    gatherAmount = 0f

    try {
      work?.invoke()
    } catch (t: Throwable) {
      gatherAmount = 0f
      sweepProgress = 0f
      phase = LiuliSweepPhase.Idle
      throw t
    }

    val style = LiuliSweepDefaults.defaultStyle(from)
    val totalSec = LiuliSweepDefaults.durationSec(style)
    val launchProgress = (style.anticipation / totalSec).coerceIn(0.02f, 0.4f)

    phase = LiuliSweepPhase.Sweeping
    var changed = false
    var startNs = 0L

    try {
      while (true) {
        var done = false
        withFrameNanos { frameNs ->
          if (startNs == 0L) startNs = frameNs
          val elapsedSec = (frameNs - startNs) / 1_000_000_000f
          val p = (elapsedSec / totalSec).coerceIn(0f, 1f)
          sweepProgress = p
          gatherAmount = if (p < launchProgress) {
            LiuliSweepDefaults.smoothstep(0f, launchProgress, p)
          } else {
            (1f - LiuliSweepDefaults.smoothstep(launchProgress, (launchProgress + 0.12f).coerceAtMost(1f), p))
          }
          if (!changed && p >= launchProgress) {
            changed = true
            onChange()
          }
          if (p >= 1f) done = true
        }
        if (done) break
      }
      if (!changed) onChange()
    } finally {
      gatherAmount = 0f
      sweepProgress = 0f
      phase = LiuliSweepPhase.Idle
    }
    return true
  }
}

@Composable
fun rememberLiuliSweepState(): LiuliSweepState = remember { LiuliSweepState() }

val LocalLiuliSweepState = compositionLocalOf<LiuliSweepState?> { null }

/**
 * Container hosting full-area Liquid Glass Distortion Waves (`TURN`).
 *
 * On Android 13+ (API 33+), drives the live GPU AGSL [LiuliSweepEffect] directly over [content]
 * (real-time wave lens displacement, 5-tap prism chromatic aberration, progressive crest blur,
 * OKLab color band, 7-lump undulating perimeter rim glow, and shimmering hairline) paired with
 * twinkling particles. On older API levels, renders a matching timeline-driven Canvas wave.
 * Zero rendering cost when [LiuliSweepState.phase] is [LiuliSweepPhase.Idle].
 */
@Composable
fun LiuliSweepHost(
  state: LiuliSweepState,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LocalLiuliAccessibility.current
  val density = LocalDensity.current
  val isLightSurface = !colors.isDark

  var hostSizePx by remember { mutableStateOf(IntSize.Zero) }
  val isWaveActive = state.phase == LiuliSweepPhase.Sweeping && !a11y.reduceMotion && hostSizePx.width > 4 && hostSizePx.height > 4

  val style = remember(state.from, isLightSurface, state.palette.name) {
    LiuliSweepDefaults.defaultStyle(state.from, isLightSurface = isLightSurface, paletteName = state.palette.name)
  }
  val particles = remember(style) { LiuliSweepDefaults.makeParticles(style) }
  val oklabPalette = remember(state.palette, isLightSurface) {
    LiuliSweepDefaults.expandPaletteOklab(state.palette, isLightSurface)
  }
  val frontState = remember { LiuliSweepFrontState() }
  val rimLumps = remember { FloatArray(LiuliSweepDefaults.RimLumpCount * 3) }
  val spotScratch = remember { FloatArray(3) }

  // Compute current frame's wave geometry once for both AGSL RenderEffect and particle overlay.
  val widthDp = hostSizePx.width / density.density
  val heightDp = hostSizePx.height / density.density
  val k = LiuliSweepDefaults.logicalScaleFactor(widthDp.coerceAtLeast(1f), heightDp.coerceAtLeast(1f))
  val widthPt = (widthDp / k).coerceAtLeast(1f)
  val heightPt = (heightDp / k).coerceAtLeast(1f)
  val flipX = state.from == LiuliSweepFrom.Right
  val flipY = state.from == LiuliSweepFrom.Top

  val sourceRect = if (isWaveActive) {
    when (state.from) {
      LiuliSweepFrom.Center -> {
        val rawX = widthPt * state.originFraction.x
        val rawY = heightPt * state.originFraction.y
        val px = if (flipX) widthPt - rawX else rawX
        val py = if (flipY) heightPt - rawY else rawY
        val sw = (state.originSizeDp.width / k).coerceIn(36f, widthPt * 0.55f)
        val sh = (state.originSizeDp.height / k).coerceIn(36f, heightPt * 0.55f)
        LiuliSweepRect(px - sw * 0.5f, py - sh * 0.5f, sw, sh)
      }

      LiuliSweepFrom.Left, LiuliSweepFrom.Right -> {
        val long = (heightPt - 48f).coerceAtLeast(40f)
        LiuliSweepRect(-20f, (heightPt - long) * 0.5f, 40f, long)
      }

      LiuliSweepFrom.Top, LiuliSweepFrom.Bottom -> {
        val long = (widthPt - 48f).coerceAtLeast(40f)
        LiuliSweepRect((widthPt - long) * 0.5f, heightPt - 20f, long, 40f)
      }
    }
  } else {
    LiuliSweepRect(0f, 0f, 58f, 58f)
  }

  val agslRenderEffect = if (isWaveActive) {
    LiuliSweepDefaults.waveFront(
      progress = state.sweepProgress,
      source = sourceRect,
      widthPt = widthPt,
      heightPt = heightPt,
      style = style,
      out = frontState,
    )
    LiuliSweepDefaults.fillRimLumps(
      time = frontState.time,
      widthPt = widthPt,
      heightPt = heightPt,
      cornerRadius = style.cornerRadius,
      pulse = style.rimPulse,
      out = rimLumps,
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val sqrtK = sqrt(k).coerceAtLeast(0.7f)
      LiuliSweepEffect.create(
        LiuliSweepShaderParams(
          widthPx = hostSizePx.width.toFloat(),
          heightPx = hostSizePx.height.toFloat(),
          widthPt = widthPt,
          heightPt = heightPt,
          flipX = flipX,
          flipY = flipY,
          ox = frontState.ox,
          oy = frontState.oy,
          spine = frontState.spine,
          radius = frontState.radius,
          squash = frontState.squash,
          time = frontState.time,
          energy = frontState.energy,
          swell = frontState.swell,
          gravity = frontState.gravity,
          glow = frontState.glow,
          clearRadius = frontState.clearRadius,
          rim = frontState.rim,
          tilt = frontState.tilt,
          isRing = frontState.ring,
          hold = frontState.hold,
          hairClearRadius = frontState.hairClearRadius,
          amplitude = style.amplitude,
          lensWidth = style.lensWidth,
          aberration = style.aberration,
          blur = style.blur,
          blurAhead = style.blurAhead,
          blurBehind = style.blurBehind,
          lead = style.lead,
          tail = style.tail,
          strength = style.strength,
          rimWidth = style.rimWidth,
          rimSoftness = style.rimSoftness,
          cornerRadius = style.cornerRadius,
          rimUnevenness = style.rimUnevenness,
          rimPulse = style.rimPulse,
          hairlineWidth = style.hairlineWidth / sqrtK,
          hairlineOpacity = style.hairlineOpacity,
          hairlineWhite = style.hairlineWhite,
          isLightSurface = isLightSurface,
          paletteOklab = oklabPalette.first,
          aheadOklab = oklabPalette.second,
          behindOklab = oklabPalette.third,
          rimLumps = rimLumps,
        ),
      )
    } else {
      null
    }
  } else {
    null
  }

  CompositionLocalProvider(LocalLiuliSweepState provides state) {
    Box(
      modifier = modifier
        .clipToBounds()
        .onGloballyPositioned { coords ->
          state.hostBoundsInRoot = coords.boundsInRoot()
        }
        .onSizeChanged { hostSizePx = it },
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            renderEffect = agslRenderEffect
          },
        content = content,
      )

      if (isWaveActive) {
        if (agslRenderEffect == null) {
          // API 26-32 fallback wave overlay driven by the exact same waveFront timeline.
          SweepFallbackWaveOverlay(
            state = state,
            front = frontState,
            isLightSurface = isLightSurface,
            modifier = Modifier.matchParentSize(),
          )
        }

        // Twinkling particles pass (near-black on light surfaces, crisp white on dark surfaces).
        val particleColor = if (isLightSurface) Color(0xFF0D0D0D) else Color.White
        val pxPerPtX = hostSizePx.width / widthPt
        val pxPerPtY = hostSizePx.height / heightPt
        val sizeScale = (pxPerPtX / sqrt(k).coerceAtLeast(0.7f))

        Canvas(modifier = Modifier.matchParentSize()) {
          // Touch state.sweepProgress so Canvas redraws on every animation frame.
          val progressRead = state.sweepProgress
          if (progressRead < 0f) return@Canvas
          for (i in particles.indices) {
            val particle = particles[i]
            LiuliSweepDefaults.particleAt(particle, frontState, sourceRect, style, spotScratch)
            val a = spotScratch[2]
            if (a <= 0.01f) continue
            val ptX = if (flipX) widthPt - spotScratch[0] else spotScratch[0]
            val ptY = if (flipY) heightPt - spotScratch[1] else spotScratch[1]
            val sx = ptX * pxPerPtX
            val sy = ptY * pxPerPtY
            if (sx < -8f || sx > size.width + 8f || sy < -8f || sy > size.height + 8f) continue
            val rad = (particle.size * sizeScale * 0.55f).coerceIn(1.2f, 5.5f)
            drawCircle(
              color = particleColor.copy(alpha = a.coerceIn(0f, 1f)),
              radius = rad,
              center = Offset(sx, sy),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SweepFallbackWaveOverlay(
  state: LiuliSweepState,
  front: LiuliSweepFrontState,
  isLightSurface: Boolean,
  modifier: Modifier = Modifier,
) {
  val palette = state.palette
  val glow = front.glow * if (isLightSurface) 0.55f else 0.90f
  val k = state.sweepProgress
  val travel = LiuliSweepDefaults.travelProgress(k)
  val blend = if (isLightSurface) BlendMode.SrcOver else BlendMode.Screen

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f || glow <= 0.005f) return@Canvas

    if (state.from == LiuliSweepFrom.Center) {
      val cx = w * state.originFraction.x
      val cy = h * state.originFraction.y
      val maxR = hypot(max(cx, w - cx), max(cy, h - cy)) * 1.15f
      val currentR = maxR * (0.06f + 0.98f * travel)
      val bandThick = (max(w, h) * 0.28f).coerceAtLeast(96f)
      val innerRatio = ((currentR - bandThick) / max(currentR, 1f)).coerceIn(0f, 0.92f)

      if (currentR > 2f) {
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0f to Color.Transparent,
              innerRatio to Color.Transparent,
              (innerRatio + (1f - innerRatio) * 0.28f) to palette.deep.copy(alpha = 0.52f * glow),
              (innerRatio + (1f - innerRatio) * 0.62f) to palette.vivid.copy(alpha = 0.78f * glow),
              (innerRatio + (1f - innerRatio) * 0.88f) to palette.light.copy(alpha = 0.72f * glow),
              1f to Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = currentR,
          ),
          radius = currentR,
          center = Offset(cx, cy),
          blendMode = blend,
        )
      }
    } else {
      val vertical = state.from == LiuliSweepFrom.Top || state.from == LiuliSweepFrom.Bottom
      val axisLen = if (vertical) h else w
      val crossLen = if (vertical) w else h
      val wakeLen = axisLen * 0.42f
      val frontPos = -wakeLen * 0.15f + (axisLen + wakeLen * 1.15f) * travel
      val startCoord = when (state.from) {
        LiuliSweepFrom.Top, LiuliSweepFrom.Left -> frontPos - wakeLen
        LiuliSweepFrom.Bottom, LiuliSweepFrom.Right -> axisLen - frontPos + wakeLen
        LiuliSweepFrom.Center -> 0f
      }
      val endCoord = when (state.from) {
        LiuliSweepFrom.Top, LiuliSweepFrom.Left -> frontPos
        LiuliSweepFrom.Bottom, LiuliSweepFrom.Right -> axisLen - frontPos
        LiuliSweepFrom.Center -> 0f
      }

      val stops = arrayOf(
        0f to Color.Transparent,
        0.24f to palette.deep.copy(alpha = 0.48f * glow),
        0.58f to palette.vivid.copy(alpha = 0.75f * glow),
        0.86f to palette.light.copy(alpha = 0.70f * glow),
        1f to Color.Transparent,
      )
      val brush = if (vertical) {
        Brush.verticalGradient(colorStops = stops, startY = startCoord, endY = endCoord)
      } else {
        Brush.horizontalGradient(colorStops = stops, startX = startCoord, endX = endCoord)
      }
      drawRect(brush = brush, blendMode = blend)

      val bow = axisLen * 0.08f
      val ridge = Path()
      for (i in 0..20) {
        val u = i / 20f
        val par = (u - 0.5f) * 2f
        val trail = bow * par * par
        val pos = when (state.from) {
          LiuliSweepFrom.Top, LiuliSweepFrom.Left -> endCoord - trail
          LiuliSweepFrom.Bottom, LiuliSweepFrom.Right -> endCoord + trail
          LiuliSweepFrom.Center -> endCoord
        }
        val x = if (vertical) u * crossLen else pos
        val y = if (vertical) pos else u * crossLen
        if (i == 0) ridge.moveTo(x, y) else ridge.lineTo(x, y)
      }
      drawPath(
        path = ridge,
        color = palette.pale.copy(alpha = 0.70f * glow),
        style = Stroke(width = 4f, cap = StrokeCap.Round),
        blendMode = blend,
      )
    }
  }
}

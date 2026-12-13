package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Origin of a [LiuliSweepHost] page-turn wave.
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
 * Presets and glimm/wave mathematical curves for [LiuliSweepHost] (`TURN`).
 */
object LiuliSweepDefaults {
  const val GatherDurationMs: Int = 280
  const val SweepDurationMs: Int = 1150
  const val TravelPower: Float = 2.4f
  const val FadePower: Float = 1.2f

  val Kit = LiuliSweepPalette("Kit", Color(0xFF35D6F2), Color(0xFF2F7DFF), Color(0xFF5A4BFF), Color(0xFF9A4DFF))
  val Green = LiuliSweepPalette("Green", Color(0xFF0D4D1E), Color(0xFF3FAE2A), Color(0xFF86D44A), Color(0xFFE4F5DC))
  val Ocean = LiuliSweepPalette("Ocean", Color(0xFF18C8FF), Color(0xFF2F6BFF), Color(0xFF5B3DFF), Color(0xFF19E0C4))
  val Sunset = LiuliSweepPalette("Sunset", Color(0xFFFFC233), Color(0xFFFF7A2F), Color(0xFFFF3D6E), Color(0xFFB45CFF))
  val Candy = LiuliSweepPalette("Candy", Color(0xFFFF5AC8), Color(0xFFFFC233), Color(0xFF30D5FF), Color(0xFF8A5CFF))
  val Mono = LiuliSweepPalette("Mono", Color(0xFFF0F0F5), Color(0xFFB9BCC8), Color(0xFFF0F0F5), Color(0xFF8F93A3))

  val Presets: List<LiuliSweepPalette> = listOf(Kit, Green, Ocean, Sunset, Candy, Mono)

  /** glimm travel curve: `1 - (1 - k)^2.4` — fast initial crest, graceful trailing finish. */
  fun travelProgress(k: Float): Float {
    val clamped = k.coerceIn(0f, 1f)
    return 1f - (1f - clamped).pow(TravelPower)
  }

  /** glimm fade curve: `(1 - k)^1.2` — bright peak on launch, clean dissolve at end. */
  fun fadeAlpha(k: Float): Float {
    val clamped = k.coerceIn(0f, 1f)
    return (1f - clamped).pow(FadePower)
  }
}

/**
 * Controller for triggering page-turn waves inside a [LiuliSweepHost].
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

  var gatherAmount by mutableFloatStateOf(0f)
    private set

  var sweepProgress by mutableFloatStateOf(0f)
    private set

  val isRunning: Boolean get() = phase != LiuliSweepPhase.Idle

  /**
   * Runs an optional async [work] step while leaning the page inward, invokes [onChange] to turn
   * the page behind the wave, and sweeps the 4-color luminous crest across the host.
   *
   * Returns `false` if a sweep is already active. Under [reduceMotion], skips animations and
   * invokes [onChange] once [work] completes.
   */
  suspend fun sweep(
    from: LiuliSweepFrom = LiuliSweepFrom.Top,
    palette: LiuliSweepPalette = LiuliSweepDefaults.Kit,
    originFraction: Offset = Offset(0.5f, 0.5f),
    reduceMotion: Boolean = false,
    work: (suspend () -> Unit)? = null,
    onChange: () -> Unit,
  ): Boolean {
    if (isRunning) return false
    this.from = from
    this.palette = palette
    this.originFraction = originFraction

    if (reduceMotion) {
      work?.invoke()
      onChange()
      return true
    }

    phase = LiuliSweepPhase.Gathering
    sweepProgress = 0f

    val gatherAnim = Animatable(0f)
    try {
      coroutineScope {
        val animJob = launch {
          gatherAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(LiuliSweepDefaults.GatherDurationMs, easing = LinearEasing),
          ) {
            gatherAmount = value
          }
        }
        val workJob = launch {
          work?.invoke() ?: delay(160L)
        }
        animJob.join()
        workJob.join()
      }
    } catch (t: Throwable) {
      // If `work` fails, release the lean without turning the page.
      gatherAmount = 0f
      phase = LiuliSweepPhase.Idle
      throw t
    }

    // Turn the page behind the wave crest as it launches.
    onChange()
    phase = LiuliSweepPhase.Sweeping

    val waveAnim = Animatable(0f)
    val releaseAnim = Animatable(gatherAmount)
    coroutineScope {
      launch {
        releaseAnim.animateTo(0f, tween(340)) {
          gatherAmount = value
        }
      }
      launch {
        waveAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(LiuliSweepDefaults.SweepDurationMs, easing = LinearEasing),
        ) {
          sweepProgress = value
        }
      }
    }

    gatherAmount = 0f
    sweepProgress = 0f
    phase = LiuliSweepPhase.Idle
    return true
  }
}

@Composable
fun rememberLiuliSweepState(): LiuliSweepState = remember { LiuliSweepState() }

val LocalLiuliSweepState = compositionLocalOf<LiuliSweepState?> { null }

/**
 * Container hosting full-area Liquid Glass Sweep page-turn waves (`TURN`), aligned with `GlassSweep`.
 *
 * Wrap any page or interactive stage in [LiuliSweepHost] and invoke [LiuliSweepState.sweep] from a
 * button, `LiuliActionButton`, or `LiuliSlideToConfirm` to draw the page inward, swap state, and
 * sweep a curved 4-color luminous wave (or radial ring from [LiuliSweepFrom.Center]) across it.
 */
@Composable
fun LiuliSweepHost(
  state: LiuliSweepState,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val a11y = LocalLiuliAccessibility.current
  val gather = if (a11y.reduceMotion) 0f else state.gatherAmount
  val leanOrigin = when (state.from) {
    LiuliSweepFrom.Top -> TransformOrigin(0.5f, 0f)
    LiuliSweepFrom.Bottom -> TransformOrigin(0.5f, 1f)
    LiuliSweepFrom.Left -> TransformOrigin(0f, 0.5f)
    LiuliSweepFrom.Right -> TransformOrigin(1f, 0.5f)
    LiuliSweepFrom.Center -> TransformOrigin(state.originFraction.x, state.originFraction.y)
  }

  CompositionLocalProvider(LocalLiuliSweepState provides state) {
    Box(
      modifier = modifier.clipToBounds(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            transformOrigin = leanOrigin
            val scale = 1f - gather * 0.038f
            scaleX = scale
            scaleY = scale
          },
        content = content,
      )

      if (state.phase != LiuliSweepPhase.Idle && !a11y.reduceMotion) {
        SweepWaveOverlay(
          state = state,
          modifier = Modifier.matchParentSize(),
        )
      }
    }
  }
}

@Composable
private fun SweepWaveOverlay(
  state: LiuliSweepState,
  modifier: Modifier = Modifier,
) {
  val k = state.sweepProgress
  val travel = LiuliSweepDefaults.travelProgress(k)
  val fade = if (state.phase == LiuliSweepPhase.Gathering) {
    state.gatherAmount * 0.45f
  } else {
    LiuliSweepDefaults.fadeAlpha(k)
  }
  val palette = state.palette

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f || fade <= 0.005f) return@Canvas

    // Subtle dusk vignette while gathering
    if (state.gatherAmount > 0.01f) {
      drawRect(color = Color.Black.copy(alpha = 0.12f * state.gatherAmount))
    }

    if (state.from == LiuliSweepFrom.Center) {
      val cx = w * state.originFraction.x
      val cy = h * state.originFraction.y
      val maxRadius = hypot(maxOf(cx, w - cx), maxOf(cy, h - cy)) * 1.15f
      val currentRadius = if (state.phase == LiuliSweepPhase.Gathering) {
        maxRadius * 0.08f * state.gatherAmount
      } else {
        maxRadius * (0.08f + 0.96f * travel)
      }
      val bandThick = (maxOf(w, h) * 0.28f).coerceAtLeast(96f)
      val innerRatio = ((currentRadius - bandThick) / currentRadius.coerceAtLeast(1f)).coerceIn(0f, 0.92f)

      if (currentRadius > 2f) {
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0f to Color.Transparent,
              innerRatio to Color.Transparent,
              (innerRatio + (1f - innerRatio) * 0.25f) to palette.deep.copy(alpha = 0.55f * fade),
              (innerRatio + (1f - innerRatio) * 0.58f) to palette.vivid.copy(alpha = 0.80f * fade),
              (innerRatio + (1f - innerRatio) * 0.85f) to palette.light.copy(alpha = 0.78f * fade),
              0.97f to palette.pale.copy(alpha = 0.92f * fade),
              1f to Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = currentRadius,
          ),
          radius = currentRadius,
          center = Offset(cx, cy),
          blendMode = BlendMode.Screen,
        )

        // Bright leading crest ring
        drawCircle(
          color = palette.pale.copy(alpha = 0.85f * fade),
          radius = currentRadius * 0.96f,
          center = Offset(cx, cy),
          style = Stroke(width = 4f),
          blendMode = BlendMode.Screen,
        )

        // Wake light specks along the ring
        val dotCount = 18
        for (i in 0 until dotCount) {
          val ang = (i.toFloat() / dotCount) * (2.0 * PI).toFloat() + k * 0.7f
          val radialFactor = 0.76f + 0.18f * ((i * 37) % 10) / 10f
          val r = currentRadius * radialFactor
          val px = cx + cos(ang) * r
          val py = cy + sin(ang) * r
          drawCircle(
            color = palette.pale.copy(alpha = 0.65f * fade),
            radius = 2.5f + (i % 3) * 1.2f,
            center = Offset(px, py),
            blendMode = BlendMode.Screen,
          )
        }
      }
    } else {
      // Directional wave front (Top / Bottom / Left / Right)
      val vertical = state.from == LiuliSweepFrom.Top || state.from == LiuliSweepFrom.Bottom
      val axisLen = if (vertical) h else w
      val crossLen = if (vertical) w else h
      val wakeLen = axisLen * 0.42f
      val frontPos = if (state.phase == LiuliSweepPhase.Gathering) {
        axisLen * 0.06f * state.gatherAmount
      } else {
        -wakeLen * 0.15f + (axisLen + wakeLen * 1.15f) * travel
      }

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

      val brush = if (vertical) {
        Brush.verticalGradient(
          colorStops = arrayOf(
            0f to Color.Transparent,
            0.22f to palette.deep.copy(alpha = 0.50f * fade),
            0.55f to palette.vivid.copy(alpha = 0.78f * fade),
            0.84f to palette.light.copy(alpha = 0.80f * fade),
            0.96f to palette.pale.copy(alpha = 0.92f * fade),
            1f to Color.Transparent,
          ),
          startY = startCoord,
          endY = endCoord,
        )
      } else {
        Brush.horizontalGradient(
          colorStops = arrayOf(
            0f to Color.Transparent,
            0.22f to palette.deep.copy(alpha = 0.50f * fade),
            0.55f to palette.vivid.copy(alpha = 0.78f * fade),
            0.84f to palette.light.copy(alpha = 0.80f * fade),
            0.96f to palette.pale.copy(alpha = 0.92f * fade),
            1f to Color.Transparent,
          ),
          startX = startCoord,
          endX = endCoord,
        )
      }

      drawRect(brush = brush, blendMode = BlendMode.Screen)

      // Curved luminous leading crest ridge (glimm bow: ends trail center)
      val bow = axisLen * 0.08f
      val ridgePath = Path()
      val steps = 20
      for (i in 0..steps) {
        val u = i.toFloat() / steps
        val par = (u - 0.5f) * 2f // -1..1
        val trail = bow * par * par
        val pos = when (state.from) {
          LiuliSweepFrom.Top, LiuliSweepFrom.Left -> endCoord - trail
          LiuliSweepFrom.Bottom, LiuliSweepFrom.Right -> endCoord + trail
          LiuliSweepFrom.Center -> endCoord
        }
        val x = if (vertical) u * crossLen else pos
        val y = if (vertical) pos else u * crossLen
        if (i == 0) ridgePath.moveTo(x, y) else ridgePath.lineTo(x, y)
      }
      drawPath(
        path = ridgePath,
        color = palette.pale.copy(alpha = 0.82f * fade),
        style = Stroke(width = 4.5f, cap = StrokeCap.Round),
        blendMode = BlendMode.Screen,
      )

      // Subtle wake light particles
      for (i in 0 until 14) {
        val u = ((i * 73 + 17) % 100) / 100f
        val depth = ((i * 41 + 9) % 100) / 100f
        val wakeOffset = wakeLen * (0.08f + 0.55f * depth)
        val pos = when (state.from) {
          LiuliSweepFrom.Top, LiuliSweepFrom.Left -> endCoord - wakeOffset
          LiuliSweepFrom.Bottom, LiuliSweepFrom.Right -> endCoord + wakeOffset
          LiuliSweepFrom.Center -> endCoord
        }
        val px = if (vertical) u * crossLen else pos
        val py = if (vertical) pos else u * crossLen
        drawCircle(
          color = palette.pale.copy(alpha = (1f - depth) * 0.65f * fade),
          radius = 2.2f + (i % 3) * 1.1f,
          center = Offset(px, py),
          blendMode = BlendMode.Screen,
        )
      }
    }
  }
}

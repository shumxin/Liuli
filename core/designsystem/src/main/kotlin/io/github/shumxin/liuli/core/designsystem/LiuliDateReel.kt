package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Which reels [LiuliDateReel] displays.
 */
enum class LiuliDateReelMode {
  DateTime,
  Date,
  Time,
}

/**
 * Immutable local date/time value for [LiuliDateReel] (API 26 safe without java.time desugaring issues).
 */
@Immutable
data class LiuliDateTime(
  val year: Int,
  val month: Int,
  val day: Int,
  val hour: Int = 9,
  val minute: Int = 0,
) : Comparable<LiuliDateTime> {

  override fun compareTo(other: LiuliDateTime): Int {
    if (year != other.year) return year.compareTo(other.year)
    if (month != other.month) return month.compareTo(other.month)
    if (day != other.day) return day.compareTo(other.day)
    if (hour != other.hour) return hour.compareTo(other.hour)
    return minute.compareTo(other.minute)
  }

  /** Clamps [day] into the valid calendar days of [year]/[month]. */
  fun normalized(): LiuliDateTime {
    val safeMonth = month.coerceIn(1, 12)
    val maxDay = LiuliDateReelDefaults.daysInMonth(year, safeMonth)
    return copy(
      month = safeMonth,
      day = day.coerceIn(1, maxDay),
      hour = hour.coerceIn(0, 23),
      minute = minute.coerceIn(0, 59),
    )
  }

  /** Formats as ISO-8601 string (`YYYY-MM-DDTHH:mm`, `YYYY-MM-DD`, or `HH:mm`). */
  fun toIsoString(mode: LiuliDateReelMode): String {
    val date = "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
    val time = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    return when (mode) {
      LiuliDateReelMode.Date -> date
      LiuliDateReelMode.Time -> time
      LiuliDateReelMode.DateTime -> "${date}T$time"
    }
  }

  /** Human-readable display caption for specimen preview and accessibility announcements. */
  fun formatReadable(mode: LiuliDateReelMode, hourCycle: Int = 12): String {
    val monthName = LiuliDateReelDefaults.MonthNames[(month - 1).coerceIn(0, 11)]
    val timeStr = if (hourCycle == 24) {
      "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    } else {
      val h12 = if (hour % 12 == 0) 12 else hour % 12
      val amPm = if (hour < 12) "AM" else "PM"
      "$h12:${minute.toString().padStart(2, '0')} $amPm"
    }
    return when (mode) {
      LiuliDateReelMode.Date -> "$monthName $day, $year"
      LiuliDateReelMode.Time -> timeStr
      LiuliDateReelMode.DateTime -> "$monthName $day, $year · $timeStr"
    }
  }
}

/**
 * Projected 3D drum transform for a single row offset from the selection band.
 */
@Immutable
data class LiuliDrumProjection(
  val visible: Boolean,
  val offsetYPx: Float,
  val scaleX: Float,
  val scaleY: Float,
  val alpha: Float,
)

/**
 * Mutable analytical spring state for one reel column (frame-rate independent closed-form step).
 */
class LiuliReelSpringState(
  var x: Float = 0f,
  var v: Float = 0f,
)

/**
 * Spec tokens and pure drum kinematics for [LiuliDateReel] (`SPIN`).
 *
 * Calibrated directly to the cylindrical drum physics:
 * - Drum geometry: `36dp` row, `20°` per row, `3.36`-row radius (`241.92dp` diameter), `4R`
 *   perspective depth, `cos^1.5` angular fade, `±5` visible node slots.
 * - Drag & flick: `42dp` arc per row, `e^(-3t)` exponential friction glide landing exactly on an
 *   entry (`rate ∈ (1, 8)`), rubber-band stretch (`limit = 3` rows, `resistance = 0.5`) past ends.
 * - Springs: release/tap settle (`ω = 17.5, ζ = 1.04`) and softer programmatic set
 *   (`ω = 12.75, ζ = 1.04`) with `70ms` stagger across changed wheels.
 * - Intro wave: each wheel fades in over `360ms` (`order × 70ms` stagger) and begins gliding from
 *   `6 + order` rows back `120ms` after its fade begins.
 */
object LiuliDateReelDefaults {
  val RowHeight: Dp = 36.dp
  const val DrumRadiusRows: Float = 3.36f
  val VisibleHeight: Dp = (2f * DrumRadiusRows * 36f).dp
  val BandCornerRadius: Dp = 12.dp
  val DragPxPerRow: Dp = 42.dp
  const val AnglePerRowRad: Float = (20.0 * PI / 180.0).toFloat()
  const val PerspectiveDepthRadii: Float = 4.0f
  const val FadeExponent: Float = 1.5f
  const val Friction: Float = 3.0f
  const val ReleaseOmega: Float = 17.5f
  const val ReleaseZeta: Float = 1.04f
  const val SetOmega: Float = 12.75f
  const val SetZeta: Float = 1.04f
  const val StretchLimitRows: Float = 3.0f
  const val StretchResistance: Float = 0.5f
  const val StaggerMs: Long = 70L
  const val StaggerSec: Float = 0.07f
  const val IntroRows: Int = 6
  const val RevealDurationMs: Int = 360
  const val RevealTurnDelaySec: Float = 0.12f
  const val VisibleSideSlots: Int = 5

  val MonthNames: List<String> = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
  )

  fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
    else -> 31
  }

  fun floorMod(a: Int, n: Int): Int = ((a % n) + n) % n

  /** Rubber-band stretch past bounded reel ends (`limit = 3` rows, `resistance = 0.5`). */
  fun rubberBand(
    overshoot: Float,
    limit: Float = StretchLimitRows,
    resistance: Float = StretchResistance,
  ): Float {
    if (limit <= 0f) return 0f
    val d = abs(overshoot)
    val s = sign(overshoot)
    return s * (limit * (1f - 1f / (1f + d * resistance / limit)))
  }

  /** Computes the cylindrical drum projection (`translateY`, perspective `scaleX/scaleY`, `cos^1.5` opacity). */
  fun drumProjection(rowOffset: Float, rowHeightPx: Float): LiuliDrumProjection {
    val theta = rowOffset * AnglePerRowRad
    val halfPi = (PI / 2.0).toFloat() - 1e-3f
    if (abs(theta) >= halfPi) {
      return LiuliDrumProjection(false, 0f, 0f, 0f, 0f)
    }
    val r = DrumRadiusRows * rowHeightPx
    val d = PerspectiveDepthRadii * r
    val cosT = cos(theta)
    val sinT = sin(theta)
    val p = d / (d + r * (1f - cosT))
    return LiuliDrumProjection(
      visible = true,
      offsetYPx = r * sinT,
      scaleX = p,
      scaleY = p * cosT,
      alpha = cosT.coerceIn(0f, 1f).pow(FadeExponent),
    )
  }

  /** Inverse cylindrical projection: converts a vertical tap offset from band center into row delta. */
  fun tapOffsetToRows(offsetFromCenterPx: Float, rowHeightPx: Float): Float {
    val r = (DrumRadiusRows * rowHeightPx).coerceAtLeast(1f)
    val y = (offsetFromCenterPx / r).coerceIn(-1f, 1f)
    return asin(y) / AnglePerRowRad
  }

  /** Starting row offset for the intro roll-in wave (`to - (6 + order)`, bounded reels fall back to opposite end). */
  fun introStartRow(target: Int, count: Int, cyclic: Boolean, order: Int): Float {
    var from = target - IntroRows - order
    if (!cyclic && from < 0) {
      from = when {
        target + IntroRows + order < count -> target + IntroRows + order
        target == 0 -> min(count - 1, 1)
        else -> 0
      }
    }
    return from.toFloat()
  }

  /**
   * Closed-form analytical spring step (`zeta > 0.9995` critically/over-damped, otherwise underdamped).
   * Returns `true` while still moving, `false` once settled on [target].
   */
  fun stepSpring(
    state: LiuliReelSpringState,
    target: Float,
    omega: Float,
    zeta: Float,
    dt: Float,
  ): Boolean {
    val d = state.x - target
    if (zeta > 0.9995f) {
      val b = state.v + omega * d
      val e = exp(-omega * dt)
      state.x = target + (d + b * dt) * e
      state.v = (state.v - omega * b * dt) * e
    } else {
      val wd = omega * sqrt(1f - zeta * zeta)
      val b = (state.v + zeta * omega * d) / wd
      val e = exp(-zeta * omega * dt)
      val cosT = cos(wd * dt)
      val sinT = sin(wd * dt)
      val x = (d * cosT + b * sinT) * e
      state.x = target + x
      state.v = e * wd * (b * cosT - d * sinT) - zeta * omega * x
    }
    val scale = max(1f, abs(target))
    val settled = abs(state.x - target) < 5e-4f * scale && abs(state.v) < 0.005f * scale
    if (settled) {
      state.x = target
      state.v = 0f
    }
    return !settled
  }

  fun isOutOfRange(value: LiuliDateTime, min: LiuliDateTime?, max: LiuliDateTime?): Boolean {
    if (min != null && value < min) return true
    if (max != null && value > max) return true
    return false
  }
}

private val ReelRevealEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private enum class ReelKind {
  Month,
  Day,
  Year,
  Hour,
  Minute,
  DayPeriod,
}

private enum class ReelMotion {
  Rest,
  Drag,
  Glide,
  Spring,
}

private data class PointerSample(val timeMs: Long, val y: Float)

@Stable
private class ReelColumnModel(
  val kind: ReelKind,
  var count: Int,
  var cyclic: Boolean,
  initialIndex: Int,
) {
  var pos by mutableFloatStateOf(initialIndex.toFloat())
  var target: Int = initialIndex
  var motion: ReelMotion = ReelMotion.Rest
  val spring = LiuliReelSpringState(x = initialIndex.toFloat(), v = 0f)
  var omega: Float = LiuliDateReelDefaults.ReleaseOmega
  var zeta: Float = LiuliDateReelDefaults.ReleaseZeta
  var glideRate: Float = LiuliDateReelDefaults.Friction
  var waitSec: Float = 0f
  var commitOnRest: Boolean = false
  var lastSyncedIndex: Int = initialIndex
  var onSettledCommit: (Int) -> Unit = {}

  fun land(at: Float): Int {
    val i = at.roundToInt()
    return if (cyclic) i else i.coerceIn(0, (count - 1).coerceAtLeast(0))
  }

  fun wrappedIndex(raw: Int): Int =
    if (cyclic) LiuliDateReelDefaults.floorMod(raw, count.coerceAtLeast(1))
    else raw.coerceIn(0, (count - 1).coerceAtLeast(0))

  fun startSpring(
    to: Int,
    commit: Boolean,
    wait: Float = 0f,
    omega: Float = LiuliDateReelDefaults.ReleaseOmega,
    zeta: Float = LiuliDateReelDefaults.ReleaseZeta,
    preserveVelocity: Boolean = true,
  ) {
    target = to
    commitOnRest = commit
    waitSec = wait
    this.omega = omega
    this.zeta = zeta
    motion = ReelMotion.Spring
    spring.x = pos
    if (!preserveVelocity) spring.v = 0f
  }

  fun startGlide(
    from: Float? = null,
    to: Int,
    rate: Float,
    commit: Boolean,
    wait: Float = 0f,
  ) {
    if (from != null) {
      pos = from
      spring.x = from
    }
    target = to
    glideRate = rate
    commitOnRest = commit
    waitSec = wait
    motion = ReelMotion.Glide
  }

  fun step(dt: Float, reduceMotion: Boolean): Boolean {
    if (motion == ReelMotion.Rest || motion == ReelMotion.Drag) return false
    if (waitSec > 0f && !reduceMotion) {
      waitSec = (waitSec - dt).coerceAtLeast(0f)
      return true
    }
    if (reduceMotion) {
      pos = target.toFloat()
      rest()
      return false
    }
    return when (motion) {
      ReelMotion.Glide -> {
        val left = (target - pos) * exp(-glideRate * dt)
        pos = target - left
        spring.x = pos
        spring.v = glideRate * left
        if (abs(left) < 0.002f) {
          pos = target.toFloat()
          rest()
          false
        } else {
          true
        }
      }

      ReelMotion.Spring -> {
        val moving = LiuliDateReelDefaults.stepSpring(spring, target.toFloat(), omega, zeta, dt)
        pos = spring.x
        if (!moving) {
          rest()
          false
        } else {
          true
        }
      }

      ReelMotion.Rest, ReelMotion.Drag -> false
    }
  }

  fun rest() {
    motion = ReelMotion.Rest
    spring.v = 0f
    if (cyclic && count > 0) {
      val wrapped = LiuliDateReelDefaults.floorMod(target, count)
      pos += wrapped - target
      target = wrapped
    }
    spring.x = pos
    val settledIdx = wrappedIndex(target)
    if (commitOnRest) {
      commitOnRest = false
      if (settledIdx != lastSyncedIndex) {
        lastSyncedIndex = settledIdx
        onSettledCommit(settledIdx)
      }
    }
  }
}

@Stable
private class LiuliDateReelCoordinator {
  val models = LinkedHashMap<ReelKind, ReelColumnModel>()
  var wakeTick by mutableIntStateOf(0)

  fun getOrCreate(
    kind: ReelKind,
    count: Int,
    cyclic: Boolean,
    selectedIndex: Int,
  ): ReelColumnModel {
    val existing = models[kind]
    if (existing != null) {
      val specChanged = existing.count != count || existing.cyclic != cyclic
      existing.count = count
      existing.cyclic = cyclic
      if (specChanged && existing.motion == ReelMotion.Rest) {
        val clamped = existing.wrappedIndex(selectedIndex)
        existing.pos = clamped.toFloat()
        existing.target = clamped
        existing.spring.x = clamped.toFloat()
        existing.lastSyncedIndex = clamped
      }
      return existing
    }
    val created = ReelColumnModel(kind, count, cyclic, selectedIndex)
    models[kind] = created
    return created
  }

  fun retainOnly(activeKinds: Set<ReelKind>) {
    models.keys.retainAll(activeKinds)
  }

  fun wake() {
    wakeTick++
  }

  fun hasMoving(): Boolean =
    models.values.any { it.motion == ReelMotion.Glide || it.motion == ReelMotion.Spring }
}

private data class ReelColumnSpec(
  val kind: ReelKind,
  val labels: List<String>,
  val selectedIndex: Int,
  val cyclic: Boolean,
  val width: Dp,
  val onSettled: (Int) -> Unit,
)

/**
 * 3D cylindrical drum date/time wheel picker (`SPIN`).
 *
 * - Supports `DateTime`, `Date`, and `Time` modes, 12h/24h clocks, configurable `minuteStep`,
 *   and `min`/`max` validation highlighting.
 * - Uses a dual-layer Drum + flat centered Band + clipped sharp Lens window so rows glide through
 *   the band edge pixel-by-pixel with zero boldness snapping.
 * - Month, day, hour, and minute wheels wrap cyclically; year and AM/PM wheels stretch with
 *   rubber-band resistance (`limit = 3` rows, `resistance = 0.5`).
 * - Flicking glides on `e^(-3t)` friction landing directly on an entry; taps use cylindrical
 *   inverse-sine targeting; external value changes stagger only changed wheels (`70ms`) on a soft
 *   overdamped spring (`ω = 12.75, ζ = 1.04`); [intro] plays a cascading roll-in wave on entry.
 */
@Composable
fun LiuliDateReel(
  value: LiuliDateTime,
  onValueChange: (LiuliDateTime) -> Unit,
  modifier: Modifier = Modifier,
  mode: LiuliDateReelMode = LiuliDateReelMode.DateTime,
  hourCycle: Int = 12,
  minuteStep: Int = 1,
  yearRange: IntRange = 2020..2035,
  min: LiuliDateTime? = null,
  max: LiuliDateTime? = null,
  enabled: Boolean = true,
  intro: Boolean = true,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val normalized = remember(value) { value.normalized() }
  val latestValue by rememberUpdatedState(normalized)
  val latestOnValueChange by rememberUpdatedState(onValueChange)

  val safeStep = minuteStep.coerceIn(1, 30)
  val outOfRange = LiuliDateReelDefaults.isOutOfRange(normalized, min, max)

  val drumTextColor = if (colors.isDark) Color(0xFFA3A3A3) else Color(0xFF737373)
  val bandFill = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f)
  val bandTextColor = if (outOfRange) {
    if (colors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
  } else {
    if (colors.isDark) Color.White else Color(0xFF171717)
  }

  val daysCount = remember(normalized.year, normalized.month) {
    LiuliDateReelDefaults.daysInMonth(normalized.year, normalized.month)
  }
  val years = remember(yearRange) { yearRange.toList() }
  val minutes = remember(safeStep) { (0 until 60 step safeStep).toList() }
  val use12Hour = hourCycle == 12
  val hours = remember(use12Hour) { if (use12Hour) (1..12).toList() else (0..23).toList() }

  val currentHourIndex = if (use12Hour) {
    val h12 = if (normalized.hour % 12 == 0) 12 else normalized.hour % 12
    (h12 - 1).coerceIn(0, 11)
  } else {
    normalized.hour.coerceIn(0, 23)
  }
  val currentAmPmIndex = if (normalized.hour < 12) 0 else 1
  val currentMinuteIndex = remember(normalized.minute, minutes) {
    minutes.indices.minByOrNull { abs(minutes[it] - normalized.minute) } ?: 0
  }
  val currentYearIndex = remember(normalized.year, years) {
    years.indexOf(normalized.year).takeIf { it >= 0 } ?: (years.size / 2)
  }

  val dayLabels = remember(daysCount) { (1..daysCount).map { it.toString() } }
  val yearLabels = remember(years) { years.map { it.toString() } }
  val hourLabels = remember(hours, use12Hour) {
    hours.map { if (use12Hour) it.toString() else it.toString().padStart(2, '0') }
  }
  val minuteLabels = remember(minutes) { minutes.map { it.toString().padStart(2, '0') } }
  val amPmLabels = remember { listOf("AM", "PM") }

  val columns = buildList {
    if (mode == LiuliDateReelMode.DateTime || mode == LiuliDateReelMode.Date) {
      add(
        ReelColumnSpec(
          kind = ReelKind.Month,
          labels = LiuliDateReelDefaults.MonthNames,
          selectedIndex = (normalized.month - 1).coerceIn(0, 11),
          cyclic = true,
          width = 52.dp,
          onSettled = { idx ->
            latestOnValueChange(latestValue.copy(month = idx + 1).normalized())
          },
        ),
      )
      add(
        ReelColumnSpec(
          kind = ReelKind.Day,
          labels = dayLabels,
          selectedIndex = (normalized.day - 1).coerceIn(0, daysCount - 1),
          cyclic = true,
          width = 38.dp,
          onSettled = { idx ->
            latestOnValueChange(latestValue.copy(day = idx + 1).normalized())
          },
        ),
      )
      add(
        ReelColumnSpec(
          kind = ReelKind.Year,
          labels = yearLabels,
          selectedIndex = currentYearIndex,
          cyclic = false,
          width = 60.dp,
          onSettled = { idx ->
            val newYear = years[idx.coerceIn(years.indices)]
            latestOnValueChange(latestValue.copy(year = newYear).normalized())
          },
        ),
      )
    }
    if (mode == LiuliDateReelMode.DateTime || mode == LiuliDateReelMode.Time) {
      add(
        ReelColumnSpec(
          kind = ReelKind.Hour,
          labels = hourLabels,
          selectedIndex = currentHourIndex,
          cyclic = true,
          width = 38.dp,
          onSettled = { idx ->
            val current = latestValue
            val newHour24 = if (use12Hour) {
              val h12 = hours[idx] % 12
              if (current.hour >= 12) h12 + 12 else h12
            } else {
              hours[idx]
            }
            latestOnValueChange(current.copy(hour = newHour24))
          },
        ),
      )
      add(
        ReelColumnSpec(
          kind = ReelKind.Minute,
          labels = minuteLabels,
          selectedIndex = currentMinuteIndex,
          cyclic = true,
          width = 40.dp,
          onSettled = { idx ->
            latestOnValueChange(latestValue.copy(minute = minutes[idx]))
          },
        ),
      )
      if (use12Hour) {
        add(
          ReelColumnSpec(
            kind = ReelKind.DayPeriod,
            labels = amPmLabels,
            selectedIndex = currentAmPmIndex,
            cyclic = false,
            width = 48.dp,
            onSettled = { idx ->
              val current = latestValue
              val base12 = current.hour % 12
              val newHour24 = if (idx == 1) base12 + 12 else base12
              latestOnValueChange(current.copy(hour = newHour24))
            },
          ),
        )
      }
    }
  }

  val coordinator = remember { LiuliDateReelCoordinator() }
  val activeKinds = remember(columns) { columns.mapTo(HashSet()) { it.kind } }
  coordinator.retainOnly(activeKinds)

  // Ensure models exist and bind latest settle callbacks synchronously during composition.
  val models = columns.map { col ->
    coordinator.getOrCreate(
      kind = col.kind,
      count = col.labels.size,
      cyclic = col.cyclic,
      selectedIndex = col.selectedIndex,
    ).also { it.onSettledCommit = col.onSettled }
  }

  // Trigger cascading intro roll-in wave once on mount when intro = true.
  var introTriggered by remember { mutableIntStateOf(if (intro && !a11y.reduceMotion) 0 else 1) }
  LaunchedEffect(intro, a11y.reduceMotion) {
    if (introTriggered == 0 && intro && !a11y.reduceMotion) {
      introTriggered = 1
      models.forEachIndexed { order, model ->
        val to = model.target
        val from = LiuliDateReelDefaults.introStartRow(to, model.count, model.cyclic, order)
        model.startGlide(
          from = from,
          to = to,
          rate = LiuliDateReelDefaults.Friction,
          commit = false,
          wait = order * LiuliDateReelDefaults.StaggerSec + LiuliDateReelDefaults.RevealTurnDelaySec,
        )
      }
      coordinator.wake()
    }
  }

  // Sync external value changes with 70ms stagger across ONLY the wheels whose target changed.
  val targetSignature = columns.map { it.selectedIndex }
  LaunchedEffect(targetSignature, mode, hourCycle, safeStep, a11y.reduceMotion) {
    var staggerOrder = 0
    var anyStarted = false
    columns.forEachIndexed { idx, col ->
      val model = models[idx]
      val want = model.wrappedIndex(col.selectedIndex)
      val current = model.wrappedIndex(model.target)
      model.lastSyncedIndex = want
      if (want == current || model.motion == ReelMotion.Drag) return@forEachIndexed

      val to = if (model.cyclic && model.count > 0) {
        val n = model.count
        var d = LiuliDateReelDefaults.floorMod(want - current, n)
        if (d > n / 2) d -= n
        model.target + d
      } else {
        want
      }

      if (a11y.reduceMotion) {
        model.pos = to.toFloat()
        model.target = to
        model.spring.x = to.toFloat()
        model.spring.v = 0f
        model.motion = ReelMotion.Rest
      } else {
        model.startSpring(
          to = to,
          commit = false,
          wait = staggerOrder * LiuliDateReelDefaults.StaggerSec,
          omega = LiuliDateReelDefaults.SetOmega,
          zeta = LiuliDateReelDefaults.SetZeta,
          preserveVelocity = true,
        )
        staggerOrder++
        anyStarted = true
      }
    }
    if (anyStarted) coordinator.wake()
  }

  // Unified Choreographer frame loop driving all moving wheels in lockstep.
  LaunchedEffect(coordinator.wakeTick, a11y.reduceMotion) {
    if (!coordinator.hasMoving()) return@LaunchedEffect
    var lastNs = 0L
    while (coordinator.hasMoving()) {
      withFrameNanos { frameNs ->
        val dt = if (lastNs == 0L) {
          1f / 60f
        } else {
          ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        }
        lastNs = frameNs
        for (model in coordinator.models.values) {
          model.step(dt, a11y.reduceMotion)
        }
      }
    }
  }

  val rowHeightPx = with(LocalDensity.current) { LiuliDateReelDefaults.RowHeight.roundToPx() }
  val visibleHeightPx = with(LocalDensity.current) { LiuliDateReelDefaults.VisibleHeight.roundToPx() }

  // Tightly wraps the active columns so the flat centered band hugs the reels cleanly.
  Layout(
    modifier = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.45f },
    content = {
      // Slot 0: Unified flat centered band (z = 1 sits between faint drum z = 0 and sharp lens z = 2)
      Box(
        modifier = Modifier
          .clip(ContinuousRoundedCornerShape(LiuliDateReelDefaults.BandCornerRadius))
          .background(bandFill),
      )

      // Slot 1: Faint 3D drum columns (z = 0, behind the band)
      Row(
        modifier = Modifier.padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        columns.forEachIndexed { order, col ->
          DrumWheelLayer(
            labels = col.labels,
            model = models[order],
            order = order,
            width = col.width,
            intro = intro,
            isLens = false,
            textColor = drumTextColor,
          )
        }
      }

      // Slot 2: Sharp clipped lens window (z = 2, strictly clipped to the 36dp band height)
      Row(
        modifier = Modifier
          .height(LiuliDateReelDefaults.RowHeight)
          .clipToBounds()
          .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        columns.forEachIndexed { order, col ->
          DrumWheelLayer(
            labels = col.labels,
            model = models[order],
            order = order,
            width = col.width,
            intro = intro,
            isLens = true,
            textColor = bandTextColor,
          )
        }
      }

      // Slot 3: Gesture hit-target overlay columns (z = 3, catches spin, drag, flick & arc-accurate tap)
      Row(
        modifier = Modifier.padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        columns.forEachIndexed { order, col ->
          DrumWheelGestureColumn(
            model = models[order],
            coordinator = coordinator,
            width = col.width,
            enabled = enabled,
          )
        }
      }
    },
  ) { measurables, constraints ->
    val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
    val drumPlaceable = measurables[1].measure(relaxed)
    val bandWidth = drumPlaceable.width
    val totalHeight = visibleHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)

    val bandPlaceable = measurables[0].measure(Constraints.fixed(bandWidth, rowHeightPx))
    val lensPlaceable = measurables[2].measure(Constraints.fixed(bandWidth, rowHeightPx))
    val gesturePlaceable = measurables[3].measure(Constraints.fixed(bandWidth, totalHeight))

    val bandTop = (totalHeight - rowHeightPx) / 2
    val drumTop = (totalHeight - drumPlaceable.height) / 2

    layout(bandWidth, totalHeight) {
      drumPlaceable.placeRelative(0, drumTop, zIndex = 0f)
      bandPlaceable.placeRelative(0, bandTop, zIndex = 1f)
      lensPlaceable.placeRelative(0, bandTop, zIndex = 2f)
      gesturePlaceable.placeRelative(0, 0, zIndex = 3f)
    }
  }
}

@Composable
private fun DrumWheelLayer(
  labels: List<String>,
  model: ReelColumnModel,
  order: Int,
  width: Dp,
  intro: Boolean,
  isLens: Boolean,
  textColor: Color,
) {
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val rowHeightPx = with(density) { LiuliDateReelDefaults.RowHeight.toPx() }
  val count = labels.size.coerceAtLeast(1)

  // Staggered intro opacity fade matching `opacity 0.36s cubic-bezier(.22,1,.36,1) (order * 70ms)`.
  val revealAlpha = remember { Animatable(if (intro && !a11y.reduceMotion) 0f else 1f) }
  LaunchedEffect(intro, a11y.reduceMotion, order) {
    if (!intro || a11y.reduceMotion) {
      revealAlpha.snapTo(1f)
    } else if (revealAlpha.value < 1f) {
      delay(order * LiuliDateReelDefaults.StaggerMs)
      revealAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = LiuliDateReelDefaults.RevealDurationMs, easing = ReelRevealEase),
      )
    }
  }

  val containerHeight = if (isLens) LiuliDateReelDefaults.RowHeight else LiuliDateReelDefaults.VisibleHeight

  Box(
    modifier = Modifier
      .width(width)
      .height(containerHeight)
      .graphicsLayer { alpha = revealAlpha.value },
    contentAlignment = Alignment.Center,
  ) {
    val pos = model.pos
    val base = pos.roundToInt()

    for (k in -LiuliDateReelDefaults.VisibleSideSlots..LiuliDateReelDefaults.VisibleSideSlots) {
      val idx = base + k
      val inBounds = model.cyclic || idx in 0 until count
      if (!inBounds) continue

      val rowOffset = idx - pos
      val proj = LiuliDateReelDefaults.drumProjection(rowOffset, rowHeightPx)
      if (!proj.visible) continue

      val labelIdx = if (model.cyclic) LiuliDateReelDefaults.floorMod(idx, count) else idx

      BasicText(
        text = labels[labelIdx],
        maxLines = 1,
        modifier = Modifier
          .width(width)
          .graphicsLayer {
            translationY = proj.offsetYPx
            scaleX = proj.scaleX
            scaleY = proj.scaleY
            alpha = if (isLens) 1f else proj.alpha
          },
        style = TextStyle(
          color = textColor,
          fontSize = 18.sp,
          lineHeight = 22.sp,
          fontWeight = if (isLens) FontWeight.Medium else FontWeight.Normal,
          textAlign = TextAlign.Center,
          fontFeatureSettings = "tnum",
        ),
      )
    }
  }
}

@Composable
private fun DrumWheelGestureColumn(
  model: ReelColumnModel,
  coordinator: LiuliDateReelCoordinator,
  width: Dp,
  enabled: Boolean,
) {
  val density = LocalDensity.current
  val rowHeightPx = with(density) { LiuliDateReelDefaults.RowHeight.toPx() }
  val dragPxPerRow = with(density) { LiuliDateReelDefaults.DragPxPerRow.toPx() }
  val tapSlopPx = with(density) { 4.dp.toPx() }

  Box(
    modifier = Modifier
      .width(width)
      .height(LiuliDateReelDefaults.VisibleHeight)
      .zIndex(3f)
      .pointerInput(model, enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          // Catch any active spin immediately right where it stands.
          model.motion = ReelMotion.Drag
          model.waitSec = 0f
          model.spring.v = 0f

          val y0 = down.position.y
          val pos0 = model.pos
          var lastY = y0
          var upTimeMs = down.uptimeMillis
          var moved = 0f
          var cancelled = false
          val samples = ArrayDeque<PointerSample>(10)
          samples.addLast(PointerSample(down.uptimeMillis, y0))

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
            if (change == null) {
              cancelled = true
              break
            }
            if (!change.pressed) {
              lastY = change.position.y
              upTimeMs = change.uptimeMillis
              if (change.isConsumed && moved > tapSlopPx) {
                cancelled = true
              }
              break
            }

            val cy = change.position.y
            val dy = cy - lastY
            lastY = cy
            upTimeMs = change.uptimeMillis
            moved = max(moved, abs(cy - y0))

            if (abs(dy) > 0.01f || moved > tapSlopPx) {
              change.consume()
            }

            samples.addLast(PointerSample(change.uptimeMillis, cy))
            while (samples.size > 8) samples.removeFirst()

            // One row per row of arc under the finger (`drag = 42dp`), with rubber-band stretch past ends.
            val raw = pos0 - (cy - y0) / dragPxPerRow
            val lastIdx = (model.count - 1).coerceAtLeast(0).toFloat()
            model.pos = if (model.cyclic) {
              raw
            } else {
              when {
                raw < 0f -> -LiuliDateReelDefaults.rubberBand(-raw)
                raw > lastIdx -> lastIdx + LiuliDateReelDefaults.rubberBand(raw - lastIdx)
                else -> raw
              }
            }
            model.spring.x = model.pos
          }

          // Tap off the band: cylindrical inverse-sine turns the tapped row into the band.
          if (moved < tapSlopPx && !cancelled) {
            val centerY = size.height * 0.5f
            val rowsDelta = LiuliDateReelDefaults.tapOffsetToRows(lastY - centerY, rowHeightPx)
            val target = model.land(model.pos + rowsDelta)
            model.startSpring(
              to = target,
              commit = true,
              omega = LiuliDateReelDefaults.ReleaseOmega,
              zeta = LiuliDateReelDefaults.ReleaseZeta,
              preserveVelocity = false,
            )
            coordinator.wake()
            return@awaitEachGesture
          }

          // Velocity over the finger's last 60ms (in rows/second): zero if the finger paused before lifting.
          val recent = samples.filter { upTimeMs - it.timeMs < 60L }
          val first = recent.firstOrNull()
          val end = recent.lastOrNull()
          val spanSec = if (first != null && end != null) (end.timeMs - first.timeMs) / 1000f else 0f
          val v = if (spanSec > 0.004f) -((end!!.y - first!!.y) / dragPxPerRow) / spanSec else 0f
          model.spring.v = v

          val lastIdx = (model.count - 1).coerceAtLeast(0).toFloat()
          val past = !model.cyclic && (model.pos < 0f || model.pos > lastIdx)
          if (!past && abs(v) > 0.5f) {
            val target = model.land(model.pos + v / LiuliDateReelDefaults.Friction)
            val dist = target - model.pos
            val rate = if (abs(dist) > 1e-4f) v / dist else 0f
            if (rate > 1f && rate < 8f) {
              model.startGlide(to = target, rate = rate, commit = true)
              coordinator.wake()
              return@awaitEachGesture
            }
            model.startSpring(
              to = target,
              commit = true,
              omega = LiuliDateReelDefaults.ReleaseOmega,
              zeta = LiuliDateReelDefaults.ReleaseZeta,
              preserveVelocity = true,
            )
            model.spring.v = v
            coordinator.wake()
            return@awaitEachGesture
          }

          model.startSpring(
            to = model.land(model.pos),
            commit = true,
            omega = LiuliDateReelDefaults.ReleaseOmega,
            zeta = LiuliDateReelDefaults.ReleaseZeta,
            preserveVelocity = true,
          )
          coordinator.wake()
        }
      },
  )
}

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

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

  /** Formats as ISO-8601 string matching `GlassDateReel` (`YYYY-MM-DDTHH:mm`, `YYYY-MM-DD`, or `HH:mm`). */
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
 * Spec tokens and pure drum kinematics for [LiuliDateReel] aligned with `DATE_REEL` in `glass-date-reel.tsx`.
 */
object LiuliDateReelDefaults {
  val RowHeight: Dp = 36.dp
  val VisibleHeight: Dp = 216.dp
  val BandCornerRadius: Dp = 12.dp
  val DragPxPerRow: Dp = 42.dp
  const val AnglePerRowRad: Float = (20.0 * PI / 180.0).toFloat()
  const val DrumRadiusRows: Float = 3.36f
  const val PerspectiveDepthRadii: Float = 4.0f
  const val FadeExponent: Float = 1.5f
  const val Friction: Float = 3.0f
  const val StaggerMs: Long = 70L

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
  fun rubberBand(overshoot: Float, limit: Float = 3f, resistance: Float = 0.5f): Float {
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

  fun isOutOfRange(value: LiuliDateTime, min: LiuliDateTime?, max: LiuliDateTime?): Boolean {
    if (min != null && value < min) return true
    if (max != null && value > max) return true
    return false
  }
}

/**
 * 3D cylindrical drum date/time wheel picker (`SPIN`) aligned with `GlassDateReel`.
 *
 * - Supports `DateTime`, `Date`, and `Time` modes, 12h/24h clocks, configurable `minuteStep`,
 *   and `min`/`max` validation highlighting.
 * - Month, day, hour, and minute wheels wrap cyclically; year and AM/PM wheels rubber-band at
 *   their ends. Flicking glides with friction and settles onto an entry on a non-bouncing spring.
 * - External changes to [value] (e.g. quick preset buttons) spin each wheel in `70ms` stagger.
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
) {
  val colors = LiuliTheme.colors
  val normalized = remember(value) { value.normalized() }
  val safeStep = minuteStep.coerceIn(1, 30)
  val outOfRange = LiuliDateReelDefaults.isOutOfRange(normalized, min, max)

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val bandFill = textPrimary.copy(alpha = if (colors.isDark) 0.11f else 0.07f)
  val bandTextColor = if (outOfRange) {
    if (colors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
  } else {
    textPrimary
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

  Box(
    modifier = modifier
      .height(LiuliDateReelDefaults.VisibleHeight)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f },
    contentAlignment = Alignment.Center,
  ) {
    // Unified quiet flat band behind the centered row across every reel
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(LiuliDateReelDefaults.RowHeight)
        .clip(ContinuousRoundedCornerShape(LiuliDateReelDefaults.BandCornerRadius))
        .background(bandFill),
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      var order = 0

      if (mode == LiuliDateReelMode.DateTime || mode == LiuliDateReelMode.Date) {
        // Month (cyclic)
        DrumWheel(
          labels = LiuliDateReelDefaults.MonthNames,
          selectedIndex = (normalized.month - 1).coerceIn(0, 11),
          cyclic = true,
          staggerOrder = order++,
          width = 56.dp,
          enabled = enabled,
          bandTextColor = bandTextColor,
          drumTextColor = textPrimary,
          onIndexSettled = { idx ->
            val newMonth = idx + 1
            onValueChange(normalized.copy(month = newMonth).normalized())
          },
        )
        // Day (cyclic)
        DrumWheel(
          labels = remember(daysCount) { (1..daysCount).map { it.toString() } },
          selectedIndex = (normalized.day - 1).coerceIn(0, daysCount - 1),
          cyclic = true,
          staggerOrder = order++,
          width = 40.dp,
          enabled = enabled,
          bandTextColor = bandTextColor,
          drumTextColor = textPrimary,
          onIndexSettled = { idx ->
            onValueChange(normalized.copy(day = idx + 1).normalized())
          },
        )
        // Year (bounded with rubber-band)
        DrumWheel(
          labels = remember(years) { years.map { it.toString() } },
          selectedIndex = currentYearIndex,
          cyclic = false,
          staggerOrder = order++,
          width = 62.dp,
          enabled = enabled,
          bandTextColor = bandTextColor,
          drumTextColor = textPrimary,
          onIndexSettled = { idx ->
            val newYear = years[idx.coerceIn(years.indices)]
            onValueChange(normalized.copy(year = newYear).normalized())
          },
        )
      }

      if (mode == LiuliDateReelMode.DateTime || mode == LiuliDateReelMode.Time) {
        // Hour (cyclic)
        DrumWheel(
          labels = remember(hours, use12Hour) {
            hours.map { if (use12Hour) it.toString() else it.toString().padStart(2, '0') }
          },
          selectedIndex = currentHourIndex,
          cyclic = true,
          staggerOrder = order++,
          width = 40.dp,
          enabled = enabled,
          bandTextColor = bandTextColor,
          drumTextColor = textPrimary,
          onIndexSettled = { idx ->
            val newHour24 = if (use12Hour) {
              val h12 = hours[idx] % 12
              if (currentAmPmIndex == 1) h12 + 12 else h12
            } else {
              hours[idx]
            }
            onValueChange(normalized.copy(hour = newHour24))
          },
        )
        // Minute (cyclic)
        DrumWheel(
          labels = remember(minutes) { minutes.map { it.toString().padStart(2, '0') } },
          selectedIndex = currentMinuteIndex,
          cyclic = true,
          staggerOrder = order++,
          width = 42.dp,
          enabled = enabled,
          bandTextColor = bandTextColor,
          drumTextColor = textPrimary,
          onIndexSettled = { idx ->
            onValueChange(normalized.copy(minute = minutes[idx]))
          },
        )
        // AM / PM (bounded with rubber-band, 12-hour clock only)
        if (use12Hour) {
          DrumWheel(
            labels = remember { listOf("AM", "PM") },
            selectedIndex = currentAmPmIndex,
            cyclic = false,
            staggerOrder = order++,
            width = 48.dp,
            enabled = enabled,
            bandTextColor = bandTextColor,
            drumTextColor = textPrimary,
            onIndexSettled = { idx ->
              val isPm = idx == 1
              val base12 = normalized.hour % 12
              val newHour24 = if (isPm) base12 + 12 else base12
              onValueChange(normalized.copy(hour = newHour24))
            },
          )
        }
      }
    }
  }
}

@Composable
private fun DrumWheel(
  labels: List<String>,
  selectedIndex: Int,
  cyclic: Boolean,
  staggerOrder: Int,
  width: Dp,
  enabled: Boolean,
  bandTextColor: Color,
  drumTextColor: Color,
  onIndexSettled: (Int) -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val rowHeightPx = with(density) { LiuliDateReelDefaults.RowHeight.toPx() }
  val dragPxPerRow = with(density) { LiuliDateReelDefaults.DragPxPerRow.toPx() }
  val count = labels.size.coerceAtLeast(1)

  val posAnim = remember { Animatable(selectedIndex.toFloat()) }

  // Sync external value changes with 70ms stagger per wheel (like clicking preset buttons).
  LaunchedEffect(selectedIndex, count, cyclic) {
    val currentWrapped = if (cyclic) {
      LiuliDateReelDefaults.floorMod(posAnim.value.roundToInt(), count)
    } else {
      posAnim.value.roundToInt().coerceIn(0, count - 1)
    }
    if (currentWrapped != selectedIndex) {
      val target = if (cyclic) {
        // Pick shortest circular arc to target
        var delta = selectedIndex - currentWrapped
        if (delta > count / 2) delta -= count
        if (delta < -count / 2) delta += count
        posAnim.value.roundToInt() + delta
      } else {
        selectedIndex
      }.toFloat()

      if (a11y.reduceMotion) {
        posAnim.snapTo(target)
      } else {
        delay(staggerOrder * LiuliDateReelDefaults.StaggerMs)
        posAnim.animateTo(
          targetValue = target,
          animationSpec = spring(dampingRatio = 1.0f, stiffness = 170f),
        )
      }
    }
  }

  fun settleTo(rawTarget: Float) {
    val rounded = rawTarget.roundToInt()
    val clamped = if (cyclic) rounded else rounded.coerceIn(0, count - 1)
    val finalIndex = if (cyclic) LiuliDateReelDefaults.floorMod(clamped, count) else clamped
    scope.launch {
      if (a11y.reduceMotion) {
        posAnim.snapTo(finalIndex.toFloat())
      } else {
        posAnim.animateTo(
          targetValue = clamped.toFloat(),
          animationSpec = spring(dampingRatio = 1.0f, stiffness = 310f),
        )
        if (cyclic && clamped != finalIndex) {
          posAnim.snapTo(finalIndex.toFloat())
        }
      }
      onIndexSettled(finalIndex)
    }
  }

  Box(
    modifier = Modifier
      .width(width)
      .height(LiuliDateReelDefaults.VisibleHeight)
      .pointerInput(enabled, count, cyclic) {
        if (!enabled) return@pointerInput
        detectTapGestures { offset ->
          val centerY = size.height / 2f
          val rowsDelta = ((offset.y - centerY) / rowHeightPx).roundToInt().coerceIn(-2, 2)
          if (rowsDelta != 0) {
            settleTo(posAnim.value + rowsDelta)
          }
        }
      }
      .pointerInput(enabled, count, cyclic) {
        if (!enabled) return@pointerInput
        val velocityTracker = VelocityTracker()
        var startPos = 0f
        var dragAccum = 0f
        detectVerticalDragGestures(
          onDragStart = {
            velocityTracker.resetTracking()
            startPos = posAnim.value
            dragAccum = 0f
          },
          onVerticalDrag = { change, dragAmount ->
            change.consume()
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            dragAccum -= dragAmount
            val raw = startPos + dragAccum / dragPxPerRow
            val next = if (cyclic) {
              raw
            } else {
              when {
                raw < 0f -> LiuliDateReelDefaults.rubberBand(raw)
                raw > (count - 1).toFloat() -> (count - 1).toFloat() + LiuliDateReelDefaults.rubberBand(raw - (count - 1).toFloat())
                else -> raw
              }
            }
            scope.launch { posAnim.snapTo(next) }
          },
          onDragEnd = {
            val vy = velocityTracker.calculateVelocity().y
            // Glide distance = -vy / (dragPxPerRow * friction)
            val glideRows = (-vy / (dragPxPerRow * LiuliDateReelDefaults.Friction)).coerceIn(-12f, 12f)
            settleTo(posAnim.value + glideRows)
          },
          onDragCancel = {
            settleTo(posAnim.value)
          },
        )
      },
    contentAlignment = Alignment.Center,
  ) {
    val pos = posAnim.value
    val base = pos.roundToInt()

    for (k in -4..4) {
      val idx = base + k
      val inBounds = cyclic || idx in 0 until count
      if (!inBounds) continue

      val rowOffset = idx - pos
      val proj = LiuliDateReelDefaults.drumProjection(rowOffset, rowHeightPx)
      if (!proj.visible) continue

      val labelIdx = if (cyclic) LiuliDateReelDefaults.floorMod(idx, count) else idx
      val isCenter = abs(rowOffset) < 0.45f

      BasicText(
        text = labels[labelIdx],
        modifier = Modifier
          .width(width)
          .graphicsLayer {
            translationY = proj.offsetYPx
            scaleX = proj.scaleX
            scaleY = proj.scaleY
            alpha = if (isCenter) 1f else proj.alpha * 0.62f
          },
        style = TextStyle(
          color = if (isCenter) bandTextColor else drumTextColor,
          fontSize = 18.sp,
          fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
          textAlign = TextAlign.Center,
          fontFeatureSettings = "tnum",
        ),
      )
    }
  }
}

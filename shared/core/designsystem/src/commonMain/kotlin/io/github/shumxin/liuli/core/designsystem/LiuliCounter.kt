package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

private val CounterReelEase = CubicBezierEasing(0.35f, 0f, 0.43f, 1f)

/**
 * Pure-Kotlin grouped decimal formatter (KMP-safe replacement for `java.text.NumberFormat`).
 */
internal fun formatLiuliCounterValue(value: Double, maximumFractionDigits: Int): String {
  val digits = maximumFractionDigits.coerceIn(0, 6)
  val sign = if (value < 0.0) "-" else ""
  val absVal = abs(value)
  val scale = 10.0.pow(digits).roundToLong().coerceAtLeast(1L)
  val scaled = (absVal * scale).roundToLong()
  val intPart = scaled / scale
  val fracPart = scaled % scale

  val intStr = intPart.toString()
  val groupedInt = buildString(intStr.length + intStr.length / 3) {
    intStr.forEachIndexed { idx, ch ->
      val remaining = intStr.length - idx
      if (idx > 0 && remaining % 3 == 0) append(',')
      append(ch)
    }
  }
  if (digits == 0 || fracPart == 0L) {
    return "$sign$groupedInt"
  }
  val fracStr = fracPart.toString().padStart(digits, '0').trimEnd('0')
  return if (fracStr.isEmpty()) "$sign$groupedInt" else "$sign$groupedInt.$fracStr"
}

/**
 * Rolling odometer counter whose digits turn independently on vertical drums when [value] changes.
 * Companion display utility used alongside [LiuliTabs] and [LiuliSlider] specimens.
 */
@Composable
fun LiuliCounter(
  value: Double,
  style: TextStyle,
  modifier: Modifier = Modifier,
  maximumFractionDigits: Int = 1,
) {
  val a11y = LiuliTheme.accessibility
  val formatted = remember(value, maximumFractionDigits) {
    formatLiuliCounterValue(value, maximumFractionDigits)
  }
  val tabularStyle = remember(style) {
    style.copy(fontFeatureSettings = "tnum")
  }

  if (a11y.reduceMotion) {
    BasicText(text = formatted, style = tabularStyle, modifier = modifier)
    return
  }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    formatted.forEachIndexed { idx, ch ->
      if (ch in '0'..'9') {
        val delayMs = (idx * 35).coerceAtMost(160)
        AnimatedContent(
          targetState = ch,
          transitionSpec = {
            val upward = targetState >= initialState
            val enter = slideInVertically(
              animationSpec = tween(durationMillis = 320, delayMillis = delayMs, easing = CounterReelEase),
              initialOffsetY = { if (upward) -it else it },
            ) + fadeIn(tween(durationMillis = 200, delayMillis = delayMs))
            val exit = slideOutVertically(
              animationSpec = tween(durationMillis = 280, delayMillis = delayMs, easing = CounterReelEase),
              targetOffsetY = { if (upward) it else -it },
            ) + fadeOut(tween(durationMillis = 160, delayMillis = delayMs))
            enter togetherWith exit
          },
          label = "counterDigit_$idx",
        ) { digit ->
          BasicText(text = digit.toString(), style = tabularStyle)
        }
      } else {
        BasicText(text = ch.toString(), style = tabularStyle)
      }
    }
  }
}

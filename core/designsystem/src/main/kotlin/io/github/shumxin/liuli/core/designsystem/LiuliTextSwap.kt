package io.github.shumxin.liuli.core.designsystem

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Soft-blur letter-by-letter label morph for [LiuliButton] and [LiuliActionButton].
 *
 * When [text] changes (e.g. `"Get Started"` -> `"Deploying..."` -> `"Deployed ✓"`), each incoming
 * character rises out of a soft optical blur on API 31+ (or clean fade-rise on API 26-30).
 * Honors [LiuliTheme.accessibility].reduceMotion by swapping instantaneously.
 */
@Composable
fun LiuliTextSwap(
  text: String,
  style: TextStyle,
  modifier: Modifier = Modifier,
  quick: Boolean = false,
) {
  val reduceMotion = LiuliTheme.accessibility.reduceMotion
  if (reduceMotion) {
    BasicText(text = text, style = style, modifier = modifier)
    return
  }

  val totalMs = if (quick) 250 else 400
  val exitMs = if (quick) 110 else 160
  var hasAnimatedOnce by remember { mutableStateOf(false) }

  AnimatedContent(
    targetState = text,
    modifier = modifier,
    contentAlignment = Alignment.Center,
    transitionSpec = {
      val enter = fadeIn(tween(durationMillis = totalMs, easing = FastOutSlowInEasing)) +
        scaleIn(initialScale = 0.94f, animationSpec = tween(durationMillis = totalMs, easing = FastOutSlowInEasing))
      val exit = fadeOut(tween(durationMillis = exitMs, easing = FastOutSlowInEasing)) +
        scaleOut(targetScale = 0.96f, animationSpec = tween(durationMillis = exitMs, easing = FastOutSlowInEasing))
      (enter togetherWith exit) using SizeTransform(clip = false) { _, _ ->
        tween(durationMillis = if (quick) 300 else 360, easing = FastOutSlowInEasing)
      }
    },
    label = "liuliTextSwap",
  ) { label ->
    val animateThis = hasAnimatedOnce
    LaunchedEffect(label) { hasAnimatedOnce = true }

    if (!animateThis || label.length > 26 || label.isEmpty()) {
      BasicText(text = label, style = style)
    } else {
      StaggeredBlurText(
        text = label,
        style = style,
        durationMs = totalMs,
        stepDelayMs = 10L,
      )
    }
  }
}

@Composable
private fun StaggeredBlurText(
  text: String,
  style: TextStyle,
  durationMs: Int,
  stepDelayMs: Long,
) {
  val density = LocalDensity.current
  val maxBlurPx = with(density) { 4.5.dp.toPx() }
  val maxLiftPx = with(density) { 4.dp.toPx() }
  val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

  Row(verticalAlignment = Alignment.CenterVertically) {
    text.forEachIndexed { index, ch ->
      val progress = remember(text, index) { Animatable(0f) }
      LaunchedEffect(text, index) {
        delay(index * stepDelayMs)
        progress.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
      }
      BasicText(
        text = ch.toString(),
        style = style,
        modifier = Modifier.graphicsLayer {
          val p = progress.value
          val inv = 1f - p
          alpha = p.coerceIn(0f, 1f)
          translationY = inv * maxLiftPx
          if (supportsBlur) {
            val blur = inv * maxBlurPx
            renderEffect = if (blur > 0.35f) {
              BlurEffect(blur, blur, TileMode.Decal)
            } else {
              null
            }
          }
        },
      )
    }
  }
}

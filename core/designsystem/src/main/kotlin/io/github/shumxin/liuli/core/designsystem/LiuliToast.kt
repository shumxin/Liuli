package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliSprings
import kotlinx.coroutines.delay

enum class LiuliToastKind {
  Info,
  Success,
  Warning,
  Error,
}

@Immutable
data class LiuliToastData(
  val id: Long,
  val message: String,
  val kind: LiuliToastKind = LiuliToastKind.Info,
  val actionLabel: String? = null,
  val onAction: (() -> Unit)? = null,
  val durationMillis: Long = 2_600L,
)

/**
 * State holder for queuing and dismissing floating [LiuliToastHost] capsules.
 */
@Stable
class LiuliToastHostState {
  private var nextId: Long = 1L

  var currentToast: LiuliToastData? by mutableStateOf(null)
    private set

  fun show(
    message: String,
    kind: LiuliToastKind = LiuliToastKind.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = 2_600L,
  ) {
    currentToast = LiuliToastData(
      id = nextId++,
      message = message,
      kind = kind,
      actionLabel = actionLabel,
      onAction = onAction,
      durationMillis = durationMillis,
    )
  }

  fun dismiss() {
    currentToast = null
  }
}

@Composable
fun rememberLiuliToastHostState(): LiuliToastHostState = remember { LiuliToastHostState() }

/**
 * Floating capsule Liquid Glass toast with semantic status indicator, spring arrival,
 * auto-dismiss timer, and upward swipe-to-dismiss.
 */
@Composable
fun LiuliToastHost(
  hostState: LiuliToastHostState,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = null,
) {
  val toast = hostState.currentToast ?: return
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility

  val anim = remember(toast.id) { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(toast.id, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      anim.snapTo(1f)
    } else {
      anim.animateTo(1f, LiuliSprings.LiquidAdhesion)
    }
    if (toast.durationMillis > 0L) {
      delay(toast.durationMillis)
      if (!a11y.reduceMotion) {
        anim.animateTo(0f, LiuliSprings.IconPress)
      }
      if (hostState.currentToast?.id == toast.id) {
        hostState.dismiss()
      }
    }
  }

  val dotColor = when (toast.kind) {
    LiuliToastKind.Info -> colors.accentBlue
    LiuliToastKind.Success -> colors.accentEmerald
    LiuliToastKind.Warning -> colors.accentAmber
    LiuliToastKind.Error -> colors.accentCoral
  }

  val toastStyle = remember(colors.isDark) {
    LiuliStyle.Control.copy(
      scrimOpacity = if (colors.isDark) 0.24f else 0.28f,
      rimStyle = LiuliRimStyle.Field,
      shadowElevation = 12.dp,
    )
  }

  val t = anim.value
  LiuliSurface(
    modifier = modifier
      .widthIn(max = 360.dp)
      .heightIn(min = 42.dp)
      .graphicsLayer {
        translationY = -(1f - t) * 24f
        val s = 0.92f + 0.08f * t
        scaleX = s
        scaleY = s
        alpha = t.coerceIn(0f, 1f)
      }
      .pointerInput(toast.id) {
        detectVerticalDragGestures { _, dragAmount ->
          if (dragAmount < -14f) {
            hostState.dismiss()
          }
        }
      },
    shape = LiuliTheme.shapes.capsule,
    style = toastStyle,
    backdrop = backdrop,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      BasicText(
        text = toast.message,
        style = TextStyle(
          color = colors.inkPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          shadow = liuliTextShadow(),
        ),
      )
      if (toast.actionLabel != null && toast.onAction != null) {
        BasicText(
          text = toast.actionLabel,
          modifier = Modifier.clickable(
            role = Role.Button,
            onClick = {
              toast.onAction.invoke()
              hostState.dismiss()
            },
          ),
          style = TextStyle(
            color = dotColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }
  }
}

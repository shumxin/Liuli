package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Semantic toast kinds aligned with `GlassToast` (`Info`, `Success`, `Warning`, `Error`, `Loading`).
 */
enum class LiuliToastKind {
  Info,
  Success,
  Warning,
  Error,
  Loading,
}

/**
 * Which vertical edge the toast stack anchors to.
 */
enum class LiuliToastSide {
  Top,
  Bottom,
}

/**
 * Immutable data payload for a single toast in [LiuliToastHostState].
 */
@Immutable
data class LiuliToastData(
  val id: Long,
  val message: String,
  val kind: LiuliToastKind = LiuliToastKind.Info,
  val description: String? = null,
  val actionLabel: String? = null,
  val onAction: (() -> Unit)? = null,
  val durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  val dismissible: Boolean = true,
)

/**
 * Spec tokens and pure stack geometry helpers for [LiuliToaster] aligned with Liquid Glass `Toast` (`ARRIVE`).
 */
object LiuliToastDefaults {
  val CornerRadius: Dp = 22.dp
  val MaxWidth: Dp = 360.dp
  val ListGap: Dp = 10.dp
  val PilePeekStep: Dp = 10.dp
  val Blur: Dp = 10.25.dp
  const val PileScaleStep: Float = 0.05f
  const val DefaultTint: Float = 0.60f
  const val DefaultDurationMs: Long = 5_000L
  const val DefaultMaxVisible: Int = 3

  /** Returns the visual scale for the [index]-th toast in a collapsed pile (`0` = front). */
  fun pileScale(index: Int, expanded: Boolean): Float =
    if (expanded) 1f else (1f - index * PileScaleStep).coerceAtLeast(0.80f)

  /** Returns the vertical peek offset for the [index]-th toast in a collapsed pile. */
  fun pilePeekOffset(index: Int): Dp = PilePeekStep * index
}

/**
 * Multi-toast stack controller powering [LiuliToaster] and [LiuliToastHost].
 *
 * Newest toast always stands at index `0`. Supports [show], typed helpers ([success], [info],
 * [warning], [error], [loading]), in-place [update], async [promise], and per-id or full [dismiss].
 */
@Stable
class LiuliToastHostState {
  private var nextId: Long = 1L

  private val _toasts = mutableStateListOf<LiuliToastData>()

  /** Live ordered toast stack (newest first). */
  val toasts: List<LiuliToastData> get() = _toasts

  /** Frontmost toast (preserved for single-toast callers). */
  val currentToast: LiuliToastData? get() = _toasts.firstOrNull()

  fun show(
    message: String,
    kind: LiuliToastKind = LiuliToastKind.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = if (kind == LiuliToastKind.Loading) 0L else LiuliToastDefaults.DefaultDurationMs,
    description: String? = null,
    dismissible: Boolean = true,
  ): Long {
    val id = nextId++
    _toasts.add(
      0,
      LiuliToastData(
        id = id,
        message = message,
        kind = kind,
        description = description,
        actionLabel = actionLabel,
        onAction = onAction,
        durationMillis = durationMillis,
        dismissible = dismissible,
      ),
    )
    return id
  }

  fun info(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Info, actionLabel, onAction, durationMillis, description)

  fun success(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Success, actionLabel, onAction, durationMillis, description)

  fun warning(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Warning, actionLabel, onAction, durationMillis, description)

  fun error(
    message: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = LiuliToastDefaults.DefaultDurationMs,
  ): Long = show(message, LiuliToastKind.Error, actionLabel, onAction, durationMillis, description)

  fun loading(
    message: String,
    description: String? = null,
  ): Long = show(
    message = message,
    kind = LiuliToastKind.Loading,
    durationMillis = 0L,
    description = description,
    dismissible = false,
  )

  /** Updates an existing toast in-place (preserving its stack position and id). */
  fun update(
    id: Long,
    message: String,
    kind: LiuliToastKind,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMillis: Long = if (kind == LiuliToastKind.Loading) 0L else LiuliToastDefaults.DefaultDurationMs,
    dismissible: Boolean = kind != LiuliToastKind.Loading,
  ): Boolean {
    val idx = _toasts.indexOfFirst { it.id == id }
    if (idx < 0) return false
    _toasts[idx] = _toasts[idx].copy(
      message = message,
      kind = kind,
      description = description,
      actionLabel = actionLabel,
      onAction = onAction,
      durationMillis = durationMillis,
      dismissible = dismissible,
    )
    return true
  }

  /**
   * Shows a [LiuliToastKind.Loading] toast while [block] runs, then morphs the same toast in-place
   * into [LiuliToastKind.Success] or [LiuliToastKind.Error].
   */
  suspend fun <T> promise(
    loadingMessage: String,
    onSuccess: (T) -> Pair<String, String?>,
    onError: (Throwable) -> Triple<String, String?, Pair<String, () -> Unit>?>,
    block: suspend () -> T,
  ): Result<T> {
    val id = loading(loadingMessage)
    return runCatching { block() }
      .onSuccess { value ->
        val (title, desc) = onSuccess(value)
        update(id = id, message = title, kind = LiuliToastKind.Success, description = desc)
      }
      .onFailure { err ->
        val (title, desc, action) = onError(err)
        update(
          id = id,
          message = title,
          kind = LiuliToastKind.Error,
          description = desc,
          actionLabel = action?.first,
          onAction = action?.second,
        )
      }
  }

  fun dismiss(id: Long) {
    _toasts.removeAll { it.id == id }
  }

  fun dismiss() {
    _toasts.clear()
  }
}

@Composable
fun rememberLiuliToastHostState(): LiuliToastHostState = remember { LiuliToastHostState() }

/**
 * Stacked, expandable Liquid Glass notification toaster (`ARRIVE`) aligned with `GlassToaster`.
 *
 * - Single or multiple toasts pile behind the newest (`10dp` peek, `-5%` scale step per card).
 * - Tapping a multi-toast pile expands it into a spaced list (`10dp` gaps) with a header bar
 *   offering `Show less` and `Clear` glass pills.
 * - Each toast enters on an underdamped spring (`from = 0.80f`), auto-dismisses after
 *   [LiuliToastData.durationMillis] (paused while expanded), and supports swipe-to-dismiss.
 */
@Composable
fun LiuliToaster(
  hostState: LiuliToastHostState,
  modifier: Modifier = Modifier,
  title: String? = null,
  showLessLabel: String = "Show less",
  clearLabel: String = "Clear",
  maxVisible: Int = LiuliToastDefaults.DefaultMaxVisible,
  side: LiuliToastSide = LiuliToastSide.Top,
  alwaysExpanded: Boolean = false,
  tint: Float = LiuliToastDefaults.DefaultTint,
  blur: Dp = LiuliToastDefaults.Blur,
  backdrop: LiuliBackdropState? = null,
) {
  val allToasts = hostState.toasts
  if (allToasts.isEmpty()) return

  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val effectiveBackdrop = backdrop ?: LocalLiuliBackdropState.current ?: LocalLiuliWindowBackdropState.current

  var listed by remember { mutableStateOf(false) }
  LaunchedEffect(allToasts.size) {
    if (allToasts.size < 2) listed = false
  }
  val expanded = alwaysExpanded || (listed && allToasts.size > 1)
  val visible = remember(allToasts.toList(), maxVisible, expanded) {
    if (expanded) allToasts.toList() else allToasts.take(maxVisible.coerceAtLeast(1))
  }

  // Per-toast auto-dismiss timers (paused while user has expanded the stack to inspect it).
  visible.forEach { item ->
    LaunchedEffect(item.id, item.kind, item.durationMillis, expanded) {
      if (!expanded && item.durationMillis > 0L && item.kind != LiuliToastKind.Loading) {
        delay(item.durationMillis)
        hostState.dismiss(item.id)
      }
    }
  }

  Column(
    modifier = modifier
      .widthIn(max = LiuliToastDefaults.MaxWidth)
      .fillMaxWidth()
      .animateContentSize(
        animationSpec = if (a11y.reduceMotion) tween(1) else spring(dampingRatio = 0.82f, stiffness = 360f),
      ),
    verticalArrangement = Arrangement.spacedBy(LiuliToastDefaults.ListGap),
  ) {
    // Notification center header while stack is expanded
    if (expanded && allToasts.size > 1) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BasicText(
          text = title ?: "Notifications",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!alwaysExpanded) {
            LiuliButton(
              text = showLessLabel,
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              backdrop = effectiveBackdrop,
              onClick = { listed = false },
            )
          }
          LiuliButton(
            text = clearLabel,
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Sm,
            backdrop = effectiveBackdrop,
            onClick = {
              listed = false
              hostState.dismiss()
            },
          )
        }
      }
    }

    if (expanded) {
      // Expanded list: each toast stacked cleanly with 10dp spacing
      visible.forEach { item ->
        LiuliToastCard(
          toast = item,
          index = 0,
          expanded = true,
          side = side,
          tint = tint,
          blur = blur,
          backdrop = effectiveBackdrop,
          onClick = null,
          onDismiss = { hostState.dismiss(item.id) },
        )
      }
    } else {
      // Collapsed pile: newest in front, older cards peeking 10dp behind at -5% scale each
      val extraPileHeight = LiuliToastDefaults.pilePeekOffset((visible.size - 1).coerceAtLeast(0))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = if (side == LiuliToastSide.Top) extraPileHeight else 0.dp, top = if (side == LiuliToastSide.Bottom) extraPileHeight else 0.dp),
      ) {
        // Render oldest first so newest sits on top in z-order
        visible.asReversed().forEach { item ->
          val stackIdx = visible.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
          LiuliToastCard(
            toast = item,
            index = stackIdx,
            expanded = false,
            side = side,
            tint = tint,
            blur = blur,
            backdrop = effectiveBackdrop,
            onClick = if (allToasts.size > 1) ({ listed = true }) else null,
            onDismiss = { hostState.dismiss(item.id) },
            modifier = Modifier.zIndex((100 - stackIdx).toFloat()),
          )
        }
      }
    }
  }
}

/**
 * Drop-in floating toast host delegating to [LiuliToaster].
 */
@Composable
fun LiuliToastHost(
  hostState: LiuliToastHostState,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = null,
) {
  LiuliToaster(
    hostState = hostState,
    modifier = modifier,
    backdrop = backdrop,
  )
}

@Composable
private fun LiuliToastCard(
  toast: LiuliToastData,
  index: Int,
  expanded: Boolean,
  side: LiuliToastSide,
  tint: Float,
  blur: Dp,
  backdrop: LiuliBackdropState?,
  onClick: (() -> Unit)?,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility

  // Arrival spring (ARRIVE: from 0.80x on omega 16, zeta 0.60)
  val enterScale = remember(toast.id) { Animatable(if (a11y.reduceMotion) 1f else 0.80f) }
  val enterAlpha = remember(toast.id) { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(toast.id, a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      enterScale.snapTo(1f)
      enterAlpha.snapTo(1f)
    } else {
      enterAlpha.animateTo(1f, tween(200))
    }
  }
  LaunchedEffect(toast.id, a11y.reduceMotion) {
    if (!a11y.reduceMotion) {
      enterScale.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 256f))
    }
  }

  val targetPileScale = LiuliToastDefaults.pileScale(index, expanded)
  val pileScale by animateFloatAsState(
    targetValue = targetPileScale,
    animationSpec = if (a11y.reduceMotion) tween(1) else spring(dampingRatio = 0.80f, stiffness = 360f),
    label = "toastPileScale",
  )
  val rawPeek = if (expanded) 0.dp else LiuliToastDefaults.pilePeekOffset(index)
  val peekOffset by animateDpAsState(
    targetValue = if (side == LiuliToastSide.Top) rawPeek else -rawPeek,
    animationSpec = if (a11y.reduceMotion) tween(1) else spring(dampingRatio = 0.80f, stiffness = 360f),
    label = "toastPeek",
  )

  var swipeX by remember(toast.id) { mutableFloatStateOf(0f) }
  var swipeY by remember(toast.id) { mutableFloatStateOf(0f) }

  val accentColor = when (toast.kind) {
    LiuliToastKind.Info -> colors.accentBlue
    LiuliToastKind.Success -> Color(0xFF22C55E)
    LiuliToastKind.Warning -> Color(0xFFF59E0B)
    LiuliToastKind.Error -> if (colors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    LiuliToastKind.Loading -> colors.accentBlue
  }
  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)

  val dragFade = (1f - abs(swipeX) / 260f).coerceIn(0.25f, 1f)
  val depthAlpha = if (expanded) 1f else (1f - index * 0.14f).coerceAtLeast(0.55f)

  LiuliCard(
    modifier = modifier
      .fillMaxWidth()
      .offset { IntOffset(swipeX.roundToInt(), (peekOffset.toPx() + swipeY).roundToInt()) }
      .graphicsLayer {
        val s = enterScale.value * pileScale
        scaleX = s
        scaleY = s
        alpha = enterAlpha.value * depthAlpha * dragFade
      }
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
          )
        } else {
          Modifier
        },
      )
      .then(
        if (toast.dismissible && index == 0) {
          Modifier
            .pointerInput(toast.id) {
              detectHorizontalDragGestures(
                onDragEnd = {
                  if (abs(swipeX) > 120f) onDismiss() else swipeX = 0f
                },
                onDragCancel = { swipeX = 0f },
                onHorizontalDrag = { _, dragAmount ->
                  swipeX += dragAmount
                },
              )
            }
            .pointerInput(toast.id) {
              detectVerticalDragGestures(
                onDragEnd = {
                  val dismissed = if (side == LiuliToastSide.Top) swipeY < -64f else swipeY > 64f
                  if (dismissed) onDismiss() else swipeY = 0f
                },
                onDragCancel = { swipeY = 0f },
                onVerticalDrag = { _, dragAmount ->
                  swipeY = (swipeY + dragAmount).coerceIn(-120f, 120f)
                },
              )
            }
        } else {
          Modifier
        },
      ),
    shape = ContinuousRoundedCornerShape(LiuliToastDefaults.CornerRadius),
    tint = if (colors.isDark) 0.72f else tint,
    blur = blur,
    borderColor = borderColor,
    backdrop = backdrop,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 13.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Semantic status badge or loading spinner
      if (toast.kind == LiuliToastKind.Loading) {
        LiuliSpinner(size = 18.dp, accentColor = accentColor)
      } else {
        val glyph = when (toast.kind) {
          LiuliToastKind.Success -> "✓"
          LiuliToastKind.Info -> "i"
          LiuliToastKind.Warning -> "!"
          LiuliToastKind.Error -> "×"
          LiuliToastKind.Loading -> ""
        }
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = glyph,
            style = TextStyle(
              color = accentColor,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        BasicText(
          text = toast.message,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          style = TextStyle(
            color = textPrimary,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        if (!toast.description.isNullOrBlank()) {
          BasicText(
            text = toast.description,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
              color = textPrimary.copy(alpha = 0.68f),
              fontSize = 13.sp,
              lineHeight = 18.sp,
              fontWeight = FontWeight.Normal,
            ),
          )
        }
      }

      if (toast.actionLabel != null && toast.onAction != null) {
        Box(
          modifier = Modifier
            .height(32.dp)
            .clip(ContinuousRoundedCornerShape.Capsule)
            .background(textPrimary.copy(alpha = 0.10f))
            .clickable(
              role = Role.Button,
              onClick = {
                toast.onAction.invoke()
                onDismiss()
              },
            )
            .padding(horizontal = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = toast.actionLabel,
            style = TextStyle(
              color = textPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
        }
      }
    }
  }
}

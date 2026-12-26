package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.motion.LiuliSprings
import io.github.shumxin.liuli.core.motion.rubberBand
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Semantic button roles inside a [LiuliBottomSheet], aligned with Apple HIG and [LiuliDialog].
 */
enum class LiuliSheetActionVariant {
  /** Soft translucent fill for Cancel / Dismiss / secondary actions (zero glass-on-glass). */
  Quiet,
  /** Apple solid blue primary action (`#007AFF` light / `#0A84FF` dark) with crisp white label. */
  Solid,
  /** Destructive red label (`#FF3B30` light / `#FF453A` dark) on a soft quiet capsule. */
  Destructive,
}

/**
 * Action descriptor rendered by [LiuliBottomSheetFooter].
 */
@Immutable
data class LiuliSheetAction(
  val label: String,
  val variant: LiuliSheetActionVariant = LiuliSheetActionVariant.Quiet,
  val enabled: Boolean = true,
  val closesSheet: Boolean = true,
  val onClick: () -> Unit = {},
)

/**
 * Calibrated HIG geometry, optics, and layout helpers for [LiuliBottomSheet] (unit-testable).
 */
object LiuliBottomSheetDefaults {
  /** Concentric outer sheet corner (`14dp` button inset + `24dp` capsule radius = `38dp`, clamped to `36dp`). */
  val CornerRadius: Dp = 36.dp
  val HorizontalPadding: Dp = 18.dp
  val HandleWidth: Dp = 36.dp
  val HandleHeight: Dp = 4.5.dp
  val ActionHeight: Dp = 48.dp
  val ActionGap: Dp = 10.dp
  val Blur: Dp = 6.dp
  const val LightTint: Float = 0.85f
  const val DarkTint: Float = 0.72f
  const val DefaultDim: Float = 0.32f

  /** Stacks automatically when there are 3+ actions, unless [explicitStack] overrides. */
  fun shouldStack(actionCount: Int, explicitStack: Boolean? = null): Boolean =
    explicitStack ?: (actionCount >= 3)

  /**
   * Orders actions per Apple HIG:
   * - Horizontal row (`stacked = false`): Cancel/Quiet leading, primary Solid trailing.
   * - Vertical stack (`stacked = true`): primary Solid on top, Cancel/Quiet at bottom.
   */
  fun orderedActions(actions: List<LiuliSheetAction>, stacked: Boolean): List<LiuliSheetAction> =
    if (stacked) actions.reversed() else actions
}

/**
 * Cross-window modal Liquid Glass bottom sheet aligned with [LiuliDialog] and Apple HIG.
 *
 * Uses [LiuliCard]'s calibrated frosted glass pane (`tint = 0.85` light / `0.72` dark, `blur = 6dp`,
 * crisp hairline border, concentric `36dp` corners), rubber-band upward pull resistance, spring
 * swipe-to-dismiss, an optional circular quiet close (`×`) trigger, and [LiuliBottomSheetFooter] /
 * [LiuliBottomSheetButton] so inner actions stay concentric and never nest glass-on-glass.
 */
@Composable
fun LiuliBottomSheet(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  title: String? = null,
  subtitle: String? = null,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
  dim: Float = LiuliBottomSheetDefaults.DefaultDim,
  tint: Float = LiuliBottomSheetDefaults.LightTint,
  blur: Dp = LiuliBottomSheetDefaults.Blur,
  dismissOnClickOutside: Boolean = true,
  showCloseButton: Boolean = true,
  headerActions: (@Composable () -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current

  val dismissThresholdPx = with(density) { 120.dp.toPx() }
  val initialOffsetPx = with(density) { 420.dp.toPx() }
  val dragOffset = remember { Animatable(if (a11y.reduceMotion) 0f else initialOffsetPx) }
  var rawPull by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      dragOffset.snapTo(0f)
    } else {
      dragOffset.animateTo(0f, LiuliSprings.TabCollapse)
    }
  }

  fun animateDismiss() {
    if (a11y.reduceMotion) {
      onDismissRequest()
    } else {
      scope.launch {
        dragOffset.animateTo(initialOffsetPx, LiuliSprings.TabCollapse)
        onDismissRequest()
      }
    }
  }

  Dialog(
    onDismissRequest = ::animateDismiss,
    properties = liuliFullScreenDialogProperties(
      dismissOnBackPress = true,
      dismissOnClickOutside = dismissOnClickOutside,
    ),
  ) {
    val scrimProgress = (1f - (dragOffset.value / initialOffsetPx).coerceIn(0f, 1f))
    val scrimAlpha = dim.coerceIn(0f, 1f) * scrimProgress
    val platformDims = ConfigureLiuliFullScreenDialogWindow(
      isDarkTheme = colors.isDark,
      dimAlpha = scrimAlpha,
    )
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides backdrop,
    ) {
      val sheetShape = remember { ContinuousRoundedCornerShape(LiuliBottomSheetDefaults.CornerRadius) }
      val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(if (platformDims) Color.Transparent else Color.Black.copy(alpha = scrimAlpha))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = dismissOnClickOutside,
            onClick = ::animateDismiss,
          ),
        contentAlignment = Alignment.BottomCenter,
      ) {
        LiuliCard(
          modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .offset { IntOffset(0, dragOffset.value.roundToInt()) }
            .pointerInput(a11y.reduceMotion) {
              detectVerticalDragGestures(
                onDragStart = { rawPull = dragOffset.value },
                onDragEnd = {
                  if (dragOffset.value > dismissThresholdPx) {
                    animateDismiss()
                  } else {
                    scope.launch {
                      if (a11y.reduceMotion) {
                        dragOffset.snapTo(0f)
                      } else {
                        dragOffset.animateTo(0f, LiuliSprings.TabCollapse)
                      }
                    }
                  }
                },
                onDragCancel = {
                  scope.launch { dragOffset.animateTo(0f, LiuliSprings.TabCollapse) }
                },
                onVerticalDrag = { _, dragAmount ->
                  rawPull += dragAmount
                  val clamped = if (rawPull < 0f) {
                    rubberBand(rawPull, limit = 44f, coefficient = 0.55f)
                  } else {
                    rawPull
                  }
                  scope.launch { dragOffset.snapTo(clamped) }
                },
              )
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
            .graphicsLayer { clip = false },
          shape = sheetShape,
          tint = if (colors.isDark) LiuliBottomSheetDefaults.DarkTint else tint,
          blur = blur,
          borderColor = if (colors.isDark) {
            Color.White.copy(alpha = 0.24f)
          } else {
            Color.Black.copy(alpha = 0.08f)
          },
          backdrop = backdrop,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(
                start = LiuliBottomSheetDefaults.HorizontalPadding,
                end = LiuliBottomSheetDefaults.HorizontalPadding,
                top = 10.dp,
                bottom = 16.dp,
              ),
          ) {
            // Subtle iOS 26 drag grabber capsule
            Box(
              modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(
                  width = LiuliBottomSheetDefaults.HandleWidth,
                  height = LiuliBottomSheetDefaults.HandleHeight,
                )
                .clip(shapes.capsule)
                .background(textPrimary.copy(alpha = if (colors.isDark) 0.26f else 0.18f)),
            )

            if (title != null || subtitle != null || headerActions != null || showCloseButton) {
              Spacer(Modifier.height(14.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  if (title != null) {
                    BasicText(
                      text = title,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      style = TextStyle(
                        color = textPrimary,
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                      ),
                    )
                  }
                  if (subtitle != null) {
                    BasicText(
                      text = subtitle,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      style = TextStyle(
                        color = textPrimary.copy(alpha = 0.65f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Normal,
                      ),
                    )
                  }
                }
                if (headerActions != null) {
                  Spacer(Modifier.width(10.dp))
                  headerActions()
                } else if (showCloseButton) {
                  Spacer(Modifier.width(10.dp))
                  LiuliSheetCloseIconButton(
                    tint = textPrimary,
                    onClick = ::animateDismiss,
                  )
                }
              }
            }

            Spacer(Modifier.height(16.dp))
            content()
          }
        }
      }
    }
  }
}

/**
 * Concentric HIG footer for [LiuliBottomSheet], mirroring [LiuliDialogFooter].
 *
 * Pass actions in horizontal row order (Cancel/Quiet first, primary Solid last). Automatically lays
 * out 1–2 actions side-by-side at equal width, or reverses into a vertical stack for 3+ actions
 * (or when [stack] `= true`) so the primary action sits on top and Cancel at the bottom.
 */
@Composable
fun LiuliBottomSheetFooter(
  actions: List<LiuliSheetAction>,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  stack: Boolean? = null,
) {
  if (actions.isEmpty()) return
  val stacked = LiuliBottomSheetDefaults.shouldStack(actions.size, stack)
  val ordered = LiuliBottomSheetDefaults.orderedActions(actions, stacked)

  if (stacked) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
      verticalArrangement = Arrangement.spacedBy(LiuliBottomSheetDefaults.ActionGap),
    ) {
      ordered.forEach { action ->
        LiuliBottomSheetButton(
          label = action.label,
          variant = action.variant,
          enabled = action.enabled,
          modifier = Modifier.fillMaxWidth(),
          onClick = {
            action.onClick()
            if (action.closesSheet) onDismissRequest()
          },
        )
      }
    }
  } else {
    Row(
      modifier = modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(LiuliBottomSheetDefaults.ActionGap),
    ) {
      ordered.forEach { action ->
        LiuliBottomSheetButton(
          label = action.label,
          variant = action.variant,
          enabled = action.enabled,
          modifier = Modifier.weight(1f),
          onClick = {
            action.onClick()
            if (action.closesSheet) onDismissRequest()
          },
        )
      }
    }
  }
}

/**
 * Clean HIG modal action capsule designed specifically to sit inside [LiuliBottomSheet] without
 * glass-on-glass artifacts. Matches [LiuliDialogFooter]'s `48dp` concentric pill styling.
 */
@Composable
fun LiuliBottomSheetButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  variant: LiuliSheetActionVariant = LiuliSheetActionVariant.Quiet,
  enabled: Boolean = true,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && enabled && !a11y.reduceMotion) 0.97f else 1f,
    animationSpec = tween(120),
    label = "sheetActionScale",
  )

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val bgColor = when (variant) {
    LiuliSheetActionVariant.Solid -> {
      val base = if (colors.isDark) LiuliDialogDefaults.SolidBlueDark else LiuliDialogDefaults.SolidBlueLight
      if (pressed) base.copy(alpha = 0.86f) else base
    }
    LiuliSheetActionVariant.Quiet,
    LiuliSheetActionVariant.Destructive,
    -> textPrimary.copy(alpha = if (pressed) 0.16f else 0.10f)
  }
  val fgColor = when (variant) {
    LiuliSheetActionVariant.Solid -> Color.White
    LiuliSheetActionVariant.Quiet -> textPrimary
    LiuliSheetActionVariant.Destructive -> if (colors.isDark) {
      LiuliDialogDefaults.DestructiveRedDark
    } else {
      LiuliDialogDefaults.DestructiveRedLight
    }
  }

  Box(
    modifier = modifier
      .height(LiuliBottomSheetDefaults.ActionHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (enabled) 1f else 0.40f
      }
      .clip(ContinuousRoundedCornerShape.Capsule)
      .background(bgColor)
      .clickable(
        enabled = enabled,
        role = Role.Button,
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
      )
      .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
  ) {
    BasicText(
      text = label,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      style = TextStyle(
        color = fgColor,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

@Composable
private fun LiuliSheetCloseIconButton(
  tint: Color,
  onClick: () -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && !a11y.reduceMotion) 0.92f else 1f,
    animationSpec = tween(100),
    label = "sheetCloseScale",
  )

  Box(
    modifier = Modifier
      .size(30.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(ContinuousRoundedCornerShape.Capsule)
      .background(tint.copy(alpha = if (pressed) 0.16f else 0.09f))
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .semantics { contentDescription = "Close" },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(12.dp)) {
      val s = size.minDimension / 12f
      val stroke = 1.75f * s
      drawLine(tint.copy(alpha = 0.72f), Offset(2.2f * s, 2.2f * s), Offset(9.8f * s, 9.8f * s), strokeWidth = stroke, cap = StrokeCap.Round)
      drawLine(tint.copy(alpha = 0.72f), Offset(9.8f * s, 2.2f * s), Offset(2.2f * s, 9.8f * s), strokeWidth = stroke, cap = StrokeCap.Round)
    }
  }
}

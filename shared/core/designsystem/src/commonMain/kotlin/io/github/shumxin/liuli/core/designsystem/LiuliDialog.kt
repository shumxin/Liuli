package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Apple HIG action button variants inside [LiuliDialog].
 */
enum class LiuliDialogActionVariant {
  /** Soft neutral capsule in the pane's own tone (Cancel, neutral options). */
  Quiet,
  /** Primary action capsule in Apple system blue with white text. */
  Solid,
  /** Soft neutral capsule with Apple system red text for unintended loss (e.g. "Don't Save"). */
  Destructive,
}

/**
 * Action descriptor for [LiuliDialogFooter].
 *
 * Always supply actions in horizontal row order: **Cancel first, main action last**.
 * When stacked (3+ actions or `stack = true`), [LiuliDialogFooter] reverses the order so the
 * main action sits at the top and Cancel sits at the bottom.
 */
@Immutable
data class LiuliDialogAction(
  val label: String,
  val variant: LiuliDialogActionVariant = LiuliDialogActionVariant.Quiet,
  val enabled: Boolean = true,
  val closesDialog: Boolean = true,
  val onClick: () -> Unit = {},
)

/**
 * Spec tokens for [LiuliDialog] aligned with Liquid Glass `Dialog` (`RISE`) and Apple HIG Alerts.
 */
object LiuliDialogDefaults {
  /** Concentric outer radius: 14dp footer inset + 24dp button radius = 38dp. */
  val CornerRadius: Dp = 38.dp
  val DialogMaxWidth: Dp = 448.dp
  val AlertMaxWidth: Dp = 320.dp
  val LoadingHudMinWidth: Dp = 184.dp
  val LoadingHudMaxWidth: Dp = 236.dp
  val LoadingHudCornerRadius: Dp = 32.dp
  val LoadingIndicatorSize: Dp = 40.dp
  val LoadingProgressIndicatorSize: Dp = 52.dp
  val ContentHorizontalPadding: Dp = 22.dp
  val FooterHorizontalPadding: Dp = 14.dp
  val TopPadding: Dp = 23.dp
  val BottomPadding: Dp = 14.dp
  val ActionHeight: Dp = 48.dp
  val ActionGap: Dp = 10.dp
  val Blur: Dp = 10.25.dp
  const val DefaultDim: Float = 0.30f
  const val DefaultTint: Float = 0.60f

  val SolidBlueLight: Color = Color(0xFF0088FF)
  val SolidBlueDark: Color = Color(0xFF0091FF)
  val DestructiveRedLight: Color = Color(0xFFFF383C)
  val DestructiveRedDark: Color = Color(0xFFFF4245)

  /** Returns whether [actions] should stack vertically under Apple HIG rules. */
  fun shouldStack(actionCount: Int, explicitStack: Boolean? = null): Boolean =
    explicitStack ?: (actionCount > 2)

  /** Orders [actions] for display: unchanged in a row, reversed when stacked (main action on top). */
  fun orderedActions(actions: List<LiuliDialogAction>, stacked: Boolean): List<LiuliDialogAction> =
    if (stacked) actions.asReversed() else actions

  /** Sanitizes an optional loading progress value into `[0f, 1f]` (or `null` if indeterminate/non-finite). */
  fun resolveLoadingProgress(progress: Float?): Float? =
    progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)

  /** Formats a clamped `[0f, 1f]` progress ratio as an integer percentage string. */
  fun formatLoadingPercent(progress: Float): String =
    "${(progress.coerceIn(0f, 1f) * 100f).roundToInt()}%"
}

/**
 * Cross-window Liquid Glass Dialog (`RISE`) aligned with `GlassDialog` and Apple HIG Alerts.
 *
 * Rises centered over the dimmed screen from `92%` scale on an underdamped spring with `38dp`
 * concentric corners (`14dp` button inset + `24dp` capsule radius) and `10.25dp` frosted glass.
 * Set [alert] = `true` for a narrower (`320dp`) non-outside-dismissible alert dialog.
 */
@Composable
fun LiuliDialog(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  alert: Boolean = false,
  dim: Float = LiuliDialogDefaults.DefaultDim,
  tint: Float = LiuliDialogDefaults.DefaultTint,
  blur: Dp = LiuliDialogDefaults.Blur,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
  dismissOnClickOutside: Boolean = !alert,
  dismissOnBackPress: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility

  val scaleProgress = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  val alphaProgress = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      scaleProgress.snapTo(1f)
      alphaProgress.snapTo(1f)
    } else {
      alphaProgress.animateTo(1f, tween(durationMillis = 200))
    }
  }
  LaunchedEffect(a11y.reduceMotion) {
    if (!a11y.reduceMotion) {
      scaleProgress.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 280f))
    }
  }

  Dialog(
    onDismissRequest = onDismissRequest,
    properties = liuliFullScreenDialogProperties(
      dismissOnBackPress = dismissOnBackPress,
      dismissOnClickOutside = dismissOnClickOutside,
    ),
  ) {
    val sT = scaleProgress.value
    val aT = alphaProgress.value.coerceIn(0f, 1f)
    val scrimAlpha = dim.coerceIn(0f, 1f) * aT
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
      val maxWidth = if (alert) LiuliDialogDefaults.AlertMaxWidth else LiuliDialogDefaults.DialogMaxWidth

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(if (platformDims) Color.Transparent else Color.Black.copy(alpha = scrimAlpha))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = dismissOnClickOutside,
            onClick = onDismissRequest,
          )
          .imePadding(),
        contentAlignment = Alignment.Center,
      ) {
        LiuliCard(
          modifier = modifier
            .padding(horizontal = 16.dp)
            .widthIn(min = 280.dp, max = maxWidth)
            .fillMaxWidth()
            .graphicsLayer {
              val s = 0.92f + 0.08f * sT
              scaleX = s
              scaleY = s
              alpha = aT
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
          shape = ContinuousRoundedCornerShape(LiuliDialogDefaults.CornerRadius),
          tint = if (colors.isDark) 0.72f else tint,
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
                start = LiuliDialogDefaults.ContentHorizontalPadding,
                end = LiuliDialogDefaults.ContentHorizontalPadding,
                top = LiuliDialogDefaults.TopPadding,
                bottom = LiuliDialogDefaults.BottomPadding,
              ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
          )
        }
      }
    }
  }
}

/**
 * Leading circular icon badge above [LiuliDialogTitle] (`48dp` circle, `8%` ink fill).
 */
@Composable
fun LiuliDialogIcon(
  modifier: Modifier = Modifier,
  content: @Composable (tint: Color) -> Unit,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  Box(
    modifier = modifier
      .size(48.dp)
      .clip(CircleShape)
      .background(tint.copy(alpha = 0.08f)),
    contentAlignment = Alignment.Center,
  ) {
    content(tint)
  }
}

/**
 * Text-glyph convenience overload for [LiuliDialogIcon].
 */
@Composable
fun LiuliDialogIcon(
  glyph: String,
  modifier: Modifier = Modifier,
) {
  LiuliDialogIcon(modifier = modifier) { tint ->
    BasicText(
      text = glyph,
      style = TextStyle(
        color = tint,
        fontSize = 22.sp,
        fontWeight = FontWeight.Medium,
      ),
    )
  }
}

/**
 * HIG title for [LiuliDialog] (`17sp`, `22sp` line height, `SemiBold`).
 */
@Composable
fun LiuliDialogTitle(
  text: String,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val tint = if (colors.isDark) Color.White else Color(0xFF171717)
  BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(
      color = tint,
      fontSize = 17.sp,
      lineHeight = 22.sp,
      fontWeight = FontWeight.SemiBold,
    ),
  )
}

/**
 * HIG supporting description for [LiuliDialog] (`15sp`, `20sp` line height, `70%` alpha).
 */
@Composable
fun LiuliDialogDescription(
  text: String,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val tint = (if (colors.isDark) Color.White else Color(0xFF171717)).copy(alpha = 0.70f)
  BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(
      color = tint,
      fontSize = 15.sp,
      lineHeight = 20.sp,
      fontWeight = FontWeight.Normal,
    ),
  )
}

/**
 * HIG concentric footer for [LiuliDialog].
 *
 * Pass actions in horizontal row order (Cancel first, main action last). Automatically lays out
 * 1–2 actions side-by-side at equal width, or reverses into a vertical stack when there are 3+
 * actions (or [stack] = `true`) so the main action sits on top and Cancel at the bottom.
 */
@Composable
fun LiuliDialogFooter(
  actions: List<LiuliDialogAction>,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  stack: Boolean? = null,
) {
  if (actions.isEmpty()) return
  val stacked = LiuliDialogDefaults.shouldStack(actions.size, stack)
  val ordered = LiuliDialogDefaults.orderedActions(actions, stacked)

  // Offset outward by -8dp horizontally relative to the 22dp text inset so buttons sit 14dp from
  // the outer edge (14dp + 24dp capsule radius = 38dp concentric outer corners).
  if (stacked) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .padding(top = 6.dp),
      verticalArrangement = Arrangement.spacedBy(LiuliDialogDefaults.ActionGap),
    ) {
      ordered.forEach { action ->
        LiuliDialogActionButton(
          action = action,
          onDismissRequest = onDismissRequest,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  } else {
    Row(
      modifier = modifier
        .fillMaxWidth()
        .padding(top = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(LiuliDialogDefaults.ActionGap),
    ) {
      ordered.forEach { action ->
        LiuliDialogActionButton(
          action = action,
          onDismissRequest = onDismissRequest,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun LiuliDialogActionButton(
  action: LiuliDialogAction,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && action.enabled && !a11y.reduceMotion) 0.97f else 1f,
    animationSpec = tween(120),
    label = "dialogActionScale",
  )

  val textPrimary = if (colors.isDark) Color.White else Color(0xFF171717)
  val bgColor = when (action.variant) {
    LiuliDialogActionVariant.Solid -> if (colors.isDark) {
      LiuliDialogDefaults.SolidBlueDark
    } else {
      LiuliDialogDefaults.SolidBlueLight
    }
    LiuliDialogActionVariant.Quiet,
    LiuliDialogActionVariant.Destructive,
    -> textPrimary.copy(alpha = if (pressed) 0.16f else 0.10f)
  }
  val fgColor = when (action.variant) {
    LiuliDialogActionVariant.Solid -> Color.White
    LiuliDialogActionVariant.Quiet -> textPrimary
    LiuliDialogActionVariant.Destructive -> if (colors.isDark) {
      LiuliDialogDefaults.DestructiveRedDark
    } else {
      LiuliDialogDefaults.DestructiveRedLight
    }
  }

  Box(
    modifier = modifier
      .height(LiuliDialogDefaults.ActionHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (action.enabled) 1f else 0.40f
      }
      .clip(ContinuousRoundedCornerShape.Capsule)
      .background(bgColor)
      .clickable(
        enabled = action.enabled,
        role = Role.Button,
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          action.onClick()
          if (action.closesDialog) onDismissRequest()
        },
      )
      .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
  ) {
    BasicText(
      text = action.label,
      style = TextStyle(
        color = fgColor,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
  }
}

/**
 * Standard Liuli confirmation dialog built on the HIG [LiuliDialog] shell and [LiuliDialogFooter].
 */
@Composable
fun LiuliConfirmDialog(
  title: String,
  message: String,
  confirmText: String,
  onConfirm: () -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  dismissText: String? = "Cancel",
  destructive: Boolean = false,
  alert: Boolean = false,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
) {
  LiuliDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    alert = alert,
    backdrop = backdrop,
  ) {
    LiuliDialogTitle(title)
    LiuliDialogDescription(message)
    val actions = buildList {
      if (dismissText != null) {
        add(LiuliDialogAction(label = dismissText, variant = LiuliDialogActionVariant.Quiet))
      }
      add(
        LiuliDialogAction(
          label = confirmText,
          variant = if (destructive) LiuliDialogActionVariant.Destructive else LiuliDialogActionVariant.Solid,
          onClick = onConfirm,
        ),
      )
    }
    LiuliDialogFooter(actions = actions, onDismissRequest = onDismissRequest)
  }
}

/**
 * Single-choice selection dialog embedding a Layer 3 [LiuliInsetCard] list inside a [LiuliDialog].
 */
@Composable
fun LiuliChoiceDialog(
  title: String,
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
) {
  val colors = LiuliTheme.colors

  LiuliDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    backdrop = backdrop,
  ) {
    LiuliDialogTitle(title)
    LiuliInsetCard(
      modifier = Modifier.fillMaxWidth(),
      shape = LiuliTheme.shapes.lg,
      contentPadding = PaddingValues(vertical = 4.dp),
    ) {
      options.forEachIndexed { index, option ->
        val selected = index == selectedIndex
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(
              role = Role.RadioButton,
              onClick = {
                onSelect(index)
                onDismissRequest()
              },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = option,
            style = TextStyle(
              color = if (selected) colors.accentBlue else colors.inkPrimary,
              fontSize = 14.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
          )
          BasicText(
            text = if (selected) "✓" else "",
            style = TextStyle(
              color = colors.accentBlue,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
        if (index < options.lastIndex) {
          LiuliHairlineDivider()
        }
      }
    }
    LiuliDialogFooter(
      actions = listOf(LiuliDialogAction(label = "Close", variant = LiuliDialogActionVariant.Quiet)),
      onDismissRequest = onDismissRequest,
    )
  }
}

/**
 * Luminous Liquid Glass circular loading indicator used by [LiuliLoadingDialog] and reusable inside
 * custom [LiuliDialog] content.
 *
 * - When [progress] is `null`, renders a continuous tapered sweep comet arc (`900ms/rev`) over an
 *   etched glass ring groove (automatically switching to a gentle breathing opacity pulse when
 *   `reduceMotion` is enabled).
 * - When [progress] is provided (`0f..1f`), renders a smooth determinate radial progress ring with
 *   centered tabular percentage readout.
 */
@Composable
fun LiuliDialogLoadingIndicator(
  modifier: Modifier = Modifier,
  progress: Float? = null,
  size: Dp = if (progress != null) {
    LiuliDialogDefaults.LoadingProgressIndicatorSize
  } else {
    LiuliDialogDefaults.LoadingIndicatorSize
  },
  accentColor: Color = Color.Unspecified,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val resolvedProgress = LiuliDialogDefaults.resolveLoadingProgress(progress)
  val ink = if (colors.isDark) Color.White else Color(0xFF171717)
  val activeColor = when {
    accentColor != Color.Unspecified -> accentColor
    resolvedProgress != null -> if (colors.isDark) {
      LiuliDialogDefaults.SolidBlueDark
    } else {
      LiuliDialogDefaults.SolidBlueLight
    }
    else -> ink
  }
  val grooveColor = ink.copy(alpha = if (colors.isDark) 0.14f else 0.10f)

  val animatedProgress by animateFloatAsState(
    targetValue = resolvedProgress ?: 0f,
    animationSpec = if (a11y.reduceMotion) tween(1) else tween(durationMillis = 180),
    label = "dialogLoadingProgress",
  )

  var rotationDeg by remember { mutableFloatStateOf(0f) }
  var reducedPulse by remember { mutableFloatStateOf(1f) }
  LaunchedEffect(resolvedProgress == null, a11y.reduceMotion) {
    if (resolvedProgress != null) {
      reducedPulse = 1f
      return@LaunchedEffect
    }
    var lastNanos = 0L
    var elapsedSec = 0f
    while (true) {
      withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNanos = now
        if (a11y.reduceMotion) {
          elapsedSec += dt
          reducedPulse = 0.50f + 0.50f * ((sin(elapsedSec * PI.toFloat() * 1.4f) + 1f) * 0.5f)
        } else {
          // 900ms per revolution (400 deg/sec)
          rotationDeg = (rotationDeg + dt * 400f) % 360f
        }
      }
    }
  }

  Box(
    modifier = modifier.size(size),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = (this.size.minDimension * 0.088f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
      val inset = strokePx * 0.5f
      val arcSize = Size(
        (this.size.width - strokePx).coerceAtLeast(1f),
        (this.size.height - strokePx).coerceAtLeast(1f),
      )
      val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
      val radius = arcSize.minDimension * 0.5f

      drawCircle(
        color = grooveColor,
        radius = radius,
        center = center,
        style = Stroke(width = strokePx),
      )

      if (resolvedProgress != null) {
        val sweep = (animatedProgress.coerceIn(0f, 1f) * 360f)
        if (sweep > 0.5f) {
          drawArc(
            color = activeColor,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }
      } else {
        val alpha = reducedPulse.coerceIn(0f, 1f)
        val sweepBrush = Brush.sweepGradient(
          colorStops = arrayOf(
            0.00f to activeColor.copy(alpha = 0f),
            0.16f to activeColor.copy(alpha = 0f),
            0.56f to activeColor.copy(alpha = 0.36f * alpha),
            0.86f to activeColor.copy(alpha = 0.92f * alpha),
            1.00f to activeColor.copy(alpha = 0.92f * alpha),
          ),
          center = center,
        )
        rotate(degrees = rotationDeg, pivot = center) {
          drawArc(
            brush = sweepBrush,
            startAngle = 58f,
            sweepAngle = 252f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
          )
        }
      }
    }

    if (resolvedProgress != null) {
      BasicText(
        text = LiuliDialogDefaults.formatLoadingPercent(animatedProgress),
        style = TextStyle(
          color = ink,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          fontFeatureSettings = "tnum",
        ),
      )
    }
  }
}

/**
 * Cross-window Liquid Glass Loading Dialog (`RISE`) aligned with [LiuliDialog]'s frosted glass
 * aesthetics and COUI-Kit's compact centered loading HUD ergonomics.
 *
 * - Pass [message] alone for a compact square-ish frosted HUD (`184..236dp`, `32dp` corners) that
 *   blocks outside taps while an async task runs.
 * - Supply [progress] (`0f..1f`) to switch seamlessly from the indeterminate comet spinner to a
 *   determinate radial progress ring with live tabular percentage.
 * - Supply [cancelText] + [onCancel] (or [description]) to expand cleanly into an alert-proportioned
 *   glass modal (`38dp` concentric corners) with a full-width quiet Cancel capsule.
 */
@Composable
fun LiuliLoadingDialog(
  message: String,
  modifier: Modifier = Modifier,
  description: String? = null,
  progress: Float? = null,
  cancelText: String? = null,
  onCancel: (() -> Unit)? = null,
  onDismissRequest: (() -> Unit)? = null,
  dismissOnClickOutside: Boolean = false,
  dismissOnBackPress: Boolean = onDismissRequest != null,
  accentColor: Color = Color.Unspecified,
  dim: Float = LiuliDialogDefaults.DefaultDim,
  tint: Float = LiuliDialogDefaults.DefaultTint,
  blur: Dp = LiuliDialogDefaults.Blur,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
) {
  require(message.isNotBlank()) { "LiuliLoadingDialog message must not be blank" }
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility

  val resolvedProgress = LiuliDialogDefaults.resolveLoadingProgress(progress)
  val hasCancelAction = !cancelText.isNullOrBlank() && (onCancel != null || onDismissRequest != null)
  val isCompactHud = !hasCancelAction && description.isNullOrBlank()
  val effectiveDismiss = onDismissRequest ?: onCancel ?: {}
  val allowBackDismiss = dismissOnBackPress && (onDismissRequest != null || onCancel != null)
  val allowOutsideDismiss = dismissOnClickOutside && (onDismissRequest != null || onCancel != null)

  val scaleProgress = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  val alphaProgress = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      scaleProgress.snapTo(1f)
      alphaProgress.snapTo(1f)
    } else {
      alphaProgress.animateTo(1f, tween(durationMillis = 180))
    }
  }
  LaunchedEffect(a11y.reduceMotion) {
    if (!a11y.reduceMotion) {
      scaleProgress.animateTo(1f, spring(dampingRatio = 0.66f, stiffness = 300f))
    }
  }

  Dialog(
    onDismissRequest = effectiveDismiss,
    properties = liuliFullScreenDialogProperties(
      dismissOnBackPress = allowBackDismiss,
      dismissOnClickOutside = allowOutsideDismiss,
    ),
  ) {
    val sT = scaleProgress.value
    val aT = alphaProgress.value.coerceIn(0f, 1f)
    val scrimAlpha = dim.coerceIn(0f, 1f) * aT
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
      val cornerRadius = if (isCompactHud) {
        LiuliDialogDefaults.LoadingHudCornerRadius
      } else {
        LiuliDialogDefaults.CornerRadius
      }
      val minWidth = if (isCompactHud) LiuliDialogDefaults.LoadingHudMinWidth else 264.dp
      val maxWidth = if (isCompactHud) LiuliDialogDefaults.LoadingHudMaxWidth else LiuliDialogDefaults.AlertMaxWidth

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(if (platformDims) Color.Transparent else Color.Black.copy(alpha = scrimAlpha))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = allowOutsideDismiss,
            onClick = effectiveDismiss,
          ),
        contentAlignment = Alignment.Center,
      ) {
        LiuliCard(
          modifier = modifier
            .padding(horizontal = 24.dp)
            .widthIn(min = minWidth, max = maxWidth)
            .then(if (isCompactHud) Modifier else Modifier.fillMaxWidth())
            .graphicsLayer {
              val s = 0.92f + 0.08f * sT
              scaleX = s
              scaleY = s
              alpha = aT
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
          shape = ContinuousRoundedCornerShape(cornerRadius),
          tint = if (colors.isDark) 0.72f else tint,
          blur = blur,
          borderColor = if (colors.isDark) {
            Color.White.copy(alpha = 0.24f)
          } else {
            Color.Black.copy(alpha = 0.08f)
          },
          backdrop = backdrop,
          contentAlignment = Alignment.Center,
        ) {
          val ink = if (colors.isDark) Color.White else Color(0xFF171717)
          Column(
            modifier = Modifier
              .then(
                if (isCompactHud) {
                  Modifier.widthIn(min = minWidth, max = maxWidth).heightIn(min = 136.dp)
                } else {
                  Modifier.fillMaxWidth()
                },
              )
              .padding(
                start = if (isCompactHud) 22.dp else LiuliDialogDefaults.ContentHorizontalPadding,
                end = if (isCompactHud) 22.dp else LiuliDialogDefaults.ContentHorizontalPadding,
                top = if (isCompactHud) 26.dp else 28.dp,
                bottom = if (hasCancelAction) LiuliDialogDefaults.BottomPadding else 24.dp,
              )
              .semantics(mergeDescendants = true) {
                progressBarRangeInfo = if (resolvedProgress != null) {
                  ProgressBarRangeInfo(resolvedProgress, 0f..1f)
                } else {
                  ProgressBarRangeInfo.Indeterminate
                }
                liveRegion = LiveRegionMode.Polite
              },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
          ) {
            LiuliDialogLoadingIndicator(
              progress = resolvedProgress,
              accentColor = accentColor,
            )

            BasicText(
              text = message,
              style = TextStyle(
                color = ink,
                fontSize = if (isCompactHud) 15.sp else 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
              ),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )

            if (!description.isNullOrBlank()) {
              BasicText(
                text = description,
                style = TextStyle(
                  color = ink.copy(alpha = 0.68f),
                  fontSize = 13.5.sp,
                  lineHeight = 18.sp,
                  fontWeight = FontWeight.Normal,
                  textAlign = TextAlign.Center,
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }

            if (hasCancelAction) {
              val cancelLabel = cancelText.orEmpty()
              LiuliDialogFooter(
                actions = listOf(
                  LiuliDialogAction(
                    label = cancelLabel,
                    variant = LiuliDialogActionVariant.Quiet,
                    closesDialog = false,
                    onClick = { (onCancel ?: onDismissRequest)?.invoke() },
                  ),
                ),
                onDismissRequest = effectiveDismiss,
              )
            }
          }
        }
      }
    }
  }
}

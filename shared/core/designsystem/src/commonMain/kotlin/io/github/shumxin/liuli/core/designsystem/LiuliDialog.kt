package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides backdrop,
    ) {
      val sT = scaleProgress.value
      val aT = alphaProgress.value.coerceIn(0f, 1f)
      val maxWidth = if (alert) LiuliDialogDefaults.AlertMaxWidth else LiuliDialogDefaults.DialogMaxWidth

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f) * aT))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = dismissOnClickOutside,
            onClick = onDismissRequest,
          ),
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

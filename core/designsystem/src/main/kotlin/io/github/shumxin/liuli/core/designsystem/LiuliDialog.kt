package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliSprings
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode

/**
 * Cross-window Liquid Glass dialog shell.
 *
 * Explicitly propagates theme, performance mode, accessibility settings, and the host window's
 * [LiuliBackdropState] into the Android `Dialog` window so the dialog refracts the live screen
 * behind it without losing styling or dimming unexpectedly.
 */
@Composable
fun LiuliDialog(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
  dismissOnClickOutside: Boolean = true,
  dismissOnBackPress: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility

  val enterProgress = remember { Animatable(if (a11y.reduceMotion) 1f else 0f) }
  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      enterProgress.snapTo(1f)
    } else {
      enterProgress.animateTo(1f, LiuliSprings.LiquidAdhesion)
    }
  }

  Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(
      dismissOnBackPress = dismissOnBackPress,
      dismissOnClickOutside = dismissOnClickOutside,
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides backdrop,
    ) {
      val t = enterProgress.value
      val dialogStyle = remember(colors.isDark) {
        LiuliStyle.Regular.copy(
          scrimOpacity = if (colors.isDark) 0.28f else 0.32f,
          rimStyle = LiuliRimStyle.Diagonal,
          shadowElevation = 18.dp,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.36f * t.coerceIn(0f, 1f)))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = dismissOnClickOutside,
            onClick = onDismissRequest,
          ),
        contentAlignment = Alignment.Center,
      ) {
        LiuliSurface(
          modifier = modifier
            .padding(horizontal = 24.dp)
            .widthIn(min = 280.dp, max = 380.dp)
            .fillMaxWidth()
            .graphicsLayer {
              val s = 0.92f + 0.08f * t
              scaleX = s
              scaleY = s
              alpha = t.coerceIn(0f, 1f)
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            ),
          shape = shapes.xxxl,
          style = dialogStyle,
          backdrop = backdrop,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(22.dp),
            content = content,
          )
        }
      }
    }
  }
}

/**
 * Standard Liuli confirmation dialog with concentric action buttons.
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
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
) {
  val colors = LiuliTheme.colors

  LiuliDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    backdrop = backdrop,
  ) {
    BasicText(
      text = title,
      style = TextStyle(
        color = colors.inkPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        shadow = liuliTextShadow(),
      ),
    )
    Spacer(Modifier.height(10.dp))
    BasicText(
      text = message,
      style = TextStyle(
        color = colors.inkSecondary,
        fontSize = 14.sp,
        lineHeight = 20.sp,
      ),
    )
    Spacer(Modifier.height(20.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (dismissText != null) {
        LiuliButton(
          text = dismissText,
          onClick = onDismissRequest,
        )
      }
      LiuliButton(
        text = confirmText,
        primary = true,
        accentColor = if (destructive) colors.accentCoral else colors.accentBlue,
        onClick = {
          onConfirm()
          onDismissRequest()
        },
      )
    }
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
    BasicText(
      text = title,
      style = TextStyle(
        color = colors.inkPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        shadow = liuliTextShadow(),
      ),
    )
    Spacer(Modifier.height(14.dp))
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
    Spacer(Modifier.height(14.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      LiuliButton(text = "Close", onClick = onDismissRequest)
    }
  }
}

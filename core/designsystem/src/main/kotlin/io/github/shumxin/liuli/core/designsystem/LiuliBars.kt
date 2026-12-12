package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState

/**
 * Scroll-reactive collapsing Liquid Glass top app bar.
 *
 * Transitions smoothly from an expanded large-title header (`collapseProgress = 0f`) to a compact
 * floating Liuli capsule (`collapseProgress = 1f`), paired with [LiuliScrollEdgeEffect].
 */
@Composable
fun LiuliCollapsingTopAppBar(
  title: String,
  collapseProgress: () -> Float,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  backdrop: LiuliBackdropState? = null,
  navigationIcon: (@Composable () -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val colors = LiuliTheme.colors
  val p = collapseProgress().coerceIn(0f, 1f)

  Box(modifier = modifier.fillMaxWidth()) {
    LiuliScrollEdgeEffect(
      scrollProgress = collapseProgress,
      edge = LiuliScrollEdge.Top,
      height = (118 - 18 * p).dp,
    )

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (navigationIcon != null) {
          navigationIcon()
        }

        LiuliSurface(
          modifier = Modifier
            .weight(1f)
            .height(46.dp),
          shape = LiuliTheme.shapes.capsule,
          style = LiuliStyle.Regular.copy(
            rimStyle = LiuliRimStyle.Field,
            shadowElevation = (6 + 4 * p).dp,
          ),
          backdrop = backdrop,
          contentAlignment = Alignment.CenterStart,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            BasicText(
              text = title,
              modifier = Modifier.graphicsLayer { alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f) },
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                shadow = liuliTextShadow(),
              ),
            )
            if (subtitle != null) {
              BasicText(
                text = subtitle,
                style = TextStyle(
                  color = colors.inkSecondary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  shadow = liuliTextShadow(),
                ),
              )
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          content = actions,
        )
      }

      val expandedHeight = ((1f - p) * 38f).dp
      if (expandedHeight > 1.dp) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(expandedHeight)
            .padding(start = 6.dp, top = 4.dp)
            .graphicsLayer {
              alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
              translationY = -p * 12f
            },
          contentAlignment = Alignment.CenterStart,
        ) {
          BasicText(
            text = title,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 26.sp,
              fontWeight = FontWeight.Bold,
              shadow = liuliTextShadow(),
            ),
          )
        }
      }
    }
  }
}

/**
 * Floating capsule Liquid Glass search bar with clear trigger and subtle focus ring.
 */
@Composable
fun LiuliSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  placeholder: String = "Search components...",
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  var focused by remember { mutableStateOf(false) }

  LiuliSurface(
    modifier = modifier
      .fillMaxWidth()
      .height(46.dp)
      .then(
        if (focused) {
          Modifier.border(
            width = 1.dp,
            color = colors.inkPrimary.copy(alpha = 0.38f),
            shape = LiuliTheme.shapes.capsule,
          )
        } else {
          Modifier
        }
      ),
    shape = LiuliTheme.shapes.capsule,
    style = LiuliStyle.Control.copy(
      scrimOpacity = if (colors.isDark) 0.18f else 0.22f,
      rimStyle = LiuliRimStyle.Field,
      shadowElevation = 8.dp,
    ),
    backdrop = backdrop,
    contentAlignment = Alignment.CenterStart,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      BasicText(
        text = "⌕",
        style = TextStyle(
          color = colors.inkSecondary,
          fontSize = 18.sp,
          fontWeight = FontWeight.SemiBold,
        ),
      )

      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          BasicText(
            text = placeholder,
            style = TextStyle(
              color = colors.inkTertiary,
              fontSize = 14.sp,
            ),
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
          textStyle = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
          ),
          cursorBrush = SolidColor(colors.accentBlue),
        )
      }

      if (query.isNotEmpty()) {
        BasicText(
          text = "✕",
          modifier = Modifier
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              role = Role.Button,
              onClick = { onQueryChange("") },
            )
            .padding(4.dp),
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }
  }
}

/**
 * Floating horizontal capsule toolbar hosting action icons or compact buttons.
 */
@Composable
fun LiuliFloatingToolbar(
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = null,
  contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
  content: @Composable RowScope.() -> Unit,
) {
  LiuliSurface(
    modifier = modifier.height(52.dp),
    shape = LiuliTheme.shapes.capsule,
    style = LiuliStyle.Regular.copy(
      rimStyle = LiuliRimStyle.Field,
      shadowElevation = 12.dp,
    ),
    backdrop = backdrop,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(contentPadding),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )
  }
}

/**
 * Tactile Liquid Glass Floating Action Button (circular icon or extended label + glyph).
 */
@Composable
fun LiuliFab(
  onClick: () -> Unit,
  glyph: String,
  modifier: Modifier = Modifier,
  label: String? = null,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  backdrop: LiuliBackdropState? = null,
) {
  val a11y = LiuliTheme.accessibility
  val interactiveState = rememberLiuliInteractiveState()
  val style = remember(accentColor) {
    LiuliStyle.Control.copy(
      tintColor = accentColor.copy(alpha = 0.62f),
      rimStyle = LiuliRimStyle.Diagonal,
      shadowElevation = 14.dp,
    )
  }

  LiuliSurface(
    modifier = modifier
      .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
      .liuliInteractiveFeedback(
        state = interactiveState,
        accessibility = a11y,
        pressScale = 1.06f,
        enableDragSquish = true,
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        role = Role.Button,
        onClick = onClick,
      ),
    shape = LiuliTheme.shapes.capsule,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = if (label != null) 18.dp else 0.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BasicText(
        text = glyph,
        style = TextStyle(
          color = Color.White,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          shadow = liuliTextShadow(isDark = true),
        ),
      )
      if (label != null) {
        BasicText(
          text = label,
          style = TextStyle(
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            shadow = liuliTextShadow(isDark = true),
          ),
        )
      }
    }
  }
}

/**
 * Responsive split-capsule bottom engagement bar (inspired by XHSNative's real-world feed bar).
 *
 * Splits into a left comment/input pill and a right action cluster (`10.dp` gap), and gracefully
 * collapses the left pill into a compact `48.dp` icon-only circle whenever right-side counters
 * reduce available width below `92.dp`.
 */
@Composable
fun LiuliActionBar(
  inputPlaceholder: String,
  onInputClick: () -> Unit,
  modifier: Modifier = Modifier,
  backdrop: LiuliBackdropState? = null,
  actions: @Composable RowScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val barStyle = remember(colors.isDark) {
    LiuliStyle.DenseTextBar.copy(
      scrimOpacity = if (colors.isDark) 0.34f else 0.40f,
      shadowElevation = 12.dp,
    )
  }

  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val compactLeft = maxWidth < 260.dp

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Left comment / quick-input pill (collapses cleanly to 48dp circle on narrow widths)
      LiuliSurface(
        modifier = if (compactLeft) {
          Modifier.size(48.dp)
        } else {
          Modifier
            .weight(1f)
            .height(48.dp)
        }.clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onInputClick,
        ),
        shape = LiuliTheme.shapes.capsule,
        style = barStyle,
        backdrop = backdrop,
        contentAlignment = if (compactLeft) Alignment.Center else Alignment.CenterStart,
      ) {
        if (compactLeft) {
          BasicText(
            text = "✎",
            style = TextStyle(color = colors.inkPrimary, fontSize = 16.sp),
          )
        } else {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BasicText(
              text = "✎",
              style = TextStyle(color = colors.inkSecondary, fontSize = 14.sp),
            )
            BasicText(
              text = inputPlaceholder,
              maxLines = 1,
              style = TextStyle(
                color = colors.inkSecondary,
                fontSize = 13.sp,
                shadow = liuliTextShadow(),
              ),
            )
          }
        }
      }

      // Right engagement cluster capsule
      LiuliSurface(
        modifier = Modifier.height(48.dp),
        shape = LiuliTheme.shapes.capsule,
        style = barStyle,
        backdrop = backdrop,
        contentAlignment = Alignment.Center,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          content = actions,
        )
      }
    }
  }
}

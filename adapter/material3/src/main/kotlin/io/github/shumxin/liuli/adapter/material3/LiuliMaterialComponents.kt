package io.github.shumxin.liuli.adapter.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliSurface
import io.github.shumxin.liuli.core.designsystem.LiuliTabBarDefaults
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliTopAppBarDefaults
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Material 3-aware [LiuliSurface] that propagates [LocalContentColor] to descendant Material 3
 * `Text`, `Icon`, and progress composables.
 *
 * When [contentColor] is [Color.Unspecified], it defaults to `Color.White` for strongly tinted
 * surfaces (`style.tintColor.alpha >= 0.35f`) and [LiuliTheme.colors].inkPrimary otherwise.
 */
@Composable
fun LiuliMaterialSurface(
  modifier: Modifier = Modifier,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.xxl,
  style: LiuliStyle = LiuliStyle.Regular,
  contentColor: Color = Color.Unspecified,
  backdrop: LiuliBackdropState? = null,
  interactiveState: LiuliInteractiveState? = null,
  neighbors: List<LiuliNeighbor> = emptyList(),
  cohesionRadiusPx: Float = 0f,
  contentAlignment: Alignment = Alignment.TopStart,
  content: @Composable BoxScope.() -> Unit,
) {
  val resolvedContentColor = when {
    contentColor.isSpecified -> contentColor
    style.tintColor.isSpecified && style.tintColor.alpha >= 0.35f -> Color.White
    else -> LiuliTheme.colors.inkPrimary
  }

  LiuliSurface(
    modifier = modifier,
    shape = shape,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionRadiusPx,
    contentAlignment = contentAlignment,
  ) {
    CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
      content()
    }
  }
}

/**
 * Circular [LiuliIconButton] overload accepting a Material [ImageVector] directly.
 */
@Composable
fun LiuliMaterialIconButton(
  onClick: () -> Unit,
  imageVector: ImageVector,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  size: Dp = 44.dp,
  iconSize: Dp = 20.dp,
  tint: Color = LiuliTheme.colors.inkPrimary,
  style: LiuliStyle = LiuliStyle.Control,
  backdrop: LiuliBackdropState? = null,
) {
  LiuliIconButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    size = size,
    style = style,
    backdrop = backdrop,
  ) {
    Icon(
      imageVector = imageVector,
      contentDescription = contentDescription,
      modifier = Modifier.size(iconSize),
      tint = if (enabled) tint else tint.copy(alpha = 0.42f),
    )
  }
}

/**
 * Tactile Liquid Glass Floating Action Button accepting a Material [ImageVector] and optional
 * extended text label, tinted from Material 3's [MaterialTheme.colorScheme.primary] by default.
 */
@Composable
fun LiuliMaterialFab(
  onClick: () -> Unit,
  imageVector: ImageVector,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  label: String? = null,
  containerColor: Color = MaterialTheme.colorScheme.primary,
  contentColor: Color = MaterialTheme.colorScheme.onPrimary,
  backdrop: LiuliBackdropState? = null,
) {
  val a11y = LiuliTheme.accessibility
  val interactiveState = rememberLiuliInteractiveState()
  val style = remember(containerColor) {
    LiuliStyle.Control.copy(
      tintColor = containerColor.copy(alpha = 0.66f),
      rimStyle = LiuliRimStyle.Diagonal,
      shadowElevation = 14.dp,
    )
  }

  LiuliMaterialSurface(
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
    contentColor = contentColor,
    backdrop = backdrop,
    interactiveState = interactiveState,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = if (label != null) 18.dp else 0.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = Modifier.size(22.dp),
        tint = contentColor,
      )
      if (label != null) {
        Text(
          text = label,
          color = contentColor,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

/**
 * Material 3 drop-in scaffold bridging [LiuliBackdropHost] with Material 3 conventions
 * (`containerColor`, `contentColor`, `snackbarHost`, and inset-aware `PaddingValues`).
 *
 * Allows existing Material 3 screens to adopt floating Liuli bars, dialogs, and sheets
 * incrementally without risking cyclic `RenderNode` self-sampling.
 */
@Composable
fun LiuliMaterialScaffold(
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.background,
  contentColor: Color = MaterialTheme.colorScheme.onBackground,
  contentWindowInsets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
  topBarClearance: Dp = LiuliTopAppBarDefaults.ContentTopPadding,
  bottomBarClearance: Dp = LiuliTabBarDefaults.ContentBottomPadding,
  backdrop: LiuliBackdropState = rememberLiuliBackdropState(backgroundColor = containerColor),
  topBar: (@Composable () -> Unit)? = null,
  bottomBar: (@Composable () -> Unit)? = null,
  snackbarHost: (@Composable () -> Unit)? = null,
  floatingActionButton: (@Composable () -> Unit)? = null,
  content: @Composable (PaddingValues) -> Unit,
) {
  val layoutDirection = LocalLayoutDirection.current
  val insetPadding = contentWindowInsets.asPaddingValues()
  val contentPadding = PaddingValues(
    start = insetPadding.calculateStartPadding(layoutDirection),
    top = insetPadding.calculateTopPadding() + if (topBar != null) topBarClearance else 0.dp,
    end = insetPadding.calculateEndPadding(layoutDirection),
    bottom = insetPadding.calculateBottomPadding() + if (bottomBar != null) bottomBarClearance else 0.dp,
  )

  LiuliBackdropHost(
    backdrop = backdrop,
    modifier = modifier
      .fillMaxSize()
      .background(containerColor),
    content = {
      CompositionLocalProvider(LocalContentColor provides contentColor) {
        content(contentPadding)
      }
    },
    overlay = {
      CompositionLocalProvider(LocalContentColor provides LiuliTheme.colors.inkPrimary) {
        if (topBar != null) {
          Box(modifier = Modifier.align(Alignment.TopCenter)) {
            topBar()
          }
        }

        if (snackbarHost != null) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .navigationBarsPadding()
              .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = if (bottomBar != null) bottomBarClearance + 8.dp else 16.dp,
              ),
          ) {
            snackbarHost()
          }
        }

        if (floatingActionButton != null) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .navigationBarsPadding()
              .padding(
                end = 20.dp,
                bottom = if (bottomBar != null) bottomBarClearance + 8.dp else 20.dp,
              ),
          ) {
            floatingActionButton()
          }
        }

        if (bottomBar != null) {
          Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            bottomBar()
          }
        }
      }
    },
  )
}

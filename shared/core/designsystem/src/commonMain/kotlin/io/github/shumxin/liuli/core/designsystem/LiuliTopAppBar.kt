package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliStyle

/**
 * Geometry tokens for content scrolling beneath a floating [LiuliTopAppBar].
 */
object LiuliTopAppBarDefaults {
  /**
   * Top content padding to add on top of the status-bar/cutout inset: 10dp bar padding +
   * 46dp capsule + 24dp clearance below the capsule's bottom edge (clearing its 10dp resting
   * elevation shadow with balanced breathing room on both standard and tall-status-bar displays).
   */
  val ContentTopPadding: Dp = 80.dp

  /**
   * Height of the companion [LiuliScrollEdgeEffect] below the status-bar/cutout inset so the
   * top scroll-fade always extends past the capsule bottom edge regardless of status-bar height.
   */
  val ScrollEdgeHeight: Dp = 80.dp
}

/**
 * Floating Liquid Glass TopAppBar paired with a scroll-reactive [LiuliScrollEdgeEffect].
 */
@Composable
fun LiuliTopAppBar(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  scrollEdgeProgress: () -> Float = { 1f },
  backdrop: LiuliBackdropState? = null,
  navigationIcon: (@Composable () -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val colors = LiuliTheme.colors
  val topBarInsets = WindowInsets.statusBars
    .union(WindowInsets.displayCutout)
    .union(LocalLiuliPlatformSystemInsets.current)
    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
  val statusBarTop = topBarInsets.asPaddingValues().calculateTopPadding()

  Box(modifier = modifier.fillMaxWidth()) {
    LiuliScrollEdgeEffect(
      scrollProgress = scrollEdgeProgress,
      edge = LiuliScrollEdge.Top,
      height = statusBarTop + LiuliTopAppBarDefaults.ScrollEdgeHeight,
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(topBarInsets)
        .padding(horizontal = 16.dp, vertical = 10.dp),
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
          rimStyle = io.github.shumxin.liuli.core.model.LiuliRimStyle.Field,
          shadowElevation = 10.dp,
        ),
        backdrop = backdrop,
        contentAlignment = Alignment.CenterStart,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
              maxLines = 1,
              softWrap = false,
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
  }
}

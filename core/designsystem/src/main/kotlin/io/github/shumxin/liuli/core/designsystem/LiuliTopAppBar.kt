package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliStyle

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

  Box(modifier = modifier.fillMaxWidth()) {
    LiuliScrollEdgeEffect(
      scrollProgress = scrollEdgeProgress,
      edge = LiuliScrollEdge.Top,
      height = 104.dp,
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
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

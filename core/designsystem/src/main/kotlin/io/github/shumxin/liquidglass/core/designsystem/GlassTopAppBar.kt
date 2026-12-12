package io.github.shumxin.liquidglass.core.designsystem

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.GlassBackdropState
import io.github.shumxin.liquidglass.core.model.GlassStyle

/**
 * Floating Liquid Glass TopAppBar paired with a scroll-reactive [ScrollEdgeEffect].
 */
@Composable
fun GlassTopAppBar(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  scrollEdgeProgress: () -> Float = { 1f },
  backdrop: GlassBackdropState? = null,
  navigationIcon: (@Composable () -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val colors = LiquidGlassTheme.colors

  Box(modifier = modifier.fillMaxWidth()) {
    ScrollEdgeEffect(
      scrollProgress = scrollEdgeProgress,
      edge = ScrollEdge.Top,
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

      GlassSurface(
        modifier = Modifier
          .weight(1f)
          .height(46.dp),
        shape = LiquidGlassTheme.shapes.capsule,
        style = GlassStyle.Regular.copy(
          rimStyle = io.github.shumxin.liquidglass.core.model.GlassRimStyle.Field,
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
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          BasicText(
            text = title,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 16.sp,
              fontWeight = FontWeight.SemiBold,
              shadow = glassTextShadow(),
            ),
          )
          if (subtitle != null) {
            BasicText(
              text = subtitle,
              style = TextStyle(
                color = colors.inkSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                shadow = glassTextShadow(),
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

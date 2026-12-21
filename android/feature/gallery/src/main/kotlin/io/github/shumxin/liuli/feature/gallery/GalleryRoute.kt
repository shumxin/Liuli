package io.github.shumxin.liuli.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LocalLiuliScaffoldPadding
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Live 60fps scrolling refraction & screen composition showcase.
 * Scrolls vibrant sample rows underneath the floating `LiuliTopAppBar` and `LiuliTabBar`
 * to inspect real-time backdrop sampling, edge refraction, and scroll-linked tab collapse.
 */
@Composable
fun GalleryRoute(
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  val scaffoldPadding = LocalLiuliScaffoldPadding.current
  val layoutDirection = LocalLayoutDirection.current
  var tapCount by remember { mutableIntStateOf(0) }

  LazyColumn(
    state = listState,
    modifier = modifier
      .fillMaxSize()
      .consumeWindowInsets(scaffoldPadding),
    contentPadding = PaddingValues(
      start = scaffoldPadding.calculateStartPadding(layoutDirection) + 16.dp,
      top = scaffoldPadding.calculateTopPadding(),
      end = scaffoldPadding.calculateEndPadding(layoutDirection) + 16.dp,
      bottom = scaffoldPadding.calculateBottomPadding(),
    ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "hero") {
      val heroBackdrop = rememberLiuliBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(heroBackdrop)
            .background(
              Brush.linearGradient(
                colors = listOf(
                  colors.accentBlue,
                  colors.accentViolet,
                  colors.accentCyan,
                ),
                start = Offset.Zero,
                end = Offset(900f, 520f),
              )
            ),
        )

        CompositionLocalProvider(LocalLiuliBackdropState provides heroBackdrop) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BasicText(
                text = "Liuli Optics",
                style = TextStyle(
                  color = Color.White,
                  fontSize = 22.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )
              LiuliBadge(text = "API 26+", accentColor = colors.accentEmerald)
            }

            BasicText(
              text = "Scroll to inspect live top/bottom bar refraction, early-exit chromatic dispersion, surroundings mirroring, and scroll-linked tab collapse.",
              style = TextStyle(
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
              ),
            )

            LiuliButtonGroup(spacing = 10.dp, cohesionRadius = 6.dp) {
              LiuliButton(
                text = "Primary ($tapCount)",
                material = LiuliButtonMaterial.Tinted,
                size = LiuliButtonSize.Md,
                onClick = { tapCount += 1 },
              )
              LiuliButton(
                text = "Clear",
                material = LiuliButtonMaterial.Clear,
                size = LiuliButtonSize.Md,
                tint = 0.25f,
                contentColor = Color.White,
                onClick = { tapCount += 1 },
              )
              LiuliIconButton(
                size = 40.dp,
                material = LiuliButtonMaterial.Clear,
                tint = 0.25f,
                onClick = { tapCount = 0 },
              ) {
                BasicText(
                  text = "↺",
                  style = TextStyle(
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              }
            }
          }
        }
      }
    }

    item(key = "inset_card") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Layer 3 · Matte Reading Container",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
          text = "Long-form copy sits on single-layer matte inset cards rather than clear refractive glass, preserving legibility and avoiding glass-on-glass overdraw.",
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp,
          ),
        )
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          BasicText(
            text = "Concentric Radius Rule",
            style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
          )
          BasicText(
            text = "R_in = max(0, R_out - inset)",
            style = TextStyle(
              color = colors.accentCyan,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
        }
      }
    }

    items(count = 40, key = { "card_$it" }) { index ->
      val hueA = (index * 23f) % 360f
      val hueB = (hueA + 55f) % 360f
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(96.dp)
          .clip(ContinuousRoundedCornerShape(20.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                Color.hsv(hueA, 0.72f, 0.88f),
                Color.hsv(hueB, 0.64f, 0.56f),
              ),
              start = Offset.Zero,
              end = Offset(820f, 220f),
            )
          )
          .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.55f)),
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = "#${index + 1}",
            style = TextStyle(
              color = Color(0xFF10131A),
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
            ),
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          BasicText(
            text = "Refraction Sample Row #${index + 1}",
            style = TextStyle(
              color = Color.White,
              fontSize = 16.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          BasicText(
            text = "io.github.shumxin.liuli · 60fps scroll test",
            style = TextStyle(
              color = Color.White.copy(alpha = 0.78f),
              fontSize = 12.sp,
            ),
          )
        }
      }
    }
  }
}

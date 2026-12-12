package io.github.shumxin.liquidglass.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.LocalGlassBackdropState
import io.github.shumxin.liquidglass.core.backdrop.glassBackdropSource
import io.github.shumxin.liquidglass.core.backdrop.rememberGlassBackdropState
import io.github.shumxin.liquidglass.core.designsystem.GlassBadge
import io.github.shumxin.liquidglass.core.designsystem.GlassButton
import io.github.shumxin.liquidglass.core.designsystem.GlassButtonGroup
import io.github.shumxin.liquidglass.core.designsystem.GlassHairlineDivider
import io.github.shumxin.liquidglass.core.designsystem.GlassIconButton
import io.github.shumxin.liquidglass.core.designsystem.GlassInsetCard
import io.github.shumxin.liquidglass.core.designsystem.LiquidGlassTheme
import io.github.shumxin.liquidglass.core.optics.ContinuousRoundedCornerShape

/**
 * Scrollable showcase feed featuring vibrant refraction backgrounds, COHESION button groups,
 * Layer 3 matte inset reading cards, and high-contrast scrolling rows for optical inspection.
 */
@Composable
fun GalleryRoute(
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  val colors = LiquidGlassTheme.colors
  var tapCount by remember { mutableIntStateOf(0) }

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 112.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "hero") {
      val heroBackdrop = rememberGlassBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        // Dedicated sibling refraction backdrop for inline hero glass controls
        Box(
          modifier = Modifier
            .matchParentSize()
            .glassBackdropSource(heroBackdrop)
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

        CompositionLocalProvider(LocalGlassBackdropState provides heroBackdrop) {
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
                text = "Liquid Glass Optics",
                style = TextStyle(
                  color = Color.White,
                  fontSize = 22.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )
              GlassBadge(text = "API 26+", accentColor = colors.accentEmerald)
            }

            BasicText(
              text = "Scroll to inspect live edge refraction, early-exit spectral dispersion, surroundings mirroring, and scroll-linked tab collapse.",
              style = TextStyle(
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
              ),
            )

            GlassButtonGroup(spacing = 10.dp, cohesionRadius = 14.dp) {
              GlassButton(
                text = "Primary ($tapCount)",
                primary = true,
                onClick = { tapCount += 1 },
              )
              GlassButton(
                text = "Merge",
                onClick = { tapCount += 1 },
              )
              GlassIconButton(onClick = { tapCount = 0 }) {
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
      GlassInsetCard(modifier = Modifier.fillMaxWidth()) {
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
        GlassHairlineDivider()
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
            text = "io.github.shumxin.liquidglass · 60fps scroll test",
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

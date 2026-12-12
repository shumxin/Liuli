package io.github.shumxin.liuli.feature.gallery

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Scrollable showcase feed featuring vibrant refraction backgrounds, COHESION button groups,
 * Layer 3 matte inset reading cards, and high-contrast scrolling rows for optical inspection.
 */
@Composable
fun GalleryRoute(
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  var tapCount by remember { mutableIntStateOf(0) }
  var deployPhase by remember { mutableIntStateOf(0) }
  var saved by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 112.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "optical_stage") {
      val stageBackdrop = rememberLiuliBackdropState()
      val stageBg = if (colors.isDark) Color(0xFF10131C) else Color(0xFFF6F8FC)
      val gridInk = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF111827).copy(alpha = 0.12f)
      val stripeInk = if (colors.isDark) Color.White.copy(alpha = 0.24f) else Color(0xFF111827).copy(alpha = 0.22f)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(212.dp)
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        // High-contrast crisp grid, color bars, and typography behind live crystal glass
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(stageBackdrop)
            .background(stageBg),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 22.dp.toPx()
            var x = step
            while (x < size.width) {
              drawLine(color = gridInk, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = 1.dp.toPx())
              x += step
            }
            var y = step
            while (y < size.height) {
              drawLine(color = gridInk, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
              y += step
            }
            // Vivid diagonal refraction ribbons to showcase bevel bending & specular bounce
            val barW = 20.dp.toPx()
            drawLine(
              color = colors.accentCyan.copy(alpha = 0.78f),
              start = Offset(-20f, size.height * 0.85f),
              end = Offset(size.width * 0.45f, -20f),
              strokeWidth = barW,
            )
            drawLine(
              color = colors.accentCoral.copy(alpha = 0.82f),
              start = Offset(size.width * 0.22f, size.height + 20f),
              end = Offset(size.width * 0.78f, -20f),
              strokeWidth = barW,
            )
            drawLine(
              color = colors.accentAmber.copy(alpha = 0.78f),
              start = Offset(size.width * 0.56f, size.height + 20f),
              end = Offset(size.width + 20f, size.height * 0.18f),
              strokeWidth = barW,
            )
          }

          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            BasicText(
              text = "CRYSTAL REFRACTION · BEVEL LENS · 3D DEPTH",
              style = TextStyle(
                color = stripeInk,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp,
              ),
            )
            BasicText(
              text = "Liuli Optical Stage",
              style = TextStyle(
                color = colors.inkPrimary.copy(alpha = 0.20f),
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
              ),
            )
            BasicText(
              text = "HOLD & DRAG BUTTONS TO SEE LIVE LIQUID BENDING",
              style = TextStyle(
                color = stripeInk,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
              ),
            )
          }
        }

        CompositionLocalProvider(LocalLiuliBackdropState provides stageBackdrop) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiuliButton(
                onClick = { tapCount += 1 },
                style = LiuliStyle.Clear,
              ) {
                BasicText(
                  text = "Clear Crystal",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
              }

              LiuliButton(
                text = when (deployPhase) {
                  1 -> "Deploying..."
                  2 -> "Deployed ✓"
                  else -> "Get Started"
                },
                primary = true,
                onClick = {
                  if (deployPhase == 0) {
                    deployPhase = 1
                    scope.launch {
                      delay(950L)
                      deployPhase = 2
                      delay(1800L)
                      deployPhase = 0
                    }
                  }
                },
              )
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiuliButton(
                text = if (saved) "Saved ✓" else "Save",
                primary = true,
                accentColor = colors.accentEmerald,
                onClick = { saved = !saved },
              )
              LiuliButton(
                text = "Coral",
                primary = true,
                accentColor = colors.accentCoral,
                onClick = { tapCount += 1 },
              )
              LiuliIconButton(
                style = LiuliStyle.Clear,
                onClick = { tapCount = 0 },
              ) {
                BasicText(
                  text = "✦",
                  style = TextStyle(
                    color = colors.inkPrimary,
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

    item(key = "hero") {
      val heroBackdrop = rememberLiuliBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        // Dedicated sibling refraction backdrop for inline hero glass controls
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
              text = "Scroll to inspect live edge refraction, early-exit spectral dispersion, surroundings mirroring, and scroll-linked tab collapse.",
              style = TextStyle(
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
              ),
            )

            LiuliButtonGroup(spacing = 10.dp, cohesionRadius = 14.dp) {
              LiuliButton(
                text = "Primary ($tapCount)",
                primary = true,
                onClick = { tapCount += 1 },
              )
              LiuliButton(
                text = "Merge",
                onClick = { tapCount += 1 },
              )
              LiuliIconButton(onClick = { tapCount = 0 }) {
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

package io.github.shumxin.liuli.feature.gallery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import io.github.shumxin.liuli.core.designsystem.LiuliActionButton
import io.github.shumxin.liuli.core.designsystem.LiuliActionButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliIconPosition
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Scrollable showcase feed featuring vibrant refraction backgrounds, COHESION button groups,
 * Layer 3 matte inset reading cards, and high-contrast scrolling rows for optical inspection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GalleryRoute(
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors
  var tapCount by remember { mutableIntStateOf(0) }
  var deployPhase by remember { mutableIntStateOf(0) }
  var actionResetRun by remember { mutableIntStateOf(0) }
  var saved by remember { mutableStateOf(false) }
  var playing by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 112.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 0. LiuliActionButton showcase (droplet separation & gooey merge)
    item(key = "action_button_showcase") {
      val actionBackdrop = rememberLiuliBackdropState()
      val stageBg = if (colors.isDark) Color(0xFF0E1016) else Color(0xFFEEEEF0)
      val gridInk = if (colors.isDark) Color.White else Color.Black

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(actionBackdrop)
            .background(stageBg),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            val alpha = if (colors.isDark) 0.06f else 0.05f
            var x = step
            while (x < size.width) {
              drawLine(gridInk.copy(alpha = alpha), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
              x += step
            }
            var y = step
            while (y < size.height) {
              drawLine(gridInk.copy(alpha = alpha), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
              y += step
            }
          }
        }

        CompositionLocalProvider(LocalLiuliBackdropState provides actionBackdrop) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            BasicText(
              text = "LiuliActionButton · Droplet Merge",
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
              ),
              modifier = Modifier.align(Alignment.Start),
            )

            // Hero demo: Deploy to production -> Deploying -> Deployed + Start over resetKey
            LiuliActionButton(
              text = "Deploy to production",
              pendingLabel = "Deploying",
              successLabel = "Deployed",
              resetKey = actionResetRun,
              material = LiuliButtonMaterial.Tinted,
              size = LiuliActionButtonSize.Lg,
              accentColor = Color(0xFF0A6CFF),
              onAction = { delay(1400L) },
            )

            BasicText(
              text = "↺ Start over",
              style = TextStyle(
                color = colors.inkSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
              ),
              modifier = Modifier
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { actionResetRun += 1 },
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            )

            LiuliHairlineDivider(horizontalInset = 0.dp)

            // Reset after success + failing action + clear droplet
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiuliActionButton(
                text = "Add to cart",
                pendingLabel = "Adding",
                successLabel = "Added",
                resetAfterMillis = 2400L,
                material = LiuliButtonMaterial.Tinted,
                size = LiuliActionButtonSize.Lg,
                accentColor = Color(0xFF2563EB),
                icon = { tintCol ->
                  BasicText(
                    text = "+",
                    style = TextStyle(color = tintCol, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                  )
                },
                onAction = { delay(900L) },
              )

              LiuliActionButton(
                text = "Send (fails)",
                pendingLabel = "Sending",
                errorLabel = "Not sent, retry",
                material = LiuliButtonMaterial.Tinted,
                size = LiuliActionButtonSize.Lg,
                accentColor = Color(0xFFE11D48),
                onAction = {
                  delay(900L)
                  error("Offline")
                },
              )

              LiuliActionButton(
                text = "Publish",
                pendingLabel = "Publishing",
                successLabel = "Published",
                resetAfterMillis = 2200L,
                material = LiuliButtonMaterial.Clear,
                size = LiuliActionButtonSize.Md,
                tint = 0.2f,
                onAction = { delay(1000L) },
              )
            }
          }
        }
      }
    }
    // 1. Hero Clear Button over Fading Grid (mirrors liquid-glass /docs/button hero demo)
    item(key = "button_clear_grid_hero") {
      val gridBackdrop = rememberLiuliBackdropState()
      val stageBg = if (colors.isDark) Color(0xFF0E1016) else Color(0xFFEEEEF0)
      val lineColor = if (colors.isDark) Color.White else Color.Black

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(210.dp)
          .clip(ContinuousRoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(gridBackdrop)
            .background(stageBg),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val cellPx = 32.dp.toPx()
            val strokePx = 1.dp.toPx()
            val cols = (size.width / cellPx).toInt() + 2
            val rows = (size.height / cellPx).toInt() + 2
            val startX = (size.width - cols * cellPx) * 0.5f
            val startY = (size.height - rows * cellPx) * 0.5f
            val halfW = (size.width * 0.48f).coerceAtLeast(1f)
            val halfH = (size.height * 0.48f).coerceAtLeast(1f)

            for (r in 0..rows) {
              val y = startY + r * cellPx
              for (c in 0..cols) {
                val x = startX + c * cellPx
                val dist = hypot((x - size.width * 0.5f) / halfW, (y - size.height * 0.5f) / halfH)
                val fade = ((1f - dist) / 0.45f).coerceIn(0f, 1f)
                if (fade > 0.01f) {
                  val alpha = fade * (if (colors.isDark) 0.14f else 0.11f)
                  drawLine(
                    color = lineColor.copy(alpha = alpha),
                    start = Offset(x, y),
                    end = Offset(x + cellPx, y),
                    strokeWidth = strokePx,
                  )
                  drawLine(
                    color = lineColor.copy(alpha = alpha),
                    start = Offset(x, y),
                    end = Offset(x, y + cellPx),
                    strokeWidth = strokePx,
                  )
                }
              }
            }
          }
        }

        CompositionLocalProvider(LocalLiuliBackdropState provides gridBackdrop) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            LiuliButton(
              text = if (playing) "Pause" else "Play",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Xl,
              tint = 0f,
              iconPosition = LiuliIconPosition.Start,
              icon = {
                BasicText(
                  text = if (playing) "❚❚" else "▶",
                  style = TextStyle(
                    color = colors.inkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                  ),
                )
              },
              onClick = { playing = !playing },
            )
            BasicText(
              text = "CLEAR GLASS (TINT = 0) · WATCH GRID LINES BEND AT THE RIM",
              style = TextStyle(
                color = colors.inkTertiary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
              ),
            )
          }
        }
      }
    }

    // 2. Button Props Matrix: material, tint steps (0..1), sizes (sm..xl), square corners & pull
    item(key = "button_props_matrix") {
      val matrixBackdrop = rememberLiuliBackdropState()
      val panelBg = if (colors.isDark) Color(0xFF131620) else Color(0xFFEEEEF0)

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(matrixBackdrop)
            .background(panelBg),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle horizontal ruled lines for square-corner & clear-button bend inspection
            val lineAlpha = if (colors.isDark) 0.08f else 0.07f
            val lineInk = if (colors.isDark) Color.White else Color.Black
            val spacing = 12.dp.toPx()
            var y = spacing
            while (y < size.height) {
              drawLine(
                color = lineInk.copy(alpha = lineAlpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
              )
              y += spacing
            }
          }
        }

        CompositionLocalProvider(LocalLiuliBackdropState provides matrixBackdrop) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            BasicText(
              text = "LiuliButton · Material, Tint, Sizes & Corners",
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
              ),
            )

            // Material row: Clear vs Tinted (Blue, Rose, White w/ border)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              LiuliButton(
                text = "Clear",
                material = LiuliButtonMaterial.Clear,
                size = LiuliButtonSize.Lg,
                onClick = { tapCount += 1 },
              )
              LiuliButton(
                text = if (saved) "Saved ✓" else "Save",
                material = LiuliButtonMaterial.Tinted,
                size = LiuliButtonSize.Lg,
                accentColor = Color(0xFF2563EB),
                onClick = { saved = !saved },
              )
              LiuliButton(
                text = "Delete",
                material = LiuliButtonMaterial.Tinted,
                size = LiuliButtonSize.Lg,
                accentColor = Color(0xFFE11D48),
                onClick = { tapCount += 1 },
              )
              LiuliButton(
                text = "Share",
                material = LiuliButtonMaterial.Tinted,
                size = LiuliButtonSize.Lg,
                accentColor = Color.White,
                contentColor = Color(0xFF171717),
                borderColor = Color.Black.copy(alpha = 0.15f),
                onClick = { tapCount += 1 },
              )
            }

            // Tint steps (0 -> 1) over vivid orange discs centered dead-center behind each button
            val tintBackdrop = rememberLiuliBackdropState()
            val tintSteps = listOf(0f to "0", 0.25f to ".25", 0.5f to ".5", 0.75f to ".75", 1f to "1")
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(ContinuousRoundedCornerShape(16.dp)),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                modifier = Modifier
                  .matchParentSize()
                  .liuliBackdropSource(tintBackdrop)
                  .background(panelBg)
                  .padding(vertical = 12.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                repeat(tintSteps.size) {
                  Box(
                    modifier = Modifier.width(58.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF6B35)),
                    )
                  }
                }
              }
              CompositionLocalProvider(LocalLiuliBackdropState provides tintBackdrop) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  tintSteps.forEach { (t, label) ->
                    LiuliButton(
                      text = label,
                      material = LiuliButtonMaterial.Clear,
                      size = LiuliButtonSize.Md,
                      tint = t,
                      modifier = Modifier.width(58.dp),
                      onClick = { tapCount += 1 },
                    )
                  }
                }
              }
            }

            // Size scale: sm (32dp), md (40dp), lg (48dp), xl (64dp)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              itemVerticalAlignment = Alignment.CenterVertically,
            ) {
              listOf(
                LiuliButtonSize.Sm to "sm",
                LiuliButtonSize.Md to "md",
                LiuliButtonSize.Lg to "lg",
                LiuliButtonSize.Xl to "xl",
              ).forEach { (sz, label) ->
                LiuliButton(
                  text = label,
                  material = LiuliButtonMaterial.Tinted,
                  size = sz,
                  accentColor = Color(0xFF059669),
                  onClick = { tapCount += 1 },
                )
              }
            }

            // Square corners (16.dp) & Pull / Cohesion demo
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              itemVerticalAlignment = Alignment.CenterVertically,
            ) {
              LiuliButton(
                text = "New project",
                material = LiuliButtonMaterial.Clear,
                size = LiuliButtonSize.Lg,
                tint = 0.3f,
                shape = LiuliTheme.shapes.xl,
                iconPosition = LiuliIconPosition.Start,
                icon = {
                  BasicText(
                    text = "+",
                    style = TextStyle(color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                  )
                },
                onClick = { tapCount += 1 },
              )
              LiuliButton(
                text = "Open",
                material = LiuliButtonMaterial.Tinted,
                size = LiuliButtonSize.Lg,
                shape = LiuliTheme.shapes.xl,
                accentColor = if (colors.isDark) Color.White else Color(0xFF171717),
                onClick = { tapCount += 1 },
              )
            }

            // Hold & drag (pull = true vs pull = false) + live COHESION
            LiuliButtonGroup(spacing = 10.dp, cohesionRadius = 6.dp) {
              LiuliIconButton(
                size = 48.dp,
                material = LiuliButtonMaterial.Clear,
                tint = 0.2f,
                onClick = { tapCount += 1 },
              ) {
                BasicText(
                  text = "+",
                  style = TextStyle(color = colors.inkPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                )
              }
              LiuliButton(
                text = when (deployPhase) {
                  1 -> "Deploying..."
                  2 -> "Deployed ✓"
                  else -> "Hold & drag"
                },
                material = LiuliButtonMaterial.Tinted,
                size = LiuliButtonSize.Lg,
                accentColor = if (colors.isDark) Color.White else Color(0xFF171717),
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
              LiuliButton(
                text = "Stays put",
                material = LiuliButtonMaterial.Clear,
                size = LiuliButtonSize.Lg,
                pull = false,
                onClick = { tapCount += 1 },
              )
            }
          }
        }
      }
    }

    // 3. Over Colour with a Scrim (mirrors liquid-glass /docs/button dark aurora scrim demo)
    item(key = "optical_stage") {
      val stageBackdrop = rememberLiuliBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(stageBackdrop)
            .background(Color(0xFF0B1030)),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
              color = Color(0xFF22D3EE),
              radius = size.width * 0.34f,
              center = Offset(size.width * 0.08f, size.height * 0.12f),
            )
            drawCircle(
              color = Color(0xFFA855F7),
              radius = size.width * 0.30f,
              center = Offset(size.width * 0.82f, size.height * 0.08f),
            )
            drawCircle(
              color = Color(0xFFEC4899),
              radius = size.width * 0.38f,
              center = Offset(size.width * 0.90f, size.height * 0.95f),
            )
            drawCircle(
              color = Color(0xFF1D4ED8),
              radius = size.width * 0.34f,
              center = Offset(size.width * 0.32f, size.height * 1.05f),
            )
            // Dark scrim over color orbs
            drawRect(color = Color.Black.copy(alpha = 0.35f))
          }
        }

        CompositionLocalProvider(LocalLiuliBackdropState provides stageBackdrop) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BasicText(
              text = "LIULI · CLEAR OVER SCRIM",
              style = TextStyle(
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
              ),
            )
            BasicText(
              text = "Chase the northern lights",
              style = TextStyle(
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 30.sp,
              ),
            )
            Spacer(Modifier.height(8.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiuliButton(
                text = "Plan the trip",
                material = LiuliButtonMaterial.Clear,
                size = LiuliButtonSize.Lg,
                tint = 0.35f,
                contentColor = Color.White,
                icon = {
                  BasicText(
                    text = "→",
                    style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                  )
                },
                onClick = { tapCount += 1 },
              )
              LiuliButton(
                text = "Watch film",
                material = LiuliButtonMaterial.Clear,
                size = LiuliButtonSize.Lg,
                tint = 0.15f,
                contentColor = Color.White,
                iconPosition = LiuliIconPosition.Start,
                icon = {
                  BasicText(
                    text = "▶",
                    style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                  )
                },
                onClick = { tapCount += 1 },
              )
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

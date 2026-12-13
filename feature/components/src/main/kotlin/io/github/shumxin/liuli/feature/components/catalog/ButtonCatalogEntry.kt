package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliIconPosition
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.components.LiuliColorSwatchRow
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailContext
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlin.math.roundToInt

internal fun buttonCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "button",
  indexLabel = "01",
  verb = "PRESS",
  name = "LiuliButton",
  category = LiuliComponentCategory.Actions,
  summary = "Clear 折射或 Tinted 着色液态玻璃按钮，支持四档高度、按压光晕、拖拽弹性拉伸与邻近融合。",
  aligned = true,
  keywords = "button press clear tinted size icon pull cohesion corner pill",
  useFor = listOf(
    "单次即时动作：主操作 CTA、工具栏按钮、返回或确认操作。",
    "有背景纹理、网格、色彩或图像时优先使用 Clear 材质展现边缘折射。",
  ),
  avoidFor = listOf(
    "需要在按钮内部展示异步加载与完成态的操作（请用 LiuliActionButton）。",
    "平铺纯色空白面板上避免直接放 Clear 材质（改用 Tinted 材质）。",
  ),
  specNotes = listOf(
    "Row Heights" to "Sm 32 · Md 40 · Lg 48 · Xl 64 dp",
    "Min Button Gap" to "≥ 8 dp (cohesion < 6 dp)",
    "Disabled Opacity" to "40% whole control",
    "Text Swap Tempo" to "400 ms default / 250 ms quick",
  ),
  preview = {
    ButtonIndexPreview()
  },
  detailContent = { ctx ->
    ButtonDetailContent(ctx)
  },
)

@Composable
private fun ButtonIndexPreview() {
  val colors = LiuliTheme.colors
  var playing by remember { mutableStateOf(false) }

  LiuliSpecimenStage(
    backdropKind = LiuliStageBackdrop.Grid,
    minHeight = 148.dp,
    cornerRadius = LiuliSpecimenPreviewCornerRadius,
    contentPadding = PaddingValues(16.dp),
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
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonDetailContent(
  @Suppress("UNUSED_PARAMETER") ctx: LiuliDetailContext,
) {
  val colors = LiuliTheme.colors

  // Hero stage + Playground state
  var stageBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
  var material by remember { mutableStateOf(LiuliButtonMaterial.Clear) }
  var size by remember { mutableStateOf(LiuliButtonSize.Lg) }
  var tint by remember { mutableFloatStateOf(0.20f) }
  var roundedSquare by remember { mutableStateOf(false) }
  var pullEnabled by remember { mutableStateOf(true) }
  var enabled by remember { mutableStateOf(true) }
  var accentIdx by remember { mutableIntStateOf(0) }
  var heroPlayed by remember { mutableStateOf(false) }

  val accentSwatches = remember(colors.isDark) {
    listOf(
      "Blue" to Color(0xFF2563EB),
      "Rose" to Color(0xFFE11D48),
      "Emerald" to Color(0xFF059669),
      "Ink" to if (colors.isDark) Color.White else Color(0xFF171717),
      "White" to Color.White,
    )
  }
  val activeAccent = accentSwatches[accentIdx].second
  val isWhiteSwatch = accentIdx == 4

  // 1. Hero Stage with live backdrop switcher
  LiuliHeroStageCard(
    backdropKind = stageBackdrop,
    onBackdropChange = { stageBackdrop = it },
    caption = if (pullEnabled) "Press or hold & drag to inspect refraction and gel pull" else "Pull locked (pull = false)",
  ) {
    val isAurora = stageBackdrop == LiuliStageBackdrop.Aurora
    val heroTextColor = when {
      material == LiuliButtonMaterial.Tinted && isWhiteSwatch -> Color(0xFF171717)
      material == LiuliButtonMaterial.Tinted -> Color.Unspecified
      isAurora -> Color.White
      else -> colors.inkPrimary
    }
    LiuliButton(
      text = if (heroPlayed) "Playing" else "Play",
      material = material,
      size = size,
      tint = tint,
      enabled = enabled,
      pull = pullEnabled,
      accentColor = activeAccent,
      contentColor = heroTextColor,
      borderColor = if (material == LiuliButtonMaterial.Tinted && isWhiteSwatch) {
        Color.Black.copy(alpha = 0.15f)
      } else {
        Color.Unspecified
      },
      shape = if (roundedSquare) LiuliTheme.shapes.xl else LiuliTheme.shapes.capsule,
      iconPosition = LiuliIconPosition.Start,
      icon = {
        BasicText(
          text = if (heroPlayed) "❚❚" else "▶",
          style = TextStyle(
            color = if (heroTextColor != Color.Unspecified) heroTextColor else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      },
      onClick = { heroPlayed = !heroPlayed },
    )
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Material",
      options = LiuliButtonMaterial.entries,
      selected = material,
      labelOf = { it.name },
      onSelect = { material = it },
    )

    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliButtonSize.entries,
      selected = size,
      labelOf = { "${it.name} (${it.height.value.toInt()}dp)" },
      onSelect = { size = it },
    )

    if (material == LiuliButtonMaterial.Clear) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          BasicText(
            text = "Clear Tint",
            style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
          )
          BasicText(
            text = "${(tint * 100f).roundToInt()}%",
            style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
          )
        }
        LiuliSlider(
          value = tint,
          onValueChange = { tint = it },
        )
      }
    } else {
      LiuliColorSwatchRow(
        label = "Container Color",
        swatches = accentSwatches,
        selectedIndex = accentIdx,
        onSelect = { accentIdx = it },
      )
    }

    LiuliPlaygroundSwitchRow(
      label = "Square Corners (16dp)",
      checked = roundedSquare,
      onCheckedChange = { roundedSquare = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Hold & Drag Pull",
      checked = pullEnabled,
      onCheckedChange = { pullEnabled = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Enabled",
      checked = enabled,
      onCheckedChange = { enabled = it },
    )
  }

  // 3. Variants & States Gallery
  var saved by remember { mutableStateOf(false) }

  LiuliDetailSection(
    title = "Material",
    subtitle = "Clear bends the backdrop; Tinted paints its own color with 20% bevel thinning and optional border.",
  ) {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Ruled,
      minHeight = 112.dp,
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LiuliButton(
          text = "Clear",
          material = LiuliButtonMaterial.Clear,
          size = LiuliButtonSize.Lg,
          onClick = {},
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
          onClick = {},
        )
        LiuliButton(
          text = "Share",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Lg,
          accentColor = Color.White,
          contentColor = Color(0xFF171717),
          borderColor = Color.Black.copy(alpha = 0.15f),
          onClick = {},
        )
      }
    }
  }

  LiuliDetailSection(
    title = "Tint Steps (0 → 1)",
    subtitle = "Clear glass tints toward white in Light mode and obsidian black in Dark mode.",
  ) {
    val tintBackdrop = rememberLiuliBackdropState()
    val panelBg = if (colors.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)
    val steps = listOf(0f to "0", 0.25f to ".25", 0.5f to ".5", 0.75f to ".75", 1f to "1")

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(ContinuousRoundedCornerShape(22.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier
          .matchParentSize()
          .liuliBackdropSource(tintBackdrop)
          .background(panelBg)
          .padding(vertical = 18.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(steps.size) {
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
            .padding(vertical = 18.dp, horizontal = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          steps.forEach { (t, label) ->
            LiuliButton(
              text = label,
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Md,
              tint = t,
              modifier = Modifier.width(58.dp),
              onClick = {},
            )
          }
        }
      }
    }
  }

  LiuliDetailSection(
    title = "Size Scale",
    subtitle = "One height per row: Sm (32dp), Md (40dp), Lg (48dp), Xl (64dp).",
  ) {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 104.dp,
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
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
            onClick = {},
          )
        }
      }
    }
  }

  LiuliDetailSection(
    title = "Icons, Square Corners & Hold-to-Pull Cohesion",
    subtitle = "Drag buttons within 6dp to melt together; square corners preserve pill-depth refraction without diagonal seams.",
  ) {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Ruled,
      minHeight = 184.dp,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliButton(
            text = "Back",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            iconPosition = LiuliIconPosition.Start,
            icon = {
              BasicText("←", style = TextStyle(color = colors.inkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            },
            onClick = {},
          )
          LiuliButton(
            text = "Next",
            material = LiuliButtonMaterial.Tinted,
            size = LiuliButtonSize.Lg,
            accentColor = Color(0xFF7C3AED),
            icon = {
              BasicText("→", style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            },
            onClick = {},
          )
          LiuliIconButton(
            size = 48.dp,
            material = LiuliButtonMaterial.Tinted,
            containerColor = Color(0xFFF59E0B),
            onClick = {},
          ) {
            BasicText("+", style = TextStyle(color = Color(0xFF171717), fontSize = 20.sp, fontWeight = FontWeight.Bold))
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiuliButton(
            text = "New project",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            tint = 0.30f,
            shape = LiuliTheme.shapes.xl,
            iconPosition = LiuliIconPosition.Start,
            icon = {
              BasicText("+", style = TextStyle(color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            },
            onClick = {},
          )
          LiuliButton(
            text = "Open",
            material = LiuliButtonMaterial.Tinted,
            size = LiuliButtonSize.Lg,
            shape = LiuliTheme.shapes.xl,
            accentColor = if (colors.isDark) Color.White else Color(0xFF171717),
            onClick = {},
          )
        }

        LiuliButtonGroup(spacing = 10.dp, cohesionRadius = 6.dp) {
          LiuliButton(
            text = "Hold & drag",
            material = LiuliButtonMaterial.Tinted,
            size = LiuliButtonSize.Md,
            accentColor = if (colors.isDark) Color.White else Color(0xFF171717),
            onClick = {},
          )
          LiuliButton(
            text = "Stays put",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            pull = false,
            onClick = {},
          )
          LiuliButton(
            text = "Disabled",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            enabled = false,
            onClick = {},
          )
        }
      }
    }
  }

  LiuliDetailSection(
    title = "Over Colour with Scrim",
    subtitle = "Low-tint Clear buttons sit directly in vivid dark imagery while keeping crisp label legibility.",
  ) {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Aurora,
      minHeight = 168.dp,
      contentAlignment = Alignment.BottomStart,
      contentPadding = PaddingValues(20.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(
          text = "LIULI · CLEAR OVER SCRIM",
          style = TextStyle(
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp,
          ),
        )
        BasicText(
          text = "Chase the northern lights",
          style = TextStyle(
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiuliButton(
            text = "Plan the trip",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            tint = 0.35f,
            contentColor = Color.White,
            icon = { BasicText("→", style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)) },
            onClick = {},
          )
          LiuliButton(
            text = "Watch film",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            tint = 0.15f,
            contentColor = Color.White,
            iconPosition = LiuliIconPosition.Start,
            icon = { BasicText("▶", style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)) },
            onClick = {},
          )
        }
      }
    }
  }
}

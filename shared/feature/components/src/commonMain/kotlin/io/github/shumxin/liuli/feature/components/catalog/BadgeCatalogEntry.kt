package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.components.LiuliColorSwatchRow
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlin.math.roundToInt

internal fun badgeCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "badge",
  indexLabel = "04",
  verb = "FLOW",
  name = "LiuliBadge",
  category = LiuliComponentCategory.Feedback,
  summary = "文字在曲面液态玻璃下水平流淌的 22dp 紧凑角标：字母经过两侧弧形边缘时产生真实折射弯曲与色散，按住宿主卡片可平滑加速 3.5×。",
  aligned = true,
  keywords = "badge flow marquee pill new beta live pro sale tag status",
  useFor = listOf(
    "卡片或导航角标上的单个短词标识：New、Beta、Live、Pro、Sale。",
    "需要轻量流动质感吸引目光的单一焦点角标。",
  ),
  avoidFor = listOf(
    "需要一眼静态读取的数字计数或关键状态（流动文字会干扰速读）。",
    "同一屏幕堆叠多个流动徽章（动效会互相分散注意力）。",
  ),
  specNotes = listOf(
    "Default Size" to "64 × 22 dp (w-24 for 2 words)",
    "Rest / Boost" to "0.4 loops/s · 3.5× on hold",
    "Tint Cover" to "0.82 default · ≤0.60 translucent",
    "Rim Optics" to "+10% magnify · 0.12 dispersion",
  ),
  preview = {
    val colors = LiuliTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val cardPressed by cardInteraction.collectIsPressedAsState()
    val cardShape = remember { ContinuousRoundedCornerShape(16.dp) }
    val cardBorder = if (colors.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)

    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      Box(
        modifier = Modifier
          .width(236.dp)
          .clickable(
            interactionSource = cardInteraction,
            indication = null,
            onClick = {},
          ),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .border(width = 1.dp, color = cardBorder, shape = cardShape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          BasicText(
            text = "December",
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 18.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          BasicText(
            text = "Hold card to boost badge flow.",
            style = TextStyle(
              color = colors.inkSecondary,
              fontSize = 12.sp,
            ),
          )
        }
        LiuliBadge(
          text = "New",
          accentColor = Color(0xFFEA580C),
          dotColor = Color(0xFFFFEDD5),
          boosted = cardPressed,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .offset(x = 8.dp, y = (-8).dp),
        )
      }
    }
  },
  detailContent = {
    BadgeDetailShowcase()
  },
)

@Composable
private fun BadgeDetailShowcase() {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var word by remember { mutableStateOf("New") }
  var swatchIdx by remember { mutableIntStateOf(1) }
  var tint by remember { mutableFloatStateOf(0.82f) }
  var speed by remember { mutableFloatStateOf(0.40f) }
  var boostSwitch by remember { mutableStateOf(false) }

  val wordChoices = remember { listOf("New", "Beta", "Live", "Pro", "Sale", "Sold out") }
  val colorSwatches = remember {
    listOf(
      "Blue" to Color(0xFF3291FF),
      "Orange" to Color(0xFFEA580C),
      "Rose" to Color(0xFFE11D48),
      "Emerald" to Color(0xFF059669),
      "Amber" to Color(0xFFFBBF24),
      "Obsidian" to Color(0xFF171717),
    )
  }
  val dotPalette = remember {
    listOf(
      Color(0xFFDBEAFE),
      Color(0xFFFFEDD5),
      Color(0xFFFECDD3),
      Color(0xFFA7F3D0),
      Color(0xFF78350F),
      Color(0xFFF97316),
    )
  }

  val cardInteraction = remember { MutableInteractionSource() }
  val cardPressed by cardInteraction.collectIsPressedAsState()
  val cardShape = remember { ContinuousRoundedCornerShape(26.dp) }
  val cardBorder = if (colors.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f)

  // 1. Hero Stage: Release card with corner badge (hold card to boost 3.5x)
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Hold the card (or toggle Boost below) to accelerate flow 3.5×",
  ) {
    Box(
      modifier = Modifier
        .width(268.dp)
        .clickable(
          interactionSource = cardInteraction,
          indication = null,
          onClick = {},
        ),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(cardShape)
          .border(width = 1.dp, color = cardBorder, shape = cardShape)
          .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BasicText(
          text = "December",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        BasicText(
          text = "Sliders, switches and checkboxes, now in liquid glass.",
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
          ),
        )
      }
      LiuliBadge(
        text = word,
        accentColor = colorSwatches[swatchIdx].second,
        dotColor = dotPalette[swatchIdx],
        speed = speed,
        tint = tint,
        boosted = boostSwitch || cardPressed,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = 10.dp, y = (-10).dp)
          .then(if (word.length > 5) Modifier.width(96.dp) else Modifier),
      )
    }
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Word",
      options = wordChoices,
      selected = word,
      labelOf = { it },
      onSelect = { word = it },
    )

    LiuliColorSwatchRow(
      label = "Badge Colour",
      swatches = colorSwatches,
      selectedIndex = swatchIdx,
      onSelect = { swatchIdx = it },
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        BasicText("Tint Opacity", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        BasicText(
          "${(tint * 100).roundToInt()}%",
          style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
      }
      LiuliSlider(value = tint, onValueChange = { tint = it }, valueRange = 0.25f..1f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        BasicText("Flow Speed", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        BasicText(
          "${(speed * 100).roundToInt() / 100f} /s",
          style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
      }
      LiuliSlider(value = speed, onValueChange = { speed = it }, valueRange = 0f..1f)
    }

    LiuliPlaygroundSwitchRow(
      label = "Boost Flow Speed (3.5×)",
      checked = boostSwitch,
      onCheckedChange = { boostSwitch = it },
    )
  }

  // 3. Your Colours (App Tiles)
  LiuliDetailSection(
    title = "Your Colours",
    subtitle = "Each badge sits on its own tile corner; press a tile to boost only its badge.",
  ) {
    val apps = remember {
      listOf(
        Triple("Notes", Color(0xFFFFD60A), Triple(Color(0xFF171717), Color(0xFFFFD60A), "Beta")),
        Triple("Radio", Color(0xFFFF375F), Triple(Color.White, Color(0xFFFF375F), "Live")),
        Triple("Studio", Color(0xFF0A84FF), Triple(Color(0xFFFBBF24), Color.White, "Pro")),
      )
    }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 188.dp) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        apps.forEach { (name, tileBg, spec) ->
          val (badgeBg, dotCol, badgeLabel) = spec
          val tileInteraction = remember(name) { MutableInteractionSource() }
          val tilePressed by tileInteraction.collectIsPressedAsState()
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier
                .size(86.dp)
                .clickable(interactionSource = tileInteraction, indication = null, onClick = {}),
            ) {
              Box(
                modifier = Modifier
                  .matchParentSize()
                  .clip(ContinuousRoundedCornerShape(24.dp))
                  .background(tileBg),
              )
              LiuliBadge(
                text = badgeLabel,
                accentColor = badgeBg,
                dotColor = dotCol,
                boosted = tilePressed,
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .offset(x = 12.dp, y = (-8).dp),
              )
            }
            BasicText(
              text = name,
              style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            )
          }
        }
      }
    }
  }

  // 4. Palette Grid
  LiuliDetailSection(
    title = "A Palette",
    subtitle = "Pair any background with a contrasting ink and a dotColor a shade away.",
  ) {
    val swatches = remember(colors.isDark) {
      listOf(
        Triple("Open", Color(0xFF059669), Color(0xFFA7F3D0)),
        Triple("Sale", Color(0xFFE11D48), Color(0xFFFECDD3)),
        Triple("Soon", Color(0xFFFBBF24), Color(0xFF78350F)),
        Triple("Beta", Color(0xFF0EA5E9), Color(0xFFE0F2FE)),
        Triple("Pro", Color(0xFF7C3AED), Color(0xFFDDD6FE)),
        Triple(
          "New",
          if (colors.isDark) Color.White else Color(0xFF171717),
          Color(0xFFF97316),
        ),
      )
    }
    val cellBg = if (colors.isDark) Color(0xFF1B1F2B) else Color.White

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      swatches.chunked(3).forEach { rowItems ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          rowItems.forEach { (label, bg, dot) ->
            val cellInteraction = remember(label) { MutableInteractionSource() }
            val cellPressed by cellInteraction.collectIsPressedAsState()
            Column(
              modifier = Modifier
                .weight(1f)
                .clip(ContinuousRoundedCornerShape(22.dp))
                .background(cellBg)
                .clickable(interactionSource = cellInteraction, indication = null, onClick = {})
                .padding(vertical = 22.dp, horizontal = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiuliBadge(
                text = label,
                accentColor = bg,
                dotColor = dot,
                boosted = cellPressed,
              )
              BasicText(
                text = label.lowercase(),
                style = TextStyle(
                  color = colors.inkTertiary,
                  fontSize = 11.sp,
                  fontFamily = FontFamily.Monospace,
                ),
              )
            }
          }
        }
      }
    }
  }

  // 5. On a Product, for a Sale
  LiuliDetailSection(
    title = "On a Product, for a Sale",
    subtitle = "Half hangs over the yellow vinyl sleeve and half over the stage, showing both through the rim.",
  ) {
    val saleBackdrop = rememberLiuliBackdropState()
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 290.dp) {
      LiuliBackdropHost(
        backdrop = saleBackdrop,
        modifier = Modifier
          .width(260.dp)
          .height(248.dp),
        content = {
          Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 12.dp)) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(ContinuousRoundedCornerShape(26.dp))
                .background(Color(0xFFFFD60A)),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .size(132.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF171717)),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF375F)),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier = Modifier
                      .size(7.dp)
                      .clip(CircleShape)
                      .background(Color(0xFFFFD60A)),
                  )
                }
              }
            }
            Spacer(Modifier.height(12.dp))
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BasicText(
                text = "Night Drive LP",
                style = TextStyle(color = colors.inkPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                  text = "$26",
                  style = TextStyle(
                    color = colors.inkTertiary,
                    fontSize = 14.sp,
                    textDecoration = TextDecoration.LineThrough,
                  ),
                )
                BasicText(
                  text = "$18",
                  style = TextStyle(color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
              }
            }
          }
        },
        overlay = {
          LiuliBadge(
            text = "Sale",
            accentColor = Color(0xFFE11D48),
            dotColor = Color(0xFFFFD60A),
            tint = 0.78f,
            modifier = Modifier
              .align(Alignment.TopEnd)
              .offset(x = (-2).dp, y = 2.dp),
          )
        },
      )
    }
  }

  // 6. On a Dock Item
  LiuliDetailSection(
    title = "On a Dock Item",
    subtitle = "Perched on a single dock item's corner; pressing that item boosts its badge.",
  ) {
    var activeDock by remember { mutableIntStateOf(0) }
    val dockBg = if (colors.isDark) Color(0xFF1E2230) else Color.White
    val activeBg = if (colors.isDark) Color.White else Color(0xFF171717)
    val activeInk = if (colors.isDark) Color(0xFF171717) else Color.White

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 148.dp) {
      Row(
        modifier = Modifier
          .background(dockBg, shape = ContinuousRoundedCornerShape.Capsule)
          .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        (0..3).forEach { idx ->
          val itemInteraction = remember(idx) { MutableInteractionSource() }
          val itemPressed by itemInteraction.collectIsPressedAsState()
          val selected = idx == activeDock
          val iconTint = if (selected) activeInk else colors.inkSecondary
          Box(
            modifier = Modifier
              .size(52.dp)
              .clickable(interactionSource = itemInteraction, indication = null) { activeDock = idx },
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(if (selected) activeBg else Color.Transparent),
              contentAlignment = Alignment.Center,
            ) {
              DockGlyph(index = idx, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            if (idx == 3) {
              LiuliBadge(
                text = "New",
                accentColor = Color(0xFFF97316),
                dotColor = Color(0xFFFFF7ED),
                boosted = itemPressed,
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .offset(x = 18.dp, y = (-12).dp),
              )
            }
          }
        }
      }
    }
  }

  // 7. Clearer Glass Over Colour
  LiuliDetailSection(
    title = "Clearer Glass Over Colour",
    subtitle = "Lower tint (0.35) lets underlying colour bands refract directly through the wide 96dp badge.",
  ) {
    val bandsBackdrop = rememberLiuliBackdropState()
    val bands = remember {
      listOf(Color(0xFF0A84FF), Color(0xFFFF375F), Color(0xFFFFD60A), Color(0xFF30D158))
    }

    LiuliBackdropHost(
      backdrop = bandsBackdrop,
      modifier = Modifier
        .fillMaxWidth()
        .height(210.dp)
        .clip(ContinuousRoundedCornerShape(28.dp)),
      content = {
        Box(modifier = Modifier.fillMaxSize()) {
          Row(modifier = Modifier.fillMaxSize()) {
            bands.forEach { band ->
              Box(modifier = Modifier.weight(1f).fillMaxHeight().background(band))
            }
          }
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Color.Black.copy(alpha = 0.22f)),
          )
          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            BasicText(
              text = "Colour Fields",
              style = TextStyle(color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
            )
            BasicText(
              text = "Tonight, 21:00 · Hall B",
              style = TextStyle(color = Color.White.copy(alpha = 0.84f), fontSize = 14.sp),
            )
          }
        }
      },
      overlay = {
        LiuliBadge(
          text = "Sold out",
          accentColor = Color.Black,
          contentColor = Color.White,
          dotColor = Color(0xFFFFD60A),
          tint = 0.35f,
          speed = 0.25f,
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(20.dp)
            .width(96.dp),
        )
      },
    )
  }
}

@Composable
private fun DockGlyph(index: Int, tint: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val sw = size.minDimension * 0.10f
    when (index) {
      0 -> {
        // Home
        val p = Path().apply {
          moveTo(size.width * 0.16f, size.height * 0.48f)
          lineTo(size.width * 0.50f, size.height * 0.16f)
          lineTo(size.width * 0.84f, size.height * 0.48f)
          moveTo(size.width * 0.26f, size.height * 0.44f)
          lineTo(size.width * 0.26f, size.height * 0.84f)
          lineTo(size.width * 0.74f, size.height * 0.84f)
          lineTo(size.width * 0.74f, size.height * 0.44f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
      }
      1 -> {
        // Search
        drawCircle(tint, radius = size.minDimension * 0.28f, center = Offset(size.width * 0.44f, size.height * 0.44f), style = Stroke(sw))
        drawLine(tint, Offset(size.width * 0.65f, size.height * 0.65f), Offset(size.width * 0.84f, size.height * 0.84f), sw, StrokeCap.Round)
      }
      2 -> {
        // Library
        drawLine(tint, Offset(size.width * 0.22f, size.height * 0.22f), Offset(size.width * 0.22f, size.height * 0.80f), sw, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.46f, size.height * 0.22f), Offset(size.width * 0.46f, size.height * 0.80f), sw, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.68f, size.height * 0.26f), Offset(size.width * 0.80f, size.height * 0.80f), sw, StrokeCap.Round)
      }
      else -> {
        // Store bag
        drawRoundRect(
          tint,
          topLeft = Offset(size.width * 0.20f, size.height * 0.34f),
          size = Size(size.width * 0.60f, size.height * 0.50f),
          cornerRadius = CornerRadius(size.minDimension * 0.10f),
          style = Stroke(sw),
        )
        val handle = Path().apply {
          moveTo(size.width * 0.36f, size.height * 0.34f)
          quadraticBezierTo(size.width * 0.50f, size.height * 0.10f, size.width * 0.64f, size.height * 0.34f)
        }
        drawPath(handle, tint, style = Stroke(sw, cap = StrokeCap.Round))
      }
    }
  }
}

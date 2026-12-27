package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliCard
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.model.concentricRadius
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.components.LiuliColorSwatchRow
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlin.math.roundToInt

internal fun cardCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "card",
  indexLabel = "06",
  verb = "HOLD",
  name = "LiuliCard",
  category = LiuliComponentCategory.Navigation,
  summary = "磨砂折射液态玻璃卡片：边缘向内牵引折射后方色彩与动态内容，正面叠加 3dp 柔霜与 1.5× 饱和度提纯，保障小组件与媒体信息清晰可读。",
  aligned = true,
  keywords = "card widget weather calendar now playing frosted hold surface blur",
  useFor = listOf(
    "叠加在色彩、壁纸或动态背景上的紧凑小组件：天气卡、日程卡、正在播放、摘要卡片。",
    "每屏 1–2 张聚焦型玻璃卡片，让背景色彩成为视觉层次的一部分。",
  ),
  avoidFor = listOf(
    "承载长文阅读或密集表单（背景会干扰阅读，请用普通实体卡片）。",
    "平铺纯色空白底板上使用 Clear 材质（无可折射纹理，建议改用 Tinted 材质）。",
    "单个可点击动作（请用 LiuliButton）。",
  ),
  specNotes = listOf(
    "Default Corner" to "28 dp continuous superellipse",
    "Light / Dark Tint" to "85% White · 62% #282828 + hairline",
    "Frost & Saturation" to "3 dp blur · 1.5× vivid saturation",
    "Pointer Motion" to "Static container (zero button swell)",
  ),
  preview = {
    val colors = LiuliTheme.colors
    val stageBg = if (colors.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)
    val previewBackdrop = rememberLiuliBackdropState(backgroundColor = stageBg)
    LiuliBackdropHost(
      backdrop = previewBackdrop,
      modifier = Modifier
        .fillMaxWidth()
        .height(172.dp)
        .clip(ContinuousRoundedCornerShape(LiuliSpecimenPreviewCornerRadius))
        .background(stageBg),
      content = {
        MovingColorPillRows(modifier = Modifier.fillMaxSize())
      },
      overlay = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          WeatherWidgetCard(
            modifier = Modifier.size(144.dp),
            tint = null,
            blur = 3.dp,
            material = LiuliButtonMaterial.Clear,
            containerColor = Color.Unspecified,
          )
        }
      },
    )
  },
  detailContent = {
    CardDetailShowcase()
  },
)

private val MarqueeGradients = listOf(
  Color(0xFFC084FC) to Color(0xFF9333EA), // purple
  Color(0xFF38BDF8) to Color(0xFF2563EB), // blue
  Color(0xFFFB923C) to Color(0xFFEA580C), // orange
  Color(0xFF4ADE80) to Color(0xFF16A34A), // green
  Color(0xFFF472B6) to Color(0xFFE11D48), // rose
  Color(0xFFFDE047) to Color(0xFFEAB308), // amber
)

@Composable
private fun MovingColorPillRows(modifier: Modifier = Modifier) {
  val a11y = LiuliTheme.accessibility

  // Keep infinite transition values as `State<Float>` and read strictly inside `onDrawBehind`
  // so 60fps marquee frames trigger 0 recompositions and 0 Brush/List allocations per frame.
  val infinite = rememberInfiniteTransition(label = "cardBackdropMarquee")
  val shiftAState = infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
    label = "rowA",
  )
  val shiftBState = infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(28000, easing = LinearEasing), RepeatMode.Restart),
    label = "rowB",
  )
  val reduceMotion = a11y.reduceMotion

  Box(
    modifier = modifier.drawWithCache {
      val pillW = 86.dp.toPx()
      val pillH = 44.dp.toPx()
      val pillGap = 14.dp.toPx()
      val rowGap = 14.dp.toPx()
      val stride = pillW + pillGap
      val count = MarqueeGradients.size
      val cycle = stride * count

      val totalH = pillH * 2f + rowGap
      val topRowY = (size.height - totalH) * 0.5f
      val bottomRowY = topRowY + pillH + rowGap
      val pillSize = Size(pillW, pillH)
      val radius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
      val pillBrushes = Array(count) { i ->
        val (startCol, endCol) = MarqueeGradients[i]
        Brush.horizontalGradient(
          colors = listOf(startCol, endCol),
          startX = 0f,
          endX = pillW,
        )
      }

      onDrawBehind {
        val phaseA = if (reduceMotion) 0.12f else shiftAState.value
        val phaseB = if (reduceMotion) 0.35f else shiftBState.value

        fun drawRow(y: Float, offsetPx: Float, colorShift: Int) {
          val normOffset = ((offsetPx % cycle) + cycle) % cycle
          var x = normOffset - cycle
          var idx = 0
          while (x < size.width + stride) {
            if (x + pillW > -stride) {
              val brush = pillBrushes[(idx + colorShift) % count]
              translate(left = x, top = y) {
                drawRoundRect(
                  brush = brush,
                  topLeft = Offset.Zero,
                  size = pillSize,
                  cornerRadius = radius,
                )
              }
            }
            x += stride
            idx++
          }
        }

        drawRow(y = topRowY, offsetPx = -phaseA * cycle, colorShift = 0)
        drawRow(y = bottomRowY, offsetPx = phaseB * cycle, colorShift = 3)
      }
    },
  )
}

@Composable
private fun WeatherWidgetCard(
  modifier: Modifier,
  material: LiuliButtonMaterial,
  tint: Float?,
  blur: Dp,
  containerColor: Color,
  cornerRadius: Dp = 28.dp,
) {
  val colors = LiuliTheme.colors
  val ink = when {
    material == LiuliButtonMaterial.Tinted && containerColor != Color.Unspecified -> {
      if (containerColor.luminance() > 0.62f) Color(0xFF171717) else Color.White
    }
    else -> colors.inkPrimary
  }

  LiuliCard(
    modifier = modifier,
    material = material,
    tint = tint,
    blur = blur,
    containerColor = containerColor,
    shape = ContinuousRoundedCornerShape(cornerRadius),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        BasicText(
          text = "Istanbul ↗",
          style = TextStyle(color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        )
        BasicText(
          text = "16°",
          style = TextStyle(
            color = ink,
            fontSize = 40.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.6).sp,
          ),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        BasicText(
          text = "☁  Cloudy",
          style = TextStyle(color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
        BasicText(
          text = "H:19°  L:15°",
          style = TextStyle(color = ink.copy(alpha = 0.62f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
        )
      }
    }
  }
}

@Composable
private fun CardDetailShowcase() {
  val colors = LiuliTheme.colors

  var material by remember { mutableStateOf(LiuliButtonMaterial.Clear) }
  var tint by remember(colors.isDark) { mutableFloatStateOf(if (colors.isDark) 0.62f else 0.85f) }
  var blurDp by remember { mutableFloatStateOf(3f) }
  var cornerDp by remember { mutableStateOf(28.dp) }
  var swatchIdx by remember { mutableIntStateOf(0) }

  val tintedSwatches = remember {
    listOf(
      "Sky" to Color(0xFF0EA5E9),
      "Violet" to Color(0xFF7C3AED),
      "Rose" to Color(0xFFE11D48),
      "Emerald" to Color(0xFF059669),
      "Obsidian" to Color(0xFF171717),
    )
  }

  // 1. Live Motion Hero Stage: Moving colour pills refracted through Weather + Today cards
  val stageBg = if (colors.isDark) Color(0xFF10131C) else Color(0xFFEEEEF0)
  val heroBackdrop = rememberLiuliBackdropState(backgroundColor = stageBg)
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    BasicText(
      text = "LIVE STAGE",
      style = TextStyle(
        color = colors.inkTertiary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
      ),
    )
    LiuliBackdropHost(
      backdrop = heroBackdrop,
      modifier = Modifier
        .fillMaxWidth()
        .height(256.dp)
        .clip(ContinuousRoundedCornerShape(28.dp))
        .background(stageBg),
      content = {
        MovingColorPillRows(modifier = Modifier.fillMaxSize())
      },
      overlay = {
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          WeatherWidgetCard(
            modifier = Modifier.size(width = 144.dp, height = 166.dp),
            material = material,
            tint = tint,
            blur = blurDp.dp,
            containerColor = tintedSwatches[swatchIdx].second,
            cornerRadius = cornerDp,
          )

          // Calendar Today card beside Weather
          val calInk = when {
            material == LiuliButtonMaterial.Tinted -> {
              if (tintedSwatches[swatchIdx].second.luminance() > 0.62f) Color(0xFF171717) else Color.White
            }
            else -> colors.inkPrimary
          }
          LiuliCard(
            modifier = Modifier.size(width = 178.dp, height = 166.dp),
            material = material,
            tint = tint,
            blur = blurDp.dp,
            containerColor = tintedSwatches[swatchIdx].second,
            shape = ContinuousRoundedCornerShape(cornerDp),
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
              ) {
                BasicText(
                  text = "Sunday",
                  style = TextStyle(color = calInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
                BasicText(
                  text = "13",
                  style = TextStyle(
                    color = calInk,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1).sp,
                  ),
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarEventRow("Design review", "10:00 · Studio", Color(0xFF0A84FF), calInk)
                CalendarEventRow("Team standup", "14:30 · Room 4", Color(0xFFFF6B3D), calInk)
              }
            }
          }
        }
      },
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

    if (material == LiuliButtonMaterial.Clear) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          BasicText("Tint Cover", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
          BasicText("${(tint * 100).roundToInt()}%", style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
        }
        LiuliSlider(value = tint, onValueChange = { tint = it }, valueRange = 0f..1f)
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          BasicText("Frost Blur", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
          BasicText("${blurDp.roundToInt()} dp", style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
        }
        LiuliSlider(value = blurDp, onValueChange = { blurDp = it }, valueRange = 0f..14f)
      }
    } else {
      LiuliColorSwatchRow(
        label = "Tinted Colour",
        swatches = tintedSwatches,
        selectedIndex = swatchIdx,
        onSelect = { swatchIdx = it },
      )
    }

    LiuliPlaygroundOptionRow(
      label = "Corner Radius",
      options = listOf(16.dp, 24.dp, 28.dp, 36.dp),
      selected = cornerDp,
      labelOf = { "${it.value.toInt()}dp" },
      onSelect = { cornerDp = it },
    )
  }

  // 3. Widgets Over a Wallpaper (Activity Ring + Batteries + Now Playing)
  LiuliDetailSection(
    title = "Widgets Over a Wallpaper",
    subtitle = "Vivid diagonal bands and three crisp discs bent gently around every card rim.",
  ) {
    val wallpaperBackdrop = rememberLiuliBackdropState()
    val wallpaperGradient = remember {
      Brush.linearGradient(
        0.0f to Color(0xFF0A84FF),
        0.24f to Color(0xFF5E5CE6),
        0.48f to Color(0xFFBF5AF2),
        0.72f to Color(0xFFFF375F),
        1.0f to Color(0xFFFF9F0A),
      )
    }

    val wallpaperPadding = 14.dp
    val wallpaperOuterCorner = 42.dp
    LiuliBackdropHost(
      backdrop = wallpaperBackdrop,
      staticContentKey = "cardWallpaper",
      modifier = Modifier
        .fillMaxWidth()
        .height(376.dp)
        .clip(ContinuousRoundedCornerShape(wallpaperOuterCorner)),
      content = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(wallpaperGradient),
        ) {
          Box(
            modifier = Modifier
              .offset(x = 22.dp, y = (-32).dp)
              .size(144.dp)
              .clip(CircleShape)
              .background(Color(0xFFFFD60A)),
          )
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .offset(x = (-14).dp, y = 16.dp)
              .size(192.dp)
              .clip(CircleShape)
              .background(Color(0xFF30D158)),
          )
          Box(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .offset(x = 64.dp, y = 44.dp)
              .size(164.dp)
              .clip(CircleShape)
              .background(Color.White),
          )
        }
      },
      overlay = {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(wallpaperPadding),
          verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Activity widget
            LiuliCard(
              modifier = Modifier
                .weight(1f)
                .aspectRatio(1f),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                ActivityRing(progress = 420f / 600f, color = Color(0xFFFF375F), modifier = Modifier.size(56.dp))
                Column {
                  Row(verticalAlignment = Alignment.Bottom) {
                    BasicText(
                      text = "420",
                      style = TextStyle(color = colors.inkPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                    )
                    BasicText(
                      text = "/600",
                      style = TextStyle(color = colors.inkPrimary.copy(alpha = 0.48f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                    )
                  }
                  BasicText(
                    text = "MOVE · KCAL",
                    style = TextStyle(color = Color(0xFFFF375F), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                  )
                }
              }
            }

            // Batteries widget
            LiuliCard(
              modifier = Modifier
                .weight(1f)
                .aspectRatio(1f),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                BatteryMeterRow("Phone", 82, colors.inkPrimary)
                BatteryMeterRow("Earbuds", 64, colors.inkPrimary)
                BatteryMeterRow("Watch", 18, colors.inkPrimary)
              }
            }
          }

          // Now playing widget
          LiuliCard(
            modifier = Modifier
              .fillMaxWidth()
              .height(114.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(82.dp)
                  .clip(ContinuousRoundedCornerShape(concentricRadius(28.dp, 14.dp)))
                  .background(
                    Brush.linearGradient(listOf(Color(0xFFFF375F), Color(0xFF5E5CE6))),
                  ),
              ) {
                Box(
                  modifier = Modifier
                    .offset(x = 12.dp, y = 12.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFD60A)),
                )
              }
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                BasicText(
                  text = "NOW PLAYING",
                  style = TextStyle(color = colors.inkPrimary.copy(alpha = 0.55f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                )
                BasicText(
                  text = "Slow Liquid",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  style = TextStyle(color = colors.inkPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                )
                BasicText(
                  text = "Glasswork",
                  maxLines = 1,
                  style = TextStyle(color = colors.inkPrimary.copy(alpha = 0.62f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(Modifier.height(4.dp))
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(ContinuousRoundedCornerShape.Capsule)
                    .background(colors.inkPrimary.copy(alpha = 0.14f)),
                ) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth(0.38f)
                      .fillMaxHeight()
                      .clip(ContinuousRoundedCornerShape.Capsule)
                      .background(colors.inkPrimary),
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  BasicText("1:12", style = TextStyle(color = colors.inkPrimary.copy(alpha = 0.55f), fontSize = 10.5.sp))
                  BasicText("-2:04", style = TextStyle(color = colors.inkPrimary.copy(alpha = 0.55f), fontSize = 10.5.sp))
                }
              }
            }
          }
        }
      },
    )
  }

  // 4. Clearer Glass (blur = 0, tint = 0.3) vs Tinted Glass comparison
  LiuliDetailSection(
    title = "Clearer Glass & Tinted Variants",
    subtitle = "Left: zero blur & 30% tint shows sharp rim refraction. Right: solid Tinted glass card.",
  ) {
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Aurora, minHeight = 168.dp) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        LiuliCard(
          modifier = Modifier
            .weight(1f)
            .height(116.dp),
          blur = 0.dp,
          tint = 0.30f,
        ) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            BasicText("Clearer", style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            BasicText("blur = 0dp · tint = 0.30", style = TextStyle(color = Color.White.copy(alpha = 0.80f), fontSize = 11.5.sp))
          }
        }
        LiuliCard(
          modifier = Modifier
            .weight(1f)
            .height(116.dp),
          material = LiuliButtonMaterial.Tinted,
          containerColor = Color(0xFF0EA5E9),
        ) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            BasicText("Tinted", style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            BasicText("Solid sky glass surface", style = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp))
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarEventRow(title: String, note: String, accent: Color, ink: Color) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .width(3.5.dp)
        .height(26.dp)
        .clip(ContinuousRoundedCornerShape.Capsule)
        .background(accent),
    )
    Column {
      BasicText(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
      BasicText(note, maxLines = 1, style = TextStyle(color = ink.copy(alpha = 0.58f), fontSize = 10.5.sp))
    }
  }
}

@Composable
private fun ActivityRing(progress: Float, color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val sw = size.minDimension * 0.16f
    val inset = sw * 0.5f
    val arcSize = Size(size.width - sw, size.height - sw)
    drawArc(
      color = color.copy(alpha = 0.22f),
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      topLeft = Offset(inset, inset),
      size = arcSize,
      style = Stroke(width = sw),
    )
    drawArc(
      color = color,
      startAngle = -90f,
      sweepAngle = 360f * progress.coerceIn(0f, 1f),
      useCenter = false,
      topLeft = Offset(inset, inset),
      size = arcSize,
      style = Stroke(width = sw, cap = StrokeCap.Round),
    )
  }
}

@Composable
private fun BatteryMeterRow(name: String, level: Int, ink: Color) {
  val barColor = if (level > 20) Color(0xFF30D158) else Color(0xFFFF375F)
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      BasicText(name, style = TextStyle(color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
      BasicText("$level%", style = TextStyle(color = ink.copy(alpha = 0.60f), fontSize = 11.sp, fontWeight = FontWeight.Medium))
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(4.dp)
        .clip(ContinuousRoundedCornerShape.Capsule)
        .background(ink.copy(alpha = 0.14f)),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(level / 100f)
          .fillMaxHeight()
          .clip(ContinuousRoundedCornerShape.Capsule)
          .background(barColor),
      )
    }
  }
}

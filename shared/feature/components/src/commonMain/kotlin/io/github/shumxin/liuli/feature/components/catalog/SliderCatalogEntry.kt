package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliSliderSize
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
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
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun sliderCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "slider",
  indexLabel = "08",
  verb = "SLIDE",
  name = "LiuliSlider",
  category = LiuliComponentCategory.Selection,
  summary = "带宽域折射液态玻璃滑块的区间滑杆：静止时为精致白胶囊，按压拖拽时膨大为澄澈宽透镜实时折射轨道与分段刻度点，支持连续调节与分段磁吸档位（steps / showTickMarks）。",
  aligned = true,
  keywords = "slider range slide volume brightness optics lens counter steps ticks segmented",
  useFor = listOf(
    "在连续区间内直观调节数值：音量、亮度、透明度、缩放比例。",
    "需要明确固定档位与磁吸刻度点位的分段选择：字号档位、震动强度、倍速。",
  ),
  avoidFor = listOf(
    "需要精确键入多位数字的场景（请用文本输入框）。",
    "防误触单次动作确认（请用 LiuliSlideToConfirm）。",
  ),
  specNotes = listOf(
    "Track Heights" to "Sm 6 · Md 9 · Lg 13 · Xl 18 dp",
    "Rest / Held Lens" to "132×68 → 245×120 golden ratios",
    "Segmented Ticks" to "steps + showTickMarks · magnetic detent snap",
    "Value Readout" to "Rolling LiuliCounter drum",
  ),
  preview = {
    var brightness by remember { mutableFloatStateOf(40f) }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliSlider(
        value = brightness,
        onValueChange = { brightness = it },
        valueRange = 0f..100f,
        step = 1f,
        label = "Brightness",
        showValue = true,
        startIcon = { SliderMoonIcon(it) },
        endIcon = { SliderSunIcon(it) },
      )
    }
  },
  detailContent = {
    SliderDetailShowcase()
  },
)

@Composable
private fun SliderDetailShowcase() {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var brightness by remember { mutableFloatStateOf(40f) }
  var sliderSize by remember { mutableStateOf(LiuliSliderSize.Md) }
  var swatchIdx by remember { mutableIntStateOf(0) }
  var restFrost by remember { mutableFloatStateOf(1f) }
  var lensScale by remember { mutableFloatStateOf(1f) }
  var showValue by remember { mutableStateOf(true) }
  var showTickMarks by remember { mutableStateOf(false) }

  val colorSwatches = remember {
    listOf(
      "Blue" to Color(0xFF3291FF),
      "Green" to Color(0xFF34C759),
      "Orange" to Color(0xFFFF9500),
      "Pink" to Color(0xFFFF2D55),
      "Violet" to Color(0xFF8B5CF6),
    )
  }

  // 1. Hero Stage: Brightness slider with Moon / Sun icons and rolling counter
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = if (showTickMarks) {
      "Segmented mode (5 stops): watch tick dots refract beneath the magnifying glass lens"
    } else {
      "Hold and drag the pill to open the wide refractive glass lens"
    },
  ) {
    LiuliSlider(
      value = brightness,
      onValueChange = { brightness = it },
      modifier = Modifier.liuliPromoAnchor("slider_hero"),
      valueRange = 0f..100f,
      step = 1f,
      steps = if (showTickMarks) 3 else 0,
      showTickMarks = showTickMarks,
      size = sliderSize,
      activeColor = colorSwatches[swatchIdx].second,
      label = "Brightness",
      showValue = showValue,
      startIcon = { SliderMoonIcon(it) },
      endIcon = { SliderSunIcon(it) },
      restFrost = restFrost,
      lensScale = lensScale,
    )
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliSliderSize.entries,
      selected = sliderSize,
      labelOf = { "${it.name} (${it.trackHeight.value.toInt()}dp)" },
      onSelect = { sliderSize = it },
    )

    LiuliColorSwatchRow(
      label = "Track Fill Colour",
      swatches = colorSwatches,
      selectedIndex = swatchIdx,
      onSelect = { swatchIdx = it },
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText("Rest Frost", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        BasicText("${(restFrost * 100).roundToInt()}%", style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
      }
      LiuliSlider(value = restFrost, onValueChange = { restFrost = it }, size = LiuliSliderSize.Sm)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText("Held Lens Scale", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        BasicText("${(lensScale * 100).roundToInt()}%", style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
      }
      LiuliSlider(value = lensScale, onValueChange = { lensScale = it }, valueRange = 0.57f..1f, size = LiuliSliderSize.Sm)
    }

    LiuliPlaygroundSwitchRow(
      label = "Segmented Tick Marks (5 stops)",
      checked = showTickMarks,
      onCheckedChange = { enabledTicks ->
        showTickMarks = enabledTicks
        if (enabledTicks) {
          brightness = (brightness / 25f).roundToInt() * 25f
        }
      },
    )

    LiuliPlaygroundSwitchRow(
      label = "Show Rolling Value Counter",
      checked = showValue,
      onCheckedChange = { showValue = it },
    )
  }

  // 3. Segmented Tick Marks Gallery
  LiuliDetailSection(
    title = "Segmented Tick Marks",
    subtitle = "steps defines intermediate stop points while showTickMarks toggles visible dots and magnetic detent feel; holding opens the clear lens to refract the dots beneath.",
  ) {
    val textSizeLabels = remember { listOf("XS", "S", "M", "L", "XL") }
    var textSizeStep by remember { mutableFloatStateOf(2f) }
    var committedLabel by remember { mutableStateOf("M") }
    var hapticLevel by remember { mutableFloatStateOf(50f) }
    var hiddenTickStep by remember { mutableFloatStateOf(2f) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 264.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
      ) {
        val activeIdx = textSizeStep.roundToInt().coerceIn(0, textSizeLabels.lastIndex)
        LiuliSlider(
          value = textSizeStep,
          onValueChange = { textSizeStep = it },
          onValueChangeFinished = { committedLabel = textSizeLabels[textSizeStep.roundToInt().coerceIn(0, textSizeLabels.lastIndex)] },
          valueRange = 0f..4f,
          steps = 3,
          showTickMarks = true,
          label = "Text Size · ${textSizeLabels[activeIdx]} (saved: $committedLabel)",
          activeColor = Color(0xFF3291FF),
        )

        LiuliSlider(
          value = hapticLevel,
          onValueChange = { hapticLevel = it },
          valueRange = 0f..100f,
          steps = 3,
          showTickMarks = true,
          size = LiuliSliderSize.Lg,
          label = "Haptic Intensity (Lg track)",
          showValue = true,
          activeColor = Color(0xFF34C759),
        )

        LiuliSlider(
          value = hiddenTickStep,
          onValueChange = { hiddenTickStep = it },
          valueRange = 0f..5f,
          steps = 4,
          showTickMarks = false,
          label = "Stepped without Tick Marks (6 stops)",
          showValue = true,
          activeColor = Color(0xFFFF9500),
        )
      }
    }
  }

  // 3. Colours gallery
  LiuliDetailSection(
    title = "Colours",
    subtitle = "Custom activeColor tints the filled track while the thumb stays crisp white at rest and clear glass when held.",
  ) {
    var blue by remember { mutableFloatStateOf(30f) }
    var green by remember { mutableFloatStateOf(45f) }
    var orange by remember { mutableFloatStateOf(60f) }
    var pink by remember { mutableFloatStateOf(75f) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 292.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
      ) {
        LiuliSlider(value = blue, onValueChange = { blue = it }, valueRange = 0f..100f, step = 1f, label = "Blue", showValue = true, activeColor = Color(0xFF3291FF))
        LiuliSlider(value = green, onValueChange = { green = it }, valueRange = 0f..100f, step = 1f, label = "Green", showValue = true, activeColor = Color(0xFF34C759))
        LiuliSlider(value = orange, onValueChange = { orange = it }, valueRange = 0f..100f, step = 1f, label = "Orange", showValue = true, activeColor = Color(0xFFFF9500))
        LiuliSlider(value = pink, onValueChange = { pink = it }, valueRange = 0f..100f, step = 1f, label = "Pink", showValue = true, activeColor = Color(0xFFFF2D55))
      }
    }
  }

  // 4. Size Scale
  LiuliDetailSection(
    title = "Size Scale",
    subtitle = "Sm (6dp), Md (9dp), and Lg (13dp) tracks with proportionally scaled glass lenses.",
  ) {
    var smVal by remember { mutableFloatStateOf(35f) }
    var mdVal by remember { mutableFloatStateOf(55f) }
    var lgVal by remember { mutableFloatStateOf(72f) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 220.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        LiuliSlider(value = smVal, onValueChange = { smVal = it }, valueRange = 0f..100f, step = 1f, size = LiuliSliderSize.Sm, label = "Sm (6dp)", showValue = true)
        LiuliSlider(value = mdVal, onValueChange = { mdVal = it }, valueRange = 0f..100f, step = 1f, size = LiuliSliderSize.Md, label = "Md (9dp)", showValue = true)
        LiuliSlider(value = lgVal, onValueChange = { lgVal = it }, valueRange = 0f..100f, step = 1f, size = LiuliSliderSize.Lg, label = "Lg (13dp)", showValue = true)
      }
    }
  }
}

@Composable
private fun SliderMoonIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val path = Path().apply {
      moveTo(size.width * 0.64f, size.height * 0.16f)
      cubicTo(
        size.width * 0.36f, size.height * 0.22f,
        size.width * 0.34f, size.height * 0.66f,
        size.width * 0.72f, size.height * 0.74f,
      )
      cubicTo(
        size.width * 0.56f, size.height * 0.90f,
        size.width * 0.20f, size.height * 0.80f,
        size.width * 0.18f, size.height * 0.50f,
      )
      cubicTo(
        size.width * 0.16f, size.height * 0.22f,
        size.width * 0.42f, size.height * 0.10f,
        size.width * 0.64f, size.height * 0.16f,
      )
      close()
    }
    drawPath(path, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun SliderSunIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val sw = size.minDimension * 0.11f
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = size.minDimension * 0.20f
    drawCircle(tint, radius = r, center = Offset(cx, cy), style = Stroke(sw))
    val inner = size.minDimension * 0.32f
    val outer = size.minDimension * 0.44f
    for (i in 0 until 8) {
      val ang = i * (PI / 4.0)
      val c = cos(ang).toFloat()
      val s = sin(ang).toFloat()
      drawLine(
        color = tint,
        start = Offset(cx + c * inner, cy + s * inner),
        end = Offset(cx + c * outer, cy + s * outer),
        strokeWidth = sw,
        cap = StrokeCap.Round,
      )
    }
  }
}

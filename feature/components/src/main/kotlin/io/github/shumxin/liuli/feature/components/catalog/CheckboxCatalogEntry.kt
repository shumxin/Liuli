package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliCheckbox
import io.github.shumxin.liuli.core.designsystem.LiuliCheckboxShape
import io.github.shumxin.liuli.core.designsystem.LiuliCheckboxSize
import io.github.shumxin.liuli.core.designsystem.LiuliRadioButton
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
import kotlin.math.roundToInt

internal fun checkboxCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "checkbox",
  indexLabel = "10",
  verb = "TICK",
  name = "LiuliCheckbox",
  category = LiuliComponentCategory.Selection,
  summary = "常驻澄澈液态玻璃盖罩下的凹槽复选框：静止时即以 1.2× 悬垂玻璃帽折射下方底槽与自绘对勾，按压时弹性膨大 1.18×，支持圆角方与圆形。",
  aligned = true,
  keywords = "checkbox tick radio form glass cap circle rounded select",
  useFor = listOf(
    "列表多选与表单条款同意（需随表单提交而非立即生效的选择）。",
    "同时支持标准圆角方形（Rounded）与圆形任务勾选（Circle）。",
  ),
  avoidFor = listOf(
    "立即生效的系统开关（请用 LiuliSwitch）。",
    "2–5 项互斥视图切换（请用 LiuliTabs）。",
  ),
  specNotes = listOf(
    "Box Sizes" to "Sm 18 · Md 22 · Lg 28 dp",
    "Always-On Cap" to "1.20× overhang · 0.55 rest bend",
    "Press Swell" to "1.18× default spring swell",
    "Shapes" to "Rounded (0.30×) · Circle (0.50×)",
  ),
  preview = {
    var rememberMe by remember { mutableStateOf(true) }
    var circleOn by remember { mutableStateOf(false) }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LiuliCheckbox(
          checked = rememberMe,
          onCheckedChange = { rememberMe = it },
          label = "Remember this device",
        )
        LiuliCheckbox(
          checked = circleOn,
          onCheckedChange = { circleOn = it },
          shape = LiuliCheckboxShape.Circle,
          label = "Circle",
        )
      }
    }
  },
  detailContent = {
    CheckboxDetailShowcase()
  },
)

@Composable
private fun CheckboxDetailShowcase() {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var rememberMe by remember { mutableStateOf(true) }
  var circleOn by remember { mutableStateOf(false) }
  var shape by remember { mutableStateOf(LiuliCheckboxShape.Rounded) }
  var boxSize by remember { mutableStateOf(LiuliCheckboxSize.Md) }
  var swatchIdx by remember { mutableIntStateOf(0) }
  var swell by remember { mutableFloatStateOf(1.18f) }
  var enabled by remember { mutableStateOf(true) }

  val colorSwatches = remember {
    listOf(
      "Blue" to Color(0xFF3291FF),
      "Green" to Color(0xFF34C759),
      "Orange" to Color(0xFFFF9500),
      "Pink" to Color(0xFFFF2D55),
      "Violet" to Color(0xFF8B5CF6),
    )
  }

  // 1. Hero Stage: Remember this device + Circle
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "The clear glass cap refracts the recessed box & checkmark even at rest",
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
      LiuliCheckbox(
        checked = rememberMe,
        onCheckedChange = { rememberMe = it },
        label = "Remember this device",
        description = "Stay signed in for 30 days",
        shape = shape,
        size = boxSize,
        accentColor = colorSwatches[swatchIdx].second,
        swell = swell,
        enabled = enabled,
      )
      LiuliCheckbox(
        checked = circleOn,
        onCheckedChange = { circleOn = it },
        label = "Circle",
        shape = LiuliCheckboxShape.Circle,
        size = boxSize,
        accentColor = colorSwatches[swatchIdx].second,
        swell = swell,
        enabled = enabled,
      )
    }
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Shape",
      options = LiuliCheckboxShape.entries,
      selected = shape,
      labelOf = { it.name },
      onSelect = { shape = it },
    )

    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliCheckboxSize.entries,
      selected = boxSize,
      labelOf = { "${it.name} (${it.boxSize.value.toInt()}dp)" },
      onSelect = { boxSize = it },
    )

    LiuliColorSwatchRow(
      label = "Checked Colour",
      swatches = colorSwatches,
      selectedIndex = swatchIdx,
      onSelect = { swatchIdx = it },
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText("Press Swell", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        BasicText("${(swell * 100).roundToInt()}%", style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
      }
      LiuliSlider(value = swell, onValueChange = { swell = it }, valueRange = 1.0f..1.35f, size = LiuliSliderSize.Sm)
    }

    LiuliPlaygroundSwitchRow(
      label = "Enabled",
      checked = enabled,
      onCheckedChange = { enabled = it },
    )
  }

  // 3. Colours Gallery
  LiuliDetailSection(
    title = "Colours",
    subtitle = "Custom accentColor tints the checked box under the clear glass cap while the checkmark stays crisp white.",
  ) {
    var blue by remember { mutableStateOf(true) }
    var green by remember { mutableStateOf(true) }
    var orange by remember { mutableStateOf(true) }
    var pink by remember { mutableStateOf(true) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 200.dp) {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LiuliCheckbox(checked = blue, onCheckedChange = { blue = it }, label = "Blue", accentColor = Color(0xFF3291FF))
        LiuliCheckbox(checked = green, onCheckedChange = { green = it }, label = "Green", accentColor = Color(0xFF34C759))
        LiuliCheckbox(checked = orange, onCheckedChange = { orange = it }, label = "Orange", accentColor = Color(0xFFFF9500))
        LiuliCheckbox(checked = pink, onCheckedChange = { pink = it }, label = "Pink", accentColor = Color(0xFFFF2D55))
      }
    }
  }

  // 4. Size Scale & Radio Companion
  LiuliDetailSection(
    title = "Size Scale & Radio Companion",
    subtitle = "Sm (18dp), Md (22dp), and Lg (28dp) checkboxes alongside LiuliRadioButton.",
  ) {
    var s1 by remember { mutableStateOf(true) }
    var s2 by remember { mutableStateOf(true) }
    var s3 by remember { mutableStateOf(true) }
    var radioIdx by remember { mutableIntStateOf(0) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 148.dp) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(24.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliCheckbox(checked = s1, onCheckedChange = { s1 = it }, size = LiuliCheckboxSize.Sm)
          LiuliCheckbox(checked = s2, onCheckedChange = { s2 = it }, size = LiuliCheckboxSize.Md)
          LiuliCheckbox(checked = s3, onCheckedChange = { s3 = it }, size = LiuliCheckboxSize.Lg)
          LiuliCheckbox(checked = true, onCheckedChange = {}, enabled = false)
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(20.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          listOf("Standard", "Dense", "Compact").forEachIndexed { idx, name ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiuliRadioButton(selected = radioIdx == idx, onClick = { radioIdx = idx })
              BasicText(name, style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp))
            }
          }
        }
      }
    }
  }
}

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliSliderSize
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliSwitchLabelSide
import io.github.shumxin.liuli.core.designsystem.LiuliSwitchSize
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun switchCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "switch",
  indexLabel = "09",
  verb = "FLIP",
  name = "LiuliSwitch",
  category = LiuliComponentCategory.Selection,
  summary = "带跨轨放大液态玻璃滑块的即时开关：点击、拖拽或轻扫跨越轨道时，白色滑块膨大 1.55× 为澄澈折射透镜并带弹性过冲落位；支持异步加载态（滑块轻收为琉璃胶囊并浮现渐隐光弧，完成后丝滑切轨）。",
  aligned = true,
  keywords = "switch toggle flip boolean notifications lens flick loading async",
  useFor = listOf(
    "立即生效或需异步确认的布尔型系统与功能开关：Wi-Fi、热点、通知、深色模式。",
    "支持点击切换、按住拖拽/轻扫跨越轨道，以及等待请求完成前的 loading 锁定态。",
  ),
  avoidFor = listOf(
    "需要点击提交按钮才生效的表单勾选（请用 LiuliCheckbox）。",
    "两个以上互斥状态切换（请用 LiuliTabs）。",
  ),
  specNotes = listOf(
    "Track Heights" to "Sm 22 · Md 28 · Lg 36 dp",
    "Track Ratio" to "137×60 track · 81×51 knob",
    "Crossing Lens" to "1.55× clear magnifying glass",
    "Async Loading" to "Compact tucked knob + 800ms tapered arc · input locked",
  ),
  preview = {
    var on by remember { mutableStateOf(true) }
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliSwitch(
        checked = on,
        onCheckedChange = { on = it },
        label = "Notifications",
        description = "Banners and sounds",
      )
    }
  },
  detailContent = {
    SwitchDetailShowcase()
  },
)

@Composable
private fun SwitchDetailShowcase() {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var checked by remember { mutableStateOf(true) }
  var switchSize by remember { mutableStateOf(LiuliSwitchSize.Md) }
  var labelSide by remember { mutableStateOf(LiuliSwitchLabelSide.Right) }
  var swatchIdx by remember { mutableIntStateOf(0) }
  var lensScale by remember { mutableFloatStateOf(1.55f) }
  var enabled by remember { mutableStateOf(true) }
  var heroLoading by remember { mutableStateOf(false) }

  val colorSwatches = remember {
    listOf(
      "Blue" to Color(0xFF3291FF),
      "Green" to Color(0xFF34C759),
      "Orange" to Color(0xFFFF9500),
      "Pink" to Color(0xFFFF2D55),
      "Violet" to Color(0xFF8B5CF6),
    )
  }

  // 1. Hero Stage: Notifications switch
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = if (heroLoading) {
      "Loading state: knob tucks softly with a tapered comet arc and pauses repeated input"
    } else {
      "Tap, press & drag, or flick the knob to watch the 1.55× clear glass lens cross"
    },
  ) {
    LiuliSwitch(
      checked = checked,
      onCheckedChange = { checked = it },
      modifier = Modifier.liuliPromoAnchor("switch_hero"),
      label = "Notifications",
      description = "Banners and sounds",
      size = switchSize,
      labelSide = labelSide,
      activeColor = colorSwatches[swatchIdx].second,
      lensScale = lensScale,
      enabled = enabled,
      loading = heroLoading,
      loadingDescription = "Updating notifications",
    )
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliSwitchSize.entries,
      selected = switchSize,
      labelOf = { "${it.name} (${it.trackHeight.value.toInt()}dp)" },
      onSelect = { switchSize = it },
    )

    LiuliPlaygroundOptionRow(
      label = "Label Side",
      options = LiuliSwitchLabelSide.entries,
      selected = labelSide,
      labelOf = { it.name },
      onSelect = { labelSide = it },
    )

    LiuliColorSwatchRow(
      label = "Active Track Colour",
      swatches = colorSwatches,
      selectedIndex = swatchIdx,
      onSelect = { swatchIdx = it },
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText("Travelling Lens Scale", style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        BasicText("${(lensScale * 100).roundToInt()}%", style = TextStyle(color = colors.inkPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
      }
      LiuliSlider(value = lensScale, onValueChange = { lensScale = it }, valueRange = 1.1f..1.75f, size = LiuliSliderSize.Sm)
    }

    LiuliPlaygroundSwitchRow(
      label = "Loading",
      checked = heroLoading,
      onCheckedChange = { heroLoading = it },
    )

    LiuliPlaygroundSwitchRow(
      label = "Enabled",
      checked = enabled,
      onCheckedChange = { enabled = it },
    )
  }

  // 3. Async Loading Gallery
  LiuliDetailSection(
    title = "Async Loading",
    subtitle = "Tap to simulate an asynchronous toggle: the glass knob tucks with a luminous comet arc, locks duplicate taps, then glides cleanly once confirmed or reverts on failure.",
  ) {
    val scope = rememberCoroutineScope()
    var hotspotOn by remember { mutableStateOf(false) }
    var hotspotLoading by remember { mutableStateOf(false) }
    var hotspotHint by remember { mutableStateOf("Tap to toggle (1.1s async confirm)") }

    var cloudOn by remember { mutableStateOf(true) }
    var cloudLoading by remember { mutableStateOf(false) }
    var cloudHint by remember { mutableStateOf("Simulates failed request & clean revert") }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 200.dp) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        LiuliSwitch(
          checked = hotspotOn,
          onCheckedChange = { target ->
            hotspotLoading = true
            hotspotHint = if (target) "Starting hotspot…" else "Stopping hotspot…"
            scope.launch {
              delay(1100L)
              hotspotOn = target
              hotspotLoading = false
              hotspotHint = if (target) "Hotspot active" else "Hotspot off"
            }
          },
          modifier = Modifier.fillMaxWidth(),
          loading = hotspotLoading,
          loadingDescription = hotspotHint,
          label = "Personal Hotspot",
          description = hotspotHint,
          activeColor = Color(0xFF3291FF),
        )

        LiuliSwitch(
          checked = cloudOn,
          onCheckedChange = {
            cloudLoading = true
            cloudHint = "Contacting server…"
            scope.launch {
              delay(1100L)
              cloudLoading = false
              cloudHint = "Request failed · kept current state"
            }
          },
          modifier = Modifier.fillMaxWidth(),
          loading = cloudLoading,
          loadingDescription = cloudHint,
          label = "Cloud Backup",
          description = cloudHint,
          activeColor = Color(0xFF34C759),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliSwitch(
            checked = false,
            onCheckedChange = {},
            loading = true,
            size = LiuliSwitchSize.Sm,
            activeColor = Color(0xFF3291FF),
          )
          LiuliSwitch(
            checked = true,
            onCheckedChange = {},
            loading = true,
            size = LiuliSwitchSize.Md,
            activeColor = Color(0xFFFF9500),
          )
          LiuliSwitch(
            checked = true,
            onCheckedChange = {},
            loading = true,
            size = LiuliSwitchSize.Lg,
            activeColor = Color(0xFFFF2D55),
          )
        }
      }
    }
  }

  // 3. Colours Gallery
  LiuliDetailSection(
    title = "Colours",
    subtitle = "Active track adopts any accent colour while the resting knob stays crisp white.",
  ) {
    var blue by remember { mutableStateOf(true) }
    var green by remember { mutableStateOf(true) }
    var orange by remember { mutableStateOf(true) }
    var pink by remember { mutableStateOf(true) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 220.dp) {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LiuliSwitch(checked = blue, onCheckedChange = { blue = it }, label = "Blue", activeColor = Color(0xFF3291FF))
        LiuliSwitch(checked = green, onCheckedChange = { green = it }, label = "Green", activeColor = Color(0xFF34C759))
        LiuliSwitch(checked = orange, onCheckedChange = { orange = it }, label = "Orange", activeColor = Color(0xFFFF9500))
        LiuliSwitch(checked = pink, onCheckedChange = { pink = it }, label = "Pink", activeColor = Color(0xFFFF2D55))
      }
    }
  }

  // 4. Size Scale & Disabled
  LiuliDetailSection(
    title = "Size Scale & Disabled",
    subtitle = "Sm (22dp), Md (28dp), and Lg (36dp) proportions plus 40% disabled state.",
  ) {
    var smOn by remember { mutableStateOf(true) }
    var mdOn by remember { mutableStateOf(true) }
    var lgOn by remember { mutableStateOf(true) }

    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 160.dp) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(20.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliSwitch(checked = smOn, onCheckedChange = { smOn = it }, size = LiuliSwitchSize.Sm)
          LiuliSwitch(checked = mdOn, onCheckedChange = { mdOn = it }, size = LiuliSwitchSize.Md)
          LiuliSwitch(checked = lgOn, onCheckedChange = { lgOn = it }, size = LiuliSwitchSize.Lg)
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(20.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliSwitch(checked = true, onCheckedChange = {}, enabled = false, label = "Disabled on")
          LiuliSwitch(checked = false, onCheckedChange = {}, enabled = false, label = "Disabled off")
        }
      }
    }
  }
}

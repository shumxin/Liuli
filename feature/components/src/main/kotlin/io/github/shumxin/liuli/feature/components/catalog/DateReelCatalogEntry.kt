package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliDateReel
import io.github.shumxin.liuli.core.designsystem.LiuliDateReelMode
import io.github.shumxin.liuli.core.designsystem.LiuliDateTime
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop

@OptIn(ExperimentalLayoutApi::class)
internal fun dateReelCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "date-reel",
  indexLabel = "20",
  verb = "SPIN",
  name = "LiuliDateReel",
  category = LiuliComponentCategory.Selection,
  summary = "3D 圆柱滚筒式日期与时间选择器：双层鼓面 + 36dp 清晰裁切视窗让文字平滑穿过中线，支持 e^(-3t) 指数摩擦滑行、过阻尼弹簧落位、年份/AM-PM 越界阻尼回弹、70ms 错峰入场与快捷预设联动。",
  aligned = true,
  keywords = "date reel spin wheel picker time calendar datetime drum minute step intro glide",
  useFor = listOf(
    "定时发送、提醒、预约等近期日期时间快速拨选，触屏操作比键盘输数字更快。",
    "配合 minuteStep（5 / 15 / 30）限制可选时间粒度的预约场景。",
  ),
  avoidFor = listOf(
    "需要按星期/月历视图查看排期的日期选择（请配合日历网格）。",
    "跨越数十年的远期生日录入（直接表单输入更快）。",
  ),
  specNotes = listOf(
    "Dual-Layer Drum" to "20°/row · R = 3.36 rows (242dp) · 4R perspective · 36dp clipped sharp lens over faint drum",
    "Flick & Settle" to "e^(-3t) friction glide landing on entry · release spring ω=17.5 ζ=1.04 · set spring ω=12.75 ζ=1.04",
    "Intro & Stagger" to "360ms staggered reveal + 120ms turn delay from 6+i rows back · 70ms stagger only on changed reels",
    "Validation" to "Cyclic Month/Day/Hour/Min · rubber-band Year & AM/PM (limit 3) · out-of-range highlights red",
  ),
  preview = {
    var picked by remember { mutableStateOf(LiuliDateTime(2026, 12, 15, 9, 0)) }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 248.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliDateReel(
        value = picked,
        onValueChange = { picked = it },
        mode = LiuliDateReelMode.DateTime,
        minuteStep = 5,
        intro = false,
      )
    }
  },
  detailContent = {
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    var picked by remember { mutableStateOf(LiuliDateTime(2026, 12, 15, 9, 0)) }
    var mode by remember { mutableStateOf(LiuliDateReelMode.DateTime) }
    var hourCycle by remember { mutableIntStateOf(12) }
    var minuteStep by remember { mutableIntStateOf(5) }
    var introRun by remember { mutableIntStateOf(0) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "${picked.formatReadable(mode, hourCycle)}  (${picked.toIsoString(mode)})",
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        key(introRun) {
          LiuliDateReel(
            value = picked,
            onValueChange = { picked = it },
            mode = mode,
            hourCycle = hourCycle,
            minuteStep = minuteStep,
            intro = true,
          )
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LiuliButton(
            text = "In an hour",
            material = LiuliButtonMaterial.Tinted,
            size = LiuliButtonSize.Sm,
            accentColor = Color(0xFFF97316),
            onClick = { picked = LiuliDateTime(2026, 12, 14, 21, 0) },
          )
          LiuliButton(
            text = "Tomorrow, 9:00",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Sm,
            onClick = { picked = LiuliDateTime(2026, 12, 15, 9, 0) },
          )
          LiuliButton(
            text = "Monday, 9:00",
            material = LiuliButtonMaterial.Tinted,
            size = LiuliButtonSize.Sm,
            accentColor = Color(0xFF9333EA),
            onClick = { picked = LiuliDateTime(2026, 12, 21, 9, 0) },
          )
          LiuliButton(
            text = "Replay Intro",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Sm,
            onClick = { introRun++ },
          )
        }
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Mode",
        options = LiuliDateReelMode.entries,
        selected = mode,
        labelOf = { it.name },
        onSelect = { mode = it },
      )
      LiuliPlaygroundOptionRow(
        label = "Clock",
        options = listOf(12, 24),
        selected = hourCycle,
        labelOf = { "${it}h" },
        onSelect = { hourCycle = it },
      )
      LiuliPlaygroundOptionRow(
        label = "Minute Step",
        options = listOf(1, 5, 15, 30),
        selected = minuteStep,
        labelOf = { "${it}m" },
        onSelect = { minuteStep = it },
      )
    }

    LiuliDetailSection(
      title = "Time-Only 24h & Min/Max Bounds",
      subtitle = "Values outside min/max highlight the clipped center lens red while keeping wheels smooth.",
    ) {
      var timeVal by remember { mutableStateOf(LiuliDateTime(2026, 12, 15, 14, 30)) }
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 248.dp) {
        LiuliDateReel(
          value = timeVal,
          onValueChange = { timeVal = it },
          mode = LiuliDateReelMode.Time,
          hourCycle = 24,
          minuteStep = 15,
          min = LiuliDateTime(2026, 12, 15, 9, 0),
          max = LiuliDateTime(2026, 12, 15, 18, 0),
          intro = false,
        )
      }
    }
  },
)

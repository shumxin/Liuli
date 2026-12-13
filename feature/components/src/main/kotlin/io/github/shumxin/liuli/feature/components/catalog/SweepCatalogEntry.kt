package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliActionButton
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliSweepDefaults
import io.github.shumxin.liuli.core.designsystem.LiuliSweepFrom
import io.github.shumxin.liuli.core.designsystem.LiuliSweepHost
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.rememberLiuliSweepState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
internal fun sweepCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "sweep",
  indexLabel = "22",
  verb = "TURN",
  name = "LiuliSweep",
  category = LiuliComponentCategory.Feedback,
  summary = "全屏光浪翻页转场引擎：异步等待期间页面向波源微倾蓄力，完成后 4 色渐变弧形波峰（或由控件中心向外扩散的光环）携尾迹微粒横扫屏幕并在其后切换页面状态。",
  aligned = true,
  keywords = "sweep turn wave transition ring palette action button payment glow",
  useFor = listOf(
    "改变整屏状态的关键节点：登录完成、支付成功、从落地页进入主应用。",
    "需要配合异步请求蓄力等待、随后一次性揭晓新界面的高仪式感动作。",
  ),
  avoidFor = listOf(
    "高频常规 Tab 或普通链接跳转（整屏光浪属于低频重磅时刻）。",
    "局部浮层或提示（请改用 LiuliDialog / LiuliPopover / LiuliToast）。",
  ),
  specNotes = listOf(
    "Directions" to "Top · Bottom · Left · Right (bowed front) · Center (radial ring)",
    "Palettes" to "Kit · Green · Ocean · Sunset · Candy · Mono (4-stop wake→crest)",
    "Curves" to "Travel 1 − (1 − k)^2.4 · Fade (1 − k)^1.2 · Gather lean 0.962×",
    "Reduced Motion" to "Bypasses wave and runs state change cleanly after work settles",
  ),
  preview = {
    val sweepState = rememberLiuliSweepState()
    val scope = rememberCoroutineScope()
    val a11y = LiuliTheme.accessibility
    var turned by remember { mutableStateOf(false) }

    LiuliSweepHost(
      state = sweepState,
      modifier = Modifier
        .fillMaxWidth()
        .height(160.dp)
        .clip(ContinuousRoundedCornerShape(LiuliSpecimenPreviewCornerRadius)),
    ) {
      LiuliSpecimenStage(
        backdropKind = LiuliStageBackdrop.Grid,
        minHeight = 160.dp,
        cornerRadius = LiuliSpecimenPreviewCornerRadius,
      ) {
        LiuliButton(
          text = if (turned) "Play it back" else "Play Sweep",
          material = LiuliButtonMaterial.Clear,
          size = LiuliButtonSize.Lg,
          onClick = {
            scope.launch {
              sweepState.sweep(
                from = LiuliSweepFrom.Center,
                palette = LiuliSweepDefaults.Ocean,
                reduceMotion = a11y.reduceMotion,
                onChange = { turned = !turned },
              )
            }
          },
        )
      }
    }
  },
  detailContent = {
    val colors = LiuliTheme.colors
    val a11y = LiuliTheme.accessibility
    val scope = rememberCoroutineScope()
    val heroSweep = rememberLiuliSweepState()

    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var from by remember { mutableStateOf(LiuliSweepFrom.Top) }
    var palette by remember { mutableStateOf(LiuliSweepDefaults.Ocean) }
    var turned by remember { mutableStateOf(false) }

    LiuliSweepHost(
      state = heroSweep,
      modifier = Modifier
        .fillMaxWidth()
        .clip(ContinuousRoundedCornerShape(26.dp)),
    ) {
      LiuliHeroStageCard(
        backdropKind = stage,
        onBackdropChange = { stage = it },
        caption = "${if (turned) "Page two" else "Page one"} · From: ${from.name} · Palette: ${palette.name}",
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Four-stop palette preview bar (deep -> vivid -> light -> pale)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.colors.forEach { stop ->
              Box(
                modifier = Modifier
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(stop)
                  .border(1.dp, colors.inkPrimary.copy(alpha = 0.20f), CircleShape),
              )
            }
          }

          LiuliButton(
            text = if (turned) "Play it back" else "Play",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            onClick = {
              scope.launch {
                heroSweep.sweep(
                  from = from,
                  palette = palette,
                  reduceMotion = a11y.reduceMotion,
                  work = { delay(220L) },
                  onChange = { turned = !turned },
                )
              }
            },
          )
        }
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "From",
        options = LiuliSweepFrom.entries,
        selected = from,
        labelOf = { if (it == LiuliSweepFrom.Center) "Button" else it.name },
        onSelect = { from = it },
      )
      LiuliPlaygroundOptionRow(
        label = "Palette",
        options = LiuliSweepDefaults.Presets,
        selected = palette,
        labelOf = { it.name },
        onSelect = { palette = it },
      )
    }

    LiuliDetailSection(
      title = "Pay Now — ActionButton + Center Ring Sweep",
      subtitle = "When async work succeeds, a green ring expands from the button and turns the order summary into Paid.",
    ) {
      val paySweep = rememberLiuliSweepState()
      var paid by remember { mutableStateOf(false) }
      var orderKey by remember { mutableIntStateOf(0) }

      LiuliSweepHost(
        state = paySweep,
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 220.dp) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            BasicText(
              text = if (paid) "Paid" else "$48.00",
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 32.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.8).sp,
                fontFeatureSettings = "tnum",
              ),
            )
            LiuliActionButton(
              text = "Pay now",
              pendingLabel = "Paying",
              successLabel = "Paid",
              resetKey = orderKey,
              material = LiuliButtonMaterial.Tinted,
              accentColor = if (paid) Color(0xFF30D158) else if (colors.isDark) Color.White else Color(0xFF171717),
              contentColor = if (paid) Color(0xFF0A0A0A) else if (colors.isDark) Color(0xFF171717) else Color.White,
              onAction = {
                delay(650L)
                scope.launch {
                  paySweep.sweep(
                    from = LiuliSweepFrom.Center,
                    palette = LiuliSweepDefaults.Green,
                    reduceMotion = a11y.reduceMotion,
                    onChange = { paid = true },
                  )
                }
              },
            )
            BasicText(
              text = if (paid) "Reset order" else "Two tickets, Friday at 20:00",
              modifier = Modifier
                .clickable(enabled = paid) {
                  paid = false
                  orderKey += 1
                }
                .padding(vertical = 4.dp),
              style = TextStyle(
                color = if (paid) colors.accentBlue else colors.inkSecondary,
                fontSize = 13.sp,
                fontWeight = if (paid) FontWeight.SemiBold else FontWeight.Normal,
              ),
            )
          }
        }
      }
    }
  },
)

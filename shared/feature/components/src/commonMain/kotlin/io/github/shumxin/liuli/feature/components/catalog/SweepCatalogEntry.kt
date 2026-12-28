package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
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
import io.github.shumxin.liuli.core.designsystem.LocalLiuliSweepState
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
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun sweepCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "sweep",
  indexLabel = "22",
  verb = "TURN",
  name = "LiuliSweep",
  category = LiuliComponentCategory.Feedback,
  summary = "全屏 Distortion Waves 液态畸变光浪转场引擎（API 33+ AGSL 实时透镜）：蓄力向波源微倾，波峰携 5 通道棱镜色散、波峰渐进模糊、OKLab 多色尾迹、7 团有机边缘流光与闪烁微粒横扫全屏。",
  aligned = true,
  keywords = "sweep turn wave distortion lens prism chromatic aberration ring palette action button payment glow",
  useFor = listOf(
    "改变整屏状态的关键节点：登录完成、支付成功、从落地页进入主应用。",
    "需要配合异步请求蓄力等待、随后以全屏畸变光浪揭晓新界面的高仪式感动作。",
  ),
  avoidFor = listOf(
    "高频常规 Tab 或普通链接跳转（全屏光浪属于低频重磅时刻）。",
    "局部浮层或提示（请改用 LiuliDialog / LiuliPopover / LiuliToast）。",
  ),
  specNotes = listOf(
    "AGSL Wave Lens" to "2-harmonic organic crest · 5-tap prism chromatic split · progressive crest blur",
    "Edge Rim & Dots" to "OKLab 7-stop palette · 7 animated rim lumps + shimmering hairline · 64/89 twinkling dots",
    "Directions" to "Top · Bottom · Left · Right (full-screen directional front) · Button (radial ring from control)",
    "Surface Tuning" to "Light mode scales colour 0.6× & blur 0.35× with near-black hairline & particles",
  ),
  preview = {
    val sweepState = rememberLiuliSweepState()
    val scope = rememberCoroutineScope()
    val a11y = LiuliTheme.accessibility
    val density = LocalDensity.current
    var turned by remember { mutableStateOf(false) }
    var btnBounds by remember { mutableStateOf(Rect.Zero) }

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
          modifier = Modifier.onGloballyPositioned { btnBounds = it.boundsInRoot() },
          onClick = {
            val (origin, originSize) = sweepState.originFromRootRect(btnBounds, density)
            scope.launch {
              sweepState.sweep(
                from = LiuliSweepFrom.Center,
                palette = LiuliSweepDefaults.Ocean,
                originFraction = origin,
                originSizeDp = originSize,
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
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val fallbackSweep = rememberLiuliSweepState()
    val screenSweep = LocalLiuliSweepState.current ?: fallbackSweep

    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var from by remember { mutableStateOf(LiuliSweepFrom.Top) }
    var palette by remember { mutableStateOf(LiuliSweepDefaults.Ocean) }
    var turned by remember { mutableStateOf(false) }
    var playBtnBounds by remember { mutableStateOf(Rect.Zero) }

    // Demo 1: Full-screen Pay Now (ActionButton + Green Center Ring Sweep, aligned with glass-sweep-basic.tsx)
    var paid by remember { mutableStateOf(false) }
    var orderKey by remember { mutableIntStateOf(0) }
    var payBtnBounds by remember { mutableStateOf(Rect.Zero) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = if (paid) "Paid · Full-screen green ring opened from Pay now button" else "Tap Pay now to run a full-screen green distortion ring from the button",
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        BasicText(
          text = if (paid) "Paid" else "$48.00",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 36.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.9).sp,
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
          modifier = Modifier
            .liuliPromoAnchor("sweep_pay_btn")
            .onGloballyPositioned { payBtnBounds = it.boundsInRoot() },
          onAction = {
            delay(550L)
            val (origin, originSize) = screenSweep.originFromRootRect(payBtnBounds, density)
            scope.launch {
              screenSweep.sweep(
                from = LiuliSweepFrom.Center,
                palette = LiuliSweepDefaults.Green,
                originFraction = origin,
                originSizeDp = originSize,
                reduceMotion = a11y.reduceMotion,
                onChange = { paid = true },
              )
            }
          },
        )
        BasicText(
          text = if (paid) "Back to the order" else "Two tickets, Friday at 20:00",
          modifier = Modifier
            .clickable(enabled = paid) {
              paid = false
              orderKey += 1
            }
            .padding(vertical = 4.dp),
          style = TextStyle(
            color = if (paid) colors.accentBlue else colors.inkSecondary,
            fontSize = 14.sp,
            fontWeight = if (paid) FontWeight.SemiBold else FontWeight.Normal,
          ),
        )
      }
    }

    // Demo 2: Full-screen Direction & Palette Options (aligned with glass-sweep-options.tsx)
    LiuliDetailSection(
      title = "Direction & Palette Options",
      subtitle = "Choose where the distortion wave enters from (Top, Bottom, Left, Right, or Button) and its 4-stop OKLab palette, then tap Play to sweep the entire screen.",
    ) {
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 200.dp) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.colors.forEach { stop ->
              Box(
                modifier = Modifier
                  .size(24.dp)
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
            modifier = Modifier
              .liuliPromoAnchor("sweep_play_btn")
              .onGloballyPositioned { playBtnBounds = it.boundsInRoot() },
            onClick = {
              val (origin, originSize) = screenSweep.originFromRootRect(playBtnBounds, density)
              scope.launch {
                screenSweep.sweep(
                  from = from,
                  palette = palette,
                  originFraction = origin,
                  originSizeDp = originSize,
                  reduceMotion = a11y.reduceMotion,
                  work = { delay(220L) },
                  onChange = { turned = !turned },
                )
              }
            },
          )

          BasicText(
            text = "${if (turned) "Page two" else "Page one"} · From: ${if (from == LiuliSweepFrom.Center) "Button" else from.name} · ${palette.name}",
            style = TextStyle(
              color = colors.inkSecondary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            ),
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
  },
)

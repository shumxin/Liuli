package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import io.github.shumxin.liuli.core.designsystem.LiuliSlideSize
import io.github.shumxin.liuli.core.designsystem.LiuliSlideToConfirm
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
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
import kotlinx.coroutines.delay

internal fun slideToConfirmCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "slide-to-confirm",
  indexLabel = "05",
  verb = "DRAG",
  name = "LiuliSlideToConfirm",
  category = LiuliComponentCategory.Actions,
  summary = "防误触滑动确认轨道：拖拽时磨砂滑块转为澄澈放大镜折射掠过微光提示与弹性填充，到达终点立即收束为进度环并在成功后形变为对勾。",
  aligned = true,
  keywords = "slide confirm drag unlock pay send alarm swipe shimmer",
  useFor = listOf(
    "需防误触的高频确认操作：转账、支付、解锁、关闭闹钟、开启行程。",
    "移动端优先界面，用明确的水平滑动手势替代阻断式二次确认弹窗。",
  ),
  avoidFor = listOf(
    "可轻松撤销的常规操作（请用 LiuliButton）。",
    "单次点击即可发起的异步动作（请用 LiuliActionButton）。",
    "必须让用户先阅读严重后果说明的操作（请用 LiuliDialog）。",
  ),
  specNotes = listOf(
    "Track Heights" to "Sm 40 · Md 48 · Lg 56 · Xl 96 dp",
    "Thumb Lens" to "+12% swell · +20% speed stretch",
    "Confirm Rule" to "≥ 90% or flick ≥ 0.6 px/ms past 50%",
    "Mark Morph" to "3-pt chevron → check (ω=20)",
  ),
  preview = {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliSlideToConfirm(
        text = "Slide to send $240",
        pendingLabel = "Sending",
        successLabel = "Sent",
        size = LiuliSlideSize.Md,
        resetAfterMillis = 2200L,
        onConfirm = { delay(950L) },
        modifier = Modifier.width(268.dp),
      )
    }
  },
  detailContent = { ctx ->
    SlideToConfirmDetailShowcase(ctx)
  },
)

@Composable
private fun SlideToConfirmDetailShowcase(ctx: LiuliDetailContext) {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var playgroundSize by remember { mutableStateOf(LiuliSlideSize.Md) }
  var swatchIdx by remember { mutableIntStateOf(0) }
  var showFill by remember { mutableStateOf(true) }
  var shimmerOn by remember { mutableStateOf(true) }
  var autoReset by remember { mutableStateOf(true) }
  var simulateError by remember { mutableStateOf(false) }

  val fillSwatches = remember(colors.isDark) {
    listOf(
      "Blue" to Color(0xFF3291FF),
      "Emerald" to Color(0xFF059669),
      "Rose" to Color(0xFFE11D48),
      "Obsidian" to (if (colors.isDark) Color.White else Color(0xFF171717)),
      "Amber" to Color(0xFFF59E0B),
    )
  }

  // 1. Hero Stage: Iconic Alarm Clock ("Time to wake up" + Snooze + bare Xl "Slide to stop")
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Bare track (showFill = false) bends the shimmering instruction alone",
  ) {
    Column(
      modifier = Modifier.width(264.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
          text = "⏰  Time to wake up",
          style = TextStyle(color = colors.inkSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        )
        BasicText(
          text = "07:30",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 56.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-1.5).sp,
            fontFeatureSettings = "tnum",
          ),
        )
      }

      // Plain Snooze button (no glass, matching reference height & orange tone)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(84.dp)
          .clip(ContinuousRoundedCornerShape.Capsule)
          .background(Color(0xFFFF6900))
          .clickable { ctx.onShowToast("Snoozed for 9 minutes", LiuliToastKind.Info) },
        contentAlignment = Alignment.Center,
      ) {
        BasicText(
          text = "Snooze",
          style = TextStyle(color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
        )
      }

      LiuliSlideToConfirm(
        text = "Slide to stop",
        successLabel = "Stopped",
        size = LiuliSlideSize.Xl,
        showFill = false,
        fillColor = if (colors.isDark) Color.White else Color(0xFF171717),
        resetAfterMillis = 3600L,
        icon = { tint ->
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(ContinuousRoundedCornerShape(6.dp))
              .background(tint),
          )
        },
        onConfirm = { ctx.onShowToast("Alarm stopped", LiuliToastKind.Success) },
      )
    }
  }

  // 2. Interactive Playground + Live Preview Track
  LiuliPlaygroundCard {
    LiuliSlideToConfirm(
      text = "Slide to confirm",
      pendingLabel = "Processing",
      successLabel = "Confirmed",
      errorLabel = "Failed — slide to retry",
      size = playgroundSize,
      fillColor = fillSwatches[swatchIdx].second,
      showFill = showFill,
      shimmer = shimmerOn,
      resetAfterMillis = if (autoReset) 2400L else 0L,
      onConfirm = {
        delay(1000L)
        if (simulateError) error("Network unreachable")
      },
      onConfirmError = {
        ctx.onShowToast("Slide rejected: ${it.message}", LiuliToastKind.Error)
      },
    )

    LiuliPlaygroundOptionRow(
      label = "Size",
      options = LiuliSlideSize.entries,
      selected = playgroundSize,
      labelOf = { "${it.name} (${it.trackHeight.value.toInt()}dp)" },
      onSelect = { playgroundSize = it },
    )

    LiuliColorSwatchRow(
      label = "Fill & Success Colour",
      swatches = fillSwatches,
      selectedIndex = swatchIdx,
      onSelect = { swatchIdx = it },
    )

    LiuliPlaygroundSwitchRow(
      label = "Trailing Colour Fill",
      checked = showFill,
      onCheckedChange = { showFill = it },
    )

    LiuliPlaygroundSwitchRow(
      label = "Instruction Shimmer",
      checked = shimmerOn,
      onCheckedChange = { shimmerOn = it },
    )

    LiuliPlaygroundSwitchRow(
      label = "Auto Reset After Success (2.4s)",
      checked = autoReset,
      onCheckedChange = { autoReset = it },
    )

    LiuliPlaygroundSwitchRow(
      label = "Simulate Failure (Spring Back)",
      checked = simulateError,
      onCheckedChange = { simulateError = it },
    )
  }

  // 3. Chunky XL Async Send
  LiuliDetailSection(
    title = "A Fill, and an Action That Takes a Moment",
    subtitle = "Short and chunky Xl (96dp) track with 1.4s async pending ring and automatic reset.",
  ) {
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 164.dp) {
      LiuliSlideToConfirm(
        text = "Send",
        pendingLabel = "Sending",
        successLabel = "Sent",
        size = LiuliSlideSize.Xl,
        resetAfterMillis = 2600L,
        onConfirm = { delay(1400L) },
        modifier = Modifier.width(248.dp),
      )
    }
  }

  // 4. Async Payment & Error Recovery
  LiuliDetailSection(
    title = "Payment & Failure Recovery",
    subtitle = "Top: emerald payment confirmation. Bottom: rejected suspend action reopens track with errorLabel.",
  ) {
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Plain, minHeight = 180.dp) {
      Column(
        modifier = Modifier.width(280.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        LiuliSlideToConfirm(
          text = "Slide to pay $240",
          pendingLabel = "Paying",
          successLabel = "Paid",
          size = LiuliSlideSize.Md,
          fillColor = Color(0xFF059669),
          resetAfterMillis = 2400L,
          onConfirm = { delay(1100L) },
        )
        LiuliSlideToConfirm(
          text = "Slide to send (fails)",
          pendingLabel = "Sending",
          errorLabel = "Not sent, slide to retry",
          size = LiuliSlideSize.Md,
          fillColor = Color(0xFFE11D48),
          onConfirm = {
            delay(900L)
            error("Offline")
          },
          onConfirmError = {
            ctx.onShowToast("Offline — slide again to retry", LiuliToastKind.Error)
          },
        )
      }
    }
  }
}

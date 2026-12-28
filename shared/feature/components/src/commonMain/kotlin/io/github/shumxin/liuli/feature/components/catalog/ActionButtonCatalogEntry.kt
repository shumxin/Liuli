package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliActionButton
import io.github.shumxin.liuli.core.designsystem.LiuliActionButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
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
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor
import kotlinx.coroutines.delay

internal fun actionButtonCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "action-button",
  indexLabel = "02",
  verb = "MERGE",
  name = "LiuliActionButton",
  category = LiuliComponentCategory.Actions,
  summary = "异步提交专用液滴融合按钮：静止时右侧图标独立悬浮，按下拉出粘滞液桥融合成单药丸并展示进度与完成对勾。",
  aligned = true,
  keywords = "action button async merge droplet gooey deploy pending success error reset",
  useFor = listOf(
    "单个需要等待结果的异步提交动作：Deploy、Publish、Add to cart、Subscribe。",
    "完成后结果状态直接留在按钮上（如 Deployed ✓）的场景。",
  ),
  avoidFor = listOf(
    "普通页面跳转或即时切换动作（请用 LiuliButton 或 LiuliSegmentedControl）。",
    "同一屏幕堆叠多个液滴按钮——每屏最多保留一个核心主提交动作。",
  ),
  specNotes = listOf(
    "Size Scale" to "Sm 32 · Md 40 · Lg 48 dp",
    "Droplet Gap" to "0.25 × height (detached)",
    "Gooey Bridge" to "0.34 × height smooth-min",
    "Check Draw" to "120 ms delay + 420 ms stroke",
  ),
  preview = {
    ActionButtonIndexPreview()
  },
  detailContent = { ctx ->
    ActionButtonDetailContent(ctx)
  },
)

@Composable
private fun ActionButtonIndexPreview() {
  LiuliSpecimenStage(
    backdropKind = LiuliStageBackdrop.Plain,
    minHeight = 148.dp,
    cornerRadius = LiuliSpecimenPreviewCornerRadius,
    contentPadding = PaddingValues(16.dp),
  ) {
    LiuliActionButton(
      text = "Deploy",
      pendingLabel = "Deploying",
      successLabel = "Deployed",
      resetAfterMillis = 1800L,
      material = LiuliButtonMaterial.Tinted,
      size = LiuliActionButtonSize.Lg,
      accentColor = Color(0xFF0A6CFF),
      onAction = { delay(1100L) },
    )
  }
}

@Composable
private fun ActionButtonDetailContent(
  ctx: LiuliDetailContext,
) {
  val colors = LiuliTheme.colors

  var stageBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
  var material by remember { mutableStateOf(LiuliButtonMaterial.Tinted) }
  var size by remember { mutableStateOf(LiuliActionButtonSize.Lg) }
  var autoReset by remember { mutableStateOf(false) }
  var simulateError by remember { mutableStateOf(false) }
  var resetRun by remember { mutableIntStateOf(0) }

  // 1. Hero Stage + Reset Key
  LiuliHeroStageCard(
    backdropKind = stageBackdrop,
    onBackdropChange = { stageBackdrop = it },
  ) {
    val isAurora = stageBackdrop == LiuliStageBackdrop.Aurora
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      LiuliActionButton(
        text = "Deploy to production",
        modifier = Modifier.liuliPromoAnchor("action_button_hero"),
        pendingLabel = "Deploying",
        successLabel = "Deployed",
        errorLabel = "Failed, retry",
        resetKey = resetRun,
        resetAfterMillis = if (autoReset) 2200L else 0L,
        material = material,
        size = size,
        tint = if (isAurora) 0.25f else 0.55f,
        accentColor = Color(0xFF0A6CFF),
        contentColor = if (material == LiuliButtonMaterial.Clear && isAurora) Color.White else Color.Unspecified,
        onAction = {
          delay(1200L)
          if (simulateError) error("Network timeout")
        },
        onActionError = {
          ctx.onShowToast("Action rejected — droplet split back", LiuliToastKind.Error)
        },
      )

      BasicText(
        text = "↺ Start over",
        style = TextStyle(
          color = if (isAurora) Color.White.copy(alpha = 0.78f) else colors.inkSecondary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
        ),
        modifier = Modifier
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { resetRun += 1 },
          )
          .padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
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
      options = LiuliActionButtonSize.entries,
      selected = size,
      labelOf = { "${it.name} (${it.height.value.toInt()}dp)" },
      onSelect = { size = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Auto Reset After Success (2.2s)",
      checked = autoReset,
      onCheckedChange = { autoReset = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Simulate Failure (Split Back)",
      checked = simulateError,
      onCheckedChange = { simulateError = it },
    )
  }

  // 3. Variants & States Gallery
  LiuliDetailSection(
    title = "Auto Reset & Error Recovery",
    subtitle = "Top: custom plus icon + resetAfterMillis splits off after 2.4s. Bottom: rejected suspend action splits back immediately.",
  ) {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 160.dp,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        LiuliActionButton(
          text = "Add to cart",
          pendingLabel = "Adding",
          successLabel = "Added",
          resetAfterMillis = 2400L,
          material = LiuliButtonMaterial.Tinted,
          size = LiuliActionButtonSize.Lg,
          accentColor = Color(0xFF2563EB),
          icon = { tintCol ->
            Canvas(modifier = Modifier.fillMaxSize()) {
              val s = this.size.minDimension / 24f
              val strokePx = 2.2f * s
              val cx = this.size.width * 0.5f
              val cy = this.size.height * 0.5f
              val arm = 7f * s
              drawLine(
                color = tintCol,
                start = Offset(cx - arm, cy),
                end = Offset(cx + arm, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
              )
              drawLine(
                color = tintCol,
                start = Offset(cx, cy - arm),
                end = Offset(cx, cy + arm),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
              )
            }
          },
          onAction = { delay(900L) },
        )

        LiuliActionButton(
          text = "Send (fails)",
          pendingLabel = "Sending",
          errorLabel = "Not sent, retry",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliActionButtonSize.Lg,
          accentColor = Color(0xFFE11D48),
          onAction = {
            delay(900L)
            error("Offline")
          },
          onActionError = {
            ctx.onShowToast("Offline: droplet split back", LiuliToastKind.Warning)
          },
        )
      }
    }
  }

  LiuliDetailSection(
    title = "Clear Glass Droplet & Sizes",
    subtitle = "Both pill body and floating circular droplet refract the underlying grid seamlessly across the merge bridge.",
  ) {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Grid,
      minHeight = 172.dp,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        LiuliActionButton(
          text = "Publish (Sm)",
          pendingLabel = "Publishing",
          successLabel = "Published",
          resetAfterMillis = 2000L,
          material = LiuliButtonMaterial.Clear,
          size = LiuliActionButtonSize.Sm,
          tint = 0.25f,
          onAction = { delay(900L) },
        )
        LiuliActionButton(
          text = "Publish (Md)",
          pendingLabel = "Publishing",
          successLabel = "Published",
          resetAfterMillis = 2000L,
          material = LiuliButtonMaterial.Clear,
          size = LiuliActionButtonSize.Md,
          tint = 0.20f,
          onAction = { delay(900L) },
        )
      }
    }
  }
}

package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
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
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliInput
import io.github.shumxin.liuli.core.designsystem.LiuliInputError
import io.github.shumxin.liuli.core.designsystem.LiuliInputSize
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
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

internal fun inputCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "input",
  indexLabel = "16",
  verb = "TYPE",
  name = "LiuliInput",
  category = LiuliComponentCategory.Selection,
  summary = "自带末端液滴清除钮的液态玻璃输入框：输入文本后胶囊末端分芽出圆形 × 清除液滴，清空时无缝融回；支持前后缀装饰、200ms 校验抖动与自动隐去的浮动错误胶囊。",
  aligned = true,
  keywords = "input type textfield email validation shake error clearable droplet prefix suffix",
  useFor = listOf(
    "表单短文本输入（姓名、邮箱、网址、验证码）及带固定前后缀（https://、.com）的字段。",
    "需要即时清空反馈与轻量表单校验动效的录入场景。",
  ),
  avoidFor = listOf(
    "多数据源检索与结果下拉（请使用 LiuliSearch）；固定枚举单选（请使用 LiuliSelect）。",
    "大段多行富文本编辑。",
  ),
  specNotes = listOf(
    "Sizes" to "Sm 32 · Md 40 · Lg 48 dp (capsule)",
    "Clear Droplet" to "Pinches off at 0.25× height gap while non-empty",
    "Shake" to "±3dp horizontal 5-step shake in 200 ms",
    "Error Pill" to "Rises in from below · auto-hides after 2000 ms",
  ),
  preview = {
    var text by remember { mutableStateOf("hollis@example.com") }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliInput(
        value = text,
        onValueChange = { text = it },
        placeholder = "you@example.com",
        size = LiuliInputSize.Lg,
        startText = "✉",
        modifier = Modifier.fillMaxWidth(),
      )
    }
  },
  detailContent = { ctx ->
    val colors = LiuliTheme.colors
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var email by remember { mutableStateOf("") }
    var subscribed by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var shakeTick by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(LiuliInputSize.Lg) }
    var clearable by remember { mutableStateOf(true) }
    var enabled by remember { mutableStateOf(true) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = if (subscribed) "Subscribed $email" else "Tap Subscribe while empty or invalid to trigger shake & error pill",
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize(tween(240)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          BasicText(
            text = "Email",
            modifier = Modifier.padding(horizontal = 14.dp),
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            ),
          )
          Box(modifier = Modifier.fillMaxWidth()) {
            LiuliInput(
              value = email,
              onValueChange = {
                email = it
                subscribed = false
                if (errorMsg != null) errorMsg = null
              },
              placeholder = "you@example.com",
              size = size,
              startText = "✉",
              clearable = clearable,
              enabled = enabled,
              isError = errorMsg != null,
              shakeKey = shakeTick,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            LiuliInputError(
              message = errorMsg,
              triggerKey = shakeTick,
            )
          }
        }

        LiuliButton(
          text = if (subscribed) "Subscribed" else "Subscribe",
          material = LiuliButtonMaterial.Tinted,
          size = LiuliButtonSize.Lg,
          accentColor = Color(0xFF007AFF),
          onClick = {
            val trimmed = email.trim()
            when {
              trimmed.isEmpty() -> {
                errorMsg = "Enter your email address."
                shakeTick += 1
              }
              !trimmed.contains("@") || !trimmed.contains(".") -> {
                errorMsg = "Enter a valid email address."
                shakeTick += 1
              }
              else -> {
                errorMsg = null
                subscribed = true
                ctx.onShowToast("Subscribed: $trimmed", LiuliToastKind.Success)
              }
            }
          },
        )
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Size",
        options = LiuliInputSize.entries,
        selected = size,
        labelOf = { "${it.name} (${it.height.value.toInt()}dp)" },
        onSelect = { size = it },
      )
      LiuliPlaygroundSwitchRow(
        label = "Clearable droplet",
        checked = clearable,
        onCheckedChange = { clearable = it },
      )
      LiuliPlaygroundSwitchRow(
        label = "Enabled",
        checked = enabled,
        onCheckedChange = { enabled = it },
      )
    }

    LiuliDetailSection(
      title = "Prefix, Suffix & Pinching Clear Droplet",
      subtitle = "Fixed adornments stay inside the glass beside the text; non-empty fields pinch off a clear droplet.",
    ) {
      var domain by remember { mutableStateOf("liuli") }
      var amount by remember { mutableStateOf("42.00") }
      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 168.dp) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          LiuliInput(
            value = domain,
            onValueChange = { domain = it },
            placeholder = "example",
            size = LiuliInputSize.Md,
            startText = "https://",
            endText = ".dev",
            modifier = Modifier.fillMaxWidth(),
          )
          LiuliInput(
            value = amount,
            onValueChange = { amount = it },
            placeholder = "0.00",
            size = LiuliInputSize.Sm,
            startText = "$",
            endText = "USD",
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  },
)

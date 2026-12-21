package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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

private val InputSlotEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

@Composable
private fun InputMailIcon(tint: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val sw = size.minDimension * 0.105f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.10f, h * 0.20f),
      size = Size(w * 0.80f, h * 0.60f),
      cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
      style = stroke,
    )
    val flap = Path().apply {
      moveTo(w * 0.14f, h * 0.28f)
      lineTo(w * 0.50f, h * 0.54f)
      lineTo(w * 0.86f, h * 0.28f)
    }
    drawPath(path = flap, color = tint, style = stroke)
  }
}

internal fun inputCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "input",
  indexLabel = "16",
  verb = "TYPE",
  name = "LiuliInput",
  category = LiuliComponentCategory.Selection,
  summary = "与 Search 同源通透玻璃的液态输入框：输入文本后胶囊末端经 sminPoly 液桥分芽出圆形 × 清除液滴，清空时平滑融回；支持前后缀装饰、200ms 校验抖动与光学虚化浮现的错误胶囊。",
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
    "Shared Optics" to "3.5dp frost · 2× sat · 0.25× inner/refl · Card flush shadow",
    "Clear Droplet" to "dropletOut (5/0.72) · dropletIn (13/0.70) · 4×dip anti-bulge",
    "Cross & Shake" to "6→0dp blur focus · ±2dp 5-step easeIn shake in 200 ms",
    "Error Pill" to "4→0→12dp blur dissolve · spring(0.80, 685) · 2000 ms auto-hide",
  ),
  preview = {
    var text by remember { mutableStateOf("hollis@example.com") }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliInput(
        value = text,
        onValueChange = { text = it },
        placeholder = "you@example.com",
        size = LiuliInputSize.Lg,
        startContent = { tint -> InputMailIcon(tint) },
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
    var errorShown by remember { mutableStateOf(false) }
    var shakeTick by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(LiuliInputSize.Lg) }
    var clearable by remember { mutableStateOf(true) }
    var enabled by remember { mutableStateOf(true) }

    val buttonOffsetY by animateDpAsState(
      targetValue = if (errorShown) 34.dp else 0.dp,
      animationSpec = tween(durationMillis = 250, easing = InputSlotEase),
      label = "inputErrorButtonRoom",
    )

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = if (subscribed) "Subscribed $email" else "Tap Subscribe while empty or invalid to trigger shake & error pill",
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
              startContent = { tint -> InputMailIcon(tint) },
              clearable = clearable,
              enabled = enabled,
              isError = errorMsg != null,
              shakeKey = shakeTick,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.TopCenter,
        ) {
          LiuliInputError(
            message = errorMsg,
            triggerKey = shakeTick,
            onShownChange = { errorShown = it },
          )
          Box(modifier = Modifier.padding(top = buttonOffsetY)) {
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

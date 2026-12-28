package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.shumxin.liuli.core.designsystem.LiuliIconPosition
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LiuliToastSide
import io.github.shumxin.liuli.core.designsystem.LiuliToaster
import io.github.shumxin.liuli.core.designsystem.rememberLiuliToastHostState
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ToastSender(
  val name: String,
  val body: String,
  val initials: String,
  val color: Color,
)

@OptIn(ExperimentalLayoutApi::class)
internal fun toastCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "toast",
  indexLabel = "19",
  verb = "ARRIVE",
  name = "LiuliToast",
  category = LiuliComponentCategory.Feedback,
  summary = "可堆叠、可展开的通知中心式液态玻璃轻提示：默认无图标纯粹呈现，支持五种单色矢量语义图标、异步 Promise 就地演化、自定义头像插槽、角落关闭按钮与丝滑展开收起。",
  aligned = true,
  keywords = "toast toaster arrive notification stack pile expand promise loading undo swipe custom avatar",
  useFor = listOf(
    "无需阻断页面的结果反馈（已保存、已发送、已归档附带 Undo 撤回胶囊）。",
    "异步耗时任务（上传、同步）以 Loading 提示进场后就地演变为成功或失败重试。",
    "带发送者头像与快捷回复按钮的即时消息通知卡片。",
  ),
  avoidFor = listOf(
    "必须由用户显式决定的高风险操作确认（请使用 LiuliDialog alert 模式）。",
    "表单单字段校验错误（请使用紧贴字段的 LiuliInputError）。",
  ),
  specNotes = listOf(
    "Pile Stack" to "Newest in front · 10dp peek · -5% scale · behind content hidden until expanded",
    "Expand Header" to "Tap pile to glide open (450ms) · Show less ↔ ^ & × ↔ Clear morphing pills (320ms)",
    "Type Icons" to "Monochrome 20dp strokes (0.35 ring + animated ✓ / i / △ / × / spin) · plain default has none",
    "Optics & Leave" to "22dp radius · 60% tint · 10.25dp blur · -6dp corner × · 150ms blur+fade+1.03x exit",
  ),
  preview = {
    val localToast = rememberLiuliToastHostState()
    LaunchedEffect(Unit) {
      if (localToast.toasts.isEmpty()) {
        localToast.show(
          message = "Event created",
          description = "Friday, June 12 at 10:00",
          kind = LiuliToastKind.Default,
          actionLabel = "Undo",
          onAction = {},
          durationMillis = 0L,
          dismissible = false,
        )
      }
    }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 156.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliToaster(hostState = localToast)
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    val heroToaster = rememberLiuliToastHostState()
    var newsIndex by remember { mutableIntStateOf(2) }
    val newsItems = remember {
      listOf(
        Triple("Event created", "Friday, June 12 at 10:00", "Undo"),
        Triple("Message sent", "To the whole design team", "Undo"),
        Triple("Hollis joined the board", "They can edit the launch plan", "Open"),
        Triple("Invoice sent", "Inès Moreau · $240.00", "View"),
      )
    }

    LaunchedEffect(Unit) {
      if (heroToaster.toasts.isEmpty()) {
        heroToaster.show(
          message = "Message sent",
          description = "To the whole design team",
          kind = LiuliToastKind.Default,
          actionLabel = "Undo",
          onAction = { ctx.onShowToast("Message recalled", LiuliToastKind.Info) },
          durationMillis = 0L,
        )
        heroToaster.show(
          message = "Event created",
          description = "Friday, June 12 at 10:00",
          kind = LiuliToastKind.Default,
          actionLabel = "Undo",
          onAction = { ctx.onShowToast("Event undone", LiuliToastKind.Info) },
          durationMillis = 0L,
        )
      }
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "${heroToaster.toasts.size} active · Tap pile to glide open, tap × twice to Clear, or swipe away",
    ) {
      val colors = LiuliTheme.colors
      val iconColor = if (colors.isDark) Color.White else Color(0xFF171717)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        LiuliToaster(
          modifier = Modifier.liuliPromoAnchor("toast_pile"),
          hostState = heroToaster,
          title = "Notifications",
          side = LiuliToastSide.Top,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiuliButton(
            text = "Notify",
            modifier = Modifier.liuliPromoAnchor("toast_notify_btn"),
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            iconPosition = LiuliIconPosition.Start,
            icon = {
              Canvas(modifier = Modifier.size(16.dp)) {
                val s = size.minDimension / 24f
                val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val bell = Path().apply {
                  moveTo(6f * s, 10f * s)
                  cubicTo(6f * s, 6.2f * s, 8.7f * s, 3.5f * s, 12f * s, 3.5f * s)
                  cubicTo(15.3f * s, 3.5f * s, 18f * s, 6.2f * s, 18f * s, 10f * s)
                  lineTo(18f * s, 14.5f * s)
                  lineTo(20f * s, 17f * s)
                  lineTo(4f * s, 17f * s)
                  lineTo(6f * s, 14.5f * s)
                  close()
                }
                drawPath(bell, color = iconColor, style = stroke)
                drawArc(
                  color = iconColor,
                  startAngle = 15f,
                  sweepAngle = 150f,
                  useCenter = false,
                  topLeft = Offset(9.2f * s, 17.5f * s),
                  size = Size(5.6f * s, 3.6f * s),
                  style = stroke,
                )
              }
            },
            onClick = {
              val (title, desc, action) = newsItems[newsIndex++ % newsItems.size]
              heroToaster.show(
                message = title,
                description = desc,
                kind = LiuliToastKind.Default,
                actionLabel = action,
                onAction = { ctx.onShowToast("$action tapped", LiuliToastKind.Default) },
                durationMillis = 0L,
              )
            },
          )
          LiuliButton(
            text = "Global Toast",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            onClick = {
              ctx.onShowToast("Arrived in app-level LiuliToaster", LiuliToastKind.Success)
            },
          )
        }
      }
    }

    LiuliDetailSection(
      title = "Types & Async Promise",
      subtitle = "Monochrome 20dp stroke icons (Success, Info, Warning, Error) and a 1.5s Promise toast that alternates between Success and Error + Retry on a bottom stack.",
    ) {
      val typesToaster = rememberLiuliToastHostState()
      val scope = rememberCoroutineScope()
      var uploadCount by remember { mutableIntStateOf(0) }

      LaunchedEffect(Unit) {
        if (typesToaster.toasts.isEmpty()) {
          typesToaster.show(
            message = "Changes not saved",
            description = "You are offline. Reconnect, then try again.",
            kind = LiuliToastKind.Error,
            durationMillis = 0L,
          )
          typesToaster.show(
            message = "Changes saved",
            kind = LiuliToastKind.Success,
            durationMillis = 0L,
          )
        }
      }

      fun runUpload() {
        scope.launch {
          val attempt = ++uploadCount
          typesToaster.promise(
            loadingMessage = "Uploading photos…",
            onSuccess = { "Photos uploaded" to "12 photos added to Summer trip" },
            onError = { Triple("Upload failed", "Check your connection and try again.", "Retry" to { runUpload() }) },
          ) {
            delay(1500L)
            if (attempt % 2 == 0) error("Network timeout")
          }
        }
      }

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 220.dp) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LiuliButton(
              text = "Success",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.success("Changes saved", durationMillis = 0L) },
            )
            LiuliButton(
              text = "Info",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.info("A new version is ready", "Reload the page to use it.", durationMillis = 0L) },
            )
            LiuliButton(
              text = "Warning",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.warning("Storage is almost full", durationMillis = 0L) },
            )
            LiuliButton(
              text = "Error",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.error("Changes not saved", "You are offline. Reconnect, then try again.", durationMillis = 0L) },
            )
            LiuliButton(
              text = "Promise",
              material = LiuliButtonMaterial.Tinted,
              size = LiuliButtonSize.Sm,
              onClick = { runUpload() },
            )
          }
          LiuliToaster(
            hostState = typesToaster,
            side = LiuliToastSide.Bottom,
          )
        }
      }
    }

    LiuliDetailSection(
      title = "Custom Avatar Toast",
      subtitle = "Supply a custom icon slot for sender avatar discs while keeping glass optics, corner ×, pile expansion, and swipe-to-dismiss.",
    ) {
      val colors = LiuliTheme.colors
      val iconColor = if (colors.isDark) Color.White else Color(0xFF171717)
      val customToaster = rememberLiuliToastHostState()
      var msgIndex by remember { mutableIntStateOf(2) }
      var repliedTo by remember { mutableStateOf<String?>(null) }

      val senders = remember {
        listOf(
          ToastSender("Hollis Grant", "Can you review the draft before noon?", "HG", Color(0xFF2563EB)),
          ToastSender("Inès Moreau", "The invoice went out this morning.", "IM", Color(0xFFDB2777)),
          ToastSender("Tomás Rey", "Lunch at one? The usual place.", "TR", Color(0xFF059669)),
        )
      }

      LaunchedEffect(Unit) {
        if (customToaster.toasts.isEmpty()) {
          val first = senders[0]
          val second = senders[1]
          customToaster.show(
            message = first.name,
            description = first.body,
            kind = LiuliToastKind.Default,
            actionLabel = "Reply",
            onAction = { repliedTo = first.name },
            durationMillis = 0L,
            data = first,
          )
          customToaster.show(
            message = second.name,
            description = second.body,
            kind = LiuliToastKind.Default,
            actionLabel = "Reply",
            onAction = { repliedTo = second.name },
            durationMillis = 0L,
            data = second,
          )
        }
      }

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 230.dp) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          LiuliButton(
            text = "New message",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            iconPosition = LiuliIconPosition.Start,
            icon = {
              Canvas(modifier = Modifier.size(16.dp)) {
                val s = size.minDimension / 24f
                val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawRoundRect(
                  color = iconColor,
                  topLeft = Offset(3f * s, 5f * s),
                  size = Size(18f * s, 14f * s),
                  cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
                  style = stroke,
                )
                val flap = Path().apply {
                  moveTo(4f * s, 7f * s)
                  lineTo(12f * s, 13f * s)
                  lineTo(20f * s, 7f * s)
                }
                drawPath(flap, color = iconColor, style = stroke)
              }
            },
            onClick = {
              val sender = senders[msgIndex++ % senders.size]
              customToaster.show(
                message = sender.name,
                description = sender.body,
                kind = LiuliToastKind.Default,
                actionLabel = "Reply",
                onAction = { repliedTo = sender.name },
                durationMillis = 0L,
                data = sender,
              )
            },
          )

          if (repliedTo != null) {
            BasicText(
              text = "Replying to $repliedTo",
              style = TextStyle(
                color = colors.inkSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
              ),
            )
          }

          LiuliToaster(
            hostState = customToaster,
            side = LiuliToastSide.Bottom,
            icon = { item ->
              val sender = item.data as? ToastSender
              if (sender != null) {
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(sender.color),
                  contentAlignment = Alignment.Center,
                ) {
                  BasicText(
                    text = sender.initials,
                    style = TextStyle(
                      color = Color.White,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  )
                }
              }
            },
          )
        }
      }
    }
  },
)

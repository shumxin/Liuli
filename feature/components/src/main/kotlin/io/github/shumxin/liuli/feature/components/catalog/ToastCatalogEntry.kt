package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LiuliToaster
import io.github.shumxin.liuli.core.designsystem.rememberLiuliToastHostState
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
internal fun toastCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "toast",
  indexLabel = "19",
  verb = "ARRIVE",
  name = "LiuliToast",
  category = LiuliComponentCategory.Feedback,
  summary = "可堆叠、可展开的通知中心式液态玻璃轻提示：支持五种语义状态（Info / Success / Warning / Error / Loading）、异步 Promise 就地演化、点击堆叠展开与滑动关闭。",
  aligned = true,
  keywords = "toast toaster arrive notification stack pile expand promise loading undo swipe",
  useFor = listOf(
    "无需阻断页面的结果反馈（已保存、已发送、已归档附带 Undo 撤回胶囊）。",
    "异步耗时任务（上传、同步）以 Loading 提示进场后就地演变为成功或失败重试。",
  ),
  avoidFor = listOf(
    "必须由用户显式决定的高风险操作确认（请使用 LiuliDialog alert 模式）。",
    "表单单字段校验错误（请使用紧贴字段的 LiuliInputError）。",
  ),
  specNotes = listOf(
    "Pile Stack" to "Newest in front · 10dp peek · -5% scale per card behind",
    "Expand Header" to "Tap pile to expand into list with Show less & Clear buttons",
    "Promise Flow" to "Loading spinner → morphs in-place into Success or Error + Retry",
    "Glass Card" to "22dp radius · 60% frosted tint · 10.25dp blur · swipe dismiss",
  ),
  preview = {
    val localToast = rememberLiuliToastHostState()
    LaunchedEffect(Unit) {
      if (localToast.toasts.isEmpty()) {
        localToast.show(
          message = "Event created",
          description = "Friday, June 12 at 10:00",
          kind = LiuliToastKind.Success,
          actionLabel = "Undo",
          onAction = {},
          durationMillis = 0L,
          dismissible = false,
        )
      }
    }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliToaster(hostState = localToast)
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    val heroToaster = rememberLiuliToastHostState()
    var newsIndex by remember { mutableIntStateOf(0) }
    val newsItems = remember {
      listOf(
        Triple("Event created", "Friday, June 12 at 10:00", "Undo"),
        Triple("Message sent", "To the whole design team", "Undo"),
        Triple("Hollis joined the board", "They can edit the launch plan", "Open"),
        Triple("Invoice sent", "Ines Moreau · $240.00", "View"),
      )
    }

    LaunchedEffect(Unit) {
      if (heroToaster.toasts.isEmpty()) {
        heroToaster.show(
          message = "Message sent",
          description = "To the whole design team",
          kind = LiuliToastKind.Info,
          actionLabel = "Undo",
          onAction = { ctx.onShowToast("Message recalled", LiuliToastKind.Warning) },
          durationMillis = 0L,
        )
        heroToaster.show(
          message = "Event created",
          description = "Friday, June 12 at 10:00",
          kind = LiuliToastKind.Success,
          actionLabel = "Undo",
          onAction = { ctx.onShowToast("Event undone", LiuliToastKind.Info) },
          durationMillis = 0L,
        )
      }
    }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "${heroToaster.toasts.size} active · Tap pile to expand, swipe top card to dismiss",
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        LiuliToaster(
          hostState = heroToaster,
          title = "Notifications",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiuliButton(
            text = "Notify",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            onClick = {
              val (title, desc, action) = newsItems[newsIndex++ % newsItems.size]
              heroToaster.show(
                message = title,
                description = desc,
                kind = if (newsIndex % 2 == 0) LiuliToastKind.Success else LiuliToastKind.Info,
                actionLabel = action,
                onAction = { ctx.onShowToast("$action tapped", LiuliToastKind.Info) },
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
      subtitle = "Trigger semantic toast kinds or run a 1.5s Promise toast that alternates between Success and Error + Retry.",
    ) {
      val typesToaster = rememberLiuliToastHostState()
      val scope = rememberCoroutineScope()
      var uploadCount by remember { mutableIntStateOf(0) }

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

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 200.dp) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          LiuliToaster(hostState = typesToaster)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LiuliButton(
              text = "Success",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.success("Changes saved") },
            )
            LiuliButton(
              text = "Info",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.info("New version ready", "Reload to update.") },
            )
            LiuliButton(
              text = "Warning",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.warning("Storage almost full") },
            )
            LiuliButton(
              text = "Error",
              material = LiuliButtonMaterial.Clear,
              size = LiuliButtonSize.Sm,
              onClick = { typesToaster.error("Changes not saved", "You are offline.") },
            )
            LiuliButton(
              text = "Promise",
              material = LiuliButtonMaterial.Tinted,
              size = LiuliButtonSize.Sm,
              onClick = { runUpload() },
            )
          }
        }
      }
    }
  },
)

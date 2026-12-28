package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliCheckbox
import io.github.shumxin.liuli.core.designsystem.LiuliDialog
import io.github.shumxin.liuli.core.designsystem.LiuliDialogAction
import io.github.shumxin.liuli.core.designsystem.LiuliDialogActionVariant
import io.github.shumxin.liuli.core.designsystem.LiuliDialogDescription
import io.github.shumxin.liuli.core.designsystem.LiuliDialogFooter
import io.github.shumxin.liuli.core.designsystem.LiuliDialogIcon
import io.github.shumxin.liuli.core.designsystem.LiuliDialogTitle
import io.github.shumxin.liuli.core.designsystem.LiuliInput
import io.github.shumxin.liuli.core.designsystem.LiuliInputSize
import io.github.shumxin.liuli.core.designsystem.LiuliLoadingDialog
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
internal fun dialogCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "dialog",
  indexLabel = "17",
  verb = "RISE",
  name = "LiuliDialog",
  category = LiuliComponentCategory.Overlays,
  summary = "遵循 Apple HIG 同心圆角（38dp）规范的跨窗口液态玻璃弹窗：支持表单弹窗、不可误触关闭的 Alert 警示框以及紧凑液态玻璃加载弹窗（LiuliLoadingDialog，含循环光弧与百分比进度环）。",
  aligned = true,
  keywords = "dialog alert modal rise confirm rename hig footer destructive stacked loading progress hud",
  useFor = listOf(
    "需要暂停整页交互的短表单（如重命名看板）或不可撤销操作的显式确认。",
    "需要 2 枚等宽并排或 3 枚垂直堆叠（主操作置顶、Cancel 置底）的标准警示框。",
    "提交保存、上传或导出等需模态等待的异步任务提示（LiuliLoadingDialog）。",
  ),
  avoidFor = listOf(
    "轻量、不阻断页面的控件补充浮层（请使用 LiuliPopover）。",
    "可撤回的普通结果反馈通知（请使用 LiuliToast）。",
  ),
  specNotes = listOf(
    "Concentric Corners" to "38dp dialog / alert · 32dp compact loading HUD",
    "Width Tiers" to "Dialog 448dp · Alert 320dp · Loading HUD 184–236dp",
    "Optics" to "60% frosted tint · 10.25dp blur · 30% backdrop dim",
    "Loading Modes" to "Indeterminate comet arc · determinate % ring · optional Cancel",
  ),
  preview = { ctx ->
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("Spring launch") }
    LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp, cornerRadius = LiuliSpecimenPreviewCornerRadius) {
      LiuliButton(
        text = "✎  $name",
        material = LiuliButtonMaterial.Clear,
        size = LiuliButtonSize.Lg,
        onClick = { show = true },
      )
      if (show) {
        var draft by remember(show) { mutableStateOf(name) }
        LiuliDialog(onDismissRequest = { show = false }) {
          LiuliDialogTitle("Rename Board")
          LiuliDialogDescription("Everyone on the team will see the new name.")
          LiuliInput(
            value = draft,
            onValueChange = { draft = it },
            size = LiuliInputSize.Lg,
            placeholder = "Board name",
            modifier = Modifier.fillMaxWidth(),
          )
          LiuliDialogFooter(
            onDismissRequest = { show = false },
            actions = listOf(
              LiuliDialogAction("Cancel", LiuliDialogActionVariant.Quiet),
              LiuliDialogAction("Save", LiuliDialogActionVariant.Solid, enabled = draft.isNotBlank()) {
                name = draft.trim()
                ctx.onShowToast("Renamed to $name", LiuliToastKind.Success)
              },
            ),
          )
        }
      }
    }
  },
  detailContent = { ctx ->
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Grid) }
    var renameOpen by remember { mutableStateOf(false) }
    var boardName by remember { mutableStateOf("Spring launch") }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      caption = "Board name: $boardName · Tap to open Rename Dialog",
    ) {
      LiuliButton(
        text = "✎  $boardName",
        modifier = Modifier.liuliPromoAnchor("dialog_hero_btn"),
        material = LiuliButtonMaterial.Clear,
        size = LiuliButtonSize.Lg,
        onClick = { renameOpen = true },
      )
      if (renameOpen) {
        var draft by remember(renameOpen) { mutableStateOf(boardName) }
        LiuliDialog(onDismissRequest = { renameOpen = false }) {
          LiuliDialogTitle("Rename Board")
          LiuliDialogDescription("Everyone on the team will see the new name.")
          LiuliInput(
            value = draft,
            onValueChange = { draft = it },
            size = LiuliInputSize.Lg,
            placeholder = "Board name",
            modifier = Modifier.fillMaxWidth(),
          )
          LiuliDialogFooter(
            onDismissRequest = { renameOpen = false },
            actions = listOf(
              LiuliDialogAction("Cancel", LiuliDialogActionVariant.Quiet),
              LiuliDialogAction("Save", LiuliDialogActionVariant.Solid, enabled = draft.isNotBlank()) {
                boardName = draft.trim()
                ctx.onShowToast("Saved: $boardName", LiuliToastKind.Success)
              },
            ),
          )
        }
      }
    }

    LiuliDetailSection(
      title = "Three Answers, Stacked (Alert Mode)",
      subtitle = "Alert dialogs use a 320dp width, block outside taps, and flip 3 actions so Save sits on top and Cancel at the bottom.",
    ) {
      var draftAlertOpen by remember { mutableStateOf(false) }
      var trashAlertOpen by remember { mutableStateOf(false) }
      var dontAskAgain by remember { mutableStateOf(false) }

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiuliButton(
            text = "Close Draft",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            onClick = { draftAlertOpen = true },
          )
          LiuliButton(
            text = "Empty Trash",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Lg,
            onClick = { trashAlertOpen = true },
          )
        }

        if (draftAlertOpen) {
          LiuliDialog(
            onDismissRequest = { draftAlertOpen = false },
            alert = true,
          ) {
            LiuliDialogTitle("Save the changes to \"$boardName\"?")
            LiuliDialogDescription("If you don't, they will be lost.")
            LiuliDialogFooter(
              onDismissRequest = { draftAlertOpen = false },
              actions = listOf(
                LiuliDialogAction("Cancel", LiuliDialogActionVariant.Quiet),
                LiuliDialogAction("Don't Save", LiuliDialogActionVariant.Destructive) {
                  ctx.onShowToast("Closed without saving", LiuliToastKind.Warning)
                },
                LiuliDialogAction("Save", LiuliDialogActionVariant.Solid) {
                  ctx.onShowToast("Saved and closed", LiuliToastKind.Success)
                },
              ),
            )
          }
        }

        if (trashAlertOpen) {
          LiuliDialog(
            onDismissRequest = { trashAlertOpen = false },
            alert = true,
          ) {
            LiuliDialogIcon { tint ->
              CatalogIcon(CatalogIcons.Trash2, tint = tint, size = 22.dp)
            }
            LiuliDialogTitle("Empty the trash?")
            LiuliDialogDescription("Items in the trash will be permanently erased and cannot be recovered.")
            LiuliCheckbox(
              checked = dontAskAgain,
              onCheckedChange = { dontAskAgain = it },
              label = "Don't ask again",
            )
            LiuliDialogFooter(
              onDismissRequest = { trashAlertOpen = false },
              actions = listOf(
                LiuliDialogAction("Cancel", LiuliDialogActionVariant.Quiet),
                LiuliDialogAction("Empty Trash", LiuliDialogActionVariant.Solid) {
                  ctx.onShowToast("Trash emptied", LiuliToastKind.Success)
                },
              ),
            )
          }
        }
      }
    }

    LiuliDetailSection(
      title = "Loading Dialogs (HUD & Progress)",
      subtitle = "Compact frosted glass loading HUD for blocking tasks, cancelable upload modal, and determinate radial progress ring.",
    ) {
      var hudOpen by remember { mutableStateOf(false) }
      var cancelableOpen by remember { mutableStateOf(false) }
      var progressOpen by remember { mutableStateOf(false) }
      var exportProgress by remember { mutableFloatStateOf(0f) }

      LaunchedEffect(hudOpen) {
        if (hudOpen) {
          delay(2000L)
          hudOpen = false
          ctx.onShowToast("Workspace synced", LiuliToastKind.Success)
        }
      }

      LaunchedEffect(cancelableOpen) {
        if (cancelableOpen) {
          delay(3600L)
          cancelableOpen = false
          ctx.onShowToast("Upload complete", LiuliToastKind.Success)
        }
      }

      LaunchedEffect(progressOpen) {
        if (progressOpen) {
          exportProgress = 0f
          val steps = 25
          for (i in 1..steps) {
            delay(90L)
            exportProgress = i / steps.toFloat()
          }
          delay(220L)
          progressOpen = false
          ctx.onShowToast("Exported 4K reel", LiuliToastKind.Success)
        }
      }

      LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 160.dp) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiuliButton(
            text = "Loading HUD",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            onClick = { hudOpen = true },
          )
          LiuliButton(
            text = "Cancelable",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            onClick = { cancelableOpen = true },
          )
          LiuliButton(
            text = "Progress Ring",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Md,
            onClick = { progressOpen = true },
          )
        }

        if (hudOpen) {
          LiuliLoadingDialog(
            message = "Syncing…",
          )
        }

        if (cancelableOpen) {
          LiuliLoadingDialog(
            message = "Uploading Assets",
            description = "Packaging 12 Liquid Glass layers…",
            cancelText = "Cancel",
            onCancel = {
              cancelableOpen = false
              ctx.onShowToast("Upload cancelled", LiuliToastKind.Warning)
            },
          )
        }

        if (progressOpen) {
          LiuliLoadingDialog(
            message = "Exporting Video",
            description = "Rendering refraction passes…",
            progress = exportProgress,
            cancelText = "Cancel",
            onCancel = {
              progressOpen = false
              ctx.onShowToast("Export cancelled", LiuliToastKind.Warning)
            },
          )
        }
      }
    }
  },
)

package io.github.shumxin.liuli.feature.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliBottomSheet
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonGroup
import io.github.shumxin.liuli.core.designsystem.LiuliChoiceDialog
import io.github.shumxin.liuli.core.designsystem.LiuliConfirmDialog
import io.github.shumxin.liuli.core.designsystem.LiuliDropdownMenu
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliMenuItem
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LocalLiuliScaffoldPadding
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons

/**
 * Interactive Phase 2 showcase demonstrating cross-window Liquid Glass overlays:
 * `LiuliBottomSheet`, `LiuliConfirmDialog`, `LiuliChoiceDialog`, `LiuliDropdownMenu`, and `LiuliToast`.
 */
@Composable
fun OverlaysRoute(
  listState: LazyListState,
  onShowToast: (message: String, kind: LiuliToastKind) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors

  var showConfirmDialog by remember { mutableStateOf(false) }
  var showChoiceDialog by remember { mutableStateOf(false) }
  var showBottomSheet by remember { mutableStateOf(false) }
  var showMenu by remember { mutableStateOf(false) }
  var selectedQualityIdx by remember { mutableIntStateOf(1) }
  var sheetSwitch by remember { mutableStateOf(true) }
  var sheetIntensity by remember { mutableFloatStateOf(0.72f) }

  val qualityOptions = remember { listOf("Ultra (1.0x)", "Balanced (60fps)", "Battery Saver", "Minimal Scrim") }
  val scaffoldPadding = LocalLiuliScaffoldPadding.current
  val layoutDirection = LocalLayoutDirection.current

  LazyColumn(
    state = listState,
    modifier = modifier
      .fillMaxSize()
      .consumeWindowInsets(scaffoldPadding),
    contentPadding = PaddingValues(
      start = scaffoldPadding.calculateStartPadding(layoutDirection) + 16.dp,
      top = scaffoldPadding.calculateTopPadding(),
      end = scaffoldPadding.calculateEndPadding(layoutDirection) + 16.dp,
      bottom = scaffoldPadding.calculateBottomPadding(),
    ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "overlays_hero") {
      val cardBackdrop = rememberLiuliBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(cardBackdrop)
            .background(
              Brush.linearGradient(
                colors = listOf(
                  colors.accentViolet,
                  colors.accentBlue,
                  colors.accentEmerald,
                ),
                start = Offset.Zero,
                end = Offset(920f, 480f),
              )
            ),
        )

        CompositionLocalProvider(LocalLiuliBackdropState provides cardBackdrop) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BasicText(
                text = "Cross-Window Overlays",
                style = TextStyle(
                  color = Color.White,
                  fontSize = 20.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )
              LiuliBadge(text = "Phase 2", accentColor = colors.accentCyan)
            }

            BasicText(
              text = "Dialogs, BottomSheets, and DropdownMenus render in separate Android Windows while refracting the live host backdrop behind them.",
              style = TextStyle(
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
              ),
            )

            LiuliButtonGroup(spacing = 10.dp) {
              LiuliButton(
                text = "BottomSheet",
                primary = true,
                onClick = { showBottomSheet = true },
              )
              Box {
                LiuliButton(
                  text = "Menu ▾",
                  onClick = { showMenu = true },
                )
                LiuliDropdownMenu(
                  expanded = showMenu,
                  onDismissRequest = { showMenu = false },
                  alignment = Alignment.TopStart,
                  items = listOf(
                    LiuliMenuItem(
                      label = "Confirm Dialog",
                      icon = { tint -> CatalogIcon(CatalogIcons.Sparkles, tint = tint, size = 16.dp) },
                      onClick = { showConfirmDialog = true },
                    ),
                    LiuliMenuItem(
                      label = "Choice Dialog",
                      icon = { tint -> CatalogIcon(CatalogIcons.SlidersHorizontal, tint = tint, size = 16.dp) },
                      onClick = { showChoiceDialog = true },
                    ),
                    LiuliMenuItem(
                      label = "Open Sheet",
                      icon = { tint -> CatalogIcon(CatalogIcons.ChevronUp, tint = tint, size = 16.dp) },
                      onClick = { showBottomSheet = true },
                    ),
                    LiuliMenuItem(
                      label = "Reset Defaults",
                      icon = { tint -> CatalogIcon(CatalogIcons.RotateCcw, tint = tint, size = 16.dp) },
                      destructive = true,
                      onClick = {
                        selectedQualityIdx = 1
                        onShowToast("Reset to Balanced preset", LiuliToastKind.Warning)
                      },
                    ),
                  ),
                )
              }
            }
          }
        }
      }
    }

    item(key = "dialog_card") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Dialogs & Pickers",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
          text = "Current preset: ${qualityOptions[selectedQualityIdx]}",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiuliButton(
            text = "Confirm Dialog",
            onClick = { showConfirmDialog = true },
          )
          LiuliButton(
            text = "Choice Dialog",
            onClick = { showChoiceDialog = true },
          )
        }
      }
    }

    item(key = "toast_card") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Floating Capsule Toasts",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
          text = "Tap any state below or swipe upward on an active toast to dismiss.",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LiuliButton(
            text = "Info",
            onClick = { onShowToast("Liuli optics calibrated", LiuliToastKind.Info) },
          )
          LiuliButton(
            text = "Success",
            primary = true,
            accentColor = colors.accentEmerald,
            onClick = { onShowToast("Saved to local profile", LiuliToastKind.Success) },
          )
          LiuliButton(
            text = "Error",
            primary = true,
            accentColor = colors.accentCoral,
            onClick = { onShowToast("Connection interrupted", LiuliToastKind.Error) },
          )
        }
      }
    }

    // Colorful backdrop strips below so sheets/dialogs visibly refract vivid gradients
    items(count = 12, key = { "overlay_bg_$it" }) { index ->
      val hueA = (index * 31f + 160f) % 360f
      val hueB = (hueA + 70f) % 360f
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(84.dp)
          .clip(ContinuousRoundedCornerShape(20.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                Color.hsv(hueA, 0.76f, 0.86f),
                Color.hsv(hueB, 0.68f, 0.54f),
              ),
              start = Offset.Zero,
              end = Offset(840f, 200f),
            )
          )
          .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        BasicText(
          text = "Backdrop Refraction Strip #${index + 1}",
          style = TextStyle(
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
      }
    }
  }

  if (showConfirmDialog) {
    LiuliConfirmDialog(
      title = "Apply Liuli Theme?",
      message = "Cross-window dialogs inherit the host Activity backdrop, accessibility flags, and performance tier automatically.",
      confirmText = "Apply",
      onConfirm = { onShowToast("Theme preferences applied", LiuliToastKind.Success) },
      onDismissRequest = { showConfirmDialog = false },
    )
  }

  if (showChoiceDialog) {
    LiuliChoiceDialog(
      title = "Optical Quality Preset",
      options = qualityOptions,
      selectedIndex = selectedQualityIdx,
      onSelect = { idx ->
        selectedQualityIdx = idx
        onShowToast("Selected: ${qualityOptions[idx]}", LiuliToastKind.Info)
      },
      onDismissRequest = { showChoiceDialog = false },
    )
  }

  if (showBottomSheet) {
    LiuliBottomSheet(
      onDismissRequest = { showBottomSheet = false },
      title = "Liuli Sheet Controls",
      headerActions = {
        LiuliIconButton(
          size = 36.dp,
          onClick = { showBottomSheet = false },
        ) {
          CatalogIcon(
            imageVector = CatalogIcons.X,
            tint = colors.inkPrimary,
            size = 16.dp,
          )
        }
      },
    ) {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicText(
            text = "Live Backdrop Sampling",
            style = TextStyle(color = colors.inkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
          )
          LiuliSwitch(checked = sheetSwitch, onCheckedChange = { sheetSwitch = it })
        }
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        BasicText(
          text = "Refraction Intensity (${(sheetIntensity * 100).toInt()}%)",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(4.dp))
        LiuliSlider(value = sheetIntensity, onValueChange = { sheetIntensity = it })
      }
      Spacer(Modifier.height(16.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
      ) {
        LiuliButton(text = "Dismiss", onClick = { showBottomSheet = false })
        LiuliButton(
          text = "Save",
          primary = true,
          onClick = {
            showBottomSheet = false
            onShowToast("Sheet settings saved", LiuliToastKind.Success)
          },
        )
      }
    }
  }
}

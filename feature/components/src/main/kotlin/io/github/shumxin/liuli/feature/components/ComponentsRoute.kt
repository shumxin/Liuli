package io.github.shumxin.liuli.feature.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliActionBar
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliCheckbox
import io.github.shumxin.liuli.core.designsystem.LiuliChipTabRow
import io.github.shumxin.liuli.core.designsystem.LiuliFab
import io.github.shumxin.liuli.core.designsystem.LiuliFloatingToolbar
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliProgressBar
import io.github.shumxin.liuli.core.designsystem.LiuliRadioButton
import io.github.shumxin.liuli.core.designsystem.LiuliSearchBar
import io.github.shumxin.liuli.core.designsystem.LiuliSpinner
import io.github.shumxin.liuli.core.designsystem.LiuliStepper
import io.github.shumxin.liuli.core.designsystem.LiuliTextField
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.designsystem.LiuliWheelPicker
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Interactive Phase 3 showcase for high-frequency bars, actions, forms, pickers, and indicators.
 */
@Composable
fun ComponentsRoute(
  listState: LazyListState,
  onShowToast: (message: String, kind: LiuliToastKind) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LiuliTheme.colors

  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableIntStateOf(0) }
  val categories = remember { listOf("All", "Bars", "Forms", "Pickers") }

  var likesCount by remember { mutableIntStateOf(128) }
  var liked by remember { mutableStateOf(false) }
  var bookmarked by remember { mutableStateOf(false) }

  var profileName by remember { mutableStateOf("Liuli Optics") }
  var workspaceTag by remember { mutableStateOf("li") }

  var kawaseEnabled by remember { mutableStateOf(true) }
  var hapticsEnabled by remember { mutableStateOf(true) }
  var densityChoice by remember { mutableIntStateOf(0) }
  val densityLabels = remember { listOf("Standard", "Dense", "Compact") }

  var progressPercent by remember { mutableIntStateOf(65) }
  var wheelIndex by remember { mutableIntStateOf(4) }
  val blurPresets = remember {
    listOf("8 dp", "16 dp", "24 dp", "32 dp", "48 dp · Kawase", "64 dp · Kawase", "80 dp · Kawase")
  }

  val normalizedQuery = searchQuery.trim().lowercase()
  fun matches(categoryIdx: Int, keywords: String): Boolean {
    val categoryMatch = selectedCategory == 0 || selectedCategory == categoryIdx
    val queryMatch = normalizedQuery.isEmpty() || keywords.contains(normalizedQuery)
    return categoryMatch && queryMatch
  }

  val showBars = matches(1, "bars toolbar fab actionbar search capsule floating")
  val showForms = matches(2, "forms input textfield checkbox radio validation")
  val showPickers = matches(3, "pickers wheel stepper progress spinner kawase blur")

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 148.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "components_search_hero") {
      val heroBackdrop = rememberLiuliBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(24.dp)),
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(heroBackdrop)
            .background(
              Brush.linearGradient(
                colors = listOf(
                  colors.accentCyan,
                  colors.accentBlue,
                  colors.accentViolet,
                ),
                start = Offset.Zero,
                end = Offset(920f, 440f),
              )
            ),
        )

        CompositionLocalProvider(LocalLiuliBackdropState provides heroBackdrop) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BasicText(
                text = "Component Kit",
                style = TextStyle(
                  color = Color.White,
                  fontSize = 19.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )
              LiuliBadge(text = "Phase 3", accentColor = colors.accentEmerald)
            }

            LiuliSearchBar(
              query = searchQuery,
              onQueryChange = { searchQuery = it },
              placeholder = "Filter bars, forms, wheel, kawase...",
            )

            LiuliChipTabRow(
              items = categories,
              selectedIndex = selectedCategory,
              onSelect = { selectedCategory = it },
            )
          }
        }
      }
    }

    if (showBars) {
      item(key = "bars_actions_showcase") {
        val barBackdrop = rememberLiuliBackdropState()
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedCornerShape(24.dp)),
        ) {
          Box(
            modifier = Modifier
              .matchParentSize()
              .liuliBackdropSource(barBackdrop)
              .background(
                Brush.linearGradient(
                  colors = listOf(
                    colors.accentCoral,
                    colors.accentAmber,
                    colors.accentViolet,
                  ),
                  start = Offset.Zero,
                  end = Offset(900f, 520f),
                )
              ),
          )

          CompositionLocalProvider(LocalLiuliBackdropState provides barBackdrop) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              BasicText(
                text = "Floating Toolbar, FAB & Split ActionBar",
                style = TextStyle(
                  color = Color.White,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                ),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                LiuliFloatingToolbar {
                  listOf("✎" to "Edit", "☆" to "Star", "↗" to "Share", "⋯" to "More")
                    .forEach { (glyph, name) ->
                      LiuliIconButton(
                        size = 38.dp,
                        onClick = { onShowToast("Toolbar: $name", LiuliToastKind.Info) },
                      ) {
                        BasicText(
                          text = glyph,
                          style = TextStyle(
                            color = colors.inkPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                          ),
                        )
                      }
                    }
                }

                LiuliFab(
                  glyph = "+",
                  onClick = { onShowToast("Created new glass layer", LiuliToastKind.Success) },
                )
              }

              LiuliFab(
                glyph = "✦",
                label = "Extended Liuli FAB",
                accentColor = colors.accentViolet,
                onClick = { onShowToast("Extended FAB tapped", LiuliToastKind.Info) },
              )

              LiuliActionBar(
                inputPlaceholder = "Write a quick note...",
                onInputClick = { onShowToast("Quick-reply composer", LiuliToastKind.Info) },
              ) {
                ActionCounterChip(
                  glyph = if (liked) "♥" else "♡",
                  label = likesCount.toString(),
                  tint = if (liked) colors.accentCoral else colors.inkPrimary,
                  onClick = {
                    liked = !liked
                    likesCount += if (liked) 1 else -1
                  },
                )
                ActionCounterChip(
                  glyph = if (bookmarked) "★" else "☆",
                  label = if (bookmarked) "Saved" else "Save",
                  tint = if (bookmarked) colors.accentAmber else colors.inkPrimary,
                  onClick = {
                    bookmarked = !bookmarked
                    onShowToast(
                      if (bookmarked) "Bookmarked" else "Removed bookmark",
                      LiuliToastKind.Info,
                    )
                  },
                )
              }
            }
          }
        }
      }
    }

    if (showForms) {
      item(key = "forms_card") {
        val tagError = workspaceTag.trim().length < 3
        LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
          BasicText(
            text = "Form Inputs & Selection",
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          Spacer(Modifier.height(10.dp))

          LiuliTextField(
            value = profileName,
            onValueChange = { profileName = it },
            placeholder = "Display name",
            helperText = "Layer 3 matte inset field preserves contrast over live glass.",
          )

          Spacer(Modifier.height(12.dp))

          LiuliTextField(
            value = workspaceTag,
            onValueChange = { workspaceTag = it },
            placeholder = "Workspace slug",
            isError = tagError,
            helperText = if (tagError) {
              "Must be at least 3 characters."
            } else {
              "Valid workspace identifier."
            },
          )

          Spacer(Modifier.height(14.dp))
          LiuliHairlineDivider()
          Spacer(Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BasicText(
              text = "Hybrid Kawase Large-Radius Blur",
              style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            )
            LiuliCheckbox(
              checked = kawaseEnabled,
              onCheckedChange = { kawaseEnabled = it },
            )
          }

          Spacer(Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BasicText(
              text = "Gel Drag Squish Feedback",
              style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            )
            LiuliCheckbox(
              checked = hapticsEnabled,
              onCheckedChange = { hapticsEnabled = it },
              accentColor = colors.accentEmerald,
            )
          }

          Spacer(Modifier.height(14.dp))
          LiuliHairlineDivider()
          Spacer(Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            densityLabels.forEachIndexed { idx, label ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { densityChoice = idx },
                ),
              ) {
                LiuliRadioButton(
                  selected = densityChoice == idx,
                  onClick = { densityChoice = idx },
                )
                BasicText(
                  text = label,
                  style = TextStyle(color = colors.inkPrimary, fontSize = 13.sp),
                )
              }
            }
          }
        }
      }
    }

    if (showPickers) {
      item(key = "pickers_progress_card") {
        LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              BasicText(
                text = "Stepper & Progress Indicators",
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
              BasicText(
                text = "Optical blend: $progressPercent%",
                style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
              )
            }
            LiuliStepper(
              value = progressPercent,
              onValueChange = { progressPercent = it },
              valueRange = 0..100,
              step = 5,
            )
          }

          Spacer(Modifier.height(12.dp))

          LiuliProgressBar(
            progress = progressPercent / 100f,
            accentColor = colors.accentBlue,
          )

          Spacer(Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LiuliSpinner(size = 24.dp, accentColor = colors.accentCyan)
            LiuliSpinner(size = 30.dp, accentColor = colors.accentBlue)
            LiuliSpinner(size = 24.dp, accentColor = colors.accentViolet)
          }

          Spacer(Modifier.height(16.dp))
          LiuliHairlineDivider()
          Spacer(Modifier.height(12.dp))

          BasicText(
            text = "Snapping Wheel Picker · Selected: ${blurPresets[wheelIndex]}",
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
          Spacer(Modifier.height(8.dp))

          LiuliWheelPicker(
            items = blurPresets,
            selectedIndex = wheelIndex,
            onSelect = { wheelIndex = it },
          )
        }
      }
    }

    if (!showBars && !showForms && !showPickers) {
      item(key = "empty_filter") {
        LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
          BasicText(
            text = "No components match \"$searchQuery\".",
            style = TextStyle(color = colors.inkSecondary, fontSize = 13.sp),
          )
        }
      }
    }
  }
}

@Composable
private fun ActionCounterChip(
  glyph: String,
  label: String,
  tint: Color,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier.clickable(
      interactionSource = remember { MutableInteractionSource() },
      indication = null,
      onClick = onClick,
    ),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BasicText(
      text = glyph,
      style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold),
    )
    BasicText(
      text = label,
      style = TextStyle(
        color = tint,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
      ),
    )
  }
}

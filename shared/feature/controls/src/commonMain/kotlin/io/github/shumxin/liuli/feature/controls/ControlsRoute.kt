package io.github.shumxin.liuli.feature.controls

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
import androidx.compose.runtime.Immutable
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
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliSegmentedControl
import io.github.shumxin.liuli.core.designsystem.LiuliSlider
import io.github.shumxin.liuli.core.designsystem.LiuliSurface
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LocalLiuliScaffoldPadding
import io.github.shumxin.liuli.core.designsystem.liuliTextShadow
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.model.LiuliVariant
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

@Immutable
data class ControlsUiState(
  val darkTheme: Boolean = true,
  val performanceMode: LiuliPerformanceMode = LiuliPerformanceMode.Balanced,
  val accessibility: LiuliAccessibility = LiuliAccessibility(),
  val scrimOpacity: Float = 0.14f,
)

/**
 * Interactive playground for Liquid Glass controls, zero-backdrop synthetic lens thumbs,
 * performance quality tiers, and accessibility fallbacks.
 */
@Composable
fun ControlsRoute(
  uiState: ControlsUiState,
  onUiStateChange: (ControlsUiState) -> Unit,
  listState: LazyListState,
  modifier: Modifier = Modifier,
  onOpenBenchmarkLab: (() -> Unit)? = null,
) {
  val colors = LiuliTheme.colors
  var sampleSwitch by remember { mutableStateOf(true) }
  var sampleSlider by remember { mutableFloatStateOf(0.62f) }
  var selectedVariantIndex by remember { mutableIntStateOf(0) }

  val previewVariant = LiuliVariant.entries[selectedVariantIndex]
  val previewStyle = when (previewVariant) {
    LiuliVariant.Regular -> LiuliStyle.Regular
    LiuliVariant.Clear -> LiuliStyle.Clear
    LiuliVariant.Control -> LiuliStyle.Control
  }.copy(scrimOpacity = uiState.scrimOpacity)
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
    item(key = "live_preview") {
      val previewBackdrop = rememberLiuliBackdropState()
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(176.dp)
          .clip(ContinuousRoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
      ) {
        // Dedicated sibling gradient + typography backdrop so the preview card shows crisp refraction
        Box(
          modifier = Modifier
            .matchParentSize()
            .liuliBackdropSource(previewBackdrop)
            .background(
              Brush.linearGradient(
                colors = listOf(
                  colors.accentCoral,
                  colors.accentAmber,
                  colors.accentBlue,
                  colors.accentEmerald,
                ),
                start = Offset.Zero,
                end = Offset(960f, 440f),
              )
            ),
          contentAlignment = Alignment.Center,
        ) {
          BasicText(
            text = "REFRACTION · DISPERSION · MIRROR",
            style = TextStyle(
              color = Color.White.copy(alpha = 0.42f),
              fontSize = 20.sp,
              fontWeight = FontWeight.ExtraBold,
            ),
          )
        }

        CompositionLocalProvider(LocalLiuliBackdropState provides previewBackdrop) {
          LiuliSurface(
            modifier = Modifier
              .fillMaxWidth(0.84f)
              .height(104.dp),
            shape = LiuliTheme.shapes.xxl,
            style = previewStyle,
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              BasicText(
                text = "${previewVariant.name} Liuli · ${uiState.performanceMode.name}",
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.SemiBold,
                  shadow = liuliTextShadow(),
                ),
              )
              BasicText(
                text = "Scrim ${(uiState.scrimOpacity * 100).toInt()}% · Scale ${uiState.performanceMode.inputScale}x",
                style = TextStyle(
                  color = colors.inkSecondary,
                  fontSize = 12.sp,
                  shadow = liuliTextShadow(),
                ),
              )
            }
          }
        }
      }
    }

    item(key = "variant_segment") {
      LiuliSegmentedControl(
        options = listOf("Regular", "Clear", "Control"),
        selectedIndex = selectedVariantIndex,
        onSelect = { selectedVariantIndex = it },
      )
    }

    item(key = "synthetic_controls") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Zero-Backdrop Synthetic Lens Controls",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(12.dp))
        SettingToggleRow(
          title = "LiuliSwitch (drag or press to lift lens)",
          checked = sampleSwitch,
          onCheckedChange = { sampleSwitch = it },
        )
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        BasicText(
          text = "LiuliSlider (${(sampleSlider * 100).toInt()}%)",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(4.dp))
        LiuliSlider(
          value = sampleSlider,
          onValueChange = { sampleSlider = it },
        )
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        BasicText(
          text = "Legibility Scrim Opacity (${(uiState.scrimOpacity * 100).toInt()}%)",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(4.dp))
        LiuliSlider(
          value = uiState.scrimOpacity,
          valueRange = 0f..0.75f,
          activeColor = colors.accentViolet,
          onValueChange = { onUiStateChange(uiState.copy(scrimOpacity = it)) },
        )
      }
    }

    item(key = "perf_mode") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Performance Tier",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(10.dp))
        LiuliSegmentedControl(
          options = listOf("Quality", "Balanced", "Perf", "Minimal"),
          selectedIndex = uiState.performanceMode.ordinal,
          onSelect = { idx ->
            onUiStateChange(uiState.copy(performanceMode = LiuliPerformanceMode.entries[idx]))
          },
        )
      }
    }

    item(key = "a11y_settings") {
      LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Appearance & Accessibility",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(12.dp))
        SettingToggleRow(
          title = "Dark Theme",
          checked = uiState.darkTheme,
          onCheckedChange = { onUiStateChange(uiState.copy(darkTheme = it)) },
        )
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        SettingToggleRow(
          title = "Reduce Transparency",
          checked = uiState.accessibility.reduceTransparency,
          onCheckedChange = {
            onUiStateChange(
              uiState.copy(accessibility = uiState.accessibility.copy(reduceTransparency = it))
            )
          },
        )
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        SettingToggleRow(
          title = "Reduce Motion",
          checked = uiState.accessibility.reduceMotion,
          onCheckedChange = {
            onUiStateChange(
              uiState.copy(accessibility = uiState.accessibility.copy(reduceMotion = it))
            )
          },
        )
        Spacer(Modifier.height(10.dp))
        LiuliHairlineDivider()
        Spacer(Modifier.height(10.dp))
        SettingToggleRow(
          title = "High Contrast Border",
          checked = uiState.accessibility.highContrast,
          onCheckedChange = {
            onUiStateChange(
              uiState.copy(accessibility = uiState.accessibility.copy(highContrast = it))
            )
          },
        )
      }
    }

    if (onOpenBenchmarkLab != null) {
      item(key = "benchmark_lab") {
        LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              BasicText(
                text = "Heavy Benchmark Lab",
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
              )
              Spacer(Modifier.height(2.dp))
              BasicText(
                text = "24-glass matrix, heavy frost, & scroll stress cases",
                style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
              )
            }
            LiuliButton(
              text = "Open",
              size = LiuliButtonSize.Sm,
              onClick = onOpenBenchmarkLab,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = LiuliTheme.colors
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BasicText(
      text = title,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
      style = TextStyle(
        color = colors.inkPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
      ),
    )
    LiuliSwitch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

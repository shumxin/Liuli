package io.github.shumxin.liquidglass.feature.controls

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.LocalGlassBackdropState
import io.github.shumxin.liquidglass.core.backdrop.glassBackdropSource
import io.github.shumxin.liquidglass.core.backdrop.rememberGlassBackdropState
import io.github.shumxin.liquidglass.core.designsystem.GlassHairlineDivider
import io.github.shumxin.liquidglass.core.designsystem.GlassInsetCard
import io.github.shumxin.liquidglass.core.designsystem.GlassSegmentedControl
import io.github.shumxin.liquidglass.core.designsystem.GlassSlider
import io.github.shumxin.liquidglass.core.designsystem.GlassSurface
import io.github.shumxin.liquidglass.core.designsystem.GlassSwitch
import io.github.shumxin.liquidglass.core.designsystem.LiquidGlassTheme
import io.github.shumxin.liquidglass.core.designsystem.glassTextShadow
import io.github.shumxin.liquidglass.core.model.GlassAccessibility
import io.github.shumxin.liquidglass.core.model.GlassPerformanceMode
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.core.model.GlassVariant
import io.github.shumxin.liquidglass.core.optics.ContinuousRoundedCornerShape

@Immutable
data class ControlsUiState(
  val darkTheme: Boolean = true,
  val performanceMode: GlassPerformanceMode = GlassPerformanceMode.Balanced,
  val accessibility: GlassAccessibility = GlassAccessibility(),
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
) {
  val colors = LiquidGlassTheme.colors
  var sampleSwitch by remember { mutableStateOf(true) }
  var sampleSlider by remember { mutableFloatStateOf(0.62f) }
  var selectedVariantIndex by remember { mutableIntStateOf(0) }

  val previewVariant = GlassVariant.entries[selectedVariantIndex]
  val previewStyle = when (previewVariant) {
    GlassVariant.Regular -> GlassStyle.Regular
    GlassVariant.Clear -> GlassStyle.Clear
    GlassVariant.Control -> GlassStyle.Control
  }.copy(scrimOpacity = uiState.scrimOpacity)

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 112.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "live_preview") {
      val previewBackdrop = rememberGlassBackdropState()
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
            .glassBackdropSource(previewBackdrop)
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

        CompositionLocalProvider(LocalGlassBackdropState provides previewBackdrop) {
          GlassSurface(
            modifier = Modifier
              .fillMaxWidth(0.84f)
              .height(104.dp),
            shape = LiquidGlassTheme.shapes.xxl,
            style = previewStyle,
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              BasicText(
                text = "${previewVariant.name} Glass · ${uiState.performanceMode.name}",
                style = TextStyle(
                  color = colors.inkPrimary,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.SemiBold,
                  shadow = glassTextShadow(),
                ),
              )
              BasicText(
                text = "Scrim ${(uiState.scrimOpacity * 100).toInt()}% · Scale ${uiState.performanceMode.inputScale}x",
                style = TextStyle(
                  color = colors.inkSecondary,
                  fontSize = 12.sp,
                  shadow = glassTextShadow(),
                ),
              )
            }
          }
        }
      }
    }

    item(key = "variant_segment") {
      GlassSegmentedControl(
        options = listOf("Regular", "Clear", "Control"),
        selectedIndex = selectedVariantIndex,
        onSelect = { selectedVariantIndex = it },
      )
    }

    item(key = "synthetic_controls") {
      GlassInsetCard(modifier = Modifier.fillMaxWidth()) {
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
          title = "GlassSwitch (drag or press to lift lens)",
          checked = sampleSwitch,
          onCheckedChange = { sampleSwitch = it },
        )
        Spacer(Modifier.height(10.dp))
        GlassHairlineDivider()
        Spacer(Modifier.height(10.dp))
        BasicText(
          text = "GlassSlider (${(sampleSlider * 100).toInt()}%)",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(4.dp))
        GlassSlider(
          value = sampleSlider,
          onValueChange = { sampleSlider = it },
        )
        Spacer(Modifier.height(10.dp))
        GlassHairlineDivider()
        Spacer(Modifier.height(10.dp))
        BasicText(
          text = "Legibility Scrim Opacity (${(uiState.scrimOpacity * 100).toInt()}%)",
          style = TextStyle(color = colors.inkSecondary, fontSize = 12.sp),
        )
        Spacer(Modifier.height(4.dp))
        GlassSlider(
          value = uiState.scrimOpacity,
          valueRange = 0f..0.75f,
          activeColor = colors.accentViolet,
          onValueChange = { onUiStateChange(uiState.copy(scrimOpacity = it)) },
        )
      }
    }

    item(key = "perf_mode") {
      GlassInsetCard(modifier = Modifier.fillMaxWidth()) {
        BasicText(
          text = "Performance Tier",
          style = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          ),
        )
        Spacer(Modifier.height(10.dp))
        GlassSegmentedControl(
          options = listOf("Quality", "Balanced", "Perf", "Minimal"),
          selectedIndex = uiState.performanceMode.ordinal,
          onSelect = { idx ->
            onUiStateChange(uiState.copy(performanceMode = GlassPerformanceMode.entries[idx]))
          },
        )
      }
    }

    item(key = "a11y_settings") {
      GlassInsetCard(modifier = Modifier.fillMaxWidth()) {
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
        GlassHairlineDivider()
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
        GlassHairlineDivider()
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
        GlassHairlineDivider()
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
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = LiquidGlassTheme.colors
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
    GlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

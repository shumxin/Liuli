package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState

/**
 * Liquid Glass Segmented Control powered by [LiuliTabs]'s traveling magnifying glass lens.
 */
@Composable
fun LiuliSegmentedControl(
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  @Suppress("UNUSED_PARAMETER") backdrop: LiuliBackdropState? = null,
) {
  if (options.isEmpty()) return
  val tabOptions = remember(options) {
    options.mapIndexed { idx, label -> LiuliTabOption(value = idx, label = label) }
  }
  LiuliTabs(
    options = tabOptions,
    selectedValue = selectedIndex.coerceIn(0, options.lastIndex),
    onValueChange = onSelect,
    modifier = modifier.fillMaxWidth(),
    size = LiuliTabSize.Md,
    equalWidth = true,
  )
}

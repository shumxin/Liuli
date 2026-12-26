package io.github.shumxin.liuli.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliStyle

/**
 * Backwards-compatible alias for [LiuliNavBarDefaults].
 *
 * Prefer [LiuliNavBarDefaults] and [LiuliNavBar] for new code.
 */
object LiuliTabBarDefaults {
  /**
   * Bottom content padding to add on top of the navigation-bar inset.
   * Mirrors [LiuliNavBarDefaults.ContentBottomPadding].
   */
  val ContentBottomPadding: Dp = LiuliNavBarDefaults.ContentBottomPadding
}

/**
 * Legacy index-based tab descriptor retained for source compatibility with [LiuliTabBar].
 *
 * Prefer [LiuliNavItem] with strongly-typed keys and [LiuliNavBar].
 */
@Immutable
data class LiuliTabItem(
  val label: String,
  val badgeText: String? = null,
  val glyph: String = "",
  val icon: (@Composable (tint: Color) -> Unit)? = null,
)

/**
 * Backwards-compatible typealias for [LiuliNavBarCollapseState].
 */
typealias LiuliTabBarCollapseState = LiuliNavBarCollapseState

@Composable
fun rememberLiuliTabBarCollapseState(
  initialCollapsed: Boolean = false,
): LiuliTabBarCollapseState = rememberLiuliNavBarCollapseState(initialCollapsed)

/**
 * Backwards-compatible floating Liquid Glass bottom bar delegating to [LiuliNavBar].
 *
 * Prefer [LiuliNavBar] for new Android / HarmonyOS screens to gain strongly-typed destination
 * keys, [onReselect], dual icon slots, badge dots, and smooth visibility transitions.
 */
@Composable
fun LiuliTabBar(
  items: List<LiuliTabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  collapsed: Boolean = false,
  onExpand: () -> Unit = {},
  style: LiuliStyle = LiuliNavBarDefaults.style(),
  backdrop: LiuliBackdropState? = null,
  trailingAction: (@Composable () -> Unit)? = null,
) {
  val navItems = remember(items) {
    items.mapIndexed { idx, item ->
      LiuliNavItem(
        key = idx,
        label = item.label,
        badgeText = item.badgeText,
        glyph = item.glyph,
        icon = item.icon,
      )
    }
  }
  LiuliNavBar(
    items = navItems,
    selectedKey = selectedIndex,
    onSelect = onSelect,
    onReselect = onSelect,
    modifier = modifier,
    collapsed = collapsed,
    onExpand = onExpand,
    style = style,
    backdrop = backdrop,
    trailingAction = trailingAction,
  )
}

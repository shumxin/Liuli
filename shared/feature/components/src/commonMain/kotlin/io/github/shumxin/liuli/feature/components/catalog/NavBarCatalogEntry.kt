package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliButtonMaterial
import io.github.shumxin.liuli.core.designsystem.LiuliButtonSize
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliNavBar
import io.github.shumxin.liuli.core.designsystem.LiuliNavBarDefaults
import io.github.shumxin.liuli.core.designsystem.LiuliNavItem
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliToastKind
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliDetailContext
import io.github.shumxin.liuli.feature.components.LiuliDetailSection
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import io.github.shumxin.liuli.feature.icons.CatalogIcon
import io.github.shumxin.liuli.feature.icons.CatalogIcons

internal fun navBarCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "nav-bar",
  indexLabel = "23",
  verb = "NAVIGATE",
  name = "LiuliNavBar",
  category = LiuliComponentCategory.Navigation,
  summary = "面向顶层多栈导航的悬浮液态玻璃底栏：支持强类型路由键（适配 Navigation 3）、澄澈折射拖拽透镜、选中/未选中双图标、角标与红点、再次点击回顶及二级页平滑显隐。",
  aligned = true,
  keywords = "navbar nav bar bottom navigation tabbar tab navigation3 backstack badge scrub glass",
  useFor = listOf(
    "应用顶层 3–5 个一级主目的地切换，与 Android Navigation 3 / 多 BackStack 状态驱动天然解耦。",
    "需要在底栏横向滑动切换并折射放大图标、展示未读角标或配合滚动收起为圆形胶囊的场景。",
  ),
  avoidFor = listOf(
    "页面内部局部视图或时间范围切换（请用 LiuliTabs）。",
    "一级目的地超过 5 项或纯上下文工具按钮组（请用 LiuliFloatingToolbar）。",
  ),
  specNotes = listOf(
    "Capsule Height" to "56 dp floating pill · 10 dp trailing gap",
    "Selection Lens" to "Crystal magnifying lens on scrub / switch",
    "Typed Routing" to "Generic key <K> · onReselect · visible",
    "Badges & State" to "Count pill (99+) · dot · scroll collapse",
  ),
  preview = {
    var selected by remember { mutableStateOf(DemoNavDest.Home) }
    val previewItems = remember {
      listOf(
        LiuliNavItem(
          key = DemoNavDest.Home,
          label = "Home",
          icon = { NavHomeIcon(it, filled = false) },
          selectedIcon = { NavHomeIcon(it, filled = true) },
        ),
        LiuliNavItem(
          key = DemoNavDest.Explore,
          label = "Explore",
          showBadgeDot = true,
          icon = { NavCompassIcon(it, filled = false) },
          selectedIcon = { NavCompassIcon(it, filled = true) },
        ),
        LiuliNavItem(
          key = DemoNavDest.Inbox,
          label = "Inbox",
          badgeText = "3",
          icon = { NavBellIcon(it, filled = false) },
          selectedIcon = { NavBellIcon(it, filled = true) },
        ),
      )
    }

    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Aurora,
      minHeight = 148.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
    ) {
      LiuliNavBar(
        items = previewItems,
        selectedKey = selected,
        onSelect = { selected = it },
        applySystemInsets = false,
      )
    }
  },
  detailContent = { ctx ->
    NavBarDetailShowcase(ctx)
  },
)

private enum class DemoNavDest(val label: String) {
  Home("Home"),
  Explore("Explore"),
  Inbox("Inbox"),
  Saved("Saved"),
  Profile("Profile"),
}

@Composable
private fun NavBarDetailShowcase(ctx: LiuliDetailContext) {
  val colors = LiuliTheme.colors

  var heroBackdrop by remember { mutableStateOf(LiuliStageBackdrop.Aurora) }
  var itemCount by remember { mutableIntStateOf(4) }
  var selectedDest by remember { mutableStateOf(DemoNavDest.Home) }
  var showBadges by remember { mutableStateOf(true) }
  var collapsed by remember { mutableStateOf(false) }
  var visible by remember { mutableStateOf(true) }
  var showTrailingAction by remember { mutableStateOf(true) }
  var unreadCount by remember { mutableIntStateOf(12) }
  var reselectCount by remember { mutableIntStateOf(0) }

  val countOptions = remember { listOf(3, 4, 5) }

  val allItems = remember(showBadges, unreadCount) {
    listOf(
      LiuliNavItem(
        key = DemoNavDest.Home,
        label = DemoNavDest.Home.label,
        icon = { NavHomeIcon(it, filled = false) },
        selectedIcon = { NavHomeIcon(it, filled = true) },
      ),
      LiuliNavItem(
        key = DemoNavDest.Explore,
        label = DemoNavDest.Explore.label,
        showBadgeDot = showBadges,
        icon = { NavCompassIcon(it, filled = false) },
        selectedIcon = { NavCompassIcon(it, filled = true) },
      ),
      LiuliNavItem(
        key = DemoNavDest.Inbox,
        label = DemoNavDest.Inbox.label,
        badgeText = if (showBadges) LiuliNavBarDefaults.formatBadgeText(unreadCount) else null,
        icon = { NavBellIcon(it, filled = false) },
        selectedIcon = { NavBellIcon(it, filled = true) },
      ),
      LiuliNavItem(
        key = DemoNavDest.Saved,
        label = DemoNavDest.Saved.label,
        badgeText = if (showBadges) LiuliNavBarDefaults.formatBadgeText(128) else null,
        icon = { NavBookmarkIcon(it, filled = false) },
        selectedIcon = { NavBookmarkIcon(it, filled = true) },
      ),
      LiuliNavItem(
        key = DemoNavDest.Profile,
        label = DemoNavDest.Profile.label,
        icon = { NavUserIcon(it, filled = false) },
        selectedIcon = { NavUserIcon(it, filled = true) },
      ),
    )
  }

  val activeItems = remember(allItems, itemCount) { allItems.take(itemCount) }
  val resolvedDest = remember(activeItems, selectedDest) {
    if (activeItems.any { it.key == selectedDest }) selectedDest else activeItems.first().key
  }

  // 1. Hero Stage: interactive floating LiuliNavBar with crystal scrub lens & trailing pill
  LiuliHeroStageCard(
    backdropKind = heroBackdrop,
    onBackdropChange = { heroBackdrop = it },
    caption = "Drag horizontally to scrub through the crystal glass lens · re-tap active tab for onReselect",
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      val pillBg = if (heroBackdrop == LiuliStageBackdrop.Aurora || colors.isDark) {
        Color.White.copy(alpha = 0.14f)
      } else {
        Color.Black.copy(alpha = 0.06f)
      }
      val statusInk = if (heroBackdrop == LiuliStageBackdrop.Aurora) Color.White else colors.inkPrimary

      Box(
        modifier = Modifier
          .clip(ContinuousRoundedCornerShape.Capsule)
          .background(pillBg)
          .padding(horizontal = 14.dp, vertical = 6.dp),
      ) {
        BasicText(
          text = buildString {
            append("Active: ")
            append(resolvedDest.label)
            if (reselectCount > 0) {
              append(" · Reselected ×")
              append(reselectCount)
            }
          },
          style = TextStyle(
            color = statusInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
          ),
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(68.dp),
        contentAlignment = Alignment.Center,
      ) {
        LiuliNavBar(
          items = activeItems,
          selectedKey = resolvedDest,
          onSelect = { dest ->
            selectedDest = dest
            collapsed = false
          },
          onReselect = { dest ->
            reselectCount++
            if (dest == DemoNavDest.Inbox && unreadCount > 0) {
              unreadCount = 0
              ctx.onShowToast("Inbox cleared via onReselect", LiuliToastKind.Success)
            } else {
              ctx.onShowToast("Reselected ${dest.label} (scroll to top)", LiuliToastKind.Info)
            }
          },
          visible = visible,
          collapsed = collapsed,
          onExpand = { collapsed = false },
          applySystemInsets = false,
          trailingAction = if (showTrailingAction) {
            {
              LiuliIconButton(
                size = LiuliNavBarDefaults.CapsuleHeight,
                style = LiuliNavBarDefaults.style(),
                onClick = {
                  unreadCount = (unreadCount + 1).coerceAtMost(120)
                  ctx.onShowToast("Trailing action: +1 unread ($unreadCount)", LiuliToastKind.Info)
                },
              ) {
                CatalogIcon(
                  imageVector = CatalogIcons.Plus,
                  tint = colors.inkPrimary,
                  size = 20.dp,
                )
              }
            }
          } else {
            null
          },
        )
      }
    }
  }

  // 2. Interactive Playground
  LiuliPlaygroundCard {
    LiuliPlaygroundOptionRow(
      label = "Destinations",
      options = countOptions,
      selected = itemCount,
      labelOf = { "$it Tabs" },
      onSelect = { itemCount = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Badges & Dot",
      checked = showBadges,
      onCheckedChange = {
        showBadges = it
        if (it && unreadCount == 0) unreadCount = 12
      },
    )
    LiuliPlaygroundSwitchRow(
      label = "Collapsed Pill",
      checked = collapsed,
      onCheckedChange = { collapsed = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Visible (Enter / Exit)",
      checked = visible,
      onCheckedChange = { visible = it },
    )
    LiuliPlaygroundSwitchRow(
      label = "Trailing Action Pill",
      checked = showTrailingAction,
      onCheckedChange = { showTrailingAction = it },
    )
  }

  // 3. Navigation 3–Style Multi-BackStack & Sub-Page Visibility
  LiuliDetailSection(
    title = "Multi-BackStack & Sub-Page Pattern",
    subtitle = "Each top-level key preserves its own backstack. Pushing a detail route hides LiuliNavBar smoothly via `visible`.",
  ) {
    MultiBackStackDemo(ctx)
  }
}

private enum class StackTab(val label: String, val rootTitle: String) {
  Feed("Feed", "For You"),
  Explore("Explore", "Discover"),
  Inbox("Inbox", "Activity"),
}

@Composable
private fun MultiBackStackDemo(ctx: LiuliDetailContext) {
  val colors = LiuliTheme.colors
  var activeTab by remember { mutableStateOf(StackTab.Feed) }
  val backStacks = remember {
    mutableStateMapOf(
      StackTab.Feed to listOf(StackTab.Feed.rootTitle),
      StackTab.Explore to listOf(StackTab.Explore.rootTitle),
      StackTab.Inbox to listOf(StackTab.Inbox.rootTitle),
    )
  }

  val currentStack = backStacks[activeTab] ?: listOf(activeTab.rootTitle)
  val isAtTopLevel = currentStack.size == 1

  val stackItems = remember {
    listOf(
      LiuliNavItem(
        key = StackTab.Feed,
        label = StackTab.Feed.label,
        icon = { NavHomeIcon(it, filled = false) },
        selectedIcon = { NavHomeIcon(it, filled = true) },
      ),
      LiuliNavItem(
        key = StackTab.Explore,
        label = StackTab.Explore.label,
        icon = { NavCompassIcon(it, filled = false) },
        selectedIcon = { NavCompassIcon(it, filled = true) },
      ),
      LiuliNavItem(
        key = StackTab.Inbox,
        label = StackTab.Inbox.label,
        badgeText = "2",
        icon = { NavBellIcon(it, filled = false) },
        selectedIcon = { NavBellIcon(it, filled = true) },
      ),
    )
  }

  val cardBg = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f)

  LiuliSpecimenStage(backdropKind = LiuliStageBackdrop.Grid, minHeight = 232.dp) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(ContinuousRoundedCornerShape(20.dp))
          .background(cardBg)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
              text = currentStack.last(),
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              ),
            )
            BasicText(
              text = "Stack: ${currentStack.joinToString(" / ")}",
              style = TextStyle(
                color = colors.inkSecondary,
                fontSize = 11.sp,
              ),
            )
          }
          BasicText(
            text = if (isAtTopLevel) "Top-Level" else "Detail",
            style = TextStyle(
              color = if (isAtTopLevel) colors.accentBlue else colors.accentCoral,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiuliButton(
            text = "Push Detail",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Sm,
            onClick = {
              val nextDepth = currentStack.size
              backStacks[activeTab] = currentStack + "Detail #$nextDepth"
            },
          )
          LiuliButton(
            text = "Pop Back",
            material = LiuliButtonMaterial.Clear,
            size = LiuliButtonSize.Sm,
            enabled = !isAtTopLevel,
            onClick = {
              if (currentStack.size > 1) {
                backStacks[activeTab] = currentStack.dropLast(1)
              }
            },
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(66.dp),
        contentAlignment = Alignment.Center,
      ) {
        LiuliNavBar(
          items = stackItems,
          selectedKey = activeTab,
          onSelect = { activeTab = it },
          onReselect = { tab ->
            ctx.onShowToast("${tab.label}: already at root", LiuliToastKind.Info)
          },
          visible = isAtTopLevel,
          applySystemInsets = false,
        )
      }
    }
  }
}

@Composable
private fun NavHomeIcon(tint: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val path = Path().apply {
      moveTo(3.5f * s, 10.6f * s)
      lineTo(12f * s, 3.6f * s)
      lineTo(20.5f * s, 10.6f * s)
      lineTo(20.5f * s, 19.5f * s)
      quadraticBezierTo(20.5f * s, 21f * s, 19f * s, 21f * s)
      lineTo(5f * s, 21f * s)
      quadraticBezierTo(3.5f * s, 21f * s, 3.5f * s, 19.5f * s)
      close()
    }
    if (filled) {
      drawPath(path, color = tint, style = Fill)
    }
    drawPath(path, color = tint, style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun NavCompassIcon(tint: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    drawCircle(
      color = tint,
      radius = 8.8f * s,
      center = Offset(12f * s, 12f * s),
      style = Stroke(width = 1.9f * s),
    )
    val needle = Path().apply {
      moveTo(15.8f * s, 8.2f * s)
      lineTo(13.8f * s, 13.8f * s)
      lineTo(8.2f * s, 15.8f * s)
      lineTo(10.2f * s, 10.2f * s)
      close()
    }
    if (filled) {
      drawPath(needle, color = tint, style = Fill)
    } else {
      drawPath(needle, color = tint, style = Stroke(width = 1.7f * s, join = StrokeJoin.Round))
    }
  }
}

@Composable
private fun NavBellIcon(tint: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val bell = Path().apply {
      moveTo(6.2f * s, 10f * s)
      cubicTo(6.2f * s, 6.4f * s, 8.7f * s, 3.8f * s, 12f * s, 3.8f * s)
      cubicTo(15.3f * s, 3.8f * s, 17.8f * s, 6.4f * s, 17.8f * s, 10f * s)
      lineTo(17.8f * s, 14.2f * s)
      lineTo(19.6f * s, 17f * s)
      lineTo(4.4f * s, 17f * s)
      lineTo(6.2f * s, 14.2f * s)
      close()
    }
    if (filled) {
      drawPath(bell, color = tint, style = Fill)
    }
    drawPath(bell, color = tint, style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(
      color = tint,
      start = Offset(9.8f * s, 20.2f * s),
      end = Offset(14.2f * s, 20.2f * s),
      strokeWidth = 2.0f * s,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
private fun NavBookmarkIcon(tint: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val bookmark = Path().apply {
      moveTo(6f * s, 3.8f * s)
      lineTo(18f * s, 3.8f * s)
      lineTo(18f * s, 20.4f * s)
      lineTo(12f * s, 16.2f * s)
      lineTo(6f * s, 20.4f * s)
      close()
    }
    if (filled) {
      drawPath(bookmark, color = tint, style = Fill)
    }
    drawPath(bookmark, color = tint, style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun NavUserIcon(tint: Color, filled: Boolean) {
  Canvas(modifier = Modifier.size(18.dp)) {
    val s = size.minDimension / 24f
    val headCenter = Offset(12f * s, 8.2f * s)
    if (filled) {
      drawCircle(color = tint, radius = 3.8f * s, center = headCenter)
    } else {
      drawCircle(color = tint, radius = 3.8f * s, center = headCenter, style = Stroke(width = 1.9f * s))
    }
    val shoulders = Path().apply {
      moveTo(5f * s, 20.2f * s)
      cubicTo(5f * s, 16.2f * s, 8.1f * s, 14.2f * s, 12f * s, 14.2f * s)
      cubicTo(15.9f * s, 14.2f * s, 19f * s, 16.2f * s, 19f * s, 20.2f * s)
      if (filled) close()
    }
    if (filled) {
      drawPath(shoulders, color = tint, style = Fill)
    }
    drawPath(shoulders, color = tint, style = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

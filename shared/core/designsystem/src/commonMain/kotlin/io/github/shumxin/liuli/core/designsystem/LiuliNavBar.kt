package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliDampedSpring
import io.github.shumxin.liuli.core.motion.LiuliEngineSprings
import io.github.shumxin.liuli.core.motion.LiuliSpringParams
import io.github.shumxin.liuli.core.motion.LiuliSprings
import io.github.shumxin.liuli.core.optics.liuliSupportsRealtimeShaders
import io.github.shumxin.liuli.core.optics.liuliTabsLensEffect
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Geometry tokens, default glass styling, and pure state helpers for [LiuliNavBar].
 */
object LiuliNavBarDefaults {
  /**
   * Bottom content padding to add on top of the navigation-bar inset: 14dp bottom margin +
   * 56dp capsule + 14dp top margin + 16dp breathing clearance above the capsule's top edge.
   */
  val ContentBottomPadding: Dp = 100.dp

  /** Standard height of the floating Liquid Glass navigation capsule and detached action pill. */
  val CapsuleHeight: Dp = 56.dp

  /** Default frosted Liquid Glass style tuned for floating bottom navigation bars. */
  val Style: LiuliStyle = LiuliStyle.Regular.copy(
    rimStyle = LiuliRimStyle.Field,
    scrimOpacity = 0.22f,
    shadowElevation = 14.dp,
  )

  /**
   * Theme-aware Liquid Glass style for [LiuliNavBar].
   * Light mode raises frosted diffusion (`0.44f`) so dark/saturated backdrops (photos, Aurora)
   * stay translucent while guaranteeing high contrast for dark charcoal & blue labels.
   */
  @Composable
  fun style(isDark: Boolean = LiuliTheme.colors.isDark): LiuliStyle = LiuliStyle.Regular.copy(
    rimStyle = LiuliRimStyle.Field,
    scrimOpacity = if (isDark) 0.16f else 0.44f,
    shadowElevation = 14.dp,
  )

  /**
   * Theme-aware color tokens for [LiuliNavBar] calibrated for both light plain/grid surfaces
   * and dark/saturated photographic or Aurora backdrops.
   */
  @Composable
  fun colors(
    selectedIconColor: Color = LiuliTheme.colors.accentBlue,
    selectedTextColor: Color = LiuliTheme.colors.accentBlue,
    unselectedIconColor: Color = if (LiuliTheme.colors.isDark) Color(0xBDFFFFFF) else Color(0xD9111318),
    unselectedTextColor: Color = if (LiuliTheme.colors.isDark) Color(0xB3FFFFFF) else Color(0xCC111318),
    indicatorColor: Color = if (LiuliTheme.colors.isDark) Color.White.copy(alpha = 0.21f) else Color.White.copy(alpha = 0.86f),
    indicatorBorderColor: Color = if (LiuliTheme.colors.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.08f),
    capsuleTintColor: Color = if (LiuliTheme.colors.isDark) Color.Transparent else Color(0x100F172A),
  ): LiuliNavBarColors = LiuliNavBarColors(
    selectedIconColor = selectedIconColor,
    selectedTextColor = selectedTextColor,
    unselectedIconColor = unselectedIconColor,
    unselectedTextColor = unselectedTextColor,
    indicatorColor = indicatorColor,
    indicatorBorderColor = indicatorBorderColor,
    capsuleTintColor = capsuleTintColor,
  )

  /**
   * Formats a numeric unread/notification counter into a compact badge string.
   * Returns `null` for non-positive counts and `"$maxCount+"` when exceeding [maxCount].
   */
  fun formatBadgeText(count: Int, maxCount: Int = 99): String? = when {
    count <= 0 -> null
    count > maxCount -> "${maxCount}+"
    else -> count.toString()
  }

  /**
   * Resolves [selectedKey] against [items], falling back to `0` when [items] is non-empty
   * and `-1` when [items] is empty.
   */
  fun <K> resolveSelectedIndex(items: List<LiuliNavItem<K>>, selectedKey: K): Int {
    if (items.isEmpty()) return -1
    val idx = items.indexOfFirst { it.key == selectedKey }
    return if (idx >= 0) idx else 0
  }

  /**
   * Maps a horizontal pointer coordinate inside a capsule of width [widthPx] into a continuous
   * tab index in `[0f, (itemCount - 1).coerceAtLeast(0)]`.
   */
  fun resolveScrubIndex(pointerX: Float, widthPx: Float, itemCount: Int): Float {
    if (itemCount <= 1 || widthPx <= 0f) return 0f
    val tabWidth = widthPx / itemCount.toFloat()
    return ((pointerX / tabWidth) - 0.5f).coerceIn(0f, (itemCount - 1).toFloat())
  }

  /**
   * Snaps a continuous scrub position to the nearest valid item index.
   */
  fun snapScrubIndex(scrubPosition: Float, itemCount: Int): Int {
    if (itemCount <= 0) return -1
    return scrubPosition.roundToInt().coerceIn(0, itemCount - 1)
  }
}

/**
 * Semantic foreground and active-indicator color tokens for [LiuliNavBar].
 */
@Immutable
data class LiuliNavBarColors(
  val selectedIconColor: Color,
  val selectedTextColor: Color,
  val unselectedIconColor: Color,
  val unselectedTextColor: Color,
  val indicatorColor: Color,
  val indicatorBorderColor: Color,
  val capsuleTintColor: Color,
)

/**
 * Strongly-typed top-level destination descriptor for [LiuliNavBar].
 *
 * The generic [key] type pairs cleanly with Android Navigation 3 `NavKey` / multi-backstack
 * topologies, Kotlin sealed hierarchies, enums, or simple `Int` / `String` routes across
 * both Android and HarmonyOS.
 */
@Immutable
data class LiuliNavItem<out K>(
  val key: K,
  val label: String,
  val badgeText: String? = null,
  val showBadgeDot: Boolean = false,
  val glyph: String = "",
  val contentDescription: String? = null,
  val icon: (@Composable (tint: Color) -> Unit)? = null,
  val selectedIcon: (@Composable (tint: Color) -> Unit)? = null,
)

/**
 * Tracks scroll-driven collapse/expand state for [LiuliNavBar],
 * mirroring iOS 26 `UITabBarMinimizeBehaviorOnScrollDown`.
 */
@Stable
class LiuliNavBarCollapseState(
  initialCollapsed: Boolean = false,
  private val collapseThresholdPx: Float = 18f,
) {
  var isCollapsed by mutableStateOf(initialCollapsed)

  fun expand() {
    isCollapsed = false
  }

  fun collapse() {
    isCollapsed = true
  }

  val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
      if (available.y < -collapseThresholdPx) {
        isCollapsed = true
      } else if (available.y > collapseThresholdPx) {
        isCollapsed = false
      }
      return Offset.Zero
    }
  }
}

@Composable
fun rememberLiuliNavBarCollapseState(
  initialCollapsed: Boolean = false,
): LiuliNavBarCollapseState = remember { LiuliNavBarCollapseState(initialCollapsed) }

private val NavBadgeRed = Color(0xFFFF3B30)
private const val NAV_LENS_SWELL_W = 0.04f
private const val NAV_LENS_SWELL_H = 0.04f
private val NavTapSlideSpring = LiuliSpringParams(omega = 16f, zeta = 0.92f)
private val NavScrubSettleSpring = LiuliSpringParams(omega = 26f, zeta = 0.995f)
private val NavLensPressSpring = LiuliSpringParams(omega = 18f, zeta = 0.95f)

/**
 * Floating Liquid Glass bottom navigation bar (`LiuliNavBar`).
 *
 * Designed for Android-idiomatic bottom navigation and Navigation 3 multi-backstack topologies
 * while running identically across Android (AGSL) and HarmonyOS (Skiko SkSL):
 * - 56dp floating Liquid Glass capsule + optional detached circular [trailingAction] pill.
 * - Crystal-clear magnifying Liquid Glass selection lens (`liuliTabsLensEffect`) during
 *   horizontal finger scrubbing and tab switches, settling seamlessly into a crisp resting pill.
 * - Strongly-typed generic [selectedKey] with dedicated [onReselect] callback for scroll-to-top
 *   or pop-to-root when re-tapping the active destination.
 * - Dual [LiuliNavItem.icon] / [LiuliNavItem.selectedIcon] slots plus compact badge dot & count pill.
 * - Smooth [visible] enter/exit transition for hiding on nested detail routes.
 * - Optional scroll-velocity [collapsed] circular active-destination pill.
 * - Set [applySystemInsets] to `false` when embedding inside an inline preview stage or card.
 */
@Composable
fun <K> LiuliNavBar(
  items: List<LiuliNavItem<K>>,
  selectedKey: K,
  onSelect: (K) -> Unit,
  modifier: Modifier = Modifier,
  onReselect: ((K) -> Unit)? = null,
  visible: Boolean = true,
  collapsed: Boolean = false,
  onExpand: () -> Unit = {},
  applySystemInsets: Boolean = true,
  style: LiuliStyle = LiuliNavBarDefaults.style(),
  navColors: LiuliNavBarColors = LiuliNavBarDefaults.colors(),
  backdrop: LiuliBackdropState? = null,
  trailingAction: (@Composable () -> Unit)? = null,
) {
  if (items.isEmpty()) return

  val a11y = LiuliTheme.accessibility

  AnimatedVisibility(
    visible = visible,
    enter = if (a11y.reduceMotion) {
      EnterTransition.None
    } else {
      slideInVertically(
        animationSpec = tween(durationMillis = 280),
        initialOffsetY = { fullHeight -> (fullHeight * 0.85f).roundToInt() },
      ) + fadeIn(animationSpec = tween(durationMillis = 220))
    },
    exit = if (a11y.reduceMotion) {
      ExitTransition.None
    } else {
      slideOutVertically(
        animationSpec = tween(durationMillis = 220),
        targetOffsetY = { fullHeight -> (fullHeight * 0.85f).roundToInt() },
      ) + fadeOut(animationSpec = tween(durationMillis = 160))
    },
  ) {
    LiuliNavBarContent(
      items = items,
      selectedKey = selectedKey,
      onSelect = onSelect,
      onReselect = onReselect,
      modifier = modifier,
      collapsed = collapsed,
      onExpand = onExpand,
      applySystemInsets = applySystemInsets,
      style = style,
      navColors = navColors,
      backdrop = backdrop,
      trailingAction = trailingAction,
    )
  }
}

@Composable
private fun <K> LiuliNavBarContent(
  items: List<LiuliNavItem<K>>,
  selectedKey: K,
  onSelect: (K) -> Unit,
  onReselect: ((K) -> Unit)?,
  modifier: Modifier,
  collapsed: Boolean,
  onExpand: () -> Unit,
  applySystemInsets: Boolean,
  style: LiuliStyle,
  navColors: LiuliNavBarColors,
  backdrop: LiuliBackdropState?,
  trailingAction: (@Composable () -> Unit)?,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val capsuleHeight = LiuliNavBarDefaults.CapsuleHeight
  val density = LocalDensity.current

  val selectedIndex = LiuliNavBarDefaults.resolveSelectedIndex(items, selectedKey)
  val currentItems by rememberUpdatedState(items)
  val currentSelectedIndex by rememberUpdatedState(selectedIndex)
  val currentOnSelect by rememberUpdatedState(onSelect)
  val currentOnReselect by rememberUpdatedState(onReselect)
  val currentReduceMotion by rememberUpdatedState(a11y.reduceMotion)

  val collapseFraction by animateFloatAsState(
    targetValue = if (collapsed) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) snap() else LiuliSprings.TabCollapse,
    label = "navBarCollapse",
  )

  // Spring physics for the traveling / scrubbing crystal glass lens
  val lensIndexSpring = remember { LiuliDampedSpring(selectedIndex.toFloat()) }
  val lensPressSpring = remember { LiuliDampedSpring(0f) }

  var isScrubbing by remember { mutableStateOf(false) }
  var isPointerDown by remember { mutableStateOf(false) }
  var settleFromScrub by remember { mutableStateOf(false) }
  var optimisticIndex by remember { mutableStateOf<Int?>(null) }
  var scrubPosition by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
  var lensActive by remember { mutableStateOf(false) }
  var landingGlow by remember { mutableFloatStateOf(0f) }
  var frameTick by remember { mutableIntStateOf(0) }
  var lastSyncedIndex by remember { mutableIntStateOf(selectedIndex) }
  var innerLayerSize by remember { mutableStateOf(IntSize.Zero) }

  // External or tap-driven selection change triggers smooth glass travel
  LaunchedEffect(selectedIndex, items.size, a11y.reduceMotion, collapsed) {
    val clamped = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    if (a11y.reduceMotion || collapsed) {
      lensIndexSpring.snapTo(clamped.toFloat())
      lensPressSpring.snapTo(0f)
      landingGlow = 0f
      optimisticIndex = null
      settleFromScrub = false
      lensActive = false
      lastSyncedIndex = clamped
      return@LaunchedEffect
    }
    if (optimisticIndex == clamped) {
      optimisticIndex = null
      lastSyncedIndex = clamped
      return@LaunchedEffect
    }
    if (clamped != lastSyncedIndex) {
      optimisticIndex = null
      settleFromScrub = false
      if (!lensActive) {
        lensIndexSpring.snapTo(lastSyncedIndex.toFloat())
        lensPressSpring.snapTo(0.20f)
      }
      lensActive = true
      lastSyncedIndex = clamped
    }
  }

  // Frame-synced spring loop while scrubbing, pressed, or traveling between tabs.
  // Keyed only on `(lensActive, reduceMotion)` so lifting a finger never cancels/restarts the loop.
  LaunchedEffect(lensActive, a11y.reduceMotion) {
    if (!lensActive) return@LaunchedEffect
    if (a11y.reduceMotion) {
      lensIndexSpring.snapTo(currentSelectedIndex.toFloat())
      lensPressSpring.snapTo(0f)
      landingGlow = 0f
      optimisticIndex = null
      settleFromScrub = false
      lensActive = false
      return@LaunchedEffect
    }

    var lastNanos = 0L
    var wasTraveling = false
    while (true) {
      val keepRunning = withFrameNanos { frameNanos ->
        val dt = if (lastNanos == 0L) 1f / 60f else ((frameNanos - lastNanos) / 1e9f).coerceIn(0.001f, 0.05f)
        lastNanos = frameNanos

        val effectiveTarget = optimisticIndex ?: currentSelectedIndex
        val targetIdx = if (isScrubbing) scrubPosition else effectiveTarget.toFloat()
        val slideSpec = when {
          isScrubbing -> LiuliEngineSprings.Drag
          settleFromScrub -> NavScrubSettleSpring
          else -> NavTapSlideSpring
        }
        val mIdx = lensIndexSpring.step(targetIdx, slideSpec, dt)

        val dist = abs(lensIndexSpring.value - targetIdx)
        val traveling = !isScrubbing && !settleFromScrub && dist > 0.04f
        if (wasTraveling && !traveling) {
          landingGlow = 0.85f
        }
        wasTraveling = traveling

        val open = isPointerDown || isScrubbing || traveling
        val mPress = lensPressSpring.step(if (open) 1f else 0f, NavLensPressSpring, dt)

        if (landingGlow > 0.004f) {
          landingGlow = (landingGlow - dt * 3.8f).coerceAtLeast(0f)
        } else {
          landingGlow = 0f
        }

        val moving = mIdx || mPress || landingGlow > 0.004f
        if (!moving && !isPointerDown && !isScrubbing) {
          lensIndexSpring.snapTo(effectiveTarget.toFloat())
          lensPressSpring.snapTo(0f)
          optimisticIndex = null
          settleFromScrub = false
          lensActive = false
          frameTick++
          return@withFrameNanos false
        }

        frameTick++
        true
      }
      if (!keepRunning) break
    }
  }

  val bottomBarInsets = WindowInsets.navigationBars
    .union(WindowInsets.displayCutout)
    .union(LocalLiuliPlatformSystemInsets.current)
    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

  val outerModifier = modifier
    .fillMaxWidth()
    .then(if (applySystemInsets) Modifier.windowInsetsPadding(bottomBarInsets) else Modifier)
    .padding(
      horizontal = if (applySystemInsets) 20.dp else 4.dp,
      vertical = if (applySystemInsets) 14.dp else 4.dp,
    )

  Row(
    modifier = outerModifier,
    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .weight(1f, fill = !collapsed)
        .height(capsuleHeight),
      contentAlignment = Alignment.CenterStart,
    ) {
      val fullWidth = maxWidth
      val targetWidth = fullWidth + (capsuleHeight - fullWidth) * collapseFraction
      val touchSlopPx = with(density) { 6.dp.toPx() }

      LiuliSurface(
        modifier = Modifier
          .width(targetWidth.coerceAtLeast(capsuleHeight))
          .fillMaxHeight()
          .selectableGroup()
          .pointerInput(items.size, collapsed) {
            if (collapsed) return@pointerInput
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
              val downX = down.position.x
              val count = currentItems.size
              if (count <= 0) return@awaitEachGesture
              val hitIdx = LiuliNavBarDefaults.snapScrubIndex(
                LiuliNavBarDefaults.resolveScrubIndex(downX, size.width.toFloat(), count),
                count,
              )

              var moved = false
              settleFromScrub = false
              isPointerDown = true
              if (!currentReduceMotion) {
                if (hitIdx == currentSelectedIndex) {
                  if (!lensActive) {
                    lensIndexSpring.snapTo(currentSelectedIndex.toFloat())
                  }
                  lensActive = true
                }
              }

              var pointerUp = false
              var lastX = downX
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                  pointerUp = true
                  lastX = change.position.x
                  break
                }
                if (change.isConsumed) break

                val x = change.position.x
                lastX = x
                if (!moved && abs(x - downX) >= touchSlopPx) {
                  moved = true
                  settleFromScrub = false
                  isScrubbing = true
                  scrubPosition = LiuliNavBarDefaults.resolveScrubIndex(x, size.width.toFloat(), count)
                  if (!currentReduceMotion) {
                    if (!lensActive) {
                      lensIndexSpring.snapTo(currentSelectedIndex.toFloat())
                    }
                    lensActive = true
                  }
                  change.consume()
                } else if (moved) {
                  scrubPosition = LiuliNavBarDefaults.resolveScrubIndex(x, size.width.toFloat(), count)
                  change.consume()
                }
              }

              isPointerDown = false
              if (moved) {
                val snapped = if (pointerUp) {
                  LiuliNavBarDefaults.snapScrubIndex(scrubPosition, count)
                } else {
                  currentSelectedIndex
                }
                // Lock optimistic target & zero momentum BEFORE clearing `isScrubbing` so the
                // physics loop never pulls backward toward the stale `currentSelectedIndex`!
                lensIndexSpring.value = lensIndexSpring.value.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
                lensIndexSpring.velocity = 0f
                settleFromScrub = true
                if (snapped in currentItems.indices) {
                  optimisticIndex = snapped
                }
                isScrubbing = false
                if (pointerUp && snapped in currentItems.indices && snapped != currentSelectedIndex) {
                  lastSyncedIndex = snapped
                  currentOnSelect(currentItems[snapped].key)
                }
              } else if (pointerUp) {
                val tapped = LiuliNavBarDefaults.snapScrubIndex(
                  LiuliNavBarDefaults.resolveScrubIndex(lastX, size.width.toFloat(), count),
                  count,
                )
                if (tapped in currentItems.indices) {
                  if (tapped != currentSelectedIndex) {
                    if (!currentReduceMotion) {
                      if (!lensActive) {
                        lensIndexSpring.snapTo(currentSelectedIndex.toFloat())
                        lensPressSpring.snapTo(0.20f)
                      }
                      lensActive = true
                    }
                    settleFromScrub = false
                    optimisticIndex = tapped
                    lastSyncedIndex = tapped
                    currentOnSelect(currentItems[tapped].key)
                  } else {
                    if (!currentReduceMotion) {
                      landingGlow = 0.85f
                      lensActive = true
                    }
                    currentOnReselect?.invoke(currentItems[tapped].key)
                  }
                }
              }
            }
          },
        shape = LiuliTheme.shapes.capsule,
        style = style,
        backdrop = backdrop,
      ) {
        if (collapseFraction > 0.7f) {
          val active = items[selectedIndex.coerceIn(0, items.lastIndex)]
          Box(
            modifier = Modifier
              .fillMaxSize()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onExpand,
              )
              .semantics {
                contentDescription = active.contentDescription ?: active.label
              },
            contentAlignment = Alignment.Center,
          ) {
            NavItemGlyphWithBadge(
              item = active,
              active = true,
              tint = navColors.selectedIconColor,
              isDark = colors.isDark,
            )
          }
        } else {
          val inset = 4.dp
          val insetPx = with(density) { inset.toPx() }
          val innerWidth = (targetWidth - inset * 2).coerceAtLeast(1.dp)
          val tabWidth = innerWidth / items.size
          val tabWidthPx = with(density) { tabWidth.toPx() }
          val pillHeightPx = with(density) { (capsuleHeight - inset * 2).toPx() }
          val maxIdxF = (items.size - 1).coerceAtLeast(0).toFloat()
          val baseHalfW = (tabWidthPx * 0.5f).coerceAtLeast(4f)
          val baseHalfH = (pillHeightPx * 0.5f).coerceAtLeast(4f)
          val fullWidthPx = with(density) { targetWidth.coerceAtLeast(capsuleHeight).toPx() }
          val lensCenterY = with(density) { (capsuleHeight * 0.5f).toPx() }

          val supportsRealtime = liuliSupportsRealtimeShaders()
          val canDrawCrystalLens = lensActive && !a11y.reduceMotion
          val agslLensEnabled = canDrawCrystalLens &&
            supportsRealtime &&
            innerLayerSize.width > 0 &&
            innerLayerSize.height > 0

          fun readPressClamped(): Float {
            frameTick
            return if (lensActive) lensPressSpring.value.coerceIn(0f, 1f) else 0f
          }

          fun readLensIdx(): Float {
            frameTick
            return (if (lensActive) lensIndexSpring.value else selectedIndex.toFloat())
              .coerceIn(0f, maxIdxF)
          }

          fun readSwollenHalfW(): Float = baseHalfW * (1f + NAV_LENS_SWELL_W * readPressClamped())
          fun readSwollenHalfH(): Float = baseHalfH * (1f + NAV_LENS_SWELL_H * readPressClamped())
          fun readLensCenterX(): Float {
            val sHalfW = readSwollenHalfW()
            val minCx = (insetPx + sHalfW).coerceAtMost(fullWidthPx * 0.5f)
            val maxCx = (fullWidthPx - insetPx - sHalfW).coerceAtLeast(minCx)
            return (insetPx + (readLensIdx() + 0.5f) * tabWidthPx).coerceIn(minCx, maxCx)
          }

          Box(
            modifier = Modifier
              .fillMaxSize()
              .clip(CircleShape)
              .then(
                if (navColors.capsuleTintColor.alpha > 0.005f) {
                  Modifier.background(navColors.capsuleTintColor)
                } else {
                  Modifier
                },
              ),
          ) {
            // Layer 1 (behind shader): luminous elevated resting selection capsule.
            // Deferring spring reads into offset/graphicsLayer keeps scrubbing at 0 recompositions/frame.
            Box(
              modifier = Modifier
                .offset {
                  IntOffset(
                    x = (insetPx + readLensIdx() * tabWidthPx).roundToInt(),
                    y = insetPx.roundToInt(),
                  )
                }
                .size(width = tabWidth, height = capsuleHeight - inset * 2)
                .graphicsLayer {
                  alpha = (1f - readPressClamped() * 1.15f).coerceIn(0f, 1f)
                }
                .clip(CircleShape)
                .background(navColors.indicatorColor)
                .border(
                  width = 0.5.dp,
                  color = navColors.indicatorBorderColor,
                  shape = CircleShape,
                ),
            )

            // Layer 2: icons, labels, and crystal magnifying lens (shadowScale = 0f keeps edges clean)
            Box(
              modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { innerLayerSize = it }
                .liuliTabsLensEffect(
                  enabled = agslLensEnabled,
                  lensCenterX = { readLensCenterX() },
                  lensCenterY = { lensCenterY },
                  lensHalfWidth = { readSwollenHalfW() },
                  lensHalfHeight = { readSwollenHalfH() },
                  lensRadius = { min(readSwollenHalfW(), readSwollenHalfH()) },
                  pressProgress = { readPressClamped() },
                  strength = {
                    val p = readPressClamped()
                    if (p > 0.01f) (p * 3.5f).coerceIn(0f, 1f) else 0f
                  },
                  highlightColor = Color.Transparent,
                  isDark = colors.isDark,
                  landingGlow = {
                    frameTick
                    landingGlow
                  },
                  magnify = 0.06f,
                  transparentLens = true,
                  bendScale = 0.28f,
                  shadowScale = 0f,
                ),
            ) {
              // Fallback crystal glass rim for devices without realtime AGSL / SkSL shaders
              if (canDrawCrystalLens && !supportsRealtime) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val p = readPressClamped()
                  if (p <= 0.01f) return@Canvas
                  val sHalfW = baseHalfW * (1f + NAV_LENS_SWELL_W * p)
                  val sHalfH = baseHalfH * (1f + NAV_LENS_SWELL_H * p)
                  val minCx = (insetPx + sHalfW).coerceAtMost(fullWidthPx * 0.5f)
                  val maxCx = (fullWidthPx - insetPx - sHalfW).coerceAtLeast(minCx)
                  val lcx = (insetPx + (readLensIdx() + 0.5f) * tabWidthPx).coerceIn(minCx, maxCx)
                  val lr = min(sHalfW, sHalfH)
                  val left = lcx - sHalfW
                  val top = lensCenterY - sHalfH
                  val lensSize = Size(sHalfW * 2f, sHalfH * 2f)
                  val corner = CornerRadius(lr, lr)
                  drawRoundRect(
                    color = Color.White.copy(alpha = (if (colors.isDark) 0.14f else 0.36f) * p),
                    topLeft = Offset(left, top),
                    size = lensSize,
                    cornerRadius = corner,
                  )
                  drawRoundRect(
                    brush = Brush.linearGradient(
                      colors = listOf(
                        Color.White.copy(alpha = 0.82f * p),
                        Color.White.copy(alpha = 0.18f * p),
                        Color.White.copy(alpha = 0.54f * p),
                      ),
                      start = Offset(left, top),
                      end = Offset(left + lensSize.width, top + lensSize.height),
                    ),
                    topLeft = Offset(left, top),
                    size = lensSize,
                    cornerRadius = corner,
                    style = Stroke(width = 1.5f),
                  )
                }
              }

              // Navigation items row
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = inset),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                items.forEachIndexed { index, item ->
                  val active = index == selectedIndex
                  val a11yLabel = item.contentDescription ?: buildString {
                    append(item.label)
                    if (!item.badgeText.isNullOrBlank()) {
                      append(", ")
                      append(item.badgeText)
                    } else if (item.showBadgeDot) {
                      append(", notification")
                    }
                  }
                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight()
                      .semantics(mergeDescendants = true) {
                        role = Role.Tab
                        selected = active
                        contentDescription = a11yLabel
                      },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                  ) {
                    val iconTint = if (active) navColors.selectedIconColor else navColors.unselectedIconColor
                    val textColor = if (active) navColors.selectedTextColor else navColors.unselectedTextColor
                    NavItemGlyphWithBadge(
                      item = item,
                      active = active,
                      tint = iconTint,
                      isDark = colors.isDark,
                    )
                    BasicText(
                      text = item.label,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      style = TextStyle(
                        color = textColor,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        shadow = liuliTextShadow(),
                      ),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    if (trailingAction != null) {
      trailingAction()
    }
  }
}

@Composable
private fun <K> NavItemGlyphWithBadge(
  item: LiuliNavItem<K>,
  active: Boolean,
  tint: Color,
  isDark: Boolean,
) {
  val activeIconSlot = if (active) (item.selectedIcon ?: item.icon) else item.icon
  val badgeBorderColor = if (isDark) {
    Color.Black.copy(alpha = 0.42f)
  } else {
    Color.White.copy(alpha = 0.88f)
  }

  Box(
    modifier = Modifier.size(22.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (activeIconSlot != null) {
      activeIconSlot.invoke(tint)
    } else {
      BasicText(
        text = item.glyph,
        style = TextStyle(
          color = tint,
          fontSize = 16.sp,
          fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        ),
      )
    }

    val badge = item.badgeText?.takeIf { it.isNotBlank() }
    if (badge != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .wrapContentSize(unbounded = true)
          .offset(x = 8.dp, y = (-4).dp)
          .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
          .clip(CircleShape)
          .background(NavBadgeRed)
          .border(width = 1.dp, color = badgeBorderColor, shape = CircleShape)
          .padding(horizontal = 3.5.dp),
        contentAlignment = Alignment.Center,
      ) {
        BasicText(
          text = badge,
          maxLines = 1,
          softWrap = false,
          style = TextStyle(
            color = Color.White,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
        )
      }
    } else if (item.showBadgeDot) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = 3.dp, y = (-1).dp)
          .size(7.dp)
          .clip(CircleShape)
          .background(NavBadgeRed)
          .border(width = 1.dp, color = badgeBorderColor, shape = CircleShape),
      )
    }
  }
}

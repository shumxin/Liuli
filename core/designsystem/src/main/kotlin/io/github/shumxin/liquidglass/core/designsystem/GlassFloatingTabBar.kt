package io.github.shumxin.liquidglass.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liquidglass.core.backdrop.GlassBackdropState
import io.github.shumxin.liquidglass.core.model.GlassRimStyle
import io.github.shumxin.liquidglass.core.model.GlassStyle
import io.github.shumxin.liquidglass.core.motion.GlassSprings
import kotlin.math.roundToInt

@Immutable
data class GlassTabItem(
  val label: String,
  val badgeText: String? = null,
  val glyph: String,
)

/**
 * Tracks scroll-driven collapse/expand state for [GlassFloatingTabBar],
 * mirroring iOS 26 `UITabBarMinimizeBehaviorOnScrollDown`.
 */
@Stable
class GlassTabBarCollapseState(
  initialCollapsed: Boolean = false,
) {
  var isCollapsed by mutableStateOf(initialCollapsed)

  val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
      if (available.y < -18f) {
        isCollapsed = true
      } else if (available.y > 18f) {
        isCollapsed = false
      }
      return Offset.Zero
    }
  }
}

@Composable
fun rememberGlassTabBarCollapseState(
  initialCollapsed: Boolean = false,
): GlassTabBarCollapseState = remember { GlassTabBarCollapseState(initialCollapsed) }

/**
 * Floating Liquid Glass Tab Bar modeled on iOS 26 + `XHSNative` + `glisse`:
 * - 56dp floating capsule + optional detached circular trailing action pill (`10.dp` gap).
 * - Sliding translucent selection lens supporting continuous horizontal finger scrubbing
 *   (lifts & scales `1.06x` during drag, springs to nearest tab on release).
 * - Optional scroll-velocity collapse to a compact circular active-tab pill (`dampingRatio=0.86`).
 */
@Composable
fun GlassFloatingTabBar(
  items: List<GlassTabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  collapsed: Boolean = false,
  onExpand: () -> Unit = {},
  style: GlassStyle = GlassStyle.Regular.copy(
    rimStyle = GlassRimStyle.Field,
    scrimOpacity = 0.14f,
    shadowElevation = 14.dp,
  ),
  backdrop: GlassBackdropState? = null,
  trailingAction: (@Composable () -> Unit)? = null,
) {
  if (items.isEmpty()) return

  val colors = LiquidGlassTheme.colors
  val a11y = LiquidGlassTheme.accessibility
  val capsuleHeight = 56.dp

  val collapseFraction by animateFloatAsState(
    targetValue = if (collapsed) 1f else 0f,
    animationSpec = if (a11y.reduceMotion) androidx.compose.animation.core.snap() else GlassSprings.TabCollapse,
    label = "tabCollapse",
  )

  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPosition by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

  val targetLensIndex = if (isScrubbing) scrubPosition else selectedIndex.toFloat()
  val animatedLensIndex by animateFloatAsState(
    targetValue = targetLensIndex,
    animationSpec = when {
      a11y.reduceMotion -> androidx.compose.animation.core.snap()
      isScrubbing -> GlassSprings.TabLensDrag
      else -> GlassSprings.TabLensRest
    },
    label = "tabLensIndex",
  )
  val lensScale by animateFloatAsState(
    targetValue = if (isScrubbing && !a11y.reduceMotion) 1.06f else 1f,
    animationSpec = GlassSprings.Lift,
    label = "tabLensScale",
  )

  Row(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 14.dp),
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
      val density = LocalDensity.current

      GlassSurface(
        modifier = Modifier
          .width(targetWidth.coerceAtLeast(capsuleHeight))
          .fillMaxHeight()
          .pointerInput(items.size, collapsed) {
            if (collapsed) return@pointerInput
            detectHorizontalDragGestures(
              onDragStart = { offset ->
                isScrubbing = true
                val tabW = size.width.toFloat() / items.size.coerceAtLeast(1)
                scrubPosition = ((offset.x / tabW) - 0.5f)
                  .coerceIn(0f, (items.size - 1).toFloat())
              },
              onDragEnd = {
                val snapped = scrubPosition.roundToInt().coerceIn(0, items.lastIndex)
                isScrubbing = false
                onSelect(snapped)
              },
              onDragCancel = {
                isScrubbing = false
              },
              onHorizontalDrag = { change, _ ->
                val tabW = size.width.toFloat() / items.size.coerceAtLeast(1)
                scrubPosition = ((change.position.x / tabW) - 0.5f)
                  .coerceIn(0f, (items.size - 1).toFloat())
              },
            )
          },
        shape = LiquidGlassTheme.shapes.capsule,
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
              ),
            contentAlignment = Alignment.Center,
          ) {
            BasicText(
              text = active.glyph,
              style = TextStyle(
                color = colors.accentBlue,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
              ),
            )
          }
        } else {
          val inset = 4.dp
          val innerWidth = (targetWidth - inset * 2).coerceAtLeast(1.dp)
          val tabWidth = innerWidth / items.size
          val tabWidthPx = with(density) { tabWidth.toPx() }
          val insetPx = with(density) { inset.toPx() }
          val lensFill = if (colors.isDark) {
            Color.White.copy(alpha = if (isScrubbing) 0.24f else 0.16f)
          } else {
            Color.Black.copy(alpha = if (isScrubbing) 0.13f else 0.08f)
          }

          // Sliding selection lens
          Box(
            modifier = Modifier
              .offset {
                IntOffset(
                  x = (insetPx + animatedLensIndex * tabWidthPx).roundToInt(),
                  y = insetPx.roundToInt(),
                )
              }
              .size(width = tabWidth, height = capsuleHeight - inset * 2)
              .graphicsLayer {
                scaleX = lensScale
                scaleY = lensScale
              }
              .clip(LiquidGlassTheme.shapes.capsule)
              .background(lensFill),
          )

          // Tab items
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = inset),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            items.forEachIndexed { index, item ->
              val active = index == selectedIndex
              Column(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Tab,
                    onClick = { onSelect(index) },
                  ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                BasicText(
                  text = item.glyph,
                  style = TextStyle(
                    color = if (active) colors.accentBlue else colors.inkSecondary,
                    fontSize = 16.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  ),
                )
                BasicText(
                  text = item.label,
                  style = TextStyle(
                    color = if (active) colors.inkPrimary else colors.inkSecondary,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    shadow = glassTextShadow(),
                  ),
                )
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

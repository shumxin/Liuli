package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape

/**
 * Scroll-reactive collapsing Liquid Glass top app bar.
 *
 * Transitions smoothly from an expanded large-title header (`collapseProgress = 0f`) to a compact
 * floating Liuli capsule (`collapseProgress = 1f`), paired with [LiuliScrollEdgeEffect].
 */
@Composable
fun LiuliCollapsingTopAppBar(
  title: String,
  collapseProgress: () -> Float,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  backdrop: LiuliBackdropState? = null,
  navigationIcon: (@Composable () -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val colors = LiuliTheme.colors
  val p = collapseProgress().coerceIn(0f, 1f)
  val topBarInsets = WindowInsets.statusBars
    .union(WindowInsets.displayCutout)
    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
  val statusBarTop = topBarInsets.asPaddingValues().calculateTopPadding()

  Box(modifier = modifier.fillMaxWidth()) {
    LiuliScrollEdgeEffect(
      scrollProgress = collapseProgress,
      edge = LiuliScrollEdge.Top,
      height = statusBarTop + (94f - 14f * p).dp,
    )

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(topBarInsets)
        .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (navigationIcon != null) {
          navigationIcon()
        }

        LiuliSurface(
          modifier = Modifier
            .weight(1f)
            .height(46.dp),
          shape = LiuliTheme.shapes.capsule,
          style = LiuliStyle.Regular.copy(
            rimStyle = LiuliRimStyle.Field,
            shadowElevation = (6 + 4 * p).dp,
          ),
          backdrop = backdrop,
          contentAlignment = Alignment.CenterStart,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            BasicText(
              text = title,
              modifier = Modifier.graphicsLayer { alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f) },
              style = TextStyle(
                color = colors.inkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                shadow = liuliTextShadow(),
              ),
            )
            if (subtitle != null) {
              BasicText(
                text = subtitle,
                style = TextStyle(
                  color = colors.inkSecondary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  shadow = liuliTextShadow(),
                ),
              )
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          content = actions,
        )
      }

      val expandedHeight = ((1f - p) * 38f).dp
      if (expandedHeight > 1.dp) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(expandedHeight)
            .padding(start = 6.dp, top = 4.dp)
            .graphicsLayer {
              alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
              translationY = -p * 12f
            },
          contentAlignment = Alignment.CenterStart,
        ) {
          BasicText(
            text = title,
            style = TextStyle(
              color = colors.inkPrimary,
              fontSize = 26.sp,
              fontWeight = FontWeight.Bold,
              shadow = liuliTextShadow(),
            ),
          )
        }
      }
    }
  }
}

/**
 * Floating capsule Liquid Glass search bar with clear trigger and subtle focus ring.
 */
@Composable
fun LiuliSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  placeholder: String = "Search components...",
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  var focused by remember { mutableStateOf(false) }

  LiuliSurface(
    modifier = modifier
      .fillMaxWidth()
      .height(46.dp)
      .then(
        if (focused) {
          Modifier.border(
            width = 1.dp,
            color = colors.inkPrimary.copy(alpha = 0.38f),
            shape = LiuliTheme.shapes.capsule,
          )
        } else {
          Modifier
        }
      ),
    shape = LiuliTheme.shapes.capsule,
    style = LiuliStyle.Control.copy(
      scrimOpacity = if (colors.isDark) 0.18f else 0.22f,
      rimStyle = LiuliRimStyle.Field,
      shadowElevation = 8.dp,
    ),
    backdrop = backdrop,
    contentAlignment = Alignment.CenterStart,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      BasicText(
        text = "⌕",
        style = TextStyle(
          color = colors.inkSecondary,
          fontSize = 18.sp,
          fontWeight = FontWeight.SemiBold,
        ),
      )

      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          BasicText(
            text = placeholder,
            style = TextStyle(
              color = colors.inkTertiary,
              fontSize = 14.sp,
            ),
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChange,
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
          textStyle = TextStyle(
            color = colors.inkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
          ),
          cursorBrush = SolidColor(colors.accentBlue),
        )
      }

      if (query.isNotEmpty()) {
        BasicText(
          text = "✕",
          modifier = Modifier
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              role = Role.Button,
              onClick = { onQueryChange("") },
            )
            .padding(4.dp),
          style = TextStyle(
            color = colors.inkSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          ),
        )
      }
    }
  }
}

/**
 * Pure optical configuration & size token helpers for [LiuliFloatingToolbar], [LiuliFab], and [LiuliActionBar].
 */
object LiuliToolbarDefaults {
  const val DefaultClearTint: Float = 0.60f

  /** Inner tactile item height leaving concentric `4dp` top/bottom margin inside the glass capsule. */
  fun itemHeight(size: LiuliButtonSize): Dp = (size.height - 8.dp).coerceAtLeast(24.dp)

  /** Inner capsule horizontal padding around toolbar items. */
  fun barHorizontalPadding(size: LiuliButtonSize): Dp = when (size) {
    LiuliButtonSize.Sm -> 4.dp
    LiuliButtonSize.Md -> 5.dp
    LiuliButtonSize.Lg, LiuliButtonSize.Xl -> 6.dp
  }

  /** Resolves high-contrast ink over a tinted or clear glass body. */
  fun resolveInkColor(
    material: LiuliButtonMaterial,
    containerColor: Color,
    isDark: Boolean,
    override: Color = Color.Unspecified,
  ): Color = when {
    override != Color.Unspecified -> override
    material == LiuliButtonMaterial.Tinted -> {
      val fill = if (containerColor != Color.Unspecified) containerColor else Color.White
      if (fill.luminance() > 0.58f) Color(0xFF171717) else Color.White
    }
    isDark -> Color.White
    else -> Color(0xFF171717)
  }
}

@Immutable
internal data class LiuliToolbarConfig(
  val size: LiuliButtonSize = LiuliButtonSize.Lg,
  val contentColor: Color = Color(0xFF171717),
  val enabled: Boolean = true,
  val interactiveState: LiuliInteractiveState? = null,
)

private val LocalLiuliToolbarConfig = compositionLocalOf { LiuliToolbarConfig() }

/**
 * Floating single-body Liquid Glass capsule toolbar (`BAR`).
 *
 * Follows the Liquid Glass single-body law ("the bar is the glass, its items are plain"):
 * renders one unified refractive capsule using [resolveLiuliButtonStyle] optics (`Clear` refracting
 * live backdrop or sculpted 3D `Tinted`), aligned to the standard `32 / 40 / 48 dp` row scale,
 * with whole-body press swell, anchored glow, and live `COHESION` neighbor merging when placed
 * beside a [LiuliFab] inside a [LiuliButtonGroup].
 *
 * Place plain [LiuliToolbarItem] and [LiuliToolbarDivider] controls inside [content] rather than
 * nested glass buttons.
 */
@Composable
fun LiuliFloatingToolbar(
  modifier: Modifier = Modifier,
  size: LiuliButtonSize = LiuliButtonSize.Lg,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  tint: Float = LiuliToolbarDefaults.DefaultClearTint,
  containerColor: Color = Color.Unspecified,
  contentColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  enabled: Boolean = true,
  pull: Boolean = true,
  backdrop: LiuliBackdropState? = null,
  contentPadding: PaddingValues = PaddingValues(
    horizontal = LiuliToolbarDefaults.barHorizontalPadding(size),
    vertical = 4.dp,
  ),
  content: @Composable RowScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val density = LocalDensity.current
  val interactiveState = rememberLiuliInteractiveState()
  val cohesionGroup = LocalLiuliCohesionGroup.current
  val memberKey = remember { Any() }

  val resolvedContainer = when {
    material == LiuliButtonMaterial.Clear -> containerColor
    containerColor != Color.Unspecified -> containerColor
    colors.isDark -> Color(0xFF1F2229)
    else -> Color.White
  }
  val resolvedBorder = when {
    borderColor != Color.Unspecified -> borderColor
    material == LiuliButtonMaterial.Tinted && resolvedContainer == Color.White && !colors.isDark ->
      Color.Black.copy(alpha = 0.10f)
    else -> Color.Unspecified
  }
  val resolvedInk = LiuliToolbarDefaults.resolveInkColor(
    material = material,
    containerColor = resolvedContainer,
    isDark = colors.isDark,
    override = contentColor,
  )
  val style = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = resolvedContainer,
    borderColor = resolvedBorder,
    enabled = enabled,
  )

  val shape = LiuliTheme.shapes.capsule
  val (neighbors, cohesionPx) = cohesionGroup?.resolveNeighborsAndSoftness(memberKey)
    ?: (emptyList<LiuliNeighbor>() to 0f)

  val config = remember(size, resolvedInk, enabled, interactiveState) {
    LiuliToolbarConfig(
      size = size,
      contentColor = resolvedInk,
      enabled = enabled,
      interactiveState = interactiveState,
    )
  }

  LiuliSurface(
    modifier = modifier
      .height(size.height)
      .alpha(if (enabled) 1f else 0.42f)
      .onGloballyPositioned { coords ->
        if (cohesionGroup != null) {
          val rect = coords.boundsInParent()
          val rPx = shape.resolveRadiusPx(rect.size, density)
          val prev = cohesionGroup.members[memberKey]
          if (prev == null || prev.restRect != rect || prev.cornerPx != rPx) {
            cohesionGroup.members[memberKey] = LiuliCohesionMember(rect, rPx) { interactiveState.stretch }
          }
        }
      }
      .liuliInteractiveFeedback(
        state = interactiveState,
        enabled = enabled,
        accessibility = a11y,
        pressScale = 1.08f,
        enableDragSquish = pull,
      ),
    shape = shape,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionPx,
    contentAlignment = Alignment.Center,
  ) {
    CompositionLocalProvider(LocalLiuliToolbarConfig provides config) {
      Row(
        modifier = Modifier.padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
      )
    }
  }
}

/**
 * Plain tactile action item inside a [LiuliFloatingToolbar] or [LiuliActionBar].
 *
 * Matches `GlassButtonGroupItem`: carries no glass layer and no background fill of its own
 * ("the glass answers for the whole group"). Pressing any item swells the enclosing glass capsule
 * and sweeps an anchored white `LIGHT` + spreading `GLOW` wave outward from the exact touch point.
 */
@Composable
fun LiuliToolbarItem(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: (@Composable (Color) -> Unit)? = null,
  label: String? = null,
  selected: Boolean = false,
  enabled: Boolean = true,
  contentDescription: String? = label,
) {
  val cfg = LocalLiuliToolbarConfig.current
  val a11y = LiuliTheme.accessibility
  val effectiveEnabled = cfg.enabled && enabled
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val pressScale by animateFloatAsState(
    targetValue = if (isPressed && effectiveEnabled && !a11y.reduceMotion) 0.94f else 1f,
    animationSpec = tween(90),
    label = "toolbarItemScale",
  )

  val itemHeight = LiuliToolbarDefaults.itemHeight(cfg.size)
  val hasLabel = !label.isNullOrEmpty()
  val hPad = if (hasLabel) 10.dp else 0.dp

  Row(
    modifier = modifier
      .height(itemHeight)
      .defaultMinSize(minWidth = itemHeight)
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .alpha(if (effectiveEnabled) 1f else 0.38f)
      .clip(ContinuousRoundedCornerShape.Capsule)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = effectiveEnabled,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = hPad)
      .semantics {
        if (contentDescription != null) {
          this.contentDescription = contentDescription
        }
        this.selected = selected
      },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (icon != null) {
      Box(
        modifier = Modifier.size(cfg.size.iconSize),
        contentAlignment = Alignment.Center,
      ) {
        icon(cfg.contentColor)
      }
    }
    if (hasLabel) {
      if (icon != null) Spacer(Modifier.width((cfg.size.contentGap - 2.dp).coerceAtLeast(4.dp)))
      BasicText(
        text = label!!,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
          color = cfg.contentColor,
          fontSize = cfg.size.fontSize,
          fontWeight = FontWeight.SemiBold,
        ),
      )
    }
  }
}

/**
 * Subtle vertical hairline divider between action clusters inside a [LiuliFloatingToolbar].
 */
@Composable
fun LiuliToolbarDivider(modifier: Modifier = Modifier) {
  val cfg = LocalLiuliToolbarConfig.current
  Box(
    modifier = modifier
      .padding(horizontal = 3.dp)
      .width(1.dp)
      .height((cfg.size.iconSize + 2.dp).coerceAtLeast(14.dp))
      .background(cfg.contentColor.copy(alpha = 0.18f)),
  )
}

/**
 * Sculpted Liquid Glass Floating Action Button (circular icon or extended icon + label).
 *
 * Uses [resolveLiuliButtonStyle] (`LiuliButtonMaterial.Tinted` by default for crisp 3D bevel-thinned
 * tinted glass, or `Clear` for refractive glass), matches the `32 / 40 / 48 / 64 dp` row scale
 * (`Lg = 48.dp` by default so it aligns flush beside a `48.dp` [LiuliFloatingToolbar]), and
 * supports Hold & Pull gel stretch + live `COHESION` neighbor merging.
 */
@Composable
fun LiuliFab(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: (@Composable (Color) -> Unit)? = null,
  label: String? = null,
  size: LiuliButtonSize = LiuliButtonSize.Lg,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Tinted,
  tint: Float = LiuliToolbarDefaults.DefaultClearTint,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  contentColor: Color = Color.Unspecified,
  enabled: Boolean = true,
  pull: Boolean = true,
  backdrop: LiuliBackdropState? = null,
  contentDescription: String? = label,
) {
  val colors = LiuliTheme.colors
  val resolvedContainer = if (material == LiuliButtonMaterial.Tinted) accentColor else Color.Unspecified
  val resolvedInk = LiuliToolbarDefaults.resolveInkColor(
    material = material,
    containerColor = resolvedContainer,
    isDark = colors.isDark,
    override = contentColor,
  )
  val style = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = resolvedContainer,
    enabled = enabled,
  )
  val hasLabel = !label.isNullOrEmpty()

  LiuliButton(
    onClick = onClick,
    modifier = modifier
      .then(if (hasLabel) Modifier else Modifier.size(size.height))
      .semantics {
        if (contentDescription != null) {
          this.contentDescription = contentDescription
        }
      },
    enabled = enabled,
    pull = pull,
    size = size,
    style = style,
    backdrop = backdrop,
    contentPadding = if (hasLabel) {
      PaddingValues(horizontal = size.horizontalPadding - 2.dp, vertical = 0.dp)
    } else {
      PaddingValues(0.dp)
    },
  ) {
    if (icon != null) {
      Box(
        modifier = Modifier.size(size.iconSize + 2.dp),
        contentAlignment = Alignment.Center,
      ) {
        icon(resolvedInk)
      }
    }
    if (hasLabel) {
      BasicText(
        text = label!!,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
          color = resolvedInk,
          fontSize = size.fontSize,
          fontWeight = FontWeight.SemiBold,
        ),
      )
    }
  }
}

/**
 * Convenience string-glyph overload of [LiuliFab] preserved for legacy callers.
 */
@Composable
fun LiuliFab(
  onClick: () -> Unit,
  glyph: String,
  modifier: Modifier = Modifier,
  label: String? = null,
  size: LiuliButtonSize = LiuliButtonSize.Lg,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Tinted,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  backdrop: LiuliBackdropState? = null,
) {
  LiuliFab(
    onClick = onClick,
    modifier = modifier,
    icon = { ink ->
      BasicText(
        text = glyph,
        style = TextStyle(
          color = ink,
          fontSize = if (size == LiuliButtonSize.Sm) 15.sp else 19.sp,
          fontWeight = FontWeight.SemiBold,
        ),
      )
    },
    label = label,
    size = size,
    material = material,
    accentColor = accentColor,
    backdrop = backdrop,
    contentDescription = label ?: glyph,
  )
}

/**
 * Responsive split-capsule Liquid Glass bottom engagement bar.
 *
 * Uses unified [resolveLiuliButtonStyle] optics (`Clear` with `tint = 0.60f` by default) on both
 * the left quick-composer capsule and the right engagement cluster (`10.dp` gap, `48.dp` height),
 * gracefully collapsing the left capsule to a `48.dp` circular icon button on narrow widths.
 */
@Composable
fun LiuliActionBar(
  inputPlaceholder: String,
  onInputClick: () -> Unit,
  modifier: Modifier = Modifier,
  material: LiuliButtonMaterial = LiuliButtonMaterial.Clear,
  tint: Float = LiuliToolbarDefaults.DefaultClearTint,
  containerColor: Color = Color.Unspecified,
  backdrop: LiuliBackdropState? = null,
  actions: @Composable RowScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val a11y = LiuliTheme.accessibility
  val resolvedContainer = when {
    material == LiuliButtonMaterial.Clear -> containerColor
    containerColor != Color.Unspecified -> containerColor
    colors.isDark -> Color(0xFF1F2229)
    else -> Color.White
  }
  val resolvedInk = LiuliToolbarDefaults.resolveInkColor(
    material = material,
    containerColor = resolvedContainer,
    isDark = colors.isDark,
  )
  val barStyle = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = resolvedContainer,
    borderColor = if (material == LiuliButtonMaterial.Tinted && resolvedContainer == Color.White && !colors.isDark) {
      Color.Black.copy(alpha = 0.10f)
    } else {
      Color.Unspecified
    },
  )

  val leftInteractive = rememberLiuliInteractiveState()
  val rightInteractive = rememberLiuliInteractiveState()

  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val compactLeft = maxWidth < 260.dp

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Left quick-input capsule (collapses cleanly to 48dp circle on narrow widths)
      LiuliSurface(
        modifier = if (compactLeft) {
          Modifier.size(LiuliButtonSize.Lg.height)
        } else {
          Modifier
            .weight(1f)
            .height(LiuliButtonSize.Lg.height)
        }
          .liuliInteractiveFeedback(
            state = leftInteractive,
            accessibility = a11y,
            pressScale = 1.08f,
            enableDragSquish = false,
          )
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onInputClick,
          ),
        shape = LiuliTheme.shapes.capsule,
        style = barStyle,
        backdrop = backdrop,
        interactiveState = leftInteractive,
        contentAlignment = if (compactLeft) Alignment.Center else Alignment.CenterStart,
      ) {
        if (compactLeft) {
          ActionBarPencilIcon(color = resolvedInk)
        } else {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ActionBarPencilIcon(color = resolvedInk.copy(alpha = 0.68f))
            BasicText(
              text = inputPlaceholder,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(
                color = resolvedInk.copy(alpha = 0.68f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
              ),
            )
          }
        }
      }

      // Right engagement cluster capsule
      val rightConfig = remember(resolvedInk, rightInteractive) {
        LiuliToolbarConfig(
          size = LiuliButtonSize.Lg,
          contentColor = resolvedInk,
          enabled = true,
          interactiveState = rightInteractive,
        )
      }
      LiuliSurface(
        modifier = Modifier
          .height(LiuliButtonSize.Lg.height)
          .liuliInteractiveFeedback(
            state = rightInteractive,
            accessibility = a11y,
            pressScale = 1.08f,
            enableDragSquish = false,
          ),
        shape = LiuliTheme.shapes.capsule,
        style = barStyle,
        backdrop = backdrop,
        interactiveState = rightInteractive,
        contentAlignment = Alignment.Center,
      ) {
        CompositionLocalProvider(LocalLiuliToolbarConfig provides rightConfig) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
          )
        }
      }
    }
  }
}

@Composable
private fun ActionBarPencilIcon(color: Color) {
  Canvas(modifier = Modifier.size(16.dp)) {
    val s = size.minDimension / 24f
    val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val body = Path().apply {
      moveTo(16.8f * s, 3.6f * s)
      lineTo(20.4f * s, 7.2f * s)
      lineTo(8.4f * s, 19.2f * s)
      lineTo(4f * s, 20f * s)
      lineTo(4.8f * s, 15.6f * s)
      close()
    }
    drawPath(body, color = color, style = stroke)
    drawLine(
      color = color,
      start = Offset(14.2f * s, 6.2f * s),
      end = Offset(17.8f * s, 9.8f * s),
      strokeWidth = 1.8f * s,
      cap = StrokeCap.Round,
    )
  }
}

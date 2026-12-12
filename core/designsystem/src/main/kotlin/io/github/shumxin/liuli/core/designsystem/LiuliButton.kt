package io.github.shumxin.liuli.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.model.LiuliNeighbor
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.GelStretch
import io.github.shumxin.liuli.core.motion.LiuliInteractiveState
import io.github.shumxin.liuli.core.motion.liuliInteractiveFeedback
import io.github.shumxin.liuli.core.motion.rememberLiuliInteractiveState
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlin.math.abs

/**
 * Glass material for [LiuliButton] / [LiuliIconButton], aligned with `liquid-glass` `GlassButton`:
 * - [Clear]: bends whatever lies behind it; [tint] (`0f..1f`, default `0.6f`) controls frost cover.
 * - [Tinted]: painted in its own solid container color with 20% bevel-edge thinning and full 3D lighting.
 */
enum class LiuliButtonMaterial {
  Clear,
  Tinted,
}

/**
 * Standard row-aligned button height & padding scale from `liquid-glass` (`32 / 40 / 48 / 64 dp`).
 * Per the design skill ("One height per row"), controls in the same row should share one size.
 */
enum class LiuliButtonSize(
  val height: Dp,
  val horizontalPadding: Dp,
  val contentGap: Dp,
  val fontSize: TextUnit,
  val iconSize: Dp,
) {
  Sm(height = 32.dp, horizontalPadding = 16.dp, contentGap = 6.dp, fontSize = 13.sp, iconSize = 14.dp),
  Md(height = 40.dp, horizontalPadding = 20.dp, contentGap = 8.dp, fontSize = 14.sp, iconSize = 16.dp),
  Lg(height = 48.dp, horizontalPadding = 24.dp, contentGap = 8.dp, fontSize = 15.sp, iconSize = 18.dp),
  Xl(height = 64.dp, horizontalPadding = 32.dp, contentGap = 10.dp, fontSize = 18.sp, iconSize = 20.dp),
}

/**
 * Icon placement relative to the label inside [LiuliButton]. Defaults to [End] per `GlassButton`.
 */
enum class LiuliIconPosition {
  Start,
  End,
}

internal data class LiuliCohesionMember(
  val restRect: Rect,
  val cornerPx: Float,
  val stretchProvider: () -> GelStretch,
)

/**
 * Shared COHESION registry enabling adjacent buttons inside a [LiuliButtonGroup] to compute
 * live smooth-min neighbor merging as one button is pulled toward another (default reach `6.dp`
 * per `COHESION.reachMax = 6` in `liquid-glass/engine.ts`).
 */
internal class LiuliCohesionGroupState(
  val cohesionRadiusPx: Float,
) {
  val members = mutableStateMapOf<Any, LiuliCohesionMember>()

  fun resolveNeighborsAndSoftness(selfKey: Any): Pair<List<LiuliNeighbor>, Float> {
    val self = members[selfKey] ?: return emptyList<LiuliNeighbor>() to 0f
    val selfStretch = self.stretchProvider()
    val selfCx = self.restRect.center.x + selfStretch.translationX
    val selfCy = self.restRect.center.y + selfStretch.translationY
    val selfHx = self.restRect.width * 0.5f * selfStretch.scaleX
    val selfHy = self.restRect.height * 0.5f * selfStretch.scaleY

    var maxSoftness = 0f
    val found = ArrayList<Pair<Float, LiuliNeighbor>>(4)

    for ((key, other) in members) {
      if (key == selfKey) continue
      val otherStretch = other.stretchProvider()
      val otherCx = other.restRect.center.x + otherStretch.translationX
      val otherCy = other.restRect.center.y + otherStretch.translationY
      val otherHx = other.restRect.width * 0.5f * otherStretch.scaleX
      val otherHy = other.restRect.height * 0.5f * otherStretch.scaleY

      val gap = maxOf(
        abs(otherCx - selfCx) - selfHx - otherHx,
        abs(otherCy - selfCy) - selfHy - otherHy,
      )
      if (cohesionRadiusPx > 0.5f && gap < cohesionRadiusPx) {
        val t = ((gap / cohesionRadiusPx - 0.5f) / 0.5f).coerceIn(0f, 1f)
        val smoothT = t * t * (3f - 2f * t)
        val k = cohesionRadiusPx * (1f - smoothT)
        if (k > 0.25f) {
          if (k > maxSoftness) maxSoftness = k
          found.add(
            gap to LiuliNeighbor(
              centerX = otherCx - selfCx,
              centerY = otherCy - selfCy,
              halfWidth = otherHx,
              halfHeight = otherHy,
              cornerRadius = other.cornerPx,
            )
          )
        }
      }
    }

    if (found.isEmpty()) return emptyList<LiuliNeighbor>() to 0f
    found.sortBy { it.first }
    return found.take(4).map { it.second } to maxSoftness
  }
}

internal val LocalLiuliCohesionGroup = compositionLocalOf<LiuliCohesionGroupState?> { null }

/**
 * Resolves a [LiuliStyle] calibrated to `liquid-glass` `GlassButton` for [material], [tint],
 * [containerColor], and optional [borderColor].
 */
@Composable
fun resolveLiuliButtonStyle(
  material: LiuliButtonMaterial,
  tint: Float = 0.6f,
  containerColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  borderWidth: Dp = 1.dp,
  surfaceColor: Color = LiuliTheme.colors.surfaceBase,
  enabled: Boolean = true,
): LiuliStyle {
  val colors = LiuliTheme.colors
  val clampedTint = tint.coerceIn(0f, 1f)
  return when (material) {
    LiuliButtonMaterial.Clear -> {
      val tintBase = if (containerColor != Color.Unspecified) {
        containerColor.copy(alpha = clampedTint)
      } else {
        val base = if (colors.isDark) Color.Black else Color.White
        base.copy(alpha = clampedTint)
      }
      LiuliStyle.Control.copy(
        isTintedMaterial = false,
        tintColor = tintBase,
        borderColor = borderColor,
        borderWidth = borderWidth,
        surfaceColor = surfaceColor,
        rimStyle = LiuliRimStyle.Field,
        interactive = enabled,
      )
    }

    LiuliButtonMaterial.Tinted -> {
      val fill = if (containerColor != Color.Unspecified) {
        containerColor
      } else {
        colors.accentBlue
      }
      LiuliStyle.Control.copy(
        isTintedMaterial = true,
        tintColor = fill.copy(alpha = fill.alpha.coerceAtLeast(0.95f)),
        borderColor = borderColor,
        borderWidth = borderWidth,
        surfaceColor = surfaceColor,
        rimStyle = LiuliRimStyle.Field,
        interactive = enabled,
      )
    }
  }
}

/**
 * Groups adjacent [LiuliButton] / [LiuliIconButton] controls with live `COHESION` smooth-min
 * edge merging. Per `liquid-glass`, buttons `10.dp` apart stay distinct at rest and smoothly
 * melt into one body when pulled within `6.dp` (`cohesionRadius`) of each other.
 */
@Composable
fun LiuliButtonGroup(
  modifier: Modifier = Modifier,
  spacing: Dp = 10.dp,
  cohesionRadius: Dp = 6.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val cohesionPx = with(LocalDensity.current) { cohesionRadius.toPx() }
  val groupState = remember(cohesionPx) { LiuliCohesionGroupState(cohesionPx) }

  CompositionLocalProvider(LocalLiuliCohesionGroup provides groupState) {
    Row(
      modifier = modifier,
      horizontalArrangement = Arrangement.spacedBy(spacing),
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )
  }
}

/**
 * Interactive Liquid Glass button with `liquid-glass`-calibrated 3D optics, tactile press `GLOW`,
 * anchored press `LIGHT`, Hold & Pull gel drag squish, and live neighbor `COHESION`.
 */
@Composable
fun LiuliButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  pull: Boolean = true,
  size: LiuliButtonSize = LiuliButtonSize.Md,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.capsule,
  style: LiuliStyle = LiuliStyle.Control,
  backdrop: LiuliBackdropState? = null,
  interactiveState: LiuliInteractiveState = rememberLiuliInteractiveState(),
  contentPadding: PaddingValues = PaddingValues(horizontal = size.horizontalPadding, vertical = 0.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val interactionSource = remember { MutableInteractionSource() }
  val cohesionGroup = LocalLiuliCohesionGroup.current
  val memberKey = remember { Any() }
  val density = LocalDensity.current

  val (neighbors, cohesionPx) = cohesionGroup?.resolveNeighborsAndSoftness(memberKey)
    ?: (emptyList<LiuliNeighbor>() to 0f)

  LiuliSurface(
    modifier = modifier
      .height(size.height)
      .defaultMinSize(minWidth = size.height)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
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
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      ),
    shape = shape,
    style = style.copy(interactive = enabled),
    backdrop = backdrop,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionPx,
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.padding(contentPadding),
      horizontalArrangement = Arrangement.spacedBy(size.contentGap, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
      content = content,
    )
  }
}

/**
 * Text & icon overload of [LiuliButton], directly matching `liquid-glass` `GlassButton` props:
 * [material] (`Clear` | `Tinted`), [size] (`Sm` | `Md` | `Lg` | `Xl`), [tint] (`0f..1f`),
 * [icon] + [iconPosition], [shape], [borderColor], [pull], [quick] tempo, and backwards-compatible
 * [primary] / [accentColor] shorthand.
 */
@Composable
fun LiuliButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  primary: Boolean = false,
  material: LiuliButtonMaterial = if (primary) LiuliButtonMaterial.Tinted else LiuliButtonMaterial.Clear,
  size: LiuliButtonSize = LiuliButtonSize.Md,
  tint: Float = 0.6f,
  pull: Boolean = true,
  animateTextSwap: Boolean = true,
  quick: Boolean = false,
  accentColor: Color = LiuliTheme.colors.accentBlue,
  contentColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.capsule,
  icon: (@Composable () -> Unit)? = null,
  iconPosition: LiuliIconPosition = LiuliIconPosition.End,
  backdrop: LiuliBackdropState? = null,
) {
  val colors = LiuliTheme.colors
  val interactiveState = rememberLiuliInteractiveState()
  var previousText by remember { mutableStateOf(text) }
  LaunchedEffect(text) {
    if (text != previousText) {
      previousText = text
      if (animateTextSwap) {
        interactiveState.pulse()
      }
    }
  }

  val style = resolveLiuliButtonStyle(
    material = material,
    tint = tint,
    containerColor = if (material == LiuliButtonMaterial.Tinted) accentColor else Color.Unspecified,
    borderColor = borderColor,
    enabled = enabled,
  )

  val resolvedTextColor = when {
    contentColor != Color.Unspecified -> contentColor
    material == LiuliButtonMaterial.Tinted -> {
      if (accentColor.luminance() > 0.62f) Color(0xFF171717) else Color.White
    }
    else -> colors.inkPrimary
  }
  val darkTextShadow = material == LiuliButtonMaterial.Tinted && resolvedTextColor.luminance() > 0.5f
  val labelStyle = TextStyle(
    color = resolvedTextColor,
    fontSize = size.fontSize,
    fontWeight = FontWeight.SemiBold,
    shadow = if (material == LiuliButtonMaterial.Clear && tint < 0.35f) {
      liuliTextShadow(isDark = colors.isDark)
    } else if (darkTextShadow) {
      liuliTextShadow(isDark = true)
    } else {
      null
    },
  )

  LiuliButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    pull = pull,
    size = size,
    shape = shape,
    style = style,
    backdrop = backdrop,
    interactiveState = interactiveState,
  ) {
    if (icon != null && iconPosition == LiuliIconPosition.Start) {
      Box(
        modifier = Modifier.size(size.iconSize),
        contentAlignment = Alignment.Center,
      ) {
        icon()
      }
    }
    if (animateTextSwap) {
      LiuliTextSwap(text = text, style = labelStyle, quick = quick)
    } else {
      BasicText(text = text, style = labelStyle)
    }
    if (icon != null && iconPosition == LiuliIconPosition.End) {
      Box(
        modifier = Modifier.size(size.iconSize),
        contentAlignment = Alignment.Center,
      ) {
        icon()
      }
    }
  }
}

/**
 * Circular floating Liquid Glass icon button (supports `Clear` and `Tinted` materials,
 * live `COHESION`, Hold & Pull gel follow, and `0.40f` disabled state).
 */
@Composable
fun LiuliIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
  enabled: Boolean = true,
  pull: Boolean = true,
  material: LiuliButtonMaterial? = null,
  tint: Float = 0.6f,
  containerColor: Color = Color.Unspecified,
  borderColor: Color = Color.Unspecified,
  shape: ContinuousRoundedCornerShape = LiuliTheme.shapes.capsule,
  style: LiuliStyle = LiuliStyle.Control,
  backdrop: LiuliBackdropState? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val a11y = LiuliTheme.accessibility
  val interactiveState = rememberLiuliInteractiveState()
  val interactionSource = remember { MutableInteractionSource() }
  val cohesionGroup = LocalLiuliCohesionGroup.current
  val memberKey = remember { Any() }
  val density = LocalDensity.current

  val resolvedStyle = if (material != null) {
    resolveLiuliButtonStyle(
      material = material,
      tint = tint,
      containerColor = containerColor,
      borderColor = borderColor,
      enabled = enabled,
    )
  } else {
    style.copy(interactive = enabled)
  }

  val (neighbors, cohesionPx) = cohesionGroup?.resolveNeighborsAndSoftness(memberKey)
    ?: (emptyList<LiuliNeighbor>() to 0f)

  LiuliSurface(
    modifier = modifier
      .size(size)
      .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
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
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      ),
    shape = shape,
    style = resolvedStyle,
    backdrop = backdrop,
    interactiveState = interactiveState,
    neighbors = neighbors,
    cohesionRadiusPx = cohesionPx,
    contentAlignment = Alignment.Center,
    content = content,
  )
}

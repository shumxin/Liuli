package io.github.shumxin.liuli.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.LocalLiuliWindowBackdropState
import io.github.shumxin.liuli.core.model.LiuliRimStyle
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.motion.LiuliSprings
import io.github.shumxin.liuli.core.motion.rubberBand
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import io.github.shumxin.liuli.core.optics.LocalLiuliAccessibility
import io.github.shumxin.liuli.core.optics.LocalLiuliPerformanceMode
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Cross-window modal Liquid Glass bottom sheet.
 *
 * Features:
 * - Propagates theme, accessibility, performance mode, and host window backdrop cleanly.
 * - Rubber-band upward pull resistance (`rubberBand()`) and spring-settled swipe-to-dismiss.
 * - Automatically benefits from `vastAreaThresholdPx` refraction throttling so large sheets
 *   keep 60fps while preserving silky frost, native 1.0x rim highlight, and elevated drop shadow.
 */
@Composable
fun LiuliBottomSheet(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  title: String? = null,
  backdrop: LiuliBackdropState? = LocalLiuliWindowBackdropState.current,
  dismissOnClickOutside: Boolean = true,
  headerActions: (@Composable () -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LiuliTheme.colors
  val shapes = LiuliTheme.shapes
  val perfMode = LiuliTheme.performanceMode
  val a11y = LiuliTheme.accessibility
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current

  val dismissThresholdPx = with(density) { 120.dp.toPx() }
  val initialOffsetPx = with(density) { 420.dp.toPx() }
  val dragOffset = remember { Animatable(if (a11y.reduceMotion) 0f else initialOffsetPx) }
  var rawPull by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(a11y.reduceMotion) {
    if (a11y.reduceMotion) {
      dragOffset.snapTo(0f)
    } else {
      dragOffset.animateTo(0f, LiuliSprings.TabCollapse)
    }
  }

  fun animateDismiss() {
    if (a11y.reduceMotion) {
      onDismissRequest()
    } else {
      scope.launch {
        dragOffset.animateTo(initialOffsetPx, LiuliSprings.TabCollapse)
        onDismissRequest()
      }
    }
  }

  Dialog(
    onDismissRequest = ::animateDismiss,
    properties = DialogProperties(
      dismissOnBackPress = true,
      dismissOnClickOutside = dismissOnClickOutside,
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    CompositionLocalProvider(
      LocalLiuliColors provides colors,
      LocalLiuliShapes provides shapes,
      LocalLiuliPerformanceMode provides perfMode,
      LocalLiuliAccessibility provides a11y,
      LocalLiuliBackdropState provides backdrop,
    ) {
      val sheetStyle = remember(colors.isDark) {
        LiuliStyle.Regular.copy(
          scrimOpacity = if (colors.isDark) 0.30f else 0.34f,
          rimStyle = LiuliRimStyle.Field,
          shadowElevation = 20.dp,
        )
      }
      val sheetShape = remember { ContinuousRoundedCornerShape(28.dp) }
      val scrimProgress = (1f - (dragOffset.value / initialOffsetPx).coerceIn(0f, 1f))

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.34f * scrimProgress))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = dismissOnClickOutside,
            onClick = ::animateDismiss,
          ),
        contentAlignment = Alignment.BottomCenter,
      ) {
        LiuliSurface(
          modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .navigationBarsPadding()
            .offset { IntOffset(0, dragOffset.value.roundToInt()) }
            .pointerInput(a11y.reduceMotion) {
              detectVerticalDragGestures(
                onDragStart = { rawPull = dragOffset.value },
                onDragEnd = {
                  if (dragOffset.value > dismissThresholdPx) {
                    animateDismiss()
                  } else {
                    scope.launch {
                      if (a11y.reduceMotion) {
                        dragOffset.snapTo(0f)
                      } else {
                        dragOffset.animateTo(0f, LiuliSprings.TabCollapse)
                      }
                    }
                  }
                },
                onDragCancel = {
                  scope.launch { dragOffset.animateTo(0f, LiuliSprings.TabCollapse) }
                },
                onVerticalDrag = { _, dragAmount ->
                  rawPull += dragAmount
                  val clamped = if (rawPull < 0f) {
                    rubberBand(rawPull, limit = 44f, coefficient = 0.55f)
                  } else {
                    rawPull
                  }
                  scope.launch { dragOffset.snapTo(clamped) }
                },
              )
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
            .graphicsLayer { clip = false },
          shape = sheetShape,
          style = sheetStyle,
          backdrop = backdrop,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 14.dp),
          ) {
            // Drag handle capsule
            Box(
              modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 38.dp, height = 4.dp)
                .clip(shapes.capsule)
                .background(colors.inkSecondary.copy(alpha = 0.45f)),
            )

            if (title != null || headerActions != null) {
              Spacer(Modifier.height(14.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (title != null) {
                  BasicText(
                    text = title,
                    style = TextStyle(
                      color = colors.inkPrimary,
                      fontSize = 18.sp,
                      fontWeight = FontWeight.Bold,
                      shadow = liuliTextShadow(),
                    ),
                  )
                }
                if (headerActions != null) {
                  headerActions()
                }
              }
            }

            Spacer(Modifier.height(14.dp))
            content()
            Spacer(Modifier.height(6.dp))
          }
        }
      }
    }
  }
}

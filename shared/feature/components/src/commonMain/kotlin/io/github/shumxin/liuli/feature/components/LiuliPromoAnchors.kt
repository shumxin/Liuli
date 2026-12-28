package io.github.shumxin.liuli.feature.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Lightweight window-coordinate registry used by the Catalog promo choreographer
 * to dispatch pixel-accurate 60Hz touch gestures without hardcoded screen fractions.
 */
object LiuliPromoAnchors {
  var enabled: Boolean = false
  private val bounds = mutableMapOf<String, Rect>()

  fun register(key: String, rect: Rect) {
    if (enabled && !rect.isEmpty) {
      bounds[key] = rect
    }
  }

  fun clearAll() {
    bounds.clear()
  }

  fun get(key: String): Rect? = bounds[key]
}

fun Modifier.liuliPromoAnchor(key: String): Modifier {
  if (!LiuliPromoAnchors.enabled) return this
  return onGloballyPositioned { coords ->
    if (LiuliPromoAnchors.enabled && coords.isAttached) {
      LiuliPromoAnchors.register(key, coords.boundsInWindow())
    }
  }
}

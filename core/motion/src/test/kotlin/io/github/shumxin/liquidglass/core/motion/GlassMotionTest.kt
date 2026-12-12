package io.github.shumxin.liquidglass.core.motion

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMotionTest {

  @Test
  fun rubberBand_isMonotonicSymmetricAndBounded() {
    val limit = 40f
    val small = rubberBand(10f, limit)
    val medium = rubberBand(50f, limit)
    val huge = rubberBand(5_000f, limit)

    assertTrue(small > 0f)
    assertTrue(medium > small)
    assertTrue(huge > medium)
    assertTrue(huge < limit)
    assertEquals(-medium, rubberBand(-50f, limit), 1e-4f)
    assertEquals(0f, rubberBand(0f, limit), 1e-6f)
  }

  @Test
  fun computeGelStretch_preservesAreaAndElongatesDominantAxis() {
    val base = 1.05f
    val horizontal = computeGelStretch(
      dragDelta = Offset(120f, 4f),
      widthPx = 240f,
      heightPx = 80f,
      baseScale = base,
    )
    assertTrue(horizontal.scaleX > horizontal.scaleY)
    assertEquals(base * base, horizontal.scaleX * horizontal.scaleY, 1e-4f)
    assertTrue(horizontal.translationX > 0f)

    val vertical = computeGelStretch(
      dragDelta = Offset(2f, -120f),
      widthPx = 240f,
      heightPx = 80f,
      baseScale = base,
    )
    assertTrue(vertical.scaleY > vertical.scaleX)
    assertEquals(base * base, vertical.scaleX * vertical.scaleY, 1e-4f)
    assertTrue(vertical.translationY < 0f)
    assertTrue(abs(vertical.translationX) < abs(vertical.translationY))
  }
}

package io.github.shumxin.liquidglass.core.backdrop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassBackdropCycleTest {

  private class FakeCoords(
    override val parentLayoutCoordinates: LayoutCoordinates? = null,
  ) : LayoutCoordinates {
    override val size: IntSize = IntSize(100, 100)
    override val providedAlignmentLines: Set<AlignmentLine> = emptySet()
    override val parentCoordinates: LayoutCoordinates? get() = parentLayoutCoordinates
    override val isAttached: Boolean = true
    override fun windowToLocal(relativeToWindow: Offset): Offset = relativeToWindow
    override fun localToWindow(relativeToLocal: Offset): Offset = relativeToLocal
    override fun localToRoot(relativeToLocal: Offset): Offset = relativeToLocal
    override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset): Offset = Offset.Zero
    override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean): Rect = Rect.Zero
    override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
  }

  @Test
  fun isSameOrDescendant_blocksSelfChildAndGrandchildCycles() {
    val root = FakeCoords()
    val source = FakeCoords(parentLayoutCoordinates = root)
    val child = FakeCoords(parentLayoutCoordinates = source)
    val grandchild = FakeCoords(parentLayoutCoordinates = child)
    val sibling = FakeCoords(parentLayoutCoordinates = root)

    assertTrue(isSameOrDescendant(child = source, ancestor = source))
    assertTrue(isSameOrDescendant(child = child, ancestor = source))
    assertTrue(isSameOrDescendant(child = grandchild, ancestor = source))
    assertFalse(isSameOrDescendant(child = sibling, ancestor = source))
    assertFalse(isSameOrDescendant(child = root, ancestor = source))
  }
}

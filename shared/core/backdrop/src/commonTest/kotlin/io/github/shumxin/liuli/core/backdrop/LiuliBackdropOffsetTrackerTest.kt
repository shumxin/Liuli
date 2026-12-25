package io.github.shumxin.liuli.core.backdrop

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame

class LiuliBackdropOffsetTrackerTest {

  private class MutableFakeCoords(
    override val parentLayoutCoordinates: LayoutCoordinates? = null,
    var rootPosition: Offset = Offset.Zero,
    var windowPosition: Offset = Offset.Zero,
    override var isAttached: Boolean = true,
  ) : LayoutCoordinates {
    override val size: IntSize = IntSize(100, 100)
    override val providedAlignmentLines: Set<AlignmentLine> = emptySet()
    override val parentCoordinates: LayoutCoordinates? get() = parentLayoutCoordinates
    override fun windowToLocal(relativeToWindow: Offset): Offset = relativeToWindow - windowPosition
    override fun localToWindow(relativeToLocal: Offset): Offset = windowPosition + relativeToLocal
    override fun localToRoot(relativeToLocal: Offset): Offset = rootPosition + relativeToLocal

    override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset): Offset {
      val other = sourceCoordinates as MutableFakeCoords
      return (other.rootPosition + relativeToSource) - rootPosition
    }

    override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean): Rect = Rect.Zero
    override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
  }

  private fun createRecordedBackdrop(source: MutableFakeCoords): LiuliBackdropState =
    LiuliBackdropState().apply {
      sourceCoordinates = source
      isRecorded = true
    }

  @Test
  fun pureConsumerReplacement_invalidatesOnlyWhenRoundedRelativeOffsetChanges() {
    val root = MutableFakeCoords()
    val source = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(0f, 0f))
    val consumer = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(300f, 800f))
    val backdrop = createRecordedBackdrop(source)

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(backdrop)

    tracker.onConsumerPositioned(consumer)
    assertEquals(0, invalidations)

    tracker.recordDrawnOffset(backdrop.offsetToConsumer(consumer))

    consumer.rootPosition = Offset(300.2f, 800.1f)
    tracker.onConsumerPositioned(consumer)
    assertEquals(0, invalidations)

    consumer.rootPosition = Offset(180f, 800f)
    tracker.onConsumerPositioned(consumer)
    assertEquals(1, invalidations)

    tracker.onConsumerPositioned(consumer)
    assertEquals(1, invalidations)
  }

  @Test
  fun nonBackdropConsumer_neverInvalidatesDuringScroll() {
    val root = MutableFakeCoords()
    val consumer = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(20f, 100f))

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(null)

    tracker.onConsumerPositioned(consumer)
    repeat(10) { step ->
      consumer.rootPosition = Offset(20f, 100f + step * 32f)
      tracker.onConsumerPositioned(consumer)
    }
    assertEquals(0, invalidations)
  }

  @Test
  fun sourceAndConsumerScrollingTogether_neverInvalidates() {
    val root = MutableFakeCoords()
    val source = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(16f, 200f))
    val consumer = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(40f, 248f))
    val backdrop = createRecordedBackdrop(source)

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(backdrop)
    tracker.onConsumerPositioned(consumer)
    tracker.recordDrawnOffset(backdrop.offsetToConsumer(consumer))

    repeat(10) { step ->
      val dy = (step + 1) * 45f
      source.rootPosition = Offset(16f, 200f - dy)
      consumer.rootPosition = Offset(40f, 248f - dy)
      backdrop.notifySourcePositionChanged()
      tracker.onConsumerPositioned(consumer)
    }
    assertEquals(0, invalidations)
  }

  @Test
  fun independentSourceMovement_reanchorsStationaryConsumerOnce() {
    val root = MutableFakeCoords()
    val source = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(0f, 0f))
    val consumer = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(120f, 400f))
    val backdrop = createRecordedBackdrop(source)

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(backdrop)
    tracker.onConsumerPositioned(consumer)
    tracker.recordDrawnOffset(backdrop.offsetToConsumer(consumer))

    source.rootPosition = Offset(0f, 80f)
    backdrop.notifySourcePositionChanged()
    assertEquals(1, invalidations)

    tracker.onConsumerPositioned(consumer)
    assertEquals(1, invalidations)

    tracker.detach()
    source.rootPosition = Offset(0f, 160f)
    backdrop.notifySourcePositionChanged()
    assertEquals(1, invalidations)
  }

  @Test
  fun drawBeforePositioned_recoversOnceCoordinatesArrive() {
    val root = MutableFakeCoords()
    val source = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(0f, 0f))
    val consumer = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(64f, 128f))
    val backdrop = createRecordedBackdrop(source)

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(backdrop)

    tracker.recordDrawnOffset(null)

    tracker.onConsumerPositioned(consumer)
    assertEquals(1, invalidations)
  }

  @Test
  fun crossWindowMovement_detectsWindowOffsetWithoutMutatingCrossWindowFlagInPeek() {
    val hostRoot = MutableFakeCoords()
    val popupRoot = MutableFakeCoords()
    val source = MutableFakeCoords(
      parentLayoutCoordinates = hostRoot,
      rootPosition = Offset.Zero,
      windowPosition = Offset(0f, 100f),
    )
    val popupConsumer = MutableFakeCoords(
      parentLayoutCoordinates = popupRoot,
      rootPosition = Offset.Zero,
      windowPosition = Offset(40f, 300f),
    )
    val backdrop = createRecordedBackdrop(source)

    val peeked = backdrop.peekOffsetToConsumer(popupConsumer)
    assertEquals(40f, peeked?.x ?: Float.NaN, 0.001f)
    assertEquals(200f, peeked?.y ?: Float.NaN, 0.001f)
    assertFalse(backdrop.hasCrossWindowConsumers)

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(backdrop)
    tracker.onConsumerPositioned(popupConsumer)
    tracker.recordDrawnOffset(backdrop.offsetToConsumer(popupConsumer))

    popupConsumer.windowPosition = Offset(40f, 220f)
    tracker.onConsumerPositioned(popupConsumer)
    assertEquals(1, invalidations)
  }

  @Test
  fun nonFiniteOrCyclicCoordinates_areSafelyIgnored() {
    val root = MutableFakeCoords()
    val source = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(0f, 0f))
    val childOfSource = MutableFakeCoords(parentLayoutCoordinates = source, rootPosition = Offset(10f, 10f))
    val nanConsumer = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(Float.NaN, 50f))
    val backdrop = createRecordedBackdrop(source)

    assertNull(backdrop.peekOffsetToConsumer(childOfSource))
    assertNull(backdrop.peekOffsetToConsumer(nanConsumer))

    var invalidations = 0
    val tracker = LiuliBackdropOffsetTracker { invalidations += 1 }
    tracker.updateBackdrop(backdrop)
    tracker.onConsumerPositioned(nanConsumer)
    tracker.recordDrawnOffset(Offset(10f, 10f))
    tracker.onConsumerPositioned(nanConsumer)
    assertEquals(0, invalidations)
  }

  @Test
  fun replacingSourceCoordinatorInstance_doesNotTriggerSnapshotInvalidation() {
    val root = MutableFakeCoords()
    val coord1 = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(0f, 0f))
    val coord2 = MutableFakeCoords(parentLayoutCoordinates = root, rootPosition = Offset(0f, 0f))
    val backdrop = LiuliBackdropState()

    var snapshotWrites = 0
    val handle = Snapshot.registerApplyObserver { _, _ -> snapshotWrites += 1 }
    try {
      backdrop.sourceCoordinates = coord1
      Snapshot.sendApplyNotifications()
      assertEquals(1, snapshotWrites)
      assertSame(coord1, backdrop.sourceCoordinates)

      backdrop.sourceCoordinates = coord2
      Snapshot.sendApplyNotifications()
      assertEquals(1, snapshotWrites)
      assertSame(coord2, backdrop.sourceCoordinates)

      backdrop.sourceCoordinates = null
      Snapshot.sendApplyNotifications()
      assertEquals(2, snapshotWrites)
      assertNull(backdrop.sourceCoordinates)
    } finally {
      handle.dispose()
    }
  }
}

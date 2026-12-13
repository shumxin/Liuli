package io.github.shumxin.liuli.core.designsystem

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliSweepTest {

  @Test
  fun travelAndFadeCurves_haveCorrectEndpointsAndMonotonicity() {
    assertEquals(0f, LiuliSweepDefaults.travelProgress(0f), 1e-4f)
    assertEquals(1f, LiuliSweepDefaults.travelProgress(1f), 1e-4f)
    assertTrue(LiuliSweepDefaults.travelProgress(0.5f) > 0.75f) // fast initial crest (1 - 0.5^2.4)

    assertEquals(1f, LiuliSweepDefaults.fadeAlpha(0f), 1e-4f)
    assertEquals(0f, LiuliSweepDefaults.fadeAlpha(1f), 1e-4f)
    assertTrue(LiuliSweepDefaults.fadeAlpha(0.5f) < 0.5f)
  }

  @Test
  fun presets_containSixFourColorPalettes() {
    assertEquals(6, LiuliSweepDefaults.Presets.size)
    LiuliSweepDefaults.Presets.forEach { preset ->
      assertEquals(4, preset.colors.size)
    }
  }

  @Test
  fun sweepWithReduceMotion_invokesWorkAndChangeImmediately() = runBlocking {
    val state = LiuliSweepState()
    var worked = false
    var changed = false
    val played = state.sweep(
      reduceMotion = true,
      work = { worked = true },
      onChange = { changed = true },
    )
    assertTrue(played)
    assertTrue(worked)
    assertTrue(changed)
    assertFalse(state.isRunning)
    assertEquals(LiuliSweepPhase.Idle, state.phase)
  }
}

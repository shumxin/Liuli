package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.graphics.Color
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
  fun defaultStyle_andLightSurfaceAdaptation_matchDistortionWavesRatios() {
    val dirDark = LiuliSweepDefaults.defaultStyle(LiuliSweepFrom.Top, isLightSurface = false)
    val dirLight = LiuliSweepDefaults.defaultStyle(LiuliSweepFrom.Top, isLightSurface = true)
    assertEquals(dirDark.strength * 0.60f, dirLight.strength, 1e-4f)
    assertEquals(dirDark.blur * 0.35f, dirLight.blur, 1e-4f)
    assertEquals(dirDark.blurBehind * 0.50f, dirLight.blurBehind, 1e-4f)
    assertTrue(dirDark.aberration > 0.5f)
    assertEquals(64, dirDark.particleCount)

    val center = LiuliSweepDefaults.defaultStyle(LiuliSweepFrom.Center, isLightSurface = false)
    assertTrue(center.isCenter)
    assertEquals(0f, center.aberration, 1e-4f)
    assertEquals(89, center.particleCount)

    val monoLight = LiuliSweepDefaults.defaultStyle(LiuliSweepFrom.Top, isLightSurface = true, paletteName = "Mono")
    assertEquals(0f, monoLight.hairlineOpacity, 1e-4f)
  }

  @Test
  fun waveFront_progressesFromAnticipationThroughLaunchToSettle() {
    val style = LiuliSweepDefaults.defaultStyle(LiuliSweepFrom.Top)
    val source = LiuliSweepRect(24f, 832f, 345f, 40f)

    val early = LiuliSweepDefaults.waveFront(0.05f, source, 393f, 852f, style)
    assertFalse(early.launched)
    assertTrue(early.gravity > 0f)

    val mid = LiuliSweepDefaults.waveFront(0.28f, source, 393f, 852f, style)
    assertTrue(mid.launched)
    assertTrue(mid.energy > 0f)
    assertTrue(mid.glow > 0f)
    assertTrue(mid.rim > 0f)
    assertTrue(mid.radius > early.radius)

    val end = LiuliSweepDefaults.waveFront(1.0f, source, 393f, 852f, style)
    assertEquals(0f, end.rim, 1e-4f)
  }

  @Test
  fun rimLumps_particles_andOklab_produceValidFiniteOutputs() {
    val lumps = FloatArray(LiuliSweepDefaults.RimLumpCount * 3)
    LiuliSweepDefaults.fillRimLumps(0.8f, 393f, 852f, 0f, 0.6f, lumps)
    assertTrue(lumps.all { it.isFinite() })

    val style = LiuliSweepDefaults.defaultStyle(LiuliSweepFrom.Center)
    val particles = LiuliSweepDefaults.makeParticles(style)
    assertEquals(89, particles.size)
    val source = LiuliSweepRect(160f, 390f, 73f, 73f)
    val front = LiuliSweepDefaults.waveFront(0.35f, source, 393f, 852f, style)
    val spot = FloatArray(3)
    particles.forEach { p ->
      LiuliSweepDefaults.particleAt(p, front, source, style, spot)
      assertTrue(spot[0].isFinite() && spot[1].isFinite())
      assertTrue(spot[2] in 0f..1f)
    }

    val whiteLab = LiuliSweepDefaults.colorToOklab(Color.White)
    assertEquals(1f, whiteLab[0], 1e-3f)
    assertEquals(0f, whiteLab[1], 1e-3f)
    assertEquals(0f, whiteLab[2], 1e-3f)

    val blackLab = LiuliSweepDefaults.colorToOklab(Color.Black)
    assertEquals(0f, blackLab[0], 1e-4f)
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

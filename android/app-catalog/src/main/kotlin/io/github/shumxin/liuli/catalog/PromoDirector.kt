package io.github.shumxin.liuli.catalog

import android.app.Activity
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import io.github.shumxin.liuli.feature.components.LiuliPromoAnchors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

private const val PROMO_TAG = "LiuliPromo"
private const val FRAME_MS = 16L

/**
 * Pixel-accurate 60Hz eased touch choreographer for promo video recording.
 * Triggered via Intent extra: `--es promo_scene <scene_id>`.
 *
 * Uses [LiuliPromoAnchors] window bounds so every tap, hold, drag, lens scrub,
 * switch flip, slider slide, and full-screen Sweep trigger hits the exact control
 * regardless of screen aspect ratio or density.
 */
object PromoScenes {
  const val SCENE_01_INTRO = "scene_01_intro"
  const val SCENE_02_BUTTONS = "scene_02_buttons"
  const val SCENE_03_LENS = "scene_03_lens"
  const val SCENE_04_OVERLAYS = "scene_04_overlays"
  const val SCENE_05_SWEEP = "scene_05_sweep"
  const val PROMO_REEL = "promo_reel"

  fun initialComponentFor(sceneId: String?): String? = when (sceneId) {
    SCENE_02_BUTTONS -> "button"
    SCENE_03_LENS -> "tabs"
    SCENE_04_OVERLAYS -> "select"
    SCENE_05_SWEEP -> "sweep"
    else -> null
  }
}

@Composable
internal fun PromoDirectorEffect(
  sceneId: String?,
  onSetDarkTheme: (Boolean) -> Unit,
  onSetComponentId: (String?) -> Unit,
) {
  if (sceneId.isNullOrBlank()) return
  val view = LocalView.current

  DisposableEffect(sceneId) {
    LiuliPromoAnchors.enabled = true
    onDispose {
      LiuliPromoAnchors.enabled = false
      LiuliPromoAnchors.clearAll()
    }
  }

  LaunchedEffect(sceneId) {
    val activity = view.context as? Activity ?: return@LaunchedEffect
    val driver = EasedTouchDriver(activity)

    delay(650L)
    Log.i(PROMO_TAG, "SCENE_START:$sceneId")

    when (sceneId) {
      PromoScenes.SCENE_01_INTRO -> {
        playIntro(driver, onSetDarkTheme, onSetComponentId)
      }

      PromoScenes.SCENE_02_BUTTONS -> {
        playButtonsAndMerge(driver, onSetComponentId)
      }

      PromoScenes.SCENE_03_LENS -> {
        playLensSwitchSlider(driver, onSetComponentId)
      }

      PromoScenes.SCENE_04_OVERLAYS -> {
        playStretchAndOverlays(driver, onSetComponentId)
      }

      PromoScenes.SCENE_05_SWEEP -> {
        playSweepClimax(driver, onSetComponentId)
      }

      PromoScenes.PROMO_REEL -> {
        // One-take seamless transition showreel: each control operates -> immediately glides to the next -> Sweep finale
        playIntro(driver, onSetDarkTheme, onSetComponentId, compact = true)
        playButtonsAndMerge(driver, onSetComponentId, compact = true)
        playLensSwitchSlider(driver, onSetComponentId, compact = true)
        playStretchAndOverlays(driver, onSetComponentId, compact = true)
        playSweepClimax(driver, onSetComponentId, compact = true)
      }
    }

    Log.i(PROMO_TAG, "SCENE_DONE:$sceneId")
  }
}

private suspend fun playIntro(
  driver: EasedTouchDriver,
  onSetDarkTheme: (Boolean) -> Unit,
  onSetComponentId: (String?) -> Unit,
  compact: Boolean = false,
) {
  onSetComponentId(null)
  onSetDarkTheme(true)
  delay(450L)
  // Smooth homepage scroll to showcase glass specimen cards
  driver.smoothDragFrac(0.50f, 0.72f, 0.50f, 0.34f, durationMs = 1050L)
  delay(220L)
  // Crisp Dark -> Light flip
  onSetDarkTheme(false)
  delay(850L)
  // Scrub bottom LiuliNavBar crystal lens across tabs in Light mode
  val navRect = driver.awaitAnchor("nav_bar")
  if (navRect != null) {
    driver.scrubSinePx(
      leftX = navRect.left + navRect.width * 0.14f,
      rightX = navRect.left + navRect.width * 0.76f,
      y = navRect.center.y,
      cycles = if (compact) 1.0f else 1.5f,
      cycleMs = 1700L,
    )
  }
  delay(300L)
  onSetDarkTheme(true)
  delay(if (compact) 350L else 550L)
}

private suspend fun playButtonsAndMerge(
  driver: EasedTouchDriver,
  onSetComponentId: (String?) -> Unit,
  compact: Boolean = false,
) {
  // 1. LiuliButton: Aurora backdrop + press glow + gel drag pull + snap back
  onSetComponentId("button")
  delay(550L)
  driver.tapAnchor("stage_backdrop_Aurora")
  delay(320L)
  val btnRect = driver.awaitAnchor("button_hero")
  if (btnRect != null) {
    driver.pressHoldDragPx(
      sx = btnRect.center.x,
      sy = btnRect.center.y,
      ex = btnRect.center.x + 170f,
      ey = btnRect.center.y + 38f,
      holdBeforeMs = 360L,
      dragMs = 620L,
      holdAfterMs = 220L,
    )
    delay(320L)
    if (!compact) {
      driver.pressHoldDragPx(
        sx = btnRect.center.x,
        sy = btnRect.center.y,
        ex = btnRect.center.x - 160f,
        ey = btnRect.center.y - 24f,
        holdBeforeMs = 240L,
        dragMs = 560L,
        holdAfterMs = 180L,
      )
      delay(300L)
    }
    driver.tapPx(btnRect.center.x, btnRect.center.y, holdMs = 120L)
    delay(420L)
  }

  // 2. Rapid transition -> LiuliActionButton: droplet bridge merge -> Deploying -> Deployed ✓
  onSetComponentId("action-button")
  delay(550L)
  driver.tapAnchor("stage_backdrop_Aurora")
  delay(280L)
  val actionRect = driver.awaitAnchor("action_button_hero")
  if (actionRect != null) {
    driver.tapPx(actionRect.center.x, actionRect.center.y, holdMs = 130L)
    // Wait for full 1.2s pending droplet merge + checkmark draw animation
    delay(2050L)
  }
}

private suspend fun playLensSwitchSlider(
  driver: EasedTouchDriver,
  onSetComponentId: (String?) -> Unit,
  compact: Boolean = false,
) {
  // 1. LiuliTabs: crystal traveling lens scrubbing across Day/Week/Month/Year + rolling LiuliCounter
  onSetComponentId("tabs")
  delay(550L)
  val tabsRect = driver.awaitAnchor("tabs_hero")
  if (tabsRect != null) {
    driver.scrubSinePx(
      leftX = tabsRect.left + tabsRect.width * 0.12f,
      rightX = tabsRect.left + tabsRect.width * 0.88f,
      y = tabsRect.center.y,
      cycles = if (compact) 1.0f else 1.5f,
      cycleMs = 1850L,
    )
    delay(400L)
  }

  // 2. Rapid transition -> LiuliSwitch: 1.55x magnifying glass lens flip + slow drag across track
  onSetComponentId("switch")
  delay(550L)
  driver.tapAnchor("stage_backdrop_Aurora")
  delay(280L)
  val switchRect = driver.awaitAnchor("switch_hero")
  if (switchRect != null) {
    // Switch track sits on the left side of the label+switch row
    val trackLeftX = switchRect.left + switchRect.width * 0.08f
    val trackRightX = switchRect.left + switchRect.width * 0.25f
    val trackCenterX = switchRect.left + switchRect.width * 0.16f
    val trackY = switchRect.center.y
    // Quick toggle OFF -> ON to showcase crisp lens jump
    driver.tapPx(trackCenterX, trackY, holdMs = 110L)
    delay(550L)
    // Press & drag slowly across the track so the 1.55x clear magnifying lens stays open
    driver.pressHoldDragPx(
      sx = trackLeftX,
      sy = trackY,
      ex = trackRightX,
      ey = trackY,
      holdBeforeMs = 160L,
      dragMs = 620L,
      holdAfterMs = 140L,
    )
    delay(520L)
    if (!compact) {
      driver.pressHoldDragPx(
        sx = trackRightX,
        sy = trackY,
        ex = trackLeftX,
        ey = trackY,
        holdBeforeMs = 140L,
        dragMs = 580L,
        holdAfterMs = 120L,
      )
      delay(420L)
    }
  }

  // 3. Rapid transition -> LiuliSlider: wide refractive glass lens + rolling counter
  onSetComponentId("slider")
  delay(550L)
  driver.tapAnchor("stage_backdrop_Aurora")
  delay(280L)
  val sliderRect = driver.awaitAnchor("slider_hero")
  if (sliderRect != null) {
    // Track sits in the lower half of LiuliSlider (below the Brightness label + counter row)
    val trackY = sliderRect.bottom - sliderRect.height * 0.28f
    val startX = sliderRect.left + sliderRect.width * 0.42f
    val highX = sliderRect.left + sliderRect.width * 0.86f
    val lowX = sliderRect.left + sliderRect.width * 0.18f
    val settleX = sliderRect.left + sliderRect.width * 0.72f
    driver.multiLegDragPx(
      points = listOf(startX to trackY, highX to trackY, lowX to trackY, settleX to trackY),
      holdStartMs = 200L,
      legMs = 680L,
      pauseMs = 200L,
    )
    delay(450L)
  }
}

private suspend fun playStretchAndOverlays(
  driver: EasedTouchDriver,
  onSetComponentId: (String?) -> Unit,
  compact: Boolean = false,
) {
  // 1. LiuliSelect: liquid stretch-out frosted dropdown + pick item
  onSetComponentId("select")
  delay(550L)
  val selectRect = driver.awaitAnchor("select_hero")
  if (selectRect != null) {
    val triggerX = selectRect.center.x
    val triggerY = selectRect.bottom - selectRect.height * 0.30f
    driver.tapPx(triggerX, triggerY, holdMs = 110L)
    delay(750L)
    // Tap "Express" option below the trigger capsule
    driver.tapPx(triggerX, selectRect.bottom + 145f, holdMs = 110L)
    delay(550L)
  }

  // 2. Rapid transition -> LiuliDialog: concentric 38dp frosted modal rise
  if (!compact) {
    onSetComponentId("dialog")
    delay(550L)
    driver.tapAnchor("dialog_hero_btn")
    delay(1150L)
    // Dismiss dialog by tapping scrim above/below modal
    driver.tapFrac(0.50f, 0.14f, holdMs = 100L)
    delay(450L)

    // 3. Rapid transition -> LiuliToast: notify card arrival + pile expand
    onSetComponentId("toast")
    delay(550L)
    driver.tapAnchor("toast_notify_btn")
    delay(550L)
    driver.tapAnchor("toast_pile")
    delay(950L)
  }

  // 4. Rapid transition -> LiuliCarousel: depth-scaled glass gallery swipe
  onSetComponentId("carousel")
  delay(550L)
  val carRect = driver.awaitAnchor("carousel_hero")
  if (carRect != null) {
    val y = carRect.top + carRect.height * 0.42f
    driver.smoothDragPx(
      sx = carRect.left + carRect.width * 0.80f,
      sy = y,
      ex = carRect.left + carRect.width * 0.20f,
      ey = y,
      durationMs = 460L,
    )
    delay(500L)
    driver.smoothDragPx(
      sx = carRect.left + carRect.width * 0.80f,
      sy = y,
      ex = carRect.left + carRect.width * 0.20f,
      ey = y,
      durationMs = 460L,
    )
    delay(520L)
  }
}

private suspend fun playSweepClimax(
  driver: EasedTouchDriver,
  onSetComponentId: (String?) -> Unit,
  compact: Boolean = false,
) {
  // Grand finale: LiuliSweep full-screen AGSL Distortion Wave (Grid makes the wave warp pop dramatically!)
  onSetComponentId("sweep")
  delay(600L)
  val payRect = driver.awaitAnchor("sweep_pay_btn")
  if (payRect != null) {
    driver.tapPx(payRect.center.x, payRect.center.y, holdMs = 130L)
    // Wait for 550ms Paying charge + full-screen Green radial distortion ring sweep!
    delay(2400L)
  }

  if (!compact) {
    // Scroll down gently to reveal Direction & Palette Options ("Play" full-screen Ocean wave)
    driver.smoothDragFrac(0.50f, 0.76f, 0.50f, 0.36f, durationMs = 700L)
    delay(450L)
    val playRect = driver.awaitAnchor("sweep_play_btn")
    if (playRect != null) {
      driver.tapPx(playRect.center.x, playRect.center.y, holdMs = 130L)
      delay(2200L)
    }
  }
}

private class EasedTouchDriver(private val activity: Activity) {
  private val root get() = activity.window.decorView

  private fun pxX(frac: Float): Float = root.width * frac
  private fun pxY(frac: Float): Float = root.height * frac

  private fun dispatch(downTime: Long, eventTime: Long, action: Int, x: Float, y: Float) {
    val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
    root.dispatchTouchEvent(ev)
    ev.recycle()
  }

  private fun easeInOutSine(t: Float): Float = (-(cos(PI * t) - 1.0) / 2.0).toFloat()

  private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

  suspend fun awaitAnchor(key: String, timeoutMs: Long = 1500L): Rect? {
    var waited = 0L
    while (waited < timeoutMs) {
      val rect = LiuliPromoAnchors.get(key)
      if (rect != null && !rect.isEmpty) return rect
      delay(50L)
      waited += 50L
    }
    Log.w(PROMO_TAG, "Anchor not found in time: $key")
    return null
  }

  suspend fun tapAnchor(key: String, holdMs: Long = 100L) {
    val rect = awaitAnchor(key) ?: return
    tapPx(rect.center.x, rect.center.y, holdMs = holdMs)
  }

  suspend fun tapFrac(xFrac: Float, yFrac: Float, holdMs: Long = 100L) {
    tapPx(pxX(xFrac), pxY(yFrac), holdMs = holdMs)
  }

  suspend fun tapPx(x: Float, y: Float, holdMs: Long = 100L) {
    val down = SystemClock.uptimeMillis()
    dispatch(down, down, MotionEvent.ACTION_DOWN, x, y)
    delay(holdMs)
    dispatch(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y)
  }

  suspend fun smoothDragFrac(
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    durationMs: Long,
  ) {
    smoothDragPx(pxX(startX), pxY(startY), pxX(endX), pxY(endY), durationMs)
  }

  suspend fun smoothDragPx(
    sx: Float,
    sy: Float,
    ex: Float,
    ey: Float,
    durationMs: Long,
  ) {
    val down = SystemClock.uptimeMillis()
    dispatch(down, down, MotionEvent.ACTION_DOWN, sx, sy)
    val steps = (durationMs / FRAME_MS).toInt().coerceAtLeast(1)
    for (i in 1..steps) {
      delay(FRAME_MS)
      val e = easeInOutSine(i.toFloat() / steps)
      dispatch(
        down,
        SystemClock.uptimeMillis(),
        MotionEvent.ACTION_MOVE,
        sx + (ex - sx) * e,
        sy + (ey - sy) * e,
      )
    }
    dispatch(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, ex, ey)
  }

  suspend fun pressHoldDragPx(
    sx: Float,
    sy: Float,
    ex: Float,
    ey: Float,
    holdBeforeMs: Long,
    dragMs: Long,
    holdAfterMs: Long,
  ) {
    val down = SystemClock.uptimeMillis()
    dispatch(down, down, MotionEvent.ACTION_DOWN, sx, sy)
    delay(holdBeforeMs)
    val steps = (dragMs / FRAME_MS).toInt().coerceAtLeast(1)
    for (i in 1..steps) {
      delay(FRAME_MS)
      val e = easeInOutSine(i.toFloat() / steps)
      dispatch(
        down,
        SystemClock.uptimeMillis(),
        MotionEvent.ACTION_MOVE,
        sx + (ex - sx) * e,
        sy + (ey - sy) * e,
      )
    }
    delay(holdAfterMs)
    dispatch(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, ex, ey)
  }

  suspend fun scrubSinePx(
    leftX: Float,
    rightX: Float,
    y: Float,
    cycles: Float,
    cycleMs: Long,
  ) {
    val down = SystemClock.uptimeMillis()
    dispatch(down, down, MotionEvent.ACTION_DOWN, leftX, y)
    delay(180L)
    val totalMs = (cycleMs * cycles).toLong()
    val steps = (totalMs / FRAME_MS).toInt().coerceAtLeast(1)
    var lastX = leftX
    for (i in 1..steps) {
      delay(FRAME_MS)
      val phase = (i.toFloat() / steps) * cycles * 2.0 * PI
      val norm = ((1.0 - cos(phase)) * 0.5).toFloat()
      lastX = leftX + (rightX - leftX) * norm
      dispatch(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, lastX, y)
    }
    delay(140L)
    dispatch(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, lastX, y)
  }

  suspend fun multiLegDragPx(
    points: List<Pair<Float, Float>>,
    holdStartMs: Long,
    legMs: Long,
    pauseMs: Long,
  ) {
    if (points.size < 2) return
    val (sx, sy) = points.first()
    val down = SystemClock.uptimeMillis()
    dispatch(down, down, MotionEvent.ACTION_DOWN, sx, sy)
    delay(holdStartMs)
    var prevX = sx
    var prevY = sy
    for (idx in 1 until points.size) {
      val (tx, ty) = points[idx]
      val steps = (legMs / FRAME_MS).toInt().coerceAtLeast(1)
      for (i in 1..steps) {
        delay(FRAME_MS)
        val e = easeInOutSine(i.toFloat() / steps)
        dispatch(
          down,
          SystemClock.uptimeMillis(),
          MotionEvent.ACTION_MOVE,
          prevX + (tx - prevX) * e,
          prevY + (ty - prevY) * e,
        )
      }
      prevX = tx
      prevY = ty
      delay(pauseMs)
    }
    dispatch(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, prevX, prevY)
  }
}

package io.github.shumxin.liuli.adapter.material3

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import io.github.shumxin.liuli.core.designsystem.LiuliColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiuliMaterialColorSchemeTest {

  @Test
  fun darkColorScheme_mapsAccentsAndDetectsDarkMode() {
    val m3Dark = darkColorScheme(
      primary = Color(0xFF8AB4F8),
      secondary = Color(0xFF78D9EC),
      tertiary = Color(0xFFC58AF9),
      error = Color(0xFFF28B82),
      background = Color(0xFF10131A),
      surface = Color(0xFF141820),
    )

    val liuli = m3Dark.toLiuliColorScheme()

    assertTrue(liuli.isDark)
    assertEquals(m3Dark.primary, liuli.accentBlue)
    assertEquals(m3Dark.secondary, liuli.accentCyan)
    assertEquals(m3Dark.tertiary, liuli.accentViolet)
    assertEquals(m3Dark.error, liuli.accentCoral)
    assertEquals(LiuliColorScheme.Dark.accentEmerald, liuli.accentEmerald)
    assertEquals(LiuliColorScheme.Dark.accentAmber, liuli.accentAmber)
    assertEquals(m3Dark.background, liuli.surfaceBase)
    assertEquals(m3Dark.surface, liuli.edgeFadeBase)
    assertTrue(liuli.inkPrimary.alpha > liuli.inkSecondary.alpha)
    assertTrue(liuli.inkSecondary.alpha > liuli.inkTertiary.alpha)
    assertTrue(liuli.insetCardReducedTransparency.alpha > liuli.insetCard.alpha)
  }

  @Test
  fun lightColorScheme_mapsAccentsAndRespectsExplicitOverride() {
    val m3Light = lightColorScheme(
      primary = Color(0xFF1A73E8),
      secondary = Color(0xFF0097A7),
      tertiary = Color(0xFF7C4DFF),
      error = Color(0xFFD93025),
      background = Color(0xFFF7F9FC),
      surface = Color(0xFFFFFFFF),
    )

    val autoLight = m3Light.toLiuliColorScheme()
    assertFalse(autoLight.isDark)
    assertEquals(m3Light.primary, autoLight.accentBlue)
    assertEquals(LiuliColorScheme.Light.accentEmerald, autoLight.accentEmerald)

    val forcedDark = m3Light.toLiuliColorScheme(darkTheme = true)
    assertTrue(forcedDark.isDark)
    assertEquals(LiuliColorScheme.Dark.accentEmerald, forcedDark.accentEmerald)
  }
}

package io.github.shumxin.liuli.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class LiuliBarsTest {

  @Test
  fun itemHeight_leavesConcentricFourDpMarginPerSize() {
    assertEquals(24.dp, LiuliToolbarDefaults.itemHeight(LiuliButtonSize.Sm))
    assertEquals(32.dp, LiuliToolbarDefaults.itemHeight(LiuliButtonSize.Md))
    assertEquals(40.dp, LiuliToolbarDefaults.itemHeight(LiuliButtonSize.Lg))
    assertEquals(56.dp, LiuliToolbarDefaults.itemHeight(LiuliButtonSize.Xl))
  }

  @Test
  fun barHorizontalPadding_scalesWithRowSize() {
    assertEquals(4.dp, LiuliToolbarDefaults.barHorizontalPadding(LiuliButtonSize.Sm))
    assertEquals(5.dp, LiuliToolbarDefaults.barHorizontalPadding(LiuliButtonSize.Md))
    assertEquals(6.dp, LiuliToolbarDefaults.barHorizontalPadding(LiuliButtonSize.Lg))
    assertEquals(6.dp, LiuliToolbarDefaults.barHorizontalPadding(LiuliButtonSize.Xl))
  }

  @Test
  fun resolveInkColor_clearModeFollowsThemePolarity() {
    assertEquals(
      Color(0xFF171717),
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Clear,
        containerColor = Color.Unspecified,
        isDark = false,
      ),
    )
    assertEquals(
      Color.White,
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Clear,
        containerColor = Color.Unspecified,
        isDark = true,
      ),
    )
  }

  @Test
  fun resolveInkColor_tintedModeAutoContrastsWithFillLuminance() {
    assertEquals(
      Color(0xFF171717),
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Tinted,
        containerColor = Color.White,
        isDark = true,
      ),
    )
    assertEquals(
      Color(0xFF171717),
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Tinted,
        containerColor = Color(0xFFFDE047),
        isDark = false,
      ),
    )
    assertEquals(
      Color.White,
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Tinted,
        containerColor = Color(0xFF2563EB),
        isDark = false,
      ),
    )
    assertEquals(
      Color.White,
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Tinted,
        containerColor = Color(0xFF171717),
        isDark = false,
      ),
    )
  }

  @Test
  fun resolveInkColor_respectsExplicitOverride() {
    val custom = Color(0xFFEC4899)
    assertEquals(
      custom,
      LiuliToolbarDefaults.resolveInkColor(
        material = LiuliButtonMaterial.Tinted,
        containerColor = Color.White,
        isDark = false,
        override = custom,
      ),
    )
  }
}

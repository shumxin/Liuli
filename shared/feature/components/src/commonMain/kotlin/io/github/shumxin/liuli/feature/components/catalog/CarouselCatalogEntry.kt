package io.github.shumxin.liuli.feature.components.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.core.designsystem.LiuliCarousel
import io.github.shumxin.liuli.core.designsystem.LiuliCarouselOrientation
import io.github.shumxin.liuli.feature.components.LiuliComponentCategory
import io.github.shumxin.liuli.feature.components.LiuliComponentSpec
import io.github.shumxin.liuli.feature.components.LiuliHeroStageCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundCard
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundOptionRow
import io.github.shumxin.liuli.feature.components.LiuliPlaygroundSwitchRow
import io.github.shumxin.liuli.feature.components.LiuliSpecimenPreviewCornerRadius
import io.github.shumxin.liuli.feature.components.LiuliSpecimenStage
import io.github.shumxin.liuli.feature.components.LiuliStageBackdrop
import io.github.shumxin.liuli.feature.components.liuliPromoAnchor

private data class CarouselSlideData(
  val title: String,
  val subtitle: String,
  val topColor: Color,
  val bottomColor: Color,
)

private val CarouselSlides = listOf(
  CarouselSlideData("Aurora Refraction", "AGSL superellipse dispersion", Color(0xFF0EA5E9), Color(0xFF1D4ED8)),
  CarouselSlideData("Crimson Sunset", "Warm Fresnel rim highlights", Color(0xFFF97316), Color(0xFFBE123C)),
  CarouselSlideData("Emerald Canopy", "Frosted satin translucency", Color(0xFF10B981), Color(0xFF065F46)),
  CarouselSlideData("Obsidian Velvet", "High-contrast dark mode glass", Color(0xFF6366F1), Color(0xFF1E1B4B)),
  CarouselSlideData("Golden Hour", "Amber caustic scattering", Color(0xFFF59E0B), Color(0xFF92400E)),
)

@Composable
private fun SpecimenSlideCard(slide: CarouselSlideData, index: Int) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.linearGradient(listOf(slide.topColor, slide.bottomColor)))
      .padding(20.dp),
  ) {
    BasicText(
      text = "0${index + 1}",
      modifier = Modifier.align(Alignment.TopEnd),
      style = TextStyle(
        color = Color.White.copy(alpha = 0.55f),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
      ),
    )
    Column(
      modifier = Modifier.align(Alignment.BottomStart),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      BasicText(
        text = slide.title,
        style = TextStyle(
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
        ),
      )
      BasicText(
        text = slide.subtitle,
        style = TextStyle(
          color = Color.White.copy(alpha = 0.80f),
          fontSize = 13.sp,
        ),
      )
    }
  }
}

internal fun carouselCatalogSpec(): LiuliComponentSpec = LiuliComponentSpec(
  id = "carousel",
  indexLabel = "21",
  verb = "BROWSE",
  name = "LiuliCarousel",
  category = LiuliComponentCategory.Navigation,
  summary = "支持横纵双轴的液态玻璃轮播画廊：当前幻灯片居中完整呈现，邻页以 0.90× 缩放与 50% 亮度悬停于两侧提示可滑动，底部/侧边配备自动进度条胶囊指示器与玻璃翻页/播放圆钮。",
  aligned = true,
  keywords = "carousel browse slides gallery pager dots autoplay horizontal vertical",
  useFor = listOf(
    "展示一组 3–7 张同级视觉卡片、作品案例或相册画廊，并借助邻页微缩提示可继续浏览。",
    "需要自动轮播并配合可视进度条与暂停按钮的精选展示位。",
  ),
  avoidFor = listOf(
    "用户必须逐一阅读全部信息的长内容（请直接列表或网格平铺）。",
    "有严格先后依赖关系的表单步骤流程。",
  ),
  specNotes = listOf(
    "Focus Optics" to "Active 1.0× / 100% · Neighbor 0.90× / 50%",
    "Indicator Pill" to "8dp dots · active 24dp bar (400ms morph) with live timer fill",
    "Orientations" to "Horizontal (controls below) & Vertical (flanking controls)",
    "Interaction" to "Swipe, tap neighbor to center, Play/Pause, Previous/Next",
  ),
  preview = {
    LiuliSpecimenStage(
      backdropKind = LiuliStageBackdrop.Plain,
      minHeight = 196.dp,
      cornerRadius = LiuliSpecimenPreviewCornerRadius,
      contentPadding = PaddingValues(vertical = 16.dp),
    ) {
      LiuliCarousel(
        modifier = Modifier.liuliPromoAnchor("carousel_hero"),
        pageCount = CarouselSlides.size,
        initialPage = 1,
        slideHeight = 132.dp,
        showControls = true,
      ) { page, _ ->
        SpecimenSlideCard(CarouselSlides[page], page)
      }
    }
  },
  detailContent = {
    var stage by remember { mutableStateOf(LiuliStageBackdrop.Plain) }
    var orientation by remember { mutableStateOf(LiuliCarouselOrientation.Horizontal) }
    var autoPlay by remember { mutableStateOf(true) }
    var loop by remember { mutableStateOf(true) }
    var currentPage by remember { mutableIntStateOf(1) }

    LiuliHeroStageCard(
      backdropKind = stage,
      onBackdropChange = { stage = it },
      stageContentPadding = if (orientation == LiuliCarouselOrientation.Horizontal) {
        PaddingValues(vertical = 22.dp)
      } else {
        PaddingValues(horizontal = 12.dp, vertical = 16.dp)
      },
      caption = "Slide ${currentPage + 1} / ${CarouselSlides.size} · ${CarouselSlides[currentPage].title}",
    ) {
      LiuliCarousel(
        pageCount = CarouselSlides.size,
        initialPage = 1,
        orientation = orientation,
        loop = loop,
        intervalMs = if (autoPlay) 3000L else 0L,
        slideHeight = 188.dp,
        verticalViewportHeight = 290.dp,
        onPageChanged = { currentPage = it },
      ) { page, _ ->
        SpecimenSlideCard(CarouselSlides[page], page)
      }
    }

    LiuliPlaygroundCard {
      LiuliPlaygroundOptionRow(
        label = "Orientation",
        options = LiuliCarouselOrientation.entries,
        selected = orientation,
        labelOf = { it.name },
        onSelect = { orientation = it },
      )
      LiuliPlaygroundSwitchRow(
        label = "Auto-rotate (3s)",
        checked = autoPlay,
        onCheckedChange = { autoPlay = it },
      )
      LiuliPlaygroundSwitchRow(
        label = "Loop slides",
        checked = loop,
        onCheckedChange = { loop = it },
      )
    }
  },
)

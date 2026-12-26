package io.github.shumxin.liuli.feature.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders a crisp vector [ImageVector] tinted with [tint] for catalog/demo showcases.
 *
 * Intentionally lives in `:shared:feature:icons` (demo-only) rather than `:shared:core:designsystem`
 * so the published Liquid Glass component library stays zero-dependency on showcase artwork.
 */
@Composable
fun CatalogIcon(
  imageVector: ImageVector,
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
  contentDescription: String? = null,
) {
  Image(
    painter = rememberVectorPainter(imageVector),
    contentDescription = contentDescription,
    colorFilter = ColorFilter.tint(tint),
    modifier = modifier.size(size),
  )
}

/**
 * Lightweight Lucide-style (ISC License, https://lucide.dev) 24×24 vector icon set used
 * exclusively by the Liuli Catalog showcase (`shared/catalog` & `shared/feature/`).
 */
object CatalogIcons {

  private inline fun strokeIcon(
    name: String,
    strokeWidth: Float = 2f,
    crossinline block: ImageVector.Builder.() -> Unit,
  ): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply(block).build()

  private inline fun ImageVector.Builder.lucideStroke(
    strokeWidth: Float = 2f,
    crossinline pathBuilder: PathBuilder.() -> Unit,
  ) {
    path(
      fill = null,
      stroke = SolidColor(Color.Black),
      strokeLineWidth = strokeWidth,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
      pathBuilder = pathBuilder,
    )
  }

  private inline fun ImageVector.Builder.lucideFill(
    crossinline pathBuilder: PathBuilder.() -> Unit,
  ) {
    path(
      fill = SolidColor(Color.Black),
      pathFillType = PathFillType.NonZero,
      stroke = SolidColor(Color.Black),
      strokeLineWidth = 1.6f,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
      pathBuilder = pathBuilder,
    )
  }

  /** Filled rounded play triangle, optically centered (+1px right). */
  val Play: ImageVector by lazy {
    strokeIcon("Play") {
      lucideFill {
        moveTo(7f, 4.8f)
        lineTo(19.2f, 12f)
        lineTo(7f, 19.2f)
        close()
      }
    }
  }

  /** Filled rounded double-bar pause glyph. */
  val Pause: ImageVector by lazy {
    strokeIcon("Pause") {
      lucideFill {
        moveTo(6.5f, 4.5f)
        lineTo(9.5f, 4.5f)
        lineTo(9.5f, 19.5f)
        lineTo(6.5f, 19.5f)
        close()
      }
      lucideFill {
        moveTo(14.5f, 4.5f)
        lineTo(17.5f, 4.5f)
        lineTo(17.5f, 19.5f)
        lineTo(14.5f, 19.5f)
        close()
      }
    }
  }

  /** Lucide Sun icon (light-mode toggle). */
  val Sun: ImageVector by lazy {
    strokeIcon("Sun") {
      lucideStroke {
        moveTo(12f, 8f)
        arcTo(4f, 4f, 0f, true, true, 11.99f, 8f)
        close()
      }
      lucideStroke {
        moveTo(12f, 2f); lineTo(12f, 4f)
        moveTo(12f, 20f); lineTo(12f, 22f)
        moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
        moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
        moveTo(2f, 12f); lineTo(4f, 12f)
        moveTo(20f, 12f); lineTo(22f, 12f)
        moveTo(6.34f, 17.66f); lineTo(4.93f, 19.07f)
        moveTo(19.07f, 4.93f); lineTo(17.66f, 6.34f)
      }
    }
  }

  /** Lucide Moon icon (dark-mode toggle). */
  val Moon: ImageVector by lazy {
    strokeIcon("Moon") {
      lucideStroke {
        moveTo(20.985f, 12.486f)
        arcTo(9f, 9f, 0f, true, true, 11.514f, 3.015f)
        arcTo(7f, 7f, 0f, false, false, 20.985f, 12.486f)
        close()
      }
    }
  }

  val ArrowLeft: ImageVector by lazy {
    strokeIcon("ArrowLeft") {
      lucideStroke {
        moveTo(19f, 12f); lineTo(5f, 12f)
        moveTo(12f, 19f); lineTo(5f, 12f); lineTo(12f, 5f)
      }
    }
  }

  val ArrowRight: ImageVector by lazy {
    strokeIcon("ArrowRight") {
      lucideStroke {
        moveTo(5f, 12f); lineTo(19f, 12f)
        moveTo(12f, 5f); lineTo(19f, 12f); lineTo(12f, 19f)
      }
    }
  }

  val ArrowUp: ImageVector by lazy {
    strokeIcon("ArrowUp") {
      lucideStroke {
        moveTo(12f, 19f); lineTo(12f, 5f)
        moveTo(5f, 12f); lineTo(12f, 5f); lineTo(19f, 12f)
      }
    }
  }

  val ArrowDown: ImageVector by lazy {
    strokeIcon("ArrowDown") {
      lucideStroke {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(19f, 12f); lineTo(12f, 19f); lineTo(5f, 12f)
      }
    }
  }

  val ChevronUp: ImageVector by lazy {
    strokeIcon("ChevronUp") {
      lucideStroke {
        moveTo(18f, 15f); lineTo(12f, 9f); lineTo(6f, 15f)
      }
    }
  }

  val Plus: ImageVector by lazy {
    strokeIcon("Plus") {
      lucideStroke {
        moveTo(5f, 12f); lineTo(19f, 12f)
        moveTo(12f, 5f); lineTo(12f, 19f)
      }
    }
  }

  val X: ImageVector by lazy {
    strokeIcon("X") {
      lucideStroke {
        moveTo(18f, 6f); lineTo(6f, 18f)
        moveTo(6f, 6f); lineTo(18f, 18f)
      }
    }
  }

  val Check: ImageVector by lazy {
    strokeIcon("Check") {
      lucideStroke {
        moveTo(20f, 6f); lineTo(9f, 17f); lineTo(4f, 12f)
      }
    }
  }

  /** Lucide Ellipsis (MoreHorizontal) icon. */
  val MoreHorizontal: ImageVector by lazy {
    strokeIcon("MoreHorizontal") {
      lucideFill {
        moveTo(12f, 11.2f); arcTo(0.8f, 0.8f, 0f, true, true, 11.99f, 11.2f); close()
        moveTo(19f, 11.2f); arcTo(0.8f, 0.8f, 0f, true, true, 18.99f, 11.2f); close()
        moveTo(5f, 11.2f); arcTo(0.8f, 0.8f, 0f, true, true, 4.99f, 11.2f); close()
      }
    }
  }

  /** Lucide LayoutGrid icon (Components tab & View trigger). */
  val LayoutGrid: ImageVector by lazy {
    strokeIcon("LayoutGrid", strokeWidth = 1.9f) {
      lucideStroke(1.9f) {
        moveTo(4f, 3f); lineTo(9f, 3f); arcTo(1f, 1f, 0f, false, true, 10f, 4f)
        lineTo(10f, 9f); arcTo(1f, 1f, 0f, false, true, 9f, 10f)
        lineTo(4f, 10f); arcTo(1f, 1f, 0f, false, true, 3f, 9f)
        lineTo(3f, 4f); arcTo(1f, 1f, 0f, false, true, 4f, 3f); close()

        moveTo(15f, 3f); lineTo(20f, 3f); arcTo(1f, 1f, 0f, false, true, 21f, 4f)
        lineTo(21f, 9f); arcTo(1f, 1f, 0f, false, true, 20f, 10f)
        lineTo(15f, 10f); arcTo(1f, 1f, 0f, false, true, 14f, 9f)
        lineTo(14f, 4f); arcTo(1f, 1f, 0f, false, true, 15f, 3f); close()

        moveTo(15f, 14f); lineTo(20f, 14f); arcTo(1f, 1f, 0f, false, true, 21f, 15f)
        lineTo(21f, 20f); arcTo(1f, 1f, 0f, false, true, 20f, 21f)
        lineTo(15f, 21f); arcTo(1f, 1f, 0f, false, true, 14f, 20f)
        lineTo(14f, 15f); arcTo(1f, 1f, 0f, false, true, 15f, 14f); close()

        moveTo(4f, 14f); lineTo(9f, 14f); arcTo(1f, 1f, 0f, false, true, 10f, 15f)
        lineTo(10f, 20f); arcTo(1f, 1f, 0f, false, true, 9f, 21f)
        lineTo(4f, 21f); arcTo(1f, 1f, 0f, false, true, 3f, 20f)
        lineTo(3f, 15f); arcTo(1f, 1f, 0f, false, true, 4f, 14f); close()
      }
    }
  }

  /** Lucide Sparkles icon (Gallery tab). */
  val Sparkles: ImageVector by lazy {
    strokeIcon("Sparkles", strokeWidth = 1.9f) {
      lucideStroke(1.9f) {
        moveTo(11.017f, 2.814f)
        arcTo(1f, 1f, 0f, false, true, 12.983f, 2.814f)
        lineTo(14.034f, 7.213f)
        arcTo(2f, 2f, 0f, false, false, 15.787f, 8.966f)
        lineTo(20.186f, 10.017f)
        arcTo(1f, 1f, 0f, false, true, 20.186f, 11.983f)
        lineTo(15.787f, 13.034f)
        arcTo(2f, 2f, 0f, false, false, 14.034f, 14.787f)
        lineTo(12.983f, 19.186f)
        arcTo(1f, 1f, 0f, false, true, 11.017f, 19.186f)
        lineTo(9.966f, 14.787f)
        arcTo(2f, 2f, 0f, false, false, 8.213f, 13.034f)
        lineTo(3.814f, 11.983f)
        arcTo(1f, 1f, 0f, false, true, 3.814f, 10.017f)
        lineTo(8.213f, 8.966f)
        arcTo(2f, 2f, 0f, false, false, 9.966f, 7.213f)
        close()
      }
      lucideStroke(1.9f) {
        moveTo(20f, 3f); lineTo(20f, 7f)
        moveTo(22f, 5f); lineTo(18f, 5f)
      }
    }
  }

  /** Lucide SlidersHorizontal icon (Controls tab). */
  val SlidersHorizontal: ImageVector by lazy {
    strokeIcon("SlidersHorizontal", strokeWidth = 1.9f) {
      lucideStroke(1.9f) {
        moveTo(21f, 4f); lineTo(14f, 4f)
        moveTo(10f, 4f); lineTo(3f, 4f)
        moveTo(21f, 12f); lineTo(12f, 12f)
        moveTo(8f, 12f); lineTo(3f, 12f)
        moveTo(21f, 20f); lineTo(16f, 20f)
        moveTo(12f, 20f); lineTo(3f, 20f)
        moveTo(14f, 2f); lineTo(14f, 6f)
        moveTo(8f, 10f); lineTo(8f, 14f)
        moveTo(16f, 18f); lineTo(16f, 22f)
      }
    }
  }

  val Heart: ImageVector by lazy {
    strokeIcon("Heart") {
      lucideStroke {
        moveTo(19f, 14f)
        curveTo(20.49f, 12.54f, 22f, 10.79f, 22f, 8.5f)
        curveTo(22f, 5.42f, 19.58f, 3f, 16.5f, 3f)
        curveTo(14.74f, 3f, 13.5f, 3.5f, 12f, 5f)
        curveTo(10.5f, 3.5f, 9.26f, 3f, 7.5f, 3f)
        curveTo(4.42f, 3f, 2f, 5.42f, 2f, 8.5f)
        curveTo(2f, 10.8f, 3.5f, 12.55f, 5f, 14f)
        lineTo(12f, 21f)
        close()
      }
    }
  }

  val Share: ImageVector by lazy {
    strokeIcon("Share") {
      lucideStroke {
        moveTo(12f, 2f); lineTo(12f, 15f)
        moveTo(16f, 6f); lineTo(12f, 2f); lineTo(8f, 6f)
        moveTo(4f, 12f); lineTo(4f, 20f)
        arcTo(2f, 2f, 0f, false, false, 6f, 22f)
        lineTo(18f, 22f)
        arcTo(2f, 2f, 0f, false, false, 20f, 20f)
        lineTo(20f, 12f)
      }
    }
  }

  val Download: ImageVector by lazy {
    strokeIcon("Download") {
      lucideStroke {
        moveTo(12f, 15f); lineTo(12f, 3f)
        moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f)
        moveTo(21f, 15f); lineTo(21f, 19f)
        arcTo(2f, 2f, 0f, false, true, 19f, 21f)
        lineTo(5f, 21f)
        arcTo(2f, 2f, 0f, false, true, 3f, 19f)
        lineTo(3f, 15f)
      }
    }
  }

  val Folder: ImageVector by lazy {
    strokeIcon("Folder") {
      lucideStroke {
        moveTo(20f, 20f)
        arcTo(2f, 2f, 0f, false, false, 22f, 18f)
        lineTo(22f, 8f)
        arcTo(2f, 2f, 0f, false, false, 20f, 6f)
        lineTo(12.1f, 6f)
        arcTo(2f, 2f, 0f, false, true, 10.4f, 5.1f)
        lineTo(9.6f, 3.9f)
        arcTo(2f, 2f, 0f, false, false, 7.93f, 3f)
        lineTo(4f, 3f)
        arcTo(2f, 2f, 0f, false, false, 2f, 5f)
        lineTo(2f, 18f)
        arcTo(2f, 2f, 0f, false, false, 4f, 20f)
        close()
      }
    }
  }

  val Trash2: ImageVector by lazy {
    strokeIcon("Trash2") {
      lucideStroke {
        moveTo(3f, 6f); lineTo(21f, 6f)
        moveTo(19f, 6f); lineTo(19f, 20f)
        arcTo(2f, 2f, 0f, false, true, 17f, 22f)
        lineTo(7f, 22f)
        arcTo(2f, 2f, 0f, false, true, 5f, 20f)
        lineTo(5f, 6f)
        moveTo(8f, 6f); lineTo(8f, 4f)
        arcTo(2f, 2f, 0f, false, true, 10f, 2f)
        lineTo(14f, 2f)
        arcTo(2f, 2f, 0f, false, true, 16f, 4f)
        lineTo(16f, 6f)
        moveTo(10f, 11f); lineTo(10f, 17f)
        moveTo(14f, 11f); lineTo(14f, 17f)
      }
    }
  }

  val Hash: ImageVector by lazy {
    strokeIcon("Hash") {
      lucideStroke {
        moveTo(4f, 9f); lineTo(20f, 9f)
        moveTo(4f, 15f); lineTo(20f, 15f)
        moveTo(10f, 3f); lineTo(8f, 21f)
        moveTo(16f, 3f); lineTo(14f, 21f)
      }
    }
  }

  val Ban: ImageVector by lazy {
    strokeIcon("Ban") {
      lucideStroke {
        moveTo(12f, 2f)
        arcTo(10f, 10f, 0f, true, true, 11.99f, 2f)
        close()
        moveTo(4.93f, 4.93f); lineTo(19.07f, 19.07f)
      }
    }
  }

  val RotateCcw: ImageVector by lazy {
    strokeIcon("RotateCcw") {
      lucideStroke {
        moveTo(3f, 12f)
        arcTo(9f, 9f, 0f, true, false, 12f, 3f)
        arcTo(9.75f, 9.75f, 0f, false, false, 5.26f, 5.74f)
        lineTo(3f, 8f)
        moveTo(3f, 3f); lineTo(3f, 8f); lineTo(8f, 8f)
      }
    }
  }
}

package io.github.shumxin.liuli.feature.m3demo

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shumxin.liuli.adapter.material3.LiuliMaterialFab
import io.github.shumxin.liuli.adapter.material3.LiuliMaterialIconButton
import io.github.shumxin.liuli.adapter.material3.LiuliMaterialScaffold
import io.github.shumxin.liuli.adapter.material3.LiuliMaterialSurface
import io.github.shumxin.liuli.adapter.material3.LiuliMaterialTheme
import io.github.shumxin.liuli.core.backdrop.LocalLiuliBackdropState
import io.github.shumxin.liuli.core.backdrop.liuliBackdropSource
import io.github.shumxin.liuli.core.backdrop.rememberLiuliBackdropState
import io.github.shumxin.liuli.core.designsystem.LiuliBadge
import io.github.shumxin.liuli.core.designsystem.LiuliButton
import io.github.shumxin.liuli.core.designsystem.LiuliHairlineDivider
import io.github.shumxin.liuli.core.designsystem.LiuliIconButton
import io.github.shumxin.liuli.core.designsystem.LiuliInsetCard
import io.github.shumxin.liuli.core.designsystem.LiuliSurface
import io.github.shumxin.liuli.core.designsystem.LiuliSwitch
import io.github.shumxin.liuli.core.designsystem.LiuliTheme
import io.github.shumxin.liuli.core.designsystem.LiuliTopAppBar
import io.github.shumxin.liuli.core.designsystem.rememberLiuliScrollEdgeProgress
import io.github.shumxin.liuli.core.model.LiuliAccessibility
import io.github.shumxin.liuli.core.model.LiuliPerformanceMode
import io.github.shumxin.liuli.core.model.LiuliStyle
import io.github.shumxin.liuli.core.optics.ContinuousRoundedCornerShape
import kotlinx.coroutines.launch

private enum class DemoM3Palette(val label: String) {
  Dynamic("Dynamic"),
  SunsetRose("Rose"),
  ForestMint("Mint"),
  OceanTeal("Teal"),
}

/**
 * Interactive full-screen demonstration of `:adapter:material3`.
 *
 * Lets users switch Material 3 palettes (including Android 12+ wallpaper Dynamic Color) and
 * directly compare **Without Bridge** vs. **With `LiuliMaterialTheme` + `LiuliMaterialSurface`**
 * inside a full `LiuliMaterialScaffold` with native Material 3 `SnackbarHost` and `ImageVector`s.
 */
@Composable
fun Material3AdapterRoute(
  darkTheme: Boolean,
  onToggleDarkTheme: () -> Unit,
  onBack: () -> Unit,
  performanceMode: LiuliPerformanceMode = LiuliPerformanceMode.Balanced,
  accessibility: LiuliAccessibility = LiuliAccessibility(),
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val palettes = remember { DemoM3Palette.entries }
  var selectedPaletteIdx by remember { mutableIntStateOf(1) }
  val selectedPalette = palettes[selectedPaletteIdx]

  val m3ColorScheme = remember(selectedPalette, darkTheme, context) {
    resolveDemoColorScheme(
      palette = selectedPalette,
      darkTheme = darkTheme,
      context = context,
    )
  }

  val listState = rememberLazyListState()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var hybridSwitch by remember { mutableStateOf(true) }

  MaterialTheme(colorScheme = m3ColorScheme) {
    LiuliMaterialTheme(
      colorScheme = m3ColorScheme,
      darkTheme = darkTheme,
      performanceMode = performanceMode,
      accessibility = accessibility,
    ) {
      val liuliColors = LiuliTheme.colors
      val scrollEdgeProgress = rememberLiuliScrollEdgeProgress(listState)

      LiuliMaterialScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBarClearance = 80.dp,
        bottomBarClearance = 88.dp,
        topBar = {
          LiuliTopAppBar(
            title = "M3 Adapter",
            subtitle = "${selectedPalette.label} · ${if (darkTheme) "Dark" else "Light"}",
            scrollEdgeProgress = scrollEdgeProgress,
            navigationIcon = {
              LiuliMaterialIconButton(
                onClick = onBack,
                imageVector = ArrowBackVector,
                contentDescription = "Back to catalog",
              )
            },
            actions = {
              LiuliIconButton(onClick = onToggleDarkTheme) {
                BasicText(
                  text = if (darkTheme) "☀" else "☾",
                  style = TextStyle(
                    color = liuliColors.inkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                  ),
                )
              }
            },
          )
        },
        snackbarHost = {
          SnackbarHost(hostState = snackbarHostState)
        },
        floatingActionButton = {
          LiuliMaterialFab(
            onClick = {
              scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                  message = "M3 Snackbar over LiuliMaterialScaffold (${selectedPalette.label})",
                )
              }
            },
            imageVector = SparkVector,
            contentDescription = "Show Material 3 Snackbar",
            label = "M3 Snackbar",
          )
        },
      ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
          state = listState,
          modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(innerPadding),
          contentPadding = PaddingValues(
            start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
            top = innerPadding.calculateTopPadding(),
            end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
            bottom = innerPadding.calculateBottomPadding() + 32.dp,
          ),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          item(key = "palette_switcher") {
            LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
              Text(
                text = "1. Live MaterialTheme.colorScheme -> LiuliTheme",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                  "Tap Dynamic to inherit this device's Monet wallpaper palette, or switch presets to see Liuli tokens follow Material 3."
                } else {
                  "Switch Material 3 presets below to see Liuli colors follow MaterialTheme.colorScheme automatically."
                },
                color = liuliColors.inkSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
              )
              Spacer(Modifier.height(10.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                palettes.forEachIndexed { idx, palette ->
                  FilterChip(
                    selected = idx == selectedPaletteIdx,
                    onClick = { selectedPaletteIdx = idx },
                    label = { Text(text = palette.label, fontSize = 12.sp) },
                  )
                }
              }

              Spacer(Modifier.height(10.dp))
              LiuliHairlineDivider()
              Spacer(Modifier.height(10.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                TokenSwatch(label = "primary", color = liuliColors.accentBlue)
                TokenSwatch(label = "secondary", color = liuliColors.accentCyan)
                TokenSwatch(label = "tertiary", color = liuliColors.accentViolet)
                TokenSwatch(label = "error", color = liuliColors.accentCoral)
              }
            }
          }

          item(key = "before_after_comparison") {
            val comparisonBackdrop = rememberLiuliBackdropState()
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(ContinuousRoundedCornerShape(24.dp)),
            ) {
              Box(
                modifier = Modifier
                  .matchParentSize()
                  .liuliBackdropSource(comparisonBackdrop)
                  .background(
                    Brush.linearGradient(
                      colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.secondary,
                      ),
                      start = Offset.Zero,
                      end = Offset(920f, 520f),
                    )
                  ),
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val stripeColor = Color.White.copy(alpha = 0.14f)
                  val step = 28.dp.toPx()
                  var x = -size.height
                  while (x < size.width + size.height) {
                    drawLine(
                      color = stripeColor,
                      start = Offset(x, size.height),
                      end = Offset(x + size.height * 0.7f, 0f),
                      strokeWidth = 6.dp.toPx(),
                    )
                    x += step
                  }
                }
              }

              CompositionLocalProvider(LocalLiuliBackdropState provides comparisonBackdrop) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Text(
                    text = "2. Side-by-Side: Raw Core vs. :adapter:material3",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                  )

                  // A. Without adapter: ignores active M3 palette & does not adapt LocalContentColor
                  LiuliTheme(
                    darkTheme = darkTheme,
                    performanceMode = performanceMode,
                    accessibility = accessibility,
                  ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      Text(
                        text = "Without Adapter (default LiuliTheme + raw LiuliSurface)",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        LiuliSurface(
                          modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                          shape = LiuliTheme.shapes.capsule,
                          style = LiuliStyle.Control.copy(
                            tintColor = Color(0xFF1F2A44).copy(alpha = 0.62f),
                          ),
                          contentAlignment = Alignment.Center,
                        ) {
                          // M3 Text/Icon keep outer LocalContentColor (dark ink in Light mode!)
                          Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Icon(
                              imageVector = SparkVector,
                              contentDescription = null,
                              modifier = Modifier.size(16.dp),
                            )
                            Text(
                              text = "Unbridged M3 Text",
                              fontSize = 12.sp,
                              fontWeight = FontWeight.Medium,
                            )
                          }
                        }

                        LiuliButton(
                          text = "Fixed Blue",
                          primary = true,
                          onClick = {},
                        )
                      }
                    }
                  }

                  LiuliHairlineDivider()

                  // B. With :adapter:material3: synced palette + automatic LocalContentColor contrast
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      text = "With :adapter:material3 (LiuliMaterialTheme + LiuliMaterialSurface)",
                      color = Color.White.copy(alpha = 0.94f),
                      fontSize = 12.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      LiuliMaterialSurface(
                        modifier = Modifier
                          .weight(1f)
                          .height(46.dp),
                        shape = LiuliTheme.shapes.capsule,
                        style = LiuliStyle.Control.copy(
                          tintColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.56f),
                        ),
                        contentAlignment = Alignment.Center,
                      ) {
                        // LocalContentColor auto-flips to crisp White on tinted glass!
                        Row(
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Icon(
                            imageVector = CheckVector,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                          )
                          Text(
                            text = "Auto-Contrast M3",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                          )
                        }
                      }

                      LiuliButton(
                        text = selectedPalette.label,
                        primary = true,
                        onClick = {
                          scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar("LiuliButton follows M3 ${selectedPalette.label}!")
                          }
                        },
                      )
                    }
                  }
                }
              }
            }
          }

          item(key = "hybrid_coexistence") {
            LiuliInsetCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "3. Gradual Migration (M3 + Liuli Together)",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                LiuliBadge(text = "Synced", accentColor = liuliColors.accentBlue)
              }
              Spacer(Modifier.height(12.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Button(
                  onClick = {
                    scope.launch {
                      snackbarHostState.currentSnackbarData?.dismiss()
                      snackbarHostState.showSnackbar("Native M3 Button tapped")
                    }
                  },
                ) {
                  Text("M3 Button")
                }

                OutlinedButton(onClick = { hybridSwitch = !hybridSwitch }) {
                  Text("Toggle")
                }

                LiuliMaterialIconButton(
                  onClick = {
                    scope.launch {
                      snackbarHostState.currentSnackbarData?.dismiss()
                      snackbarHostState.showSnackbar("LiuliMaterialIconButton (ImageVector)")
                    }
                  },
                  imageVector = HeartVector,
                  contentDescription = "Favorite",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }

              Spacer(Modifier.height(12.dp))
              LiuliHairlineDivider()
              Spacer(Modifier.height(10.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("M3 Switch", fontSize = 13.sp)
                  Switch(checked = hybridSwitch, onCheckedChange = { hybridSwitch = it })
                }

                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Liuli Switch", fontSize = 13.sp)
                  LiuliSwitch(checked = hybridSwitch, onCheckedChange = { hybridSwitch = it })
                }
              }
            }
          }

          items(count = 8, key = { "m3_refract_strip_$it" }) { idx ->
            val shift = (idx * 37f) % 360f
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .clip(ContinuousRoundedCornerShape(20.dp))
                .background(
                  Brush.linearGradient(
                    colors = listOf(
                      MaterialTheme.colorScheme.primaryContainer,
                      Color.hsv((shift + 180f) % 360f, 0.58f, if (darkTheme) 0.45f else 0.85f),
                    ),
                    start = Offset.Zero,
                    end = Offset(860f, 180f),
                  )
                )
                .padding(horizontal = 18.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              Text(
                text = "Scroll Behind LiuliTopAppBar & LiuliMaterialFab #${idx + 1}",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TokenSwatch(
  label: String,
  color: Color,
) {
  val colors = LiuliTheme.colors
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier = Modifier
        .size(26.dp)
        .clip(CircleShape)
        .background(color),
    )
    Text(
      text = label,
      color = colors.inkSecondary,
      fontSize = 11.sp,
    )
  }
}

private fun resolveDemoColorScheme(
  palette: DemoM3Palette,
  darkTheme: Boolean,
  context: Context,
): ColorScheme = when (palette) {
  DemoM3Palette.Dynamic -> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
      if (darkTheme) darkColorScheme() else lightColorScheme()
    }
  }
  DemoM3Palette.SunsetRose -> if (darkTheme) {
    darkColorScheme(
      primary = Color(0xFFFF8A9D),
      onPrimary = Color(0xFF4A0817),
      primaryContainer = Color(0xFF6B1528),
      onPrimaryContainer = Color(0xFFFFD9DF),
      secondary = Color(0xFFFFB870),
      tertiary = Color(0xFFE0A3FF),
      background = Color(0xFF140D10),
      surface = Color(0xFF1A1115),
      surfaceContainerHigh = Color(0xFF2B1D23),
    )
  } else {
    lightColorScheme(
      primary = Color(0xFFD63259),
      onPrimary = Color.White,
      primaryContainer = Color(0xFFFFD9DF),
      onPrimaryContainer = Color(0xFF3E0013),
      secondary = Color(0xFFE07A22),
      tertiary = Color(0xFF8C4BC9),
      background = Color(0xFFFFF6F7),
      surface = Color(0xFFFFFBFC),
      surfaceContainerHigh = Color(0xFFFBE9EC),
    )
  }
  DemoM3Palette.ForestMint -> if (darkTheme) {
    darkColorScheme(
      primary = Color(0xFF5CE0A8),
      onPrimary = Color(0xFF003823),
      primaryContainer = Color(0xFF005235),
      onPrimaryContainer = Color(0xFF9AF7CC),
      secondary = Color(0xFF68D3E8),
      tertiary = Color(0xFFAED86A),
      background = Color(0xFF0C1411),
      surface = Color(0xFF111A16),
      surfaceContainerHigh = Color(0xFF1C2B24),
    )
  } else {
    lightColorScheme(
      primary = Color(0xFF0E8F5B),
      onPrimary = Color.White,
      primaryContainer = Color(0xFFB8F5D6),
      onPrimaryContainer = Color(0xFF002113),
      secondary = Color(0xFF007E99),
      tertiary = Color(0xFF4F7D18),
      background = Color(0xFFF3FBF7),
      surface = Color(0xFFFAFFFC),
      surfaceContainerHigh = Color(0xFFE4F4EC),
    )
  }
  DemoM3Palette.OceanTeal -> if (darkTheme) {
    darkColorScheme(
      primary = Color(0xFF5CD4FF),
      onPrimary = Color(0xFF003547),
      primaryContainer = Color(0xFF004D66),
      onPrimaryContainer = Color(0xFFC2EBFF),
      secondary = Color(0xFF82B1FF),
      tertiary = Color(0xFFB39DDB),
      background = Color(0xFF0A1217),
      surface = Color(0xFF0F181E),
      surfaceContainerHigh = Color(0xFF1A2832),
    )
  } else {
    lightColorScheme(
      primary = Color(0xFF006D93),
      onPrimary = Color.White,
      primaryContainer = Color(0xFFC2EBFF),
      onPrimaryContainer = Color(0xFF001F2B),
      secondary = Color(0xFF2B5FD9),
      tertiary = Color(0xFF6B4EC9),
      background = Color(0xFFF2F8FC),
      surface = Color(0xFFFAFDFF),
      surfaceContainerHigh = Color(0xFFE3F0F7),
    )
  }
}

private val ArrowBackVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "ArrowBack",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(fill = SolidColor(Color.White)) {
      moveTo(20f, 11f)
      horizontalLineTo(7.83f)
      lineTo(13.42f, 5.41f)
      lineTo(12f, 4f)
      lineTo(4f, 12f)
      lineTo(12f, 20f)
      lineTo(13.41f, 18.59f)
      lineTo(7.83f, 13f)
      horizontalLineTo(20f)
      close()
    }
  }.build()
}

private val SparkVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "Spark",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(fill = SolidColor(Color.White)) {
      moveTo(12f, 2f)
      lineTo(14.6f, 9.4f)
      lineTo(22f, 12f)
      lineTo(14.6f, 14.6f)
      lineTo(12f, 22f)
      lineTo(9.4f, 14.6f)
      lineTo(2f, 12f)
      lineTo(9.4f, 9.4f)
      close()
    }
  }.build()
}

private val CheckVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "Check",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(fill = SolidColor(Color.White)) {
      moveTo(9f, 16.17f)
      lineTo(4.83f, 12f)
      lineTo(3.41f, 13.41f)
      lineTo(9f, 19f)
      lineTo(21f, 7f)
      lineTo(19.59f, 5.59f)
      close()
    }
  }.build()
}

private val HeartVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "Heart",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).apply {
    path(fill = SolidColor(Color.White)) {
      moveTo(12f, 21.35f)
      lineTo(10.55f, 20.03f)
      curveTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
      curveTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
      curveTo(9.24f, 3f, 10.91f, 3.81f, 12f, 5.09f)
      curveTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
      curveTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
      curveTo(22f, 12.28f, 18.6f, 15.36f, 13.45f, 20.04f)
      close()
    }
  }.build()
}

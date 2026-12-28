# Liuli（琉璃）

[English](README.md) | **简体中文**

[![CI](https://github.com/shumxin/Liuli/actions/workflows/ci.yml/badge.svg)](https://github.com/shumxin/Liuli/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-API_26%2B_(AGSL_API_33%2B)-3DDC84?logo=android&logoColor=white)](android/README.md)
[![HarmonyOS](https://img.shields.io/badge/HarmonyOS-API_15%2B_(ovCompose)-0A59F7)](harmony/README.md)
[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin_Multiplatform-Compose-7F52FF?logo=kotlin&logoColor=white)](shared/)

**Liuli（`io.github.shumxin.liuli`）** 是一套跨平台 **Liquid Glass（液态玻璃）** 光学设计系统与组件库，基于 **Kotlin Multiplatform Compose** 构建——在 **Android** 与 **HarmonyOS** 之间 100% 共享 UI 组件、阻尼弹簧物理与 AGSL/SkSL 着色器，并基于同一份设计规范（[`spec/`](spec/README.md)）规划原生 **iOS** SwiftUI/Metal 实现。

> 光学着色器管线、弹簧物理与核心交互深度致敬并移植自 [**bilalgursen/liquid-glass**](https://github.com/bilalgursen/liquid-glass)，基于 KMP Compose（AGSL / SkSL）面向 Android 与 HarmonyOS 原生重构。

<p align="center">
  <a href="https://github.com/shumxin/Liuli/releases/download/v0.1.0/liuli-showcase-1080p.mp4">
    <picture>
      <source media="(prefers-reduced-motion: reduce)" srcset="docs/media/showcase-still.png">
      <img src="docs/media/showcase.webp" width="100%" alt="Liuli 液态玻璃组件实机演示：LiuliNavBar、LiuliButton、LiuliTabs、LiuliSwitch、LiuliDialog、LiuliCarousel 与 LiuliSweep 60fps 效果。">
    </picture>
  </a>
  <br>
  <sub>Android &amp; HarmonyOS · 1080p 真机实录演示 · <a href="https://github.com/shumxin/Liuli/releases/download/v0.1.0/liuli-showcase-1080p.mp4">观看完整 44 秒 60fps MP4 ↗</a></sub>
</p>

---

## 核心特性

- **实时光学着色器（AGSL & SkSL 跨端共享）**：单 Pass 融合边缘折射、色散、三层内倒角深度阴影、Studio 菲涅尔边缘高光、按压背光晕染、底部暖色焦散与液态融球形变——10 套核心着色器在 Android（`RuntimeShader`）与 HarmonyOS（Skiko `RuntimeEffect`）间原样复用。
- **精准 G2 曲率连续圆角**：内置适配 KMP 的 [**Kyant0/Shapes**](third-party/shapes/README.md)（`com.kyant.shapes`），为卡片、胶囊、弹窗与交互控件提供与 iOS 同源的 G2 连续曲率圆角。
- **真实阻尼弹簧物理动效**：基于解析阻尼弹簧驱动交互透镜放大（`LiuliNavBar`、`LiuliTabs`、`LiuliSwitch`、`LiuliSlider`）、按压拖拽凝胶形变（`LiuliButton`）与水滴液态融合（`LiuliActionButton`、`LiuliSelect`）。
- **零 Material 3 强绑定**：`:shared:core:*` 仅依赖 Compose Foundation / UI / Animation；Android 侧可选的 Material 3 适配桥接独立位于 `:android:adapter:material3`。
- **生产级性能与优雅降级**：HWUI `RenderNode` 硬件层缓存、共享降采样模糊背景层、零逐帧重组热路径，并自动按系统能力与无障碍设置降级（`FullAgsl` -> `BlurFallback` -> `ScrimFallback`，完整支持 `reduceTransparency` / `reduceMotion` / `highContrast`）。

---

## 平台支持

| 平台 | 目录 | 状态 | 渲染技术栈 |
| --- | --- | --- | --- |
| **Android** | [`shared/`](shared/) + [`android/`](android/README.md) | 已支持（`minSdk 26`） | KMP Compose + API 33+ AGSL（`RuntimeShader` / `RenderEffect`）+ HWUI `RenderNode` 硬件层与共享模糊层；API 31–32 硬件模糊降级；API 26–30 轻量蒙层降级 |
| **HarmonyOS** | [`shared/`](shared/) + [`harmony/`](harmony/README.md) | 已支持（`API 15+`） | KMP Compose（`Tencent ovCompose` `1.6.1-KBA-007`）+ Skiko SkSL（`RuntimeEffect`）+ 二级背景/着色器缓存与自适应降采样 |
| **iOS** | [`ios/`](ios/README.md) | 规划中 | 原生 SwiftUI / UIKit — iOS 26+ 原生 `.glassEffect()` / `GlassEffectContainer`，iOS 17–25 Metal 降级 |

---

## 组件一览

`:shared:core:designsystem` 提供 **40+ 液态玻璃组件**，Catalog 展示应用内置 **26 个可交互组件标本页**：

| 分类 | 组件列表 |
| --- | --- |
| **操作 (Actions)** | `LiuliButton`（Clear/Tinted、按压光晕与拖拽形变）、`LiuliIconButton`、`LiuliActionButton`（水滴液态融合）、`LiuliButtonGroup`、`LiuliSlideToConfirm`、`LiuliFab`、`LiuliActionBar` |
| **导航 (Navigation)** | `LiuliNavBar`（晶体拖拽透镜 + 滚动自动折叠）、`LiuliTabs` / `LiuliSegmentedControl`、`LiuliTabBar`、`LiuliTopAppBar`、`LiuliCollapsingTopAppBar`、`LiuliFloatingToolbar` |
| **选择与输入 (Selection & Inputs)** | `LiuliSwitch`（透镜悬浮 + 加载态）、`LiuliSlider`（放大透镜滑块 + 分段吸附点位）、`LiuliCheckbox`（折射盖帽）、`LiuliInput`、`LiuliSearchBar`、`LiuliSelect`（液态拉伸展开）、`LiuliWheelPicker`、`LiuliDateReel`、`LiuliCounter` |
| **浮层与反馈 (Overlays & Feedback)** | `LiuliDialog` / `LiuliConfirmDialog` / `LiuliChoiceDialog` / `LiuliLoadingDialog`、`LiuliBottomSheet`、`LiuliDropdownMenu`、`LiuliPopover`、`LiuliToastHost` / `LiuliToaster`、`LiuliBadge`（流光跑马灯透镜）、`LiuliProgressBar`、`LiuliCircularProgress`、`LiuliSpinner`、`LiuliProgressPill` |
| **容器与表面 (Containers & Surfaces)** | `LiuliSurface`、`LiuliScaffold`、`LiuliCard` / `LiuliInsetCard`、`LiuliCarousel`、`LiuliAccordion`、`LiuliSweepHost` |

---

## 快速上手

使用 `LiuliTheme` 包裹界面，并将底层背景与悬浮液态玻璃控件放入 `LiuliBackdropHost`（或直接使用 `LiuliScaffold` 自动接管顶栏/底栏背景采集）：

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.shumxin.liuli.core.backdrop.LiuliBackdropHost
import io.github.shumxin.liuli.core.designsystem.*

@Composable
fun LiquidGlassScreen() {
  var enabled by remember { mutableStateOf(true) }
  var volume by remember { mutableFloatStateOf(0.6f) }

  LiuliTheme(darkTheme = true) {
    LiuliBackdropHost(
      modifier = Modifier.fillMaxSize(),
      // 可选：当背景内容不会逐帧变化时设置 staticContentKey，可跳过重复录制并复用模糊层缓存
      staticContentKey = "hero_gradient",
      content = {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.linearGradient(
                listOf(Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFFDB2777))
              )
            )
        )
      },
      overlay = {
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          LiuliButton(
            text = "Play Glass",
            onClick = { enabled = !enabled },
          )
          LiuliSwitch(
            checked = enabled,
            onCheckedChange = { enabled = it },
          )
          LiuliSlider(
            value = volume,
            onValueChange = { volume = it },
            step = 0.2f,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
    )
  }
}
```

> **关于示例图标资源**：`:shared:feature:icons` 中的矢量图标仅用于 Catalog 演示，不会打包进 `:shared:core:designsystem` 核心库，接入方可自由替换自己的图标体系。

---

## 性能基准测试

仓库内置双端共享的 **Heavy Benchmark Lab**（[`LiuliBenchmarkLab.kt`](shared/catalog/src/commonMain/kotlin/io/github/shumxin/liuli/catalog/shared/LiuliBenchmarkLab.kt)），可从应用内 **Controls** 页打开，或在 Android 上通过 Intent 参数直达单个压测场景：

```bash
adb shell am start -n io.github.shumxin.liuli.catalog/.MainActivity \
  --es benchmark_case scrolling_glass_list
```

### Android 真机实测 — Pixel 4a (5G)
*Snapdragon 765G · Adreno 620 · Android 14 (API 34) · 1080x2340 @ 60Hz · Profileable Release + AOT（`cmd package compile -m speed`）*

| 重载压测场景 | 指标 | 优化前 | 优化后 | 提升 |
| --- | --- | :---: | :---: | :---: |
| **`scrolling_glass_list`**<br>40 张玻璃卡片高速滚动 | 掉帧率 (Janky) | 44.8% | **1.3%** | **-97.1%** |
| | 帧总耗时 (avg) | 81.7 ms | **20.3 ms** | **4.0x 提速** |
| | GPU P50 / P90 / P99 | 23 / >4000 / >4000 ms | **9 / 9 / 16 ms** | 稳跑 60 FPS |
| **`heavy_frost`**<br>3 块全宽 24/30/36dp 重度磨砂 + 弹窗 | 掉帧率 (Janky) | 40.9% | **0.4%** | **-99.0%** |
| | 帧总耗时 (avg) | 80.7 ms | **30.8 ms** | **2.6x 提速** |
| | GPU P50 / P90 / P99 | 22 / >4000 / >4000 ms | **11 / 12 / 13 ms** | 稳跑 60 FPS |
| **`interactive_lens`**<br>NavBar 透镜 + Tabs + Slider 连续拖拽 | 掉帧率 (Janky) | 5.5% | **0.5%** | **-90.9%** |
| | GPU P50 / P90 | 16 / 24 ms | **14 / 19 ms** | 顺滑 60 FPS |
| **`glass_matrix`**（极限压力）<br>同屏 24 块实时玻璃叠加 60fps 动效背景 | P50 / P90 / P99 | 97 / 105 / 113 ms | **73 / 81 / 81 ms** | **-23% ~ -28%** |

### HarmonyOS — 6 场景性能套件（`ovCompose` Skiko）
*基于 `hidumper` 在静置、列表滚动、NavBar 拖拽、分类筛选、卡片展示与控件操作 6 个场景下实测：*

- **CPU 占用**：6 个场景全面下降 **19% – 50%**（如 NavBar 拖拽主线程 `76.9% -> 48.0%`，列表滚动均值 `41.3% -> 28.4%`）。
- **Native Heap 内存**：6 个场景全面下降 **39% – 56%**（`63.7–82.9 MB -> 31.5–44.5 MB`），得益于自适应降采样与 Skiko `Managed` 资源确定性回收。

---

## 仓库结构

```text
Liuli/
├── spec/                  # 跨端唯一事实源：设计 Token、弹簧参数与动效黄金测试向量
├── third-party/shapes/    # 本地适配的 Kyant0/Shapes (v1.2.1)，支持 androidTarget + ohosArm64
├── build-logic/           # 共享 KMP + Android + ovCompose 约定插件与 LICENSE/NOTICE 自动打包
├── shared/                # Android 与 HarmonyOS 共享的 KMP Compose 模块
│   ├── core/              # model、motion、backdrop、optics（10 套共享着色器）、designsystem
│   ├── feature/           # components（26 个标本页）、gallery、overlays、controls、icons（仅演示）
│   └── catalog/           # 共享 LiuliCatalogApp、LiuliBenchmarkLab 与 HarmonyOS libliuli_shared.so 导出
├── android/               # Android 专属扩展（adapter:material3、feature:m3demo）与 app-catalog 宿主
├── harmony/               # HarmonyOS DevEco Studio 宿主工程（ArkUI Compose XComponent）
├── ios/                   # iOS 原生 SwiftUI/UIKit 组件库与 Catalog（规划中）
├── LICENSE                # Apache License, Version 2.0
└── NOTICE                 # 第三方版权与开源协议声明
```

---

## 本地构建与运行

> **工具链说明**：本 Monorepo 当前采用腾讯 `ovCompose` KMP 工具链（`Kotlin 2.4.21-KBA-010`、`Compose Multiplatform 1.6.1-KBA-007`，详见 [`settings.gradle.kts`](settings.gradle.kts) 与 [`gradle/libs.versions.toml`](gradle/libs.versions.toml)），以保证单套构建同时产出 Android APK 与 HarmonyOS `ohosArm64` 动态库。推荐使用 **JDK 17**。

### Android

```bash
./gradlew testDebugUnitTest
./gradlew :android:app-catalog:assembleDebug :android:app-catalog:assembleRelease
```

### HarmonyOS

```bash
./gradlew :shared:catalog:syncDebugOhosBinaries
cd harmony
ohpm install --all
hvigorw assembleHap --no-daemon
```

更多模块依赖图与平台细节请参阅 [`android/README.md`](android/README.md)、[`harmony/README.md`](harmony/README.md) 与 [`spec/README.md`](spec/README.md)。

---

## 致谢

- **[Liquid Glass UI (`bilalgursen/liquid-glass`)](https://github.com/bilalgursen/liquid-glass)**（[文档](https://liquidglass.onemorethink.dev)）— MIT License（`Copyright (c) 2026 Bilal Abdullah Gürşen`）。Liuli 的 AGSL/SkSL 光学折射与光照管线、弹簧物理参数、交互编排与部分展示案例源自或受该项目启发。
- **[Kyant0/Shapes (`Kyant0/Shapes`)](https://github.com/Kyant0/Shapes)** — Apache License 2.0（`Copyright (C) 2026 Kyant`）。以 `v1.2.1` 源码方式内置于 [`third-party/shapes`](third-party/shapes/README.md)，为 Android 与 HarmonyOS 提供精准的 G2 曲率连续圆角。
- **[Tencent ovCompose (`Tencent-TDS/ovCompose-sample`)](https://github.com/Tencent-TDS/ovCompose-sample)** — Apache License 2.0（`Copyright (C) 2025 THL A29 Limited`）。提供 HarmonyOS（`ohosArm64`）端的 Compose Multiplatform 与 Skiko SkSL 运行时桥接能力。
- **[Lucide Icons](https://lucide.dev)** — ISC License。少量矢量路径仅用于演示模块（`:shared:feature:icons`）。
- **[Now in Android](https://github.com/android/nowinandroid)** — Apache License 2.0。参考其单向依赖 Gradle 模块化与 `build-logic` 约定插件结构。

---

## 开源协议

Copyright 2026 shumxin.

本项目基于 **Apache License, Version 2.0** 协议开源——详情请查阅 [LICENSE](LICENSE)，第三方版权与归属声明请查阅 [NOTICE](NOTICE)。

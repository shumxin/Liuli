package io.github.shumxin.liuli.core.model

/**
 * Returns the platform API level for [LiuliCapabilities.resolveTier].
 * On Android this returns `Build.VERSION.SDK_INT`; on HarmonyOS (`ovCompose` + Skiko SkSL)
 * this returns `35` so full real-time SkSL optics are enabled by default.
 */
expect fun liuliPlatformSdkInt(): Int

/**
 * Human-readable platform & rendering tier label for diagnostics / catalog chrome.
 */
expect fun liuliPlatformBanner(tier: LiuliRenderTier): String

package io.github.shumxin.liuli.core.model

actual fun liuliPlatformSdkInt(): Int = 35

actual fun liuliPlatformBanner(tier: LiuliRenderTier): String =
  "${tier.name} · HarmonyOS SkSL"

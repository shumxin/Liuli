package io.github.shumxin.liuli.core.model

import android.os.Build

actual fun liuliPlatformSdkInt(): Int = Build.VERSION.SDK_INT

actual fun liuliPlatformBanner(tier: LiuliRenderTier): String =
  "${tier.name} · API ${Build.VERSION.SDK_INT}"

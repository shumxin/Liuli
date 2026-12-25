plugins {
  alias(libs.plugins.liuli.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liuli.feature.m3demo"
}

dependencies {
  implementation(projects.shared.core.model)
  implementation(projects.shared.core.motion)
  implementation(projects.shared.core.backdrop)
  implementation(projects.shared.core.optics)
  implementation(projects.shared.core.designsystem)
  implementation(projects.android.adapter.material3)
}

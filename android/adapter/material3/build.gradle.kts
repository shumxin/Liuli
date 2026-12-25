plugins {
  alias(libs.plugins.liuli.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liuli.adapter.material3"
}

dependencies {
  api(projects.shared.core.designsystem)
  api(libs.androidx.compose.material3)
}

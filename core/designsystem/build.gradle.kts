plugins {
  alias(libs.plugins.liuli.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liuli.core.designsystem"
}

dependencies {
  api(projects.core.model)
  api(projects.core.motion)
  api(projects.core.backdrop)
  api(projects.core.optics)
}

plugins {
  alias(libs.plugins.liuli.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liuli.core.motion"
}

dependencies {
  api(projects.core.model)
}

plugins {
  alias(libs.plugins.liuli.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liuli.core.backdrop"
}

dependencies {
  api(projects.core.model)
}

plugins {
  alias(libs.plugins.liuli.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liuli.core.optics"
}

dependencies {
  api(projects.core.model)
  api(projects.core.backdrop)
  api(projects.core.motion)
  api(libs.kyant.shapes)
}

plugins {
  alias(libs.plugins.liquidglass.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liquidglass.core.optics"
}

dependencies {
  api(projects.core.model)
  api(projects.core.backdrop)
  api(projects.core.motion)
}

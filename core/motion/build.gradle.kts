plugins {
  alias(libs.plugins.liquidglass.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liquidglass.core.motion"
}

dependencies {
  api(projects.core.model)
}

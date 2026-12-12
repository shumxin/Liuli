plugins {
  alias(libs.plugins.liquidglass.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liquidglass.core.backdrop"
}

dependencies {
  api(projects.core.model)
}

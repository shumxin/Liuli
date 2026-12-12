plugins {
  alias(libs.plugins.liquidglass.android.library.compose)
}

android {
  namespace = "io.github.shumxin.liquidglass.core.designsystem"
}

dependencies {
  api(projects.core.model)
  api(projects.core.motion)
  api(projects.core.backdrop)
  api(projects.core.optics)
}

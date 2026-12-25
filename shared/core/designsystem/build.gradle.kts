plugins {
  alias(libs.plugins.liuli.kmp.compose)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.shared.core.model)
      api(projects.shared.core.motion)
      api(projects.shared.core.backdrop)
      api(projects.shared.core.optics)
    }
  }
}

android {
  namespace = "io.github.shumxin.liuli.core.designsystem"
}

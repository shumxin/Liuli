plugins {
  alias(libs.plugins.liuli.kmp.compose)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      implementation(projects.shared.core.model)
      implementation(projects.shared.core.motion)
      implementation(projects.shared.core.backdrop)
      implementation(projects.shared.core.optics)
      implementation(projects.shared.core.designsystem)
      implementation(projects.shared.feature.icons)
    }
  }
}

android {
  namespace = "io.github.shumxin.liuli.feature.components"
}

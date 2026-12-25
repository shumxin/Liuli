plugins {
  alias(libs.plugins.liuli.kmp.compose)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.shared.core.model)
    }
  }
}

android {
  namespace = "io.github.shumxin.liuli.core.backdrop"
}

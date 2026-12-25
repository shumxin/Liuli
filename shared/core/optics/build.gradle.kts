plugins {
  alias(libs.plugins.liuli.kmp.compose)
}

kotlin {
  sourceSets {
    commonMain.dependencies {
      api(projects.thirdParty.shapes)
      api(projects.shared.core.model)
      api(projects.shared.core.motion)
      api(projects.shared.core.backdrop)
    }
  }
}

android {
  namespace = "io.github.shumxin.liuli.core.optics"
}

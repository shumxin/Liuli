plugins {
  alias(libs.plugins.liuli.android.application.compose)
}

android {
  namespace = "io.github.shumxin.liuli.catalog"

  defaultConfig {
    applicationId = "io.github.shumxin.liuli.catalog"
    versionCode = 1
    versionName = "0.1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      signingConfig = signingConfigs.getByName("debug")
    }
  }
}

dependencies {
  implementation(projects.core.model)
  implementation(projects.core.motion)
  implementation(projects.core.backdrop)
  implementation(projects.core.optics)
  implementation(projects.core.designsystem)
  implementation(projects.feature.gallery)
  implementation(projects.feature.components)
  implementation(projects.feature.overlays)
  implementation(projects.feature.controls)
  implementation(projects.feature.m3demo)
}

plugins {
  alias(libs.plugins.liquidglass.android.application.compose)
}

android {
  namespace = "io.github.shumxin.liquidglass.catalog"

  defaultConfig {
    applicationId = "io.github.shumxin.liquidglass.catalog"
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
  implementation(projects.feature.controls)
}

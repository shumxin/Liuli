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
  implementation(projects.shared.catalog)
  implementation(projects.android.feature.m3demo)
}

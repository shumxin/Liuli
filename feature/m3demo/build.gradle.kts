plugins {
  alias(libs.plugins.liuli.android.feature)
}

android {
  namespace = "io.github.shumxin.liuli.feature.m3demo"
}

dependencies {
  implementation(projects.adapter.material3)
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  `kotlin-dsl`
}

group = "io.github.shumxin.liquidglass.buildlogic"

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
  compilerOptions {
    jvmTarget = JvmTarget.JVM_17
  }
}

dependencies {
  compileOnly(libs.android.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.compose.gradlePlugin)
}

gradlePlugin {
  plugins {
    register("androidLibrary") {
      id = "liquidglass.android.library"
      implementationClass = "io.github.shumxin.liquidglass.buildlogic.AndroidLibraryConventionPlugin"
    }
    register("androidLibraryCompose") {
      id = "liquidglass.android.library.compose"
      implementationClass = "io.github.shumxin.liquidglass.buildlogic.AndroidLibraryComposeConventionPlugin"
    }
    register("androidApplication") {
      id = "liquidglass.android.application"
      implementationClass = "io.github.shumxin.liquidglass.buildlogic.AndroidApplicationConventionPlugin"
    }
    register("androidApplicationCompose") {
      id = "liquidglass.android.application.compose"
      implementationClass = "io.github.shumxin.liquidglass.buildlogic.AndroidApplicationComposeConventionPlugin"
    }
    register("androidFeature") {
      id = "liquidglass.android.feature"
      implementationClass = "io.github.shumxin.liquidglass.buildlogic.AndroidFeatureConventionPlugin"
    }
  }
}

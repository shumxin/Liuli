import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  `kotlin-dsl`
}

group = "io.github.shumxin.liuli.buildlogic"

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
  compileOnly(libs.compose.compiler.gradlePlugin)
  compileOnly(libs.compose.multiplatform.gradlePlugin)
}

gradlePlugin {
  plugins {
    register("kmpLibrary") {
      id = "liuli.kmp.library"
      implementationClass = "io.github.shumxin.liuli.buildlogic.KmpLibraryConventionPlugin"
    }
    register("kmpCompose") {
      id = "liuli.kmp.compose"
      implementationClass = "io.github.shumxin.liuli.buildlogic.KmpComposeConventionPlugin"
    }
    register("androidLibrary") {
      id = "liuli.android.library"
      implementationClass = "io.github.shumxin.liuli.buildlogic.AndroidLibraryConventionPlugin"
    }
    register("androidLibraryCompose") {
      id = "liuli.android.library.compose"
      implementationClass = "io.github.shumxin.liuli.buildlogic.AndroidLibraryComposeConventionPlugin"
    }
    register("androidApplication") {
      id = "liuli.android.application"
      implementationClass = "io.github.shumxin.liuli.buildlogic.AndroidApplicationConventionPlugin"
    }
    register("androidApplicationCompose") {
      id = "liuli.android.application.compose"
      implementationClass = "io.github.shumxin.liuli.buildlogic.AndroidApplicationComposeConventionPlugin"
    }
  }
}

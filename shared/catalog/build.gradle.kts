plugins {
  alias(libs.plugins.liuli.kmp.compose)
}

kotlin {
  ohosArm64 {
    binaries.sharedLib {
      baseName = "liuli_shared"
      export(libs.compose.multiplatform.export)
    }
  }

  sourceSets {
    commonMain.dependencies {
      api(projects.shared.core.model)
      api(projects.shared.core.motion)
      api(projects.shared.core.backdrop)
      api(projects.shared.core.optics)
      api(projects.shared.core.designsystem)
      implementation(projects.shared.feature.icons)
      api(projects.shared.feature.components)
      api(projects.shared.feature.gallery)
      api(projects.shared.feature.overlays)
      api(projects.shared.feature.controls)
    }

    androidMain.dependencies {
      implementation(libs.androidx.activity.compose)
    }

    val ohosArm64Main by getting {
      dependencies {
        api(libs.compose.multiplatform.export)
      }
    }
  }
}

android {
  namespace = "io.github.shumxin.liuli.catalog.shared"
}

listOf("Debug", "Release").forEach { buildType ->
  val lower = buildType.lowercase()
  tasks.register<Copy>("sync${buildType}OhosBinaries") {
    group = "harmony"
    description = "Build and copy $lower libliuli_shared.so + header into harmony/entry."
    dependsOn("link${buildType}SharedOhosArm64")
    into(rootProject.file("harmony"))
    from(layout.buildDirectory.file("bin/ohosArm64/${lower}Shared/libliuli_shared_api.h")) {
      into("entry/src/main/cpp/include/")
    }
    from(layout.buildDirectory.file("bin/ohosArm64/${lower}Shared/libliuli_shared.so")) {
      into("entry/libs/arm64-v8a/")
    }
  }
}

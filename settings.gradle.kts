rootProject.name = "Liuli"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  includeBuild("build-logic")
  repositories {
    maven("https://mirrors.tencent.com/nexus/repository/maven-tencent")
    maven("https://mirrors.tencent.com/nexus/repository/maven-public")
    google {
      mavenContent {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    maven("https://mirrors.tencent.com/nexus/repository/maven-tencent")
    maven("https://mirrors.tencent.com/nexus/repository/maven-public")
    google {
      mavenContent {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google")
      }
    }
    mavenCentral()
  }
}

include(":third-party:shapes")

include(":shared:core:model")
include(":shared:core:motion")
include(":shared:core:backdrop")
include(":shared:core:optics")
include(":shared:core:designsystem")

include(":shared:feature:icons")
include(":shared:feature:components")
include(":shared:feature:gallery")
include(":shared:feature:overlays")
include(":shared:feature:controls")

include(":shared:catalog")

include(":android:adapter:material3")
include(":android:feature:m3demo")
include(":android:app-catalog")

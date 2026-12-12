pluginManagement {
  includeBuild("build-logic")
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "liuli"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":core:model")
include(":core:motion")
include(":core:backdrop")
include(":core:optics")
include(":core:designsystem")

include(":adapter:material3")

include(":feature:gallery")
include(":feature:components")
include(":feature:overlays")
include(":feature:controls")
include(":feature:m3demo")

include(":app-catalog")

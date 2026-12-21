package io.github.shumxin.liuli.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.register

internal object AndroidConfig {
  const val COMPILE_SDK = 37
  const val MIN_SDK = 26
  const val TARGET_SDK = 36
}

/**
 * Packages the root `LICENSE` and `NOTICE` files into `META-INF/LIULI-LICENSE` and
 * `META-INF/LIULI-NOTICE` so every published AAR and APK retains Apache-2.0 and upstream
 * MIT attribution notices.
 */
@CacheableTask
abstract class SyncLiuliNoticeResourcesTask : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val licenseFile: RegularFileProperty

  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val noticeFile: RegularFileProperty

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  fun sync() {
    val metaInf = outputDir.get().asFile.resolve("META-INF")
    metaInf.mkdirs()
    licenseFile.get().asFile.copyTo(metaInf.resolve("LIULI-LICENSE"), overwrite = true)
    noticeFile.get().asFile.copyTo(metaInf.resolve("LIULI-NOTICE"), overwrite = true)
  }
}

private fun Project.registerLiuliNoticeResourcesTask(variantName: String) =
  tasks.register<SyncLiuliNoticeResourcesTask>(
    "sync${variantName.replaceFirstChar { it.uppercase() }}LiuliNoticeResources",
  ) {
    val repoRootDir = rootProject.layout.projectDirectory.dir("..")
    licenseFile.set(repoRootDir.file("LICENSE"))
    noticeFile.set(repoRootDir.file("NOTICE"))
  }

class AndroidLibraryConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      group = "io.github.shumxin.liuli"
      pluginManager.apply("com.android.library")

      extensions.configure<LibraryExtension> {
        compileSdk = AndroidConfig.COMPILE_SDK

        defaultConfig {
          minSdk = AndroidConfig.MIN_SDK
          testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
          consumerProguardFiles("consumer-rules.pro")
        }

        compileOptions {
          sourceCompatibility = JavaVersion.VERSION_17
          targetCompatibility = JavaVersion.VERSION_17
        }
      }

      extensions.configure<LibraryAndroidComponentsExtension> {
        onVariants { variant ->
          val taskProvider = registerLiuliNoticeResourcesTask(variant.name)
          variant.sources.resources?.addGeneratedSourceDirectory(
            taskProvider,
            SyncLiuliNoticeResourcesTask::outputDir,
          )
        }
      }

      dependencies {
        add("testImplementation", libs.findLibrary("junit").get())
      }
    }
  }
}

class AndroidLibraryComposeConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("liuli.android.library")
      pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

      extensions.configure<LibraryExtension> {
        buildFeatures {
          compose = true
        }
      }

      dependencies {
        add("implementation", libs.findLibrary("androidx-compose-runtime").get())
        add("implementation", libs.findLibrary("androidx-compose-ui").get())
        add("implementation", libs.findLibrary("androidx-compose-ui-graphics").get())
        add("implementation", libs.findLibrary("androidx-compose-foundation").get())
        add("implementation", libs.findLibrary("androidx-compose-animation").get())
        add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
        add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())
      }
    }
  }
}

class AndroidApplicationConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("com.android.application")

      extensions.configure<ApplicationExtension> {
        compileSdk = AndroidConfig.COMPILE_SDK

        defaultConfig {
          minSdk = AndroidConfig.MIN_SDK
          targetSdk = AndroidConfig.TARGET_SDK
        }

        compileOptions {
          sourceCompatibility = JavaVersion.VERSION_17
          targetCompatibility = JavaVersion.VERSION_17
        }

        packaging {
          resources {
            pickFirsts += setOf("META-INF/LIULI-LICENSE", "META-INF/LIULI-NOTICE")
          }
        }
      }

      extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
          val taskProvider = registerLiuliNoticeResourcesTask(variant.name)
          variant.sources.resources?.addGeneratedSourceDirectory(
            taskProvider,
            SyncLiuliNoticeResourcesTask::outputDir,
          )
        }
      }

      dependencies {
        add("testImplementation", libs.findLibrary("junit").get())
      }
    }
  }
}

class AndroidApplicationComposeConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("liuli.android.application")
      pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

      extensions.configure<ApplicationExtension> {
        buildFeatures {
          compose = true
        }
      }

      dependencies {
        add("implementation", libs.findLibrary("androidx-activity-compose").get())
        add("implementation", libs.findLibrary("androidx-compose-runtime").get())
        add("implementation", libs.findLibrary("androidx-compose-ui").get())
        add("implementation", libs.findLibrary("androidx-compose-foundation").get())
        add("implementation", libs.findLibrary("androidx-compose-animation").get())
      }
    }
  }
}

class AndroidFeatureConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("liuli.android.library.compose")

      dependencies {
        add("implementation", project(":core:model"))
        add("implementation", project(":core:motion"))
        add("implementation", project(":core:backdrop"))
        add("implementation", project(":core:optics"))
        add("implementation", project(":core:designsystem"))
      }
    }
  }
}

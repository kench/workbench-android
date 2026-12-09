package tv.kenley.workbench.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Hilt with KSP, including Hilt's Robolectric test support. */
class HiltConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("com.google.devtools.ksp")
      pluginManager.apply("com.google.dagger.hilt.android")
      dependencies {
        add("implementation", libs.lib("hilt-android"))
        add("ksp", libs.lib("hilt-compiler"))
        add("testImplementation", libs.lib("hilt-android-testing"))
        add("kspTest", libs.lib("hilt-compiler"))
        // Dagger reads Kotlin metadata with the kotlin-metadata-jvm it ships with, which can
        // lag behind the Kotlin compiler: a newer Kotlin writes metadata it refuses. Its
        // processor gets the one matching our Kotlin (google/dagger#5415).
        constraints {
          add("ksp", libs.lib("kotlin-metadata-jvm"))
          add("kspTest", libs.lib("kotlin-metadata-jvm"))
        }
      }
    }
  }
}

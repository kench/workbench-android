package tv.kenley.workbench.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * A `:feature:*` module: Android library, Compose, Hilt, Navigation 3 keys and the shared UI. A
 * feature depends only on `:core:*` modules (LLD 1, section 2.2).
 */
class FeatureConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("workbench.android.library")
      pluginManager.apply("workbench.android.compose")
      pluginManager.apply("workbench.hilt")
      pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
      dependencies {
        add("implementation", project(":core:ui"))
        add("implementation", libs.lib("androidx-navigation3-runtime"))
        add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
        add("implementation", libs.lib("androidx-hilt-lifecycle-viewmodel-compose"))
        add("testImplementation", project(":core:testing"))
      }
    }
  }
}

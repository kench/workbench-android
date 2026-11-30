package tv.kenley.workbench.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * An Android library. Its namespace is its package, derived from the module path (LLD 1, section
 * 3): `:core:ui` is `tv.kenley.workbench.core.ui`, `:feature:tool-sample` is
 * `tv.kenley.workbench.feature.toolsample`.
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("com.android.library")
      pluginManager.apply("workbench.quality")
      extensions.configure<LibraryExtension> {
        configureKotlinAndroid(this)
        namespace = "tv.kenley.workbench" + path.replace("-", "").replace(":", ".")
        buildFeatures {
          aidl = false
          buildConfig = false
          shaders = false
        }
      }
    }
  }
}

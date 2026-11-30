package tv.kenley.workbench.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * A `:contract:*` module: a client generated from a service's OpenAPI document (LLD 2, section 6).
 * It's generated code, so it gets no ktfmt, detekt or Kover, and its compiler warnings don't fail
 * the build. The code that uses it, in `:core:network`, gets all of those.
 */
class ContractConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("com.android.library")
      pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
      extensions.configure<LibraryExtension> {
        configureKotlinAndroid(this)
        namespace = "tv.kenley.workbench" + path.replace("-", "").replace(":", ".")
        buildFeatures {
          aidl = false
          buildConfig = false
          shaders = false
        }
      }
      extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions.allWarningsAsErrors.set(false)
      }
      dependencies {
        add("api", libs.lib("okhttp"))
        add("api", libs.lib("kotlinx-serialization-json"))
      }
    }
  }
}

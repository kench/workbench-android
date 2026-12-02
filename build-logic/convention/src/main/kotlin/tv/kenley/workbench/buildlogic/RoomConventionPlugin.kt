package tv.kenley.workbench.buildlogic

import androidx.room.gradle.RoomExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Room with KSP (LLD 2, section 8.2). Each database's schema is exported to the module's `schemas/`
 * directory and checked in, so a change to it shows up in review and migrations can be tested.
 * Unit tests get the schemas as assets, for `MigrationTestHelper` under Robolectric.
 */
class RoomConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("com.google.devtools.ksp")
      pluginManager.apply("androidx.room")
      extensions.configure<RoomExtension> { schemaDirectory("$projectDir/schemas") }
      extensions.configure<LibraryExtension> {
        sourceSets.getByName("test").assets.directories.add("$projectDir/schemas")
      }
      dependencies {
        add("implementation", libs.lib("room-runtime"))
        add("ksp", libs.lib("room-compiler"))
        add("testImplementation", libs.lib("room-testing"))
      }
    }
  }
}

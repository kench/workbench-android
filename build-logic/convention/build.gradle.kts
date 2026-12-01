plugins { `kotlin-dsl` }

group = "tv.kenley.workbench.buildlogic"

java { toolchain { languageVersion = JavaLanguageVersion.of(17) } }

// compileOnly: the plugins themselves are put on the build classpath by the root build file, so
// every project shares one copy of each.
dependencies {
  compileOnly(libs.android.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin)
  compileOnly(libs.ktfmt.gradlePlugin)
  compileOnly(libs.detekt.gradlePlugin)
  compileOnly(libs.kover.gradlePlugin)
  compileOnly(libs.room.gradlePlugin)
}

gradlePlugin {
  plugins {
    register("androidApplication") {
      id = "workbench.android.application"
      implementationClass = "tv.kenley.workbench.buildlogic.AndroidApplicationConventionPlugin"
    }
    register("androidLibrary") {
      id = "workbench.android.library"
      implementationClass = "tv.kenley.workbench.buildlogic.AndroidLibraryConventionPlugin"
    }
    register("androidCompose") {
      id = "workbench.android.compose"
      implementationClass = "tv.kenley.workbench.buildlogic.AndroidComposeConventionPlugin"
    }
    register("hilt") {
      id = "workbench.hilt"
      implementationClass = "tv.kenley.workbench.buildlogic.HiltConventionPlugin"
    }
    register("feature") {
      id = "workbench.feature"
      implementationClass = "tv.kenley.workbench.buildlogic.FeatureConventionPlugin"
    }
    register("contract") {
      id = "workbench.contract"
      implementationClass = "tv.kenley.workbench.buildlogic.ContractConventionPlugin"
    }
    register("room") {
      id = "workbench.room"
      implementationClass = "tv.kenley.workbench.buildlogic.RoomConventionPlugin"
    }
    register("quality") {
      id = "workbench.quality"
      implementationClass = "tv.kenley.workbench.buildlogic.QualityConventionPlugin"
    }
  }
}

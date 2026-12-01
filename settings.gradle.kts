pluginManagement {
  includeBuild("build-logic")
  repositories {
    google {
      content {
        includeGroupByRegex("androidx.*")
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google {
      content {
        includeGroupByRegex("androidx.*")
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
      }
    }
    mavenCentral()
  }
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "Workbench"

include(":app")

include(":contract:helios-control")

include(":core:auth")
include(":core:card")

include(":core:data")

include(":core:datastore")
include(":core:local")

include(":core:mdoc")

include(":core:network")

include(":core:testing")

include(":core:tool")

include(":core:ui")

include(":feature:dashboard")
include(":feature:glance")

include(":feature:settings")

include(":feature:tool-mdl-verify")

include(":feature:tool-sample")

include(":feature:tools")
include(":pebble")
include(":widget")

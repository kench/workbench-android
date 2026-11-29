plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ktfmt)
  alias(libs.plugins.detekt)
  alias(libs.plugins.kover)
}

// Google Kotlin style (https://developer.android.com/kotlin/style-guide).
ktfmt { googleStyle() }

// detekt's default rules plus config/detekt/detekt.yml. Any issue fails the build (no baseline).
detekt {
  buildUponDefaultConfig = true
  config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

// At least 90% line coverage of hand-written code (Workbench LLD 4, section 5). Every exclusion
// is listed here with its reason.
kover {
  reports {
    filters {
      excludes {
        // Compose @Preview functions only render in the IDE.
        annotatedBy("androidx.compose.ui.tooling.preview.Preview")
        // Compose compiler output.
        classes("*.ComposableSingletons*")
      }
    }
    variant("debug") { verify { rule { minBound(90) } } }
  }
}

android {
  namespace = "tv.kenley.workbench"
  compileSdk = 37
  defaultConfig {
    applicationId = "tv.kenley.workbench"
    minSdk = 31
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"
  }

  testOptions { unitTests.isIncludeAndroidResources = true }

  lint {
    warningsAsErrors = true
    abortOnError = true
    checkDependencies = true
    // Print every issue in the CI log, not just the first.
    textReport = true
    textOutput = file("stdout")
    // Version updates come from Dependabot. Failing the build whenever a newer release
    // appears would break CI on unrelated changes.
    disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

// Robolectric needs Java 21 to run Android SDK 35 and later.
tasks.withType<Test>().configureEach {
  javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.turbine)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.test.ext.junit)
  testImplementation(libs.androidx.compose.ui.test.junit4)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}

plugins {
  alias(libs.plugins.workbench.android.application)
  alias(libs.plugins.workbench.android.compose)
  alias(libs.plugins.workbench.hilt)
}

android {
  namespace = "tv.kenley.workbench"
  defaultConfig {
    applicationId = "tv.kenley.workbench"
    versionCode = 1
    versionName = "1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  buildFeatures {
    aidl = false
    buildConfig = false
    shaders = false
  }
}

dependencies {
  implementation(project(":core:data"))
  implementation(project(":core:datastore"))
  implementation(project(":core:local"))
  implementation(project(":core:tool"))
  implementation(project(":core:mdoc"))
  implementation(project(":core:tool"))
  implementation(project(":core:ui"))
  implementation(project(":feature:dashboard"))
  implementation(project(":feature:glance"))
  implementation(project(":feature:settings"))
  implementation(project(":feature:tool-mdl-verify"))
  implementation(project(":feature:tool-sample"))
  implementation(project(":feature:tools"))
  implementation(project(":pebble"))
  implementation(project(":widget"))

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.hilt.work)
  implementation(libs.androidx.lifecycle.process)
  implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  testImplementation(project(":core:testing"))
}

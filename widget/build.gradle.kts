// Home screen widgets (Workbench LLD 3, section 6), with Jetpack Glance. They read the cache only.
plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.android.compose)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  implementation(project(":core:card"))
  implementation(project(":core:data"))
  implementation(project(":core:ui"))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(project(":core:testing"))
  testImplementation(libs.androidx.glance.appwidget.testing)
  testImplementation(libs.androidx.work.testing)
}

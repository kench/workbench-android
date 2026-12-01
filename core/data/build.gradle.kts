plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.workbench.room)
}

dependencies {
  api(project(":core:network"))
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(project(":core:testing"))
}

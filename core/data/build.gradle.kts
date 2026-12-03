plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.workbench.room)
}

dependencies {
  api(project(":core:network"))
  api(project(":core:local"))
  api(libs.androidx.work.runtime)
  implementation(libs.androidx.hilt.work)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  ksp(libs.androidx.hilt.compiler)

  testImplementation(project(":core:testing"))
  testImplementation(libs.androidx.work.testing)
}

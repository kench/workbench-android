// Helios boards on the same network, which serve their own Control API (Helios LLD 13).
plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  api(project(":core:network"))
  implementation(project(":core:auth"))
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)
  implementation(libs.tink.android)

  testImplementation(project(":core:testing"))
  testImplementation(libs.okhttp.mockwebserver)
}

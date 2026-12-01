plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
}

dependencies {
  api(project(":core:auth"))
  implementation(project(":contract:helios-control"))
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(project(":core:testing"))
  testImplementation(libs.okhttp.mockwebserver)
}

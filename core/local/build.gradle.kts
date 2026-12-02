// Helios boards on the same network, which serve their own Control API (Helios LLD 13).
plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
}

dependencies {
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(project(":core:testing"))
}

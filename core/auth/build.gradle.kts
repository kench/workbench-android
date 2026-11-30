plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.appauth)
  implementation(libs.tink.android)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(project(":core:testing"))
}

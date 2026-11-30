plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.kotlin.serialization)
}

android {
  // AppAuth's redirect activity listens on this scheme (LLD 2, section 3).
  defaultConfig { manifestPlaceholders["appAuthRedirectScheme"] = "tv.kenley.workbench" }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.appauth)
  implementation(libs.tink.android)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(project(":core:testing"))
}

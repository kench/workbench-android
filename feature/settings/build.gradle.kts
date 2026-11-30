plugins { alias(libs.plugins.workbench.feature) }

android {
  // AppAuth's redirect activity comes in through :core:auth (LLD 2, section 3).
  defaultConfig { manifestPlaceholders["appAuthRedirectScheme"] = "tv.kenley.workbench" }
}

dependencies {
  implementation(project(":core:auth"))
  implementation(libs.androidx.activity.compose)
}

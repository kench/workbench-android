plugins { alias(libs.plugins.workbench.feature) }

dependencies {
  implementation(project(":core:auth"))
  implementation(libs.androidx.activity.compose)
}

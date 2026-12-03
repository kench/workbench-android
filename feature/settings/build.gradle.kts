plugins { alias(libs.plugins.workbench.feature) }

dependencies {
  implementation(project(":core:auth"))
  implementation(project(":core:datastore"))
  implementation(project(":core:local"))
  implementation(libs.androidx.activity.compose)
}

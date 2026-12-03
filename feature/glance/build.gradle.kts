// The glance screen (Workbench LLD 3, section 5): pinned cards on the razr's cover screen and,
// later, the Ayn Thor's second screen.
plugins { alias(libs.plugins.workbench.feature) }

dependencies {
  implementation(project(":core:datastore"))
  implementation(libs.androidx.activity.compose)
  implementation(project(":core:auth"))
  implementation(project(":core:card"))
}

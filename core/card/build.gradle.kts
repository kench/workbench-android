// The dashboard card framework (Workbench LLD 3, section 2): card types, the saved layout and the
// frame every card is drawn in. The dashboard, the glance screen and widgets all use it.
plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.android.compose)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  api(project(":core:datastore"))
  api(libs.androidx.navigation3.runtime)
  implementation(project(":core:ui"))
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(project(":core:testing"))
}

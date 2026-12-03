// The bridge to the Pebble watch app (kench/workbench-pebble): it answers the watch's AppMessages
// over PebbleKit Android 2 and starts and stops streams for it.
plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
}

dependencies {
  implementation(project(":core:auth"))
  implementation(project(":core:data"))
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.pebblekit2.client)

  testImplementation(project(":core:testing"))
}

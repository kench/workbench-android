plugins { alias(libs.plugins.workbench.feature) }

dependencies {
  implementation(project(":core:mdoc"))
  implementation(project(":core:tool"))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.mlkit.vision)
  implementation(libs.androidx.camera.view)
  // Unbundled ML Kit: the model comes from Play Services, so the tool checks for it first.
  implementation(libs.mlkit.barcode.scanning)
  implementation(libs.play.services.base)

  // Builds real QR engagements in ViewModel tests.
  testImplementation(libs.multipaz.android)
}

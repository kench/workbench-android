plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  api(project(":core:auth"))
  api(libs.okhttp)
  implementation(project(":contract:helios-control"))
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)

  testImplementation(project(":core:testing"))
  testImplementation(libs.okhttp.mockwebserver)
}

// The contract tests (HeliosContractTest) read helios-contract's OpenAPI document and recorded
// answers from :contract:helios-control, which scripts/update-helios-contract.sh keeps in step.
val heliosContract = rootProject.layout.projectDirectory.dir("contract/helios-control/openapi")

tasks.withType<Test>().configureEach {
  inputs
    .dir(heliosContract)
    .withPathSensitivity(PathSensitivity.RELATIVE)
    .withPropertyName("heliosContract")
  systemProperty("heliosContract", heliosContract.asFile.path)
}

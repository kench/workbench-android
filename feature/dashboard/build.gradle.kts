plugins { alias(libs.plugins.workbench.feature) }

dependencies {
  implementation(project(":core:card"))
  implementation(project(":core:data"))
}

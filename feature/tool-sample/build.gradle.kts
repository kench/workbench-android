plugins { alias(libs.plugins.workbench.feature) }

dependencies {
  implementation(project(":core:datastore"))
  implementation(project(":core:tool"))
}

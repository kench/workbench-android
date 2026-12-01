// Puts every plugin on the build classpath once. Modules apply them through the convention
// plugins in build-logic/.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.compose.compiler) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.hilt) apply false
  alias(libs.plugins.ktfmt) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.kover) apply false
  alias(libs.plugins.openapi.generator) apply false
  alias(libs.plugins.room) apply false
}

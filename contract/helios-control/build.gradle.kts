// The Helios Control API client, generated from helios-contract's OpenAPI document (LLD 2,
// section 6). openapi/HeliosControl.openapi.json is the release asset of the helios-contract
// version named in openapi/VERSION. Update both with scripts/update-helios-contract.sh.
plugins {
  alias(libs.plugins.workbench.contract)
  alias(libs.plugins.openapi.generator)
}

val generatedDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
  generatorName.set("kotlin")
  library.set("jvm-okhttp4")
  inputSpec.set(file("openapi/HeliosControl.openapi.json").absolutePath)
  outputDir.set(generatedDir.map { it.asFile.absolutePath })
  packageName.set("tv.kenley.workbench.contract.heliocontrol")
  configOptions.set(
    mapOf(
      "serializationLibrary" to "kotlinx_serialization",
      "useCoroutines" to "true",
      "enumPropertyNaming" to "UPPERCASE",
      "omitGradleWrapper" to "true",
    )
  )
  generateApiTests.set(false)
  generateModelTests.set(false)
  generateApiDocumentation.set(false)
  generateModelDocumentation.set(false)
}

android {
  sourceSets { getByName("main") { kotlin.srcDir(generatedDir.map { it.dir("src/main/kotlin") }) } }
}

tasks.named("preBuild") { dependsOn("openApiGenerate") }

dependencies { implementation(libs.kotlinx.coroutines.core) }

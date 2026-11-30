// The Helios Control API client, generated from helios-contract's OpenAPI document (LLD 2,
// section 6). openapi/HeliosControl.openapi.json is the release asset of the helios-contract
// version named in openapi/VERSION. Update both with scripts/update-helios-contract.sh.
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
  alias(libs.plugins.workbench.contract)
  alias(libs.plugins.openapi.generator)
}

openApiGenerate {
  generatorName.set("kotlin")
  library.set("jvm-okhttp4")
  inputSpec.set(file("openapi/HeliosControl.openapi.json").absolutePath)
  packageName.set("tv.kenley.workbench.contract.heliocontrol")
  configOptions.set(
    mapOf(
      "serializationLibrary" to "kotlinx_serialization",
      "useCoroutines" to "true",
      "enumPropertyNaming" to "UPPERCASE",
      // A value from a newer server decodes as UNKNOWN_DEFAULT_OPEN_API instead of failing.
      "enumUnknownDefaultCase" to "true",
      "omitGradleWrapper" to "true",
    )
  )
  generateApiTests.set(false)
  generateModelTests.set(false)
  generateApiDocumentation.set(false)
  generateModelDocumentation.set(false)
}

// The generator writes a whole project; the compiler picks the .kt files out of it.
androidComponents {
  onVariants { variant ->
    variant.sources.kotlin?.addGeneratedSourceDirectory(
      tasks.named<GenerateTask>("openApiGenerate"),
      GenerateTask::outputDir,
    )
  }
}

dependencies { implementation(libs.kotlinx.coroutines.core) }

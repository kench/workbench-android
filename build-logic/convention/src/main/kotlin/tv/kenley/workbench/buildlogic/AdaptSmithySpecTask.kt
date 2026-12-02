package tv.kenley.workbench.buildlogic

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Adapts a Smithy-generated OpenAPI document for OpenAPI Generator's Kotlin client:
 * - **Unions.** Smithy writes a union as a `oneOf` of objects that each have one required member.
 *   The generator turns that into one class with every member required, which no real value
 *   matches. Here each union becomes one object whose members are all optional; exactly one is
 *   set in any value. A `oneOf` of any other shape fails the build.
 * - **Empty structures** (Smithy's `Unit`, for example) come out as `kotlin.Any`, which can't be
 *   decoded. The module maps them to `JsonObject` with `schemaMappings`; this task checks that
 *   [emptyStructures] lists exactly the ones in the document, so a new one can't be missed.
 */
@CacheableTask
abstract class AdaptSmithySpecTask : DefaultTask() {
  @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val spec: RegularFileProperty

  /** The schemas mapped to `JsonObject`. */
  @get:Input abstract val emptyStructures: SetProperty<String>

  @get:OutputFile abstract val adapted: RegularFileProperty

  @TaskAction
  fun adapt() {
    @Suppress("UNCHECKED_CAST")
    val document = JsonSlurper().parse(spec.get().asFile) as MutableMap<String, Any?>
    @Suppress("UNCHECKED_CAST")
    val schemas =
      (document["components"] as Map<String, Any?>)["schemas"] as MutableMap<String, Any?>
    for ((name, schema) in schemas.entries.toList()) {
      val alternatives = (schema as Map<*, *>)["oneOf"] as? List<*> ?: continue
      schemas[name] = flattenUnion(name, schema, alternatives)
    }
    val empty =
      schemas.filterValues { it is Map<*, *> && it.isEmptyStructure() }.keys
    if (empty != emptyStructures.get()) {
      throw GradleException(
        "Empty structures are $empty, but schemaMappings maps ${emptyStructures.get()}"
      )
    }
    adapted.get().asFile.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(document)))
  }

  private fun flattenUnion(name: String, union: Map<*, *>, alternatives: List<*>): Map<String, Any?> {
    val members = linkedMapOf<String, Any?>()
    for (alternative in alternatives) {
      val member = alternative as? Map<*, *>
      val properties = member?.get("properties") as? Map<*, *>
      val required = member?.get("required") as? List<*>
      if (
        member?.get("type") != "object" ||
          properties?.size != 1 ||
          required != properties.keys.toList()
      ) {
        throw GradleException("$name's oneOf isn't a Smithy union; update AdaptSmithySpecTask")
      }
      members[properties.keys.single() as String] = properties.values.single()
    }
    return linkedMapOf(
      "type" to "object",
      "description" to "${union["description"] ?: name} Exactly one member is set.",
      "properties" to members,
    )
  }

  private fun Map<*, *>.isEmptyStructure() =
    get("type") == "object" &&
      (get("properties") as? Map<*, *>).isNullOrEmpty() &&
      "additionalProperties" !in this
}

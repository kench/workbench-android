package tv.kenley.workbench.core.network

import java.io.File
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.kenley.workbench.contract.heliocontrol.infrastructure.Serializer
import tv.kenley.workbench.contract.heliocontrol.models.GetDeviceLocationResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.GetDeviceUplinksResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.GetStreamResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.ListInputsResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.ListProfilesResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.ListStreamsResponseContent
import tv.kenley.workbench.contract.heliocontrol.models.ListWifiNetworksResponseContent

private const val HTTP_OK = 200

/**
 * Contract tests (LLD 2, section 6.4): when a helios-contract update breaks the generated client or
 * drops an operation Workbench calls, the update's pull request fails here.
 */
class HeliosContractTest {
  private val dir = File(checkNotNull(System.getProperty("heliosContract")))
  private val json = Serializer.kotlinxSerializationJson

  /** The OpenAPI document's operations, by "METHOD path". */
  private val operations: Map<String, JsonObject> by lazy {
    val spec = json.parseToJsonElement(File(dir, "HeliosControl.openapi.json").readText())
    spec.jsonObject
      .getValue("paths")
      .jsonObject
      .flatMap { (path, methods) ->
        methods.jsonObject.map { (method, operation) ->
          "${method.uppercase()} $path" to operation.jsonObject
        }
      }
      .toMap()
  }

  @Test
  fun operationsWorkbenchCalls_areStillInTheContract() {
    for ((operation, id) in USED_OPERATIONS) {
      val found = operations[operation] ?: error("$operation ($id) is gone from the contract")
      assertEquals(operation, id, found.getValue("operationId").jsonPrimitive.content)
    }
  }

  @Test
  fun recordedAnswers_decodeWithTheGeneratedClient() {
    val failing = mutableMapOf<String, String?>()
    var decoded = 0
    for (case in recordedCases()) {
      val request = case.getValue("request").jsonObject
      val response = case.getValue("response").jsonObject
      if (response.getValue("status").jsonPrimitive.int != HTTP_OK) continue
      val operation =
        "${request.getValue("method").jsonPrimitive.content} " +
          request.getValue("path").jsonPrimitive.content
      val type = RESPONSE_TYPES[operation] ?: error("No response type for $operation; add one")
      try {
        val _ = json.decodeFromJsonElement(type, response.getValue("body"))
        decoded++
      } catch (e: SerializationException) {
        failing[case.getValue("name").jsonPrimitive.content] = e.message
      }
    }
    assertTrue("No recorded 200 answers decoded", decoded > 0)
    assertEquals(
      "Recorded answers the generated client can't read",
      emptyMap<String, String?>(),
      failing,
    )
  }

  @Test
  fun unions_setOnlyTheMemberTheAnswerSent() {
    val inputs =
      json.decodeFromJsonElement(ListInputsResponseContent.serializer(), body("list-inputs")).inputs

    // camera, audio, rtmp, rtmp, test: one member each, the empty test structure included.
    assertEquals(
      listOf("camera", "audio", "rtmp", "rtmp", "test"),
      inputs.map { input ->
        listOfNotNull(
            input.camera?.let { "camera" },
            input.audio?.let { "audio" },
            input.rtmp?.let { "rtmp" },
            input.test?.let { "test" },
          )
          .single()
      },
    )
    val source =
      json
        .decodeFromJsonElement(GetStreamResponseContent.serializer(), body("get-stream-pocket"))
        .stream
        .reported
        ?.source
    assertEquals("ingest-1", source?.rtmp?.key)
    assertEquals(null, source?.camera)
  }

  private fun body(name: String) =
    recordedCases()
      .single { it.getValue("name").jsonPrimitive.content == name }
      .getValue("response")
      .jsonObject
      .getValue("body")

  @Test
  fun recordedErrors_areDeclaredInTheContract() {
    val schemas =
      json
        .parseToJsonElement(File(dir, "HeliosControl.openapi.json").readText())
        .jsonObject
        .getValue("components")
        .jsonObject
        .getValue("schemas")
        .jsonObject
    for (case in recordedCases()) {
      val type = case.getValue("response").jsonObject["errorType"]?.jsonPrimitive?.content
      if (type != null) assertTrue(type, "${type}ResponseContent" in schemas)
    }
  }

  private fun recordedCases(): List<JsonObject> =
    json
      .parseToJsonElement(File(dir, "control-reports-v1.json").readText())
      .jsonObject
      .getValue("cases")
      .jsonArray
      .map { it.jsonObject }

  private companion object {
    /** Every operation the app calls. Add one here when the app starts calling it. */
    val USED_OPERATIONS =
      mapOf(
        "GET /v1/control/devices" to "ListDevices",
        "GET /v1/control/devices/{deviceId}/location" to "GetDeviceLocation",
        "GET /v1/control/devices/{deviceId}/uplinks" to "GetDeviceUplinks",
        "GET /v1/control/devices/{deviceId}/streams" to "ListStreams",
      )

    /** The generated type of each recorded answer's body. */
    val RESPONSE_TYPES: Map<String, KSerializer<*>> =
      mapOf(
        "GET /v1/control/devices/{deviceId}/streams" to ListStreamsResponseContent.serializer(),
        "GET /v1/control/devices/{deviceId}/streams/{streamId}" to
          GetStreamResponseContent.serializer(),
        "GET /v1/control/devices/{deviceId}/inputs" to ListInputsResponseContent.serializer(),
        "GET /v1/control/devices/{deviceId}/profiles" to ListProfilesResponseContent.serializer(),
        "GET /v1/control/devices/{deviceId}/uplinks" to
          GetDeviceUplinksResponseContent.serializer(),
        "GET /v1/control/devices/{deviceId}/location" to
          GetDeviceLocationResponseContent.serializer(),
        "GET /v1/control/devices/{deviceId}/wifi/networks" to
          ListWifiNetworksResponseContent.serializer(),
      )
  }
}

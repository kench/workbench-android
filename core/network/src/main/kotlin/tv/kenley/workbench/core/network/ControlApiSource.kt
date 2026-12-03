package tv.kenley.workbench.core.network

import okhttp3.OkHttpClient
import tv.kenley.workbench.contract.heliocontrol.apis.DefaultApi

/**
 * A [DeviceSource] for the Control API at [baseUrl], called with [client]: a board's own copy of it
 * on the local network (Helios LLD 13), which answers with the same paths and JSON for that one
 * device.
 */
fun controlApiSource(baseUrl: String, client: OkHttpClient): DeviceSource =
  HeliosDeviceSource(DefaultApi(baseUrl, client), configured = true)

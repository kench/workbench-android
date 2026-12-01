package tv.kenley.workbench.feature.toolmdlverify

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import javax.inject.Inject
import kotlinx.serialization.Serializable
import tv.kenley.workbench.core.tool.Navigator
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.tool.ToolId

/** The verifier's screen. */
@Serializable data object MdlVerifyKey : NavKey

/**
 * Spike: verifies an ISO 18013-5 mDL in person, QR engagement then BLE, through `:core:mdoc`. Not
 * meant to ship as is.
 */
class MdlVerifyTool @Inject constructor() : Tool {
  override val id = ToolId("identity.mdl-verify")
  override val title = R.string.tool_mdl_verify_title
  override val description = R.string.tool_mdl_verify_description
  override val icon = R.drawable.ic_tool_mdl_verify
  override val entryKey: NavKey = MdlVerifyKey

  override fun EntryProviderScope<NavKey>.entries(navigator: Navigator) {
    entry<MdlVerifyKey> { MdlVerifyRoute() }
  }
}

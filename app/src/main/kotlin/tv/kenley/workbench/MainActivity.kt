package tv.kenley.workbench

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.ui.theme.WorkbenchTheme
import tv.kenley.workbench.feature.glance.GlanceLauncher
import tv.kenley.workbench.feature.glance.GlanceWindows

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var tools: Set<@JvmSuppressWildcards Tool>
  @Inject lateinit var glance: GlanceLauncher
  @Inject lateinit var glanceWindows: GlanceWindows

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { WorkbenchTheme { WorkbenchApp(tools = tools, toOpen = glanceWindows.toOpen) } }
    // The glance screen on a second screen, such as the Thor's, while Workbench is in use.
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) { glance.keepShowing(this@MainActivity) }
    }
  }
}

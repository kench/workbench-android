package tv.kenley.workbench

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import tv.kenley.workbench.core.tool.Tool
import tv.kenley.workbench.core.ui.theme.WorkbenchTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var tools: Set<@JvmSuppressWildcards Tool>

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { WorkbenchTheme { WorkbenchApp(tools = tools) } }
  }
}

package tv.kenley.workbench.feature.toolmdlverify

import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

/** A camera preview that reports each QR code ML Kit decodes (CameraX + unbundled ML Kit). */
@Composable
fun QrScanner(onQrScanned: (String) -> Unit, modifier: Modifier = Modifier) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val callback by rememberUpdatedState(onQrScanned)
  val scanner = remember {
    BarcodeScanning.getClient(
      BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
    )
  }
  DisposableEffect(scanner) { onDispose { scanner.close() } }
  AndroidView(
    modifier = modifier.fillMaxWidth().aspectRatio(1f),
    factory = { context ->
      val executor = ContextCompat.getMainExecutor(context)
      val controller = LifecycleCameraController(context)
      controller.setImageAnalysisAnalyzer(
        executor,
        MlKitAnalyzer(listOf(scanner), ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL, executor) { result
          ->
          result.getValue(scanner)?.firstOrNull()?.rawValue?.let { callback(it) }
        },
      )
      controller.bindToLifecycle(lifecycleOwner)
      PreviewView(context).also { it.controller = controller }
    },
  )
}

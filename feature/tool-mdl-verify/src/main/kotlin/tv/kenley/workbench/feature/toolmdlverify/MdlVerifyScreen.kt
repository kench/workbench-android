package tv.kenley.workbench.feature.toolmdlverify

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tv.kenley.workbench.core.mdoc.ClaimValue
import tv.kenley.workbench.core.mdoc.MdlElement
import tv.kenley.workbench.core.mdoc.MdlReadResult
import tv.kenley.workbench.core.ui.WorkbenchScreen

/**
 * The verifier for [state]. [scanner] draws the camera preview and hands decoded QR codes to the
 * ViewModel; it is a slot so tests can stand in for the camera.
 */
@Composable
fun MdlVerifyScreen(
  state: VerifyState,
  onScan: () -> Unit,
  onCancel: () -> Unit,
  scanner: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  WorkbenchScreen(title = stringResource(R.string.tool_mdl_verify_title), modifier = modifier) {
    when (state) {
      VerifyState.Idle -> ScanButton(onScan)
      VerifyState.Scanning -> {
        Text(stringResource(R.string.tool_mdl_verify_scanning))
        scanner()
        OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.tool_mdl_verify_cancel)) }
      }
      VerifyState.Reading -> {
        CircularProgressIndicator()
        Text(stringResource(R.string.tool_mdl_verify_reading))
      }
      VerifyState.NotAnMdoc -> {
        Text(stringResource(R.string.tool_mdl_verify_not_mdoc))
        ScanButton(onScan)
      }
      is VerifyState.Done -> {
        // Above the result, which scrolls and can push anything below it off screen.
        Button(onClick = onScan) { Text(stringResource(R.string.tool_mdl_verify_again)) }
        ResultView(state.result)
      }
    }
  }
}

@Composable
private fun ScanButton(onScan: () -> Unit) {
  Button(onClick = onScan) { Text(stringResource(R.string.tool_mdl_verify_scan)) }
}

@Composable
private fun ResultView(result: MdlReadResult) {
  when (result) {
    is MdlReadResult.Failed ->
      Text(
        text =
          stringResource(R.string.tool_mdl_verify_failed, result.stage.name) +
            result.detail?.let { ": $it" }.orEmpty(),
        color = MaterialTheme.colorScheme.error,
      )
    is MdlReadResult.Verified -> VerifiedView(result)
  }
}

@Composable
private fun VerifiedView(result: MdlReadResult.Verified) {
  Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
    val trustedBy = result.issuer.trustedBy
    Text(
      text =
        if (trustedBy != null) stringResource(R.string.tool_mdl_verify_trusted, trustedBy)
        else stringResource(R.string.tool_mdl_verify_untrusted),
      style = MaterialTheme.typography.titleMedium,
      color =
        if (trustedBy != null) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.error,
    )
    Text(stringResource(R.string.tool_mdl_verify_issuer, result.issuer.subject))
    Text(stringResource(R.string.tool_mdl_verify_valid_until, result.validUntil.toString()))
    result.claims.forEach { (element, value) -> ClaimRow(element, value) }
  }
}

@Composable
private fun ClaimRow(element: MdlElement, value: ClaimValue) {
  when (value) {
    is ClaimValue.Image -> {
      val bitmap = BitmapFactory.decodeByteArray(value.bytes, 0, value.bytes.size)
      if (bitmap != null) {
        Image(
          bitmap = bitmap.asImageBitmap(),
          contentDescription = stringResource(R.string.tool_mdl_verify_portrait),
          modifier = Modifier.size(PORTRAIT_SIZE.dp),
        )
      }
    }
    is ClaimValue.Flag ->
      Text(
        "${element.id}: " +
          stringResource(
            if (value.value) R.string.tool_mdl_verify_yes else R.string.tool_mdl_verify_no,
          ),
      )
    is ClaimValue.Text -> Text("${element.id}: ${value.value}")
    is ClaimValue.Other -> Text("${element.id}: ${value.diagnostics}")
  }
}

private const val PORTRAIT_SIZE = 160

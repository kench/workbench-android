package tv.kenley.workbench.feature.toolmdlverify

import kotlin.io.encoding.Base64
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.multipaz.cbor.Cbor
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcCurve
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethodBle
import org.multipaz.mdoc.engagement.DeviceEngagement
import org.multipaz.util.UUID
import tv.kenley.workbench.core.mdoc.MdlReadResult
import tv.kenley.workbench.core.testing.MainDispatcherRule

class MdlVerifyViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val reader = FakeMdlReader()
  private val viewModel = MdlVerifyViewModel(reader)

  @Test
  fun walletQr_readsThenShowsTheResult() = runTest {
    viewModel.startScan()
    viewModel.onQrScanned(walletQr())

    assertEquals(VerifyState.Reading, viewModel.state.value)
    assertEquals(MdlVerifyViewModel.REQUESTED, reader.reads.single().second)

    reader.result.complete(VERIFIED)

    assertEquals(VerifyState.Done(VERIFIED), viewModel.state.value)
  }

  @Test
  fun otherQr_isNotAnMdoc() {
    viewModel.startScan()
    viewModel.onQrScanned("https://example.com")

    assertEquals(VerifyState.NotAnMdoc, viewModel.state.value)
  }

  @Test
  fun qrWhileNotScanning_isIgnored() {
    viewModel.onQrScanned("https://example.com")

    assertEquals(VerifyState.Idle, viewModel.state.value)
  }

  @Test
  fun cancel_returnsToIdle() {
    viewModel.startScan()
    viewModel.cancel()

    assertEquals(VerifyState.Idle, viewModel.state.value)
  }

  @Test
  fun failure_isShown() = runTest {
    val failed = MdlReadResult.Failed(MdlReadResult.Stage.TRANSPORT, "timeout")
    viewModel.startScan()
    viewModel.onQrScanned(walletQr())
    reader.result.complete(failed)

    assertEquals(VerifyState.Done(failed), viewModel.state.value)
  }

  private suspend fun walletQr(): String {
    val key = Crypto.createEcPrivateKey(EcCurve.P256).publicKey
    val ble =
      MdocConnectionMethodBle(
        true,
        false,
        UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb"),
        null,
        null,
        null,
      )
    val bytes =
      Cbor.encode(
        DeviceEngagement.Builder(key, "1.0").addConnectionMethod(ble).build().toDataItem(),
      )
    return "mdoc:" + Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)
  }
}

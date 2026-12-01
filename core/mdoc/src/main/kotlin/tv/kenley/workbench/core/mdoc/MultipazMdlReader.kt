package tv.kenley.workbench.core.mdoc

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import org.multipaz.cbor.Cbor
import org.multipaz.cbor.DataItem
import org.multipaz.cbor.Simple
import org.multipaz.cbor.buildCborArray
import org.multipaz.context.initializeApplication
import org.multipaz.crypto.AsymmetricKey
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcPrivateKey
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethod
import org.multipaz.mdoc.connectionmethod.MdocConnectionMethodBle
import org.multipaz.mdoc.engagement.DeviceEngagement
import org.multipaz.mdoc.request.DeviceRequest
import org.multipaz.mdoc.response.DeviceResponse
import org.multipaz.mdoc.response.MdocDocument
import org.multipaz.mdoc.role.MdocRole
import org.multipaz.mdoc.sessionencryption.SessionEncryption
import org.multipaz.mdoc.transport.MdocTransport
import org.multipaz.mdoc.transport.MdocTransportFactory
import org.multipaz.mdoc.transport.MdocTransportOptions
import tv.kenley.workbench.core.mdoc.MdlReadResult.Failed
import tv.kenley.workbench.core.mdoc.MdlReadResult.Stage

/**
 * [MdlReader] on Multipaz: one ISO 18013-5 session over BLE, session-encrypted, then issuer
 * signature, digest and validity checks, then the issuer chain against [TrustRoots].
 */
class MultipazMdlReader
@Inject
constructor(@ApplicationContext private val context: Context, private val trustRoots: TrustRoots) :
  MdlReader {
  private val trustManager by lazy { trustRoots.trustManager() }

  override suspend fun read(engagement: QrEngagement, elements: Set<MdlElement>): MdlReadResult {
    initializeApplication(context.applicationContext)
    val deviceEngagement = DeviceEngagement.fromDataItem(Cbor.decode(engagement.deviceEngagement))
    val method =
      MdocConnectionMethod.disambiguate(deviceEngagement.connectionMethods, MdocRole.MDOC_READER)
        .firstOrNull { it is MdocConnectionMethodBle }
    return if (method == null) {
      Failed(Stage.NO_BLE, null)
    } else {
      readOver(method, engagement, deviceEngagement, elements)
    }
  }

  private suspend fun readOver(
    method: MdocConnectionMethod,
    engagement: QrEngagement,
    deviceEngagement: DeviceEngagement,
    elements: Set<MdlElement>,
  ): MdlReadResult {
    val eReaderKey = Crypto.createEcPrivateKey(deviceEngagement.eDeviceKey.curve)
    val transcript = sessionTranscript(engagement.deviceEngagement, eReaderKey)
    val outcome = runCatching {
      exchange(method, deviceEngagement, eReaderKey, transcript, elements)
    }
    val error = outcome.exceptionOrNull()
    if (error is CancellationException) throw error
    val response = outcome.getOrNull()
    return when {
      error != null -> Failed(Stage.TRANSPORT, error.message)
      response == null ->
        Failed(Stage.TRANSPORT, "The wallet closed the session without a response")
      else -> verify(response, transcript, eReaderKey)
    }
  }

  private suspend fun exchange(
    method: MdocConnectionMethod,
    deviceEngagement: DeviceEngagement,
    eReaderKey: EcPrivateKey,
    transcript: DataItem,
    elements: Set<MdlElement>,
  ): ByteArray? {
    val request =
      DeviceRequest.Builder(transcript)
        .addDocRequest(Mdl.DOC_TYPE, mapOf(Mdl.NAMESPACE to elements.associate { it.id to false }))
        .build()
    val session =
      SessionEncryption(
        MdocRole.MDOC_READER,
        eReaderKey,
        deviceEngagement.eDeviceKey,
        Cbor.encode(transcript),
      )
    val transport: MdocTransport =
      MdocTransportFactory.Default.createTransport(
        method,
        MdocRole.MDOC_READER,
        MdocTransportOptions(),
      )
    try {
      transport.open(deviceEngagement.eDeviceKey)
      transport.sendMessage(session.encryptMessage(Cbor.encode(request.toDataItem()), null))
      return session.decryptMessage(transport.waitForMessage()).first
    } finally {
      transport.close()
    }
  }

  private suspend fun verify(
    encodedResponse: ByteArray,
    transcript: DataItem,
    eReaderKey: EcPrivateKey,
  ): MdlReadResult {
    val response = DeviceResponse.fromDataItem(Cbor.decode(encodedResponse))
    val document =
      response.documents.firstOrNull { it.docType == Mdl.DOC_TYPE }
        ?: return Failed(Stage.NO_DOCUMENT, "Status ${response.status}")
    val error =
      try {
        response.verify(transcript, AsymmetricKey.anonymous(eReaderKey))
        null
      } catch (e: IllegalStateException) {
        e.message ?: "Verification failed"
      }
    return if (error != null) {
      Failed(Stage.VERIFICATION, error)
    } else {
      MdlReadResult.Verified(
        claims = claims(document),
        issuer = issuer(document),
        validUntil = document.mso.validUntil,
      )
    }
  }

  private fun claims(document: MdocDocument): Map<MdlElement, ClaimValue> =
    document.issuerNamespaces.data[Mdl.NAMESPACE]
      .orEmpty()
      .mapNotNull { (id, item) ->
        MdlElement.fromId(id)?.let { it to item.dataElementValue.toClaimValue() }
      }
      .toMap()

  private suspend fun issuer(document: MdocDocument): IssuerInfo {
    val chain = document.issuerCertChain.certificates
    val trust = trustManager.verify(chain, Clock.System.now())
    return IssuerInfo(
      subject = chain.first().subject.name,
      trustedBy =
        trust.trustPoints.firstOrNull()?.metadata?.displayName?.takeIf { trust.isTrusted },
    )
  }

  private suspend fun sessionTranscript(deviceEngagement: ByteArray, eReaderKey: EcPrivateKey) =
    buildCborArray {
      addTaggedEncodedCbor(deviceEngagement)
      addTaggedEncodedCbor(Cbor.encode(eReaderKey.publicKey.toCoseKey().toDataItem()))
      add(Simple.NULL)
    }
}

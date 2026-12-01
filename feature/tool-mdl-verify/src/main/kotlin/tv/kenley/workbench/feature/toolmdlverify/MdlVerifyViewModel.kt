package tv.kenley.workbench.feature.toolmdlverify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tv.kenley.workbench.core.mdoc.MdlElement
import tv.kenley.workbench.core.mdoc.MdlReadResult
import tv.kenley.workbench.core.mdoc.MdlReader
import tv.kenley.workbench.core.mdoc.QrEngagement

/** Where the verifier is in one read. */
sealed interface VerifyState {
  data object Idle : VerifyState

  data object Scanning : VerifyState

  data object Reading : VerifyState

  data object NotAnMdoc : VerifyState

  data class Done(val result: MdlReadResult) : VerifyState
}

@HiltViewModel
class MdlVerifyViewModel @Inject constructor(private val reader: MdlReader) : ViewModel() {
  private val mutableState = MutableStateFlow<VerifyState>(VerifyState.Idle)
  val state: StateFlow<VerifyState> = mutableState.asStateFlow()

  fun startScan() {
    mutableState.value = VerifyState.Scanning
  }

  fun cancel() {
    mutableState.value = VerifyState.Idle
  }

  /** Handles a decoded QR code. Only the first one while scanning counts. */
  fun onQrScanned(text: String) {
    if (mutableState.value != VerifyState.Scanning) return
    val engagement = QrEngagement.parse(text)
    if (engagement == null) {
      mutableState.value = VerifyState.NotAnMdoc
    } else {
      mutableState.value = VerifyState.Reading
      viewModelScope.launch {
        mutableState.value = VerifyState.Done(reader.read(engagement, REQUESTED))
      }
    }
  }

  companion object {
    /** What a bouncer or a car rental desk would ask for. */
    val REQUESTED: Set<MdlElement> =
      setOf(
        MdlElement.PORTRAIT,
        MdlElement.GIVEN_NAME,
        MdlElement.FAMILY_NAME,
        MdlElement.BIRTH_DATE,
        MdlElement.AGE_OVER_21,
        MdlElement.DOCUMENT_NUMBER,
        MdlElement.EXPIRY_DATE,
        MdlElement.ISSUING_AUTHORITY,
      )
  }
}

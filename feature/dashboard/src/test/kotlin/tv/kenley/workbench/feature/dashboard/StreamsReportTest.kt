package tv.kenley.workbench.feature.dashboard

import android.text.format.DateUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.kenley.workbench.core.network.DeviceStreams
import tv.kenley.workbench.core.network.HeliosStream
import tv.kenley.workbench.core.network.HeliosStream.Recording
import tv.kenley.workbench.core.network.HeliosStream.State
import tv.kenley.workbench.core.network.StreamSource
import tv.kenley.workbench.core.testing.MainDispatcherRule

@RunWith(AndroidJUnit4::class)
class StreamsReportTest {
  @get:Rule(order = 0) val mainDispatcherRule = MainDispatcherRule()
  @get:Rule(order = 1) val composeTestRule = createComposeRule()

  private val clock = Clock.fixed(fetchedAt.plus(Duration.ofMinutes(5)), ZoneOffset.UTC)

  private fun stream(
    state: State? = State.Live,
    wantedLive: Boolean = true,
    source: StreamSource? = null,
    recording: Recording? = null,
  ) =
    HeliosStream(
      id = "pocket",
      wantedLive = wantedLive,
      state = state,
      since = null,
      source = source,
      profile = null,
      destination = null,
      bitrateKbps = null,
      fps = null,
      activeLinks = null,
      lastError = null,
      recording = recording,
    )

  @Test
  fun startsAtOnce_butAsksBeforeStopping() {
    val changes = mutableListOf<String>()
    var change by mutableStateOf(StreamChange())
    var streams by mutableStateOf(DeviceStreams(listOf(stream(State.Stopped, wantedLive = false))))
    composeTestRule.setContent {
      StreamsReport(streams, clock, change) { id, live -> changes += "$id:$live" }
    }

    composeTestRule.onNodeWithText("Start").performClick()
    assertEquals(listOf("pocket:true"), changes)

    change = StreamChange("pocket")
    composeTestRule.onNodeWithText("Starting…").assertIsNotEnabled()

    change = StreamChange()
    streams = DeviceStreams(listOf(stream()))
    composeTestRule.onNodeWithText("Stop").performClick()
    composeTestRule.onNodeWithText("Stop pocket?").assertExists()
    composeTestRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
    composeTestRule.onNodeWithText("Stop pocket?").assertDoesNotExist()
    assertEquals(listOf("pocket:true"), changes)

    composeTestRule.onNodeWithText("Stop").performClick()
    composeTestRule.onNode(hasText("Stop") and hasAnyAncestor(isDialog())).performClick()
    assertEquals(listOf("pocket:true", "pocket:false"), changes)

    change = StreamChange("pocket")
    composeTestRule.onNodeWithText("Stopping…").assertIsNotEnabled()
  }

  @Test
  fun saysWhyAChangeFailed() {
    var error by mutableStateOf(StreamChangeError.SignInAgain)
    composeTestRule.setContent {
      StreamsReport(DeviceStreams(emptyList()), clock, StreamChange(error = error)) { _, _ -> }
    }

    composeTestRule
      .onNodeWithText("Sign in again from Settings to start and stop streams.")
      .assertExists()
    error = StreamChangeError.Refused
    composeTestRule.onNodeWithText("The device refused the change.").assertExists()
    error = StreamChangeError.Offline
    composeTestRule.onNodeWithText("Couldn't reach the device. Try again.").assertExists()
    error = StreamChangeError.Failed
    composeTestRule.onNodeWithText("The change didn't go through. Try again.").assertExists()
  }

  @Test
  fun withoutControl_hasNoButtons() {
    composeTestRule.setContent { StreamsReport(DeviceStreams(listOf(stream())), clock) }

    composeTestRule.onNodeWithText("Stop").assertDoesNotExist()
  }

  @Test
  fun showsALiveStreamInFull() {
    composeTestRule.setContent {
      DeviceDetailScreen(
        DeviceDetailState(
          "d-1",
          streams =
            CacheView(
              DeviceStreams(
                listOf(
                  stream(source = StreamSource.Rtmp("ingest-1"), recording = Recording.Recording)
                    .copy(
                      since = fetchedAt,
                      profile = "hevc",
                      destination = "srt://ingest.example.com:4001",
                      bitrateKbps = 3000,
                      fps = 29.97,
                      activeLinks = 2,
                      lastError = "link 2 down",
                    ),
                ),
              ),
              fetchedAt,
            ),
        ),
        onRefresh = {},
        clock = clock,
      )
    }

    val since =
      DateUtils.getRelativeTimeSpanString(
        fetchedAt.toEpochMilli(),
        clock.millis(),
        DateUtils.MINUTE_IN_MILLIS,
      )
    for (text in
      listOf(
        "Streams",
        "pocket",
        "Live",
        "Since $since",
        "RTMP ingest-1",
        "hevc to srt://ingest.example.com:4001",
        "3000 kbps · 29.97 fps · 2 links",
        "Recording",
        "Last error: link 2 down",
      )) {
      composeTestRule.onNodeWithText(text).assertExists()
    }
  }

  @Test
  fun showsEveryStateSourceAndRecording() {
    val cases =
      listOf(
        stream(state = null) to listOf("Not reported"),
        stream(state = State.Stopped, wantedLive = false) to listOf("Stopped"),
        stream(state = State.Stopped) to listOf("Stopped", "Asked to go live"),
        stream(state = State.Live, wantedLive = false) to listOf("Live", "Asked to stop"),
        stream(State.WaitingForInput, source = StreamSource.Camera("usb:1-1.3")) to
          listOf("Waiting for input", "Camera usb:1-1.3"),
        stream(State.Starting, source = StreamSource.Test("1280x720")) to
          listOf("Starting", "Test pattern, 1280x720"),
        stream(State.Reconnecting, source = StreamSource.Test(null)) to
          listOf("Reconnecting", "Test pattern"),
        stream(State.Failed, source = StreamSource.Unknown) to listOf("Failed", "Other source"),
        stream(State.Unknown, recording = Recording.Unavailable) to
          listOf("Other", "Recording unavailable"),
        stream(recording = Recording.DiskFull) to listOf("Recording stopped: disk full"),
        stream(recording = Recording.Error) to listOf("Recording failed"),
        stream(recording = Recording.Unknown) to listOf("Recording state not known"),
        stream(recording = Recording.Idle).copy(activeLinks = 1) to listOf("1 link"),
      )
    var streams by mutableStateOf(DeviceStreams(emptyList()))
    composeTestRule.setContent {
      DeviceDetailScreen(
        DeviceDetailState("d-1", streams = CacheView(streams, fetchedAt)),
        onRefresh = {},
        clock = clock,
      )
    }

    composeTestRule.onNodeWithText("No streams set up.").assertExists()
    for ((stream, texts) in cases) {
      streams = DeviceStreams(listOf(stream))
      texts.forEach { composeTestRule.onNodeWithText(it).assertExists() }
    }
  }
}

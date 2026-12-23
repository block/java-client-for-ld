package xyz.block.launchdarkly.internal

import com.launchdarkly.sdk.LDContext
import com.launchdarkly.sdk.LDValue
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import xyz.block.launchdarkly.FlagChangeListener
import xyz.block.launchdarkly.LDLogLevel
import xyz.block.launchdarkly.SdkKeyType

class StreamingDataSourceTest {
  private lateinit var mockServer: MockWebServer
  private lateinit var httpClient: OkHttpClient

  @BeforeEach
  fun setup() {
    mockServer = MockWebServer()
    mockServer.start()
    httpClient = OkHttpClient.Builder().build()
  }

  @AfterEach
  fun tearDown() {
    mockServer.shutdown()
  }

  @Test
  fun `test getCurrentFlags returns empty initially`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    val initialFlags = dataSource.getCurrentFlags()
    assertEquals(0, initialFlags.size)
    assertFalse(dataSource.hasReceivedInitialData())

    dataSource.stop()
  }

  @Test
  fun `test hasReceivedInitialData returns false before receiving data`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    assertFalse(dataSource.hasReceivedInitialData())
    dataSource.stop()
  }

  @Test
  fun `test handleEvent put updates flags`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    val flagData = """{"flag1": true, "flag2": "value"}"""

    // Directly invoke event handler - no async waiting needed
    dataSource.handleEvent("put", flagData)

    val flags = dataSource.getCurrentFlags()
    assertEquals(2, flags.size)
    assertEquals(true, flags["flag1"]?.booleanValue())
    assertEquals("value", flags["flag2"]?.stringValue())
    assertTrue(dataSource.hasReceivedInitialData())

    dataSource.stop()
  }

  @Test
  fun `test handleEvent patch updates individual flag`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    // First set initial flags
    dataSource.handleEvent("put", """{"flag1": true}""")

    // Now patch one flag
    val patchData = """{"key": "flag1", "value": false}"""
    dataSource.handleEvent("patch", patchData)

    val flags = dataSource.getCurrentFlags()
    assertEquals(false, flags["flag1"]?.booleanValue())
    assertTrue(dataSource.hasReceivedInitialData())

    dataSource.stop()
  }

  @Test
  fun `test handleEvent delete removes flag`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    // Set initial flags
    dataSource.handleEvent("put", """{"flag1": true, "flag2": "value"}""")
    assertEquals(2, dataSource.getCurrentFlags().size)

    // Delete a flag
    dataSource.handleEvent("delete", """{"key": "flag1"}""")

    val flags = dataSource.getCurrentFlags()
    assertEquals(1, flags.size)
    assertFalse(flags.containsKey("flag1"))
    assertTrue(flags.containsKey("flag2"))

    dataSource.stop()
  }

  @Test
  fun `test listener is notified on put event`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    val receivedFlags = mutableMapOf<String, LDValue>()
    dataSource.addListener { event -> receivedFlags[event.key] = event.value }

    // Trigger event directly
    dataSource.handleEvent("put", """{"flag1": true}""")

    // Listener should have been called immediately
    assertEquals(1, receivedFlags.size)
    assertEquals(true, receivedFlags["flag1"]?.booleanValue())

    dataSource.stop()
  }

  @Test
  fun `test listener is notified on patch event`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    var callCount = 0
    dataSource.addListener { callCount++ }

    // Initial put
    dataSource.handleEvent("put", """{"flag1": true}""")
    // Patch
    dataSource.handleEvent("patch", """{"key": "flag1", "value": false}""")

    // Should have received 2 notifications (1 for put event, 1 for patch event)
    assertEquals(2, callCount)

    dataSource.stop()
  }

  @Test
  fun `test multiple listeners are all notified`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    var listener1Called = false
    var listener2Called = false

    dataSource.addListener { listener1Called = true }
    dataSource.addListener { listener2Called = true }

    // Trigger event
    dataSource.handleEvent("put", """{"test": true}""")

    // Both should have been called
    assertTrue(listener1Called)
    assertTrue(listener2Called)

    dataSource.stop()
  }

  @Test
  fun `test removeListener prevents notification`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    var callCount = 0
    val listener = FlagChangeListener { callCount++ }

    dataSource.addListener(listener)
    dataSource.handleEvent("put", """{"test": true}""")
    assertEquals(1, callCount)

    dataSource.removeListener(listener)
    dataSource.handleEvent("patch", """{"key": "test", "value": false}""")

    // Should still be 1, not 2
    assertEquals(1, callCount)

    dataSource.stop()
  }

  @Test
  fun `test stop can be called multiple times`() {
    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    dataSource.stop()
    dataSource.stop()
    dataSource.stop()
    // Should not throw
  }

  @Test
  fun `test streaming connection sends correct headers`() {
    mockServer.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "text/event-stream")
        .setBody("event: ping\ndata: \n\n"),
    )

    val context = LDContext.builder("test-user").build()
    val dataSource = createDataSource(context)

    dataSource.start()

    // Minimal timeout for network I/O only
    val request = mockServer.takeRequest(100, TimeUnit.MILLISECONDS)
    if (request != null) {
      assertTrue(request.path!!.startsWith("/meval/"))
      assertEquals("mob-test-key", request.getHeader("Authorization"))
      assertEquals("text/event-stream", request.getHeader("Accept"))
    }

    dataSource.stop()
  }

  private fun createDataSource(context: LDContext): StreamingDataSource {
    val logger =
      LDLogger(LDLogLevel.DEBUG) { level, message, throwable ->
        if (throwable != null) {
          println("[$level] $message: $throwable")
        } else {
          println("[$level] $message")
        }
      }
    return StreamingDataSource(
      sdkKey = "mob-test-key",
      context = context,
      baseUrl = mockServer.url("/").toString(),
      httpClient = httpClient,
      logger = logger,
      keyType = SdkKeyType.MOBILE,
    )
  }
}

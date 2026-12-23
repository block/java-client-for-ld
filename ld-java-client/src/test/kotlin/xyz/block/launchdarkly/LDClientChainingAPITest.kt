package xyz.block.launchdarkly

import com.launchdarkly.sdk.LDContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Tests for the chaining API that matches the official LaunchDarkly SDK pattern:
 * client.allFlagsState(context).getFlagValue(key).booleanValue()
 */
class LDClientChainingAPITest {
  private lateinit var mockServer: MockWebServer

  @BeforeEach
  fun setup() {
    mockServer = MockWebServer()
    mockServer.start()
  }

  @AfterEach
  fun tearDown() {
    mockServer.shutdown()
  }

  @Test
  fun `test chaining API for boolean flags`() {
    val flagsJson = """{"feature-enabled": true}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val client = createClient("user-123")

    // Exact pattern: client.allFlagsState(context)["key"].booleanValue()
    val result = client.allFlagsState()["feature-enabled"]?.booleanValue() ?: false

    assertEquals(true, result)
    client.close()
  }

  @Test
  fun `test chaining API for string flags`() {
    val flagsJson = """{"message": "Hello World"}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val client = createClient("user-456")

    val result = client.allFlagsState()["message"]?.stringValue() ?: ""

    assertEquals("Hello World", result)
    client.close()
  }

  @Test
  fun `test chaining API for numeric flags`() {
    val flagsJson = """{"max-retries": 5}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val client = createClient("user-789")

    val result = client.allFlagsState()["max-retries"]?.intValue() ?: 0

    assertEquals(5, result)
    client.close()
  }

  @Test
  fun `test chaining API throws on missing flag`() {
    val flagsJson = """{}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val client = createClient("user-123")

    // With map API, null check is needed
    val flags = client.allFlagsState()
    val value = flags["missing-flag"]
    assertNull(value)

    client.close()
  }

  @Test
  fun `test chaining API throws on wrong type`() {
    val flagsJson = """{"wrong-type": "not a boolean"}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val client = createClient("user-123")

    val value = client.allFlagsState()["wrong-type"]
    assertNotNull(value)
    // Official LDValue returns false for non-boolean values, doesn't throw
    assertFalse(value.booleanValue())

    client.close()
  }

  @Test
  fun `test allFlagsState can iterate all flags`() {
    val flagsJson = """{"flag1": true, "flag2": "value", "flag3": 42}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val client = createClient("user-123")

    val allFlags = client.allFlagsState()

    assertEquals(3, allFlags.size)
    assertTrue(allFlags.containsKey("flag1"))
    assertTrue(allFlags.containsKey("flag2"))
    assertTrue(allFlags.containsKey("flag3"))

    client.close()
  }

  private fun createClient(userKey: String): LDClient {
    val context = LDContext.builder(userKey).build()
    val config = LDConfig.builder().streamingEnabled(false).build()
    return LDClient(
      "mob-test-key",
      context,
      config,
      pollingBaseUrl = mockServer.url("/").toString(),
      streamingBaseUrl = mockServer.url("/").toString(),
    )
  }
}

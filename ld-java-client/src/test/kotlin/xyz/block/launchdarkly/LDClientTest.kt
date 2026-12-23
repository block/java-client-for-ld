package xyz.block.launchdarkly

import com.launchdarkly.sdk.LDContext
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LDClientTest {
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
  fun `test client initialization with valid mobile key`() {
    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    client.close()
  }

  @Test
  fun `test client rejects blank SDK key`() {
    val context = LDContext.builder("test-user").build()
    assertFailsWith<IllegalArgumentException> { LDClient.create("", context) }
  }

  @Test
  fun `test mobile key detection`() {
    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )

    // Mock response for mobile SDK endpoint
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"flag1": true}"""))

    client.getAllFlags()

    val request = mockServer.takeRequest()
    // Mobile keys should use /msdk/ endpoint
    assertTrue(request.path!!.startsWith("/msdk/evalx/contexts/"))

    client.close()
  }

  @Test
  fun `test client-side ID detection`() {
    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "test-client-side-id",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
      )

    // Mock response for client-side SDK endpoint
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"flag1": true}"""))

    client.getAllFlags()

    val request = mockServer.takeRequest()
    // Client-side IDs should use /sdk/evalx/{client-id}/contexts/ endpoint format
    assertTrue(request.path!!.startsWith("/sdk/evalx/test-client-side-id/contexts/"))

    client.close()
  }

  @Test
  fun `test getAllFlags fetches flags successfully`() {
    val flagsJson =
      """
      {
          "flag1": true,
          "flag2": "value",
          "flag3": 42
      }
      """
        .trimIndent()

    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val flags = client.getAllFlags()

    assertEquals(3, flags.size)
    assertTrue(flags.containsKey("flag1"))
    assertTrue(flags.containsKey("flag2"))
    assertTrue(flags.containsKey("flag3"))

    client.close()
  }

  @Test
  fun `test getAllFlags handles HTTP errors`() {
    mockServer.enqueue(MockResponse().setResponseCode(401).setBody("Unauthorized"))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    assertFailsWith<IOException> { client.getAllFlags() }

    client.close()
  }

  @Test
  fun `test boolVariation returns correct value`() {
    val flagsJson = """{"feature-enabled": true}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val result = client.boolVariation("feature-enabled", false)

    assertTrue(result)
    client.close()
  }

  @Test
  fun `test boolVariation returns default for missing flag`() {
    val flagsJson = """{}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val result = client.boolVariation("missing-flag", true)

    assertTrue(result)
    client.close()
  }

  @Test
  fun `test stringVariation returns correct value`() {
    val flagsJson = """{"welcome-message": "Hello World"}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val result = client.stringVariation("welcome-message", "default")

    assertEquals("Hello World", result)
    client.close()
  }

  @Test
  fun `test numberVariation returns correct value`() {
    val flagsJson = """{"max-retries": 5}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val result = client.numberVariation("max-retries", 3.0)

    assertEquals(5.0, result)
    client.close()
  }

  @Test
  fun `test intVariation returns correct value`() {
    val flagsJson = """{"max-retries": 6}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val result = client.intVariation("max-retries", 3)

    assertEquals(6, result)
    client.close()
  }

  @Test
  fun `test jsonVariation returns correct value`() {
    val flagsJson = """{"config": {"timeout": 30, "retries": 3}}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val result = client.jsonVariation("config")

    assertFalse(result.isNull)
    client.close()
  }

  @Test
  fun `test isFlagKnown returns true for existing flag`() {
    val flagsJson = """{"existing-flag": true}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    client.getAllFlags()

    assertTrue(client.isFlagKnown("existing-flag"))
    assertFalse(client.isFlagKnown("non-existing-flag"))

    client.close()
  }

  @Test
  fun `test refresh updates cached flags`() {
    val initialFlags = """{"flag1": true}"""
    val updatedFlags = """{"flag1": false, "flag2": "new"}"""

    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(initialFlags))
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(updatedFlags))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )

    // Initial fetch
    client.getAllFlags()
    assertTrue(client.boolVariation("flag1", false))

    // Refresh
    client.refresh()
    assertFalse(client.boolVariation("flag1", true))
    assertEquals("new", client.stringVariation("flag2", ""))

    client.close()
  }

  @Test
  fun `test context with custom attributes is encoded correctly`() {
    val flagsJson = """{"test": true}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context =
      LDContext.builder("user-123")
        .name("Test User")
        .set("email", "test@example.com")
        .set("team", "engineering")
        .build()

    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    client.getAllFlags()

    val request = mockServer.takeRequest()
    assertTrue(request.path!!.contains("/msdk/evalx/contexts/"))

    client.close()
  }

  @Test
  fun `test client handles empty response`() {
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    val flags = client.getAllFlags()

    assertEquals(0, flags.size)
    client.close()
  }

  @Test
  fun `test client sends correct headers`() {
    val flagsJson = """{"test": true}"""
    mockServer.enqueue(MockResponse().setResponseCode(200).setBody(flagsJson))

    val context = LDContext.builder("test-user").build()
    val config = LDConfig.builder().streamingEnabled(false).build()

    val client =
      LDClient(
        "mob-test-key",
        context,
        config,
        pollingBaseUrl = mockServer.url("/").toString(),
        streamingBaseUrl = mockServer.url("/").toString(),
      )
    client.getAllFlags()

    val request = mockServer.takeRequest()
    assertEquals("mob-test-key", request.getHeader("Authorization"))
    assertEquals("LDClient-JVM", request.getHeader("User-Agent"))

    client.close()
  }
}

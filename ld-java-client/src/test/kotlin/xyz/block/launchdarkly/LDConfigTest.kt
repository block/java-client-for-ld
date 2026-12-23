package xyz.block.launchdarkly

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test

class LDConfigTest {
  @Test
  fun `test builder with custom values`() {
    val config = LDConfig.builder().streamingEnabled(false).build()

    assertFalse(config.streamingEnabled)
  }

  @Test
  fun `test builder defaults`() {
    val config = LDConfig.builder().build()

    assertTrue(config.streamingEnabled)
    assertNull(config.httpClient)
  }

  @Test
  fun `test builder is reusable`() {
    val builder = LDConfig.builder()

    val config1 = builder.build()
    val config2 = builder.streamingEnabled(false).build()

    assertTrue(config1.streamingEnabled)
    assertFalse(config2.streamingEnabled)
  }

  @Test
  fun `test config with streaming disabled`() {
    val config = LDConfig.builder().streamingEnabled(false).build()

    assertFalse(config.streamingEnabled)
  }

  @Test
  fun `test config with custom httpClient`() {
    val customClient = OkHttpClient.Builder().build()
    val config = LDConfig.builder().httpClient(customClient).build()

    assertNotNull(config.httpClient)
    assertEquals(customClient, config.httpClient)
  }

  @Test
  fun `test config with custom logger`() {
    val logs = mutableListOf<Pair<LDLogLevel, String>>()
    val config =
      LDConfig.builder()
        .logLevel(LDLogLevel.DEBUG)
        .logger { level, message, _ -> logs.add(level to message) }
        .build()

    // Test the logger works
    config.ldLogger.info("test message")
    assertEquals(1, logs.size)
    assertEquals(LDLogLevel.INFO, logs[0].first)
    assertEquals("test message", logs[0].second)

    // Test log level filtering
    logs.clear()
    val warnConfig =
      LDConfig.builder()
        .logLevel(LDLogLevel.WARN)
        .logger { level, message, _ -> logs.add(level to message) }
        .build()

    warnConfig.ldLogger.debug("should not appear")
    assertEquals(0, logs.size)

    warnConfig.ldLogger.warn("should appear")
    assertEquals(1, logs.size)
  }
}

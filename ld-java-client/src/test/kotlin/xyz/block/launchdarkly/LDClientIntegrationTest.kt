package xyz.block.launchdarkly

import com.launchdarkly.sdk.LDContext
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.condition.EnabledIf
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

/**
 * Integration tests that verify the client works against the real LaunchDarkly service.
 *
 * These tests use actual API keys and make real network requests to LaunchDarkly endpoints.
 * Configuration is provided via system properties:
 * - `ld.test.clientKey` for the client-side environment ID
 * - `ld.test.mobileKey` for the mobile SDK key
 * - `ld.test.flagKey` for the flag key to evaluate (optional, defaults to "test-flag")
 *
 * Tests are skipped if the keys are not provided.
 */
class LDClientIntegrationTest {
  companion object {
    // Client-side environment ID (uses /sdk/ and /eval/ endpoints)
    private val CLIENT_KEY = System.getProperty("ld.test.clientKey")

    // Mobile SDK key (uses /msdk/ and /meval/ endpoints)
    private val MOBILE_KEY = System.getProperty("ld.test.mobileKey")

    // Flag key to evaluate in tests (defaults to "test-flag")
    private val FLAG_KEY = System.getProperty("ld.test.flagKey", "test-flag")

    @JvmStatic
    fun hasTestKeys(): Boolean = !CLIENT_KEY.isNullOrBlank() || !MOBILE_KEY.isNullOrBlank()

    @JvmStatic
    fun testCombinations(): List<Arguments> {
      val combinations = mutableListOf<Arguments>()

      if (!CLIENT_KEY.isNullOrBlank()) {
        combinations.add(Arguments.of(CLIENT_KEY, "Client-side", true, "streaming"))
        combinations.add(Arguments.of(CLIENT_KEY, "Client-side", false, "polling"))
      }

      if (!MOBILE_KEY.isNullOrBlank()) {
        combinations.add(Arguments.of(MOBILE_KEY, "Mobile", true, "streaming"))
        combinations.add(Arguments.of(MOBILE_KEY, "Mobile", false, "polling"))
      }

      return combinations
    }
  }

  @EnabledIf("hasTestKeys", disabledReason = "LaunchDarkly test keys not provided")
  @ParameterizedTest(name = "{1} key can fetch flag with {3} mode")
  @MethodSource("testCombinations")
  fun `test key can fetch flag`(
    sdkKey: String,
    keyType: String,
    streamingEnabled: Boolean,
    mode: String,
  ) {
    val context = LDContext.create("integration-test-user-$mode-$keyType")
    val config =
      LDConfig.builder()
        .streamingEnabled(streamingEnabled)
        .logLevel(LDLogLevel.DEBUG)
        .logger { level, message, throwable ->
          if (throwable != null) {
            println("[$level] $message: $throwable")
          } else {
            println("[$level] $message")
          }
        }
        .build()

    val client = LDClient.create(sdkKey, context, config)

    try {
      // Get all flags (allFlagsState handles both streaming and polling internally)
      val allFlags = client.allFlagsState()
      println("[$keyType] Retrieved ${allFlags.size} flags in $mode mode")
      println("[$keyType] Available flags: ${allFlags.keys}")

      // Verify the flag exists
      assertTrue(client.isFlagKnown(FLAG_KEY), "Flag '$FLAG_KEY' should exist in $mode mode")

      // Get the flag value
      val flagValue = client.getFlag(FLAG_KEY)
      assertNotNull(flagValue, "Flag value should not be null")
      println("[$keyType] Flag '$FLAG_KEY' value in $mode mode: $flagValue")

      // Also test the typed variation methods
      val boolValue = client.boolVariation(FLAG_KEY, false)
      println("[$keyType] Flag '$FLAG_KEY' as boolean: $boolValue")
    } finally {
      client.close()
    }
  }
}

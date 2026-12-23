package xyz.block.launchdarkly

import com.launchdarkly.sdk.LDContext
import com.launchdarkly.sdk.LDValue
import java.io.IOException
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import xyz.block.launchdarkly.internal.LDLogger
import xyz.block.launchdarkly.internal.StreamingDataSource
import xyz.block.launchdarkly.internal.extractFlagValue

/** Type of SDK key being used. */
internal enum class SdkKeyType {
  /** Mobile key (starts with "mob-") - uses /msdk/ and /meval/ endpoints */
  MOBILE,
  /** Client-side ID (no prefix) - uses /sdk/ and /eval/ endpoints */
  CLIENT_SIDE;

  companion object {
    fun detect(key: String): SdkKeyType {
      return if (key.startsWith("mob-")) MOBILE else CLIENT_SIDE
    }
  }
}

/** A lightweight LaunchDarkly client for mobile and client-side SDK keys. */
public class LDClient
internal constructor(
  private val sdkKey: String,
  private val context: LDContext,
  private val config: LDConfig = LDConfig(),
  private val pollingBaseUrl: String = POLLING_BASE_URL,
  streamingBaseUrl: String = STREAMING_BASE_URL,
) {
  private val logger: LDLogger = config.ldLogger
  private val keyType: SdkKeyType = SdkKeyType.detect(sdkKey)

  private val httpClient: OkHttpClient =
    config.httpClient
      ?: OkHttpClient.Builder()
        .connectTimeout(10.seconds.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .readTimeout(30.seconds.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .writeTimeout(10.seconds.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        .build()

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
  }

  private val cachedFlags: ConcurrentHashMap<String, LDValue> = ConcurrentHashMap()

  private val streamingDataSource: StreamingDataSource? =
    if (config.streamingEnabled) {
      StreamingDataSource(sdkKey, context, streamingBaseUrl, httpClient, config.ldLogger, keyType)
    } else {
      null
    }

  init {
    require(sdkKey.isNotBlank()) { "SDK key cannot be blank" }
    logger.debug(
      "Initializing LaunchDarkly client (${keyType.name}) for context: ${context.key}, streaming=${config.streamingEnabled}",
    )

    if (config.streamingEnabled) {
      // For streaming mode: start streaming connection immediately
      // Flags will be populated when the first SSE event arrives
      try {
        logger.debug("Starting streaming connection - flags will be populated from SSE events")
        streamingDataSource?.start()
      } catch (e: Exception) {
        logger.error("Failed to start streaming", e)
      }
    }
  }

  /**
   * Waits for the client to be initialized with feature flags.
   *
   * In streaming mode: waits for the first SSE event to arrive (with timeout). In polling mode:
   * returns immediately as flags are fetched on-demand.
   *
   * @param timeout Maximum time to wait
   * @return true if initialized within timeout, false otherwise
   */
  public fun awaitInitialization(timeout: Duration = 5.seconds): Boolean {
    if (config.streamingEnabled && streamingDataSource != null) {
      return streamingDataSource.awaitInitialData(timeout)
    }
    // Polling mode is always "initialized"
    return true
  }

  /**
   * Gets all feature flags for the current context as a map.
   *
   * In streaming mode: waits briefly for initial SSE data, then returns flags from streaming cache
   * which is updated in real-time via SSE events.
   *
   * In polling mode: returns cached flags or fetches from server if cache is empty.
   *
   * @return Map of flag keys to LDValue objects
   */
  public fun allFlagsState(): Map<String, LDValue> {
    // If streaming is enabled, use streaming data source (real-time updates via SSE)
    if (config.streamingEnabled && streamingDataSource != null) {
      // Wait briefly for initial data if not yet received
      if (!streamingDataSource.hasReceivedInitialData()) {
        logger.info("Waiting for initial SSE event...")
        streamingDataSource.awaitInitialData(5.seconds)
      }

      if (streamingDataSource.hasReceivedInitialData()) {
        logger.debug("Returning flags from streaming cache (updated via SSE)")
        return streamingDataSource.getCurrentFlags()
      }

      // Timeout waiting for streaming data
      logger.warn("Streaming connection did not receive initial data within timeout")
      return emptyMap()
    }

    // Polling mode: fetch if cache is empty
    if (cachedFlags.isEmpty()) {
      try {
        logger.debug("Cache empty in polling mode, fetching flags")
        getAllFlags()
      } catch (e: IOException) {
        logger.error("Failed to fetch flags", e)
      }
    } else {
      logger.debug("Returning cached flags (polling mode)")
    }

    return cachedFlags.toMap()
  }

  /**
   * Fetches all feature flags for the current context from LaunchDarkly.
   *
   * Note: In streaming mode, this should only be called during initialization for bootstrap.
   * Subsequent flag reads should use the streaming cache which is updated via SSE events.
   *
   * @return Map of flag keys to their evaluated values
   * @throws IOException if the network request fails
   */
  @Throws(IOException::class)
  public fun getAllFlags(): Map<String, LDValue> {
    logger.debug("Polling flags from server for context: ${context.key}")

    val url = buildFlagsUrl()
    val request =
      Request.Builder()
        .url(url)
        .header("Authorization", sdkKey)
        .header("User-Agent", "LDClient-JVM")
        .get()
        .build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IOException("Failed to fetch flags: ${response.code} ${response.message}")
      }

      // Parse the response as a map of flag keys to flag objects
      val flagsMap = json.decodeFromString<Map<String, JsonElement>>(response.body.string())
      val newFlags = flagsMap.mapValues { (_, flagObj) -> extractFlagValue(flagObj) }

      cachedFlags.clear()
      cachedFlags.putAll(newFlags)

      logger.debug("Successfully polled ${cachedFlags.size} flags from server")
      return cachedFlags.toMap()
    }
  }

  /**
   * Gets a specific feature flag value.
   *
   * In streaming mode: returns the current value from the streaming cache, which is updated in
   * real-time via SSE events. The cache is initially populated during client initialization.
   *
   * In polling mode: fetches from cache or polls if cache is empty.
   *
   * @param key The feature flag key
   * @param defaultValue The default value to return if the flag is not found
   * @return The flag value or default if not found
   */
  public fun getFlag(key: String, defaultValue: LDValue = LDValue.ofNull()): LDValue {
    // If streaming is enabled, use streaming data source (real-time updates via SSE)
    if (config.streamingEnabled && streamingDataSource != null) {
      // First check if streaming has received any updates
      if (streamingDataSource.hasReceivedInitialData()) {
        return streamingDataSource.getCurrentFlags()[key] ?: defaultValue
      }
      // If streaming hasn't received data yet, use bootstrap cache
      return cachedFlags[key] ?: defaultValue
    }

    // Polling mode: fetch if cache is empty
    if (cachedFlags.isEmpty()) {
      try {
        getAllFlags()
      } catch (e: IOException) {
        logger.error("Failed to fetch flags", e)
        return defaultValue
      }
    }

    return cachedFlags[key] ?: defaultValue
  }

  /**
   * Gets a boolean feature flag value.
   *
   * @param key The feature flag key
   * @param defaultValue The default value if the flag is not found or not a boolean
   * @return The boolean flag value
   */
  public fun boolVariation(key: String, defaultValue: Boolean = false): Boolean {
    val value = getFlag(key)
    return if (value.isNull) defaultValue else value.booleanValue()
  }

  /**
   * Gets a string feature flag value.
   *
   * @param key The feature flag key
   * @param defaultValue The default value if the flag is not found or not a string
   * @return The string flag value
   */
  public fun stringVariation(key: String, defaultValue: String = ""): String {
    val value = getFlag(key)
    return if (value.isNull) defaultValue else value.stringValue()
  }

  /**
   * Gets a numeric feature flag value.
   *
   * @param key The feature flag key
   * @param defaultValue The default value if the flag is not found or not a number
   * @return The numeric flag value
   */
  public fun numberVariation(key: String, defaultValue: Double = 0.0): Double {
    val value = getFlag(key)
    return if (value.isNull) defaultValue else value.doubleValue()
  }

  /**
   * Gets an integer feature flag value.
   *
   * @param key The feature flag key
   * @param defaultValue The default value if the flag is not found or not a number
   * @return The integer flag value
   */
  public fun intVariation(key: String, defaultValue: Int = 0): Int {
    val value = getFlag(key)
    return if (value.isNull) defaultValue else value.intValue()
  }

  /**
   * Gets a JSON feature flag value.
   *
   * @param key The feature flag key
   * @param defaultValue The default value if the flag is not found
   * @return The JSON flag value
   */
  public fun jsonVariation(key: String, defaultValue: LDValue = LDValue.ofNull()): LDValue {
    return getFlag(key, defaultValue)
  }

  /**
   * Checks if a feature flag exists in the cache.
   *
   * @param key The feature flag key
   * @return true if the flag exists
   */
  public fun isFlagKnown(key: String): Boolean {
    // If streaming is enabled, check streaming data source
    if (config.streamingEnabled && streamingDataSource != null) {
      if (streamingDataSource.hasReceivedInitialData()) {
        return streamingDataSource.getCurrentFlags().containsKey(key)
      }
    }
    // Otherwise check cached flags (polling mode)
    return cachedFlags.containsKey(key)
  }

  /**
   * Refreshes the cached flags by fetching from LaunchDarkly.
   *
   * Note: In streaming mode, this forces a poll which should not be necessary as flags are updated
   * in real-time via SSE. This method is primarily intended for polling mode or for manual cache
   * refresh in exceptional circumstances.
   *
   * @throws IOException if the network request fails
   */
  @Throws(IOException::class)
  public fun refresh() {
    if (config.streamingEnabled) {
      logger.warn(
        "refresh() called in streaming mode - this forces a poll which should not be necessary as streaming provides real-time updates",
      )
    }
    getAllFlags()
  }

  /**
   * Adds a listener for flag change notifications. Only works when streaming is enabled.
   *
   * @param listener The listener to add
   */
  public fun addFlagChangeListener(listener: FlagChangeListener) {
    streamingDataSource?.addListener(listener)
      ?: error("Cannot add listener: streaming is not enabled")
  }

  /**
   * Removes a flag change listener.
   *
   * @param listener The listener to remove
   */
  public fun removeFlagChangeListener(listener: FlagChangeListener) {
    streamingDataSource?.removeListener(listener)
  }

  /** Closes the client and releases resources. */
  public fun close() {
    streamingDataSource?.stop()
    httpClient.dispatcher.executorService.shutdown()
    httpClient.connectionPool.evictAll()
    logger.debug("LaunchDarkly client closed")
  }

  private fun buildFlagsUrl(): String {
    val baseUrl = pollingBaseUrl.trimEnd('/')
    val contextJson = context.toString()
    val encodedContext =
      Base64.getUrlEncoder().withoutPadding().encodeToString(contextJson.toByteArray())

    return when (keyType) {
      SdkKeyType.MOBILE -> "$baseUrl/msdk/evalx/contexts/$encodedContext"
      SdkKeyType.CLIENT_SIDE -> "$baseUrl/sdk/evalx/$sdkKey/contexts/$encodedContext"
    }
  }

  public companion object {
    /** Standard LaunchDarkly polling endpoint base URL. */
    internal const val POLLING_BASE_URL = "https://clientsdk.launchdarkly.com"

    /** Standard LaunchDarkly streaming endpoint base URL. */
    internal const val STREAMING_BASE_URL = "https://clientstream.launchdarkly.com"

    /**
     * Creates a new LaunchDarkly client.
     *
     * Automatically detects the key type:
     * - Mobile keys (starting with "mob-") use mobile SDK endpoints
     * - Client-side IDs (no prefix) use client-side SDK endpoints
     *
     * @param sdkKey The LaunchDarkly SDK key (mobile key or client-side ID)
     * @param context The user/context for flag evaluation
     * @param config Optional configuration
     * @return A new client instance
     */
    public fun create(sdkKey: String, context: LDContext, config: LDConfig = LDConfig()): LDClient =
      LDClient(sdkKey, context, config)
  }
}

package xyz.block.launchdarkly.internal

import com.launchdarkly.sdk.LDContext
import com.launchdarkly.sdk.LDValue
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import xyz.block.launchdarkly.FlagChangeEvent
import xyz.block.launchdarkly.FlagChangeListener
import xyz.block.launchdarkly.SdkKeyType

/**
 * Manages the streaming connection to LaunchDarkly for real-time flag updates.
 *
 * @property sdkKey The LaunchDarkly SDK key (mobile key or client-side ID)
 * @property context The user/context for feature flag evaluation
 * @property baseUrl The base URL for the streaming endpoint
 * @property httpClient The OkHttp client to use for connections
 * @property logger The logger instance
 * @property keyType The type of SDK key being used
 */
internal class StreamingDataSource(
  private val sdkKey: String,
  private val context: LDContext,
  private val baseUrl: String,
  private val httpClient: OkHttpClient,
  private val logger: LDLogger,
  private val keyType: SdkKeyType,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  private val listeners = CopyOnWriteArrayList<FlagChangeListener>()
  private val isStarted = AtomicBoolean(false)
  private val hasReceivedData = AtomicBoolean(false)
  private val initialDataLatch = CountDownLatch(1)

  @Volatile private var eventSource: EventSource? = null
  private val currentFlags: ConcurrentHashMap<String, LDValue> = ConcurrentHashMap()

  /**
   * Starts the streaming connection.
   *
   * Note: This method returns immediately. The initial flags will be populated asynchronously as
   * events are received. Use [hasReceivedInitialData] to check if data has been received.
   */
  fun start() {
    if (!isStarted.compareAndSet(false, true)) {
      return
    }

    logger.info("Starting streaming connection for context: ${context.key}")

    val streamUrl = buildStreamUrl()
    val request =
      Request.Builder()
        .url(streamUrl)
        .header("Authorization", sdkKey)
        .header("User-Agent", "LDClient-JVM")
        .header("Accept", "text/event-stream")
        .build()

    val eventSourceListener =
      object : EventSourceListener() {
        override fun onOpen(eventSource: EventSource, response: Response) {
          logger.debug("Streaming connection opened - waiting for SSE events")
        }

        override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
          logger.debug("Received SSE event: type=$type, id=$id")
          handleEvent(type, data)
        }

        override fun onClosed(eventSource: EventSource) {
          logger.debug("Streaming connection closed")
        }

        override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
          logger.error("Streaming connection failed: ${response?.code} ${response?.message}", t)
          if (response != null && response.code in 400..499) {
            // Client errors are not recoverable
            logger.error("Client error, will not retry")
            stop()
          }
        }
      }

    eventSource =
      EventSources.createFactory(httpClient).newEventSource(request, eventSourceListener)
  }

  /** Stops the streaming connection. */
  fun stop() {
    if (!isStarted.compareAndSet(true, false)) {
      return
    }

    logger.info("Stopping streaming connection")
    eventSource?.cancel()
    eventSource = null
  }

  /**
   * Adds a flag change listener.
   *
   * @param listener The listener to add
   */
  fun addListener(listener: FlagChangeListener) {
    listeners.add(listener)
  }

  /**
   * Removes a flag change listener.
   *
   * @param listener The listener to remove
   */
  fun removeListener(listener: FlagChangeListener) {
    listeners.remove(listener)
  }

  /**
   * Gets the current cached flags.
   *
   * @return Immutable copy of all current flags
   */
  fun getCurrentFlags(): Map<String, LDValue> = currentFlags.toMap()

  /**
   * Returns true if the streaming connection has received initial data.
   *
   * @return true if at least one event has been received
   */
  fun hasReceivedInitialData(): Boolean = hasReceivedData.get()

  /**
   * Waits for the streaming connection to receive initial data.
   *
   * @param timeout Maximum time to wait
   * @return true if data was received within the timeout, false otherwise
   */
  fun awaitInitialData(timeout: Duration): Boolean {
    return try {
      initialDataLatch.await(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)
    } catch (e: InterruptedException) {
      logger.warn("Interrupted while waiting for initial streaming data", e)
      Thread.currentThread().interrupt()
      false
    }
  }

  internal fun handleEvent(type: String?, data: String) {
    try {
      when (type) {
        "put" -> {
          // Full flag set update
          val flagsMap = json.decodeFromString<Map<String, JsonElement>>(data)
          val newFlags = flagsMap.mapValues { (_, flagObj) -> extractFlagValue(flagObj) }
          currentFlags.clear()
          currentFlags.putAll(newFlags)
          if (hasReceivedData.compareAndSet(false, true)) {
            // First data received - signal waiting threads
            initialDataLatch.countDown()
            logger.info("Received initial flag update via SSE: ${newFlags.size} flags")
          } else {
            logger.info("Received flag update via SSE: ${newFlags.size} flags")
          }
          notifyListeners(newFlags)
        }
        "patch" -> {
          // Individual flag update
          val patchData = json.decodeFromString<PatchEvent>(data)
          val updatedFlags = mutableMapOf<String, LDValue>()

          patchData.key?.let { key ->
            patchData.value?.let { flagObj ->
              val ldValue = extractFlagValue(flagObj)
              currentFlags[key] = ldValue
              updatedFlags[key] = ldValue
              if (hasReceivedData.compareAndSet(false, true)) {
                // First data received - signal waiting threads
                initialDataLatch.countDown()
              }
              logger.info("Received flag patch via SSE for key: $key")
            }
          }

          if (updatedFlags.isNotEmpty()) {
            notifyListeners(updatedFlags)
          }
        }
        "delete" -> {
          // Flag deletion
          val deleteData = json.decodeFromString<DeleteEvent>(data)
          deleteData.key?.let { key ->
            if (currentFlags.remove(key) != null) {
              logger.info("Received flag deletion for key: $key")
              notifyListeners(emptyMap()) // Notify with empty map for deletions
            }
          }
        }
        "ping" -> {
          // Keep-alive ping, no action needed
          logger.debug("Received ping")
        }
        else -> {
          logger.debug("Received unknown event type: $type")
        }
      }
    } catch (e: Exception) {
      logger.error("Failed to process event: type=$type", e)
    }
  }

  private fun notifyListeners(updatedFlags: Map<String, LDValue>) {
    listeners.forEach { listener ->
      try {
        updatedFlags.forEach { (key, value) -> listener.onFlagChange(FlagChangeEvent(key, value)) }
      } catch (e: Exception) {
        logger.error("Error notifying listener", e)
      }
    }
  }

  private fun buildStreamUrl(): String {
    val base = baseUrl.trimEnd('/')
    val contextJson = context.toString()
    val encodedContext =
      Base64.getUrlEncoder().withoutPadding().encodeToString(contextJson.toByteArray())

    return when (keyType) {
      SdkKeyType.MOBILE -> "$base/meval/$encodedContext"
      SdkKeyType.CLIENT_SIDE -> "$base/eval/$sdkKey/$encodedContext"
    }
  }

  @Serializable
  private data class PatchEvent(val key: String? = null, val value: JsonElement? = null)

  @Serializable private data class DeleteEvent(val key: String? = null, val version: Int? = null)
}

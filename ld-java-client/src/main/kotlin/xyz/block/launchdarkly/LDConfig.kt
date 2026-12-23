package xyz.block.launchdarkly

import okhttp3.OkHttpClient
import xyz.block.launchdarkly.internal.LDLogger

/** Log level for LaunchDarkly SDK logging. */
public enum class LDLogLevel {
  ERROR,
  WARN,
  INFO,
  DEBUG,
}

/**
 * Function interface for custom logging implementations.
 *
 * This interface allows you to provide a custom logger that will receive log messages from the
 * LaunchDarkly SDK.
 *
 * @see LDConfig.Builder.logger
 */
public fun interface LDLoggerFunction {
  /**
   * Logs a message with the specified level and optional throwable.
   *
   * @param level The log level
   * @param message The log message
   * @param throwable Optional throwable/exception to log
   */
  public fun log(level: LDLogLevel, message: String, throwable: Throwable?)
}

/**
 * Configuration options for the LaunchDarkly mobile client.
 *
 * @property streamingEnabled Whether to use streaming for real-time updates (default: true)
 * @property httpClient Optional custom OkHttpClient to use for HTTP requests
 */
@ConsistentCopyVisibility
public data class LDConfig
internal constructor(
  val streamingEnabled: Boolean = true,
  internal val ldLogger: LDLogger = LDLogger.NO_OP,
  val httpClient: OkHttpClient? = null,
) {
  public companion object {
    /** Creates a builder for LDConfig. */
    public fun builder(): Builder = Builder()
  }

  /** Builder for LDConfig. */
  public class Builder() {
    private var logLevel: LDLogLevel = LDLogLevel.WARN
    private var logger: LDLoggerFunction? = null
    private var streamingEnabled: Boolean = true
    private var httpClient: OkHttpClient? = null

    /**
     * Sets the log level for LaunchDarkly SDK logging. Use DEBUG to see detailed logs including
     * streaming events and flag updates.
     */
    public fun logLevel(level: LDLogLevel): Builder = apply { this.logLevel = level }

    /**
     * Sets a custom logger function to receive log messages.
     *
     * Thanks to Kotlin's fun interface support, you can pass a lambda directly:
     * ```
     * .logger { level, message, throwable ->
     *   when (level) {
     *     LDLogLevel.ERROR -> logger.error(message, throwable)
     *     LDLogLevel.WARN -> logger.warn(message, throwable)
     *     LDLogLevel.INFO -> logger.info(message)
     *     LDLogLevel.DEBUG -> logger.debug(message)
     *   }
     * }
     * ```
     *
     * Or implement the [LDLoggerFunction] interface for more complex scenarios.
     *
     * @param loggerFn The logger function to use
     */
    public fun logger(loggerFn: LDLoggerFunction): Builder = apply { this.logger = loggerFn }

    /** Enables or disables streaming for real-time flag updates. */
    public fun streamingEnabled(enabled: Boolean): Builder = apply {
      this.streamingEnabled = enabled
    }

    /**
     * Sets a custom OkHttpClient to use for HTTP requests.
     *
     * Use this to customize timeouts, interceptors, or other HTTP settings. If not set, a default
     * OkHttpClient will be created with reasonable timeouts.
     *
     * @param client The OkHttpClient to use
     */
    public fun httpClient(client: OkHttpClient): Builder = apply { this.httpClient = client }

    /** Builds the LDConfig instance. */
    public fun build(): LDConfig =
      LDConfig(
        streamingEnabled = streamingEnabled,
        ldLogger = LDLogger(logLevel, logger),
        httpClient = httpClient,
      )
  }
}

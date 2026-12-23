package xyz.block.launchdarkly.internal

import xyz.block.launchdarkly.LDLogLevel
import xyz.block.launchdarkly.LDLoggerFunction

/** Internal logging wrapper that respects the configured log level and uses custom logger. */
internal class LDLogger(
  private val configuredLevel: LDLogLevel,
  private val loggerFn: LDLoggerFunction?,
) {
  companion object {
    val NO_OP = LDLogger(LDLogLevel.ERROR, null)
  }

  private fun log(level: LDLogLevel, message: String, throwable: Throwable? = null) {
    if (configuredLevel.ordinal >= level.ordinal) {
      loggerFn?.log(level, message, throwable)
    }
  }

  fun error(message: String, throwable: Throwable? = null) {
    log(LDLogLevel.ERROR, message, throwable)
  }

  fun warn(message: String, throwable: Throwable? = null) {
    log(LDLogLevel.WARN, message, throwable)
  }

  fun info(message: String) {
    log(LDLogLevel.INFO, message)
  }

  fun debug(message: String) {
    log(LDLogLevel.DEBUG, message)
  }
}

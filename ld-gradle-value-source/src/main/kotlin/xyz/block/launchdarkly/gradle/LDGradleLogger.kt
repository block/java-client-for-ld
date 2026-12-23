package xyz.block.launchdarkly.gradle

import org.gradle.api.logging.Logger
import org.gradle.api.logging.Logging
import xyz.block.launchdarkly.LDLogLevel
import xyz.block.launchdarkly.LDLoggerFunction

/** Logger implementation that integrates LaunchDarkly SDK logging with Gradle's logging system. */
internal object LDGradleLogger : LDLoggerFunction {
  private val logger: Logger = Logging.getLogger(LDGradleLogger::class.java)

  override fun log(level: LDLogLevel, message: String, throwable: Throwable?) =
    when (level) {
      LDLogLevel.ERROR -> logger.error(message, throwable)
      LDLogLevel.WARN -> logger.warn(message, throwable)
      LDLogLevel.INFO -> logger.info(message, throwable)
      LDLogLevel.DEBUG -> logger.debug(message, throwable)
    }
}

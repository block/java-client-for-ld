@file:Suppress("UnstableApiUsage")

package xyz.block.launchdarkly.gradle

import com.launchdarkly.sdk.LDContext
import org.gradle.api.provider.Property
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import xyz.block.launchdarkly.LDClient
import xyz.block.launchdarkly.LDConfig
import xyz.block.launchdarkly.LDLogLevel

/**
 * Base interface for LaunchDarkly [ValueSourceParameters].
 *
 * Provides common parameters shared by all LaunchDarkly [ValueSource] implementations.
 */
public sealed interface LDBaseParams : ValueSourceParameters {
  /** The name of the LaunchDarkly feature flag to retrieve. */
  public val flagName: Property<String>

  /** The LaunchDarkly SDK key (mobile key or client-side ID). */
  public val sdkKey: Property<String>
}

/**
 * Sealed interface for all LaunchDarkly [ValueSource] implementations.
 *
 * Provides common configuration and client management for all flag types.
 */
public sealed interface LDValueSource<T : Any, P : LDBaseParams> : ValueSource<T, P> {

  public companion object {
    /** Shared configuration for all ValueSource instances. */
    internal val sharedConfig: LDConfig =
      LDConfig.builder()
        .streamingEnabled(false)
        .logLevel(LDLogLevel.WARN)
        .logger(LDGradleLogger)
        .build()

    /** Creates a LaunchDarkly client from parameters. */
    internal fun <P : LDBaseParams> createClient(parameters: P): LDClient {
      // Use system username as context for build-time flag evaluation
      val context = LDContext.create(System.getProperty("user.name") ?: "unknown")

      return LDClient.create(
        sdkKey = parameters.sdkKey.get(),
        context = context,
        config = sharedConfig,
      )
    }
  }
}

/** [ValueSource] for boolean flags. */
public abstract class LDBooleanValueSource : LDValueSource<Boolean, LDBooleanValueSource.Params> {

  public interface Params : LDBaseParams {
    /** Default value to use if the flag is not found or not evaluated. */
    public val default: Property<Boolean>
  }

  override fun obtain(): Boolean {
    val client = LDValueSource.createClient(parameters)
    return try {
      client.boolVariation(
        parameters.flagName.get(),
        defaultValue = parameters.default.getOrElse(false),
      )
    } finally {
      client.close()
    }
  }
}

/** [ValueSource] for string flags. */
public abstract class LDStringValueSource : LDValueSource<String, LDStringValueSource.Params> {

  public interface Params : LDBaseParams {
    /** Default value to use if the flag is not found or not evaluated. */
    public val default: Property<String>
  }

  override fun obtain(): String {
    val client = LDValueSource.createClient(parameters)
    return try {
      client.stringVariation(
        parameters.flagName.get(),
        defaultValue = parameters.default.getOrElse(""),
      )
    } finally {
      client.close()
    }
  }
}

/** [ValueSource] for numeric (double) flags. */
public abstract class LDDoubleValueSource : LDValueSource<Double, LDDoubleValueSource.Params> {

  public interface Params : LDBaseParams {
    /** Default value to use if the flag is not found or not evaluated. */
    public val default: Property<Double>
  }

  override fun obtain(): Double {
    val client = LDValueSource.createClient(parameters)
    return try {
      client.numberVariation(
        parameters.flagName.get(),
        defaultValue = parameters.default.getOrElse(0.0),
      )
    } finally {
      client.close()
    }
  }
}

/** [ValueSource] for integer flags. */
public abstract class LDIntValueSource : LDValueSource<Int, LDIntValueSource.Params> {

  public interface Params : LDBaseParams {
    /** Default value to use if the flag is not found or not evaluated. */
    public val default: Property<Int>
  }

  override fun obtain(): Int {
    val client = LDValueSource.createClient(parameters)
    return try {
      client
        .numberVariation(
          parameters.flagName.get(),
          defaultValue = parameters.default.getOrElse(0).toDouble(),
        )
        .toInt()
    } finally {
      client.close()
    }
  }
}

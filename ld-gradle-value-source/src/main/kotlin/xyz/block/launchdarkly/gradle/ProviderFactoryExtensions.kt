@file:Suppress("UnstableApiUsage")

package xyz.block.launchdarkly.gradle

import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory

/** Gradle property name for the default LaunchDarkly SDK key. */
public const val SDK_KEY_PROPERTY: String = "launchdarkly.gradle.valuesource.sdkKey"

/**
 * Gets the SDK key from the provided parameter or falls back to the Gradle property.
 *
 * @param sdkKey Explicit SDK key override, or null to use the Gradle property
 * @return Provider of the SDK key
 */
private fun ProviderFactory.resolveSdkKey(sdkKey: String?): Provider<String> =
  when (sdkKey) {
    null -> gradleProperty(SDK_KEY_PROPERTY)
    else -> provider { sdkKey }
  }

/**
 * Extension function to retrieve a boolean feature flag from LaunchDarkly during Gradle
 * configuration.
 *
 * This function creates a [Provider] backed by a [LDBooleanValueSource] that fetches the flag value
 * from LaunchDarkly's client-side SDK endpoints.
 *
 * The SDK key can be provided explicitly or read from the Gradle property
 * `launchdarkly.gradle.valuesource.sdkKey`.
 *
 * Example usage in build.gradle.kts:
 * ```kotlin
 * // With explicit SDK key
 * val enableFeature = providers.launchDarklyBoolean(
 *   flagName = "my-feature-flag",
 *   sdkKey = "mob-your-mobile-key",
 *   defaultValue = false
 * )
 *
 * // Using SDK key from gradle.properties
 * val anotherFeature = providers.launchDarklyBoolean(
 *   flagName = "another-feature",
 *   defaultValue = true
 * )
 * ```
 *
 * @param flagName The name of the LaunchDarkly feature flag to retrieve
 * @param sdkKey The LaunchDarkly SDK key (mobile key or client-side ID). If null, reads from the
 *   Gradle property `launchdarkly.gradle.valuesource.sdkKey`
 * @param defaultValue The default value to use if the flag is not found (defaults to false)
 * @return A [Provider] that lazily fetches the boolean flag value
 */
@JvmOverloads
public fun ProviderFactory.launchDarklyBoolean(
  flagName: String,
  sdkKey: String? = null,
  defaultValue: Boolean = false,
): Provider<Boolean> {
  return of(LDBooleanValueSource::class.java) {
    it.parameters.flagName.set(flagName)
    it.parameters.sdkKey.set(resolveSdkKey(sdkKey))
    it.parameters.default.set(defaultValue)
  }
}

/**
 * Extension function to retrieve a string feature flag from LaunchDarkly during Gradle
 * configuration.
 *
 * This function creates a [Provider] backed by a [LDStringValueSource] that fetches the flag value
 * from LaunchDarkly's client-side SDK endpoints.
 *
 * The SDK key can be provided explicitly or read from the Gradle property
 * `launchdarkly.gradle.valuesource.sdkKey`.
 *
 * Example usage in build.gradle.kts:
 * ```kotlin
 * // With explicit SDK key
 * val buildVariant = providers.launchDarklyString(
 *   flagName = "build-variant",
 *   sdkKey = "mob-your-mobile-key",
 *   defaultValue = "release"
 * )
 *
 * // Using SDK key from gradle.properties
 * val anotherVariant = providers.launchDarklyString(
 *   flagName = "another-variant",
 *   defaultValue = "debug"
 * )
 * ```
 *
 * @param flagName The name of the LaunchDarkly feature flag to retrieve
 * @param sdkKey The LaunchDarkly SDK key (mobile key or client-side ID). If null, reads from the
 *   Gradle property `launchdarkly.gradle.valuesource.sdkKey`
 * @param defaultValue The default value to use if the flag is not found (defaults to empty string)
 * @return A [Provider] that lazily fetches the string flag value
 */
@JvmOverloads
public fun ProviderFactory.launchDarklyString(
  flagName: String,
  sdkKey: String? = null,
  defaultValue: String = "",
): Provider<String> {
  return of(LDStringValueSource::class.java) {
    it.parameters.flagName.set(flagName)
    it.parameters.sdkKey.set(resolveSdkKey(sdkKey))
    it.parameters.default.set(defaultValue)
  }
}

/**
 * Extension function to retrieve a double (numeric) feature flag from LaunchDarkly during Gradle
 * configuration.
 *
 * This function creates a [Provider] backed by a [LDDoubleValueSource] that fetches the flag value
 * from LaunchDarkly's client-side SDK endpoints.
 *
 * The SDK key can be provided explicitly or read from the Gradle property
 * `launchdarkly.gradle.valuesource.sdkKey`.
 *
 * Example usage in build.gradle.kts:
 * ```kotlin
 * // With explicit SDK key
 * val timeout = providers.launchDarklyDouble(
 *   flagName = "request-timeout",
 *   sdkKey = "mob-your-mobile-key",
 *   defaultValue = 30.0
 * )
 *
 * // Using SDK key from gradle.properties
 * val anotherTimeout = providers.launchDarklyDouble(
 *   flagName = "another-timeout",
 *   defaultValue = 60.0
 * )
 * ```
 *
 * @param flagName The name of the LaunchDarkly feature flag to retrieve
 * @param sdkKey The LaunchDarkly SDK key (mobile key or client-side ID). If null, reads from the
 *   Gradle property `launchdarkly.gradle.valuesource.sdkKey`
 * @param defaultValue The default value to use if the flag is not found (defaults to 0.0)
 * @return A [Provider] that lazily fetches the double flag value
 */
@JvmOverloads
public fun ProviderFactory.launchDarklyDouble(
  flagName: String,
  sdkKey: String? = null,
  defaultValue: Double = 0.0,
): Provider<Double> {
  return of(LDDoubleValueSource::class.java) {
    it.parameters.flagName.set(flagName)
    it.parameters.sdkKey.set(resolveSdkKey(sdkKey))
    it.parameters.default.set(defaultValue)
  }
}

/**
 * Extension function to retrieve an integer feature flag from LaunchDarkly during Gradle
 * configuration.
 *
 * This function creates a [Provider] backed by a [LDIntValueSource] that fetches the flag value
 * from LaunchDarkly's client-side SDK endpoints.
 *
 * The SDK key can be provided explicitly or read from the Gradle property
 * `launchdarkly.gradle.valuesource.sdkKey`.
 *
 * Example usage in build.gradle.kts:
 * ```kotlin
 * // With explicit SDK key
 * val maxRetries = providers.launchDarklyInt(
 *   flagName = "max-retries",
 *   sdkKey = "mob-your-mobile-key",
 *   defaultValue = 3
 * )
 *
 * // Using SDK key from gradle.properties
 * val anotherMax = providers.launchDarklyInt(
 *   flagName = "another-max",
 *   defaultValue = 5
 * )
 * ```
 *
 * @param flagName The name of the LaunchDarkly feature flag to retrieve
 * @param sdkKey The LaunchDarkly SDK key (mobile key or client-side ID). If null, reads from the
 *   Gradle property `launchdarkly.gradle.valuesource.sdkKey`
 * @param defaultValue The default value to use if the flag is not found (defaults to 0)
 * @return A [Provider] that lazily fetches the integer flag value
 */
@JvmOverloads
public fun ProviderFactory.launchDarklyInt(
  flagName: String,
  sdkKey: String? = null,
  defaultValue: Int = 0,
): Provider<Int> {
  return of(LDIntValueSource::class.java) {
    it.parameters.flagName.set(flagName)
    it.parameters.sdkKey.set(resolveSdkKey(sdkKey))
    it.parameters.default.set(defaultValue)
  }
}

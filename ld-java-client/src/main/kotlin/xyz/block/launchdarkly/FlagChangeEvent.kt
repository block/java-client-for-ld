package xyz.block.launchdarkly

import com.launchdarkly.sdk.LDValue

/**
 * Event representing a feature flag change.
 *
 * Unlike the official server SDK's FlagChangeEvent (which only contains the key), this event also
 * includes the new value for convenience in streaming scenarios where the value is immediately
 * available.
 *
 * The specified flag may have been modified directly, or this may be an indirect change due to a
 * change in some other flag that is a prerequisite for this flag.
 *
 * @property key The key of the feature flag whose configuration has changed
 * @property value The new value of the feature flag
 */
public data class FlagChangeEvent(public val key: String, public val value: LDValue)

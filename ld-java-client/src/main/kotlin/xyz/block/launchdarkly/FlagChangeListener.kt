package xyz.block.launchdarkly

/**
 * An event listener that is notified when a feature flag's configuration has changed.
 *
 * This notification means that the flag has been updated on the server. In streaming mode, the new
 * value is immediately available in the event. To use the new value, access it via
 * [FlagChangeEvent.value] or re-evaluate the flag using the client.
 *
 * Example usage:
 * ```kotlin
 * client.addFlagChangeListener { event ->
 *   println("Flag ${event.key} changed to: ${event.value}")
 * }
 * ```
 *
 * @see FlagChangeEvent
 * @see LDClient.addFlagChangeListener
 * @see LDClient.removeFlagChangeListener
 */
public fun interface FlagChangeListener {
  /**
   * The SDK calls this method when a feature flag's configuration has changed in some way.
   *
   * @param event the event parameters containing the flag key and new value
   */
  public fun onFlagChange(event: FlagChangeEvent)
}

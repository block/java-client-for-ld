package xyz.block.launchdarkly.internal

import com.launchdarkly.sdk.LDValue
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Extracts the [LDValue] from a flag object returned by LaunchDarkly.
 *
 * LaunchDarkly returns flag objects with a "value" field containing the actual flag value. This
 * function handles both the full flag object format and simple value formats.
 *
 * @param flagObj The JSON element representing the flag object
 * @return The extracted LDValue
 */
internal fun extractFlagValue(flagObj: JsonElement): LDValue {
  val valueElement =
    if (flagObj is JsonObject && flagObj.containsKey("value")) {
      flagObj["value"]!!
    } else {
      // Fallback for simple values
      flagObj
    }
  return LDValue.parse(valueElement.toString())
}

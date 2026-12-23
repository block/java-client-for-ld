package xyz.block.launchdarkly

import com.launchdarkly.sdk.LDValue
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class FlagChangeListenerTest {

  @Test
  fun `test listener receives flag changes`() {
    val receivedFlags = mutableMapOf<String, LDValue>()

    val listener = FlagChangeListener { event -> receivedFlags[event.key] = event.value }

    val testFlags =
      mapOf("flag1" to LDValue.of(true), "flag2" to LDValue.of("test"), "flag3" to LDValue.of(42))

    // Simulate flag change events
    testFlags.forEach { (key, value) -> listener.onFlagChange(FlagChangeEvent(key, value)) }

    assertEquals(3, receivedFlags.size)
    assertTrue(receivedFlags["flag1"]?.booleanValue() == true)
    assertEquals("test", receivedFlags["flag2"]?.stringValue())
    assertEquals(42, receivedFlags["flag3"]?.intValue())
  }

  @Test
  fun `test listener can be invoked multiple times`() {
    var callCount = 0

    val listener = FlagChangeListener { callCount++ }

    listener.onFlagChange(FlagChangeEvent("flag1", LDValue.of(true)))
    listener.onFlagChange(FlagChangeEvent("flag2", LDValue.of(false)))
    listener.onFlagChange(FlagChangeEvent("flag3", LDValue.of("test")))

    assertEquals(3, callCount)
  }

  @Test
  fun `test listener receives null value for deletions`() {
    var receivedKey: String? = null
    var receivedValue: LDValue? = null

    val listener = FlagChangeListener { event ->
      receivedKey = event.key
      receivedValue = event.value
    }

    listener.onFlagChange(FlagChangeEvent("deleted-flag", LDValue.ofNull()))

    assertEquals("deleted-flag", receivedKey)
    assertTrue(receivedValue?.isNull == true)
  }

  @Test
  fun `test multiple listeners can be used`() {
    var listener1Called = false
    var listener2Called = false

    val listener1 = FlagChangeListener { listener1Called = true }
    val listener2 = FlagChangeListener { listener2Called = true }

    val event = FlagChangeEvent("test", LDValue.of(true))

    listener1.onFlagChange(event)
    listener2.onFlagChange(event)

    assertTrue(listener1Called)
    assertTrue(listener2Called)
  }
}

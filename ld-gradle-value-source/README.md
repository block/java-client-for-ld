# LaunchDarkly Gradle ValueSource

Gradle [ValueSource](https://docs.gradle.org/current/javadoc/org/gradle/api/provider/ValueSource.html) implementations that allow you to use LaunchDarkly feature flags during Gradle's configuration phase.

## Usage

Add the dependency to your build:

```kotlin
dependencies {
  implementation("xyz.block.launchdarkly:ld-gradle-value-source:<version>")
}
```

### Configuration

You can configure a default SDK key in `gradle.properties` to avoid passing it to every call:

```properties
launchdarkly.gradle.valuesource.sdkKey=mob-your-mobile-key
```

Individual calls can override this by providing an explicit `sdkKey` parameter.

Then use it in your build logic:

```kotlin
// With explicit SDK key
val isFeatureEnabled = providers.launchDarklyBoolean(
  flagName = "my-feature-flag",
  sdkKey = "mob-your-key",  // or client-side ID
  defaultValue = false  // Optional, defaults to false
)

// Using SDK key from gradle.properties
val anotherFeature = providers.launchDarklyBoolean(
  flagName = "another-feature",
  defaultValue = true
)

if (isFeatureEnabled.get()) {
  // Enable feature ...
}
```

## Available Flag Types

All helper methods use the system username as the context, support an optional `defaultValue`, and can use the SDK key from the Gradle property `launchdarkly.gradle.valuesource.sdkKey`:

- **`launchDarklyBoolean(flagName, sdkKey?, defaultValue?)`** - Boolean flags (default: `false`)
- **`launchDarklyString(flagName, sdkKey?, defaultValue?)`** - String flags (default: `""`)
- **`launchDarklyDouble(flagName, sdkKey?, defaultValue?)`** - Double flags (default: `0.0`)
- **`launchDarklyInt(flagName, sdkKey?, defaultValue?)`** - Integer flags (default: `0`)

## Implementation Details

The ValueSource uses polling mode (not streaming) to fetch flags at configuration time. Each invocation creates a new client with a context based on the system username.

Logging is integrated with Gradle's logging system at the WARN level by default to avoid verbose output during builds.

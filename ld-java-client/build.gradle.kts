plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ktfmt)
  alias(libs.plugins.maven.publish)
  alias(libs.plugins.dependency.analysis)
}

dependencies {
  api(libs.okhttp)
  api(libs.kotlinx.serialization.core)
  api(libs.kotlinx.serialization.json)
  api(libs.launchdarkly.common)
  implementation(libs.okhttp.sse)
  runtimeOnly(libs.gson) { because("it is required by launchdarkly-common at runtime") }

  testImplementation(platform(libs.junit.bom))
  testImplementation(libs.kotlin.test)
  testImplementation(libs.okhttp.mockwebserver)
  testRuntimeOnly(libs.junit.launcher)
  testImplementation(libs.junit.jupiter.api)
  testImplementation(libs.junit.jupiter.params)
}

java {
  toolchain {
    languageVersion.set(JavaLanguageVersion.of(rootProject.libs.versions.javaTarget.get()))
  }
}

kotlin {
  explicitApi()
  compilerOptions { allWarningsAsErrors.set(true) }
}

// Maven publishing configuration
mavenPublishing {
  publishToMavenCentral(automaticRelease = true)
  coordinates(artifactId = "client")

  val hasSigningKey = providers.gradleProperty("signingInMemoryKey").isPresent
  if (hasSigningKey) {
    signAllPublications()
  }

  pom {
    name.set("JVM Client SDK for LaunchDarkly")
    description.set(
      "An unofficial, lightweight JVM client SDK for LaunchDarkly supporting mobile keys and client-side IDs",
    )
    inceptionYear.set("2026")
    url.set("https://github.com/block/java-client-for-ld/")

    licenses {
      license {
        name.set("Apache License 2.0")
        url.set("https://www.apache.org/licenses/LICENSE-2.0")
        distribution.set("repo")
      }
    }

    developers {
      developer {
        id.set("block")
        name.set("Block Open Source")
        email.set("opensource@block.xyz")
      }
    }

    scm {
      url.set("https://github.com/block/java-client-for-ld/")
      connection.set("scm:git:git://github.com/block/java-client-for-ld.git")
      developerConnection.set("scm:git:ssh://git@github.com/block/java-client-for-ld.git")
    }
  }
}

tasks.withType<Test> {
  useJUnitPlatform()

  // Pass LaunchDarkly test configuration from Gradle properties to system properties
  // These can be set in gradle.properties or via -P flags
  providers.gradleProperty("ld.test.clientKey").orNull?.let { clientKey ->
    systemProperty("ld.test.clientKey", clientKey)
  }
  providers.gradleProperty("ld.test.mobileKey").orNull?.let { mobileKey ->
    systemProperty("ld.test.mobileKey", mobileKey)
  }
  providers.gradleProperty("ld.test.flagKey").orNull?.let { flagKey ->
    systemProperty("ld.test.flagKey", flagKey)
  }
}

configure<com.ncorti.ktfmt.gradle.KtfmtExtension> { googleStyle() }

tasks.register("ktfmt") { dependsOn("ktfmtFormat") }

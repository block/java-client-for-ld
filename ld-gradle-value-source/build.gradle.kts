plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ktfmt)
  alias(libs.plugins.maven.publish)
  alias(libs.plugins.dependency.analysis)
}

dependencies {
  implementation(project(":ld-java-client"))
  implementation(libs.launchdarkly.common)

  compileOnly(gradleApi())

  testImplementation(platform(libs.junit.bom))
  testImplementation(gradleTestKit())
  testRuntimeOnly(libs.junit.launcher)
  testRuntimeOnly(libs.kotlin.test.junit5)
  testRuntimeOnly(libs.junit.jupiter.api)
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
  coordinates(artifactId = "gradle-value-source")

  val hasSigningKey = providers.gradleProperty("signingInMemoryKey").isPresent
  if (hasSigningKey) {
    signAllPublications()
  }

  pom {
    name.set("Gradle ValueSource for LaunchDarkly")
    description.set(
      "Gradle ValueSource implementations for using LaunchDarkly feature flags to configure builds",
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

tasks.withType<Test> { useJUnitPlatform() }

configure<com.ncorti.ktfmt.gradle.KtfmtExtension> { googleStyle() }

tasks.register("ktfmt") { dependsOn("ktfmtFormat") }

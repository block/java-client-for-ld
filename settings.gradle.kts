@file:Suppress("UnstableApiUsage")

pluginManagement {
  repositories {
    mavenCentral()
    gradlePluginPortal()
  }

  plugins {
    id("org.jetbrains.kotlin.jvm") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
    id("com.ncorti.ktfmt.gradle") version "0.29.0"
    id("com.vanniktech.maven.publish") version "0.37.0"
    id("com.autonomousapps.dependency-analysis") version "3.21.0"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
  }
}

plugins {
  // Use the Foojay Toolchains plugin to automatically download JDKs
  id("org.gradle.toolchains.foojay-resolver-convention")
}

dependencyResolutionManagement {
  repositories { mavenCentral() }
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}

rootProject.name = "ld-java-client"

include(":ld-gradle-value-source")
include(":ld-java-client")

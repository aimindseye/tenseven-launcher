pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central first: Central answers CI runners with 429 Too Many Requests.
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "MavenCentralMirror" }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central first: Central answers CI runners with 429 Too Many Requests.
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "MavenCentralMirror" }
        mavenCentral()
    }
}

rootProject.name = "tenseven-launcher"

include(":design")
include(":app")

include(":phone")
include(":calendar")
include(":notes")
include(":tasks")
include(":media")
include(":compass")

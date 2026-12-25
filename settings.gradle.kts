// Velune Desktop — standalone Gradle build root.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven { setUrl("https://jitpack.io") }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        // CMP desktop POMs depend on androidx.* artifacts (compose runtime, lifecycle,
        // savedstate, collection, annotation) which are published on Google Maven.
        google()
        mavenCentral()
        maven { setUrl("https://jitpack.io") }
    }
}

rootProject.name = "Velune-Desktop"

include(":innertube")

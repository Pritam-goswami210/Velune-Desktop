// Velune Desktop — Compose Multiplatform desktop application (Windows JVM target).
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.3.10"
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10"
    id("org.jetbrains.compose") version "1.12.0"
}

group = "com.nikhil.desktop"
version = "2.1.0"

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(compose.desktop.currentOs)
    implementation(project(":innertube"))
    implementation(libs.ktor.serialization.json)
    implementation("uk.co.caprica:vlcj:4.8.0")

    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "com.nikhil.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Velune"
            packageVersion = "2.1.0"
            description = "Velune Desktop - a YouTube Music client for Windows"
            vendor = "Velune Desktop"
            copyright = "Copyright (C) 2026 Velune Desktop contributors. GPL-3.0."
            // Modules reported by suggestRuntimeModules, plus java.naming for vlcj/JNA.
            modules(
                "java.instrument",
                "java.management",
                "java.naming",
                "java.net.http",
                "jdk.dynalink",
                "jdk.unsupported",
            )
            windows {
                iconFile.set(project.file("src/main/resources/icons/velune.ico"))
                menuGroup = "Velune"
                shortcut = true
                perUserInstall = true
                dirChooser = true
                upgradeUuid = "6f0d2c9a-3c1e-4a7d-9b1e-2f5a8c4d7e10"
            }
        }
        buildTypes.release.proguard {
            isEnabled.set(false)
        }
    }
}

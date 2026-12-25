package com.nikhil.desktop.storage

import java.nio.file.Path
import java.nio.file.Paths

/**
 * Resolves where Velune Desktop keeps its data.
 * Priority: `velune.data.dir` system property → `VELUNE_DATA_DIR` env → %APPDATA%\Velune
 * on Windows → ~/.velune elsewhere. Overridable so tests never touch real user data.
 */
object VelunePaths {
    fun dataDir(): Path {
        System.getProperty("velune.data.dir")?.takeIf { it.isNotBlank() }?.let { return Paths.get(it) }
        System.getenv("VELUNE_DATA_DIR")?.takeIf { it.isNotBlank() }?.let { return Paths.get(it) }
        val appData = System.getenv("APPDATA")
        if (!appData.isNullOrBlank()) return Paths.get(appData, "Velune")
        return Paths.get(System.getProperty("user.home"), ".velune")
    }

    fun libraryFile(dir: Path = dataDir()): Path = dir.resolve("library.json")
    fun settingsFile(dir: Path = dataDir()): Path = dir.resolve("settings.json")
}

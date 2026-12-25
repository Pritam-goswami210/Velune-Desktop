package com.nikhil.desktop.storage

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Small atomic JSON file store used by the library and settings stores.
 * Writes go to a sibling temp file and are moved into place, so a crash mid-write
 * cannot leave a truncated data file. A corrupt file is never silently discarded:
 * it is renamed to `<name>.corrupt-<timestamp>` and defaults are returned.
 */
class JsonFileStore<T>(
    val file: Path,
    private val serializer: KSerializer<T>,
    private val defaultValue: () -> T,
    private val json: Json = defaultJson,
) {
    @Volatile
    var lastRecoveryNote: String? = null
        private set

    fun load(): T {
        if (!Files.exists(file)) return defaultValue()
        return try {
            val text = Files.readString(file)
            if (text.isBlank()) defaultValue() else json.decodeFromString(serializer, text)
        } catch (e: Exception) {
            val backup = file.resolveSibling("${file.fileName}.corrupt-${System.currentTimeMillis()}")
            runCatching { Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING) }
            lastRecoveryNote = "Could not read ${file.fileName}; corrupt copy kept at ${backup.fileName}"
            defaultValue()
        }
    }

    fun save(value: T) {
        val parent = file.parent
        if (parent != null) Files.createDirectories(parent)
        val temp = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(temp, json.encodeToString(serializer, value))
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        val defaultJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
    }
}

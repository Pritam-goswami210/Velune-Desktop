package com.nikhil.desktop.settings

import com.nikhil.desktop.storage.JsonFileStore
import com.nikhil.desktop.storage.VelunePaths
import com.nikhil.yt.innertube.YouTube
import com.nikhil.yt.innertube.PlaybackAuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.nio.file.Path

/**
 * Persisted desktop preferences. PoToken fields mirror the original Android preference
 * keys (poToken, poTokenGvs, poTokenPlayer, webClientPoTokenEnabled) and are applied to
 * InnerTube's [PlaybackAuthState]. Tokens are never logged.
 */
@Serializable
data class AppSettings(
    val volume: Float = 0.7f,
    val repeatMode: String = "OFF",
    val shuffleEnabled: Boolean = false,
    val poToken: String = "",
    val poTokenGvs: String = "",
    val poTokenPlayer: String = "",
    val webClientPoTokenEnabled: Boolean = false,
    val recentSearches: List<String> = emptyList(),
) {
    val hasAnyPoToken: Boolean
        get() = poToken.isNotBlank() || poTokenGvs.isNotBlank() || poTokenPlayer.isNotBlank()

    /** True when a web client (WEB_REMIX/WEB) can actually be authenticated for playback. */
    val webPlaybackReady: Boolean
        get() = webClientPoTokenEnabled && (poToken.isNotBlank() || poTokenPlayer.isNotBlank())

    fun normalized(): AppSettings = copy(
        volume = volume.coerceIn(0f, 1f),
        poToken = poToken.trim(),
        poTokenGvs = poTokenGvs.trim(),
        poTokenPlayer = poTokenPlayer.trim(),
        recentSearches = normalizeRecentSearches(recentSearches),
    )

    fun toPlaybackAuthState(base: PlaybackAuthState = YouTube.authState): PlaybackAuthState =
        base.copy(
            poToken = poToken.trim().takeIf { it.isNotEmpty() },
            poTokenGvs = poTokenGvs.trim().takeIf { it.isNotEmpty() },
            poTokenPlayer = poTokenPlayer.trim().takeIf { it.isNotEmpty() },
            webClientPoTokenEnabled = webClientPoTokenEnabled,
        )
}

const val MAX_RECENT_SEARCHES = 8

/** Trims, drops blanks, dedupes case-insensitively and caps recent searches. */
fun normalizeRecentSearches(raw: List<String>): List<String> = raw
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .distinctBy { it.lowercase() }
    .take(MAX_RECENT_SEARCHES)

/** Moves a submitted query to the front of the recents list (latest first). */
fun withRecentSearch(current: List<String>, rawQuery: String): List<String> {
    val query = rawQuery.trim()
    if (query.isEmpty()) return normalizeRecentSearches(current)
    return normalizeRecentSearches(
        listOf(query) + current.filterNot { it.trim().equals(query, ignoreCase = true) },
    )
}

class SettingsStore private constructor(
    private val fileStore: JsonFileStore<AppSettings>,
    initial: AppSettings,
) {
    private val lock = Any()
    private val _settings = MutableStateFlow(initial)
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val recoveryNote: String? get() = fileStore.lastRecoveryNote

    fun update(transform: (AppSettings) -> AppSettings): AppSettings = synchronized(lock) {
        val next = transform(_settings.value).normalized()
        if (next != _settings.value) {
            fileStore.save(next)
            _settings.value = next
            applyToYouTube()
        }
        next
    }

    /**
     * Applies token settings to InnerTube's global auth state. Cookie / visitorData /
     * dataSyncId are left untouched (desktop has no login flow).
     */
    fun applyToYouTube() {
        val s = _settings.value
        YouTube.authState = s.toPlaybackAuthState(YouTube.authState)
    }

    fun clearPoTokens(): AppSettings = update {
        it.copy(poToken = "", poTokenGvs = "", poTokenPlayer = "", webClientPoTokenEnabled = false)
    }

    companion object {
        fun open(file: Path = VelunePaths.settingsFile(), apply: Boolean = false): SettingsStore {
            val fileStore = JsonFileStore(file, AppSettings.serializer(), { AppSettings() })
            val store = SettingsStore(fileStore, fileStore.load())
            if (apply) store.applyToYouTube()
            return store
        }
    }
}

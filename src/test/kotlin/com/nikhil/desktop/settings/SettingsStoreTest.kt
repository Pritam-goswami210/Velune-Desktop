package com.nikhil.desktop.settings

import com.nikhil.yt.innertube.PlaybackAuthState
import com.nikhil.yt.innertube.YouTube
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsStoreTest {

    private fun tempFile() = Files.createTempDirectory("velune-settings-test").resolve("settings.json")

    @Test
    fun recentSearchesAreDedupedCappedAndPersisted() {
        var list = emptyList<String>()
        list = withRecentSearch(list, "  Attention  ")
        list = withRecentSearch(list, "Hukum")
        list = withRecentSearch(list, "attention")
        assertEquals(listOf("attention", "Hukum"), list)
        repeat(10) { list = withRecentSearch(list, "query-$it") }
        assertEquals(8, list.size)
        assertEquals("query-9", list.first())
        assertEquals(list, normalizeRecentSearches(list + list))
        assertTrue(normalizeRecentSearches(listOf("  ", "")).isEmpty())

        val file = tempFile()
        val store = SettingsStore.open(file)
        store.update { it.copy(recentSearches = list) }
        assertEquals(list, SettingsStore.open(file).settings.value.recentSearches)
    }

    @Test
    fun defaultsAreSane() {
        val s = AppSettings()
        assertEquals(0.7f, s.volume)
        assertEquals("OFF", s.repeatMode)
        assertFalse(s.shuffleEnabled)
        assertFalse(s.hasAnyPoToken)
        assertFalse(s.webPlaybackReady)
        assertEquals("", s.poToken)
        assertEquals("", s.poTokenGvs)
        assertEquals("", s.poTokenPlayer)
        assertFalse(s.webClientPoTokenEnabled)
    }

    @Test
    fun updatePersistsAndSurvivesReopen() {
        val file = tempFile()
        val store = SettingsStore.open(file)
        store.update { it.copy(volume = 0.35f, repeatMode = "ALL", shuffleEnabled = true) }
        assertEquals(0.35f, store.settings.value.volume)

        val reopened = SettingsStore.open(file)
        assertEquals(0.35f, reopened.settings.value.volume)
        assertEquals("ALL", reopened.settings.value.repeatMode)
        assertTrue(reopened.settings.value.shuffleEnabled)
    }

    @Test
    fun updateWithIdenticalValueDoesNotRewriteOrFail() {
        val store = SettingsStore.open(tempFile())
        val before = store.settings.value
        val after = store.update { it.copy() }
        assertEquals(before, after)
        assertEquals(before, store.settings.value)
    }

    @Test
    fun poTokensPersistAndDriveWebPlaybackReadiness() {
        val file = tempFile()
        val store = SettingsStore.open(file)
        store.update { it.copy(poTokenPlayer = "  player-token  ", webClientPoTokenEnabled = false) }
        assertTrue(store.settings.value.hasAnyPoToken)
        // Web playback needs both the toggle and a token (configured token is trimmed).
        assertFalse(store.settings.value.webPlaybackReady)
        assertEquals("player-token", store.settings.value.poTokenPlayer)

        store.update { it.copy(webClientPoTokenEnabled = true) }
        assertTrue(store.settings.value.webPlaybackReady)

        // Reopen with apply=false: file keeps tokens and settings round-trip.
        val reopened = SettingsStore.open(file)
        assertEquals("player-token", reopened.settings.value.poTokenPlayer)
        assertTrue(reopened.settings.value.webClientPoTokenEnabled)
        assertTrue(reopened.settings.value.webPlaybackReady)

        // GVS-only token with web enabled is not enough for the player token requirement.
        reopened.update { it.copy(poTokenPlayer = "", poTokenGvs = "gvs-token") }
        assertFalse(reopened.settings.value.webPlaybackReady)
        reopened.update { it.copy(poToken = "fallback-token") }
        assertTrue(reopened.settings.value.webPlaybackReady)
    }

    @Test
    fun clearPoTokensRemovesEverything() {
        val store = SettingsStore.open(tempFile())
        store.update {
            it.copy(
                poToken = "a",
                poTokenGvs = "b",
                poTokenPlayer = "c",
                webClientPoTokenEnabled = true,
                volume = 0.2f,
            )
        }
        val cleared = store.clearPoTokens()
        assertEquals("", cleared.poToken)
        assertEquals("", cleared.poTokenGvs)
        assertEquals("", cleared.poTokenPlayer)
        assertFalse(cleared.webClientPoTokenEnabled)
        assertFalse(cleared.hasAnyPoToken)
        assertEquals(0.2f, cleared.volume) // unrelated preferences kept
    }

    @Test
    fun applyToYouTubeCopiesOnlyTokenFieldsAndPreservesLoginContext() {
        val original = YouTube.authState
        try {
            YouTube.authState = PlaybackAuthState(
                cookie = "SAPISID=secret-cookie",
                visitorData = "visitor-1",
                dataSyncId = "sync-1",
                poToken = "old",
            )
            val store = SettingsStore.open(tempFile())
            store.update {
                it.copy(
                    poToken = " new-token ",
                    poTokenGvs = "gvs-token",
                    poTokenPlayer = "player-token",
                    webClientPoTokenEnabled = true,
                )
            }
            val applied = YouTube.authState
            assertEquals("SAPISID=secret-cookie", applied.cookie)
            assertEquals("visitor-1", applied.visitorData)
            assertEquals("sync-1", applied.dataSyncId)
            assertEquals("new-token", applied.poToken)
            assertEquals("gvs-token", applied.poTokenGvs)
            assertEquals("player-token", applied.poTokenPlayer)
            assertTrue(applied.webClientPoTokenEnabled)
            assertEquals("player-token", applied.resolvePlayerPoToken(com.nikhil.yt.innertube.models.YouTubeClient.WEB_REMIX))
            assertEquals("gvs-token", applied.resolveGvsPoToken(com.nikhil.yt.innertube.models.YouTubeClient.WEB_REMIX))
            // Non-web clients never receive the web PoToken.
            assertNull(applied.resolvePlayerPoToken(com.nikhil.yt.innertube.models.YouTubeClient.MOBILE))

            store.clearPoTokens()
            assertNull(YouTube.authState.poTokenPlayer)
            assertNull(YouTube.authState.poTokenGvs)
            assertNull(YouTube.authState.poToken)
            assertFalse(YouTube.authState.webClientPoTokenEnabled)
            assertEquals("SAPISID=secret-cookie", YouTube.authState.cookie)
        } finally {
            YouTube.authState = original
        }
    }

    @Test
    fun openWithApplySetsYouTubeState() {
        val original = YouTube.authState
        try {
            YouTube.authState = PlaybackAuthState()
            val file = tempFile()
            SettingsStore.open(file, apply = false).update {
                it.copy(poTokenPlayer = "tok", webClientPoTokenEnabled = true)
            }
            YouTube.authState = PlaybackAuthState()
            SettingsStore.open(file, apply = true)
            assertEquals("tok", YouTube.authState.poTokenPlayer)
            assertTrue(YouTube.authState.webClientPoTokenEnabled)
        } finally {
            YouTube.authState = original
        }
    }

    @Test
    fun corruptSettingsFileRecoversToDefaultsAndKeepsBackup() {
        val file = tempFile()
        Files.writeString(file, "garbage")
        val store = SettingsStore.open(file)
        assertEquals(AppSettings(), store.settings.value)
        assertTrue(store.recoveryNote != null)
        val backups = Files.list(file.parent).use { stream ->
            stream.filter { it.fileName.toString().startsWith("settings.json.corrupt-") }.toList()
        }
        assertEquals(1, backups.size)
    }
}

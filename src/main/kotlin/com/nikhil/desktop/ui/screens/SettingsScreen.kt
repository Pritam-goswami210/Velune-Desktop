package com.nikhil.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.settings.AppSettings
import com.nikhil.desktop.storage.LibraryData
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/**
 * Settings screen (localhost settingsScreen) with real persisted preferences.
 * PoToken fields mirror the Android app's settings and are saved to settings.json and
 * applied to InnerTube's PlaybackAuthState. Tokens are masked and never logged.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    library: LibraryData,
    dataDir: String,
    onUpdate: (AppSettings) -> Unit,
    onClearTokens: () -> Unit,
    onOpenGitHubHub: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var savedNote by remember { mutableStateOf<String?>(null) }
    var poToken by remember(settings.poToken) { mutableStateOf(settings.poToken) }
    var poTokenPlayer by remember(settings.poTokenPlayer) { mutableStateOf(settings.poTokenPlayer) }
    var poTokenGvs by remember(settings.poTokenGvs) { mutableStateOf(settings.poTokenGvs) }
    var webEnabled by remember(settings.webClientPoTokenEnabled) { mutableStateOf(settings.webClientPoTokenEnabled) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Text(text = "Settings", style = VeluneType.ScreenTitle, color = VelunePalette.OnSurface)

        SettingsSection("About")
        SettingRow("App", "Velune Desktop 1.0.0")
        SettingRow("UI stack", "Compose Multiplatform (JVM) · Material 3 · dark only")
        SettingRow("Playback engine", "LibVLC via vlcj 4.8.0 (using local VLC installation)")
        SettingRow("Music sources", "YouTube Music via InnerTube (:innertube module)")

        SettingRowAction("GitHub Hub", "Repository, releases, updates, and feedback on GitHub") {
            PillButton(
                text = "Open GitHub Hub",
                compact = true,
                onClick = onOpenGitHubHub,
            )
        }

        SettingsSection("Appearance")
        SettingRow("Theme", "Reference dark surfaces (#0C0F0D / #171B18), volt accent #C7F36B")

        SettingsSection("YouTube Music PoTokens")
        Text(
            text = "Optional. Non-web clients are used automatically when no PoToken is configured. " +
                "To use WEB_REMIX, paste PoTokens obtained from the original Android app and enable web-client PoTokens. " +
                "Tokens are stored only in local settings.json and are never logged.",
            style = VeluneType.Caption,
            color = VelunePalette.TextSecondary,
            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        )
        SettingsTokenField("PoToken Player", poTokenPlayer, { poTokenPlayer = it; savedNote = null }, "player token (serviceIntegrityDimensions)")
        SettingsTokenField("PoToken GVS", poTokenGvs, { poTokenGvs = it; savedNote = null }, "stream token appended as pot=")
        SettingsTokenField("PoToken", poToken, { poToken = it; savedNote = null }, "fallback token for player and GVS")
        SettingRowAction("Web client PoToken", "When enabled, serif web clients receive the configured player/GVS token") {
            PillButton(
                text = if (webEnabled) "Enabled" else "Disabled",
                compact = true,
                primary = webEnabled,
                onClick = {
                    webEnabled = !webEnabled
                    savedNote = null
                },
            )
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(
                text = "Save tokens",
                primary = true,
                onClick = {
                    onUpdate(
                        settings.copy(
                            poToken = poToken.trim(),
                            poTokenPlayer = poTokenPlayer.trim(),
                            poTokenGvs = poTokenGvs.trim(),
                            webClientPoTokenEnabled = webEnabled,
                        ),
                    )
                    savedNote = "Saved and applied."
                },
            )
            PillButton(
                text = "Clear tokens",
                enabled = settings.hasAnyPoToken || poToken.isNotBlank() || poTokenPlayer.isNotBlank() || poTokenGvs.isNotBlank(),
                onClick = {
                    poToken = ""
                    poTokenPlayer = ""
                    poTokenGvs = ""
                    webEnabled = false
                    onClearTokens()
                    savedNote = "PoTokens cleared."
                },
            )
            savedNote?.let {
                Text(text = it, style = VeluneType.Small, color = VelunePalette.Success)
            }
        }
        SettingRow("Player token configured", if (settings.poTokenPlayer.isNotBlank() || settings.poToken.isNotBlank()) "Yes" else "No")
        SettingRow("GVS token configured", if (settings.poTokenGvs.isNotBlank() || settings.poToken.isNotBlank()) "Yes" else "No")
        SettingRow("Web client PoTokens", if (settings.webClientPoTokenEnabled) "Enabled" else "Disabled")

        SettingsSection("Data")
        SettingRow("Storage folder", dataDir)
        SettingRow(
            "Library",
            "${library.savedTracks.size} songs · ${library.savedAlbums.size} albums · " +
                "${library.followedArtists.size} artists · ${library.playlists.size} playlists",
        )
        SettingRow("History", "${library.history.size} recorded plays")

        SettingsSection("Policy")
        SettingRow("Origin", "Inspired by the actual Velune project — modified into a desktop version")

        Spacer(Modifier.height(24.dp))
        Text(
            text = "Library data and settings are saved automatically to library.json and settings.json in the storage folder above.",
            style = VeluneType.Micro,
            color = VelunePalette.TextTertiary,
        )
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        text = title,
        style = VeluneType.Heading,
        color = VelunePalette.OnSurface,
        modifier = Modifier.padding(top = 24.dp, bottom = 6.dp),
    )
    HorizontalDivider(color = VelunePalette.Border, thickness = 1.dp)
}

/** Localhost .settings-row: 12px vertical padding, 150dp label column, 1px rule under each row. */
@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = VelunePalette.Border,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = VeluneType.CaptionBold,
            color = VelunePalette.OnSurface,
            modifier = Modifier
                .widthIn(min = 150.dp)
                .padding(end = 20.dp),
        )
        Text(
            text = value,
            style = VeluneType.Caption,
            color = VelunePalette.TextTertiary,
        )
    }
}

@Composable
private fun SettingRowAction(label: String, hint: String, action: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = VelunePalette.Border,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.widthIn(min = 150.dp).padding(end = 20.dp)) {
            Text(text = label, style = VeluneType.CaptionBold, color = VelunePalette.OnSurface)
            Text(text = hint, style = VeluneType.Micro, color = VelunePalette.TextTertiary, modifier = Modifier.padding(top = 2.dp))

        }
        action()
    }
}

@Composable
private fun SettingsTokenField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = VelunePalette.Border,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = VeluneType.CaptionBold,
            color = VelunePalette.OnSurface,
            modifier = Modifier.widthIn(min = 150.dp).padding(end = 20.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.filterNot(Char::isWhitespace)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = VeluneType.Body.copy(color = VelunePalette.OnSurface),
            cursorBrush = SolidColor(VelunePalette.Accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VelunePalette.SurfaceMid, RoundedCornerShape(8.dp))
                        .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    if (value.isEmpty()) {
                        Text(text = hint, style = VeluneType.Small, color = VelunePalette.TextTertiary)
                    }
                    inner()
                }
            },
        )
    }
}

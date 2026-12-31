package com.nikhil.desktop.github

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.nikhil.desktop.BuildInfo
import com.nikhil.desktop.ui.components.CloseIcon
import com.nikhil.desktop.ui.components.IconButton
import com.nikhil.desktop.ui.components.PillButton
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneRadius
import com.nikhil.desktop.ui.theme.VeluneSizing
import com.nikhil.desktop.ui.theme.VeluneSpacing
import com.nikhil.desktop.ui.theme.VeluneType

private const val MAX_FIELD_CHARS = 4_000

enum class IssueFormMode { Bug, Feature }

/**
 * Local form that builds a prefilled GitHub issue URL. Nothing is sent from the app:
 * the user reviews and submits the issue in their own browser.
 */
@Composable
fun IssueFormOverlay(
    mode: IssueFormMode,
    issueService: GitHubIssueService,
    onClose: () -> Unit,
    onError: (String) -> Unit,
) {
    var title by remember(mode) { mutableStateOf("") }
    var description by remember(mode) { mutableStateOf("") }
    var steps by remember(mode) { mutableStateOf("") }
    var expected by remember(mode) { mutableStateOf("") }
    var actual by remember(mode) { mutableStateOf("") }
    var whyUseful by remember(mode) { mutableStateOf("") }
    var version by remember(mode) { mutableStateOf(BuildInfo.version) }
    var osInfo by remember(mode) {
        mutableStateOf(
            "${System.getProperty("os.name") ?: "Windows"} ${System.getProperty("os.version") ?: ""} (${System.getProperty("os.arch") ?: ""})".trim()
        )
    }
    var formError by remember(mode) { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VelunePalette.Scrim),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .background(VelunePalette.SurfaceMid, RoundedCornerShape(VeluneRadius.panelLarge))
                .border(VeluneSizing.border, VelunePalette.BorderSoft, RoundedCornerShape(VeluneRadius.panelLarge))
                .padding(VeluneSpacing.xxl)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (mode == IssueFormMode.Bug) "Report a Bug" else "Request a Feature",
                    style = VeluneType.Heading,
                    color = VelunePalette.OnSurface,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    icon = { CloseIcon(it, 20.dp) },
                    label = "Close",
                    onClick = onClose,
                    size = 32.dp,
                )
            }
            Text(
                text = "This opens a prefilled GitHub issue in your browser for you to review and submit. No files, logs or tokens are attached.",
                style = VeluneType.Caption,
                color = VelunePalette.TextSecondary,
                modifier = Modifier.padding(top = VeluneSpacing.xs, bottom = VeluneSpacing.md),
            )

            FormField("Title *", title, { title = it.take(MAX_FIELD_CHARS) }, "Short summary")
            FormField("Description *", description, { description = it.take(MAX_FIELD_CHARS) }, "What happened or what you want", singleLine = false)
            if (mode == IssueFormMode.Bug) {
                FormField("Steps to reproduce", steps, { steps = it.take(MAX_FIELD_CHARS) }, "1. Open...\n2. Click...", singleLine = false)
                FormField("Expected behaviour", expected, { expected = it.take(MAX_FIELD_CHARS) }, "What should have happened", singleLine = false)
                FormField("Actual behaviour", actual, { actual = it.take(MAX_FIELD_CHARS) }, "What happened instead", singleLine = false)
                FormField("Velunu version", version, { version = it.take(80) }, BuildInfo.version)
                FormField("Operating system", osInfo, { osInfo = it.take(120) }, "Windows 11")
            } else {
                FormField("Why would this be useful?", whyUseful, { whyUseful = it.take(MAX_FIELD_CHARS) }, "The problem it solves", singleLine = false)
                FormField("Expected behaviour", expected, { expected = it.take(MAX_FIELD_CHARS) }, "How it should work", singleLine = false)
            }

            formError?.let {
                Text(
                    text = it,
                    style = VeluneType.Small,
                    color = VelunePalette.Negative,
                    modifier = Modifier.padding(top = VeluneSpacing.sm),
                )
            }
            Spacer(modifier = Modifier.height(VeluneSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VeluneSpacing.sm),
            ) {
                PillButton(
                    text = "Open GitHub Issue",
                    primary = true,
                    compact = true,
                    onClick = {
                        if (title.isBlank() || description.isBlank()) {
                            formError = "Title and description are required."
                        } else {
                            val url = if (mode == IssueFormMode.Bug) {
                                issueService.bugReportUrl(
                                    title = title,
                                    description = description,
                                    stepsToReproduce = steps,
                                    expectedBehaviour = expected,
                                    actualBehaviour = actual,
                                    velunuVersion = version.ifBlank { BuildInfo.version },
                                    osInfo = osInfo.ifBlank { "Unknown" },
                                )
                            } else {
                                issueService.featureRequestUrl(
                                    title = title,
                                    description = description,
                                    whyUseful = whyUseful,
                                    expectedBehaviour = expected,
                                )
                            }
                            val error = openUrlInBrowser(url)
                            if (error == null) {
                                onClose()
                            } else {
                                formError = error
                                onError(error)
                            }
                        }
                    },
                )
                PillButton(text = "Cancel", compact = true, onClick = onClose)
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    singleLine: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = VeluneSpacing.sm)) {
        Text(
            text = label,
            style = VeluneType.CaptionBold,
            color = VelunePalette.OnSurface,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 6,
            textStyle = VeluneType.Body.copy(color = VelunePalette.OnSurface),
            cursorBrush = SolidColor(VelunePalette.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .background(VelunePalette.SurfaceElev, RoundedCornerShape(8.dp))
                .border(1.dp, VelunePalette.BorderSoft, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (value.isEmpty()) {
                        Text(text = hint, style = VeluneType.Small, color = VelunePalette.TextTertiary)
                    }
                    inner()
                }
            },
        )
    }
}

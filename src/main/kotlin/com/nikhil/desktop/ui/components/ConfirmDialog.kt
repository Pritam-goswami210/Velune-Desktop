package com.nikhil.desktop.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.nikhil.desktop.ui.theme.VelunePalette
import com.nikhil.desktop.ui.theme.VeluneType

/** Small destructive-action confirmation used before deleting a playlist. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = VeluneType.Heading, color = VelunePalette.OnSurface) },
        text = { Text(text = message, style = VeluneType.Body, color = VelunePalette.TextSecondary) },
        confirmButton = {
            PillButton(text = confirmLabel, primary = true, compact = true, onClick = onConfirm)
        },
        dismissButton = {
            PillButton(text = dismissLabel, compact = true, onClick = onDismiss)
        },
    )
}

package com.nikhil.desktop.ui.actions

import com.nikhil.desktop.model.DesktopTrack
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/**
 * Copies the track's public YouTube Music link to the system clipboard.
 * The clipboard write is injectable so the success/failure path is testable without AWT.
 * Returns the copied URL on success.
 */
fun copyTrackLink(
    track: DesktopTrack,
    copy: (String) -> Unit = ::copyTextToClipboard,
): Result<String> {
    val url = trackShareText(track)
    return runCatching {
        copy(url)
        url
    }
}

private fun copyTextToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}

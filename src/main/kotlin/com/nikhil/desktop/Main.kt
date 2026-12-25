package com.nikhil.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nikhil.desktop.ui.VeluneDesktopApp
import java.awt.Dimension
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import javax.swing.SwingUtilities
import javax.swing.SwingUtilities.isEventDispatchThread as onEdt

/**
 * Entry point. Window behaviour (design plan §3.3):
 *  - initial 1200x800, minimum 900x620 (plan §5.1 resizing rules apply inside the app)
 *  - Ctrl+K focuses the search pill (plan §5.2 keyboard section)
 *  - Tab traversal is handled natively by Compose for Desktop
 */
fun main() {
    // Renderer selection — calibrated on the target machine (Intel HD 4600, 2026-10-24):
    // the hardware path FAILED with "Failed to choose DirectX12 adapter." followed by
    // "Failed to create Skia OpenGL context! / Can't wrap nullptr" (captured verbatim
    // in the M1 launch log). SOFTWARE rasterization renders reliably on that adapter
    // and every other Windows machine; revisit hardware-accelerated rendering in M2.
    System.setProperty("skiko.renderMode", "software")

    application {
        val windowState = rememberWindowState(width = 1200.dp, height = 800.dp)
        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "Velune",
        ) {
            window.minimumSize = Dimension(900, 620)

            // Global Ctrl+K → focus search field. Compose Desktop runs its main dispatcher on the
            // AWT event thread, so requesting focus from this KeyAdapter is on the correct thread.
            val searchFocus = remember { FocusRequester() }
            window.addKeyListener(object : KeyAdapter() {
                override fun keyPressed(e: KeyEvent) {
                    if (e.isControlDown && e.keyCode == KeyEvent.VK_K) {
                        if (onEdt()) searchFocus.requestFocus() else SwingUtilities.invokeLater { searchFocus.requestFocus() }
                    }
                }
            })

            VeluneDesktopApp(searchFocus)
        }
    }
}

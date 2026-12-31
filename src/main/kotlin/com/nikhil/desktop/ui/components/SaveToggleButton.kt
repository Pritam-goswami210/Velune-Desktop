package com.nikhil.desktop.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Icon-only saved toggle shared by Home-adjacent track lists, Search, Explore, Now Playing
 * and Library. The bookmark glyph replaces the old Save/Saved word: outline when unsaved,
 * filled Volt when saved, with a tooltip and accessible label.
 */
@Composable
fun SaveToggleButton(
    isSaved: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 16.dp,
) {
    IconButton(
        icon = { tint -> SaveIcon(tint, iconSize, filled = isSaved) },
        label = if (isSaved) "Remove from saved" else "Save to library",
        onClick = onToggle,
        modifier = modifier,
        size = size,
        active = isSaved,
    )
}

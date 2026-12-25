package com.nikhil.desktop.ui.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Sidebar modes per plan §5.1: full ≥ 896dp, icon rail ≥ 640dp, hidden below.
 * The now-playing bar is never hidden at any size (reference §8 collapsing strategy verbatim).
 */
enum class SidebarMode { Full, Rail, Hidden }

fun sidebarModeFor(windowWidth: Dp): SidebarMode = when {
    windowWidth >= 896.dp -> SidebarMode.Full
    windowWidth >= 640.dp -> SidebarMode.Rail
    else -> SidebarMode.Hidden
}

/**
 * Content grid columns per plan §5.1 (reference gives 5→3→2→1; the 4-column step between
 * 1024–1279dp is the flagged desktop addition to avoid uneven grid gaps).
 */
fun columnsFor(windowWidth: Dp): Int = when {
    windowWidth >= 1280.dp -> 5
    windowWidth >= 1024.dp -> 4
    windowWidth >= 896.dp -> 3
    windowWidth >= 640.dp -> 2
    else -> 1
}

/**
 * Simple width-driven grid used by home shelves and search result cards.
 * Equal-weight cells per row; rows fill the available width.
 */
@Composable
fun ResponsiveGrid(
    columns: Int,
    itemCount: Int,
    modifier: Modifier = Modifier,
    itemContent: @Composable (index: Int) -> Unit,
) {
    if (columns <= 0 || itemCount <= 0) return
    val rows = ceil(itemCount / columns.toFloat()).toInt()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        repeat(rows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                repeat(columns) { col ->
                    val item = row * columns + col
                    Box(modifier = Modifier.weight(1f)) {
                        if (item < itemCount) itemContent(item)
                    }
                }
            }
        }
    }
}

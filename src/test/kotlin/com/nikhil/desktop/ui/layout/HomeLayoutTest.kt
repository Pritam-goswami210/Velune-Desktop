package com.nikhil.desktop.ui.layout

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeLayoutTest {

    @Test
    fun gridColumnsMatchHomeContentWidthsAtTargetWindowSizes() {
        // 1920px window minus 260dp sidebar minus 48dp Home padding = 1612dp
        assertEquals(7, homeGridColumns(1612.dp))
        // 1200px window minus 260dp sidebar minus 48dp padding = 892dp
        assertEquals(4, homeGridColumns(892.dp))
        // 900px window minus 260dp sidebar minus 48dp padding = 592dp
        assertEquals(3, homeGridColumns(592.dp))
    }

    @Test
    fun gridColumnsStayMonotonicAndBounded() {
        var previous = 0
        for (width in 0..2000 step 10) {
            val columns = homeGridColumns(width.dp)
            assertTrue(columns in 1..7, "columns out of range at ${width}dp: $columns")
            assertTrue(columns >= previous, "columns must not shrink as width grows")
            previous = columns
        }
    }

    @Test
    fun greetingCoversDayParts() {
        assertEquals("Good morning.", homeGreeting(5))
        assertEquals("Good morning.", homeGreeting(11))
        assertEquals("Good afternoon.", homeGreeting(12))
        assertEquals("Good afternoon.", homeGreeting(16))
        assertEquals("Good evening.", homeGreeting(17))
        assertEquals("Good evening.", homeGreeting(2))
    }
}

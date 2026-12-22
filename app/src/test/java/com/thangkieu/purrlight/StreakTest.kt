package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.Streak
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    @Test fun countsDaysInARow() {
        assertEquals(3, Streak.count(listOf(8L, 9L, 10L), 10))
        // Today isn't finished yet: yesterday's streak still stands.
        assertEquals(2, Streak.count(listOf(8L, 9L), 10))
        assertEquals(0, Streak.count(listOf(5L, 6L), 10))
        assertEquals(1, Streak.count(listOf(4L, 10L), 10))
    }

    @Test fun week() {
        assertEquals(listOf(false, false, false, false, true, true, true), Streak.week(listOf(8L, 9L, 10L), 10))
    }
}

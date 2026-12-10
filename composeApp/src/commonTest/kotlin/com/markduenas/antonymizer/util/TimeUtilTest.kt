package com.markduenas.antonymizer.util

import kotlin.test.Test
import kotlin.test.assertTrue

class TimeUtilTest {

    @Test
    fun currentTimeIsEpochMilliseconds() {
        // 2024-01-01T00:00:00Z in ms; a value in seconds or nanoseconds would fail one bound.
        val jan2024 = 1_704_067_200_000L
        val year2200 = 7_258_118_400_000L
        val now = currentTimeMillis()
        assertTrue(now in jan2024..year2200, "currentTimeMillis() = $now")
    }

    @Test
    fun currentTimeDoesNotGoBackwards() {
        val first = currentTimeMillis()
        val second = currentTimeMillis()
        assertTrue(second >= first)
    }
}

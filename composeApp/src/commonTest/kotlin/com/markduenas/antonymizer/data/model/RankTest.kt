package com.markduenas.antonymizer.data.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RankTest {

    @Test
    fun rankChangesExactlyAtEachThreshold() {
        val thresholds = listOf(
            0 to Rank.BRONZE,
            1_000 to Rank.SILVER,
            3_000 to Rank.GOLD,
            6_000 to Rank.PLATINUM,
            10_000 to Rank.DIAMOND,
            15_000 to Rank.MASTER,
            25_000 to Rank.GRANDMASTER
        )
        thresholds.forEach { (points, rank) ->
            assertEquals(rank, Rank.fromPoints(points), "at $points points")
        }
        // One point below each threshold is still the previous rank
        thresholds.zipWithNext().forEach { (lower, upper) ->
            assertEquals(lower.second, Rank.fromPoints(upper.first - 1), "at ${upper.first - 1} points")
        }
    }

    @Test
    fun negativePointsFallBackToBronze() {
        assertEquals(Rank.BRONZE, Rank.fromPoints(-50))
    }

    @Test
    fun veryHighPointsStayGrandmaster() {
        assertEquals(Rank.GRANDMASTER, Rank.fromPoints(Int.MAX_VALUE))
    }

    @Test
    fun pointsToNextRankCountsUpToTheNextThreshold() {
        assertEquals(1_000, Rank.pointsToNextRank(0))
        assertEquals(1, Rank.pointsToNextRank(999))
        assertEquals(2_000, Rank.pointsToNextRank(1_000))
        assertEquals(1, Rank.pointsToNextRank(24_999))
    }

    @Test
    fun grandmasterHasNoNextRank() {
        assertNull(Rank.pointsToNextRank(25_000))
        assertNull(Rank.pointsToNextRank(90_000))
    }

    @Test
    fun ranksAreOrderedByThresholdAndTier() {
        Rank.entries.zipWithNext().forEach { (lower, higher) ->
            assertTrue(lower.minPoints < higher.minPoints, "$lower vs $higher")
            assertEquals(lower.tier + 1, higher.tier)
        }
    }
}

package com.markduenas.antonymizer.data.model

import com.markduenas.antonymizer.util.currentTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LeaderboardEntryTest {

    @Test
    fun createFillsRankRoundsAndTimestamp() {
        val before = currentTimeMillis()

        val entry = LeaderboardEntry.create(
            playerName = "Ada",
            score = 3_200,
            difficulty = BotDifficulty.HARD,
            roundsWon = 4
        )

        val after = currentTimeMillis()
        assertEquals("Ada", entry.playerName)
        assertEquals(3_200, entry.score)
        assertEquals(Rank.GOLD, entry.rank)
        assertEquals(BotDifficulty.HARD, entry.difficulty)
        assertEquals(4, entry.roundsWon)
        assertEquals(5, entry.totalRounds)
        assertTrue(entry.timestamp in before..after, "timestamp ${entry.timestamp} not in $before..$after")
    }

    @Test
    fun createUsesTimestampAndSuffixForTheId() {
        val entry = LeaderboardEntry.create("Ada", 0, BotDifficulty.EASY, roundsWon = 0, totalRounds = 3)

        val parts = entry.id.split("_")
        assertEquals(2, parts.size, "id was ${entry.id}")
        // The id and the timestamp are read from the clock separately, so allow a small gap.
        assertTrue(entry.timestamp - parts[0].toLong() in 0L..1_000L, "id ${entry.id} vs timestamp ${entry.timestamp}")
        assertTrue(parts[1].toInt() in 0..9_999)
        assertEquals(3, entry.totalRounds)
        assertEquals(Rank.BRONZE, entry.rank)
    }
}

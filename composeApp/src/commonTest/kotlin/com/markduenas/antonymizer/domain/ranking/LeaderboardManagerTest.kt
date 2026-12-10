package com.markduenas.antonymizer.domain.ranking

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.fakes.FakeScoreRepository
import com.markduenas.antonymizer.fakes.leaderboardEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LeaderboardManagerTest {

    // Stored best score first, as ScoreRepositoryImpl keeps it.
    private val entries = listOf(
        leaderboardEntry("a", playerName = "Ada", score = 9_000, timestamp = 100L, difficulty = BotDifficulty.EXPERT),
        leaderboardEntry("b", playerName = "Bo", score = 7_500, timestamp = 400L, difficulty = BotDifficulty.EASY),
        leaderboardEntry("c", playerName = "Ada", score = 6_000, timestamp = 300L, difficulty = BotDifficulty.EASY),
        leaderboardEntry("d", playerName = "Cy", score = 2_000, timestamp = 200L, difficulty = BotDifficulty.MEDIUM)
    )
    private val repository = FakeScoreRepository(initialLeaderboard = entries)
    private val manager = LeaderboardManager(repository)

    @Test
    fun leaderboardIsPassedThroughUnchanged() = runTest {
        assertEquals(entries, manager.getLeaderboard().first())
    }

    @Test
    fun filterByDifficultyKeepsOrder() = runTest {
        assertEquals(listOf("b", "c"), manager.getLeaderboardByDifficulty(BotDifficulty.EASY).first().map { it.id })
        assertTrue(manager.getLeaderboardByDifficulty(BotDifficulty.HARD).first().isEmpty())
    }

    @Test
    fun topScoresTakesTheFirstEntries() = runTest {
        assertEquals(listOf("a", "b"), manager.getTopScores(limit = 2).first().map { it.id })
        assertEquals(4, manager.getTopScores().first().size)
        assertTrue(manager.getTopScores(limit = 0).first().isEmpty())
    }

    @Test
    fun playerPositionIsOneBasedBestEntry() = runTest {
        assertEquals(1, manager.getPlayerPosition("Ada").first())
        assertEquals(4, manager.getPlayerPosition("Cy").first())
    }

    @Test
    fun unknownPlayerHasNoPosition() = runTest {
        assertNull(manager.getPlayerPosition("Nobody").first())
    }

    @Test
    fun recentGamesAreNewestFirst() = runTest {
        assertEquals(listOf("b", "c", "d", "a"), manager.getRecentGames().first().map { it.id })
        assertEquals(listOf("b"), manager.getRecentGames(limit = 1).first().map { it.id })
    }

    @Test
    fun leaderboardUpdatesFlowThrough() = runTest {
        repository.leaderboard.value = entries.take(1)

        assertEquals(listOf("a"), manager.getTopScores().first().map { it.id })
    }

    @Test
    fun clearEmptiesTheLeaderboard() = runTest {
        manager.clearLeaderboard()

        assertEquals(1, repository.clearCalls)
        assertTrue(manager.getLeaderboard().first().isEmpty())
    }
}

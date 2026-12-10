package com.markduenas.antonymizer.data.repository

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.data.model.PlayerStats
import com.markduenas.antonymizer.data.source.SettingsStorage
import com.markduenas.antonymizer.fakes.InMemoryPreferencesDataStore
import com.markduenas.antonymizer.fakes.leaderboardEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScoreRepositoryImplTest {

    private val storage = SettingsStorage(InMemoryPreferencesDataStore())
    private val repository = ScoreRepositoryImpl(storage)

    @Test
    fun noSavedStatsGivesDefaults() = runTest {
        assertEquals(PlayerStats(), repository.getPlayerStats().first())
    }

    @Test
    fun statsSurviveASaveAndLoad() = runTest {
        val stats = PlayerStats(
            totalPoints = 4_200,
            totalGamesPlayed = 7,
            totalWins = 4,
            totalLosses = 3,
            currentWinStreak = 2,
            longestWinStreak = 3,
            totalCorrectAnswers = 55,
            totalAnswers = 70,
            fastestAnswer = 640L,
            longestStreak = 11
        )

        repository.updatePlayerStats(stats)

        assertEquals(stats, repository.getPlayerStats().first())
    }

    @Test
    fun defaultFastestAnswerSurvivesASaveAndLoad() = runTest {
        repository.updatePlayerStats(PlayerStats(totalGamesPlayed = 1))

        assertEquals(Long.MAX_VALUE, repository.getPlayerStats().first().fastestAnswer)
    }

    @Test
    fun corruptStatsFallBackToDefaults() = runTest {
        storage.setPlayerStats("not json")

        assertEquals(PlayerStats(), repository.getPlayerStats().first())
    }

    @Test
    fun unknownStatsFieldsAreIgnored() = runTest {
        storage.setPlayerStats("""{"totalPoints":1500,"someFutureField":true}""")

        assertEquals(1_500, repository.getPlayerStats().first().totalPoints)
    }

    @Test
    fun noSavedLeaderboardIsEmpty() = runTest {
        assertTrue(repository.getLeaderboard().first().isEmpty())
    }

    @Test
    fun corruptLeaderboardFallsBackToEmpty() = runTest {
        storage.setLeaderboard("{broken")

        assertTrue(repository.getLeaderboard().first().isEmpty())
    }

    @Test
    fun entriesAreKeptHighestScoreFirst() = runTest {
        repository.addLeaderboardEntry(leaderboardEntry("a", score = 2_000))
        repository.addLeaderboardEntry(leaderboardEntry("b", score = 9_000, difficulty = BotDifficulty.EXPERT))
        repository.addLeaderboardEntry(leaderboardEntry("c", score = 5_000))

        val leaderboard = repository.getLeaderboard().first()
        assertEquals(listOf("b", "c", "a"), leaderboard.map { it.id })
        assertEquals(BotDifficulty.EXPERT, leaderboard.first().difficulty)
    }

    @Test
    fun leaderboardKeepsOnlyTheTopHundred() = runTest {
        repeat(101) { index ->
            repository.addLeaderboardEntry(leaderboardEntry("e$index", score = (index + 1) * 10))
        }

        val leaderboard = repository.getLeaderboard().first()
        assertEquals(100, leaderboard.size)
        assertEquals(1_010, leaderboard.first().score)
        // The lowest score (10, entry e0) is the one dropped
        assertEquals(20, leaderboard.last().score)
        assertTrue(leaderboard.none { it.id == "e0" })
    }

    @Test
    fun clearEmptiesTheLeaderboard() = runTest {
        repository.addLeaderboardEntry(leaderboardEntry("a"))

        repository.clearLeaderboard()

        assertTrue(repository.getLeaderboard().first().isEmpty())
    }
}

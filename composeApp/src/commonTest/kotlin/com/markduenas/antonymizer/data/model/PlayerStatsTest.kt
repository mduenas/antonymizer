package com.markduenas.antonymizer.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerStatsTest {

    @Test
    fun newPlayerStartsBronzeWithZeroRates() {
        val stats = PlayerStats()
        assertEquals(Rank.BRONZE, stats.rank)
        assertEquals(0f, stats.winRate)
        assertEquals(0f, stats.accuracy)
    }

    @Test
    fun winRateAndAccuracyAreRatios() {
        val stats = PlayerStats(totalGamesPlayed = 4, totalWins = 3, totalCorrectAnswers = 45, totalAnswers = 60)
        assertEquals(0.75f, stats.winRate, absoluteTolerance = 0.0001f)
        assertEquals(0.75f, stats.accuracy, absoluteTolerance = 0.0001f)
    }

    @Test
    fun rankFollowsTotalPoints() {
        assertEquals(Rank.GOLD, PlayerStats(totalPoints = 3_500).rank)
    }

    @Test
    fun firstWinUpdatesEveryCounter() {
        val updated = PlayerStats().withGameResult(
            won = true,
            pointsEarned = 1_200,
            correctAnswers = 30,
            totalRoundAnswers = 50,
            fastestAnswerMs = 800L,
            longestStreakInGame = 7
        )

        assertEquals(
            PlayerStats(
                totalPoints = 1_200,
                totalGamesPlayed = 1,
                totalWins = 1,
                totalLosses = 0,
                currentWinStreak = 1,
                longestWinStreak = 1,
                totalCorrectAnswers = 30,
                totalAnswers = 50,
                fastestAnswer = 800L,
                longestStreak = 7
            ),
            updated
        )
        assertEquals(Rank.SILVER, updated.rank)
    }

    @Test
    fun lossResetsCurrentWinStreakButKeepsTheRecord() {
        val before = PlayerStats(totalGamesPlayed = 4, totalWins = 4, currentWinStreak = 3, longestWinStreak = 4)

        val after = before.withGameResult(false, 300, 5, 50, 2_000L, 2)

        assertEquals(0, after.currentWinStreak)
        assertEquals(4, after.longestWinStreak)
        assertEquals(1, after.totalLosses)
        assertEquals(4, after.totalWins)
        assertEquals(5, after.totalGamesPlayed)
    }

    @Test
    fun winThatExtendsTheStreakRaisesTheRecord() {
        val before = PlayerStats(currentWinStreak = 4, longestWinStreak = 4)

        val after = before.withGameResult(true, 0, 0, 50, 1_000L, 0)

        assertEquals(5, after.currentWinStreak)
        assertEquals(5, after.longestWinStreak)
    }

    @Test
    fun fastestAnswerOnlyImproves() {
        val before = PlayerStats(fastestAnswer = 600L)

        assertEquals(600L, before.withGameResult(true, 0, 0, 0, 900L, 0).fastestAnswer)
        assertEquals(400L, before.withGameResult(true, 0, 0, 0, 400L, 0).fastestAnswer)
    }

    @Test
    fun longestAnswerStreakKeepsTheBestGame() {
        val before = PlayerStats(longestStreak = 12)

        assertEquals(12, before.withGameResult(true, 0, 0, 0, 1_000L, 8).longestStreak)
        assertEquals(15, before.withGameResult(true, 0, 0, 0, 1_000L, 15).longestStreak)
    }

    @Test
    fun pointsAndAnswersAccumulateAcrossGames() {
        val after = PlayerStats(totalPoints = 900, totalCorrectAnswers = 20, totalAnswers = 50)
            .withGameResult(false, 250, 10, 50, 3_000L, 3)

        assertEquals(1_150, after.totalPoints)
        assertEquals(30, after.totalCorrectAnswers)
        assertEquals(100, after.totalAnswers)
        assertEquals(Rank.SILVER, after.rank)
    }
}

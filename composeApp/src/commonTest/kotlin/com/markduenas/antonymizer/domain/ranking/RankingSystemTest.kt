package com.markduenas.antonymizer.domain.ranking

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.data.model.PlayerStats
import com.markduenas.antonymizer.data.model.Rank
import com.markduenas.antonymizer.domain.game.MatchResult
import com.markduenas.antonymizer.domain.game.RoundResult
import com.markduenas.antonymizer.domain.game.Winner
import com.markduenas.antonymizer.fakes.FakeScoreRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RankingSystemTest {

    private val repository = FakeScoreRepository()
    private val rankingSystem = RankingSystem(repository)

    private fun matchResult(
        winner: Winner,
        playerTotalScore: Int,
        playerCorrectPerRound: List<Int> = listOf(8, 7, 9, 6, 10),
        playerRoundsWon: Int = if (winner == Winner.PLAYER) 3 else 1,
        fastestAnswer: Long = 650L,
        longestStreak: Int = 9
    ) = MatchResult(
        playerTotalScore = playerTotalScore,
        botTotalScore = 4_000,
        playerRoundsWon = playerRoundsWon,
        botRoundsWon = 5 - playerRoundsWon,
        winner = winner,
        roundResults = playerCorrectPerRound.mapIndexed { index, correct ->
            RoundResult(index + 1, playerScore = 0, botScore = 0, playerCorrect = correct, botCorrect = 5, winner = winner)
        },
        longestStreak = longestStreak,
        fastestAnswer = fastestAnswer,
        accuracy = playerCorrectPerRound.sum() / (playerCorrectPerRound.size * 10f)
    )

    @Test
    fun winIsAddedToLifetimeStats() = runTest {
        rankingSystem.recordMatchResult(matchResult(Winner.PLAYER, playerTotalScore = 5_200), BotDifficulty.HARD, "Ada")

        val stats = repository.stats.value
        assertEquals(5_200, stats.totalPoints)
        assertEquals(1, stats.totalGamesPlayed)
        assertEquals(1, stats.totalWins)
        assertEquals(0, stats.totalLosses)
        assertEquals(1, stats.currentWinStreak)
        // 8 + 7 + 9 + 6 + 10 correct out of 5 rounds x 10 questions
        assertEquals(40, stats.totalCorrectAnswers)
        assertEquals(50, stats.totalAnswers)
        assertEquals(650L, stats.fastestAnswer)
        assertEquals(9, stats.longestStreak)
        assertEquals(Rank.GOLD, stats.rank)
    }

    @Test
    fun winIsAddedToTheLeaderboard() = runTest {
        rankingSystem.recordMatchResult(
            matchResult(Winner.PLAYER, playerTotalScore = 5_200, playerRoundsWon = 4),
            BotDifficulty.HARD,
            "Ada"
        )

        val entry = repository.leaderboard.value.single()
        assertEquals("Ada", entry.playerName)
        assertEquals(5_200, entry.score)
        assertEquals(BotDifficulty.HARD, entry.difficulty)
        assertEquals(4, entry.roundsWon)
        assertEquals(5, entry.totalRounds)
        assertEquals(Rank.GOLD, entry.rank)
    }

    @Test
    fun lossBuildsOnExistingStats() = runTest {
        repository.stats.value = PlayerStats(
            totalPoints = 900,
            totalGamesPlayed = 3,
            totalWins = 3,
            currentWinStreak = 3,
            longestWinStreak = 3,
            fastestAnswer = 500L
        )

        rankingSystem.recordMatchResult(matchResult(Winner.BOT, playerTotalScore = 300), BotDifficulty.EASY, "Ada")

        val stats = repository.stats.value
        assertEquals(1_200, stats.totalPoints)
        assertEquals(4, stats.totalGamesPlayed)
        assertEquals(1, stats.totalLosses)
        assertEquals(0, stats.currentWinStreak)
        assertEquals(3, stats.longestWinStreak)
        assertEquals(500L, stats.fastestAnswer)
        assertEquals(Rank.SILVER, stats.rank)
    }

    @Test
    fun lossWithPointsStillReachesTheLeaderboard() = runTest {
        rankingSystem.recordMatchResult(matchResult(Winner.BOT, playerTotalScore = 300), BotDifficulty.EASY, "Ada")

        assertEquals(300, repository.leaderboard.value.single().score)
    }

    @Test
    fun scorelessLossIsNotAddedToTheLeaderboard() = runTest {
        rankingSystem.recordMatchResult(
            matchResult(Winner.BOT, playerTotalScore = 0, playerCorrectPerRound = List(5) { 0 }),
            BotDifficulty.EXPERT,
            "Ada"
        )

        assertTrue(repository.leaderboard.value.isEmpty())
        assertEquals(1, repository.stats.value.totalGamesPlayed)
    }

    @Test
    fun playerStatsFlowComesFromTheRepository() = runTest {
        repository.stats.value = PlayerStats(totalPoints = 42)

        assertEquals(42, rankingSystem.getPlayerStats().first().totalPoints)
    }

    @Test
    fun progressIsHalfwayThroughBronze() {
        val progress = rankingSystem.calculateRankProgress(PlayerStats(totalPoints = 500))

        // (500 - 0) / (1000 - 0) = 0.5
        assertEquals(Rank.BRONZE, progress.currentRank)
        assertEquals(Rank.SILVER, progress.nextRank)
        assertEquals(0.5f, progress.progressPercent, absoluteTolerance = 0.0001f)
        assertEquals(500, progress.pointsToNextRank)
    }

    @Test
    fun progressStartsAtZeroOnReachingANewRank() {
        val progress = rankingSystem.calculateRankProgress(PlayerStats(totalPoints = 1_000))

        assertEquals(Rank.SILVER, progress.currentRank)
        assertEquals(Rank.GOLD, progress.nextRank)
        assertEquals(0f, progress.progressPercent, absoluteTolerance = 0.0001f)
        assertEquals(2_000, progress.pointsToNextRank)
    }

    @Test
    fun progressIsMeasuredWithinTheCurrentRankBand() {
        // Gold band is 3000..6000: (4500 - 3000) / 3000 = 0.5
        val gold = rankingSystem.calculateRankProgress(PlayerStats(totalPoints = 4_500))
        assertEquals(0.5f, gold.progressPercent, absoluteTolerance = 0.0001f)
        assertEquals(1_500, gold.pointsToNextRank)

        // Master band is 15000..25000: (24000 - 15000) / 10000 = 0.9
        val master = rankingSystem.calculateRankProgress(PlayerStats(totalPoints = 24_000))
        assertEquals(Rank.GRANDMASTER, master.nextRank)
        assertEquals(0.9f, master.progressPercent, absoluteTolerance = 0.0001f)
        assertEquals(1_000, master.pointsToNextRank)
    }

    @Test
    fun grandmasterIsFullProgressWithNothingNext() {
        val progress = rankingSystem.calculateRankProgress(PlayerStats(totalPoints = 30_000))

        assertEquals(Rank.GRANDMASTER, progress.currentRank)
        assertNull(progress.nextRank)
        assertEquals(1f, progress.progressPercent)
        assertNull(progress.pointsToNextRank)
    }
}

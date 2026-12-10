package com.markduenas.antonymizer.ui.navigation

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.data.model.PlayerStats
import com.markduenas.antonymizer.data.source.SettingsStorage
import com.markduenas.antonymizer.domain.game.GameState
import com.markduenas.antonymizer.domain.game.MatchResult
import com.markduenas.antonymizer.domain.game.RoundResult
import com.markduenas.antonymizer.domain.game.Winner
import com.markduenas.antonymizer.fakes.FakeScoreRepository
import com.markduenas.antonymizer.fakes.FakeWordRepository
import com.markduenas.antonymizer.fakes.InMemoryPreferencesDataStore
import com.markduenas.antonymizer.fakes.leaderboardEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {

    private val storage = SettingsStorage(InMemoryPreferencesDataStore())
    private val scores = FakeScoreRepository()
    private lateinit var viewModel: AppViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = AppViewModel(storage, FakeWordRepository(), scores)
    }

    @AfterTest
    fun tearDown() {
        viewModel.resetGame()
        Dispatchers.resetMain()
    }

    /** The screens collect these flows; do the same so the WhileSubscribed state flows are live. */
    private fun TestScope.collectLikeTheUi() {
        backgroundScope.launch { viewModel.playerName.collect {} }
        backgroundScope.launch { viewModel.soundEnabled.collect {} }
        backgroundScope.launch { viewModel.vibrationEnabled.collect {} }
        backgroundScope.launch { viewModel.playerStats.collect {} }
        backgroundScope.launch { viewModel.leaderboard.collect {} }
        runCurrent()
    }

    private fun matchResult(winner: Winner, score: Int) = MatchResult(
        playerTotalScore = score,
        botTotalScore = 1_000,
        playerRoundsWon = 3,
        botRoundsWon = 2,
        winner = winner,
        roundResults = List(5) { RoundResult(it + 1, 0, 0, playerCorrect = 6, botCorrect = 5, winner = winner) },
        longestStreak = 4,
        fastestAnswer = 900L,
        accuracy = 0.6f
    )

    @Test
    fun gameIsIdleBeforeAnyMatch() = runTest {
        viewModel.beginMatch()
        viewModel.submitAnswer("cold")
        runCurrent()

        assertEquals(GameState.Idle, viewModel.gameState.value)
    }

    @Test
    fun startGameIsReadyWithTheSavedPlayerName() = runTest {
        storage.setPlayerName("Ada")
        collectLikeTheUi()

        viewModel.startGame(BotDifficulty.HARD)
        runCurrent()

        assertEquals(GameState.MatchReady(BotDifficulty.HARD, "Ada"), viewModel.gameState.value)
    }

    @Test
    fun beginMatchMirrorsTheEngineCountdownAndQuestions() = runTest {
        collectLikeTheUi()
        viewModel.startGame(BotDifficulty.EASY)
        runCurrent()

        viewModel.beginMatch()
        runCurrent()
        assertEquals(GameState.RoundStarting(1, 5, 3), viewModel.gameState.value)

        advanceTimeBy(3_000); runCurrent()
        val question = assertIs<GameState.QuestionActive>(viewModel.gameState.value)
        assertEquals("hot", question.question.word)
    }

    @Test
    fun submitAnswerReachesTheEngine() = runTest {
        collectLikeTheUi()
        viewModel.startGame(BotDifficulty.EASY)
        runCurrent()
        viewModel.beginMatch()
        advanceTimeBy(3_000); runCurrent()

        viewModel.submitAnswer("cold")
        // The Easy bot answers within 4.5s, which ends the question
        advanceTimeBy(4_600); runCurrent()

        val result = assertIs<GameState.QuestionResult>(viewModel.gameState.value)
        assertEquals("cold", result.playerAnswer.answer)
        assertTrue(result.playerAnswer.isCorrect)
    }

    @Test
    fun resetGameReturnsToIdleAndStaysThere() = runTest {
        collectLikeTheUi()
        viewModel.startGame(BotDifficulty.EASY)
        runCurrent()
        viewModel.beginMatch()
        advanceTimeBy(3_000); runCurrent()

        viewModel.resetGame()
        advanceTimeBy(30_000); runCurrent()

        assertEquals(GameState.Idle, viewModel.gameState.value)
    }

    @Test
    fun matchCompleteIsRecordedWithNameAndDifficulty() = runTest {
        storage.setPlayerName("Ada")
        collectLikeTheUi()
        viewModel.startGame(BotDifficulty.EXPERT)
        runCurrent()

        viewModel.onMatchComplete(matchResult(Winner.PLAYER, score = 3_100))
        runCurrent()

        val stats = scores.stats.value
        assertEquals(3_100, stats.totalPoints)
        assertEquals(1, stats.totalWins)
        assertEquals(30, stats.totalCorrectAnswers)
        val entry = scores.leaderboard.value.single()
        assertEquals("Ada", entry.playerName)
        assertEquals(BotDifficulty.EXPERT, entry.difficulty)
        assertEquals(3_100, viewModel.playerStats.value.totalPoints)
        assertEquals(listOf(entry), viewModel.leaderboard.value)
    }

    @Test
    fun settingsChangesAreSavedAndPublished() = runTest {
        collectLikeTheUi()

        viewModel.setPlayerName("Grace")
        viewModel.setSoundEnabled(false)
        viewModel.setVibrationEnabled(false)
        runCurrent()

        assertEquals("Grace", storage.playerName.first())
        assertEquals(false, storage.soundEnabled.first())
        assertEquals(false, storage.vibrationEnabled.first())
        assertEquals("Grace", viewModel.playerName.value)
        assertEquals(false, viewModel.soundEnabled.value)
        assertEquals(false, viewModel.vibrationEnabled.value)
    }

    @Test
    fun clearAllDataResetsStatsLeaderboardAndSettings() = runTest {
        scores.stats.value = PlayerStats(totalPoints = 8_000, totalGamesPlayed = 9)
        scores.leaderboard.value = listOf(leaderboardEntry("a"))
        storage.setPlayerName("Ada")
        storage.setSoundEnabled(false)
        storage.setVibrationEnabled(false)
        collectLikeTheUi()

        viewModel.clearAllData()
        runCurrent()

        assertEquals(PlayerStats(), scores.stats.value)
        assertTrue(scores.leaderboard.value.isEmpty())
        assertEquals("Player", viewModel.playerName.value)
        assertEquals(true, viewModel.soundEnabled.value)
        assertEquals(true, viewModel.vibrationEnabled.value)
    }
}

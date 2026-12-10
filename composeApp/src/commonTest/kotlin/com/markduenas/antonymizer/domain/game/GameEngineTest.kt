package com.markduenas.antonymizer.domain.game

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.fakes.FakeWordRepository
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Drives GameEngine on virtual time (runTest + backgroundScope).
 *
 * Notes on what is and isn't deterministic:
 * - Countdown, timer and transitions use delay(), so they follow virtual time exactly.
 * - The engine's clock is the test scheduler's virtual time, so the player's response time,
 *   and with it every point total, is exact whatever the machine's speed.
 * - The bot uses the global Random, so bot answers are only checked for consistency, except
 *   where the scores make the outcome certain.
 */
class GameEngineTest {

    private val words = FakeWordRepository()

    private fun TestScope.newEngine() = GameEngine(words, scope = backgroundScope, clock = { testScheduler.currentTime })

    /** Steps virtual time in 50ms slices until [predicate] holds (states last 1s or more). */
    private fun TestScope.advanceUntil(
        engine: GameEngine,
        timeoutMs: Long = 600_000L,
        predicate: (GameState) -> Boolean
    ): GameState {
        var waited = 0L
        runCurrent()
        while (!predicate(engine.gameState.value)) {
            check(waited < timeoutMs) { "Timed out waiting; last state ${engine.gameState.value}" }
            advanceTimeBy(STEP_MS)
            runCurrent()
            waited += STEP_MS
        }
        return engine.gameState.value
    }

    private fun TestScope.startFirstQuestion(
        engine: GameEngine,
        difficulty: BotDifficulty = BotDifficulty.EASY
    ): GameState.QuestionActive {
        engine.startMatch(difficulty, "Ada")
        engine.beginMatch()
        return advanceUntil(engine) { it is GameState.QuestionActive } as GameState.QuestionActive
    }

    @Test
    fun engineStartsIdle() = runTest {
        assertEquals(GameState.Idle, newEngine().gameState.value)
    }

    @Test
    fun startMatchIsReadyWithDifficultyAndName() = runTest {
        val engine = newEngine()

        engine.startMatch(BotDifficulty.HARD, "Ada")

        assertEquals(GameState.MatchReady(BotDifficulty.HARD, "Ada"), engine.gameState.value)
    }

    @Test
    fun beginMatchCountsDownThreeTwoOneForRoundOne() = runTest {
        val engine = newEngine()
        engine.startMatch(BotDifficulty.EASY, "Ada")

        engine.beginMatch()
        runCurrent()
        assertEquals(GameState.RoundStarting(roundNumber = 1, totalRounds = 5, countdown = 3), engine.gameState.value)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(GameState.RoundStarting(1, 5, countdown = 2), engine.gameState.value)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(GameState.RoundStarting(1, 5, countdown = 1), engine.gameState.value)
        advanceTimeBy(1_000); runCurrent()
        assertIs<GameState.QuestionActive>(engine.gameState.value)
    }

    @Test
    fun firstQuestionUsesTheFirstWordWithFourOptions() = runTest {
        val question = startFirstQuestion(newEngine())

        assertEquals(1, question.roundNumber)
        assertEquals(1, question.questionNumber)
        assertEquals(10, question.totalQuestions)
        assertEquals(5_000L, question.remainingTimeMs)
        assertEquals(0, question.playerScore)
        assertEquals(0, question.botScore)
        assertEquals(0, question.playerStreak)
        assertEquals("hot", question.question.word)
        assertEquals("cold", question.question.correctAnswer)
        assertEquals(4, question.question.options.size)
        assertEquals(4, question.question.options.toSet().size)
        assertTrue("cold" in question.question.options)
        assertEquals(5_000L, question.question.timeLimit)
        assertEquals(1, words.randomPairsRequests)
    }

    @Test
    fun timerCountsDownInTenthsOfASecond() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        advanceTimeBy(1_000); runCurrent()

        val state = assertIs<GameState.QuestionActive>(engine.gameState.value)
        assertEquals(4_000L, state.remainingTimeMs)
    }

    @Test
    fun instantCorrectAnswerScoresBasePlusFullTimeBonus() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        engine.submitAnswer("cold")
        val result = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult

        assertEquals("cold", result.playerAnswer.answer)
        assertTrue(result.playerAnswer.isCorrect)
        assertEquals(0L, result.playerAnswer.responseTimeMs)
        // Streak 0 -> x1.0; 100 base + full 50 bonus
        assertEquals(150, result.playerAnswer.pointsEarned)
        assertEquals(150, result.playerTotalScore)
    }

    @Test
    fun responseTimeIsMeasuredFromTheQuestionStartAndShrinksTheBonus() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        advanceTimeBy(1_000); runCurrent()
        engine.submitAnswer("cold")
        val result = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult

        assertEquals(1_000L, result.playerAnswer.responseTimeMs)
        // 100 base + 50 x (1 - 1000/5000) = 140
        assertEquals(140, result.playerAnswer.pointsEarned)
    }

    @Test
    fun wrongAnswerScoresNothing() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        engine.submitAnswer("down")
        val result = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult

        assertEquals("down", result.playerAnswer.answer)
        assertEquals(false, result.playerAnswer.isCorrect)
        assertEquals(0, result.playerAnswer.pointsEarned)
        assertEquals(0, result.playerTotalScore)
    }

    @Test
    fun unansweredQuestionTimesOutAfterFiveSeconds() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        advanceTimeBy(4_900); runCurrent()
        assertIs<GameState.QuestionActive>(engine.gameState.value)
        advanceTimeBy(100); runCurrent()

        val result = assertIs<GameState.QuestionResult>(engine.gameState.value)
        assertEquals(PlayerAnswer(answer = null, isCorrect = false, responseTimeMs = 5_000L, pointsEarned = 0), result.playerAnswer)
    }

    @Test
    fun botAnswerIsConsistentWithItsScore() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        val result = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult

        val bot = result.botAnswer
        assertTrue(bot.answer in result.question.options)
        assertEquals(bot.answer == result.question.correctAnswer, bot.isCorrect)
        assertTrue(bot.responseTimeMs in BotDifficulty.EASY.responseTimeRange)
        if (bot.isCorrect) assertTrue(bot.pointsEarned in 100..150) else assertEquals(0, bot.pointsEarned)
        assertEquals(bot.pointsEarned, result.botTotalScore)
    }

    @Test
    fun secondSubmissionForTheSameQuestionIsIgnored() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        engine.submitAnswer("cold")
        engine.submitAnswer("down")
        val result = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult

        assertEquals("cold", result.playerAnswer.answer)
        assertTrue(result.playerAnswer.isCorrect)
    }

    @Test
    fun answerOutsideAnActiveQuestionIsIgnored() = runTest {
        val engine = newEngine()

        engine.submitAnswer("cold")
        assertEquals(GameState.Idle, engine.gameState.value)

        startFirstQuestion(engine)
        val timedOut = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult
        assertNull(timedOut.playerAnswer.answer)

        engine.submitAnswer("cold")
        assertEquals(timedOut, engine.gameState.value)
    }

    @Test
    fun nextQuestionFollowsTwoSecondsAfterTheResult() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)
        advanceUntil(engine) { it is GameState.QuestionResult }

        advanceTimeBy(1_900); runCurrent()
        assertIs<GameState.QuestionResult>(engine.gameState.value)
        advanceTimeBy(100); runCurrent()

        val next = assertIs<GameState.QuestionActive>(engine.gameState.value)
        assertEquals(2, next.questionNumber)
        assertEquals("up", next.question.word)
        assertEquals(false, next.playerAnswered)
    }

    @Test
    fun streakGrowsWithCorrectAnswersAndMultipliesPoints() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)
        val streaks = mutableListOf<Int>()
        val answers = mutableListOf<PlayerAnswer>()

        repeat(3) { index ->
            val active = advanceUntil(engine) {
                it is GameState.QuestionActive && it.questionNumber == index + 1
            } as GameState.QuestionActive
            streaks += active.playerStreak
            engine.submitAnswer(active.question.correctAnswer)
            val result = advanceUntil(engine) { it is GameState.QuestionResult } as GameState.QuestionResult
            answers += result.playerAnswer
        }

        assertEquals(listOf(0, 1, 2), streaks)
        // Questions after the first start when the bot's random answer time plus 2s has passed,
        // so the helper's 50ms steps reach them up to 49ms late: the bonus follows that exact
        // virtual response time.
        assertTrue(answers.all { it.responseTimeMs in 0 until STEP_MS }, "answers $answers")
        // The multiplier uses the streak before this answer: x1.0, x1.0, then x1.5
        val expected = listOf(1.0f, 1.0f, 1.5f).zip(answers) { multiplier, answer ->
            ((100 + (50 * (1 - answer.responseTimeMs / 5_000.0)).toInt()) * multiplier).toInt()
        }
        assertEquals(expected, answers.map { it.pointsEarned })
    }

    @Test
    fun wrongAnswerResetsTheStreak() = runTest {
        val engine = newEngine()
        val first = startFirstQuestion(engine)
        engine.submitAnswer(first.question.correctAnswer)

        val second = advanceUntil(engine) {
            it is GameState.QuestionActive && it.questionNumber == 2
        } as GameState.QuestionActive
        assertEquals(1, second.playerStreak)
        engine.submitAnswer("not an option")

        val third = advanceUntil(engine) {
            it is GameState.QuestionActive && it.questionNumber == 3
        } as GameState.QuestionActive
        assertEquals(0, third.playerStreak)
    }

    @Test
    fun answeringEveryQuestionInstantlyWinsTheMatchFiveRoundsToNil() = runTest {
        // Each answer goes in on the first 50ms step after its question appears, so it earns at
        // least (100 + 49) x m, while the Easy bot answers after 3s or more, for at most
        // (100 + 20) x m with a streak no longer than the player's, so the player wins every
        // round whatever the bot does.
        val engine = newEngine()
        engine.startMatch(BotDifficulty.EASY, "Ada")
        engine.beginMatch()
        val roundsCompleted = mutableListOf<GameState.RoundComplete>()
        var answered = 0 to 0

        val complete = advanceUntil(engine) { state ->
            if (state is GameState.QuestionActive && (state.roundNumber to state.questionNumber) != answered) {
                answered = state.roundNumber to state.questionNumber
                engine.submitAnswer(state.question.correctAnswer)
            }
            if (state is GameState.RoundComplete && roundsCompleted.lastOrNull() != state) {
                roundsCompleted += state
            }
            state is GameState.MatchComplete
        } as GameState.MatchComplete

        val result = complete.result
        assertEquals(BotDifficulty.EASY, complete.difficulty)
        assertEquals(Winner.PLAYER, result.winner)
        assertEquals(5, result.playerRoundsWon)
        assertEquals(0, result.botRoundsWon)
        assertEquals(listOf(1, 2, 3, 4, 5), result.roundResults.map { it.roundNumber })
        assertTrue(result.roundResults.all { it.playerCorrect == 10 && it.winner == Winner.PLAYER })
        assertEquals(result.roundResults.sumOf { it.playerScore }, result.playerTotalScore)
        assertEquals(result.roundResults.sumOf { it.botScore }, result.botTotalScore)
        // The answer streak carries across rounds
        assertEquals(50, result.longestStreak)
        assertEquals(1f, result.accuracy)
        // The first question starts on a step boundary (after the 3s countdown), so its answer
        // takes 0ms of virtual time
        assertEquals(0L, result.fastestAnswer)
        assertEquals(listOf(1, 2, 3, 4, 5), roundsCompleted.map { it.roundResult.roundNumber })
        assertEquals((1..5).toList(), roundsCompleted.map { it.playerRoundsWon })
        // Five rounds of ten questions, each drawing a fresh set of words
        assertEquals(5, words.randomPairsRequests)
    }

    @Test
    fun neverAnsweringLosesToTheExpertBot() = runTest {
        // The Expert bot is right 95-100% of the time, so it scores in every round
        // (chance of a scoreless round is at most 0.05^10).
        val engine = newEngine()
        engine.startMatch(BotDifficulty.EXPERT, "Ada")
        engine.beginMatch()

        val result = (advanceUntil(engine) { it is GameState.MatchComplete } as GameState.MatchComplete).result

        assertEquals(Winner.BOT, result.winner)
        assertEquals(0, result.playerRoundsWon)
        assertEquals(5, result.botRoundsWon)
        assertEquals(0, result.playerTotalScore)
        assertTrue(result.botTotalScore > 0)
        assertEquals(0, result.longestStreak)
        // No correct answer: fastest answer is reported as 0, not Long.MAX_VALUE
        assertEquals(0L, result.fastestAnswer)
        assertEquals(0f, result.accuracy)
        assertTrue(result.roundResults.all { it.playerCorrect == 0 && it.winner == Winner.BOT })
    }

    @Test
    fun resetDuringAQuestionReturnsToIdleAndStopsTheTimer() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)

        engine.resetGame()
        assertEquals(GameState.Idle, engine.gameState.value)

        advanceTimeBy(20_000); runCurrent()
        assertEquals(GameState.Idle, engine.gameState.value)
    }

    @Test
    fun resetDuringAQuestionResultStopsTheNextQuestion() = runTest {
        val engine = newEngine()
        startFirstQuestion(engine)
        advanceUntil(engine) { it is GameState.QuestionResult }

        engine.resetGame()
        advanceTimeBy(20_000); runCurrent()

        assertEquals(GameState.Idle, engine.gameState.value)
    }

    @Test
    fun newMatchAfterResetStartsFromZero() = runTest {
        val engine = newEngine()
        val first = startFirstQuestion(engine)
        engine.submitAnswer(first.question.correctAnswer)
        advanceUntil(engine) { it is GameState.QuestionActive && it.questionNumber == 2 }
        engine.resetGame()

        val restarted = startFirstQuestion(engine, BotDifficulty.MEDIUM)

        assertEquals(1, restarted.roundNumber)
        assertEquals(1, restarted.questionNumber)
        assertEquals(0, restarted.playerScore)
        assertEquals(0, restarted.botScore)
        assertEquals(0, restarted.playerStreak)
    }

    private companion object {
        const val STEP_MS = 50L
    }
}

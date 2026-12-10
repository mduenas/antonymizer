package com.markduenas.antonymizer.domain.bot

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.domain.game.Question
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * BotBehavior uses the global Random (not injectable), so these tests check properties
 * that hold for every decision, plus accuracy rates over many samples with wide margins.
 */
class BotBehaviorTest {

    private val question = Question(
        word = "hot",
        correctAnswer = "cold",
        options = listOf("warm", "cold", "dark", "slow")
    )

    private fun decisions(difficulty: BotDifficulty, count: Int = SAMPLES): List<BotDecision> {
        val bot = BotBehavior(difficulty)
        return List(count) { bot.makeDecision(question) }
    }

    @Test
    fun responseTimeStaysInsideTheDifficultyRange() {
        BotDifficulty.entries.forEach { difficulty ->
            decisions(difficulty, 500).forEach { decision ->
                assertTrue(
                    decision.responseTimeMs in difficulty.responseTimeRange,
                    "$difficulty answered in ${decision.responseTimeMs}ms, outside ${difficulty.responseTimeRange}"
                )
            }
        }
    }

    @Test
    fun botAlwaysAnswersBeforeTheFiveSecondTimer() {
        BotDifficulty.entries.forEach { difficulty ->
            assertTrue(difficulty.responseTimeRange.last < 5_000L, "$difficulty can miss the timer")
        }
    }

    @Test
    fun selectedAnswerIsAlwaysOneOfTheOptions() {
        BotDifficulty.entries.forEach { difficulty ->
            decisions(difficulty, 500).forEach { decision ->
                assertTrue(decision.selectedAnswer in question.options)
            }
        }
    }

    @Test
    fun isCorrectMatchesWhetherTheCorrectAnswerWasPicked() {
        decisions(BotDifficulty.EASY).forEach { decision ->
            assertEquals(decision.selectedAnswer == question.correctAnswer, decision.isCorrect)
        }
    }

    @Test
    fun easyBotIsRightAboutSixtyPercentOfTheTime() {
        // Expected rate: mean of 0.5..0.7 = 0.6. SD over 4000 samples is ~0.008, so +-0.05 is very safe.
        assertAccuracyNear(BotDifficulty.EASY, expected = 0.60)
    }

    @Test
    fun mediumBotIsRightAboutSeventySevenPercentOfTheTime() {
        // mean of 0.70..0.85 = 0.775
        assertAccuracyNear(BotDifficulty.MEDIUM, expected = 0.775)
    }

    @Test
    fun hardBotIsRightAboutNinetyPercentOfTheTime() {
        // mean of 0.85..0.95 = 0.90
        assertAccuracyNear(BotDifficulty.HARD, expected = 0.90)
    }

    @Test
    fun expertBotIsAlmostAlwaysRight() {
        // mean of 0.95..1.0 = 0.975
        assertAccuracyNear(BotDifficulty.EXPERT, expected = 0.975)
    }

    @Test
    fun harderBotsAnswerFasterOnAverage() {
        val averages = BotDifficulty.entries.map { difficulty ->
            decisions(difficulty, 1_000).map { it.responseTimeMs }.average()
        }
        assertEquals(averages.sortedDescending(), averages, "Average response times: $averages")
    }

    @Test
    fun everyDifficultyHasItsOwnBotNameAndDescription() {
        assertEquals("Rookie Bot", BotBehavior.getBotName(BotDifficulty.EASY))
        assertEquals("Challenger Bot", BotBehavior.getBotName(BotDifficulty.MEDIUM))
        assertEquals("Expert Bot", BotBehavior.getBotName(BotDifficulty.HARD))
        assertEquals("Master Bot", BotBehavior.getBotName(BotDifficulty.EXPERT))

        val descriptions = BotDifficulty.entries.map { BotBehavior.getBotDescription(it) }
        assertEquals(descriptions.size, descriptions.toSet().size)
        assertTrue(descriptions.all { it.isNotBlank() })
    }

    private fun assertAccuracyNear(difficulty: BotDifficulty, expected: Double) {
        val rate = decisions(difficulty).count { it.isCorrect }.toDouble() / SAMPLES
        assertEquals(expected, rate, absoluteTolerance = 0.05, "$difficulty accuracy was $rate")
    }

    private companion object {
        const val SAMPLES = 4_000
    }
}

package com.markduenas.antonymizer.domain.game

import kotlin.test.Test
import kotlin.test.assertEquals

class ScoringEngineTest {

    private val engine = ScoringEngine()

    // Points = (BASE 100 + timeBonus) * streakMultiplier, truncated to Int.
    // timeBonus = (50 * max(0, 1 - responseMs / timeLimit)).toInt()

    @Test
    fun incorrectAnswerScoresZeroEvenWhenFastWithStreak() {
        assertEquals(0, engine.calculatePoints(isCorrect = false, responseTimeMs = 0L, currentStreak = 5))
    }

    @Test
    fun instantCorrectAnswerEarnsFullTimeBonus() {
        // (100 + 50) * 1.0 = 150
        assertEquals(150, engine.calculatePoints(isCorrect = true, responseTimeMs = 0L, currentStreak = 0))
    }

    @Test
    fun answerAtTimeLimitEarnsBasePointsOnly() {
        // ratio = 1 - 5000/5000 = 0 -> bonus 0 -> 100
        assertEquals(100, engine.calculatePoints(isCorrect = true, responseTimeMs = 5_000L, currentStreak = 0))
    }

    @Test
    fun answerAfterTimeLimitNeverGoesBelowBasePoints() {
        // ratio = max(0, 1 - 7000/5000) = 0 -> 100
        assertEquals(100, engine.calculatePoints(isCorrect = true, responseTimeMs = 7_000L, currentStreak = 0))
    }

    @Test
    fun timeBonusDecaysLinearly() {
        // 2500ms: ratio 0.5 -> bonus 25 -> 125
        assertEquals(125, engine.calculatePoints(isCorrect = true, responseTimeMs = 2_500L, currentStreak = 0))
        // 1000ms: ratio 0.8 -> bonus 40 -> 140
        assertEquals(140, engine.calculatePoints(isCorrect = true, responseTimeMs = 1_000L, currentStreak = 0))
    }

    @Test
    fun timeBonusIsTruncatedNotRounded() {
        // 1ms: 50 * 0.9998 = 49.99 -> 49 -> 149
        assertEquals(149, engine.calculatePoints(isCorrect = true, responseTimeMs = 1L, currentStreak = 0))
        // 4999ms: 50 * 0.0002 = 0.01 -> 0 -> 100
        assertEquals(100, engine.calculatePoints(isCorrect = true, responseTimeMs = 4_999L, currentStreak = 0))
    }

    @Test
    fun customTimeLimitScalesTheBonus() {
        // 2500ms of 10000ms: ratio 0.75 -> 37.5 -> 37 -> 137
        assertEquals(
            137,
            engine.calculatePoints(isCorrect = true, responseTimeMs = 2_500L, currentStreak = 0, timeLimit = 10_000L)
        )
    }

    @Test
    fun streakMultipliersApplyToBaseAndBonus() {
        // Instant answer = 150 before the multiplier
        assertEquals(150, engine.calculatePoints(true, 0L, currentStreak = 1)) // 150 * 1.0
        assertEquals(225, engine.calculatePoints(true, 0L, currentStreak = 2)) // 150 * 1.5
        assertEquals(300, engine.calculatePoints(true, 0L, currentStreak = 3)) // 150 * 2.0
        assertEquals(375, engine.calculatePoints(true, 0L, currentStreak = 4)) // 150 * 2.5
        assertEquals(450, engine.calculatePoints(true, 0L, currentStreak = 5)) // 150 * 3.0
    }

    @Test
    fun multiplierCapsAtFiveStreakSoMaxPerQuestionIs450() {
        assertEquals(450, engine.calculatePoints(true, 0L, currentStreak = 12))
        assertEquals(3.0f, engine.getStreakMultiplier(100))
    }

    @Test
    fun fractionalPointsAfterMultiplierAreTruncated() {
        // 2500ms -> 125, * 1.5 = 187.5 -> 187
        assertEquals(187, engine.calculatePoints(true, 2_500L, currentStreak = 2))
        // 1000ms -> 140, * 2.0 = 280
        assertEquals(280, engine.calculatePoints(true, 1_000L, currentStreak = 3))
    }

    @Test
    fun zeroOrNegativeStreakUsesNoMultiplier() {
        assertEquals(1.0f, engine.getStreakMultiplier(0))
        assertEquals(1.0f, engine.getStreakMultiplier(-3))
    }

    @Test
    fun accuracyIsZeroWhenNothingWasAnswered() {
        assertEquals(0f, engine.calculateAccuracy(correctAnswers = 0, totalAnswers = 0))
    }

    @Test
    fun accuracyIsCorrectOverTotal() {
        assertEquals(0.7f, engine.calculateAccuracy(7, 10), absoluteTolerance = 0.0001f)
        assertEquals(1f, engine.calculateAccuracy(50, 50))
        assertEquals(0f, engine.calculateAccuracy(0, 50))
    }

    @Test
    fun roundWinnerIsHigherScoreOrTie() {
        assertEquals(Winner.PLAYER, engine.determineRoundWinner(playerScore = 900, botScore = 899))
        assertEquals(Winner.BOT, engine.determineRoundWinner(playerScore = 0, botScore = 100))
        assertEquals(Winner.TIE, engine.determineRoundWinner(playerScore = 450, botScore = 450))
        assertEquals(Winner.TIE, engine.determineRoundWinner(playerScore = 0, botScore = 0))
    }

    @Test
    fun matchWinnerIsWhoeverWonMoreRounds() {
        assertEquals(Winner.PLAYER, engine.determineMatchWinner(playerRoundsWon = 3, botRoundsWon = 2))
        assertEquals(Winner.BOT, engine.determineMatchWinner(playerRoundsWon = 1, botRoundsWon = 3))
        // 2-2 with one tied round
        assertEquals(Winner.TIE, engine.determineMatchWinner(playerRoundsWon = 2, botRoundsWon = 2))
    }
}

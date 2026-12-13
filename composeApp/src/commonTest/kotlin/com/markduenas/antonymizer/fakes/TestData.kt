package com.markduenas.antonymizer.fakes

import com.markduenas.antonymizer.data.model.BotDifficulty
import com.markduenas.antonymizer.data.model.LeaderboardEntry
import com.markduenas.antonymizer.data.model.Rank

fun leaderboardEntry(
    id: String,
    playerName: String = "Player",
    score: Int = 1_000,
    timestamp: Long = 0L,
    difficulty: BotDifficulty = BotDifficulty.MEDIUM,
    roundsWon: Int = 3
) = LeaderboardEntry(
    id = id,
    playerName = playerName,
    score = score,
    rank = Rank.fromPoints(score),
    timestamp = timestamp,
    difficulty = difficulty,
    roundsWon = roundsWon,
    totalRounds = 5
)

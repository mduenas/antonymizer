package com.markduenas.antonymizer.fakes

import com.markduenas.antonymizer.data.model.LeaderboardEntry
import com.markduenas.antonymizer.data.model.PlayerStats
import com.markduenas.antonymizer.data.repository.ScoreRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [ScoreRepository]. The leaderboard is kept in insertion order unless a test
 * seeds it otherwise, so ordering rules belong to the class under test, not the fake.
 */
class FakeScoreRepository(
    initialStats: PlayerStats = PlayerStats(),
    initialLeaderboard: List<LeaderboardEntry> = emptyList()
) : ScoreRepository {

    val stats = MutableStateFlow(initialStats)
    val leaderboard = MutableStateFlow(initialLeaderboard)
    var clearCalls = 0
        private set

    override fun getPlayerStats(): Flow<PlayerStats> = stats

    override suspend fun updatePlayerStats(stats: PlayerStats) {
        this.stats.value = stats
    }

    override fun getLeaderboard(): Flow<List<LeaderboardEntry>> = leaderboard

    override suspend fun addLeaderboardEntry(entry: LeaderboardEntry) {
        leaderboard.value = leaderboard.value + entry
    }

    override suspend fun clearLeaderboard() {
        clearCalls++
        leaderboard.value = emptyList()
    }
}

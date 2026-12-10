package com.markduenas.antonymizer.fakes

import com.markduenas.antonymizer.data.model.AntonymPair
import com.markduenas.antonymizer.data.model.WordDifficulty
import com.markduenas.antonymizer.data.repository.WordRepository

/**
 * Deterministic [WordRepository]: pairs come back in list order and distractors are the
 * other antonyms in list order, so a test knows exactly which words a round will use.
 */
class FakeWordRepository(
    private val pairs: List<AntonymPair> = DEFAULT_PAIRS
) : WordRepository {

    var randomPairsRequests = 0
        private set

    override suspend fun getAllPairs(): List<AntonymPair> = pairs

    override suspend fun getPairsByDifficulty(difficulty: WordDifficulty): List<AntonymPair> =
        pairs.filter { it.difficulty == difficulty }

    override suspend fun getRandomPairs(count: Int, difficulty: WordDifficulty?): List<AntonymPair> {
        randomPairsRequests++
        val source = if (difficulty != null) getPairsByDifficulty(difficulty) else pairs
        return source.take(count)
    }

    override suspend fun getDistractors(correctAntonym: String, count: Int): List<String> =
        pairs.map { it.antonym }.filter { it != correctAntonym }.distinct().take(count)

    companion object {
        val DEFAULT_PAIRS = listOf(
            AntonymPair("hot", "cold", WordDifficulty.EASY),
            AntonymPair("up", "down", WordDifficulty.EASY),
            AntonymPair("big", "small", WordDifficulty.EASY),
            AntonymPair("fast", "slow", WordDifficulty.EASY),
            AntonymPair("happy", "sad", WordDifficulty.MEDIUM),
            AntonymPair("light", "dark", WordDifficulty.MEDIUM),
            AntonymPair("early", "late", WordDifficulty.MEDIUM),
            AntonymPair("open", "closed", WordDifficulty.MEDIUM),
            AntonymPair("brave", "cowardly", WordDifficulty.HARD),
            AntonymPair("frugal", "lavish", WordDifficulty.HARD),
            AntonymPair("ancient", "modern", WordDifficulty.HARD),
            AntonymPair("arrive", "depart", WordDifficulty.HARD)
        )
    }
}

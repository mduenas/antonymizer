package com.markduenas.antonymizer.data.source

import com.markduenas.antonymizer.fakes.InMemoryPreferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsStorageTest {

    private val storage = SettingsStorage(InMemoryPreferencesDataStore())

    @Test
    fun freshInstallHasDefaults() = runTest {
        assertEquals("Player", storage.playerName.first())
        assertEquals(true, storage.soundEnabled.first())
        assertEquals(true, storage.musicEnabled.first())
        assertEquals(true, storage.vibrationEnabled.first())
        assertEquals("MEDIUM", storage.difficulty.first())
        assertNull(storage.getPlayerStats().first())
        assertNull(storage.getLeaderboard().first())
        assertEquals(false, storage.adsRemoved.first())
        assertEquals(0, storage.hintTokens.first())
        assertEquals(0L, storage.lastInterstitialTime.first())
        assertEquals(0, storage.totalAdsWatched.first())
    }

    @Test
    fun playerPreferencesAreSaved() = runTest {
        storage.setPlayerName("Ada")
        storage.setSoundEnabled(false)
        storage.setMusicEnabled(false)
        storage.setVibrationEnabled(false)
        storage.setDifficulty("EXPERT")

        assertEquals("Ada", storage.playerName.first())
        assertEquals(false, storage.soundEnabled.first())
        assertEquals(false, storage.musicEnabled.first())
        assertEquals(false, storage.vibrationEnabled.first())
        assertEquals("EXPERT", storage.difficulty.first())
    }

    @Test
    fun togglesAreIndependent() = runTest {
        storage.setSoundEnabled(false)

        assertEquals(false, storage.soundEnabled.first())
        assertEquals(true, storage.musicEnabled.first())
        assertEquals(true, storage.vibrationEnabled.first())
    }

    @Test
    fun statsAndLeaderboardJsonAreStoredAsGiven() = runTest {
        storage.setPlayerStats("""{"totalPoints":10}""")
        storage.setLeaderboard("[]")

        assertEquals("""{"totalPoints":10}""", storage.getPlayerStats().first())
        assertEquals("[]", storage.getLeaderboard().first())
    }

    @Test
    fun monetizationValuesAreSaved() = runTest {
        storage.setAdsRemoved(true)
        storage.setHintTokens(2)
        storage.setLastInterstitialTime(1_700_000_000_000L)

        assertEquals(true, storage.adsRemoved.first())
        assertEquals(2, storage.hintTokens.first())
        assertEquals(1_700_000_000_000L, storage.lastInterstitialTime.first())
    }

    @Test
    fun adsRemovedCanBeClearedAgain() = runTest {
        storage.setAdsRemoved(true)
        storage.setAdsRemoved(false)

        assertEquals(false, storage.adsRemoved.first())
    }

    @Test
    fun incrementAdsWatchedCountsUpFromZero() = runTest {
        storage.incrementAdsWatched()
        storage.incrementAdsWatched()
        storage.incrementAdsWatched()

        assertEquals(3, storage.totalAdsWatched.first())
    }
}

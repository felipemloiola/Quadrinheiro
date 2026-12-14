package com.example

import com.example.data.publishEditorialWave
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditorialArrivalTest {
    @Test
    fun quickSeedsPublishBeforeTheFirstRequestFinishes() = runTest {
        val published = mutableListOf<Int>()
        var finished = false
        val load = launch {
            finished = publishEditorialWave<Int, Int>(
                seeds = listOf(8_000, 100, 200, 300),
                fetch = { delayMillis, publish ->
                    delay(delayMillis.toLong())
                    publish(delayMillis)
                    true
                },
                publish = { published.add(it) }
            )
        }

        advanceTimeBy(301)
        assertEquals(listOf(100, 200, 300), published)
        assertFalse(finished)
        advanceTimeBy(7_699)
        runCurrent()
        load.join()
        assertEquals(listOf(100, 200, 300, 8_000), published)
        assertTrue(finished)
    }

    @Test
    fun cancellingTheWaveKeepsPublishedItemsAndCancelsPendingSeeds() = runTest {
        val published = mutableListOf<Int>()
        var slowSeedReleased = false
        val load = launch {
            publishEditorialWave<Int, Int>(
                seeds = listOf(8_000, 100),
                fetch = { delayMillis, publish ->
                    try {
                        delay(delayMillis.toLong())
                        publish(delayMillis)
                        true
                    } finally {
                        if (delayMillis == 8_000) slowSeedReleased = true
                    }
                },
                publish = { published.add(it) }
            )
        }

        advanceTimeBy(101)
        load.cancelAndJoin()
        assertTrue(load.isCancelled)
        assertTrue(slowSeedReleased)
        assertEquals(listOf(100), published)
    }
}

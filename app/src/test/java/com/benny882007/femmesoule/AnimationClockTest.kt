package com.benny882007.femmesoule

import org.junit.Assert.assertEquals
import org.junit.Test

class AnimationClockTest {
    @Test
    fun returnsZeroWhenAnimationHasNotStarted() {
        assertEquals(0f, elapsedAnimationSeconds(5_000_000_000L, 0L), 0f)
    }

    @Test
    fun convertsElapsedNanosecondsToSeconds() {
        assertEquals(
            1.5f,
            elapsedAnimationSeconds(3_500_000_000L, 2_000_000_000L),
            0.0001f
        )
    }

    @Test
    fun clampsNegativeElapsedTimeToZero() {
        assertEquals(
            0f,
            elapsedAnimationSeconds(1_000_000_000L, 2_000_000_000L),
            0f
        )
    }

    @Test
    fun treatsNegativeStartTimestampAsInactive() {
        assertEquals(0f, elapsedAnimationSeconds(5_000_000_000L, -1L), 0f)
    }
}

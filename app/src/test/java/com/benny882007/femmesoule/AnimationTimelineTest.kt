package com.benny882007.femmesoule

import org.junit.Assert.assertEquals
import org.junit.Test

class AnimationTimelineTest {
    @Test
    fun startsAtZeroAndAdvancesWhileResumed() {
        val timeline = AnimationTimeline()
        assertEquals(0f, timeline.elapsedSeconds(1_000_000_000L), 0f)

        timeline.resume(1_000_000_000L)
        assertEquals(1.5f, timeline.elapsedSeconds(2_500_000_000L), 0.0001f)
    }

    @Test
    fun pauseFreezesElapsedTime() {
        val timeline = AnimationTimeline()
        timeline.resume(1_000_000_000L)
        timeline.pause(3_000_000_000L)

        assertEquals(2f, timeline.elapsedSeconds(8_000_000_000L), 0.0001f)
    }

    @Test
    fun resumeContinuesFromAccumulatedTime() {
        val timeline = AnimationTimeline()
        timeline.resume(1_000_000_000L)
        timeline.pause(3_000_000_000L)
        timeline.resume(10_000_000_000L)

        assertEquals(3.5f, timeline.elapsedSeconds(11_500_000_000L), 0.0001f)
    }

    @Test
    fun repeatedResumeDoesNotResetActiveInterval() {
        val timeline = AnimationTimeline()
        timeline.resume(1_000_000_000L)
        timeline.resume(2_000_000_000L)

        assertEquals(2f, timeline.elapsedSeconds(3_000_000_000L), 0.0001f)
    }

    @Test
    fun repeatedPauseDoesNotDoubleCountElapsedTime() {
        val timeline = AnimationTimeline()
        timeline.resume(1_000_000_000L)
        timeline.pause(3_000_000_000L)
        timeline.pause(5_000_000_000L)

        assertEquals(2f, timeline.elapsedSeconds(7_000_000_000L), 0.0001f)
    }

    @Test
    fun clampsNegativeIntervalsToZero() {
        val timeline = AnimationTimeline()
        timeline.resume(5_000_000_000L)
        timeline.pause(4_000_000_000L)

        assertEquals(0f, timeline.elapsedSeconds(3_000_000_000L), 0f)
    }
}

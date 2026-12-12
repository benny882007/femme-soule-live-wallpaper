package com.benny882007.femmesoule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameLoopControllerTest {
    private class FakeScheduler : FrameScheduler {
        var pending: FrameTask? = null
        var immediatePosts = 0
        var delayedPosts = 0
        var lastDelayMillis = 0L
        var removals = 0

        override fun post(task: FrameTask) {
            immediatePosts++
            pending = task
        }

        override fun postDelayed(task: FrameTask, delayMillis: Long) {
            delayedPosts++
            lastDelayMillis = delayMillis
            pending = task
        }

        override fun remove(task: FrameTask) {
            if (pending === task) pending = null
            removals++
        }

        fun dispatch() {
            val task = pending ?: error("No frame is pending")
            pending = null
            task.run()
        }
    }

    @Test
    fun updateSchedulesOnlyOneImmediateFrame() {
        val scheduler = FakeScheduler()
        val controller = FrameLoopController(scheduler, { true }, { true }, 33L)

        controller.update()
        controller.update()

        assertEquals(1, scheduler.immediatePosts)
        assertTrue(scheduler.pending != null)
    }

    @Test
    fun updateDoesNotScheduleWhenRenderingIsNotAllowed() {
        val scheduler = FakeScheduler()
        val controller = FrameLoopController(scheduler, { false }, { true }, 33L)

        controller.update()

        assertEquals(0, scheduler.immediatePosts)
        assertEquals(0, scheduler.delayedPosts)
        assertFalse(scheduler.pending != null)
    }

    @Test
    fun successfulFrameSchedulesOneDelayedSuccessor() {
        val scheduler = FakeScheduler()
        var renders = 0
        val controller = FrameLoopController(
            scheduler, { true }, { renders++; true }, 33L
        )

        controller.update()
        scheduler.dispatch()

        assertEquals(1, renders)
        assertEquals(1, scheduler.delayedPosts)
        assertEquals(33L, scheduler.lastDelayMillis)
        assertTrue(scheduler.pending != null)
    }

    @Test
    fun stopRemovesPendingFrameAndPreventsFurtherScheduling() {
        val scheduler = FakeScheduler()
        val controller = FrameLoopController(scheduler, { true }, { true }, 33L)
        controller.update()

        controller.stop()

        assertEquals(1, scheduler.removals)
        assertFalse(scheduler.pending != null)
    }

    @Test
    fun callbackDoesNotRenderAfterVisibilityGateCloses() {
        val scheduler = FakeScheduler()
        var allowed = true
        var renders = 0
        val controller = FrameLoopController(
            scheduler, { allowed }, { renders++; true }, 33L
        )
        controller.update()
        val queued = scheduler.pending!!

        allowed = false
        controller.stop()
        queued.run()

        assertEquals(0, renders)
        assertFalse(scheduler.pending != null)
    }

    @Test
    fun failedRenderDoesNotScheduleAnotherFrame() {
        val scheduler = FakeScheduler()
        val controller = FrameLoopController(scheduler, { true }, { false }, 33L)
        controller.update()

        scheduler.dispatch()

        assertEquals(0, scheduler.delayedPosts)
        assertFalse(scheduler.pending != null)
    }

    @Test
    fun closingGateAfterRenderPreventsDelayedSuccessor() {
        val scheduler = FakeScheduler()
        var allowed = true
        val controller = FrameLoopController(
            scheduler,
            { allowed },
            { allowed = false; true },
            33L
        )
        controller.update()

        scheduler.dispatch()

        assertEquals(0, scheduler.delayedPosts)
        assertFalse(scheduler.pending != null)
    }

    @Test
    fun staleCallbackCannotConsumeFrameScheduledAfterStopAndRestart() {
        val scheduler = FakeScheduler()
        var renders = 0
        val controller = FrameLoopController(
            scheduler, { true }, { renders++; true }, 33L
        )

        controller.update()
        val staleTask = scheduler.pending!!
        controller.stop()
        controller.update()
        val currentTask = scheduler.pending!!

        assertFalse(staleTask === currentTask)
        staleTask.run()

        assertEquals(0, renders)
        assertSame(currentTask, scheduler.pending)

        scheduler.dispatch()
        assertEquals(1, renders)
        assertEquals(1, scheduler.delayedPosts)
    }

    @Test
    fun staleCallbackAfterStopCannotRestartLoopWhenGateReopens() {
        val scheduler = FakeScheduler()
        var allowed = true
        var renders = 0
        val controller = FrameLoopController(
            scheduler, { allowed }, { renders++; true }, 33L
        )

        controller.update()
        val staleTask = scheduler.pending!!
        controller.stop()
        allowed = false
        controller.update()
        allowed = true
        staleTask.run()

        assertEquals(0, renders)
        assertFalse(scheduler.pending != null)
        assertEquals(1, scheduler.immediatePosts)
    }
}

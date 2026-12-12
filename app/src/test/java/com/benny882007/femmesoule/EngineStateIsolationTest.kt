package com.benny882007.femmesoule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression coverage for the per-Engine ownership model used by FemmeSouleWallpaperService.
 *
 * This verifies that independently composed lifecycle/timeline/frame-loop state does not
 * interfere across instances. It is not a substitute for a system test with two real
 * WallpaperService.Engine instances bound concurrently.
 */
class EngineStateIsolationTest {
    private class FakeScheduler : FrameScheduler {
        private val tasks = mutableListOf<FrameTask>()

        override fun post(task: FrameTask) {
            tasks += task
        }

        override fun postDelayed(task: FrameTask, delayMillis: Long) {
            tasks += task
        }

        override fun remove(task: FrameTask) {
            tasks.removeAll { it === task }
        }

        fun dispatchNext() {
            val task = tasks.removeAt(0)
            task.run()
        }

        val pendingCount: Int
            get() = tasks.size
    }

    private class EngineState {
        val lifecycle = RenderLoopState()
        val timeline = AnimationTimeline()
        val scheduler = FakeScheduler()
        var renderedFrames = 0
        val frameLoop = FrameLoopController(
            scheduler = scheduler,
            canRender = { lifecycle.shouldRender },
            renderFrame = { renderedFrames++; true },
            frameIntervalMillis = 33L
        )

        fun show(nowNanos: Long) {
            lifecycle.onSurfaceCreated()
            lifecycle.onVisibilityChanged(true)
            timeline.resume(nowNanos)
            frameLoop.update()
        }

        fun destroy(nowNanos: Long) {
            timeline.pause(nowNanos)
            lifecycle.onEngineDestroyed()
            frameLoop.stop()
        }
    }

    @Test
    fun destroyingOneEngineDoesNotStopAnotherEnginesFrameLoop() {
        val preview = EngineState()
        val active = EngineState()
        preview.show(1_000_000_000L)
        active.show(1_000_000_000L)

        preview.destroy(2_000_000_000L)
        active.scheduler.dispatchNext()

        assertEquals(0, preview.renderedFrames)
        assertEquals(0, preview.scheduler.pendingCount)
        assertEquals(1, active.renderedFrames)
        assertTrue(active.lifecycle.shouldRender)
        assertEquals(1, active.scheduler.pendingCount)
    }

    @Test
    fun engineTimelinesAdvanceAndPauseIndependently() {
        val preview = EngineState()
        val active = EngineState()
        preview.show(1_000_000_000L)
        active.show(1_000_000_000L)

        preview.destroy(3_000_000_000L)

        assertEquals(2f, preview.timeline.elapsedSeconds(8_000_000_000L), 0.0001f)
        assertEquals(4f, active.timeline.elapsedSeconds(5_000_000_000L), 0.0001f)
        assertFalse(preview.lifecycle.shouldRender)
        assertTrue(active.lifecycle.shouldRender)
    }

    @Test
    fun surfaceRecreationInOneEngineDoesNotChangeOtherEngineState() {
        val preview = EngineState()
        val active = EngineState()
        preview.show(1_000_000_000L)
        active.show(1_000_000_000L)

        preview.lifecycle.onSurfaceDestroyed()
        preview.frameLoop.update()
        preview.lifecycle.onSurfaceCreated()
        preview.frameLoop.update()

        assertTrue(preview.lifecycle.shouldRender)
        assertTrue(active.lifecycle.shouldRender)
        assertEquals(1, preview.scheduler.pendingCount)
        assertEquals(1, active.scheduler.pendingCount)
    }
}

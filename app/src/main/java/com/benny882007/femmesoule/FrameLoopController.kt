package com.benny882007.femmesoule

/**
 * A single pending-frame controller. The scheduler is deliberately injectable so
 * callback lifecycle can be tested without an Android Looper or a real Surface.
 */
internal fun interface FrameTask {
    fun run()
}

internal interface FrameScheduler {
    fun post(task: FrameTask)
    fun postDelayed(task: FrameTask, delayMillis: Long)
    fun remove(task: FrameTask)
}

internal class FrameLoopController(
    private val scheduler: FrameScheduler,
    private val canRender: () -> Boolean,
    private val renderFrame: () -> Boolean,
    private val frameIntervalMillis: Long
) {
    private var pendingTask: FrameTask? = null

    fun update() {
        if (!canRender()) {
            stop()
            return
        }
        schedule(delayed = false)
    }

    fun stop() {
        val task = pendingTask ?: return
        // Clear ownership before removing: a callback already dequeued by the
        // platform must become stale immediately, even if rendering restarts.
        pendingTask = null
        scheduler.remove(task)
    }

    private fun schedule(delayed: Boolean) {
        if (pendingTask != null || !canRender()) return

        lateinit var task: FrameTask
        task = FrameTask {
            // A callback can race with remove()/restart(). Only the currently
            // owned task may render or mutate the controller's pending state.
            if (pendingTask !== task) return@FrameTask
            pendingTask = null

            if (!canRender()) return@FrameTask
            if (renderFrame() && canRender()) {
                schedule(delayed = true)
            }
        }

        pendingTask = task
        if (delayed) {
            scheduler.postDelayed(task, frameIntervalMillis)
        } else {
            scheduler.post(task)
        }
    }
}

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
    private var framePending = false

    private val frameTask = FrameTask {
        framePending = false
        if (!canRender()) return@FrameTask

        if (renderFrame() && canRender()) {
            schedule(delayed = true)
        }
    }

    fun update() {
        if (!canRender()) {
            stop()
            return
        }
        schedule(delayed = false)
    }

    fun stop() {
        if (framePending) {
            scheduler.remove(frameTask)
            framePending = false
        }
    }

    private fun schedule(delayed: Boolean) {
        if (framePending || !canRender()) return

        framePending = true
        if (delayed) {
            scheduler.postDelayed(frameTask, frameIntervalMillis)
        } else {
            scheduler.post(frameTask)
        }
    }
}

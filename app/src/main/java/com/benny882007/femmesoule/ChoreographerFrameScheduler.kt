package com.benny882007.femmesoule

import android.view.Choreographer
import java.util.IdentityHashMap

/** Bridges the platform Choreographer to the testable frame scheduler contract. */
internal class ChoreographerFrameScheduler(
    private val choreographer: Choreographer
) : FrameScheduler {
    private val callbacks = IdentityHashMap<FrameTask, Choreographer.FrameCallback>()

    private fun callbackFor(task: FrameTask): Choreographer.FrameCallback =
        callbacks.getOrPut(task) {
            Choreographer.FrameCallback { task.run() }
        }

    override fun post(task: FrameTask) {
        choreographer.postFrameCallback(callbackFor(task))
    }

    override fun postDelayed(task: FrameTask, delayMillis: Long) {
        choreographer.postFrameCallbackDelayed(callbackFor(task), delayMillis)
    }

    override fun remove(task: FrameTask) {
        callbacks[task]?.let(choreographer::removeFrameCallback)
    }
}

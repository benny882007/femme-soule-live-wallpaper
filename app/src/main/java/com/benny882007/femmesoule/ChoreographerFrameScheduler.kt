package com.benny882007.femmesoule

import android.view.Choreographer
import java.util.IdentityHashMap

/** Bridges the platform Choreographer to the testable frame scheduler contract. */
internal class ChoreographerFrameScheduler(
    private val choreographer: Choreographer
) : FrameScheduler {
    private val callbacks = IdentityHashMap<FrameTask, Choreographer.FrameCallback>()

    private fun callbackFor(task: FrameTask): Choreographer.FrameCallback {
        callbacks[task]?.let { return it }

        lateinit var callback: Choreographer.FrameCallback
        callback = Choreographer.FrameCallback {
            // FrameTasks are one-shot. Do not retain completed callbacks for the
            // lifetime of the Engine; a restarted loop gets a fresh task/callback.
            callbacks.remove(task)
            task.run()
        }
        callbacks[task] = callback
        return callback
    }

    override fun post(task: FrameTask) {
        choreographer.postFrameCallback(callbackFor(task))
    }

    override fun postDelayed(task: FrameTask, delayMillis: Long) {
        choreographer.postFrameCallbackDelayed(callbackFor(task), delayMillis)
    }

    override fun remove(task: FrameTask) {
        callbacks.remove(task)?.let(choreographer::removeFrameCallback)
    }
}

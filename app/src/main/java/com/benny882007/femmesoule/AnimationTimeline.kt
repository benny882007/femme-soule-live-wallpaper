package com.benny882007.femmesoule

/**
 * Monotonic animation clock that accumulates active time across visibility/surface pauses.
 * Time spent with no renderable surface or while hidden does not advance the animation.
 */
internal class AnimationTimeline {
    private var accumulatedNanos = 0L
    private var activeSinceNanos: Long? = null

    fun resume(nowNanos: Long) {
        if (activeSinceNanos == null) {
            activeSinceNanos = nowNanos
        }
    }

    fun pause(nowNanos: Long) {
        val activeSince = activeSinceNanos ?: return
        accumulatedNanos += (nowNanos - activeSince).coerceAtLeast(0L)
        activeSinceNanos = null
    }

    fun elapsedSeconds(nowNanos: Long): Float {
        val currentInterval = activeSinceNanos
            ?.let { (nowNanos - it).coerceAtLeast(0L) }
            ?: 0L
        return (accumulatedNanos + currentInterval) / 1_000_000_000f
    }
}

package com.benny882007.femmesoule

/**
 * Converts monotonic timestamps into elapsed animation seconds.
 *
 * A non-positive start timestamp represents an inactive animation.
 * Negative elapsed time is clamped to zero to tolerate invalid timestamp pairs.
 */
internal fun elapsedAnimationSeconds(nowNanos: Long, startNanos: Long): Float {
    if (startNanos <= 0L) return 0f
    return (nowNanos - startNanos).coerceAtLeast(0L) / 1_000_000_000f
}

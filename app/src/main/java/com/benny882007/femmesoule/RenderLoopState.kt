package com.benny882007.femmesoule

/**
 * Pure lifecycle gate for the wallpaper frame loop.
 *
 * Rendering is permitted only while the engine is visible, its surface exists,
 * and the engine has not been destroyed. This class does not schedule callbacks.
 */
internal class RenderLoopState {
    var isVisible: Boolean = false
        private set

    var isSurfaceReady: Boolean = false
        private set

    var isDestroyed: Boolean = false
        private set

    val shouldRender: Boolean
        get() = isVisible && isSurfaceReady && !isDestroyed

    fun onVisibilityChanged(visible: Boolean) {
        if (!isDestroyed) {
            isVisible = visible
        }
    }

    fun onSurfaceCreated() {
        if (!isDestroyed) {
            isSurfaceReady = true
        }
    }

    fun onSurfaceDestroyed() {
        isSurfaceReady = false
    }

    fun onEngineDestroyed() {
        isVisible = false
        isSurfaceReady = false
        isDestroyed = true
    }
}

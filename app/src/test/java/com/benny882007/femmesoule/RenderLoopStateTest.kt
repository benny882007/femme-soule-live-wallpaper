package com.benny882007.femmesoule

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderLoopStateTest {
    @Test
    fun loopStartsOnlyWhenVisibleAndSurfaceIsReady() {
        val state = RenderLoopState()

        assertFalse(state.shouldRender)

        state.onSurfaceCreated()
        assertFalse(state.shouldRender)

        state.onVisibilityChanged(true)
        assertTrue(state.shouldRender)
    }

    @Test
    fun hidingEngineStopsRenderingAndShowingItRestarts() {
        val state = RenderLoopState()
        state.onSurfaceCreated()
        state.onVisibilityChanged(true)
        assertTrue(state.shouldRender)

        state.onVisibilityChanged(false)
        assertFalse(state.shouldRender)

        state.onVisibilityChanged(true)
        assertTrue(state.shouldRender)
    }

    @Test
    fun destroyingSurfaceStopsRenderingUntilSurfaceIsRecreated() {
        val state = RenderLoopState()
        state.onSurfaceCreated()
        state.onVisibilityChanged(true)
        assertTrue(state.shouldRender)

        state.onSurfaceDestroyed()
        assertFalse(state.shouldRender)

        state.onSurfaceCreated()
        assertTrue(state.shouldRender)
    }

    @Test
    fun destroyingEnginePermanentlyDisablesRendering() {
        val state = RenderLoopState()
        state.onSurfaceCreated()
        state.onVisibilityChanged(true)
        assertTrue(state.shouldRender)

        state.onEngineDestroyed()
        assertFalse(state.shouldRender)

        state.onSurfaceCreated()
        state.onVisibilityChanged(true)
        assertFalse(state.shouldRender)
        assertTrue(state.isDestroyed)
    }
}

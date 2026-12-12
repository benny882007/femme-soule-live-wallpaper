package com.benny882007.femmesoule

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperLaunchTargetTest {

    @Test
    fun prefersDirectPreviewWhenBothActionsAreAvailable() {
        assertEquals(
            WallpaperLaunchTarget.DIRECT_PREVIEW,
            selectWallpaperLaunchTarget(directPreviewAvailable = true, chooserAvailable = true)
        )
    }

    @Test
    fun fallsBackToSystemChooserWhenDirectPreviewIsUnavailable() {
        assertEquals(
            WallpaperLaunchTarget.SYSTEM_CHOOSER,
            selectWallpaperLaunchTarget(directPreviewAvailable = false, chooserAvailable = true)
        )
    }

    @Test
    fun reportsUnavailableWhenNeitherActionCanBeHandled() {
        assertEquals(
            WallpaperLaunchTarget.UNAVAILABLE,
            selectWallpaperLaunchTarget(directPreviewAvailable = false, chooserAvailable = false)
        )
    }
}

package com.benny882007.femmesoule

internal enum class WallpaperLaunchTarget {
    DIRECT_PREVIEW,
    SYSTEM_CHOOSER,
    UNAVAILABLE
}

internal fun selectWallpaperLaunchTarget(
    directPreviewAvailable: Boolean,
    chooserAvailable: Boolean
): WallpaperLaunchTarget = when {
    directPreviewAvailable -> WallpaperLaunchTarget.DIRECT_PREVIEW
    chooserAvailable -> WallpaperLaunchTarget.SYSTEM_CHOOSER
    else -> WallpaperLaunchTarget.UNAVAILABLE
}

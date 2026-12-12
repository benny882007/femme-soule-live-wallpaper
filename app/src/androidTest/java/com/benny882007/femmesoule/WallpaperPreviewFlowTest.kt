package com.benny882007.femmesoule

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WallpaperPreviewFlowTest {

    @Test
    fun systemPreviewCanBeOpenedAndCancelled() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)

        context.startActivity(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        assertTrue(
            "Launcher activity did not become visible",
            device.wait(Until.hasObject(By.pkg(context.packageName)), 10_000)
        )

        val previewIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context, FemmeSouleWallpaperService::class.java)
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val previewHandler = context.packageManager.resolveActivity(previewIntent, 0)
        assumeNotNull(
            "This emulator image has no system live-wallpaper picker; " +
                "preview flow must be exercised on a device/image that provides one",
            previewHandler
        )

        try {
            context.startActivity(previewIntent)

            assertTrue(
                "System preview did not replace the app's foreground window",
                device.wait(Until.gone(By.pkg(context.packageName)), 10_000)
            )
            assertNotEquals(
                "Preview intent did not leave the app's launcher activity",
                context.packageName,
                device.currentPackageName
            )
        } finally {
            if (device.currentPackageName != context.packageName) {
                device.pressBack()
            }
        }

        assertTrue(
            "Back from preview did not return to the app",
            device.wait(Until.hasObject(By.pkg(context.packageName)), 10_000)
        )
    }
}

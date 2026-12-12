package com.benny882007.femmesoule

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WallpaperIntegrationTest {

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun wallpaperServiceIsRegisteredWithRequiredBindingPermissionAndMetadata() {
        val component = ComponentName(context, FemmeSouleWallpaperService::class.java)
        val serviceInfo = context.packageManager.getServiceInfo(
            component,
            PackageManager.GET_META_DATA
        )

        assertEquals("android.permission.BIND_WALLPAPER", serviceInfo.permission)
        assertTrue(serviceInfo.exported)

        val wallpaperXml = serviceInfo.metaData
            ?.getInt("android.service.wallpaper", 0) ?: 0
        assertTrue("Wallpaper XML metadata must be present", wallpaperXml != 0)

        context.resources.getXml(wallpaperXml).use { parser ->
            while (parser.eventType != org.xmlpull.v1.XmlPullParser.START_TAG &&
                parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT
            ) {
                // Advance to the root element.
            }
            assertEquals("wallpaper", parser.name)
            assertNull(
                "Do not advertise the launcher as a settings screen",
                parser.getAttributeValue(
                    "http://schemas.android.com/apk/res/android",
                    "settingsActivity"
                )
            )
        }
    }

    @Test
    fun launcherActivityCanBeCreatedOnDevice() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.window)
                assertNotNull(activity.window.decorView.findViewById(android.R.id.content))
                assertTrue(!activity.isFinishing)
            }
        }
    }


}

package com.benny882007.femmesoule

import android.app.Activity
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val horizontal = dp(32)
            val vertical = dp(40)
            setPadding(horizontal, vertical, horizontal, vertical)
            setBackgroundColor(0xFF170D20.toInt())
        }

        val title = TextView(this).apply {
            text = "FEMME SOULE"
            textSize = 28f
            setTextColor(0xFFF2B1D0.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "PANDEMONIUM · LIVE WALLPAPER\n\nАтмосферная сцена с мягкой фоновой анимацией и свечением."
            textSize = 15f
            setTextColor(0xFFE5D6E4.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 32)
        }
        val apply = Button(this).apply {
            text = "Установить живые обои"
            setOnClickListener { openWallpaperPicker() }
        }
        val note = TextView(this).apply {
            text = "Версия 0.1 · Предварительная графика\nДля точного образа персонажа потребуется подготовить и добавить послойный арт."
            textSize = 12f
            setTextColor(0xFFBBAABB.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(apply)
        layout.addView(note)
        setContentView(layout)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun openWallpaperPicker() {
        val wallpaperComponent = ComponentName(this, FemmeSouleWallpaperService::class.java)
        val previewIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, wallpaperComponent)
        }
        val chooserIntent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, wallpaperComponent)
        }

        val target = selectWallpaperLaunchTarget(
            directPreviewAvailable = previewIntent.resolveActivity(packageManager) != null,
            chooserAvailable = chooserIntent.resolveActivity(packageManager) != null
        )

        when (target) {
            WallpaperLaunchTarget.DIRECT_PREVIEW -> {
                try {
                    startActivity(previewIntent)
                } catch (_: ActivityNotFoundException) {
                    launchSystemChooser(chooserIntent)
                } catch (_: SecurityException) {
                    launchSystemChooser(chooserIntent)
                }
            }

            WallpaperLaunchTarget.SYSTEM_CHOOSER -> launchSystemChooser(chooserIntent)
            WallpaperLaunchTarget.UNAVAILABLE -> showPickerUnavailableMessage()
        }
    }

    private fun launchSystemChooser(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showPickerUnavailableMessage()
        } catch (_: SecurityException) {
            showPickerUnavailableMessage()
        }
    }

    private fun showPickerUnavailableMessage() {
        Toast.makeText(this, R.string.wallpaper_picker_unavailable, Toast.LENGTH_LONG).show()
    }
}

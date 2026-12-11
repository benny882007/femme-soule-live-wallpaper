package com.benny882007.femmesoule

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 40, 32, 40)
            setBackgroundColor(0xFF170D20.toInt())
        }

        val title = TextView(this).apply {
            text = "FEMME SOULE"
            textSize = 28f
            setTextColor(0xFFF2B1D0.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "PANDEMONIUM · LIVE WALLPAPER\n\nАтмосферная сцена с мягкой анимацией, свечением и реакцией на движение."
            textSize = 15f
            setTextColor(0xFFE5D6E4.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 32)
        }
        val apply = Button(this).apply {
            text = "Установить живые обои"
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(
                        WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, FemmeSouleWallpaperService::class.java)
                    )
                }
                startActivity(intent)
            }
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
}

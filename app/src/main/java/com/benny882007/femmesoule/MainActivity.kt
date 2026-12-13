package com.benny882007.femmesoule

import android.app.Activity
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.util.TypedValue

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureEdgeToEdge()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(24), dp(32), dp(24))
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
            maxWidth = dp(520)
            setPadding(0, dp(20), 0, dp(32))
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
            maxWidth = dp(520)
            setPadding(0, dp(28), 0, 0)
        }

        content.addView(title, centeredWrapContent())
        content.addView(subtitle, centeredWrapContent())
        content.addView(apply, centeredWrapContent())
        content.addView(note, centeredWrapContent())

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            addView(
                content,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF170D20.toInt())
            addView(
                scrollView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            setOnApplyWindowInsetsListener { view, insets ->
                val safeInsets = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    insets.getInsets(
                        WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                    )
                } else {
                    val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        insets.displayCutout
                    } else {
                        null
                    }
                    val left = maxOf(insets.systemWindowInsetLeft, cutout?.safeInsetLeft ?: 0)
                    val top = maxOf(insets.systemWindowInsetTop, cutout?.safeInsetTop ?: 0)
                    val right = maxOf(insets.systemWindowInsetRight, cutout?.safeInsetRight ?: 0)
                    val bottom = maxOf(insets.systemWindowInsetBottom, cutout?.safeInsetBottom ?: 0)
                    view.setPadding(left, top, right, bottom)
                    return@setOnApplyWindowInsetsListener insets
                }
                view.setPadding(
                    safeInsets.left,
                    safeInsets.top,
                    safeInsets.right,
                    safeInsets.bottom
                )
                insets
            }
        }

        setContentView(root)
        root.requestApplyInsets()
    }

    private fun configureEdgeToEdge() {
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    private fun centeredWrapContent(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL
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
